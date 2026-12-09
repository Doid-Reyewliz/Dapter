package app.dapter.finance.e2e.expressive.tier2

import android.content.Context
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.components.AnimatedKztAmount
import app.dapter.finance.presentation.components.BudgetAnimatedGradientMeshCard
import app.dapter.finance.presentation.components.ExpressiveAlertDialog
import app.dapter.finance.presentation.components.M3ExpressiveLoadingOverlay
import app.dapter.finance.presentation.components.M3ExpressiveMorphLoadingIndicator
import app.dapter.finance.presentation.components.M3ExpressiveWaveLoadingIndicator
import app.dapter.finance.presentation.components.M3MiniLoadingIndicator
import app.dapter.finance.presentation.components.SettledCheckBadge
import app.dapter.finance.presentation.components.SettledCheckOverlay
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.RapidTransactionBottomSheet
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.DashboardScreen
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
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.areSystemAnimatorsEnabled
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier2AccessibilityAndReducedMotionE2ETest {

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
    fun t1_a11y_touchTargets_expressiveBottomNavAndAiFabMin48dp() {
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

            // Dashboard chrome with nav labels ON
            composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

            // With nav labels OFF
            composeTestRule.runOnIdle { viewModel.setShowNavLabels(false) }
            composeTestRule.waitForIdle()
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

            // Transactions tab + expanded Filter FAB menu
            composeTestRule.runOnIdle { viewModel.setShowNavLabels(true) }
            composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
            composeTestRule.waitForIdle()
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

            composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    fun t2_a11y_touchTargets_dashboardAndTransactionsAndDetailMin48dp() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val uiState = MainUiState(
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = txs,
            goals = ExpressiveE2ETestHarness.sampleGoals(),
            userProfile = UserProfile(name = "Alikhan")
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
                    else -> TransactionDetailView(
                        transaction = txs[1],
                        category = categories.firstOrNull { it.id == txs[1].categoryId },
                        account = accounts.firstOrNull { it.id == txs[1].accountId },
                        toAccount = null,
                        subcategories = subcategories,
                        groupedChildren = listOf(txs[2]),
                        onBack = {},
                        onDelete = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
    }

    @Test
    fun t3_a11y_touchTargets_analyticsAndBudgetsMin48dp() {
        val uiState = ExpressiveE2ETestHarness.sampleMainUiState()
        var showBudgets by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (!showBudgets) {
                    AnalyticsScreen(state = uiState.toAnalyticsTabState())
                } else {
                    BudgetsScreen(
                        state = uiState.toBudgetsTabState(),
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

        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { showBudgets = true }
        composeTestRule.waitForIdle()
        listOf(
            "budgets_tab_goals",
            "budgets_tab_budgets",
            "budgets_tab_calendar",
            "budgets_tab_cooldown"
        ).forEach { tabTag ->
            composeTestRule.onNodeWithTag(tabTag).performClick()
            composeTestRule.waitForIdle()
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        }
    }

    @Test
    fun t4_a11y_touchTargets_secondaryScreens_addTxAndSettingsMin48dp() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()

        var showSettings by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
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
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_tx_type_selector").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { showSettings = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("dark_mode_card"))
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
    }

    @Test
    fun t5_a11y_touchTargets_dialogsAndBottomSheetsMin48dp() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var step by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> ExpressiveAlertDialog(
                        onDismissRequest = {},
                        title = "Touch Target Check",
                        text = "Verify action buttons meet 48dp minimum touch targets.",
                        confirmButtonText = "Confirm",
                        onConfirm = {},
                        dismissButtonText = "Cancel",
                        onDismiss = {}
                    )
                    1 -> AddTransactionDialog(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> }
                    )
                    2 -> RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, _, _, _, _, _ -> }
                    )
                    else -> QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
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

        composeTestRule.onNodeWithText("Touch Target Check").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
    }

    @Test
    fun t6_a11y_contrastAndContentDescriptions_primaryAndDialogsLightDark() {
        var lightScheme: ColorScheme? = null
        var darkScheme: ColorScheme? = null
        var dynLightScheme: ColorScheme? = null
        var dynDarkScheme: ColorScheme? = null
        var darkMode by mutableStateOf(false)
        var showDetail by mutableStateOf(false)

        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false, dynamicColor = false) {
                lightScheme = MaterialTheme.colorScheme
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true, dynamicColor = false) {
                darkScheme = MaterialTheme.colorScheme
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false, dynamicColor = true) {
                dynLightScheme = MaterialTheme.colorScheme
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true, dynamicColor = true) {
                dynDarkScheme = MaterialTheme.colorScheme
            }

            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = darkMode,
                language = AppLanguage.ENGLISH
            ) {
                if (!showDetail) {
                    ExpressiveAlertDialog(
                        onDismissRequest = {},
                        title = "Contrast & Semantics",
                        text = "Dialog content with accessible action buttons.",
                        confirmButtonText = "Confirm",
                        onConfirm = {},
                        dismissButtonText = "Cancel",
                        onDismiss = {},
                        icon = Icons.Default.Info
                    )
                } else {
                    TransactionDetailView(
                        transaction = txs[1],
                        category = categories.first(),
                        account = accounts.first(),
                        toAccount = null,
                        onBack = {},
                        onDelete = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        ExpressiveE2ETestHarness.assertSchemeContrast("Tier2Light", requireNotNull(lightScheme))
        ExpressiveE2ETestHarness.assertSchemeContrast("Tier2Dark", requireNotNull(darkScheme))
        ExpressiveE2ETestHarness.assertSchemeContrast("Tier2DynamicLight", requireNotNull(dynLightScheme))
        ExpressiveE2ETestHarness.assertSchemeContrast("Tier2DynamicDark", requireNotNull(dynDarkScheme))

        listOf(false, true).forEach { isDark ->
            composeTestRule.runOnIdle {
                darkMode = isDark
                showDetail = false
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Contrast & Semantics").assertIsDisplayed()
            assertIconButtonsHaveContentDescriptions(listOf())

            composeTestRule.runOnIdle { showDetail = true }
            composeTestRule.waitForIdle()
            assertIconButtonsHaveContentDescriptions(
                listOf("detail_back_button", "detail_edit_button", "detail_delete_button")
            )
        }
    }

    @Test
    fun t7_reducedMotion_expressiveMotionTokensAllSpecsReturnSnapAndZeroOvershoot() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        assertFalse(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
        assertFalse(areSystemAnimatorsEnabled())

        val composableSpecs = mutableListOf<Any>()
        var amount by mutableStateOf(10_000.0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                composableSpecs.clear()
                composableSpecs.add(ExpressiveMotionTokens.fastSpatial<Float>())
                composableSpecs.add(ExpressiveMotionTokens.defaultSpatial<Float>())
                composableSpecs.add(ExpressiveMotionTokens.slowSpatial<Float>())
                composableSpecs.add(ExpressiveMotionTokens.fastEffects<Float>())
                composableSpecs.add(ExpressiveMotionTokens.defaultEffects<Float>())
                composableSpecs.add(ExpressiveMotionTokens.slowEffects<Float>())

                AnimatedKztAmount(
                    amount = amount,
                    style = MaterialTheme.typography.displaySmall
                )
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(6, composableSpecs.size)
        composableSpecs.forEach { spec ->
            assertTrue("Expected SnapSpec in reduced motion, got $spec", spec is SnapSpec<*>)
        }

        val nonComposableSpecs = listOf(
            ExpressiveMotionTokens.bouncyPressSpring<Float>(),
            ExpressiveMotionTokens.surfaceSpring<Float>(),
            ExpressiveMotionTokens.spatialSpring<Float>(),
            ExpressiveMotionTokens.dockPillSpring<Float>(),
            ExpressiveMotionTokens.shapeMorphSpring<Float>(),
            ExpressiveMotionTokens.effectsSpring<Float>(),
            ExpressiveMotionTokens.dataCounterSpring<Float>(),
            ExpressiveMotionTokens.effectsTween<Float>()
        )
        nonComposableSpecs.forEach { spec ->
            assertTrue("Expected SnapSpec in reduced motion, got $spec", spec is SnapSpec<*>)
        }

        composeTestRule.onNodeWithText("10 000 ₸").assertIsDisplayed()
        composeTestRule.runOnIdle { amount = 250_000.0 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("250 000 ₸").assertIsDisplayed()

        // Verify zero-overshoot critically-damped money springs when animators are enabled
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        assertTrue(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
        val counter = ExpressiveMotionTokens.dataCounterSpring<Float>() as SpringSpec<*>
        val effects = ExpressiveMotionTokens.effectsSpring<Float>() as SpringSpec<*>
        assertEquals(Spring.DampingRatioNoBouncy, counter.dampingRatio, 0.001f)
        assertEquals(Spring.DampingRatioNoBouncy, effects.dampingRatio, 0.001f)
    }

    @Test
    fun t8_reducedMotion_settledCheckBadgeAndOverlayCompleteDeterministically() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var badgeSettled by mutableStateOf(false)
        var overlayVisible by mutableStateOf(false)
        var badgeFinished = false
        var overlayFinished = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    SettledCheckBadge(
                        settled = badgeSettled,
                        onSettledFinished = { badgeFinished = true }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SettledCheckOverlay(
                        visible = overlayVisible,
                        onFinished = { overlayFinished = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { badgeSettled = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settled_check_badge").assertIsDisplayed()
        assertTrue("SettledCheckBadge must invoke onSettledFinished deterministically", badgeFinished)

        composeTestRule.runOnIdle { overlayVisible = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settled_check_overlay").assertIsDisplayed()
        assertTrue("SettledCheckOverlay must invoke onFinished deterministically", overlayFinished)
    }

    @Test
    fun t9_reducedMotion_tabTransitionsAndBottomNavPillSnapWithoutHang() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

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

            val transitions = listOf(
                Triple("nav_tab_transactions", NavTab.TRANSACTIONS, "transactions_search_toggle_btn"),
                Triple("nav_tab_analytics", NavTab.ANALYTICS, "analytics_screen"),
                Triple("nav_tab_budgets", NavTab.BUDGETS, "budgets_tab_goals"),
                Triple("nav_tab_dashboard", NavTab.DASHBOARD, "home_hero_balance_card")
            )

            transitions.forEach { (navTag, expectedTab, expectedTag) ->
                composeTestRule.onNodeWithTag(navTag).performClick()
                composeTestRule.waitForIdle()
                assertEquals(expectedTab, viewModel.uiState.value.currentTab)
                composeTestRule.onNodeWithTag(expectedTag).assertIsDisplayed()
                ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
                ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
            }
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    fun t10_reducedMotion_secondaryScreensOverlayAndBackStackDeterministic() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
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

            // Dashboard -> Settings -> Categories -> Back -> Back
            composeTestRule.runOnIdle { viewModel.openSettings() }
            composeTestRule.waitUntil(3_000) {
                viewModel.uiState.value.currentTab == NavTab.SETTINGS
            }
            composeTestRule.waitForIdle()
            assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

            composeTestRule.runOnIdle { viewModel.selectTab(NavTab.CATEGORIES) }
            composeTestRule.waitUntil(3_000) {
                viewModel.uiState.value.currentTab == NavTab.CATEGORIES
            }
            composeTestRule.waitForIdle()
            assertEquals(NavTab.CATEGORIES, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()

            composeTestRule.runOnIdle { viewModel.navigateBack() }
            composeTestRule.waitUntil(3_000) {
                viewModel.uiState.value.currentTab == NavTab.SETTINGS
            }
            composeTestRule.waitForIdle()
            assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

            composeTestRule.runOnIdle { viewModel.navigateBack() }
            composeTestRule.waitUntil(3_000) {
                viewModel.uiState.value.currentTab == NavTab.DASHBOARD
            }
            composeTestRule.waitForIdle()
            assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()

            // Dashboard -> AI Chat -> Back
            composeTestRule.onNodeWithTag("ai_chat_entry_button").performClick()
            composeTestRule.waitForIdle()
            assertEquals(NavTab.AI_CHAT, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()

            composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
            composeTestRule.waitForIdle()
            assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
            composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    fun t11_reducedMotion_dialogsAndBottomSheetsOpenSubmitDismissCleanly() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val strings = AppStrings(AppLanguage.ENGLISH)

        var step by mutableStateOf(0)
        var alertConfirmed = false
        var rapidSaved = false
        var filterResetQuery by mutableStateOf("Coffee")
        var dateRangeApplied = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> ExpressiveAlertDialog(
                        onDismissRequest = {},
                        title = "Reduced Motion Alert",
                        text = "Dialog opens and settles immediately without animation hang.",
                        confirmButtonText = "Confirm",
                        onConfirm = { alertConfirmed = true },
                        dismissButtonText = "Cancel",
                        onDismiss = {}
                    )
                    1 -> RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, _, _, _, _, _ -> rapidSaved = true }
                    )
                    2 -> QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = null,
                        selectedCategoryId = null,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        searchQuery = filterResetQuery,
                        onSearchChange = { filterResetQuery = it }
                    )
                    else -> CustomDateRangeDialog(
                        onDismiss = {},
                        onConfirmRange = { _, _ -> dateRangeApplied = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 0: ExpressiveAlertDialog
        composeTestRule.onNodeWithText("Reduced Motion Alert").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm").performClick()
        assertTrue(alertConfirmed)

        // 1: RapidTransactionBottomSheet + SettledCheck
        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rapid_amount_input").performTextInput("1800")
        composeTestRule.onNodeWithTag("rapid_merchant_input").performTextInput("Magnum")
        composeTestRule.onNodeWithTag("rapid_save_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(rapidSaved)

        // 2: QuickFilterBottomSheet
        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reset").performClick()
        composeTestRule.waitForIdle()
        assertEquals("", filterResetQuery)

        // 3: CustomDateRangeDialog
        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.applyWord).performClick()
        assertTrue(dateRangeApplied)
    }

    @Test
    fun t12_reducedMotion_loadingIndicatorsAndGradientMeshGateInfiniteTransitions() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        assertFalse(ExpressiveMotionTokens.areSystemAnimatorsEnabled())

        var showOverlay by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (!showOverlay) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        M3ExpressiveMorphLoadingIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        M3ExpressiveWaveLoadingIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        M3MiniLoadingIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        BudgetAnimatedGradientMeshCard {
                            Text(
                                text = "Static Mesh Header",
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    M3ExpressiveLoadingOverlay(
                        title = "Syncing Ledger",
                        subtitle = "Reduced motion active",
                        visible = true
                    )
                }
            }
        }

        // waitForIdle() must complete immediately without hanging on infinite transitions
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("m3_expressive_morph_loading_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("m3_expressive_wave_loading_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("m3_mini_loading_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Static Mesh Header").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.runOnIdle { showOverlay = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Syncing Ledger").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reduced motion active").assertIsDisplayed()
        composeTestRule.onNodeWithTag("m3_expressive_morph_loading_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("m3_expressive_wave_loading_indicator").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    private fun assertIconButtonsHaveContentDescriptions(requiredTags: List<String>) {
        requiredTags.forEach { tag ->
            val nodes = composeTestRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue("Expected tagged icon control '$tag' to exist", nodes.isNotEmpty())
            val hasDesc = hasAccessibleLabel(nodes.first())
            assertTrue("Icon control '$tag' must have non-blank contentDescription or text", hasDesc)
        }
    }

    private fun hasAccessibleLabel(node: SemanticsNode): Boolean {
        val ownCd = node.config.getOrNull(SemanticsProperties.ContentDescription)
            ?.any { it.isNotBlank() } == true
        val ownText = node.config.getOrNull(SemanticsProperties.Text)
            ?.any { it.text.isNotBlank() } == true
        if (ownCd || ownText) return true
        return node.children.any { hasAccessibleLabel(it) }
    }
}
