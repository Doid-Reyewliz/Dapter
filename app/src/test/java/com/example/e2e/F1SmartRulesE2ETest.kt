package com.example.e2e

import android.content.Context
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationExtractor
import com.example.data.notification.ParsedNotificationResult
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import com.example.domain.rules.SmartRulesEngine
import com.example.presentation.screens.ParserRulesScreen
import com.example.ui.theme.FinOfflineTheme
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class F1SmartRulesE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        BankNotificationExtractor.clearDeduplicationCache()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            accountDao = db.accountDao(),
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            subcategoryDao = db.subcategoryDao(),
            budgetDao = db.budgetDao(),
            recurringRuleDao = db.recurringRuleDao(),
            userSettingsDao = db.userSettingsDao(),
            goalDao = db.goalDao(),
            p2pRuleDao = db.p2pRuleDao(),
            impulseCooldownDao = db.impulseCooldownDao(),
            smartRuleDao = db.smartRuleDao(),
            balanceHistoryDao = db.balanceHistoryDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    // =========================================================================
    // TIER 1: Core Feature Coverage (6 tests)
    // =========================================================================

    @Test
    fun tier1_amountGreaterThan_overridesDefaultCategory() {
        val parsed = BankNotificationExtractor.parseNotificationText(
            fullText = "Списание: 25 000 ₸, Magnum Daily. Карта *4412. Доступно: 150 000 ₸",
            forcedBrand = BankBrand.KASPI
        )
        assertNotNull(parsed)
        assertEquals(1L, parsed!!.suggestedCategoryId) // Default classifier -> Groceries (1L)

        val rule = SmartRule(
            id = 1L,
            name = "Large Purchases Override",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.AMOUNT,
                    operator = ConditionOperator.GREATER_THAN,
                    value = "20000"
                )
            ),
            actions = listOf(
                RuleAction(
                    type = ActionType.SET_CATEGORY,
                    targetCategoryId = 4L
                )
            )
        )

        val result = SmartRulesEngine.evaluate(parsed, listOf(rule))
        assertFalse(result.isBlocked)
        assertEquals(4L, result.overrideCategoryId)
        assertEquals(listOf(1L), result.matchedRuleIds)
    }

    @Test
    fun tier1_merchantContainsAndBankEquals_matchAll_appendsNote() {
        val parsed = BankNotificationExtractor.parseNotificationText(
            fullText = "Оплата 4 500 KZT в Glovo Almaty. Karta *1092",
            forcedBrand = BankBrand.HALYK
        )
        assertNotNull(parsed)

        val matchingRule = SmartRule(
            id = 2L,
            name = "Halyk Glovo Note",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.MERCHANT,
                    operator = ConditionOperator.CONTAINS,
                    value = "Glovo"
                ),
                RuleCondition(
                    type = ConditionType.BANK_NAME,
                    operator = ConditionOperator.EQUALS,
                    value = "HALYK"
                )
            ),
            actions = listOf(
                RuleAction(
                    type = ActionType.APPEND_NOTE,
                    noteText = "Доставка еды"
                )
            )
        )

        val result = SmartRulesEngine.evaluate(parsed!!, listOf(matchingRule))
        assertFalse(result.isBlocked)
        assertTrue(result.appendedNotes.contains("Доставка еды"))
        assertEquals(listOf(2L), result.matchedRuleIds)

        // Verify MatchMode.ALL does NOT match if bank condition differs
        val kaspiParsed = parsed.copy(bankBrand = BankBrand.KASPI)
        val nonMatchResult = SmartRulesEngine.evaluate(kaspiParsed, listOf(matchingRule))
        assertTrue(nonMatchResult.matchedRuleIds.isEmpty())
        assertTrue(nonMatchResult.appendedNotes.isEmpty())
    }

    @Test
    fun tier1_timeBetweenAndDayOfWeekEquals_matchAny_setsCategory() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 14) // Saturday
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val parsed = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 3200.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Coffee Boom",
            cardLastFour = "4412",
            suggestedCategoryId = 2L,
            rawText = "Покупка: 3 200 ₸, Coffee Boom",
            timestamp = calendar.timeInMillis
        )

        // First condition (TIME BETWEEN 08:00..10:00) is false at 14:30,
        // Second condition (DAY_OF_WEEK EQUALS SATURDAY) is true -> MatchMode.ANY must match.
        val rule = SmartRule(
            id = 3L,
            name = "Weekend or Morning Treat",
            isEnabled = true,
            matchMode = MatchMode.ANY,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.TIME,
                    operator = ConditionOperator.BETWEEN,
                    value = "08:00",
                    secondaryValue = "10:00"
                ),
                RuleCondition(
                    type = ConditionType.DAY_OF_WEEK,
                    operator = ConditionOperator.EQUALS,
                    value = "SATURDAY"
                )
            ),
            actions = listOf(
                RuleAction(
                    type = ActionType.SET_CATEGORY,
                    targetCategoryId = 7L
                )
            )
        )

        val result = SmartRulesEngine.evaluate(parsed, listOf(rule))
        assertEquals(7L, result.overrideCategoryId)
        assertEquals(listOf(3L), result.matchedRuleIds)
    }

    @Test
    fun tier1_smsTextRegex_blocksTransactionInPipeline(): Unit = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635",
                lastFourDigits = "4412"
            )
        )

        val blockRule = SmartRule(
            id = 0L,
            name = "Block Promo / Verification Hold",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.SMS_TEXT,
                    operator = ConditionOperator.REGEX,
                    value = "(?i).*проверочное\\s+списание|OTP.*"
                )
            ),
            actions = listOf(
                RuleAction(type = ActionType.BLOCK_TRANSACTION)
            )
        )
        val savedRuleId = repository.insertSmartRule(blockRule)
        val persistedRules = repository.observeSmartRules().first()
        assertEquals(1, persistedRules.size)

        val noisyNotification = BankNotificationExtractor.parseNotificationText(
            fullText = "Списание: 100 ₸, Проверочное списание Service. Карта *4412",
            forcedBrand = BankBrand.KASPI
        )
        assertNotNull(noisyNotification)

        val eval = SmartRulesEngine.evaluate(noisyNotification!!, persistedRules)
        assertTrue(eval.isBlocked)
        assertTrue(eval.matchedRuleIds.contains(savedRuleId))

        // Pipeline gate: blocked transactions must NOT be inserted
        if (!eval.isBlocked) {
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = noisyNotification.amount,
                    type = noisyNotification.type,
                    categoryId = eval.overrideCategoryId ?: noisyNotification.suggestedCategoryId,
                    merchant = noisyNotification.merchant,
                    timestamp = noisyNotification.timestamp
                )
            )
        }

        val transactions = repository.getAllTransactionsSync()
        assertTrue("Blocked notification should not produce a persisted transaction", transactions.isEmpty())
    }

    @Test
    fun tier1_smartRulePersistenceRoundTrip_andMigration8To9(): Unit = runBlocking {
        // 1. Repository round-trip in Room DB v9
        val rule = SmartRule(
            name = "Fastfood Rule",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.MERCHANT,
                    operator = ConditionOperator.CONTAINS,
                    value = "KFC"
                )
            ),
            actions = listOf(
                RuleAction(type = ActionType.SET_CATEGORY, targetCategoryId = 2L),
                RuleAction(type = ActionType.APPEND_NOTE, noteText = "Фастфуд")
            ),
            priority = 10
        )

        val insertedId = repository.insertSmartRule(rule)
        assertTrue(insertedId > 0L)

        val loaded = repository.observeSmartRules().first()
        assertEquals(1, loaded.size)
        assertEquals("Fastfood Rule", loaded[0].name)
        assertEquals(MatchMode.ALL, loaded[0].matchMode)
        assertEquals(1, loaded[0].conditions.size)
        assertEquals(2, loaded[0].actions.size)

        // 2. Verify MIGRATION_8_9 creates smart_rules table cleanly on an existing v8 schema
        val dbName = "migration_8_9_test.db"
        context.deleteDatabase(dbName)
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val v8Helper = helperFactory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, balance REAL NOT NULL, currency TEXT NOT NULL, bankBrand TEXT NOT NULL, colorHex TEXT NOT NULL, lastFourDigits TEXT, isArchived INTEGER NOT NULL DEFAULT 0, coverStyle TEXT NOT NULL DEFAULT 'AURORA')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqliteDb = v8Helper.writableDatabase
        FinDatabase.MIGRATION_8_9.migrate(sqliteDb)

        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='smart_rules'").use { cursor ->
            assertTrue("MIGRATION_8_9 must create smart_rules table", cursor.moveToFirst())
        }
        v8Helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun tier1_parserRulesScreen_rendersRuleBuilderAndLiveSandbox() {
        composeTestRule.setContent {
            FinOfflineTheme {
                ParserRulesScreen(
                    rules = emptyList(),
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

        composeTestRule.waitForIdle()
        val hasRuleBuilderContent =
            composeTestRule.onAllNodesWithText("When", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Правил", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Rule", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Sandbox", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Песочниц", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty()

        assertTrue("ParserRulesScreen should display Smart Rules builder or sandbox UI", hasRuleBuilderContent)

        // Interact with live sandbox or rule builder text input if present
        val editableNodes = composeTestRule.onAllNodes(hasSetTextAction())
        if (editableNodes.fetchSemanticsNodes().isNotEmpty()) {
            editableNodes[0].performTextInput("Покупка: 4 500 ₸, Glovo. Карта *4412")
            composeTestRule.waitForIdle()
        }

        // Trigger primary interactive action (e.g., Test / Add Rule) if present
        val clickableNodes = composeTestRule.onAllNodes(hasClickAction())
        assertTrue("ParserRulesScreen must expose interactive builder/sandbox controls", clickableNodes.fetchSemanticsNodes().isNotEmpty())
        clickableNodes[0].performClick()
        composeTestRule.waitForIdle()
    }

    // =========================================================================
    // TIER 2: Boundary & Corner Cases (6 tests)
    // =========================================================================

    @Test
    fun tier2_malformedRegexPattern_doesNotCrashEvaluate() {
        val parsed = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 1500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Magnum",
            cardLastFour = "4412",
            suggestedCategoryId = 1L,
            rawText = "Покупка 1500 ₸ Magnum"
        )

        val brokenRegexRule = SmartRule(
            id = 10L,
            name = "Broken Regex",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.SMS_TEXT,
                    operator = ConditionOperator.REGEX,
                    value = "([unclosed_group"
                )
            ),
            actions = listOf(RuleAction(type = ActionType.BLOCK_TRANSACTION))
        )

        val result = SmartRulesEngine.evaluate(parsed, listOf(brokenRegexRule))
        assertFalse("Malformed regex should safely fail to match without throwing", result.isBlocked)
        assertTrue(result.matchedRuleIds.isEmpty())
    }

    @Test
    fun tier2_emptyRuleList_returnsUnblockedNoOverrides() {
        val parsed = ParsedNotificationResult(
            bankBrand = BankBrand.HALYK,
            amount = 5000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Wolt",
            cardLastFour = "1092",
            suggestedCategoryId = 2L,
            rawText = "Оплата 5000 KZT Wolt"
        )

        val result = SmartRulesEngine.evaluate(parsed, emptyList())
        assertFalse(result.isBlocked)
        assertNull(result.overrideCategoryId)
        assertNull(result.overrideSubcategoryId)
        assertTrue(result.appendedNotes.isEmpty())
        assertTrue(result.matchedRuleIds.isEmpty())
    }

    @Test
    fun tier2_amountBetweenBoundary_exactMinExactMaxAndInvertedBounds() {
        val baseNotification = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 1000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Test Shop",
            cardLastFour = "4412",
            suggestedCategoryId = 4L,
            rawText = "Покупка 1000 ₸ Test Shop"
        )

        val betweenRule = SmartRule(
            id = 20L,
            name = "Range 1000..5000",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.AMOUNT,
                    operator = ConditionOperator.BETWEEN,
                    value = "1000",
                    secondaryValue = "5000"
                )
            ),
            actions = listOf(RuleAction(type = ActionType.SET_CATEGORY, targetCategoryId = 9L))
        )

        // Exact min (1000.0)
        assertEquals(listOf(20L), SmartRulesEngine.evaluate(baseNotification.copy(amount = 1000.0), listOf(betweenRule)).matchedRuleIds)
        // Exact max (5000.0)
        assertEquals(listOf(20L), SmartRulesEngine.evaluate(baseNotification.copy(amount = 5000.0), listOf(betweenRule)).matchedRuleIds)
        // Outside bounds (999.99 and 5000.01)
        assertTrue(SmartRulesEngine.evaluate(baseNotification.copy(amount = 999.99), listOf(betweenRule)).matchedRuleIds.isEmpty())
        assertTrue(SmartRulesEngine.evaluate(baseNotification.copy(amount = 5000.01), listOf(betweenRule)).matchedRuleIds.isEmpty())

        // Inverted bounds (5000..1000) should not match anything (or must not crash)
        val invertedRule = betweenRule.copy(
            id = 21L,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.AMOUNT,
                    operator = ConditionOperator.BETWEEN,
                    value = "5000",
                    secondaryValue = "1000"
                )
            )
        )
        assertTrue(SmartRulesEngine.evaluate(baseNotification.copy(amount = 2500.0), listOf(invertedRule)).matchedRuleIds.isEmpty())
    }

    @Test
    fun tier2_timeBetweenMidnightWrapAround_matches2200To0600() {
        val lateNight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 45)
        }
        val earlyMorning = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 15)
        }
        val afternoon = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
        }

        val nightRule = SmartRule(
            id = 30L,
            name = "Night Owl",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.TIME,
                    operator = ConditionOperator.BETWEEN,
                    value = "22:00",
                    secondaryValue = "06:00"
                )
            ),
            actions = listOf(RuleAction(type = ActionType.APPEND_NOTE, noteText = "Ночная трата"))
        )

        val base = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 2000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "24/7 Store",
            cardLastFour = "4412",
            suggestedCategoryId = 1L,
            rawText = "Покупка 2000 ₸"
        )

        assertEquals(listOf(30L), SmartRulesEngine.evaluate(base.copy(timestamp = lateNight.timeInMillis), listOf(nightRule)).matchedRuleIds)
        assertEquals(listOf(30L), SmartRulesEngine.evaluate(base.copy(timestamp = earlyMorning.timeInMillis), listOf(nightRule)).matchedRuleIds)
        assertTrue(SmartRulesEngine.evaluate(base.copy(timestamp = afternoon.timeInMillis), listOf(nightRule)).matchedRuleIds.isEmpty())
    }

    @Test
    fun tier2_multipleMatchingRules_combinesNotesCategoryAndBlock() {
        val parsed = ParsedNotificationResult(
            bankBrand = BankBrand.FREEDOM,
            amount = 15000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Glovo Prime",
            cardLastFour = "4641",
            suggestedCategoryId = 4L,
            rawText = "Покупка Glovo Prime -15 000 ₸"
        )

        val rule1 = SmartRule(
            id = 40L,
            name = "Category & Note 1",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Glovo")),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 2L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Note A")
            ),
            priority = 1
        )
        val rule2 = SmartRule(
            id = 41L,
            name = "Note 2 & Block",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_OR_EQUAL, "15000")),
            actions = listOf(
                RuleAction(ActionType.APPEND_NOTE, noteText = "Note B"),
                RuleAction(ActionType.BLOCK_TRANSACTION)
            ),
            priority = 2
        )

        val result = SmartRulesEngine.evaluate(parsed, listOf(rule1, rule2))
        assertTrue(result.isBlocked)
        assertEquals(2L, result.overrideCategoryId)
        assertTrue(result.appendedNotes.contains("Note A"))
        assertTrue(result.appendedNotes.contains("Note B"))
        assertEquals(listOf(41L, 40L), result.matchedRuleIds)
    }

    @Test
    fun tier2_disabledRuleAndNotEqualsLessThanOperators_evaluatedAccurately() {
        val parsed = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 900.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Small Coffee",
            cardLastFour = "4412",
            suggestedCategoryId = 2L,
            rawText = "Покупка 900 ₸ Small Coffee"
        )

        // Disabled rule must NEVER match or block
        val disabledRule = SmartRule(
            id = 50L,
            name = "Disabled Block",
            isEnabled = false,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(ConditionType.BANK_NAME, ConditionOperator.EQUALS, "KASPI")
            ),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )

        // Active rule using NOT_EQUALS + LESS_THAN
        val activeRule = SmartRule(
            id = 51L,
            name = "Small Non-Halyk Purchase",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(ConditionType.BANK_NAME, ConditionOperator.NOT_EQUALS, "HALYK"),
                RuleCondition(ConditionType.AMOUNT, ConditionOperator.LESS_THAN, "1000")
            ),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 8L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Мелкая покупка")
            )
        )

        val result = SmartRulesEngine.evaluate(parsed, listOf(disabledRule, activeRule))
        assertFalse("Disabled rule must not block transaction", result.isBlocked)
        assertEquals(8L, result.overrideCategoryId)
        assertTrue(result.appendedNotes.contains("Мелкая покупка"))
        assertEquals(listOf(51L), result.matchedRuleIds)

        // Boundary: amount == 1000.0 must NOT match LESS_THAN 1000
        val boundaryResult = SmartRulesEngine.evaluate(parsed.copy(amount = 1000.0), listOf(disabledRule, activeRule))
        assertTrue(boundaryResult.matchedRuleIds.isEmpty())
        assertNull(boundaryResult.overrideCategoryId)
    }
}
