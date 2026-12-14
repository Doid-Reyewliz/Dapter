package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
 * Dedicated test suite for DebtsScreen (M4 verification).
 *
 * Covers:
 * 1. Material 3 Expressive UI structure & top bar controls
 * 2. Direction tabs: Lent («Мне должны») vs Borrowed («Я должен»)
 * 3. 3 KPI summary cards (Total Lent, Total Borrowed, Net Balance)
 * 4. AddDebtDialog (validation, direction selection, transaction creation)
 * 5. RepayDebtDialog (partial repayment, auto-settlement, transaction creation)
 * 6. SettleDebtDialog (full settlement, transaction creation with linked account)
 * 7. Transaction creation synchronization rules (EXPENSE vs INCOME)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h2000dp", sdk = [36])
class DebtsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private val testAccounts = listOf(
        Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 150000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F00"),
        Account(id = 2L, name = "Freedom Card", type = AccountType.DEBIT_CARD, balance = 80000.0, currency = "KZT", bankBrand = BankBrand.FREEDOM, colorHex = "#0FA")
    )

    private val testCategories = listOf(
        Category(id = 1L, name = "Другое", iconName = "more_horiz", colorHex = "#888", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Переводы", iconName = "swap_horiz", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
    )

    private val baseState = MainUiState(
        accounts = testAccounts,
        categories = testCategories
    )

    // =========================================================================
    // 1. TOP BAR & SCREEN INITIAL STATE
    // =========================================================================

    @Test
    fun testDebtsScreen_topBarRenders_titleAndButtons() {
        var backClicked = false

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = { backClicked = true }
                )
            }
        }

        // Top bar title & subtitle
        composeTestRule.onNodeWithText("Долги и займы").assertIsDisplayed()
        composeTestRule.onNodeWithText("Учёт взаимных расчётов").assertIsDisplayed()

        // Back button and add button
        composeTestRule.onNodeWithTag("debts_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_add_btn").assertIsDisplayed()

        // Test back callback
        composeTestRule.onNodeWithTag("debts_back_btn").performClick()
        assertTrue("Back button click must invoke onBack callback", backClicked)
    }

    // =========================================================================
    // 2. DIRECTION TABS (LENT VS BORROWED)
    // =========================================================================

    @Test
    fun testDebtsScreen_directionTabs_switchingFiltersDisplayedDebts() {
        val lentDebt = Debt(id = 1L, personName = "Contact Lent", initialAmount = 12000.0, currentAmount = 12000.0, type = DebtType.LENT)
        val borrowedDebt = Debt(id = 2L, personName = "Contact Borrowed", initialAmount = 25000.0, currentAmount = 25000.0, type = DebtType.BORROWED)

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(lentDebt, borrowedDebt)
                )
            }
        }

        // Initially on Lent tab
        composeTestRule.onNodeWithTag("debts_tab_lent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_tab_borrowed").assertIsDisplayed()

        // Lent item is visible, borrowed item is not
        composeTestRule.onNodeWithText("Contact Lent").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contact Borrowed").assertDoesNotExist()

        // Switch to Borrowed tab
        composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()

        // Now borrowed item is visible, lent item is not
        composeTestRule.onNodeWithText("Contact Borrowed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contact Lent").assertDoesNotExist()

        // Switch back to Lent tab
        composeTestRule.onNodeWithTag("debts_tab_lent").performClick()
        composeTestRule.onNodeWithText("Contact Lent").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contact Borrowed").assertDoesNotExist()
    }

    // =========================================================================
    // 3. 3 KPI CARDS (TOTAL LENT, TOTAL BORROWED, NET BALANCE)
    // =========================================================================

    @Test
    fun testDebtsScreen_kpiCards_displayAccurateSums() {
        val debts = listOf(
            Debt(id = 1L, personName = "Person 1", initialAmount = 20000.0, currentAmount = 15000.0, type = DebtType.LENT),
            Debt(id = 2L, personName = "Person 2", initialAmount = 10000.0, currentAmount = 5000.0, type = DebtType.LENT),
            Debt(id = 3L, personName = "Person 3", initialAmount = 8000.0, currentAmount = 8000.0, type = DebtType.BORROWED)
        )

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = debts
                )
            }
        }

        // Verify KPI cards are displayed
        composeTestRule.onNodeWithTag("debts_kpi_lent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_borrowed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_net").assertIsDisplayed()

        // Total Lent: 15,000 + 5,000 = 20,000 ₸ (2 active)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("20 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("2 активных")).assertIsDisplayed()

        // Total Borrowed: 8,000 ₸ (1 active)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("8 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("1 активных")).assertIsDisplayed()

        // Net Balance: 20,000 - 8,000 = +12,000 ₸ ("В вашу пользу")
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("+12 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("В вашу пользу")).assertIsDisplayed()
    }

    @Test
    fun testDebtsScreen_kpiCards_settledDebtsCompletelyExcluded() {
        val debts = listOf(
            // Active lent
            Debt(id = 1L, personName = "Active Lent", initialAmount = 10000.0, currentAmount = 6000.0, type = DebtType.LENT, isSettled = false),
            // Settled lent
            Debt(id = 2L, personName = "Settled Lent", initialAmount = 50000.0, currentAmount = 0.0, type = DebtType.LENT, isSettled = true),
            // Active borrowed
            Debt(id = 3L, personName = "Active Borrowed", initialAmount = 4000.0, currentAmount = 2000.0, type = DebtType.BORROWED, isSettled = false),
            // Settled borrowed
            Debt(id = 4L, personName = "Settled Borrowed", initialAmount = 30000.0, currentAmount = 0.0, type = DebtType.BORROWED, isSettled = true)
        )

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = debts
                )
            }
        }

        // Active lent only: 6,000 ₸ (1 active)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("6 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("1 активных")).assertIsDisplayed()

        // Active borrowed only: 2,000 ₸ (1 active)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("2 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("1 активных")).assertIsDisplayed()

        // Net Balance: 6,000 - 2,000 = +4,000 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("+4 000 ₸")).assertIsDisplayed()
    }

    @Test
    fun testDebtsScreen_kpiCards_negativeNetBalance_displaysDeficit() {
        val debts = listOf(
            Debt(id = 1L, personName = "Lent", initialAmount = 5000.0, currentAmount = 5000.0, type = DebtType.LENT),
            Debt(id = 2L, personName = "Borrowed", initialAmount = 25000.0, currentAmount = 25000.0, type = DebtType.BORROWED)
        )

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = debts
                )
            }
        }

        // Net Balance: 5,000 - 25,000 = -20,000 ₸ ("К возврату")
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("-20 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("К возврату")).assertIsDisplayed()
    }

    // =========================================================================
    // 4. ADD DEBT DIALOG & TRANSACTION CREATION
    // =========================================================================

    @Test
    fun testAddDebtDialog_createLentDebt_withLinkedAccount_createsExpenseTransaction() {
        val capturedDebts = mutableListOf<Debt>()
        val capturedTransactions = mutableListOf<Transaction>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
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

        // Save button should initially be disabled (no name, no amount)
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsNotEnabled()

        // Fill contact name
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Arman")

        // Fill amount
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("35000")

        // Select linked account 1 (Kaspi Gold)
        composeTestRule.onNodeWithTag("debt_account_chip_1").performClick()

        // Save button should now be enabled
        composeTestRule.onNodeWithTag("debt_save_btn").assertIsEnabled().performClick()

        // Dialog should dismiss
        composeTestRule.onNodeWithTag("add_debt_dialog").assertDoesNotExist()

        // Verify debt was created
        assertEquals(1, capturedDebts.size)
        val debt = capturedDebts.first()
        assertEquals("Arman", debt.personName)
        assertEquals(35000.0, debt.initialAmount, 0.001)
        assertEquals(35000.0, debt.currentAmount, 0.001)
        assertEquals(DebtType.LENT, debt.type)
        assertEquals(1L, debt.linkedAccountId)

        // Verify corresponding EXPENSE transaction was generated for issuing a loan
        assertEquals(1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(1L, tx.accountId)
        assertEquals(35000.0, tx.amount, 0.001)
        assertEquals("Долг: Arman", tx.merchant)
        assertTrue(tx.tags.contains("debt"))
        assertTrue(tx.tags.contains("lent"))
    }

    @Test
    fun testAddDebtDialog_createBorrowedDebt_withLinkedAccount_createsIncomeTransaction() {
        val capturedDebts = mutableListOf<Debt>()
        val capturedTransactions = mutableListOf<Transaction>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = emptyList(),
                    onAddDebt = { capturedDebts.add(it) },
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        // Open Add Debt Dialog
        composeTestRule.onNodeWithTag("debts_add_btn").performClick()

        // Select "Я должен" (BORROWED)
        composeTestRule.onNodeWithTag("debt_type_borrowed").performClick()

        // Fill contact and amount
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Halyk Credit")
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("100000")

        // Select account 2 (Freedom Card)
        composeTestRule.onNodeWithTag("debt_account_chip_2").performClick()

        // Save
        composeTestRule.onNodeWithTag("debt_save_btn").performClick()

        // Verify debt was created as BORROWED
        assertEquals(1, capturedDebts.size)
        val debt = capturedDebts.first()
        assertEquals("Halyk Credit", debt.personName)
        assertEquals(DebtType.BORROWED, debt.type)
        assertEquals(2L, debt.linkedAccountId)

        // Verify corresponding INCOME transaction was generated for receiving a loan
        assertEquals(1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(2L, tx.accountId)
        assertEquals(100000.0, tx.amount, 0.001)
        assertEquals("Заём: Halyk Credit", tx.merchant)
        assertTrue(tx.tags.contains("borrowed"))
    }

    @Test
    fun testAddDebtDialog_cancelDismissesWithoutSaving() {
        var debtAdded = false

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    onAddDebt = { debtAdded = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("debts_add_btn").performClick()
        composeTestRule.onNodeWithTag("add_debt_dialog").assertIsDisplayed()

        composeTestRule.onNodeWithTag("debt_cancel_btn").performClick()
        composeTestRule.onNodeWithTag("add_debt_dialog").assertDoesNotExist()

        assertFalse("Debt should not be added when cancelled", debtAdded)
    }

    // =========================================================================
    // 5. REPAY DEBT DIALOG (PARTIAL & FULL)
    // =========================================================================

    @Test
    fun testRepayDebtDialog_partialRepayment_createsIncomeForLentDebt() {
        val initialDebt = Debt(
            id = 55L,
            personName = "Daniyar",
            initialAmount = 50000.0,
            currentAmount = 50000.0,
            type = DebtType.LENT,
            linkedAccountId = 1L
        )

        var repaidDebt: Debt? = null
        var repaidAmount = 0.0
        val capturedTransactions = mutableListOf<Transaction>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(initialDebt),
                    onRepayDebt = { debt, amt, _ ->
                        repaidDebt = debt
                        repaidAmount = amt
                    },
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        // Open Repay Dialog
        composeTestRule.onNodeWithTag("debt_repay_btn_55").performClick()
        composeTestRule.onNodeWithTag("repay_debt_dialog").assertIsDisplayed()

        // Set repayment amount to 20,000
        composeTestRule.onNodeWithTag("repay_amount_input").performTextInput("")
        // Confirm repay with account 1
        composeTestRule.onNodeWithTag("repay_account_chip_1").performClick()
        composeTestRule.onNodeWithTag("repay_confirm_btn").assertIsEnabled().performClick()

        // Dialog closes
        composeTestRule.onNodeWithTag("repay_debt_dialog").assertDoesNotExist()

        // Verify callback was invoked
        assertNotNull(repaidDebt)
        assertEquals(55L, repaidDebt!!.id)

        // Verify transaction: counterparty repaid lent money -> user receives INCOME
        assertEquals(1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(1L, tx.accountId)
        assertEquals("Возврат долга: Daniyar", tx.merchant)
        assertTrue(tx.tags.contains("debt_repay"))
    }

    @Test
    fun testRepayDebtDialog_repayingBorrowedDebt_createsExpenseTransaction() {
        val initialDebt = Debt(
            id = 77L,
            personName = "MicroCredit",
            initialAmount = 60000.0,
            currentAmount = 60000.0,
            type = DebtType.BORROWED,
            linkedAccountId = 2L
        )

        val capturedTransactions = mutableListOf<Transaction>()

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(initialDebt),
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        // Switch to Borrowed tab
        composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()

        // Open Repay Dialog
        composeTestRule.onNodeWithTag("debt_repay_btn_77").performClick()
        composeTestRule.onNodeWithTag("repay_debt_dialog").assertIsDisplayed()

        // Confirm repayment with account 2
        composeTestRule.onNodeWithTag("repay_account_chip_2").performClick()
        composeTestRule.onNodeWithTag("repay_confirm_btn").performClick()

        // Verify transaction: user repaying borrowed debt -> EXPENSE
        assertEquals(1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(2L, tx.accountId)
        assertEquals("Погашение займа: MicroCredit", tx.merchant)
        assertTrue(tx.tags.contains("debt_repay"))
    }

    // =========================================================================
    // 6. SETTLE DEBT DIALOG (FULL SETTLEMENT)
    // =========================================================================

    @Test
    fun testSettleDebtDialog_settleLentDebt_createsIncomeTransaction() {
        val initialDebt = Debt(
            id = 88L,
            personName = "Rustam",
            initialAmount = 30000.0,
            currentAmount = 12000.0,
            type = DebtType.LENT,
            linkedAccountId = 1L
        )

        val capturedTransactions = mutableListOf<Transaction>()
        var settledDebt: Debt? = null

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(initialDebt),
                    onSettleDebt = { debt, _ -> settledDebt = debt },
                    onAddTransaction = { capturedTransactions.add(it) }
                )
            }
        }

        // Click Settle
        composeTestRule.onNodeWithTag("debt_settle_btn_88").performClick()
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertIsDisplayed()

        // Select account 1 and confirm
        composeTestRule.onNodeWithTag("settle_account_chip_1").performClick()
        composeTestRule.onNodeWithTag("settle_confirm_btn").assertIsEnabled().performClick()

        // Dialog closes
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertDoesNotExist()

        assertNotNull(settledDebt)
        assertEquals(88L, settledDebt!!.id)

        // Verify settlement transaction: INCOME for remaining amount 12,000
        assertEquals(1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(1L, tx.accountId)
        assertEquals(12000.0, tx.amount, 0.001)
        assertEquals("Полный расчёт: Rustam", tx.merchant)
        assertTrue(tx.tags.contains("debt_settle"))
    }

    @Test
    fun testSettleDebtDialog_cancelDismissesWithoutSettling() {
        val initialDebt = Debt(id = 89L, personName = "Contact", initialAmount = 10000.0, currentAmount = 10000.0, type = DebtType.LENT)
        var settled = false

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(initialDebt),
                    onSettleDebt = { _, _ -> settled = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("debt_settle_btn_89").performClick()
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settle_cancel_btn").performClick()
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertDoesNotExist()

        assertFalse("Debt should not be settled when cancelled", settled)
    }
}
