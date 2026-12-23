package app.dapter.finance.e2e.expressive.tier4

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.GoalEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.isDapterDarkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier4RealWorldJourneysE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var viewModel: MainViewModel
    private lateinit var chatViewModel: ChatViewModel

    private val bottomNavTags = listOf(
        "nav_tab_dashboard",
        "nav_tab_transactions",
        "nav_tab_analytics",
        "nav_tab_budgets",
        "nav_contextual_action_btn"
    )

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("dapter_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("finflow_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        val nowMs = System.currentTimeMillis()
        val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(nowMs))

        runBlocking {
            FinDatabase.ensureDatabaseInitialized(db)
            ExpressiveE2ETestHarness.sampleTransactions(nowMs).forEach { tx ->
                db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
            }
            ExpressiveE2ETestHarness.sampleBudgets(currentMonthKey).forEach { budget ->
                db.budgetDao().insertBudget(BudgetEntity.fromDomain(budget))
            }
            ExpressiveE2ETestHarness.sampleGoals(nowMs).forEach { goal ->
                db.goalDao().insertGoal(GoalEntity.fromDomain(goal))
            }
            ExpressiveE2ETestHarness.sampleRecurringRules(nowMs).forEach { rule ->
                db.recurringRuleDao().insertRule(RecurringRuleEntity.fromDomain(rule))
            }
            ExpressiveE2ETestHarness.sampleImpulseCooldowns(nowMs).forEach { cooldown ->
                db.impulseCooldownDao().insertCooldown(ImpulseCooldownEntity.fromDomain(cooldown))
            }
        }

        viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
        chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.closeTestResources(db, viewModel, chatViewModel)
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Composable
    private fun ReactiveJourneyHost(
        privacyMode: Boolean = false,
        onDarkState: ((Boolean) -> Unit)? = null
    ) {
        val themeConfig by viewModel.themeConfigState.collectAsState()
        val isDark = when (themeConfig.themeMode) {
            "DARK" -> true
            "LIGHT" -> false
            else -> isSystemInDarkTheme()
        }
        CompositionLocalProvider(LocalPrivacyModeEnabled provides privacyMode) {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = isDark,
                dynamicColor = themeConfig.useDynamicColor,
                language = themeConfig.appLanguage,
                headerConfig = themeConfig.headerConfig
            ) {
                onDarkState?.invoke(isDapterDarkTheme())
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
    }

    private fun waitForSeededUiState() {
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty() &&
                viewModel.uiState.value.accounts.isNotEmpty()
        }
        composeTestRule.waitForIdle()
    }

    // =========================================================================
    // Journey 1: Daily Expense & Budget Check
    // =========================================================================
    @Test
    fun t1_journey_dailyExpenseAndBudgetCheck() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveJourneyHost()
        }
        waitForSeededUiState()

        // 1. Dashboard overview check
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("1 187 400", substring = true)
        composeTestRule.onNodeWithTag("home_accounts_lazy_row").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // 2. Switch to Transactions & search
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.TRANSACTIONS, viewModel.uiState.value.currentTab)

        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_search_input").assertIsDisplayed().performTextInput("Magnum")
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.filteredTransactions.size == 1 &&
                viewModel.uiState.value.filteredTransactions.first().id == 2L
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_item_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_item_3").assertDoesNotExist()

        // 3. Clear search & filter via TransactionsFilterFabMenu -> QuickFilterBottomSheet (Category)
        composeTestRule.runOnIdle { viewModel.setSearchQuery("") }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.filteredTransactions.size >= 5
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_category").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Продукты").performClick()
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.selectedCategoryId == 1L
        }
        composeTestRule.onNodeWithContentDescription("Close").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transaction_item_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transaction_item_3").assertDoesNotExist()

        // 4. Open TransactionDetailView -> navigate back -> verify state intact
        composeTestRule.onNodeWithTag("transaction_item_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        composeTestRule.onNodeWithText("Magnum Daily").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNodeWithTag("detail_back_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(null, viewModel.uiState.value.selectedDetailTransaction)
        assertEquals(1L, viewModel.uiState.value.selectedCategoryId)
        composeTestRule.onNodeWithTag("transaction_item_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_transactions").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Journey 2: Quick Add & Transaction Creation
    // =========================================================================
    @Test
    fun t2_journey_quickAddAndTransactionCreation() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveJourneyHost()
        }
        waitForSeededUiState()

        // Verify initial total balance (1,187,400 KZT across 5 seeded accounts)
        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("1 187 400", substring = true)

        // 1. Open AddTransactionScreen from Dashboard contextual "+" button
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.ADD_TRANSACTION, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("add_tx_type_expense").assertIsDisplayed().performClick()

        // 2. Enter amount, select category & account, enter merchant, and save
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextInput("4500")
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_account_item_1").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("add_tx_merchant_input").performScrollTo().performTextInput("Galmart")

        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsEnabled().performClick()

        // 3. Wait for Room DB insertion & snackbar above bottom nav
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.any { it.merchant == "Galmart" && it.amount == 4_500.0 }
        }
        val expectedSnackbar = "Transaction saved (4500 ₸)"
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodes(hasText(expectedSnackbar), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = hasText(expectedSnackbar),
            label = "Transaction saved snackbar",
            bottomNavTags = bottomNavTags
        )

        // 4. Verify Dashboard balance decreased by 4,500 KZT (1,187,400 - 4,500 = 1,182,900)
        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("1 182 900", substring = true)

        // 5. Switch to Transactions tab and confirm new transaction appears in list
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Galmart").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Journey 3: Analytics Exploration & Monthly Recap
    // =========================================================================
    @Test
    fun t3_journey_analyticsExplorationAndMonthlyRecap() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveJourneyHost()
        }
        waitForSeededUiState()

        // 1. Switch to Analytics
        composeTestRule.onNodeWithTag("nav_tab_analytics").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.ANALYTICS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()

        // 2. Open month selector and select previous month, then return to current month
        val months = viewModel.uiState.value.sixMonthComparison
        assertTrue("Expected at least 2 months in sixMonthComparison", months.size >= 2)
        val prevMonth = months[months.size - 2]
        val currMonth = months.last()

        composeTestRule.onNodeWithTag("analytics_month_selector").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("${prevMonth.monthLabel} ${prevMonth.year}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(prevMonth.monthKey, viewModel.uiState.value.analyticsSelectedMonthKey)

        composeTestRule.onNodeWithTag("analytics_month_selector").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("${currMonth.monthLabel} ${currMonth.year}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(currMonth.monthKey, viewModel.uiState.value.analyticsSelectedMonthKey)

        // 3. Filter by account chip
        composeTestRule.onNodeWithTag("analytics_account_chip_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        // 4. Scroll to spending distribution card and toggle Categories <-> Subcategories
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("spending_distribution_card"))
        composeTestRule.onNodeWithTag("spending_distribution_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_mode_subcategories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("distribution_mode_categories").performClick()
        composeTestRule.waitForIdle()

        // 5. Scroll back to Monthly Recap banner & open MonthlyRecapScreen
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("open_monthly_recap_btn"))
        composeTestRule.onNodeWithTag("open_monthly_recap_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.MONTHLY_RECAP, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("monthly_recap_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_slide_net_balance").assertIsDisplayed()

        // 6. Toggle privacy mode and verify masked currency readout
        composeTestRule.onNodeWithTag("recap_private_mode_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("••••", substring = true).onFirst().assertIsDisplayed()

        // 7. Close Monthly Recap and verify Analytics restored cleanly
        composeTestRule.onNodeWithTag("recap_close_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.ANALYTICS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Journey 4: Budgets, Goals & Dialog Lifecycle
    // =========================================================================
    @Test
    fun t4_journey_budgetsGoalsAndDialogLifecycle() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveJourneyHost()
        }
        waitForSeededUiState()

        // 1. Switch to Budgets tab
        composeTestRule.onNodeWithTag("nav_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.BUDGETS, viewModel.uiState.value.currentTab)

        composeTestRule.onNodeWithTag("budgets_tab_goals").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_budgets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_calendar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_cooldown").assertIsDisplayed()

        // 2. Goals section -> open & submit AddGoalDialog
        composeTestRule.onNodeWithTag("add_goal_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("goal_dialog_title_field").performTextInput("Laptop Upgrade")
        composeTestRule.onNodeWithTag("goal_dialog_target_field").performTextInput("450000")
        composeTestRule.onNodeWithTag("goal_dialog_save_btn").performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.goals.any { it.title == "Laptop Upgrade" && it.targetAmount == 450_000.0 }
        }
        composeTestRule.waitForIdle()

        // 3. Budgets section -> open & submit AddBudgetDialog
        composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_budget_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Set Category Budget").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction() and hasText("Monthly Limit (₸)")).performTextInput("75000")
        composeTestRule.onNodeWithText("Save Budget").performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.budgets.any { it.amountLimit == 75_000.0 }
        }
        composeTestRule.waitForIdle()

        // 4. Calendar section check
        composeTestRule.onNodeWithTag("budgets_tab_calendar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscription_calendar_section").assertIsDisplayed()

        // 5. Cooldown section -> open & submit AddImpulseCooldownDialog
        composeTestRule.onNodeWithTag("budgets_tab_cooldown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_impulse_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasSetTextAction() and hasText("Что хочешь купить?")).performTextInput("Coffee Machine")
        composeTestRule.onNode(hasSetTextAction() and hasText("Сумма (₸)")).performTextInput("120000")
        composeTestRule.onNodeWithText("Заморозить").performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.pendingImpulseCooldowns.any {
                it.title == "Coffee Machine" && it.targetAmount == 120_000.0
            }
        }
        composeTestRule.waitForIdle()

        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Journey 5: Settings Personalization & Live Theme/Locale Switch
    // =========================================================================
    @Test
    fun t5_journey_settingsPersonalizationAndLiveThemeLocaleSwitch() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.KAZAKH)
        viewModel.setDynamicColor(false)
        viewModel.setShowNavLabels(true)

        var resolvedDarkTheme = false

        composeTestRule.setContent {
            ReactiveJourneyHost { isDark ->
                resolvedDarkTheme = isDark
            }
        }
        waitForSeededUiState()

        // 1. Open Settings from Dashboard top profile avatar
        composeTestRule.onNodeWithTag("home_top_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        // 2. Step through languages: kk -> ru -> en
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("lang_kk"))
        composeTestRule.onNodeWithTag("lang_kk").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.KAZAKH, viewModel.themeConfigState.value.appLanguage)

        composeTestRule.onNodeWithTag("lang_ru").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.RUSSIAN, viewModel.themeConfigState.value.appLanguage)

        composeTestRule.onNodeWithTag("lang_en").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.ENGLISH, viewModel.themeConfigState.value.appLanguage)

        // 3. Toggle Dark mode, Dynamic Color, Nav Labels, and Header Typography preset
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("dark_mode_card"))
        composeTestRule.onNodeWithTag("adaptive_color_switch").performClick()
        composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("settings_categories_card"))
        composeTestRule.onNodeWithTag("show_nav_labels_switch").performClick()
        composeTestRule.runOnIdle {
            viewModel.updateHeaderTypographyConfig(HeaderTypographyConfig.LOUD)
        }
        composeTestRule.waitForIdle()

        // 4. Return to Dashboard & verify dark theme, English locale, hidden nav labels, and LOUD preset
        composeTestRule.onNodeWithTag("settings_back_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)

        assertTrue(resolvedDarkTheme)
        assertEquals("DARK", viewModel.themeConfigState.value.themeMode)
        assertTrue(viewModel.themeConfigState.value.useDynamicColor)
        assertEquals(AppLanguage.ENGLISH, viewModel.themeConfigState.value.appLanguage)
        assertEquals(HeaderTypographyConfig.LOUD, viewModel.themeConfigState.value.headerConfig)
        assertFalse(viewModel.uiState.value.userProfile.showNavLabels)

        composeTestRule.onNodeWithText("Total Balance", ignoreCase = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithText("Overview").assertDoesNotExist()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Journey 6: AI Chat & Modal Bottom Sheets Flow
    // =========================================================================
    @Test
    fun t6_journey_aiChatAndModalBottomSheetsFlow() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveJourneyHost()
        }
        waitForSeededUiState()

        // 1. Open AI Chat via FAB & send prompt
        composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.AI_CHAT, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()

        val prompt = "Analyze my monthly food spend"
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput(prompt)
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodesWithText(prompt).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST).assertIsDisplayed()
        composeTestRule.onNodeWithText(prompt).assertIsDisplayed()

        // 2. Open CloudProviderSettingsSheet, switch provider & save
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertDoesNotExist()

        // 3. Navigate back from AI Chat -> switch to Transactions -> exercise FAB Menu & QuickFilterBottomSheet
        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)

        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.onNodeWithTag("fab_menu_item_search").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_filter_search_input").performTextInput("Magnum")
        composeTestRule.waitForIdle()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNodeWithContentDescription("Close").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { viewModel.setSearchQuery("") }
        composeTestRule.waitForIdle()

        // 4. Open & save via RapidTransactionBottomSheet with deterministic animator scale = 0f
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        composeTestRule.runOnIdle { viewModel.toggleQuickAddSheet(true) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed().performTextInput("2800")
        composeTestRule.onNodeWithTag("rapid_merchant_input").assertIsDisplayed().performTextInput("Matcha")
        composeTestRule.onNodeWithTag("rapid_save_btn").performScrollTo().performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.any { it.merchant == "Matcha" && it.amount == 2_800.0 }
        }
        val quickAddSnackbar = hasText("Quick added", substring = true)
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodes(quickAddSnackbar, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = quickAddSnackbar,
            label = "Quick added snackbar",
            bottomNavTags = bottomNavTags
        )
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }
}
