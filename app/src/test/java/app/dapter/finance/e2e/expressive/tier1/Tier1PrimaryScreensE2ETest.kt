package app.dapter.finance.e2e.expressive.tier1

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.DashboardTabState
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.toAnalyticsTabState
import app.dapter.finance.presentation.viewmodel.toBudgetsTabState
import app.dapter.finance.presentation.viewmodel.toDashboardTabState
import app.dapter.finance.presentation.viewmodel.toTransactionsTabState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w600dp-h1400dp")
class Tier1PrimaryScreensE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Test
    fun t1_dashboardScreen_rendersHeroAccountsAndRecentActivityInLightAndDarkMode() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val goals = ExpressiveE2ETestHarness.sampleGoals()
        val tabState = MainUiState(
            accounts = accounts,
            categories = categories,
            transactions = txs,
            goals = goals,
            userProfile = UserProfile(name = "Alikhan")
        ).toDashboardTabState()

        var darkMode by mutableStateOf(false)
        var selectedAccountId: Long? = null
        var clickedTx: Transaction? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = darkMode,
                language = AppLanguage.ENGLISH
            ) {
                DashboardScreen(
                    state = tabState,
                    onAccountSelect = { selectedAccountId = it },
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {},
                    onTransactionClick = { clickedTx = it }
                )
            }
        }

        listOf(false, true).forEach { isDark ->
            composeTestRule.runOnIdle { darkMode = isDark }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("dashboard_header_greeting").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_top_profile_avatar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_hero_balance_amount").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_income_subcard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_expense_subcard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_accounts_lazy_row").assertIsDisplayed()
            composeTestRule.onNodeWithTag("account_card_${accounts.first().id}").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }

        composeTestRule.onNodeWithTag("account_card_${accounts.first().id}").performClick()
        assertEquals(accounts.first().id, selectedAccountId)

        val recentTx = tabState.recentTransactions.first()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_tx_item_${recentTx.id}"))
        composeTestRule.onNodeWithTag("dashboard_tx_item_${recentTx.id}").performClick()
        assertEquals(recentTx.id, clickedTx?.id)
    }

    @Test
    fun t2_dashboardScreen_collapsibleChartsAndPromoSlotRender() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val dist = listOf(
            CategoryDistributionItem(1L, "Продукты", "#00A887", "shopping_cart", 18_500.0, 74f, 1, 18_500.0),
            CategoryDistributionItem(2L, "Кафе", "#F57C00", "restaurant", 6_500.0, 26f, 1, 6_500.0)
        )
        val weekDays = (1..7).map { day ->
            CashFlowDay(
                dateString = "2026-11-${10 + day}",
                dayOfMonth = 10 + day,
                income = if (day == 1) 100_000.0 else 0.0,
                expense = day * 2_500.0,
                netFlow = -day * 2_500.0
            )
        }
        val tabState = DashboardTabState(
            userProfile = UserProfile(name = "Alikhan"),
            totalBalance = 462_400.0,
            monthlyIncome = 650_000.0,
            monthlyExpense = 25_000.0,
            monthlyNetFlow = 625_000.0,
            savingsRate = 96.0,
            accounts = accounts,
            categories = categories,
            transactions = txs,
            recentTransactions = txs,
            unreviewedCount = 3,
            currentMonthDistribution = dist,
            currentWeekDays = weekDays
        )
        var inboxZeroOpened = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                DashboardScreen(
                    state = tabState,
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {},
                    onOpenInboxZeroSwipe = { inboxZeroOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("promo_slot_inbox_zero").assertIsDisplayed().performClick()
        assertTrue(inboxZeroOpened)

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_cashflow_forecast_card"))
        composeTestRule.onNodeWithTag("dashboard_cashflow_forecast_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("home_category_donut_card"))
        composeTestRule.onNodeWithTag("home_category_donut_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_donut_canvas").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("home_weekly_rhythm_card"))
        composeTestRule.onNodeWithTag("home_weekly_rhythm_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_heatmap_card"))
        composeTestRule.onNodeWithTag("dashboard_heatmap_card").assertIsDisplayed()

        // Collapse donut chart and verify canvas disappears
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("collapse_toggle_home_donut_distribution"))
        composeTestRule.onNodeWithTag("collapse_toggle_home_donut_distribution").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_donut_canvas").assertDoesNotExist()
    }

    @Test
    fun t3_transactionsScreen_rendersListAndSearchFilterInteraction() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().take(2)

        var searchQuery by mutableStateOf("")
        var selectedCategoryId by mutableStateOf<Long?>(null)
        var clickedTx: Transaction? = null

        composeTestRule.setContent {
            val tabState = MainUiState(
                accounts = accounts,
                categories = categories,
                subcategories = subcategories,
                transactions = txs,
                searchQuery = searchQuery,
                selectedCategoryId = selectedCategoryId
            ).toTransactionsTabState()

            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                TransactionsScreen(
                    state = tabState,
                    onSearchChange = { searchQuery = it },
                    onSelectAccount = {},
                    onSelectCategory = { selectedCategoryId = it },
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onSelectTransaction = { clickedTx = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transactions_count_badge").assertTextContains("2")
        composeTestRule.onNodeWithTag("transaction_item_${txs.first().id}").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_search_input").assertIsDisplayed().performTextInput("Magnum")
        composeTestRule.waitForIdle()
        assertEquals("Magnum", searchQuery)

        composeTestRule.onNodeWithTag("transaction_item_${txs[1].id}").performClick()
        assertEquals(txs[1].id, clickedTx?.id)
    }

    @Test
    fun t4_transactionsScreen_opensDetailViewAndBackNavigates() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().take(2)
        val baseTabState = MainUiState(
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = txs
        ).toTransactionsTabState()

        var selectedDetail by mutableStateOf<Transaction?>(null)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                TransactionsScreen(
                    state = baseTabState.copy(selectedDetailTransaction = selectedDetail),
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onSelectTransaction = { selectedDetail = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transaction_item_${txs.first().id}").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_back_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(null, selectedDetail)
        composeTestRule.onNodeWithTag("transaction_item_${txs.first().id}").assertIsDisplayed()
    }

    @Test
    fun t5_transactionDetailView_standaloneDisplaysMetadataEditDeleteAndGroup() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val parentTx = txs[1]
        val childTx = txs[2]
        val category = categories.first { it.id == parentTx.categoryId }
        val account = accounts.first { it.id == parentTx.accountId }

        var backed = false
        var deletedTx: Transaction? = null
        var editedTx: Transaction? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = true,
                language = AppLanguage.ENGLISH
            ) {
                TransactionDetailView(
                    transaction = parentTx,
                    category = category,
                    account = account,
                    toAccount = null,
                    subcategories = subcategories,
                    groupedChildren = listOf(childTx),
                    onBack = { backed = true },
                    onDelete = { deletedTx = it },
                    onEdit = { editedTx = it },
                    onOpenAddToGroup = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_back_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_delete_button").assertIsDisplayed()
        composeTestRule.onAllNodesWithText(parentTx.merchant).onFirst().assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNodeWithTag("detail_edit_button").performClick()
        assertEquals(parentTx, editedTx)

        composeTestRule.onNodeWithTag("detail_delete_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete Transaction?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.waitForIdle()

        assertEquals(parentTx, deletedTx)
        assertTrue(backed)
    }

    @Test
    fun t6_analyticsScreen_monthSelectorAccountChipsAndDistributionToggle() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts().take(2)
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val months = listOf(
            MonthlyComparisonData("2026-10", "Oct", 2026, 95_000.0, 600_000.0, 505_000.0, false),
            MonthlyComparisonData("2026-11", "Nov", 2026, 125_050.0, 650_000.0, 524_950.0, true)
        )
        val tabState = MainUiState(
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = txs,
            analyticsSelectedMonthKey = "2026-11"
        ).toAnalyticsTabState().copy(
            currentMonthKey = "2026-11",
            sixMonthComparison = months
        )

        var selectedMonth: String? = null
        var recapOpened = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                AnalyticsScreen(
                    state = tabState,
                    onMonthSelected = { selectedMonth = it },
                    onOpenMonthlyRecap = { recapOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_month_selector").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Oct 2026").performClick()
        assertEquals("2026-10", selectedMonth)

        composeTestRule.onNodeWithTag("analytics_account_chip_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_account_chip_${accounts.first().id}").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("open_monthly_recap_btn").assertIsDisplayed().performClick()
        assertTrue(recapOpened)

        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("spending_distribution_card"))
        composeTestRule.onNodeWithTag("spending_distribution_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_mode_subcategories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("distribution_mode_categories").performClick()
        composeTestRule.waitForIdle()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t7_budgetsScreen_sectionPillsToggleAndActionCallbacks() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val goals = ExpressiveE2ETestHarness.sampleGoals()
        val budgets = ExpressiveE2ETestHarness.sampleBudgets()
        val rules = ExpressiveE2ETestHarness.sampleRecurringRules()
        val cooldowns = ExpressiveE2ETestHarness.sampleImpulseCooldowns()
        val tabState = MainUiState(
            categories = categories,
            goals = goals,
            budgets = budgets,
            recurringRules = rules,
            pendingImpulseCooldowns = cooldowns
        ).toBudgetsTabState()

        var darkMode by mutableStateOf(false)
        var addGoalClicked = false
        var contributeGoalId: Long? = null
        var addBudgetClicked = false
        var addImpulseClicked = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = darkMode,
                language = AppLanguage.ENGLISH
            ) {
                BudgetsScreen(
                    state = tabState,
                    onAddBudgetClick = { addBudgetClicked = true },
                    onDeleteBudget = {},
                    onAddRecurringClick = {},
                    onExecuteRecurring = {},
                    onDeleteRecurring = {},
                    onAddGoalClick = { addGoalClicked = true },
                    onContributeGoalClick = { contributeGoalId = it.id },
                    onAddImpulseClick = { addImpulseClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("budgets_tab_goals").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_budgets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_calendar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budgets_tab_cooldown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("add_goal_btn").performClick()
        assertTrue(addGoalClicked)

        composeTestRule.onNodeWithTag("goal_contribute_btn_${goals.first().id}").performClick()
        assertEquals(goals.first().id, contributeGoalId)

        // Toggle Budgets section in dark mode
        composeTestRule.runOnIdle { darkMode = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_budget_btn").assertIsDisplayed().performClick()
        assertTrue(addBudgetClicked)

        // Calendar section
        composeTestRule.onNodeWithTag("budgets_tab_calendar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscription_calendar_section").assertIsDisplayed()

        // Cooldown section
        composeTestRule.onNodeWithTag("budgets_tab_cooldown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_impulse_btn").assertIsDisplayed().performClick()
        assertTrue(addImpulseClicked)

        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }
}
