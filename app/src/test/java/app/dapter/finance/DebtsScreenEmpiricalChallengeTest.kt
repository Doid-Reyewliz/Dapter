package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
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
 * Empirical Adversarial Challenge Test Suite for DebtsScreen and Debt Domain Model.
 *
 * Rigorously challenges:
 * 1. KPI arithmetic (Total Lent, Total Borrowed, Net Balance across mixed and boundary scenarios).
 * 2. Settled debts filtering invariance (settled debts must NOT contribute to active KPIs).
 * 3. Debt domain model progress and overdue calculations (coercion boundaries, zero initial, overdue vs settled).
 * 4. Account Transaction Synchronization rules (EXPENSE vs INCOME for issuance, partial repayment, and settlement).
 * 5. Robolectric Compose UI verification: tag existence, direction tab switching, and dialog interactions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h2000dp", sdk = [36])
class DebtsScreenEmpiricalChallengeTest {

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
    // 1. DEBT MODEL PROGRESS & OVERDUE ADVERSARIAL STRESS TESTS
    // =========================================================================

    @Test
    fun testDebtProgress_boundaryAndCoercionCalculations() {
        // Standard half repayment: 100 initial, 50 current -> 50% paid
        val debtHalf = Debt(personName = "Alice", initialAmount = 100.0, currentAmount = 50.0, type = DebtType.LENT)
        assertEquals(0.5f, debtHalf.progress, 0.0001f)

        // Fully repaid: 100 initial, 0 current -> 100% paid
        val debtFull = Debt(personName = "Bob", initialAmount = 100.0, currentAmount = 0.0, type = DebtType.LENT)
        assertEquals(1.0f, debtFull.progress, 0.0001f)

        // Overpaid (negative current amount): 100 initial, -20 current -> coerced to 1.0f
        val debtOverpaid = Debt(personName = "Charlie", initialAmount = 100.0, currentAmount = -20.0, type = DebtType.LENT)
        assertEquals(1.0f, debtOverpaid.progress, 0.0001f)

        // Untouched: 100 initial, 100 current -> 0% paid
        val debtZero = Debt(personName = "David", initialAmount = 100.0, currentAmount = 100.0, type = DebtType.LENT)
        assertEquals(0.0f, debtZero.progress, 0.0001f)

        // Debt increased beyond initial (e.g. penalty or addition): 100 initial, 150 current -> coerced to 0.0f
        val debtIncreased = Debt(personName = "Eve", initialAmount = 100.0, currentAmount = 150.0, type = DebtType.LENT)
        assertEquals(0.0f, debtIncreased.progress, 0.0001f)

        // Zero initial amount guard -> 1.0f (no division by zero / NaN)
        val debtZeroInitial = Debt(personName = "Frank", initialAmount = 0.0, currentAmount = 0.0, type = DebtType.LENT)
        assertEquals(1.0f, debtZeroInitial.progress, 0.0001f)

        // Negative initial amount guard -> 1.0f
        val debtNegativeInitial = Debt(personName = "Grace", initialAmount = -50.0, currentAmount = -50.0, type = DebtType.LENT)
        assertEquals(1.0f, debtNegativeInitial.progress, 0.0001f)
    }

    @Test
    fun testDebtOverdue_timestampAndSettledStateInvariance() {
        val now = System.currentTimeMillis()

        // 1. No due date -> never overdue
        val debtNoDueDate = Debt(personName = "Alice", initialAmount = 500.0, currentAmount = 500.0, type = DebtType.LENT, dueDateMillis = null)
        assertFalse("Debt without due date must not be overdue", debtNoDueDate.isOverdue)

        // 2. Future due date -> not overdue
        val debtFuture = Debt(personName = "Bob", initialAmount = 500.0, currentAmount = 500.0, type = DebtType.LENT, dueDateMillis = now + 86400000L)
        assertFalse("Debt due in future must not be overdue", debtFuture.isOverdue)

        // 3. Past due date and not settled -> OVERDUE
        val debtPastDue = Debt(personName = "Charlie", initialAmount = 500.0, currentAmount = 500.0, type = DebtType.LENT, dueDateMillis = now - 86400000L, isSettled = false)
        assertTrue("Unsettled debt with past due date MUST be overdue", debtPastDue.isOverdue)

        // 4. Past due date but ALREADY SETTLED -> NOT overdue (settled debts are not overdue!)
        val debtSettledPastDue = Debt(personName = "David", initialAmount = 500.0, currentAmount = 0.0, type = DebtType.LENT, dueDateMillis = now - 86400000L, isSettled = true)
        assertFalse("Settled debt must NEVER be overdue even if due date passed", debtSettledPastDue.isOverdue)
    }

    // =========================================================================
    // 2. KPI ARITHMETIC EMPIRICAL ORACLE & BOUNDARY TESTS
    // =========================================================================

    @Test
    fun testKpiArithmetic_onlyLentDebts() {
        val debts = listOf(
            Debt(id = 1L, personName = "P1", initialAmount = 10000.0, currentAmount = 7000.0, type = DebtType.LENT),
            Debt(id = 2L, personName = "P2", initialAmount = 5000.0, currentAmount = 5000.0, type = DebtType.LENT)
        )

        val activeLent = debts.filter { it.type == DebtType.LENT && !it.isSettled }
        val activeBorrowed = debts.filter { it.type == DebtType.BORROWED && !it.isSettled }
        val totalLent = activeLent.sumOf { it.currentAmount }
        val totalBorrowed = activeBorrowed.sumOf { it.currentAmount }
        val netBalance = totalLent - totalBorrowed

        assertEquals(12000.0, totalLent, 0.001)
        assertEquals(0.0, totalBorrowed, 0.001)
        assertEquals(12000.0, netBalance, 0.001)
        assertTrue("Net balance must be strictly positive", netBalance > 0)
    }

    @Test
    fun testKpiArithmetic_onlyBorrowedDebts() {
        val debts = listOf(
            Debt(id = 1L, personName = "Bank", initialAmount = 50000.0, currentAmount = 45000.0, type = DebtType.BORROWED),
            Debt(id = 2L, personName = "Friend", initialAmount = 15000.0, currentAmount = 15000.0, type = DebtType.BORROWED)
        )

        val activeLent = debts.filter { it.type == DebtType.LENT && !it.isSettled }
        val activeBorrowed = debts.filter { it.type == DebtType.BORROWED && !it.isSettled }
        val totalLent = activeLent.sumOf { it.currentAmount }
        val totalBorrowed = activeBorrowed.sumOf { it.currentAmount }
        val netBalance = totalLent - totalBorrowed

        assertEquals(0.0, totalLent, 0.001)
        assertEquals(60000.0, totalBorrowed, 0.001)
        assertEquals(-60000.0, netBalance, 0.001)
        assertTrue("Net balance must be strictly negative", netBalance < 0)
    }

    @Test
    fun testKpiArithmetic_equalLentAndBorrowed_netBalanceZero() {
        val debts = listOf(
            Debt(id = 1L, personName = "Alice", initialAmount = 25000.0, currentAmount = 25000.0, type = DebtType.LENT),
            Debt(id = 2L, personName = "Bob", initialAmount = 25000.0, currentAmount = 25000.0, type = DebtType.BORROWED)
        )

        val activeLent = debts.filter { it.type == DebtType.LENT && !it.isSettled }
        val activeBorrowed = debts.filter { it.type == DebtType.BORROWED && !it.isSettled }
        val totalLent = activeLent.sumOf { it.currentAmount }
        val totalBorrowed = activeBorrowed.sumOf { it.currentAmount }
        val netBalance = totalLent - totalBorrowed

        assertEquals(25000.0, totalLent, 0.001)
        assertEquals(25000.0, totalBorrowed, 0.001)
        assertEquals(0.0, netBalance, 0.001)
    }

    @Test
    fun testKpiArithmetic_settledDebtsCompletelyExcluded() {
        val debts = listOf(
            // Active lent
            Debt(id = 1L, personName = "Active Lent", initialAmount = 1000.0, currentAmount = 1000.0, type = DebtType.LENT, isSettled = false),
            // Settled lent with 0 current
            Debt(id = 2L, personName = "Settled Lent 0", initialAmount = 5000.0, currentAmount = 0.0, type = DebtType.LENT, isSettled = true),
            // Settled lent with stale current amount (e.g. marked settled manually)
            Debt(id = 3L, personName = "Settled Lent Stale", initialAmount = 8000.0, currentAmount = 8000.0, type = DebtType.LENT, isSettled = true),

            // Active borrowed
            Debt(id = 4L, personName = "Active Borrowed", initialAmount = 600.0, currentAmount = 400.0, type = DebtType.BORROWED, isSettled = false),
            // Settled borrowed with 0 current
            Debt(id = 5L, personName = "Settled Borrowed 0", initialAmount = 20000.0, currentAmount = 0.0, type = DebtType.BORROWED, isSettled = true),
            // Settled borrowed with stale current amount
            Debt(id = 6L, personName = "Settled Borrowed Stale", initialAmount = 12000.0, currentAmount = 12000.0, type = DebtType.BORROWED, isSettled = true)
        )

        val activeLent = debts.filter { it.type == DebtType.LENT && !it.isSettled }
        val activeBorrowed = debts.filter { it.type == DebtType.BORROWED && !it.isSettled }
        val totalLent = activeLent.sumOf { it.currentAmount }
        val totalBorrowed = activeBorrowed.sumOf { it.currentAmount }
        val netBalance = totalLent - totalBorrowed

        assertEquals("Only 1 active lent debt should count", 1, activeLent.size)
        assertEquals(1000.0, totalLent, 0.001)

        assertEquals("Only 1 active borrowed debt should count", 1, activeBorrowed.size)
        assertEquals(400.0, totalBorrowed, 0.001)

        assertEquals(600.0, netBalance, 0.001)
    }

    @Test
    fun testKpiArithmetic_allSettledDebts_yieldsZeroKpi() {
        val debts = listOf(
            Debt(id = 1L, personName = "P1", initialAmount = 1000.0, currentAmount = 0.0, type = DebtType.LENT, isSettled = true),
            Debt(id = 2L, personName = "P2", initialAmount = 5000.0, currentAmount = 0.0, type = DebtType.BORROWED, isSettled = true)
        )

        val totalLent = debts.filter { it.type == DebtType.LENT && !it.isSettled }.sumOf { it.currentAmount }
        val totalBorrowed = debts.filter { it.type == DebtType.BORROWED && !it.isSettled }.sumOf { it.currentAmount }
        val netBalance = totalLent - totalBorrowed

        assertEquals(0.0, totalLent, 0.001)
        assertEquals(0.0, totalBorrowed, 0.001)
        assertEquals(0.0, netBalance, 0.001)
    }

    // =========================================================================
    // 3. TRANSACTION SYNCHRONIZATION RULES (ORACLES & INVARIANTS)
    // =========================================================================

    /**
     * Oracle verifying issuance transaction rules:
     * - LENT debt with account -> EXPENSE (user gives money out)
     * - BORROWED debt with account -> INCOME (user receives money in)
     * - Debt without account -> NO transaction generated
     */
    @Test
    fun testTransactionSync_issuanceRulesOracle() {
        fun simulateIssuance(debt: Debt, categories: List<Category>): Transaction? {
            if (debt.linkedAccountId == null) return null
            val txType = if (debt.type == DebtType.LENT) TransactionType.EXPENSE else TransactionType.INCOME
            val defaultCat = categories.find {
                it.name.contains("Переводы", ignoreCase = true) || it.name.contains("Другое", ignoreCase = true)
            } ?: categories.firstOrNull()

            return Transaction(
                id = 0,
                accountId = debt.linkedAccountId,
                amount = debt.initialAmount,
                currency = debt.currency,
                type = txType,
                categoryId = defaultCat?.id ?: 1L,
                merchant = if (debt.type == DebtType.LENT) "Долг: ${debt.personName}" else "Заём: ${debt.personName}",
                timestamp = debt.createdAt,
                note = if (debt.note.isNotBlank()) debt.note else if (debt.type == DebtType.LENT) "Выдан в долг" else "Взят в долг",
                tags = listOf("debt", debt.type.name.lowercase())
            )
        }

        // 1. Issuing LENT debt with account -> EXPENSE
        val lentDebt = Debt(id = 1L, personName = "Ivan", initialAmount = 25000.0, currentAmount = 25000.0, type = DebtType.LENT, linkedAccountId = 1L)
        val txLent = simulateIssuance(lentDebt, testCategories)
        assertNotNull(txLent)
        assertEquals(TransactionType.EXPENSE, txLent!!.type)
        assertEquals(1L, txLent.accountId)
        assertEquals(25000.0, txLent.amount, 0.001)
        assertEquals("Долг: Ivan", txLent.merchant)
        assertTrue(txLent.tags.contains("lent"))

        // 2. Issuing BORROWED debt with account -> INCOME
        val borrowedDebt = Debt(id = 2L, personName = "Bank Loan", initialAmount = 100000.0, currentAmount = 100000.0, type = DebtType.BORROWED, linkedAccountId = 2L)
        val txBorrowed = simulateIssuance(borrowedDebt, testCategories)
        assertNotNull(txBorrowed)
        assertEquals(TransactionType.INCOME, txBorrowed!!.type)
        assertEquals(2L, txBorrowed.accountId)
        assertEquals(100000.0, txBorrowed.amount, 0.001)
        assertEquals("Заём: Bank Loan", txBorrowed.merchant)
        assertTrue(txBorrowed.tags.contains("borrowed"))

        // 3. Debt without account -> NO transaction
        val debtNoAccount = Debt(id = 3L, personName = "Cash Friend", initialAmount = 5000.0, currentAmount = 5000.0, type = DebtType.LENT, linkedAccountId = null)
        val txNoAccount = simulateIssuance(debtNoAccount, testCategories)
        assertTrue("Issuance without linked account must not create a transaction", txNoAccount == null)
    }

    /**
     * Oracle verifying partial repayment transaction rules:
     * - Repaying LENT debt with account -> INCOME (counterparty returns money)
     * - Repaying BORROWED debt with account -> EXPENSE (user repays loan)
     * - Repaying without account -> NO transaction generated
     * - Repayment updates currentAmount and auto-settles when <= 0.001
     */
    @Test
    fun testTransactionSync_repaymentRulesOracle() {
        data class RepayResult(val updatedDebt: Debt, val tx: Transaction?)

        fun simulateRepayment(debt: Debt, repayAmount: Double, accountId: Long?, categories: List<Category>): RepayResult {
            val newCurrent = (debt.currentAmount - repayAmount).coerceAtLeast(0.0)
            val settled = newCurrent <= 0.001
            val updated = debt.copy(currentAmount = newCurrent, isSettled = settled)

            val tx = if (accountId != null && repayAmount > 0.0) {
                val txType = if (debt.type == DebtType.LENT) TransactionType.INCOME else TransactionType.EXPENSE
                val defaultCat = categories.find {
                    it.name.contains("Переводы", ignoreCase = true) || it.name.contains("Другое", ignoreCase = true)
                } ?: categories.firstOrNull()

                Transaction(
                    id = 0,
                    accountId = accountId,
                    amount = repayAmount,
                    currency = debt.currency,
                    type = txType,
                    categoryId = defaultCat?.id ?: 1L,
                    merchant = if (debt.type == DebtType.LENT) "Возврат долга: ${debt.personName}" else "Погашение займа: ${debt.personName}",
                    timestamp = System.currentTimeMillis(),
                    note = "Платёж по долгу: ${MoneyMath.formatMoney(repayAmount)} ₸",
                    tags = listOf("debt_repay", debt.type.name.lowercase())
                )
            } else null

            return RepayResult(updated, tx)
        }

        // 1. Partial repayment of LENT debt -> INCOME
        val lentDebt = Debt(id = 10L, personName = "Alexey", initialAmount = 30000.0, currentAmount = 30000.0, type = DebtType.LENT)
        val (updated1, tx1) = simulateRepayment(lentDebt, 10000.0, 1L, testCategories)
        assertEquals(20000.0, updated1.currentAmount, 0.001)
        assertFalse(updated1.isSettled)
        assertNotNull(tx1)
        assertEquals(TransactionType.INCOME, tx1!!.type)
        assertEquals(1L, tx1.accountId)
        assertEquals(10000.0, tx1.amount, 0.001)
        assertEquals("Возврат долга: Alexey", tx1.merchant)

        // 2. Full repayment of LENT debt -> auto-settled
        val (updated2, tx2) = simulateRepayment(updated1, 20000.0, 1L, testCategories)
        assertEquals(0.0, updated2.currentAmount, 0.001)
        assertTrue("Debt must be marked isSettled when paid in full", updated2.isSettled)
        assertNotNull(tx2)
        assertEquals(TransactionType.INCOME, tx2!!.type)
        assertEquals(20000.0, tx2.amount, 0.001)

        // 3. Repaying BORROWED debt -> EXPENSE
        val borrowedDebt = Debt(id = 20L, personName = "Credit Union", initialAmount = 50000.0, currentAmount = 50000.0, type = DebtType.BORROWED)
        val (updated3, tx3) = simulateRepayment(borrowedDebt, 15000.0, 2L, testCategories)
        assertEquals(35000.0, updated3.currentAmount, 0.001)
        assertFalse(updated3.isSettled)
        assertNotNull(tx3)
        assertEquals(TransactionType.EXPENSE, tx3!!.type)
        assertEquals(2L, tx3.accountId)
        assertEquals(15000.0, tx3.amount, 0.001)
        assertEquals("Погашение займа: Credit Union", tx3.merchant)

        // 4. Repaying without account -> NO transaction
        val (updated4, tx4) = simulateRepayment(borrowedDebt, 5000.0, null, testCategories)
        assertEquals(45000.0, updated4.currentAmount, 0.001)
        assertTrue("Repaying without account must create NO transaction", tx4 == null)
    }

    // =========================================================================
    // 4. ROBOLECTRIC COMPOSE UI VERIFICATION & SETTLEMENT FLOWS
    // =========================================================================

    @Test
    fun testTransactionSync_settlingLentDebt_createsIncome_inComposeUi() {
        val capturedTransactions = mutableListOf<Transaction>()
        val initialDebt = Debt(
            id = 88L,
            personName = "Timur",
            initialAmount = 40000.0,
            currentAmount = 15000.0,
            type = DebtType.LENT,
            currency = "KZT",
            linkedAccountId = 1L
        )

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

        // Open Settle Dialog
        composeTestRule.onNodeWithTag("debt_settle_btn_88").performClick()
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertIsDisplayed()

        // Confirm settle with account 1
        composeTestRule.onNodeWithTag("settle_account_chip_1").performClick()
        composeTestRule.onNodeWithTag("settle_confirm_btn").assertIsEnabled().performClick()

        assertEquals("Exactly 1 settle transaction must be generated", 1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals("Settling LENT debt MUST create INCOME for remaining amount", TransactionType.INCOME, tx.type)
        assertEquals(1L, tx.accountId)
        assertEquals(15000.0, tx.amount, 0.001)
        assertEquals("Полный расчёт: Timur", tx.merchant)
        assertTrue(tx.tags.contains("debt_settle"))
    }

    @Test
    fun testTransactionSync_settlingBorrowedDebt_createsExpense_inComposeUi() {
        val capturedTransactions = mutableListOf<Transaction>()
        val initialDebt = Debt(
            id = 99L,
            personName = "Oleg",
            initialAmount = 20000.0,
            currentAmount = 8000.0,
            type = DebtType.BORROWED,
            currency = "KZT",
            linkedAccountId = 2L
        )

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

        // Open Settle Dialog
        composeTestRule.onNodeWithTag("debt_settle_btn_99").performClick()
        composeTestRule.onNodeWithTag("settle_debt_dialog").assertIsDisplayed()

        // Confirm settle with account 2
        composeTestRule.onNodeWithTag("settle_account_chip_2").performClick()
        composeTestRule.onNodeWithTag("settle_confirm_btn").assertIsEnabled().performClick()

        assertEquals("Exactly 1 settle transaction must be generated", 1, capturedTransactions.size)
        val tx = capturedTransactions.first()
        assertEquals("Settling BORROWED debt MUST create EXPENSE for remaining amount", TransactionType.EXPENSE, tx.type)
        assertEquals(2L, tx.accountId)
        assertEquals(8000.0, tx.amount, 0.001)
        assertEquals("Полное погашение: Oleg", tx.merchant)
        assertTrue(tx.tags.contains("debt_settle"))
    }

    @Test
    fun testDebtsScreen_kpiCardsDisplayAccurateFormattedValues() {
        val debts = listOf(
            Debt(id = 1L, personName = "P1", initialAmount = 15000.0, currentAmount = 10000.0, type = DebtType.LENT),
            Debt(id = 2L, personName = "P2", initialAmount = 5000.0, currentAmount = 5000.0, type = DebtType.LENT),
            Debt(id = 3L, personName = "P3", initialAmount = 4000.0, currentAmount = 4000.0, type = DebtType.BORROWED),
            // Settled debt should NOT be counted in KPI totals
            Debt(id = 4L, personName = "P4", initialAmount = 20000.0, currentAmount = 0.0, type = DebtType.LENT, isSettled = true)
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

        // Check KPI cards render with testTags
        composeTestRule.onNodeWithTag("debts_kpi_lent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_borrowed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_net").assertIsDisplayed()

        // Verify Lent KPI displays: 15,000 (10000 + 5000)
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("15 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_lent")) and hasText("2 активных")).assertIsDisplayed()

        // Verify Borrowed KPI displays: 4,000
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("4 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_borrowed")) and hasText("1 активных")).assertIsDisplayed()

        // Verify Net Balance KPI displays: +11,000 ₸
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("+11 000 ₸")).assertIsDisplayed()
        composeTestRule.onNode(hasAnyAncestor(hasTestTag("debts_kpi_net")) and hasText("В вашу пользу")).assertIsDisplayed()
    }

    @Test
    fun testDebtsScreen_backButton_triggersCallback() {
        var backCalled = false

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = { backCalled = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("debts_back_btn").assertIsDisplayed().performClick()
        assertTrue("Back button click must invoke onBack callback", backCalled)
    }

    @Test
    fun testDebtsScreen_tabSwitching_filtersDisplayedDebts() {
        val lentDebt = Debt(id = 1L, personName = "Lent Contact", initialAmount = 1000.0, currentAmount = 1000.0, type = DebtType.LENT)
        val borrowedDebt = Debt(id = 2L, personName = "Borrowed Contact", initialAmount = 2000.0, currentAmount = 2000.0, type = DebtType.BORROWED)

        composeTestRule.setContent {
            DapterTheme {
                DebtsScreen(
                    state = baseState,
                    onBack = {},
                    initialDebts = listOf(lentDebt, borrowedDebt)
                )
            }
        }

        // On initial LENT tab: "Lent Contact" displayed, "Borrowed Contact" not displayed
        composeTestRule.onNodeWithText("Lent Contact").assertIsDisplayed()
        composeTestRule.onNodeWithText("Borrowed Contact").assertDoesNotExist()

        // Switch to BORROWED tab
        composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()

        // On BORROWED tab: "Borrowed Contact" displayed, "Lent Contact" not displayed
        composeTestRule.onNodeWithText("Borrowed Contact").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lent Contact").assertDoesNotExist()
    }
}
