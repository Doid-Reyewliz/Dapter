package app.dapter.finance

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Comprehensive Robolectric Compose UI Test Suite for the full-screen AddTransactionScreen.
 *
 * Validates the 5 key acceptance criteria:
 * 1. Initial layout and all visual sections rendering (header, pill selector, hero card, category card, accounts card, details card, automation card, Save CTA)
 * 2. Quick increment amount chips accumulating amount and dynamically updating bottom CTA text
 * 3. 3-Way type selector switching between Expense, Income, and Transfer (omitting category card and displaying destination accounts)
 * 4. Interactive controls, category/account selection, text inputs, auto-categorize switch, and dialog triggers
 * 5. Primary Save CTA validation and callback payload integrity for both Expense and Transfer transactions
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class AddTransactionScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    // Pure domain model test fixtures
    private val testAccounts = listOf(
        Account(
            id = 1L,
            name = "Freedom Card",
            balance = 69291.0,
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.FREEDOM,
            colorHex = "#00A887"
        ),
        Account(
            id = 2L,
            name = "Kaspi Gold",
            balance = 150000.0,
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.KASPI,
            colorHex = "#F44336"
        )
    )

    private val testCategories = listOf(
        Category(
            id = 1L,
            name = "Groceries",
            iconName = "shopping_cart",
            colorHex = "#00A887",
            type = TransactionType.EXPENSE
        ),
        Category(
            id = 2L,
            name = "Food & Dining",
            iconName = "restaurant",
            colorHex = "#FF5722",
            type = TransactionType.EXPENSE
        ),
        Category(
            id = 3L,
            name = "Salary",
            iconName = "payments",
            colorHex = "#4CAF50",
            type = TransactionType.INCOME
        )
    )

    private val testSubcategories = listOf(
        Subcategory(id = 101L, categoryId = 2L, name = "Burgers"),
        Subcategory(id = 102L, categoryId = 2L, name = "Coffee")
    )

    // =========================================================================
    // Criterion 1: Initial Layout & Key Sections Rendering
    // =========================================================================
    @Test
    fun testAddTransactionScreen_initialLayoutAndSectionsRender() {
        var backClicked = false
        var avatarClicked = false
        var allCategoriesClicked = false

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    userProfile = UserProfile(),
                    onBackClick = { backClicked = true },
                    onProfileAvatarClick = { avatarClicked = true },
                    onAllCategoriesClick = { allCategoriesClicked = true },
                    onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        // 1. Top Header: back button and profile avatar button
        composeTestRule.onNodeWithTag("add_tx_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_profile_avatar_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Transaction").assertIsDisplayed()

        // Verify click callbacks
        composeTestRule.onNodeWithTag("add_tx_back_btn").performClick()
        assertTrue("onBackClick should be invoked", backClicked)

        composeTestRule.onNodeWithTag("add_tx_profile_avatar_btn").performClick()
        assertTrue("onProfileAvatarClick should be invoked", avatarClicked)

        // 2. 3-Way Segmented Pill Selector
        composeTestRule.onNodeWithTag("add_tx_type_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_type_expense").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_type_income").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_type_transfer").assertIsDisplayed()

        // 3. Hero Amount Card & Quick Increment Chips
        composeTestRule.onNodeWithTag("add_tx_amount_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_hero_subtitle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_5000").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_10000").assertIsDisplayed()

        // 4. Category Card & Banner (scroll to ensure visibility)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_selected_category_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_all_categories_btn").assertIsDisplayed()

        // 5. Payment Account Card
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_account_item_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_account_item_2").assertIsDisplayed()

        // 6. Details Card
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_merchant_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_merchant_history_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_time_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_time_change_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_note_tags_input").assertIsDisplayed()

        // 7. Automation Card
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_split_configure_btn").assertIsDisplayed()

        // 8. Primary Save CTA
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // Criterion 2: Quick-Increment Amount Chips & CTA Label Accumulation
    // =========================================================================
    @Test
    fun testQuickIncrementAmountChips_accumulatesAndUpdatesCta() {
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

        // Tap +500 ₸ -> amount becomes 500
        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().assertTextContains("500")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("500", substring = true)

        // Tap +1 000 ₸ -> amount becomes 1 500 (1500)
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().assertTextContains("1500")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("1 500", substring = true)

        // Tap +5 000 ₸ -> amount becomes 6 500 (6500)
        composeTestRule.onNodeWithTag("add_tx_quick_amount_5000").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().assertTextContains("6500")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("6 500", substring = true)

        // Tap +10 000 ₸ -> amount becomes 16 500 (16500)
        composeTestRule.onNodeWithTag("add_tx_quick_amount_10000").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().assertTextContains("16500")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("16 500", substring = true)
    }

    // =========================================================================
    // Criterion 3: Type Selector Switches Categories & Shows Transfer Accounts
    // =========================================================================
    @Test
    fun testTypeSelector_switchesCategoriesAndShowsTransferAccounts() {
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

        // 1. Initial Expense Mode: CTA contains "Expense", category chip 1 (Groceries) is visible
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Expense", substring = true)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertIsDisplayed()

        // 2. Switch to Income Mode
        composeTestRule.onNodeWithTag("add_tx_type_income").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Income", substring = true)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertDoesNotExist()

        // 3. Switch to Transfer Mode
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Transfer", substring = true)

        // Category card must be omitted in Transfer mode
        composeTestRule.onNodeWithTag("add_tx_category_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("add_tx_selected_category_banner").assertDoesNotExist()

        // Destination account selector must be displayed
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_to_account_item_2").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // Criterion 4: Interactive Controls & Dialog Triggers
    // =========================================================================
    @Test
    fun testInteractiveControls_andDialogTriggers() {
        val testMerchants = listOf("Wolt Delivery", "Magnum Express")

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    recentMerchants = testMerchants,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        // 1. Select Category 2 (Food & Dining)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_category_chip_2").performScrollTo().performClick()
        composeTestRule.onAllNodesWithText("Food & Dining").assertCountEquals(2)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("add_tx_selected_category_banner")) and hasText("Food & Dining")).assertIsDisplayed()

        // 2. Select Subcategory "Burgers"
        composeTestRule.onNodeWithText("Burgers").performScrollTo().performClick()

        // 3. Select Account 2 (Kaspi Gold)
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_account_item_2").performScrollTo().performClick()

        // 4. Enter Merchant & Tags
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_merchant_input").performTextInput("Wolt Delivery")
        composeTestRule.onNodeWithTag("add_tx_merchant_input").assertTextContains("Wolt Delivery")

        composeTestRule.onNodeWithTag("add_tx_note_tags_input").performTextInput("#dinner #burgers")
        composeTestRule.onNodeWithTag("add_tx_note_tags_input").assertTextContains("#dinner #burgers")

        // 5. Toggle Auto-categorize switch ON
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").performClick()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").assertIsOn()

        // 6. Open Merchant History Dialog, select a merchant from history
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_merchant_history_btn").performClick()
        composeTestRule.onNodeWithText("Recent Merchants").assertIsDisplayed()
        composeTestRule.onNodeWithText("Magnum Express").performClick()
        composeTestRule.onNodeWithText("Recent Merchants").assertDoesNotExist()
        composeTestRule.onNodeWithTag("add_tx_merchant_input").assertTextContains("Magnum Express")

        // 7. Open Time Change Dialog and dismiss via "Now"
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_time_change_btn").performClick()
        composeTestRule.onNodeWithText("Transaction Time").assertIsDisplayed()
        composeTestRule.onNodeWithText("Now").performClick()
        composeTestRule.onNodeWithText("Transaction Time").assertDoesNotExist()

        // 8. Open Split Bill Configuration Sheet and dismiss via "Close"
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_split_configure_btn").performClick()
        composeTestRule.onNodeWithTag("split_bill_config_sheet").assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("Split Bill (Складчина)")).assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.onNodeWithTag("split_bill_config_sheet").assertDoesNotExist()

        // 9. Open All Categories Dialog and dismiss via "Close"
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_all_categories_btn").performClick()
        composeTestRule.onNodeWithText("All Categories").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.onNodeWithText("All Categories").assertDoesNotExist()
    }

    // =========================================================================
    // Criterion 5: Save Button Callback Invocations with Full Payload
    // =========================================================================
    @Test
    fun testSaveButton_invokesCallbackWithFullPayload() {
        var savedAccountId: Long? = null
        var savedToAccountId: Long? = null
        var savedAmount: Double? = null
        var savedType: TransactionType? = null
        var savedCategoryId: Long? = null
        var savedSubcategoryId: Long? = null
        var savedMerchant: String? = null
        var savedNote: String? = null
        var savedTags: List<String>? = null
        var savedAutoCategorize: Boolean? = null

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { accId, toAccId, amt, type, catId, subCatId, merch, note, tags, autoCat ->
                        savedAccountId = accId
                        savedToAccountId = toAccId
                        savedAmount = amt
                        savedType = type
                        savedCategoryId = catId
                        savedSubcategoryId = subCatId
                        savedMerchant = merch
                        savedNote = note
                        savedTags = tags
                        savedAutoCategorize = autoCat
                    }
                )
            }
        }

        // 1. Initial State: Amount is 0; tapping Save must NOT invoke callback
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()
        assertNull("Save should be disabled when amount is 0", savedAmount)

        // 2. Select Category 2 (Food & Dining) and subcategory 101L (Burgers)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_category_chip_2").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Burgers").performScrollTo().performClick()

        // 3. Select Account 1 (Freedom Card)
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_account_item_1").performScrollTo().performClick()

        // 4. Set Amount via quick increment chip (+5 000 ₸)
        composeTestRule.onNodeWithTag("add_tx_amount_hero_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_5000").performScrollTo().performClick()

        // 5. Input Merchant
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_merchant_input").performTextInput("Wolt Delivery")

        // 6. Input Note with hashtags
        composeTestRule.onNodeWithTag("add_tx_note_tags_input").performTextInput("Family dinner #dinner #burgers")

        // 7. Toggle Auto-categorize switch ON
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").performClick()

        // 8. Click Save Button
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()

        // 9. Verify Expense Payload
        assertEquals("Account ID mismatch", 1L, savedAccountId)
        assertNull("ToAccount ID should be null for Expense", savedToAccountId)
        assertEquals("Amount mismatch", 5000.0, savedAmount ?: 0.0, 0.001)
        assertEquals("Transaction type mismatch", TransactionType.EXPENSE, savedType)
        assertEquals("Category ID mismatch", 2L, savedCategoryId)
        assertEquals("Subcategory ID mismatch", 101L, savedSubcategoryId)
        assertEquals("Merchant mismatch", "Wolt Delivery", savedMerchant)
        assertEquals("Note mismatch", "Family dinner #dinner #burgers", savedNote)
        assertNotNull("Tags should not be null", savedTags)
        assertEquals("Parsed tags mismatch", listOf("dinner", "burgers"), savedTags)
        assertEquals("Auto-categorize flag mismatch", true, savedAutoCategorize)

        // 10. Verify Transfer Mode Save
        // Reset captured state
        savedAccountId = null
        savedToAccountId = null
        savedAmount = null
        savedType = null

        // Switch to Transfer Mode
        composeTestRule.onNodeWithTag("add_tx_type_selector").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performClick()

        // Select Destination Account (Kaspi Gold, id = 2)
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_to_account_item_2").performScrollTo().performClick()

        // Save Transfer
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()

        // Verify Transfer Payload
        assertEquals("Transfer source account mismatch", 1L, savedAccountId)
        assertEquals("Transfer destination account mismatch", 2L, savedToAccountId)
        assertEquals("Transfer amount mismatch", 5000.0, savedAmount ?: 0.0, 0.001)
        assertEquals("Transfer type mismatch", TransactionType.TRANSFER, savedType)
    }
}
