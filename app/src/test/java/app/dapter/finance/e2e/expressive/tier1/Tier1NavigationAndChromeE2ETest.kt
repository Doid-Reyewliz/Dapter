package app.dapter.finance.e2e.expressive.tier1

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.navigation.M3ExpressiveTransitions
import app.dapter.finance.presentation.navigation.NavRoutes
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import kotlinx.coroutines.runBlocking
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
class Tier1NavigationAndChromeE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var viewModel: MainViewModel
    private lateinit var chatViewModel: ChatViewModel

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        context = ApplicationProvider.getApplicationContext()
        db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        runBlocking {
            FinDatabase.ensureDatabaseInitialized(db)
            ExpressiveE2ETestHarness.sampleTransactions().forEach { tx ->
                db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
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

    @Test
    fun t1_nav_allFourPeerTabsSwitchAndRenderCleanly() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Peer chrome present on Dashboard
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_transactions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_analytics").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_budgets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()

        // Switch -> Transactions
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.TRANSACTIONS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Switch -> Analytics
        composeTestRule.onNodeWithTag("nav_tab_analytics").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.ANALYTICS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Switch -> Budgets
        composeTestRule.onNodeWithTag("nav_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.BUDGETS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("add_goal_btn").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Switch back -> Dashboard
        composeTestRule.onNodeWithTag("nav_tab_dashboard").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
    }

    @Test
    fun t2_nav_contextualActionButtonAddTransactionOnDashboardAndFilterMenuOnTransactions() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Contextual "+" on Dashboard opens AddTransaction and hides bottom bar
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.ADD_TRANSACTION, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertDoesNotExist()

        // Back restores Dashboard & bottom bar
        composeTestRule.onNodeWithTag("add_tx_back_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()

        // Contextual Filter button on Transactions opens Filter FAB menu with 5 items
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_category").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_date").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_account").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_autocategorize").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t3_nav_aiChatFabOpensChatScreenAndRestoresChromeOnBack() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.onNodeWithTag("ai_chat_entry_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(NavTab.AI_CHAT, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_chat_entry_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertDoesNotExist()

        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("ai_chat_entry_button").assertIsDisplayed()
    }

    @Test
    fun t4_nav_secondaryScreensOverlayAndHierarchicalBackStack() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { viewModel.openSettings() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertDoesNotExist()

        composeTestRule.runOnIdle { viewModel.selectTab(NavTab.CATEGORIES) }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.CATEGORIES, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()

        composeTestRule.runOnIdle { viewModel.navigateBack() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        composeTestRule.runOnIdle { viewModel.navigateBack() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()

        composeTestRule.runOnIdle { viewModel.openMonthlyRecap() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.MONTHLY_RECAP, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("monthly_recap_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_close_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
    }

    @Test
    fun t5_nav_rootSnackbarHostDisplaysMessageAboveBottomNavWithoutOverlap() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        val message = "Budget saved ₸"
        composeTestRule.runOnIdle { viewModel.showNotificationMessage(message) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(message).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = hasText(message),
            label = "Snackbar '$message'",
            bottomNavTags = listOf(
                "nav_tab_dashboard",
                "nav_tab_transactions",
                "nav_tab_analytics",
                "nav_tab_budgets",
                "nav_contextual_action_btn"
            )
        )
    }

    @Test
    fun t6_nav_navRoutesAndTransitionsContracts() {
        assertEquals(4, NavRoutes.primaryTabs.size)
        NavRoutes.primaryTabs.forEachIndexed { index, route ->
            assertTrue(route.showsBottomBar)
            assertTrue(route.isPrimaryTab)
            assertEquals(index, route.tabIndex)
        }

        NavTab.entries.forEach { tab ->
            val navRoute = NavRoutes.fromNavTab(tab)
            val roundTripped = NavRoutes.fromRoute(navRoute.route)
            if (tab == NavTab.SUMMARY) {
                assertEquals(NavRoutes.Analytics, roundTripped)
            } else {
                assertEquals(navRoute, roundTripped)
            }
        }

        // Peer transitions (left/right), hierarchical forward/pop, modal
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition(NavRoutes.ROUTE_HOME, NavRoutes.ROUTE_TRANSACTIONS))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition(NavRoutes.ROUTE_HOME, NavRoutes.ROUTE_TRANSACTIONS))
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition(NavRoutes.ROUTE_TRANSACTIONS, NavRoutes.ROUTE_HOME))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition(NavRoutes.ROUTE_TRANSACTIONS, NavRoutes.ROUTE_HOME))
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition(NavRoutes.ROUTE_HOME, NavRoutes.ROUTE_SETTINGS))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition(NavRoutes.ROUTE_SETTINGS, NavRoutes.ROUTE_HOME))
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition(NavRoutes.ROUTE_HOME, NavRoutes.ROUTE_ADD_TRANSACTION))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition(NavRoutes.ROUTE_ADD_TRANSACTION, NavRoutes.ROUTE_HOME))
    }

    @Test
    fun t7_nav_hideNavLabelsUpdatesBottomNavCleanly() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { viewModel.setShowNavLabels(false) }
        composeTestRule.waitForIdle()

        listOf(
            "nav_tab_dashboard",
            "nav_tab_transactions",
            "nav_tab_analytics",
            "nav_tab_budgets",
            "nav_contextual_action_btn"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t8_nav_equalFixedSlotWidthsAndZeroOverlapWithAiChatFab() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()

        val tabTags = listOf(
            "nav_tab_dashboard",
            "nav_tab_transactions",
            "nav_tab_analytics",
            "nav_tab_budgets"
        )

        // Verify ai_chat_entry_button sits cleanly above contextual FAB and nav tabs with zero overlap
        val aiChatBounds = composeTestRule.onNodeWithTag("ai_chat_entry_button").fetchSemanticsNode().boundsInRoot
        val fabBounds = composeTestRule.onNodeWithTag("nav_contextual_action_btn").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "ai_chat_entry_button bottom (${aiChatBounds.bottom}) must be above contextual FAB top (${fabBounds.top})",
            aiChatBounds.bottom <= fabBounds.top
        )
        tabTags.forEach { tag ->
            val tabBounds = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "ai_chat_entry_button bottom (${aiChatBounds.bottom}) must be above $tag top (${tabBounds.top})",
                aiChatBounds.bottom <= tabBounds.top
            )
        }

        // Verify equal fixed-width slots across tab switches in both showNavLabels = true and false
        listOf(true, false).forEach { labelsEnabled ->
            composeTestRule.runOnIdle { viewModel.setShowNavLabels(labelsEnabled) }
            composeTestRule.waitForIdle()

            val initialWidths = tabTags.map { tag ->
                composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.width
            }
            val spread = initialWidths.max() - initialWidths.min()
            assertTrue("Tab slot widths must be equal for showNavLabels=$labelsEnabled (spread=$spread)", spread <= 2f)

            tabTags.forEach { targetTag ->
                composeTestRule.onNodeWithTag(targetTag).performClick()
                composeTestRule.waitForIdle()
                val afterWidths = tabTags.map { tag ->
                    composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.width
                }
                initialWidths.zip(afterWidths).forEachIndexed { idx, (before, after) ->
                    assertTrue(
                        "Tab slot $idx width changed for $targetTag (showNavLabels=$labelsEnabled): $before -> $after",
                        kotlin.math.abs(before - after) <= 1f
                    )
                }
            }
        }
    }

    @Test
    fun t9_nav_horizontalPagerSwipeUpdatesActiveTabAndContextualFab() {
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithContentDescription("Add Transaction").assertIsDisplayed()

        // Swipe HorizontalPager left from DASHBOARD -> TRANSACTIONS
        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.PageRight))
            .performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertEquals(NavTab.TRANSACTIONS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithContentDescription("Quick Filters").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }
}
