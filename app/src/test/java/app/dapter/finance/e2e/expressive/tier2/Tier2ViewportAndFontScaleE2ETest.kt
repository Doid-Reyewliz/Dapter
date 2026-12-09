package app.dapter.finance.e2e.expressive.tier2

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.components.ExpressiveAlertDialog
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.EditProfileDialog
import app.dapter.finance.presentation.dialogs.GroupTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.RapidTransactionBottomSheet
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.CategoriesScreen
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.screens.DebtsScreen
import app.dapter.finance.presentation.screens.ParserRulesScreen
import app.dapter.finance.presentation.screens.SettingsScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.toAnalyticsTabState
import app.dapter.finance.presentation.viewmodel.toBudgetsTabState
import app.dapter.finance.presentation.viewmodel.toDashboardTabState
import app.dapter.finance.presentation.viewmodel.toTransactionsTabState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier2ViewportAndFontScaleE2ETest {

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
    fun t1_fontScale_1_0_and_1_5_and_2_0_bottomNavWithLabelsNoClipOrOverlap() {
        var fontScale by mutableStateOf(1.0f)
        var currentTab by mutableStateOf(NavTab.DASHBOARD)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                ExpressiveBottomNav(
                    currentTab = currentTab,
                    onTabSelect = { currentTab = it },
                    showNavLabels = true
                )
            }
        }

        val tabs = listOf(
            NavTab.DASHBOARD to "nav_tab_dashboard",
            NavTab.TRANSACTIONS to "nav_tab_transactions",
            NavTab.ANALYTICS to "nav_tab_analytics",
            NavTab.BUDGETS to "nav_tab_budgets"
        )

        listOf(1.0f, 1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle { fontScale = scale }
            tabs.forEach { (tab, tag) ->
                composeTestRule.runOnIdle { currentTab = tab }
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
                composeTestRule.onNodeWithTag("nav_contextual_action_btn").assertIsDisplayed()
                ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
                ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            }
        }
    }

    @Test
    fun t2_fontScale_1_5_and_2_0_dashboardHeroAndBentoNoClipOrOverlap() {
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

        var fontScale by mutableStateOf(1.5f)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                DashboardScreen(
                    state = tabState,
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {}
                )
            }
        }

        listOf(1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle { fontScale = scale }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_hero_balance_amount").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_income_subcard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_expense_subcard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_accounts_lazy_row").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("dashboard_lazy_column")
                .performScrollToNode(hasTestTag("dashboard_tx_item_${txs.first().id}"))
            composeTestRule.onNodeWithTag("dashboard_tx_item_${txs.first().id}").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("dashboard_lazy_column")
                .performScrollToNode(hasTestTag("home_hero_balance_card"))
        }
    }

    @Test
    fun t3_fontScale_1_5_and_2_0_transactionsAndDetailViewNoClipOrOverlap() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val txState = MainUiState(
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = txs
        ).toTransactionsTabState()

        var fontScale by mutableStateOf(1.5f)
        var showDetail by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                if (!showDetail) {
                    TransactionsScreen(
                        state = txState,
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                } else {
                    val parent = txs[1]
                    TransactionDetailView(
                        transaction = parent,
                        category = categories.firstOrNull { it.id == parent.categoryId },
                        account = accounts.firstOrNull { it.id == parent.accountId },
                        toAccount = null,
                        subcategories = subcategories,
                        groupedChildren = listOf(txs[2]),
                        onBack = {},
                        onDelete = {}
                    )
                }
            }
        }

        listOf(1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle {
                fontScale = scale
                showDetail = false
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("transactions_count_badge").assertIsDisplayed()
            composeTestRule.onNodeWithTag("transactions_search_toggle_btn").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("transaction_search_input").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            composeTestRule.onNodeWithTag("transactions_search_toggle_btn").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.runOnIdle { showDetail = true }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
            composeTestRule.onNodeWithTag("detail_back_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("detail_edit_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("detail_delete_button").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        }
    }

    @Test
    fun t4_fontScale_1_5_and_2_0_analyticsAndBudgetsNoClipOrOverlap() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val analyticsState = MainUiState(
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = txs
        ).toAnalyticsTabState()
        val budgetsState = MainUiState(
            accounts = accounts,
            categories = categories,
            goals = ExpressiveE2ETestHarness.sampleGoals(),
            budgets = ExpressiveE2ETestHarness.sampleBudgets(),
            recurringRules = ExpressiveE2ETestHarness.sampleRecurringRules(),
            pendingImpulseCooldowns = ExpressiveE2ETestHarness.sampleImpulseCooldowns()
        ).toBudgetsTabState()

        var fontScale by mutableStateOf(1.5f)
        var showBudgets by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                if (!showBudgets) {
                    AnalyticsScreen(state = analyticsState)
                } else {
                    BudgetsScreen(
                        state = budgetsState,
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {}
                    )
                }
            }
        }

        listOf(1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle {
                fontScale = scale
                showBudgets = false
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("analytics_screen")
                .performScrollToNode(hasTestTag("spending_distribution_card"))
            composeTestRule.onNodeWithTag("spending_distribution_card").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { showBudgets = true }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("budgets_tab_goals").assertIsDisplayed()
            composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_budget_btn").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }
    }

    @Test
    fun t5_fontScale_1_5_and_2_0_secondaryScreens_addTxAndSettingsNoClip() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()

        var fontScale by mutableStateOf(1.5f)
        var showSettings by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                if (!showSettings) {
                    AddTransactionScreen(
                        accounts = accounts,
                        categories = categories,
                        subcategories = subcategories,
                        userProfile = UserProfile(name = "Alikhan"),
                        onBackClick = {},
                        onProfileAvatarClick = {},
                        onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> }
                    )
                } else {
                    SettingsScreen(
                        state = MainUiState(
                            userProfile = UserProfile(name = "Alikhan"),
                            categories = categories
                        ),
                        onDeleteAllData = {},
                        onToggleDynamicColor = {},
                        onEditProfileClick = {},
                        onNavigateTab = {}
                    )
                }
            }
        }

        listOf(1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle {
                fontScale = scale
                showSettings = false
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_tx_type_selector").assertIsDisplayed()
            composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { showSettings = true }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
            composeTestRule.onNodeWithTag("edit_profile_btn").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("dark_mode_card"))
            composeTestRule.onNodeWithTag("dark_mode_card").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        }
    }

    @Test
    fun t6_fontScale_1_5_and_2_0_secondaryScreens_debtsAndChatNoClip() {
        val debts = ExpressiveE2ETestHarness.sampleDebts()
        val uiState = ExpressiveE2ETestHarness.sampleMainUiState()
        val chatMessages = listOf(
            ChatMessage(
                author = ChatAuthor.USER,
                text = "How much can I spend today?",
                timestampMillis = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS - 10_000L
            ),
            ChatMessage(
                author = ChatAuthor.ASSISTANT,
                text = "You can safely spend 14 500 ₸ today based on your active budgets.",
                timestampMillis = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS
            )
        )
        val pendingReview = PendingToolCall(
            amount = 4_500.0,
            merchant = "Magnum Daily",
            categoryName = "Groceries"
        )

        var fontScale by mutableStateOf(1.5f)
        var showChat by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = fontScale
            ) {
                if (!showChat) {
                    DebtsScreen(
                        state = uiState,
                        onBack = {},
                        initialDebts = debts
                    )
                } else {
                    ChatScreenContent(
                        messages = chatMessages,
                        pendingReview = pendingReview,
                        isGenerating = false,
                        activeBackend = BackendMode.GPU,
                        isModelLoadedInRam = true,
                        allocatedRamBytes = 512L * 1024L * 1024L,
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

        listOf(1.5f, 2.0f).forEach { scale ->
            composeTestRule.runOnIdle {
                fontScale = scale
                showChat = false
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("debts_kpi_lent").assertIsDisplayed()
            composeTestRule.onNodeWithTag("debts_tab_lent").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()
            composeTestRule.waitForIdle()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

            composeTestRule.runOnIdle { showChat = true }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
            composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).assertIsDisplayed()
            composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        }
    }

    @Test
    fun t7_fontScale_2_0_expressiveAlertAndAddTransactionDialogsNoClip() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = true,
                language = AppLanguage.ENGLISH,
                fontScale = 2.0f
            ) {
                if (step == 0) {
                    ExpressiveAlertDialog(
                        onDismissRequest = {},
                        title = "Confirm High-Scale Action",
                        text = "Verify that long dialog body text wraps cleanly at 2.0x font scale without clipping buttons.",
                        confirmButtonText = "Confirm",
                        onConfirm = {},
                        dismissButtonText = "Cancel",
                        onDismiss = {}
                    )
                } else {
                    AddTransactionDialog(
                        accounts = accounts,
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Confirm High-Scale Action").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_add_tx_btn").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t8_fontScale_2_0_rapidAndQuickFilterBottomSheetsNoClip() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(
                language = AppLanguage.ENGLISH,
                fontScale = 2.0f
            ) {
                if (step == 0) {
                    RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, _, _, _, _, _ -> }
                    )
                } else {
                    QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = accounts.first().id,
                        selectedCategoryId = categories.first().id,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        searchQuery = "Magnum",
                        onSearchChange = {},
                        onOpenCustomDateRange = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rapid_open_full_details_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rapid_save_btn").performScrollTo().assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_filter_search_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun t9_viewport_compact360dp_rootChromeAndSnackbarAboveBottomNav() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                ExpressiveE2ETestHarness.sampleTransactions().forEach { tx ->
                    db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
                }
            }
            val viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
            val chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
            viewModelRef = viewModel
            chatViewModelRef = chatViewModel

            composeTestRule.setContent {
                ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                    MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
                }
            }
            composeTestRule.waitForIdle()

            val navTags = listOf(
                "nav_tab_dashboard",
                "nav_tab_transactions",
                "nav_tab_analytics",
                "nav_tab_budgets",
                "nav_contextual_action_btn"
            )
            navTags.forEach { composeTestRule.onNodeWithTag(it).assertIsDisplayed() }
            composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
            ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

            val message = "Saved 5 000 ₸"
            composeTestRule.runOnIdle { viewModel.showNotificationMessage(message) }
            composeTestRule.waitUntil(3_000) {
                composeTestRule.onAllNodesWithText(message, useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithText(message).assertIsDisplayed()
            ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
                rule = composeTestRule,
                snackbarMatcher = hasText(message),
                label = "Compact 360dp Snackbar",
                bottomNavTags = navTags
            )
            ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun t10_viewport_compact360dp_allPrimaryTabsNoClipOrOverlap() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                ExpressiveE2ETestHarness.sampleTransactions().forEach { tx ->
                    db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
                }
            }
            val viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
            val chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
            viewModelRef = viewModel
            chatViewModelRef = chatViewModel

            composeTestRule.setContent {
                ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                    MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
                }
            }
            composeTestRule.waitForIdle()

            listOf(
                "nav_tab_dashboard" to "home_hero_balance_card",
                "nav_tab_transactions" to "transactions_search_toggle_btn",
                "nav_tab_analytics" to "analytics_screen",
                "nav_tab_budgets" to "budgets_tab_goals"
            ).forEach { (navTag, contentTag) ->
                composeTestRule.onNodeWithTag(navTag).performClick()
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag(contentTag).assertIsDisplayed()
                ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
                ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            }
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun t11_viewport_standard411dp_primaryAndSecondaryScreensClean() {
        val uiState = ExpressiveE2ETestHarness.sampleMainUiState()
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
                    1 -> CategoriesScreen(
                        state = uiState,
                        onBack = {},
                        onAddCategoryClick = {},
                        onEditCategoryClick = {},
                        onDeleteCategory = {},
                        onAddKeyword = { _, _ -> },
                        onRemoveKeyword = { _, _ -> },
                        onBulkUpdateCategory = { _, _ -> }
                    )
                    else -> ParserRulesScreen(
                        onBack = {},
                        state = uiState,
                        rules = uiState.customParserRules
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parser_rules_screen").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("rule_card_${uiState.customParserRules.first().id}"))
        composeTestRule.onNodeWithTag("rule_card_${uiState.customParserRules.first().id}").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    @Config(qualifiers = "w840dp-h1280dp")
    fun t12_viewport_tablet840dp_rootChromeAndPrimaryTabsClean() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                ExpressiveE2ETestHarness.sampleTransactions().forEach { tx ->
                    db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
                }
            }
            val viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
            val chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
            viewModelRef = viewModel
            chatViewModelRef = chatViewModel

            composeTestRule.setContent {
                ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                    MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
                }
            }
            composeTestRule.waitForIdle()

            listOf(
                "nav_tab_dashboard" to "home_hero_balance_card",
                "nav_tab_transactions" to "transactions_search_toggle_btn",
                "nav_tab_analytics" to "analytics_screen",
                "nav_tab_budgets" to "budgets_tab_goals"
            ).forEach { (navTag, contentTag) ->
                composeTestRule.onNodeWithTag(navTag).performClick()
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag(contentTag).assertIsDisplayed()
                composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
                composeTestRule.onNodeWithTag("nav_contextual_action_btn").assertIsDisplayed()
                ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
                ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            }
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    @Config(qualifiers = "w840dp-h1280dp")
    fun t13_viewport_tablet840dp_categoriesMultiColumnAndDialogsClean() {
        val uiState = ExpressiveE2ETestHarness.sampleMainUiState()
        val cats = uiState.categories
        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> CategoriesScreen(
                        state = uiState,
                        onBack = {},
                        onAddCategoryClick = {},
                        onEditCategoryClick = {},
                        onDeleteCategory = {},
                        onAddKeyword = { _, _ -> },
                        onRemoveKeyword = { _, _ -> },
                        onBulkUpdateCategory = { _, _ -> }
                    )
                    1 -> EditProfileDialog(
                        currentProfile = UserProfile(name = "Alikhan"),
                        onDismiss = {},
                        onSaveName = {},
                        onSavePhotoUri = {},
                        onSelectAvatarPreset = {}
                    )
                    2 -> CustomDateRangeDialog(
                        onDismiss = {},
                        onConfirmRange = { _, _ -> }
                    )
                    else -> QuickFilterBottomSheet(
                        accounts = uiState.accounts,
                        categories = uiState.categories,
                        selectedAccountId = null,
                        selectedCategoryId = null,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        onOpenCustomDateRange = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()
        val c0 = composeTestRule.onNodeWithText(cats[0].name).getBoundsInRoot()
        val c1 = composeTestRule.onNodeWithText(cats[1].name).getBoundsInRoot()
        val c2 = composeTestRule.onNodeWithText(cats[2].name).getBoundsInRoot()
        assertTrue(
            "CategoriesScreen at 840dp must lay out 3 columns (c0.left=${c0.left}, c1.left=${c1.left}, c2.left=${c2.left})",
            c0.left < c1.left && c1.left < c2.left
        )
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(AppStrings(AppLanguage.ENGLISH).editProfileTitle).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(AppStrings(AppLanguage.ENGLISH).dateRangeTitle).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun t14_viewport_360dp_and_840dp_modalBottomSheetsNoClip() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().slice(1..2)
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, _, _, _, _, _ -> }
                    )
                    1 -> QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = accounts.first().id,
                        selectedCategoryId = null,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        onOpenCustomDateRange = {}
                    )
                    else -> GroupTransactionsBottomSheet(
                        selectedTransactions = txs,
                        categories = categories,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirmGroup = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_group_button").performScrollTo().assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        assertSheetControlsDoNotOverlap(composeTestRule)
    }

    /**
     * Checks pairwise non-overlap across interactive controls inside ModalBottomSheet roots,
     * excluding the full-root backdrop dismiss scrim node so un-scrolled sheets (e.g.
     * QuickFilterBottomSheet) still have every real button/chip/input verified against each other.
     */
    private fun assertSheetControlsDoNotOverlap(
        rule: ComposeTestRule,
        minOverlapDp: Float = 2f
    ) {
        val roots = rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        if (roots.isEmpty()) return
        val minOverlapPx = with(rule.density) { minOverlapDp.dp.toPx() }

        for (root in roots) {
            val rootBounds = root.boundsInRoot
            if (rootBounds.width <= 1f || rootBounds.height <= 1f) continue

            val allNodes = mutableListOf<SemanticsNode>()
            fun visit(n: SemanticsNode) {
                allNodes.add(n)
                n.children.forEach(::visit)
            }
            visit(root)

            val interactive = allNodes.filter { node ->
                if (node.id == root.id) return@filter false
                if (SemanticsProperties.InvisibleToUser in node.config) return@filter false
                if (SemanticsActions.OnClick !in node.config && SemanticsProperties.Role !in node.config) {
                    return@filter false
                }
                val b = node.boundsInRoot
                if (b.width <= 0.5f || b.height <= 0.5f) return@filter false
                // Exclude full-root ModalBottomSheet dismiss scrim
                val isFullRootScrim = node.config.getOrNull(SemanticsProperties.TestTag) == null &&
                    b.width >= rootBounds.width * 0.95f &&
                    b.height >= rootBounds.height * 0.90f
                if (isFullRootScrim) return@filter false

                val ox = min(b.right, rootBounds.right) - max(b.left, rootBounds.left)
                val oy = min(b.bottom, rootBounds.bottom) - max(b.top, rootBounds.top)
                ox > 1f && oy > 1f
            }

            fun ancestorsOf(node: SemanticsNode): Set<Int> {
                val ids = HashSet<Int>()
                var curr = node.parent
                while (curr != null) {
                    ids.add(curr.id)
                    curr = curr.parent
                }
                return ids
            }

            val ancestorsByNode = interactive.associate { it.id to ancestorsOf(it) }
            for (i in interactive.indices) {
                val a = interactive[i]
                val aAncestors = ancestorsByNode[a.id].orEmpty()
                for (j in i + 1 until interactive.size) {
                    val b = interactive[j]
                    val bAncestors = ancestorsByNode[b.id].orEmpty()
                    if (a.id in bAncestors || b.id in aAncestors) continue

                    val ab = a.boundsInRoot
                    val bb = b.boundsInRoot
                    val overlapX = min(ab.right, bb.right) - max(ab.left, bb.left)
                    val overlapY = min(ab.bottom, bb.bottom) - max(ab.top, bb.top)
                    if (overlapX > minOverlapPx && overlapY > minOverlapPx) {
                        val aName = a.config.getOrNull(SemanticsProperties.TestTag)
                            ?: a.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                            ?: "node#${a.id}"
                        val bName = b.config.getOrNull(SemanticsProperties.TestTag)
                            ?: b.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                            ?: "node#${b.id}"
                        assertTrue(
                            "Sheet controls '$aName' and '$bName' overlap by (${overlapX}px x ${overlapY}px): a=$ab, b=$bb",
                            false
                        )
                    }
                }
            }
        }
    }
}
