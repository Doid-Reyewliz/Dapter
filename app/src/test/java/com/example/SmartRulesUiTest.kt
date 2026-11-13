package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FinDatabase
import com.example.data.local.UserProfileManager
import com.example.data.repository.FinanceRepository
import com.example.domain.model.BankBrand
import com.example.domain.model.Category
import com.example.domain.model.Subcategory
import com.example.domain.model.TransactionType
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import com.example.presentation.screens.ParserRulesScreen
import com.example.presentation.settings.BankingSettingsSection
import com.example.presentation.viewmodel.MainViewModel
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.FinOfflineTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class SmartRulesUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            db.accountDao(),
            db.transactionDao(),
            db.categoryDao(),
            db.subcategoryDao(),
            db.budgetDao(),
            db.recurringRuleDao(),
            db.userSettingsDao(),
            db.goalDao(),
            db.p2pRuleDao(),
            db.impulseCooldownDao(),
            db.smartRuleDao(),
            db.balanceHistoryDao()
        )
        viewModel = MainViewModel(repository, UserProfileManager(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun mainViewModel_smartRulesCrudReorderAndSandbox() = runBlocking {
        val collectorJob = launch { viewModel.uiState.collect() }

        val rule1 = SmartRule(
            name = "Magnum Groceries",
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Magnum")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 10L))
        )
        val rule2 = SmartRule(
            name = "Block Promo",
            matchMode = MatchMode.ANY,
            conditions = listOf(RuleCondition(ConditionType.SMS_TEXT, ConditionOperator.CONTAINS, "Реклама")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )

        viewModel.saveSmartRule(rule1)
        awaitCondition { viewModel.uiState.value.smartRules.size == 1 }
        viewModel.saveSmartRule(rule2)
        awaitCondition { viewModel.uiState.value.smartRules.size == 2 }

        val initialList = viewModel.uiState.value.smartRules
        // rule2 was inserted second so it got priority 2, rule1 got priority 1
        assertEquals("Block Promo", initialList[0].name)
        assertEquals("Magnum Groceries", initialList[1].name)

        // Move rule1 up -> rule1 should now be first
        val rule1Id = initialList[1].id
        viewModel.moveSmartRuleUp(rule1Id)
        awaitCondition { viewModel.uiState.value.smartRules.firstOrNull()?.id == rule1Id }

        // Move rule1 down -> rule2 should be first again
        viewModel.moveSmartRuleDown(rule1Id)
        awaitCondition { viewModel.uiState.value.smartRules.lastOrNull()?.id == rule1Id }

        // Update rule1 name
        val savedRule1 = viewModel.uiState.value.smartRules.first { it.id == rule1Id }
        viewModel.saveSmartRule(savedRule1.copy(name = "Magnum Updated"))
        awaitCondition { viewModel.uiState.value.smartRules.any { it.name == "Magnum Updated" } }

        // Evaluate sandbox while enabled
        val matchedResult = viewModel.evaluateSmartRulesSandbox(
            amount = 5000.0,
            merchant = "Magnum Cash & Carry",
            bankBrand = BankBrand.KASPI,
            smsText = "Покупка 5000 ₸ Magnum"
        )
        assertFalse(matchedResult.isBlocked)
        assertEquals(10L, matchedResult.overrideCategoryId)
        assertTrue(matchedResult.matchedRuleIds.contains(rule1Id))

        // Toggle rule1 off -> should no longer match
        val updatedRule1 = viewModel.uiState.value.smartRules.first { it.id == rule1Id }
        viewModel.toggleSmartRule(updatedRule1)
        awaitCondition { !viewModel.uiState.value.smartRules.first { it.id == rule1Id }.isEnabled }

        val disabledResult = viewModel.evaluateSmartRulesSandbox(
            amount = 5000.0,
            merchant = "Magnum Cash & Carry",
            bankBrand = BankBrand.KASPI,
            smsText = "Покупка 5000 ₸ Magnum"
        )
        assertFalse(disabledResult.matchedRuleIds.contains(rule1Id))

        // Delete rule1
        viewModel.deleteSmartRule(rule1Id)
        awaitCondition { viewModel.uiState.value.smartRules.none { it.id == rule1Id } }

        collectorJob.cancel()
    }

    @Test
    fun parserRulesScreen_displaysRulesTogglesCreatesAndEvaluatesSandbox() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE)
        )
        val subcategories = listOf(
            Subcategory(id = 101L, categoryId = 1L, name = "Супермаркеты")
        )
        val existingRule = SmartRule(
            id = 42L,
            name = "Magnum Авто",
            isEnabled = true,
            priority = 5,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Magnum")),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 1L, targetSubcategoryId = 101L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Чек из Magnum")
            ),
            matchCount = 3
        )

        var toggledRule: SmartRule? = null
        var savedRule: SmartRule? = null

        composeTestRule.setContent {
            FinOfflineTheme {
                ParserRulesScreen(
                    rules = listOf(existingRule),
                    categories = categories,
                    subcategories = subcategories,
                    onSaveRule = { savedRule = it },
                    onToggleRule = { toggledRule = it },
                    onDeleteRule = {},
                    onMoveRuleUp = {},
                    onMoveRuleDown = {},
                    onBack = {}
                )
            }
        }

        // Verify rule card & toggle
        composeTestRule.onNodeWithText("Magnum Авто").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rule_toggle_42").performClick()
        assertNotNull(toggledRule)
        assertEquals(42L, toggledRule?.id)

        // Open rule editor and create a new rule
        composeTestRule.onNodeWithTag("add_rule_button").performClick()
        composeTestRule.onNodeWithTag("rule_name_input").performTextInput("Кофе утром")
        composeTestRule.onNodeWithTag("condition_value_0").performTextInput("Starbucks")
        composeTestRule.onNodeWithTag("save_rule_button").performClick()

        assertNotNull(savedRule)
        assertEquals("Кофе утром", savedRule?.name)
        assertEquals("Starbucks", savedRule?.conditions?.firstOrNull()?.value)

        // Switch to Sandbox and verify live evaluation
        composeTestRule.onNodeWithTag("tab_sandbox").performClick()
        composeTestRule.onNodeWithTag("sandbox_amount_input").performTextReplacement("7500")
        composeTestRule.onNodeWithTag("sandbox_merchant_input").performTextReplacement("Magnum Almaty")
        composeTestRule.onNodeWithTag("sandbox_sms_input").performTextReplacement("Покупка 7500 ₸ Magnum Almaty")

        composeTestRule.onNodeWithTag("sandbox_view").performScrollToIndex(1)
        composeTestRule.onNodeWithText("Сработало правил: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Назначена категория: Продукты / Супермаркеты").assertIsDisplayed()
        composeTestRule.onNodeWithText("Добавленные заметки: Чек из Magnum").assertIsDisplayed()
    }

    @Test
    fun bankingSettingsSection_navigatesToParserRules() {
        var navigatedTab: NavTab? = null

        composeTestRule.setContent {
            FinOfflineTheme {
                BankingSettingsSection(onNavigateTab = { navigatedTab = it })
            }
        }

        composeTestRule.onNodeWithTag("settings_parser_rules_entry").assertIsDisplayed().performClick()
        assertEquals(NavTab.PARSER_RULES, navigatedTab)
    }

    @Test
    fun mainViewModel_reorderNonContiguousPrioritiesAndBoundaries() = runBlocking {
        val collectorJob = launch { viewModel.uiState.collect() }

        val rHigh = SmartRule(
            name = "High",
            priority = 100,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "A")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "n1"))
        )
        val rMid = SmartRule(
            name = "Mid",
            priority = 50,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "B")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "n2"))
        )
        val rLow = SmartRule(
            name = "Low",
            priority = 20,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "C")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "n3"))
        )

        viewModel.saveSmartRule(rHigh)
        viewModel.saveSmartRule(rMid)
        viewModel.saveSmartRule(rLow)
        awaitCondition { viewModel.uiState.value.smartRules.size == 3 }

        val initial = viewModel.uiState.value.smartRules
        assertEquals(listOf("High", "Mid", "Low"), initial.map { it.name })
        val highId = initial[0].id
        val midId = initial[1].id
        val lowId = initial[2].id

        // Boundary: moving top rule up, bottom rule down, and non-existent ID should be no-ops
        viewModel.moveSmartRuleUp(highId)
        viewModel.moveSmartRuleDown(lowId)
        viewModel.moveSmartRuleUp(999999L)
        viewModel.moveSmartRuleDown(999999L)
        awaitCondition { viewModel.uiState.value.smartRules.map { it.name } == listOf("High", "Mid", "Low") }

        // Move Mid up -> [Mid, High, Low] with normalized priorities [3, 2, 1]
        viewModel.moveSmartRuleUp(midId)
        awaitCondition { viewModel.uiState.value.smartRules.map { it.name } == listOf("Mid", "High", "Low") }

        // Move Low up -> [Mid, Low, High]
        viewModel.moveSmartRuleUp(lowId)
        awaitCondition { viewModel.uiState.value.smartRules.map { it.name } == listOf("Mid", "Low", "High") }

        // Move Mid down -> [Low, Mid, High]
        viewModel.moveSmartRuleDown(midId)
        awaitCondition { viewModel.uiState.value.smartRules.map { it.name } == listOf("Low", "Mid", "High") }

        collectorJob.cancel()
    }

    @Test
    fun mainViewModel_evaluateSandboxBlockAndAppendNote() = runBlocking {
        val collectorJob = launch { viewModel.uiState.collect() }

        val noteRule = SmartRule(
            name = "Add Note",
            priority = 10,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Promo")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "Подозрительно"))
        )
        val blockRule = SmartRule(
            name = "Block Promo",
            priority = 5,
            conditions = listOf(RuleCondition(ConditionType.SMS_TEXT, ConditionOperator.CONTAINS, "Реклама")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )

        viewModel.saveSmartRule(noteRule)
        viewModel.saveSmartRule(blockRule)
        awaitCondition { viewModel.uiState.value.smartRules.size == 2 }

        val result = viewModel.evaluateSmartRulesSandbox(
            amount = 1.0,
            merchant = "Promo Store",
            bankBrand = BankBrand.KASPI,
            smsText = "Реклама: получите бонус"
        )
        assertTrue(result.isBlocked)
        assertEquals(listOf("Подозрительно"), result.appendedNotes)
        assertEquals(2, result.matchedRuleIds.size)

        collectorJob.cancel()
    }

    @Test
    fun parserRulesScreen_editorBetweenAndRegexValidation() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        var savedRule: SmartRule? = null

        composeTestRule.setContent {
            FinOfflineTheme {
                ParserRulesScreen(
                    rules = emptyList(),
                    categories = categories,
                    subcategories = emptyList(),
                    onSaveRule = { savedRule = it },
                    onToggleRule = {},
                    onDeleteRule = {},
                    onMoveRuleUp = {},
                    onMoveRuleDown = {},
                    onBack = {}
                )
            }
        }

        // Open editor
        composeTestRule.onNodeWithTag("add_rule_button").performClick()
        composeTestRule.onNodeWithTag("rule_name_input").performTextInput("Regex & Between Test")

        // Select Regex operator on default MERCHANT condition and enter invalid regex
        composeTestRule.onNodeWithText("Regex").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("condition_value_0").performTextInput("[unclosed(")
        composeTestRule.onNodeWithTag("save_rule_button").performClick()

        composeTestRule.onNodeWithTag("rule_validation_error").assertExists()
        assertEquals(null, savedRule)

        // Switch condition type to Сумма (AMOUNT) and select Между (BETWEEN)
        composeTestRule.onNodeWithText("Сумма").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Между").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("condition_value_0").performTextReplacement("1000")
        composeTestRule.onNodeWithTag("save_rule_button").performClick()

        // Missing secondaryValue -> validation error shown
        composeTestRule.onNodeWithTag("rule_validation_error").assertExists()
        assertEquals(null, savedRule)

        // Provide secondaryValue -> saves successfully
        composeTestRule.onNodeWithTag("condition_secondary_value_0").performScrollTo().performTextInput("5000")
        composeTestRule.onNodeWithTag("save_rule_button").performClick()

        assertNotNull(savedRule)
        assertEquals(ConditionType.AMOUNT, savedRule?.conditions?.firstOrNull()?.type)
        assertEquals(ConditionOperator.BETWEEN, savedRule?.conditions?.firstOrNull()?.operator)
        assertEquals("1000", savedRule?.conditions?.firstOrNull()?.value)
        assertEquals("5000", savedRule?.conditions?.firstOrNull()?.secondaryValue)
    }

    @Test
    fun parserRulesScreen_sandboxBlockStatusAndInvalidAmount() {
        val blockRule = SmartRule(
            id = 77L,
            name = "Блок спама",
            isEnabled = true,
            priority = 10,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.SMS_TEXT, ConditionOperator.CONTAINS, "Реклама")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )

        composeTestRule.setContent {
            FinOfflineTheme {
                ParserRulesScreen(
                    rules = listOf(blockRule),
                    categories = emptyList(),
                    subcategories = emptyList(),
                    onSaveRule = {},
                    onToggleRule = {},
                    onDeleteRule = {},
                    onMoveRuleUp = {},
                    onMoveRuleDown = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("tab_sandbox").performClick()

        // Invalid non-blank amount shows inline error
        composeTestRule.onNodeWithTag("sandbox_amount_input").performTextReplacement("abc")
        composeTestRule.onNodeWithTag("sandbox_amount_error", useUnmergedTree = true).assertExists()

        // Empty amount does not show invalid error
        composeTestRule.onNodeWithTag("sandbox_amount_input").performTextReplacement("")
        composeTestRule.onNodeWithTag("sandbox_amount_error", useUnmergedTree = true).assertDoesNotExist()

        // Trigger block rule
        composeTestRule.onNodeWithTag("sandbox_sms_input").performTextReplacement("Реклама: получите кэшбэк")
        composeTestRule.onNodeWithTag("sandbox_view").performScrollToIndex(1)
        composeTestRule.onNodeWithText("Сработало правил: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Статус: ЗАБЛОКИРОВАНО (транзакция будет отклонена)").assertIsDisplayed()
    }
}
