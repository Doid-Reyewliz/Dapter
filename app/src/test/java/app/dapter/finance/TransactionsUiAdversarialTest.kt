package app.dapter.finance

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.components.ActivityTransactionCard
import app.dapter.finance.presentation.components.DateGroupHeader
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.components.NormalizationActionBanner
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.TransactionsFilterFabMenu
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class TransactionsUiAdversarialTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // 1. TOP HEADER COUNT BADGE & SELECTION MODE ADVERSARIAL TESTS
    // =========================================================================

    @Test
    fun testHeaderCountBadge_zeroAndLargeCounts() {
        val userProfile = UserProfile(name = "Alikhan K.")

        val dummyList = (1L..114L).map { id ->
            Transaction(
                id = id,
                accountId = 1L,
                categoryId = 2L,
                amount = 500.0,
                type = TransactionType.EXPENSE,
                merchant = "Merchant $id",
                timestamp = System.currentTimeMillis()
            )
        }

        var currentState by mutableStateOf(
            MainUiState(
                transactions = emptyList(),
                userProfile = userProfile
            )
        )

        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = currentState,
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("transactions_count_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transactions_count_badge").assertTextContains("0")

        // Switch to 114 transactions matching mockup
        currentState = MainUiState(
            transactions = dummyList,
            userProfile = userProfile
        )

        composeTestRule.onNodeWithTag("transactions_count_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transactions_count_badge").assertTextContains("114")
    }

    @Test
    fun testHeader_transitionsToSelectionModeToolstrip() {
        val tx1 = Transaction(id = 1L, accountId = 1L, categoryId = 2L, amount = 500.0, type = TransactionType.EXPENSE, merchant = "Coffee", timestamp = System.currentTimeMillis())
        val tx2 = Transaction(id = 2L, accountId = 1L, categoryId = 2L, amount = 1500.0, type = TransactionType.EXPENSE, merchant = "Bakery", timestamp = System.currentTimeMillis())

        val selectionState = MainUiState(
            transactions = listOf(tx1, tx2),
            isSelectionMode = true,
            selectedTransactionIdsForGrouping = setOf(1L, 2L)
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                DapterTheme {
                    TransactionsScreen(
                        state = selectionState,
                        onSearchChange = {},
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onSetCustomDateRange = { _, _ -> },
                        onDeleteTransaction = {},
                        onAddTransactionClick = {}
                    )
                }
            }
        }

        // When in selection mode, count badge is replaced by selection counter
        composeTestRule.onNodeWithTag("transactions_count_badge").assertDoesNotExist()
        composeTestRule.onNodeWithText("Выбрано: 2").assertIsDisplayed()
    }

    // =========================================================================
    // 2. PROFILE AVATAR BUTTON NAVIGATION & INITIALS TESTS
    // =========================================================================

    @Test
    fun testProfileAvatarButton_monogramFallbacks() {
        var clicked = false
        var currentProfile by mutableStateOf(UserProfile(name = "Alikhan Kasymov"))

        composeTestRule.setContent {
            DapterTheme {
                ProfileAvatarButton(
                    userProfile = currentProfile,
                    onClick = { clicked = true }
                )
            }
        }
        composeTestRule.onNodeWithText("AK").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transactions_top_profile_avatar").performClick()
        assertTrue("Avatar button click should trigger callback", clicked)

        // Single word -> First 2 letters
        currentProfile = UserProfile(name = "Dapter")
        composeTestRule.onNodeWithText("DA").assertIsDisplayed()

        // Empty string -> Fallback AK
        currentProfile = UserProfile(name = "")
        composeTestRule.onNodeWithText("AK").assertIsDisplayed()
    }

    // =========================================================================
    // 3. NORMALIZATION ACTION BANNER RE-CATEGORIZATION & LOADING STATES
    // =========================================================================

    @Test
    fun testNormalizationBanner_loadingStateDisablesButton() {
        var actionFired = false

        composeTestRule.setContent {
            DapterTheme {
                NormalizationActionBanner(
                    unassignedCount = 889,
                    isRecategorizing = true,
                    onAutoRecategorize = { actionFired = true }
                )
            }
        }

        // Banner remains visible during recategorization
        composeTestRule.onNodeWithTag("normalization_action_banner").assertIsDisplayed()

        // Run button must be disabled
        composeTestRule.onNodeWithTag("normalization_run_btn").assertIsNotEnabled()

        // Attempting to click disabled button or banner surface must NOT trigger action
        composeTestRule.onNodeWithTag("normalization_action_banner").performClick()
        assertFalse("Action must not trigger when isRecategorizing is true", actionFired)
    }

    @Test
    fun testNormalizationBanner_hiddenWhenCountZeroAndNotLoading() {
        composeTestRule.setContent {
            DapterTheme {
                NormalizationActionBanner(
                    unassignedCount = 0,
                    isRecategorizing = false,
                    onAutoRecategorize = {}
                )
            }
        }

        // When unassignedCount == 0 and not recategorizing, banner should not exist/display
        composeTestRule.onNodeWithTag("normalization_action_banner").assertDoesNotExist()
    }

    @Test
    fun testNormalizationBanner_remainsVisibleIfCountZeroWhileLoading() {
        composeTestRule.setContent {
            DapterTheme {
                NormalizationActionBanner(
                    unassignedCount = 0,
                    isRecategorizing = true,
                    onAutoRecategorize = {}
                )
            }
        }

        // If count hits 0 while still recategorizing, keep banner visible with loading state
        composeTestRule.onNodeWithTag("normalization_action_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("normalization_run_btn").assertIsNotEnabled()
    }

    // =========================================================================
    // 4. BOTTOM NAV CONTEXTUAL TRIGGER & QUICK FILTER SHEET
    // =========================================================================

    @Test
    fun testBottomNav_rendersChevronOnTransactionsAndFiresCallback() {
        var actionClicked = false

        composeTestRule.setContent {
            DapterTheme {
                ExpressiveBottomNav(
                    currentTab = NavTab.TRANSACTIONS,
                    onTabSelect = {},
                    onActionClick = { actionClicked = true }
                )
            }
        }

        // On Transactions tab, action button should have content description "Quick Filters"
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        assertTrue("Contextual action click should trigger onActionClick", actionClicked)
    }

    @Test
    fun testQuickFilterBottomSheet_resetButtonClearsAllFilters() {
        var accountReset = false
        var categoryReset = false
        var queryReset = false
        var dateReset = false

        val testAccounts = listOf(
            Account(id = 1L, name = "Kaspi", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "#F44336", balance = 1000.0)
        )
        val testCategories = listOf(
            Category(id = 10L, name = "Food", iconName = "Restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE)
        )

        composeTestRule.setContent {
            DapterTheme {
                QuickFilterBottomSheet(
                    accounts = testAccounts,
                    categories = testCategories,
                    selectedAccountId = 1L,
                    selectedCategoryId = 10L,
                    selectedDateRange = DateRangeFilter.TODAY,
                    searchQuery = "Coffee",
                    onSelectAccount = { if (it == null) accountReset = true },
                    onSelectCategory = { if (it == null) categoryReset = true },
                    onSelectDateRange = { if (it == DateRangeFilter.THIS_MONTH) dateReset = true },
                    onSearchChange = { if (it.isEmpty()) queryReset = true },
                    onDismiss = {}
                )
            }
        }

        // Active filters should display Reset button
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reset").assertIsDisplayed()

        // Perform click on Reset
        composeTestRule.onNodeWithText("Reset").performClick()

        assertTrue("Reset should clear account filter", accountReset)
        assertTrue("Reset should clear category filter", categoryReset)
        assertTrue("Reset should clear date filter", dateReset)
        assertTrue("Reset should clear search query", queryReset)
    }

    @Test
    fun testTransactionsFilterFabMenu_rendersAllFivePillsAndTriggersActions() {
        var categoryClicked = false
        var searchClicked = false
        var dateClicked = false
        var accountClicked = false
        var autoCategorizeClicked = false
        var isExpanded by mutableStateOf(true)

        composeTestRule.setContent {
            DapterTheme {
                ExpressiveBottomNav(
                    currentTab = NavTab.TRANSACTIONS,
                    onTabSelect = {},
                    isFilterMenuExpanded = isExpanded,
                    onActionClick = { isExpanded = !isExpanded }
                )
                if (isExpanded) {
                    TransactionsFilterFabMenu(
                        onCategoryClick = { categoryClicked = true },
                        onSearchClick = { searchClicked = true },
                        onDateClick = { dateClicked = true },
                        onAccountClick = { accountClicked = true },
                        onAutoCategorizeClick = { autoCategorizeClicked = true },
                        selectedCategoryName = "Food",
                        searchQuery = "Wolt",
                        selectedDateRange = DateRangeFilter.TODAY,
                        selectedAccountName = "Kaspi"
                    )
                }
            }
        }

        // Verify FAB menu and all 5 pill items are displayed
        composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_category").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_date").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_account").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fab_menu_item_autocategorize").assertIsDisplayed()

        // When expanded, contextual action button should show "Close Filters" icon
        composeTestRule.onNodeWithContentDescription("Close Filters").assertIsDisplayed()

        // Click each of the 5 FAB menu items
        composeTestRule.onNodeWithTag("fab_menu_item_category").performClick()
        assertTrue("Category FAB pill should invoke onCategoryClick", categoryClicked)

        composeTestRule.onNodeWithTag("fab_menu_item_search").performClick()
        assertTrue("Search FAB pill should invoke onSearchClick", searchClicked)

        composeTestRule.onNodeWithTag("fab_menu_item_date").performClick()
        assertTrue("Date FAB pill should invoke onDateClick", dateClicked)

        composeTestRule.onNodeWithTag("fab_menu_item_account").performClick()
        assertTrue("Account FAB pill should invoke onAccountClick", accountClicked)

        composeTestRule.onNodeWithTag("fab_menu_item_autocategorize").performClick()
        assertTrue("Auto-categorize FAB pill should invoke onAutoCategorizeClick", autoCategorizeClicked)

        // Clicking the contextual close button collapses the FAB menu
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        assertFalse("Clicking close button should collapse menu", isExpanded)
    }

    @Test
    fun testQuickFilterBottomSheet_focusedSectionsRenderSelectively() {
        var focusedSection by mutableStateOf(QuickFilterSection.CATEGORY)
        var customDateOpened = false

        val testAccounts = listOf(
            Account(id = 1L, name = "Kaspi", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "#F44336", balance = 1000.0)
        )
        val testCategories = listOf(
            Category(id = 10L, name = "Restaurants", iconName = "Restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE)
        )

        composeTestRule.setContent {
            DapterTheme {
                QuickFilterBottomSheet(
                    accounts = testAccounts,
                    categories = testCategories,
                    selectedAccountId = null,
                    selectedCategoryId = null,
                    selectedDateRange = DateRangeFilter.THIS_MONTH,
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onDismiss = {},
                    focusedSection = focusedSection,
                    onOpenCustomDateRange = { customDateOpened = true }
                )
            }
        }

        // In CATEGORY section, category chip is visible while search input is hidden
        composeTestRule.onNodeWithText("Restaurants").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_filter_search_input").assertIsNotDisplayed()

        // Switch to SEARCH section
        focusedSection = QuickFilterSection.SEARCH
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_search_input").assertIsDisplayed()

        // Switch to DATE section and verify custom date range button works
        focusedSection = QuickFilterSection.DATE
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_custom_date_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_filter_custom_date_btn").performClick()
        assertTrue("Clicking custom date button should invoke callback", customDateOpened)
    }

    // =========================================================================
    // 5. TRANSACTION ITEM CARD & CLICK INTERACTIONS
    // =========================================================================

    @Test
    fun testActivityTransactionCard_clickAndSelectionModeBehaviors() {
        var cardClicked = false
        var selectionToggled = false
        val tx = Transaction(
            id = 55L,
            accountId = 1L,
            categoryId = 2L,
            amount = 3500.0,
            type = TransactionType.EXPENSE,
            merchant = "Dostyk Plaza",
            timestamp = 1729000000000L
        )
        var isSelectionMode by mutableStateOf(false)

        composeTestRule.setContent {
            DapterTheme {
                ActivityTransactionCard(
                    tx = tx,
                    category = null,
                    account = null,
                    isSelectionMode = isSelectionMode,
                    isSelected = false,
                    onClick = { cardClicked = true },
                    onToggleSelection = { selectionToggled = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("transaction_item_55").performClick()
        assertTrue("Normal click should invoke onClick", cardClicked)
        assertFalse("Normal click should not invoke onToggleSelection", selectionToggled)

        // Selection mode
        cardClicked = false
        selectionToggled = false
        isSelectionMode = true

        composeTestRule.onNodeWithTag("transaction_item_55").performClick()
        assertTrue("Selection mode click should invoke onToggleSelection", selectionToggled)
        assertFalse("Selection mode click should not invoke normal onClick", cardClicked)
    }

    @Test
    fun testDateGroupHeader_zeroBalanceFormatsCleanlyWithoutNegativeZero() {
        composeTestRule.setContent {
            DapterTheme {
                DateGroupHeader(
                    dateTitle = "Today, Oct 15",
                    netBalance = 0.0,
                    dayKey = "2026-10-15"
                )
            }
        }

        composeTestRule.onNodeWithText("0 ₸").assertIsDisplayed()
        composeTestRule.onNodeWithText("-0 ₸").assertDoesNotExist()
    }
}
