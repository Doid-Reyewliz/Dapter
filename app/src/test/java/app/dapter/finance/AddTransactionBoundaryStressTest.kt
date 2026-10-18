package app.dapter.finance

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.performTextReplacement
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
import org.junit.Assert.assertFalse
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
 * Empirical Adversarial & Boundary Stress Test Suite for AddTransactionScreen.
 *
 * Stress-tests:
 * 1. Boundary amounts: 0, negative, non-numeric, multiple decimal points (12.3.4), massive numbers (100 000 000 ₸).
 * 2. Rapid state toggles: Rapid switching between Expense, Income, and Transfer modes;
 *    verifies category card hiding/showing, accounts adaptation, CTA label stability, and subcategory reset.
 * 3. Edge case inputs: Empty merchant name with auto-categorize switch ON, malformed hashtags (# # #test ##abc #kz), long notes.
 * 4. Split bill calculations: Repeating decimals (10 000 / 3), participant steppers (2, 3, 4, 5), zero amounts.
 * 5. Single account boundary condition in Transfer mode (cannot transfer from account to itself).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class AddTransactionBoundaryStressTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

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
        ),
        Account(
            id = 3L,
            name = "USD Vault",
            balance = 1200.0,
            currency = "USD",
            type = AccountType.SAVINGS,
            bankBrand = BankBrand.HALYK,
            colorHex = "#2196F3"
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
        ),
        Category(
            id = 4L,
            name = "Freelance",
            iconName = "work",
            colorHex = "#8E24AA",
            type = TransactionType.INCOME
        )
    )

    private val testSubcategories = listOf(
        Subcategory(id = 101L, categoryId = 2L, name = "Burgers"),
        Subcategory(id = 102L, categoryId = 2L, name = "Coffee")
    )

    // =========================================================================
    // 1. Boundary & Malformed Amounts Stress Tests
    // =========================================================================

    @Test
    fun testAmountBoundary_zeroAndNegative_disablesSave() {
        var saveInvoked = false

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> saveInvoked = true }
                )
            }
        }

        // Initially amount is empty (0.0) -> Save disabled
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performClick()
        assertFalse("Save should not be invoked when amount is empty", saveInvoked)

        // Type "0" -> Save disabled
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextInput("0")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performClick()
        assertFalse("Save should not be invoked when amount is 0", saveInvoked)

        // Type negative sign "-500" -> minus is filtered out, leaving "0500" which equals 500.0 -> valid
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement("-500")
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertTextContains("500")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsEnabled()
    }

    @Test
    fun testAmountBoundary_multipleDotsAndNonNumeric_strictlyFiltered() {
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

        // Non-numeric input: "abc!@#"
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextInput("abc!@#")
        // Amount input remains empty
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()

        // Multiple decimal points pasted at once: "12.3.4" -> rejected because count of dots > 1, amount stays empty
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement("12.3.4")
        // Amount input remains empty (placeholder 0 visible)
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()

        // Valid single decimal: "12.3"
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement("12.3")
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertTextContains("12.3")

        // Subsequently typing a second dot ".4" -> rejected, text remains "12.3"
        composeTestRule.onNodeWithTag("add_tx_amount_input").performTextInput(".4")
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertTextContains("12.3")

        // Single dot alone: "." -> parsedAmount is 0.0 -> Save disabled
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextReplacement(".")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun testAmountBoundary_massiveAmount_formatsAccuratelyAndSaves() {
        var savedAmount: Double? = null

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, amt, _, _, _, _, _, _, _ -> savedAmount = amt }
                )
            }
        }

        // Enter 100 000 000
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextInput("100000000")
        // Verify CTA label shows spaced formatting: "100 000 000"
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo()
            .assertTextContains("100 000 000", substring = true)

        composeTestRule.onNodeWithTag("add_tx_save_btn").performClick()
        assertEquals(100000000.0, savedAmount ?: 0.0, 0.001)
    }

    @Test
    fun testAmountBoundary_fractionalAndQuickIncrementChips() {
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

        // Enter decimal: 25.50
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo().performTextInput("25.5")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo()
            .assertTextContains("25.50", substring = true)

        // Tap +500 ₸ chip -> 25.5 + 500 = 525.50
        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_amount_input").performScrollTo()
            .assertTextContains("525.50")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo()
            .assertTextContains("525.50", substring = true)
    }

    // =========================================================================
    // 2. Rapid State Toggles & State Transition Stress Tests
    // =========================================================================

    @Test
    fun testRapidStateToggles_modeSwitchingAndCategoryFiltering() {
        var lastSavedType: TransactionType? = null
        var lastSavedCategory: Long? = null
        var lastSavedSubcategory: Long? = null

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, type, catId, subCatId, _, _, _, _ ->
                        lastSavedType = type
                        lastSavedCategory = catId
                        lastSavedSubcategory = subCatId
                    }
                )
            }
        }

        // Set amount first so CTA is active
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performScrollTo().performClick()

        // 1. Initial Expense Mode
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Save Expense", substring = true)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_2").assertIsDisplayed()

        // Select Subcategory "Burgers" in Expense mode
        composeTestRule.onNodeWithTag("add_tx_category_chip_2").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Burgers").performScrollTo().performClick()

        // 2. Rapid switch: Expense -> Income
        composeTestRule.onNodeWithTag("add_tx_type_income").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Save Income", substring = true)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_4").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertDoesNotExist()

        // 3. Rapid switch: Income -> Transfer
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Save Transfer", substring = true)
        // Category card must be completely omitted
        composeTestRule.onNodeWithTag("add_tx_category_card").assertDoesNotExist()
        // Destination account selector must be visible
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_to_account_item_2").performScrollTo().assertIsDisplayed()

        // 4. Rapid switch: Transfer -> Expense
        composeTestRule.onNodeWithTag("add_tx_type_expense").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertTextContains("Save Expense", substring = true)
        composeTestRule.onNodeWithTag("add_tx_category_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_category_chip_1").assertIsDisplayed()

        // Save in Expense mode: subcategoryId should be reset to null after switching
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()
        assertEquals(TransactionType.EXPENSE, lastSavedType)
        assertNull("Subcategory should reset on type switch", lastSavedSubcategory)
    }

    @Test
    fun testTransferMode_cannotSelectSourceAsDestination() {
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

        // Switch to Transfer mode
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performScrollTo().performClick()

        // Source account is 1 (Freedom Card). The destination item for account 1 must NOT be enabled.
        composeTestRule.onNodeWithTag("add_tx_account_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_to_account_item_1").assertIsNotEnabled()

        // Destination item for account 2 (Kaspi Gold) must be enabled
        composeTestRule.onNodeWithTag("add_tx_to_account_item_2").assertIsEnabled()
    }

    // =========================================================================
    // 3. Edge Case Inputs Stress Tests
    // =========================================================================

    @Test
    fun testEdgeCases_emptyMerchantWithAutoCategorize_savesGracefully() {
        var savedMerchant: String? = null
        var savedAutoCat: Boolean? = null

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, merch, _, _, autoCat ->
                        savedMerchant = merch
                        savedAutoCat = autoCat
                    }
                )
            }
        }

        // Set valid amount
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performScrollTo().performClick()

        // Toggle Auto-categorize switch ON without typing merchant
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").performClick()
        composeTestRule.onNodeWithTag("add_tx_autocategorize_switch").assertIsOn()

        // Verify subtitle fallback: "Map merchant to category automatically"
        composeTestRule.onNodeWithText("Map merchant to category automatically").assertIsDisplayed()

        // Save
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()

        assertEquals("", savedMerchant)
        assertEquals(true, savedAutoCat)
    }

    @Test
    fun testEdgeCases_malformedHashtagsAndCyrillic_parsedAccurately() {
        var savedTags: List<String>? = null
        var savedNote: String? = null

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, note, tags, _ ->
                        savedNote = note
                        savedTags = tags
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").performScrollTo().performClick()

        // Enter note with malformed hashtags: "# # #test ##abc #123 #казахстан #_tag_"
        val rawNote = "Lunch at cafe # # #test ##abc #123 #казахстан #_tag_"
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_note_tags_input").performTextInput(rawNote)

        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()

        assertEquals(rawNote, savedNote)
        assertNotNull(savedTags)
        val expectedTags = listOf("test", "abc", "123", "казахстан", "_tag_")
        assertEquals(expectedTags, savedTags)
    }

    @Test
    fun testEdgeCases_longNote_doesNotTruncateOrCrash() {
        var savedNote: String? = null
        var savedTags: List<String>? = null

        val longText = "Very detailed expense note ".repeat(50) + "#budget2026 #finance"

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = testAccounts,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, note, tags, _ ->
                        savedNote = note
                        savedTags = tags
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_details_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_note_tags_input").performTextInput(longText)

        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().performClick()

        assertEquals(longText, savedNote)
        assertEquals(listOf("budget2026", "finance"), savedTags)
    }

    // =========================================================================
    // 4. Split Bill Calculations & Steppers Stress Tests
    // =========================================================================

    @Test
    fun testSplitBill_repeatingDecimals_formatsCleanlyWithoutOverflow() {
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

        // Amount: 10 000 ₸
        composeTestRule.onNodeWithTag("add_tx_quick_amount_10000").performScrollTo().performClick()

        // Open Split Bill sheet
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_split_configure_btn").performClick()
        composeTestRule.onNodeWithTag("split_bill_config_sheet").assertIsDisplayed()

        // Default participants: 2 -> 10 000 / 2 = 5 000 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("₸ 5 000")).assertIsDisplayed()

        // Select 3 participants -> 10 000 / 3 = 3 333.3333... -> Formatted as "₸ 3 333"
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("3")).performClick()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("₸ 3 333")).assertIsDisplayed()

        // Select 4 participants -> 10 000 / 4 = 2 500 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("4")).performClick()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("₸ 2 500")).assertIsDisplayed()

        // Select 5 participants -> 10 000 / 5 = 2 000 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("5")).performClick()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("₸ 2 000")).assertIsDisplayed()

        // Close dialog
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.onNodeWithTag("split_bill_config_sheet").assertDoesNotExist()
    }

    @Test
    fun testSplitBill_zeroAmount_formatsZeroCleanly() {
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

        // Open Split Bill sheet with amount = 0
        composeTestRule.onNodeWithTag("add_tx_automation_card").performScrollTo()
        composeTestRule.onNodeWithTag("add_tx_split_configure_btn").performClick()
        composeTestRule.onNodeWithTag("split_bill_config_sheet").assertIsDisplayed()

        // 0 / 2 = 0 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("split_bill_config_sheet")) and hasText("₸ 0")).assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
    }

    // =========================================================================
    // 5. Single Account Boundary Condition in Transfer Mode
    // =========================================================================

    @Test
    fun testSingleAccount_transferMode_disabledSave() {
        val singleAccount = listOf(
            Account(
                id = 99L,
                name = "Single Kaspi",
                balance = 50000.0,
                type = AccountType.DEBIT_CARD,
                bankBrand = BankBrand.KASPI,
                colorHex = "#F44336"
            )
        )

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = singleAccount,
                    categories = testCategories,
                    subcategories = testSubcategories,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        // Set amount
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performScrollTo().performClick()

        // In Expense mode: Save is enabled
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsEnabled()

        // Switch to Transfer mode: Destination account is null (cannot transfer to same account) -> Save must be disabled
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsNotEnabled()
    }
}
