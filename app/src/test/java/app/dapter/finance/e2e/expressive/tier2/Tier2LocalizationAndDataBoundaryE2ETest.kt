package app.dapter.finance.e2e.expressive.tier2

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextStyle
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.components.CloudProviderSettingsSheet
import app.dapter.finance.presentation.components.AnimatedKztAmount
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.components.computeStepAutoSizeFontSize
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.EditProfileDialog
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.TransactionsFilterFabMenu
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.CategoriesScreen
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.screens.DebtsScreen
import app.dapter.finance.presentation.screens.InboxZeroSwipeContent
import app.dapter.finance.presentation.screens.ParserRulesScreen
import app.dapter.finance.presentation.screens.SettingsScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.AnalyticsTabState
import app.dapter.finance.presentation.viewmodel.BudgetsTabState
import app.dapter.finance.presentation.viewmodel.DashboardTabState
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.toAnalyticsTabState
import app.dapter.finance.presentation.viewmodel.toBudgetsTabState
import app.dapter.finance.presentation.viewmodel.toDashboardTabState
import app.dapter.finance.presentation.viewmodel.toTransactionsTabState
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.createRoundedNumberTextStyle
import app.dapter.finance.ui.theme.tabularMoney
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier2LocalizationAndDataBoundaryE2ETest {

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
    @Config(qualifiers = "w360dp-h800dp")
    fun t1_localization_allLanguages_bottomNavLongestLabelsNoClip() {
        var language by mutableStateOf(AppLanguage.KAZAKH)
        var currentTab by mutableStateOf(NavTab.DASHBOARD)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = language) {
                ExpressiveBottomNav(
                    currentTab = currentTab,
                    onTabSelect = { currentTab = it },
                    showNavLabels = true
                )
            }
        }

        listOf(AppLanguage.KAZAKH, AppLanguage.RUSSIAN, AppLanguage.ENGLISH).forEach { lang ->
            val strings = AppStrings(lang)
            composeTestRule.runOnIdle { language = lang }

            val tabLabels = listOf(
                Triple(NavTab.DASHBOARD, strings.navBarOverview, strings.navOverview),
                Triple(NavTab.TRANSACTIONS, strings.navBarTransactions, strings.navTransactions),
                Triple(NavTab.ANALYTICS, strings.navBarAnalytics, strings.navAnalytics),
                Triple(NavTab.BUDGETS, strings.navBarBudgets, strings.navBudgets)
            )
            tabLabels.forEach { (tab, shortLabel, fullTitle) ->
                composeTestRule.runOnIdle { currentTab = tab }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithText(shortLabel).assertIsDisplayed()
                composeTestRule.onNodeWithContentDescription(fullTitle).assertIsDisplayed()
                ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
                ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            }
        }
    }

    @Test
    fun t2_localization_allLanguages_primaryHeadersAndSectionsRender() {
        val baseState = ExpressiveE2ETestHarness.sampleMainUiState()
        var language by mutableStateOf(AppLanguage.KAZAKH)
        var screenIdx by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = language) {
                when (screenIdx) {
                    0 -> DashboardScreen(
                        state = baseState.copy(userProfile = baseState.userProfile.copy(appLanguage = language.code))
                            .toDashboardTabState(),
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                    1 -> TransactionsScreen(
                        state = baseState.toTransactionsTabState(),
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                    else -> BudgetsScreen(
                        state = baseState.copy(goals = emptyList()).toBudgetsTabState(),
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {}
                    )
                }
            }
        }

        listOf(AppLanguage.KAZAKH, AppLanguage.RUSSIAN, AppLanguage.ENGLISH).forEach { lang ->
            val strings = AppStrings(lang)

            // Dashboard
            composeTestRule.runOnIdle {
                language = lang
                screenIdx = 0
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.totalBalance.uppercase()).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.accountsAndCards.uppercase()).assertIsDisplayed()
            composeTestRule.onNodeWithTag("dashboard_lazy_column")
                .performScrollToNode(hasText(strings.recentActivity))
            composeTestRule.onNodeWithText(strings.recentActivity).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            // Transactions
            composeTestRule.runOnIdle { screenIdx = 1 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.navTransactions).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            // Budgets
            composeTestRule.runOnIdle { screenIdx = 2 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.navBudgets).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.tabGoals).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.tabLimits).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.noGoalsTitle).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        }
    }

    @Test
    fun t3_localization_allLanguages_settingsAndChatAndDialogsRender() {
        val baseState = ExpressiveE2ETestHarness.sampleMainUiState()
        var language by mutableStateOf(AppLanguage.KAZAKH)
        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = language) {
                when (step) {
                    0 -> SettingsScreen(
                        state = baseState.copy(userProfile = baseState.userProfile.copy(appLanguage = language.code)),
                        onDeleteAllData = {},
                        onToggleDynamicColor = {},
                        onEditProfileClick = {},
                        onNavigateTab = {}
                    )
                    1 -> ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.CPU,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {}
                    )
                    2 -> CustomDateRangeDialog(
                        onDismiss = {},
                        onConfirmRange = { _, _ -> }
                    )
                    3 -> EditProfileDialog(
                        currentProfile = UserProfile(name = "Alikhan"),
                        onDismiss = {},
                        onSaveName = {},
                        onSavePhotoUri = {},
                        onSelectAvatarPreset = {}
                    )
                    else -> CloudProviderSettingsSheet(
                        initialSettings = AiCloudSettings(),
                        onSaveSettings = {},
                        onClearApiKey = {},
                        onDismiss = {}
                    )
                }
            }
        }

        listOf(AppLanguage.KAZAKH, AppLanguage.RUSSIAN, AppLanguage.ENGLISH).forEach { lang ->
            val strings = AppStrings(lang)

            composeTestRule.runOnIdle {
                language = lang
                step = 0
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
            composeTestRule.onNodeWithTag("lang_kk").assertIsDisplayed()
            composeTestRule.onNodeWithTag("lang_ru").assertIsDisplayed()
            composeTestRule.onNodeWithTag("lang_en").assertIsDisplayed()
            composeTestRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("settings_categories_card"))
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.runOnIdle { step = 1 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.aiChatTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.aiWelcomeTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.aiQuickPrompts.first().first).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.runOnIdle { step = 2 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.days30).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.applyWord).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.runOnIdle { step = 3 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.editProfileTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.btnSave).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.runOnIdle { step = 4 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(strings.aiSettingsTitle).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.btnSaveSettings).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }
    }

    @Test
    fun t4_emptyState_primaryScreens_dashboardTransactionsAnalyticsBudgets() {
        val emptyState = MainUiState(
            accounts = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            goals = emptyList(),
            budgets = emptyList(),
            recurringRules = emptyList()
        )
        val strings = AppStrings(AppLanguage.ENGLISH)

        var darkMode by mutableStateOf(false)
        var screenIdx by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = darkMode,
                language = AppLanguage.ENGLISH
            ) {
                when (screenIdx) {
                    0 -> DashboardScreen(
                        state = emptyState.toDashboardTabState(),
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                    1 -> TransactionsScreen(
                        state = emptyState.toTransactionsTabState(),
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                    2 -> AnalyticsScreen(state = emptyState.toAnalyticsTabState())
                    else -> BudgetsScreen(
                        state = emptyState.toBudgetsTabState(),
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {}
                    )
                }
            }
        }

        listOf(false, true).forEach { isDark ->
            composeTestRule.runOnIdle {
                darkMode = isDark
                screenIdx = 0
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("0 ₸")
            composeTestRule.onNodeWithTag("dashboard_lazy_column")
                .performScrollToNode(hasText(strings.noTransactionsYet))
            composeTestRule.onNodeWithText(strings.noTransactionsYet).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { screenIdx = 1 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("transactions_count_badge").assertTextContains("0")
            composeTestRule.onNodeWithText(strings.noTransactionsFound).assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.tapToAddTx).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { screenIdx = 2 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
            composeTestRule.onAllNodesWithText("0 ₸").onFirst().assertIsDisplayed()
            composeTestRule.onNodeWithTag("analytics_screen")
                .performScrollToNode(hasText("Пока не обнаружено частых мелких трат"))
            composeTestRule.onNodeWithText("Пока не обнаружено частых мелких трат").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { screenIdx = 3 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.noGoalsTitle).assertIsDisplayed()
            composeTestRule.onNodeWithTag("empty_create_goal_btn").assertIsDisplayed()
            composeTestRule.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasText(strings.noBudgetsDesc))
            composeTestRule.onNodeWithText(strings.noBudgetsDesc).assertIsDisplayed()
            composeTestRule.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasText(strings.recurringSubtitle))
            composeTestRule.onNodeWithText(strings.recurringSubtitle).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }
    }

    @Test
    fun t5_emptyState_secondaryScreens_categoriesDebtsParserRulesInboxZeroChat() {
        val emptyState = MainUiState(
            accounts = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            debts = emptyList(),
            customParserRules = emptyList()
        )
        val strings = AppStrings(AppLanguage.ENGLISH)
        var screenIdx by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (screenIdx) {
                    0 -> CategoriesScreen(
                        state = emptyState,
                        onBack = {},
                        onAddCategoryClick = {},
                        onEditCategoryClick = {},
                        onDeleteCategory = {},
                        onAddKeyword = { _, _ -> },
                        onRemoveKeyword = { _, _ -> },
                        onBulkUpdateCategory = { _, _ -> }
                    )
                    1 -> DebtsScreen(
                        state = emptyState,
                        onBack = {},
                        initialDebts = emptyList()
                    )
                    2 -> ParserRulesScreen(
                        onBack = {},
                        state = emptyState,
                        rules = emptyList()
                    )
                    3 -> InboxZeroSwipeContent(
                        transactions = emptyList(),
                        categories = emptyList(),
                        onConfirm = {},
                        onChange = { _, _ -> },
                        onExclude = {},
                        onClose = {}
                    )
                    else -> ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.CPU,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {}
                    )
                }
            }
        }

        // 0: CategoriesScreen empty grid
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // 1: DebtsScreen empty Lent & Borrowed tabs
        composeTestRule.runOnIdle { screenIdx = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Вам никто не должен").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Вы никому не должны").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        // 2: ParserRulesScreen empty rules card
        composeTestRule.runOnIdle { screenIdx = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("rules_empty_state"))
        composeTestRule.onNodeWithTag("rules_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("Нет сохранённых правил").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        // 3: InboxZeroSwipeContent completion empty state
        composeTestRule.runOnIdle { screenIdx = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("🎉 Inbox Zero!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_close_btn").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        // 4: ChatScreenContent empty welcome card
        composeTestRule.runOnIdle { screenIdx = 4 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.aiWelcomeTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.aiWelcomeBody).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.QUICK_PROMPTS).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t6_dataBoundary_zeroBalancesAndZeroPercentSavingsAndBudgets() {
        val categories = ExpressiveE2ETestHarness.sampleCategories().take(1)
        val zeroDashboard = DashboardTabState(
            userProfile = UserProfile(name = "Alikhan"),
            totalBalance = 0.0,
            monthlyIncome = 0.0,
            monthlyExpense = 0.0,
            monthlyNetFlow = 0.0,
            savingsRate = 0.0
        )
        val zeroBudget = Budget(
            id = 1L,
            categoryId = categories.first().id,
            amountLimit = 120_000.0,
            rolloverAmount = 0.0,
            monthKey = ExpressiveE2ETestHarness.DEFAULT_MONTH_KEY
        )
        val zeroBudgetsState = BudgetsTabState(
            categories = categories,
            budgets = listOf(zeroBudget),
            categorySpendingMap = mapOf(categories.first().id to 0.0)
        )

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    DashboardScreen(
                        state = zeroDashboard,
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                } else {
                    BudgetsScreen(
                        state = zeroBudgetsState,
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("0 ₸")
        composeTestRule.onNodeWithTag("home_hero_trend_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("+0%").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("0%").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 of 120 000 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t7_dataBoundary_negativeBalancesAndNegativeNetFlowDisplay() {
        val negativeAccount = Account(
            id = 10L,
            name = "Overdraft Card",
            type = AccountType.CREDIT_CARD,
            balance = -1_250_000.75,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635",
            lastFourDigits = "9901"
        )
        val dashboardState = DashboardTabState(
            userProfile = UserProfile(name = "Alikhan"),
            totalBalance = -1_250_000.75,
            monthlyIncome = 100_000.0,
            monthlyExpense = 350_000.0,
            monthlyNetFlow = -250_000.0,
            savingsRate = -25.0,
            accounts = listOf(negativeAccount)
        )
        val analyticsState = AnalyticsTabState(
            userProfile = UserProfile(name = "Alikhan"),
            accounts = listOf(negativeAccount),
            categories = ExpressiveE2ETestHarness.sampleCategories(),
            totalBalance = -1_250_000.75,
            monthlyIncome = 100_000.0,
            monthlyExpense = 350_000.0,
            savingsRate = -25.0
        )

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    DashboardScreen(
                        state = dashboardState,
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                } else {
                    AnalyticsScreen(state = analyticsState)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("-1 250 001 ₸")
        composeTestRule.onNodeWithText("-25%").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_card_${negativeAccount.id}").assertIsDisplayed()
        // Account balance must preserve negative sign when balance < 0
        composeTestRule.onNode(
            hasTestTag("account_card_${negativeAccount.id}") and hasText("-1 250", substring = true)
        ).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasText("CASH FLOW HEATMAP"))
        composeTestRule.onNodeWithText("CASH FLOW HEATMAP").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun t8_dataBoundary_hugeKztBalances999MillionNoClipOrEllipsisCrash() {
        val hugeAmount = 999_999_999.99
        val hugeAccount = Account(
            id = 20L,
            name = "Treasury",
            type = AccountType.SAVINGS,
            balance = hugeAmount,
            currency = "KZT",
            bankBrand = BankBrand.HALYK,
            colorHex = "#008248",
            lastFourDigits = "8888"
        )
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val hugeTx = Transaction(
            id = 99L,
            accountId = hugeAccount.id,
            amount = hugeAmount,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = categories.first().id,
            merchant = "Enterprise Asset",
            timestamp = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS
        )

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> DashboardScreen(
                        state = MainUiState(
                            accounts = listOf(hugeAccount),
                            categories = categories,
                            transactions = listOf(hugeTx)
                        ).toDashboardTabState(),
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                    1 -> TransactionsScreen(
                        state = MainUiState(
                            accounts = listOf(hugeAccount),
                            categories = categories,
                            transactions = listOf(hugeTx)
                        ).toTransactionsTabState(),
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                    2 -> TransactionDetailView(
                        transaction = hugeTx,
                        category = categories.first(),
                        account = hugeAccount,
                        toAccount = null,
                        onBack = {},
                        onDelete = {}
                    )
                    else -> AnalyticsScreen(
                        state = MainUiState(
                            accounts = listOf(hugeAccount),
                            categories = categories,
                            transactions = listOf(hugeTx)
                        ).toAnalyticsTabState()
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Dashboard hero rounds 999_999_999.99 -> "1 000 000 000 ₸"
        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertTextContains("1 000 000 000 ₸")
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("999,999,999.99", substring = true).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("999 999 999.99", substring = true).onFirst().assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t9_dataBoundary_multiCurrencyAccountsAndTransactionsKztUsdEurRub() {
        val multiAccounts = listOf(
            Account(1L, "Kaspi KZT", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635"),
            Account(2L, "Freedom USD", AccountType.DEBIT_CARD, 1_000.0, "USD", BankBrand.FREEDOM, "#00A887"),
            Account(3L, "Halyk EUR", AccountType.DEBIT_CARD, 500.0, "EUR", BankBrand.HALYK, "#008248"),
            Account(4L, "Forte RUB", AccountType.DEBIT_CARD, 25_000.0, "RUB", BankBrand.FORTE, "#7C3AED")
        )
        val rates = CurrencyRateService.DEFAULT_RATES
        val expectedTotalKzt = 100_000.0 +
            1_000.0 * (rates["USD"] ?: 495.0) +
            500.0 * (rates["EUR"] ?: 535.0) +
            25_000.0 * (rates["RUB"] ?: 5.30)
        assertEquals(
            expectedTotalKzt,
            MainUiStateCalculations.computeTotalBalance(multiAccounts, rates),
            0.01
        )

        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val now = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS
        val multiTxs = listOf(
            Transaction(1L, 1L, amount = 12_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Magnum KZT", timestamp = now),
            Transaction(2L, 2L, amount = 100.0, currency = "USD", type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Cloud Host USD", timestamp = now - 60_000L),
            Transaction(3L, 3L, amount = 80.0, currency = "EUR", type = TransactionType.EXPENSE, categoryId = 3L, merchant = "Rail Pass EUR", timestamp = now - 120_000L),
            Transaction(4L, 4L, amount = 2_500.0, currency = "RUB", type = TransactionType.EXPENSE, categoryId = 4L, merchant = "Book Store RUB", timestamp = now - 180_000L)
        )
        val uiState = MainUiState(
            accounts = multiAccounts,
            transactions = multiTxs,
            categories = categories,
            exchangeRates = rates
        )

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> DashboardScreen(
                        state = uiState.toDashboardTabState(),
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                    1 -> TransactionsScreen(
                        state = uiState.toTransactionsTabState(),
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                    2 -> TransactionDetailView(
                        transaction = multiTxs[1],
                        category = categories[1],
                        account = multiAccounts[1],
                        toAccount = null,
                        exchangeRates = rates,
                        onBack = {},
                        onDelete = {}
                    )
                    else -> AnalyticsScreen(state = uiState.toAnalyticsTabState())
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_card_2").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("$100", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("80 €", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2 500 ₽", substring = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("≈ ", substring = true).onFirst().assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("-$100", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("≈ 49 500 ₸", substring = true).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_account_chip_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_account_chip_2").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t10_dataBoundary_budgetProgressBoundaries_0_100_and_150PercentOverspent() {
        val categories = ExpressiveE2ETestHarness.sampleCategories().take(3)
        val monthKey = ExpressiveE2ETestHarness.DEFAULT_MONTH_KEY
        val budgets = listOf(
            Budget(id = 1L, categoryId = categories[0].id, amountLimit = 100_000.0, rolloverAmount = 0.0, monthKey = monthKey),
            Budget(id = 2L, categoryId = categories[1].id, amountLimit = 100_000.0, rolloverAmount = 0.0, monthKey = monthKey),
            Budget(id = 3L, categoryId = categories[2].id, amountLimit = 100_000.0, rolloverAmount = 0.0, monthKey = monthKey)
        )
        val spendingMap = mapOf(
            categories[0].id to 0.0,
            categories[1].id to 100_000.0,
            categories[2].id to 150_000.0
        )
        val goals = listOf(
            Goal(id = 1L, title = "Zero Goal", targetAmount = 500_000.0, currentAmount = 0.0),
            Goal(id = 2L, title = "Overfunded Goal", targetAmount = 500_000.0, currentAmount = 600_000.0)
        )
        val tabState = BudgetsTabState(
            categories = categories,
            budgets = budgets,
            categorySpendingMap = spendingMap,
            goals = goals,
            totalGoalsTarget = 1_000_000.0,
            totalGoalsCurrent = 600_000.0,
            overallGoalsProgress = 0.6f
        )

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                BudgetsScreen(
                    state = tabState,
                    onAddBudgetClick = {},
                    onDeleteBudget = {},
                    onAddRecurringClick = {},
                    onExecuteRecurring = {},
                    onDeleteRecurring = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Goal progress boundaries: 0% and clamped 100%
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("goal_card_1")) and hasText("0%")).assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Overfunded Goal"))
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("goal_card_2")) and hasText("100%")).assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("budgets_tab_budgets"))

        // Switch to Budgets section and verify 0%, 100%, 150% (clamped to 100% + Over by 50 000 ₸)
        composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("0 of 100 000 ₸").assertIsDisplayed()
        composeTestRule.onNodeWithText("100 000 of 100 000 ₸").assertIsDisplayed()
        composeTestRule.onNodeWithText("150 000 of 100 000 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        val overspentCatName = AppStrings(AppLanguage.ENGLISH).localizeCategory(categories[2].name)
        composeTestRule.onNodeWithText(overspentCatName).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("expanded_budget_detail_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Over by 50 000 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t11_typography_tnumTabularNumeralsEnforcedOnMonetaryDisplays() {
        var typography: Typography? = null
        var amount by mutableStateOf(0.0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                typography = MaterialTheme.typography
                AnimatedKztAmount(
                    amount = amount,
                    style = MaterialTheme.typography.displaySmall
                )
            }
        }
        composeTestRule.waitForIdle()

        val t = requireNotNull(typography)
        val styles = listOf(
            t.displayLarge, t.displayMedium, t.displaySmall,
            t.headlineLarge, t.headlineMedium, t.headlineSmall,
            t.titleLarge, t.titleMedium, t.titleSmall,
            t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall,
            t.displayLargeEmphasized, t.displayMediumEmphasized, t.displaySmallEmphasized,
            t.headlineLargeEmphasized, t.headlineMediumEmphasized, t.headlineSmallEmphasized,
            t.titleLargeEmphasized, t.titleMediumEmphasized, t.titleSmallEmphasized,
            t.bodyLargeEmphasized, t.bodyMediumEmphasized, t.bodySmallEmphasized,
            t.labelLargeEmphasized, t.labelMediumEmphasized, t.labelSmallEmphasized
        )
        assertEquals(30, styles.size)
        styles.forEach { style ->
            assertNotNull(style.fontFeatureSettings)
            assertTrue(style.fontFeatureSettings!!.contains("tnum"))
        }

        val tabular = TextStyle.Default.tabularMoney()
        assertEquals("tnum", tabular.fontFeatureSettings)

        val roundedNumber = createRoundedNumberTextStyle()
        assertEquals("tnum", roundedNumber.fontFeatureSettings)
        assertEquals(GoogleSansFlexFontFamily, roundedNumber.fontFamily)

        assertTrue(computeStepAutoSizeFontSize(34f, "0 ₸".length) >= 14f)
        assertTrue(computeStepAutoSizeFontSize(34f, "999 999 999 ₸".length) >= 14f)

        composeTestRule.onNodeWithText("0 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        composeTestRule.runOnIdle { amount = 999_999_999.0 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("999 999 999 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t12_localization_longCustomUserAndCategoryAndMerchantNamesNoOverflow() {
        val longName = "Мұхаммед-Қайрат Әбдірахманұлы"
        val longCat = Category(
            id = 50L,
            name = "Қаржылық операциялар және халықаралық аударымдар",
            iconName = "shopping_cart",
            colorHex = "#3B76EF",
            type = TransactionType.EXPENSE
        )
        val longMerchant = "Халықаралық супермаркеттер желісі Алматы-Орталық"
        val longGoal = Goal(
            id = 50L,
            title = "Жазғы отбасылық саяхат пен білім беру қорына арналған жинақ",
            targetAmount = 2_000_000.0,
            currentAmount = 450_000.0
        )
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val tx = Transaction(
            id = 50L,
            accountId = accounts.first().id,
            amount = 42_500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = longCat.id,
            merchant = longMerchant,
            timestamp = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS
        )
        val uiState = MainUiState(
            userProfile = UserProfile(name = longName, appLanguage = AppLanguage.KAZAKH.code),
            accounts = accounts,
            categories = listOf(longCat),
            transactions = listOf(tx),
            goals = listOf(longGoal)
        )

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.KAZAKH) {
                when (step) {
                    0 -> DashboardScreen(
                        state = uiState.toDashboardTabState(),
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {}
                    )
                    1 -> TransactionsScreen(
                        state = uiState.toTransactionsTabState(),
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                    2 -> BudgetsScreen(
                        state = uiState.toBudgetsTabState(),
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {}
                    )
                    else -> AddTransactionDialog(
                        accounts = accounts,
                        categories = listOf(longCat),
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_header_greeting").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_item_${tx.id}").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(longGoal.title).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t13_localization_fabMenuAndQuickFilterSheetTrilingual() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        var language by mutableStateOf(AppLanguage.KAZAKH)
        var showSheet by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = language) {
                if (!showSheet) {
                    TransactionsFilterFabMenu(
                        onCategoryClick = {},
                        onSearchClick = {},
                        onDateClick = {},
                        onAccountClick = {},
                        onAutoCategorizeClick = {}
                    )
                } else {
                    QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = null,
                        selectedCategoryId = null,
                        selectedDateRange = DateRangeFilter.ALL_TIME,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        onOpenCustomDateRange = {}
                    )
                }
            }
        }

        listOf(AppLanguage.KAZAKH, AppLanguage.RUSSIAN, AppLanguage.ENGLISH).forEach { lang ->
            val strings = AppStrings(lang)
            composeTestRule.runOnIdle {
                language = lang
                showSheet = false
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
            listOf(
                "fab_menu_item_category",
                "fab_menu_item_search",
                "fab_menu_item_date",
                "fab_menu_item_account",
                "fab_menu_item_autocategorize"
            ).forEach { composeTestRule.onNodeWithTag(it).assertIsDisplayed() }
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.runOnIdle { showSheet = true }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
            composeTestRule.onNodeWithTag("quick_filter_search_input").assertIsDisplayed()
            composeTestRule.onNodeWithText(strings.allTime).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }
    }
}
