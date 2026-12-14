package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.screens.DebtsScreen
import app.dapter.finance.presentation.screens.ReceiptScannerScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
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
 * Empirical Adversarial Challenge Test Suite for DebtsScreen and ReceiptScannerScreen (Milestone 4).
 *
 * Stress-tests boundary inputs, zero amounts, blank strings, empty accounts/categories lists,
 * corrupt QR/OCR payloads, over-repayments, and transaction sync invariants.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h2000dp", sdk = [36])
class DebtsAndReceiptScannerBoundaryChallengeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private val testAccounts = listOf(
        Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 150000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F44336"),
        Account(id = 2L, name = "Freedom Bank", type = AccountType.DEBIT_CARD, balance = 50000.0, currency = "KZT", bankBrand = BankBrand.FREEDOM, colorHex = "#4CAF50")
    )

    private val testCategories = listOf(
        Category(id = 10L, name = "Продукты", type = TransactionType.EXPENSE, colorHex = "#4CAF50", iconName = "shopping_cart"),
        Category(id = 20L, name = "Кафе и рестораны", type = TransactionType.EXPENSE, colorHex = "#FF9800", iconName = "restaurant")
    )

    // =========================================================================
    // PART 1: DEBTS SCREEN BOUNDARY & ADVERSARIAL CHALLENGES
    // =========================================================================

    @Test
    fun testDebtsScreen_emptyAccountsList_savesDebtWithoutTransaction() {
        val emptyAccountsState = MainUiState(
            accounts = emptyList(),
            categories = testCategories
        )
        val capturedDebts = mutableListOf<Debt>()
        val capturedTransactions = mutableListOf<Transaction>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = emptyAccountsState,
                    onBack = {},
                    initialDebts = emptyList(),
                    onAddDebt = { capturedDebts.add(it) },
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        // Open Add Debt Dialog
        composeTestRule.onNodeWithTag("debts_add_btn").performClick()
        composeTestRule.onNodeWithTag("add_debt_dialog").assertIsDisplayed()

        // Fill contact and valid amount
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Arman")
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("15000")

        // Save button must be enabled even without accounts
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsEnabled().performClick()

        // Debt must be saved with null linkedAccountId
        assertEquals(1, capturedDebts.size)
        assertEquals("Arman", capturedDebts.first().personName)
        assertEquals(15000.0, capturedDebts.first().initialAmount, 0.001)
        assertNull(capturedDebts.first().linkedAccountId)

        // Crucial invariant: zero transactions created when linkedAccountId is null
        assertTrue("No transactions should be generated when accounts list is empty", capturedTransactions.isEmpty())
    }

    @Test
    fun testDebtsScreen_addDebtDialog_zeroAndNegativeAmounts_disabledSave() {
        val capturedDebts = mutableListOf<Debt>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories),
                    onBack = {},
                    initialDebts = emptyList(),
                    onAddDebt = { capturedDebts.add(it) }
                )
            }
        }

        composeTestRule.onNodeWithTag("debts_add_btn").performClick()
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Nurlan")

        // Case A: Zero amount "0" -> Save MUST be disabled
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("0")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsNotEnabled()

        // Case B: Zero decimal "0.00" -> Save MUST be disabled
        composeTestRule.onNodeWithTag("debt_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("0.00")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsNotEnabled()

        // Case C: Comma zero "0,0" -> Save MUST be disabled
        composeTestRule.onNodeWithTag("debt_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("0,0")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsNotEnabled()

        // Case D: Valid positive amount -> Save MUST become enabled
        composeTestRule.onNodeWithTag("debt_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("2500")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsEnabled()
    }

    @Test
    fun testDebtsScreen_addDebtDialog_blankAndWhitespacePersonName_disabledSave() {
        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories),
                    onBack = {},
                    initialDebts = emptyList()
                )
            }
        }

        composeTestRule.onNodeWithTag("debts_add_btn").performClick()
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("50000")

        // Whitespace only in contact name -> Save MUST be disabled
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("     ")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsNotEnabled()

        // Valid contact name -> Save enabled
        composeTestRule.onNodeWithTag("debt_person_input").performTextClearance()
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Timur")
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsEnabled()
    }

    @Test
    fun testDebtsScreen_repayDebtDialog_zeroAndOverRepayment_disabledConfirm() {
        val debt = Debt(
            id = 42L,
            personName = "Asel",
            initialAmount = 10000.0,
            currentAmount = 10000.0,
            type = DebtType.LENT,
            linkedAccountId = 1L
        )

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories),
                    onBack = {},
                    initialDebts = listOf(debt)
                )
            }
        }

        // Open Repay Dialog
        composeTestRule.onNodeWithTag("debt_repay_btn_42").performClick()
        composeTestRule.onNodeWithTag("repay_debt_dialog").assertIsDisplayed()

        // Case A: Zero repayment amount "0" -> Confirm MUST be disabled
        composeTestRule.onNodeWithTag("repay_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("repay_amount_input").performTextInput("0")
        composeTestRule.onNodeWithTag("repay_confirm_btn").assertIsNotEnabled()

        // Case B: Excessive repayment amount > 10000 (e.g. 15000) -> Confirm MUST be disabled
        composeTestRule.onNodeWithTag("repay_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("repay_amount_input").performTextInput("15000")
        composeTestRule.onNodeWithTag("repay_confirm_btn").assertIsNotEnabled()

        // Case C: Exact remaining amount 10000 -> Confirm enabled
        composeTestRule.onNodeWithTag("repay_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("repay_amount_input").performTextInput("10000")
        composeTestRule.onNodeWithTag("repay_confirm_btn").assertIsEnabled()
    }

    @Test
    fun testDebtsScreen_repayDebtDialog_emptyAccountsList_repayWithoutTransaction() {
        val debt = Debt(
            id = 43L,
            personName = "Serik",
            initialAmount = 8000.0,
            currentAmount = 8000.0,
            type = DebtType.LENT
        )
        val capturedTransactions = mutableListOf<Transaction>()
        var repaidAmount = 0.0

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = MainUiState(accounts = emptyList(), categories = testCategories),
                    onBack = {},
                    initialDebts = listOf(debt),
                    onRepayDebt = { _, amt, _ -> repaidAmount = amt },
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        composeTestRule.onNodeWithTag("debt_repay_btn_43").performClick()
        composeTestRule.onNodeWithTag("repay_amount_input").performTextClearance()
        composeTestRule.onNodeWithTag("repay_amount_input").performTextInput("3000")
        composeTestRule.onNodeWithTag("repay_confirm_btn").assertIsEnabled().performClick()

        assertEquals(3000.0, repaidAmount, 0.001)
        assertTrue("No transaction generated when user has no connected accounts", capturedTransactions.isEmpty())
    }

    @Test
    fun testDebtsScreen_kpiCards_zeroDebts_displaysCleanZeroState() {
        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories),
                    onBack = {},
                    initialDebts = emptyList()
                )
            }
        }

        // KPI cards should render "0 ₸" without crashing
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("0 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("0 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("0 ₸")).assertIsDisplayed()

        // Empty state placeholder card is displayed
        composeTestRule.onNodeWithText("Вам никто не должен").assertIsDisplayed()
    }

    // =========================================================================
    // PART 2: RECEIPT SCANNER BOUNDARY & ADVERSARIAL CHALLENGES
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_malformedQrAndGarbageText_doesNotCrash_saveDisabled() {
        val state = MainUiState(accounts = testAccounts, categories = testCategories)

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = state,
                    onBack = {}
                )
            }
        }

        // Garbage input that is neither valid OFD nor readable receipt
        val garbage = "https://invalid.example.com/bogus?foo=bar&test=123\nUnknown garbage token\n%%%$$$@@@"
        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(garbage)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Save button must remain disabled
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun testReceiptScannerScreen_receiptWithZeroPrices_saveDisabled() {
        val state = MainUiState(accounts = testAccounts, categories = testCategories)

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = state,
                    onBack = {}
                )
            }
        }

        val zeroReceipt = """
            Мини-маркет
            Бесплатный пакет 0.00
            Купон на скидку 0 ₸
            ИТОГО: 0.00
        """.trimIndent()

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(zeroReceipt)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Zero total -> Save button must be disabled
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun testReceiptScannerScreen_emptyAccountsList_saveDisabledEvenWithValidReceipt() {
        val stateWithoutAccounts = MainUiState(
            accounts = emptyList(),
            categories = testCategories
        )

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = stateWithoutAccounts,
                    onBack = {}
                )
            }
        }

        val validReceipt = """
            Magnum Supermarket
            Молоко 580 ₸
            ИТОГО: 580.00
        """.trimIndent()

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(validReceipt)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Valid amount (580) was parsed, BUT there are no accounts -> Save button MUST be disabled
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun testReceiptScannerScreen_emptyCategoriesList_saveDisabledEvenWithValidReceipt() {
        val stateWithoutCategories = MainUiState(
            accounts = testAccounts,
            categories = emptyList(),
            selectedAccountId = 1L
        )

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = stateWithoutCategories,
                    onBack = {}
                )
            }
        }

        val validReceipt = """
            Magnum Supermarket
            Молоко 580 ₸
            ИТОГО: 580.00
        """.trimIndent()

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(validReceipt)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Valid amount (580) and account exist, BUT there are no categories -> Save button MUST be disabled
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun testReceiptScannerScreen_itemsWithoutSummaryLine_calculatesSumOfItems() {
        var savedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories, selectedAccountId = 1L),
                    onBack = {},
                    onSaveTransaction = { savedTx = it }
                )
            }
        }

        // Receipt with 3 items and NO "ИТОГО" summary line
        val receiptNoSummary = """
            Кофейня Саржайлау
            Капучино 1100
            Круассан 800
            Вода 350
        """.trimIndent()

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(receiptNoSummary)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Total should sum: 1100 + 800 + 350 = 2250 ₸
        val saveBtn = composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo()
        saveBtn.assertIsEnabled()
        saveBtn.assertTextContains("2 250", substring = true)

        saveBtn.performClick()
        assertNotNull(savedTx)
        assertEquals(2250.0, savedTx!!.amount, 0.001)
        assertEquals("Кофейня Саржайлау", savedTx!!.merchant)
        assertTrue(savedTx!!.note.contains("Капучино"))
        assertTrue(savedTx!!.note.contains("Круассан"))
        assertTrue(savedTx!!.note.contains("Вода"))
    }

    @Test
    fun testReceiptScannerScreen_blankMerchantFallback_defaultsSafely() {
        var savedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = MainUiState(accounts = testAccounts, categories = testCategories, selectedAccountId = 1L),
                    onBack = {},
                    onSaveTransaction = { savedTx = it }
                )
            }
        }

        // Clear merchant input and set amount
        composeTestRule.onNodeWithTag("receipt_amount_input").performScrollTo().performTextInput("1750")
        composeTestRule.onNodeWithTag("receipt_merchant_input").performScrollTo().performTextClearance()

        // Click save
        val saveBtn = composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo()
        saveBtn.assertIsEnabled().performClick()

        assertNotNull(savedTx)
        assertEquals("Чек покупки", savedTx!!.merchant)
        assertEquals(1750.0, savedTx!!.amount, 0.001)
    }
}
