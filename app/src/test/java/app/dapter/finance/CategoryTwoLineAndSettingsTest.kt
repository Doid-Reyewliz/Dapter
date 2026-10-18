package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.dialogs.AddBudgetDialog
import app.dapter.finance.presentation.dialogs.AddRecurringRuleDialog
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.EditTransactionDialog
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.screens.SettingsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h2000dp", sdk = [36])
class CategoryTwoLineAndSettingsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private val testCategories = listOf(
        Category(id = 1L, name = "Groceries", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE, keywords = emptyList()),
        Category(id = 2L, name = "Transport", iconName = "directions_bus", colorHex = "#2196F3", type = TransactionType.EXPENSE, keywords = emptyList()),
        Category(id = 3L, name = "Dining", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE, keywords = emptyList()),
        Category(id = 4L, name = "Shopping", iconName = "shopping_bag", colorHex = "#9C27B0", type = TransactionType.EXPENSE, keywords = emptyList()),
        Category(id = 5L, name = "Entertainment", iconName = "movie", colorHex = "#E91E63", type = TransactionType.EXPENSE, keywords = emptyList()),
        Category(id = 6L, name = "Health", iconName = "fitness_center", colorHex = "#00BCD4", type = TransactionType.EXPENSE, keywords = emptyList())
    )

    private val testSubcategories = listOf(
        Subcategory(id = 101L, categoryId = 1L, name = "Supermarket", iconName = "store", keywords = emptyList()),
        Subcategory(id = 102L, categoryId = 1L, name = "Bakery", iconName = "bakery_dining", keywords = emptyList()),
        Subcategory(id = 103L, categoryId = 1L, name = "Butcher", iconName = "kebab_dining", keywords = emptyList()),
        Subcategory(id = 104L, categoryId = 1L, name = "Dairy", iconName = "local_drink", keywords = emptyList())
    )

    private val testAccounts = listOf(
        Account(id = 1L, name = "Kaspi Gold", balance = 50000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "#F44336"),
        Account(id = 2L, name = "Halyk Card", balance = 30000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.HALYK, colorHex = "#00834B")
    )

    private val testTx = Transaction(
        id = 10L,
        accountId = 1L,
        amount = 1500.0,
        type = TransactionType.EXPENSE,
        categoryId = 1L,
        subcategoryId = 101L,
        merchant = "Magnum",
        timestamp = 1700000000000L,
        note = "Weekly groceries",
        tags = listOf("#groceries"),
        isVerifiedFromStatement = false,
        isExcludedFromAnalytics = false
    )

    // =========================================================================
    // R2: 2-Line Category & Subcategory Selection Tests
    // =========================================================================

    @Test
    fun testEditTransactionDialog_categoryAndSubcategory_renderedInTwoLines() {
        var confirmedCatId = -1L
        var confirmedSubId: Long? = -1L

        composeTestRule.setContent {
            DapterTheme {
                EditTransactionDialog(
                    transaction = testTx,
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _, catId, _, _, _, _, subId ->
                        confirmedCatId = catId
                        confirmedSubId = subId
                    }
                )
            }
        }

        // Verify categories exist and are visible
        composeTestRule.onNodeWithTag("edit_tx_cat_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_cat_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_cat_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_tx_cat_4").assertIsDisplayed()

        val boundsCat1 = composeTestRule.onNodeWithTag("edit_tx_cat_1").getBoundsInRoot()
        val boundsCat2 = composeTestRule.onNodeWithTag("edit_tx_cat_2").getBoundsInRoot()
        val boundsCat3 = composeTestRule.onNodeWithTag("edit_tx_cat_3").getBoundsInRoot()
        val boundsCat4 = composeTestRule.onNodeWithTag("edit_tx_cat_4").getBoundsInRoot()

        // Row 1 (cat 1, cat 3) must be on the top line; Row 2 (cat 2, cat 4) must be on the bottom line
        assertTrue(
            "Row 2 (Transport) top (${boundsCat2.top.value}) must be greater than Row 1 (Groceries) top (${boundsCat1.top.value})",
            boundsCat2.top.value > boundsCat1.top.value
        )
        assertTrue(
            "Row 1 items (Groceries & Dining) must have identical top coordinate",
            abs(boundsCat1.top.value - boundsCat3.top.value) < 2f
        )
        assertTrue(
            "Row 2 items (Transport & Shopping) must have identical top coordinate",
            abs(boundsCat2.top.value - boundsCat4.top.value) < 2f
        )

        // Subcategories check:
        // subOptions = [null (None), sub1 (Supermarket), sub2 (Bakery), sub3 (Butcher), sub4 (Dairy)]
        // Row 1: index 0 (None), index 2 (Bakery), index 4 (Dairy)
        // Row 2: index 1 (Supermarket), index 3 (Butcher)
        composeTestRule.onNodeWithText("None").assertIsDisplayed()
        composeTestRule.onNodeWithText("Supermarket").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bakery").assertIsDisplayed()
        composeTestRule.onNodeWithText("Butcher").assertIsDisplayed()

        val boundsNone = composeTestRule.onNodeWithText("None").getBoundsInRoot()
        val boundsSuper = composeTestRule.onNodeWithText("Supermarket").getBoundsInRoot()
        val boundsBakery = composeTestRule.onNodeWithText("Bakery").getBoundsInRoot()
        val boundsButcher = composeTestRule.onNodeWithText("Butcher").getBoundsInRoot()

        assertTrue(
            "Subcategory Row 2 (Supermarket) top (${boundsSuper.top.value}) must be below Row 1 (None) top (${boundsNone.top.value})",
            boundsSuper.top.value > boundsNone.top.value
        )
        assertTrue(
            "Subcategory Row 1 items (None & Bakery) must have matching top",
            abs(boundsNone.top.value - boundsBakery.top.value) < 2f
        )
        assertTrue(
            "Subcategory Row 2 items (Supermarket & Butcher) must have matching top",
            abs(boundsSuper.top.value - boundsButcher.top.value) < 2f
        )
    }

    @Test
    fun testAddTransactionScreen_categoryAndSubcategory_renderedInTwoLines() {
        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        // Scroll to category card first
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()

        // Verify Category Pills in 2 lines
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_4").assertIsDisplayed()

        val boundsCat1 = composeTestRule.onNodeWithTag("add_tx_category_chip_1").getBoundsInRoot()
        val boundsCat2 = composeTestRule.onNodeWithTag("add_tx_category_chip_2").getBoundsInRoot()
        val boundsCat3 = composeTestRule.onNodeWithTag("add_tx_category_chip_3").getBoundsInRoot()
        val boundsCat4 = composeTestRule.onNodeWithTag("add_tx_category_chip_4").getBoundsInRoot()

        assertTrue(
            "Category chip 2 top (${boundsCat2.top.value}) must be greater than chip 1 top (${boundsCat1.top.value})",
            boundsCat2.top.value > boundsCat1.top.value
        )
        assertTrue(
            "Category chip 1 & chip 3 (Row 1) must have identical top",
            abs(boundsCat1.top.value - boundsCat3.top.value) < 2f
        )
        assertTrue(
            "Category chip 2 & chip 4 (Row 2) must have identical top",
            abs(boundsCat2.top.value - boundsCat4.top.value) < 2f
        )

        // Subcategory Chips:
        // currentSubs for selected Groceries (cat 1) = [Supermarket (101), Bakery (102), Butcher (103), Dairy (104)]
        // subRow1 = Supermarket (101), Butcher (103)
        // subRow2 = Bakery (102), Dairy (104)
        composeTestRule.onNodeWithTag("add_tx_subcategory_chip_101").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_subcategory_chip_102").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_subcategory_chip_103").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_subcategory_chip_104").performScrollTo().assertIsDisplayed()

        val boundsSub101 = composeTestRule.onNodeWithTag("add_tx_subcategory_chip_101").getBoundsInRoot()
        val boundsSub102 = composeTestRule.onNodeWithTag("add_tx_subcategory_chip_102").getBoundsInRoot()
        val boundsSub103 = composeTestRule.onNodeWithTag("add_tx_subcategory_chip_103").getBoundsInRoot()
        val boundsSub104 = composeTestRule.onNodeWithTag("add_tx_subcategory_chip_104").getBoundsInRoot()

        assertTrue(
            "Subcategory chip 102 top (${boundsSub102.top.value}) must be below chip 101 top (${boundsSub101.top.value})",
            boundsSub102.top.value > boundsSub101.top.value
        )
        assertTrue(
            "Subcategory chip 101 & 103 (Row 1) must have matching top",
            abs(boundsSub101.top.value - boundsSub103.top.value) < 2f
        )
        assertTrue(
            "Subcategory chip 102 & 104 (Row 2) must have matching top",
            abs(boundsSub102.top.value - boundsSub104.top.value) < 2f
        )
    }

    @Test
    fun testDialogs_addTransactionDialog_renderedInTwoLines() {
        composeTestRule.setContent {
            DapterTheme {
                AddTransactionDialog(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithText("Groceries").assertIsDisplayed()
        composeTestRule.onNodeWithText("Transport").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dining").assertIsDisplayed()
        composeTestRule.onNodeWithText("Shopping").assertIsDisplayed()

        val cat1Bounds = composeTestRule.onNodeWithText("Groceries").getBoundsInRoot()
        val cat2Bounds = composeTestRule.onNodeWithText("Transport").getBoundsInRoot()
        val cat3Bounds = composeTestRule.onNodeWithText("Dining").getBoundsInRoot()
        val cat4Bounds = composeTestRule.onNodeWithText("Shopping").getBoundsInRoot()

        assertTrue(
            "Category row 2 (${cat2Bounds.top.value}) must be below row 1 (${cat1Bounds.top.value})",
            cat2Bounds.top.value > cat1Bounds.top.value
        )
        assertTrue(abs(cat1Bounds.top.value - cat3Bounds.top.value) < 2f)
        assertTrue(abs(cat2Bounds.top.value - cat4Bounds.top.value) < 2f)
    }

    @Test
    fun testDialogs_addBudgetDialog_renderedInTwoLines() {
        composeTestRule.setContent {
            DapterTheme {
                AddBudgetDialog(
                    categories = testCategories,
                    onDismiss = {},
                    onConfirm = { _, _, _ -> }
                )
            }
        }

        val cat1Bounds = composeTestRule.onNodeWithText("Groceries").getBoundsInRoot()
        val cat2Bounds = composeTestRule.onNodeWithText("Transport").getBoundsInRoot()
        val cat3Bounds = composeTestRule.onNodeWithText("Dining").getBoundsInRoot()

        assertTrue("Category row 2 must be below row 1", cat2Bounds.top.value > cat1Bounds.top.value)
        assertTrue(abs(cat1Bounds.top.value - cat3Bounds.top.value) < 2f)
    }

    @Test
    fun testDialogs_addRecurringRuleDialog_renderedInTwoLines() {
        composeTestRule.setContent {
            DapterTheme {
                AddRecurringRuleDialog(
                    accounts = testAccounts,
                    categories = testCategories,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithText("Groceries").assertIsDisplayed()
        composeTestRule.onNodeWithText("Transport").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dining").assertIsDisplayed()

        val cat1Bounds = composeTestRule.onNodeWithText("Groceries").getBoundsInRoot()
        val cat2Bounds = composeTestRule.onNodeWithText("Transport").getBoundsInRoot()
        val cat3Bounds = composeTestRule.onNodeWithText("Dining").getBoundsInRoot()

        assertTrue("Category row 2 must be below row 1", cat2Bounds.top.value > cat1Bounds.top.value)
        assertTrue(abs(cat1Bounds.top.value - cat3Bounds.top.value) < 2f)
    }

    // =========================================================================
    // R3: Remove "Restore Demo Data" from Settings Tests
    // =========================================================================

    @Test
    fun testSettingsScreen_doesNotContainRestoreDemoData_andPreservesDeleteAllData() {
        var deleteAllDataTriggered = false

        composeTestRule.setContent {
            DapterTheme {
                SettingsScreen(
                    state = MainUiState(),
                    onDeleteAllData = { deleteAllDataTriggered = true },
                    onToggleDynamicColor = {},
                    onEditProfileClick = {},
                    onNavigateTab = {}
                )
            }
        }

        // 1. restore_demo_data_btn must NOT exist in the semantics tree
        composeTestRule.onNodeWithTag("restore_demo_data_btn").assertDoesNotExist()

        // 2. Text "Restore Demo Data" must NOT exist
        composeTestRule.onNodeWithText("Restore Demo Data").assertDoesNotExist()

        // 3. "Delete All Data" must be present and visible
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("delete_all_data_btn"))
        composeTestRule.onNodeWithTag("delete_all_data_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete All Data").assertIsDisplayed()

        // 4. Click "Delete All Data" to trigger confirmation dialog
        composeTestRule.onNodeWithTag("delete_all_data_btn").performClick()

        // 5. Confirmation dialog must appear with "confirm_delete_all_data_btn"
        composeTestRule.onNodeWithTag("confirm_delete_all_data_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete Everything").assertIsDisplayed()

        // 6. Click confirm button and verify callback fires
        composeTestRule.onNodeWithTag("confirm_delete_all_data_btn").performClick()
        assertTrue("onDeleteAllData must be triggered upon confirmation", deleteAllDataTriggered)
    }
}
