package app.dapter.finance

import app.dapter.finance.domain.heuristics.InternalTransferMatcher
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class InternalTransferMergingEmpiricalChallengeTest {

    // =========================================================================
    // 1. BALANCE INVARIANCE & ZERO NET DRIFT
    // =========================================================================

    /**
     * Simulates the exact balance mutation sequence performed by:
     * 1) repository.deleteTransaction(income)
     * 2) repository.updateTransactionWithBalanceAdjustment(expense, mergedTransfer)
     *
     * In FinanceRepository.kt:
     * - deleteTransaction(income: INCOME):
     *     accountDao.updateBalance(income.accountId, -income.amount)
     * - updateTransactionWithBalanceAdjustment(oldTx: EXPENSE, newTx: TRANSFER):
     *     Revert oldTx: accountDao.updateBalance(oldTx.accountId, oldTx.amount)
     *     Apply newTx:  accountDao.updateBalance(newTx.accountId, -newTx.amount)
     *                   accountDao.updateBalance(newTx.toAccountId, newTx.amount)
     */
    private fun simulateMergeBalanceImpact(
        accountABalanceBefore: Double,
        accountBBalanceBefore: Double,
        amount: Double
    ): Triple<Double, Double, Double> {
        var balA = accountABalanceBefore
        var balB = accountBBalanceBefore

        // Step 1: deleteTransaction(income on B) -> reverts income on B
        balB -= amount

        // Step 2: updateTransactionWithBalanceAdjustment(expense on A, mergedTransfer A->B)
        // 2a. Revert old expense on A
        balA += amount
        // 2b. Apply new transfer debit on A
        balA -= amount
        // 2c. Apply new transfer credit on B
        balB += amount

        val totalBefore = accountABalanceBefore + accountBBalanceBefore
        val totalAfter = balA + balB
        val drift = totalAfter - totalBefore

        return Triple(balA, balB, drift)
    }

    @Test
    fun testBalanceInvariance_standardAmount_zeroNetDrift() {
        val initialA = 100_000.0
        val initialB = 50_000.0
        val transferAmount = 15_000.0

        // State before merge (expense on A, income on B already recorded):
        val balABefore = initialA - transferAmount // 85,000.0
        val balBBefore = initialB + transferAmount // 65,000.0

        val (balAAfter, balBAfter, drift) = simulateMergeBalanceImpact(balABefore, balBBefore, transferAmount)

        assertEquals("Account A balance after merge must remain 85,000.0", 85_000.0, balAAfter, 0.000001)
        assertEquals("Account B balance after merge must remain 65,000.0", 65_000.0, balBAfter, 0.000001)
        assertEquals("Combined balance net drift must be exactly 0.0", 0.0, drift, 0.000000001)
    }

    @Test
    fun testBalanceInvariance_floatingPointPrecision_zeroDrift() {
        val testAmounts = listOf(
            0.01,
            0.99,
            1234.56,
            77777.77,
            999999.99,
            10_000_000.05
        )

        for (amt in testAmounts) {
            val initialA = 500_000.0
            val initialB = 250_000.0
            val balABefore = initialA - amt
            val balBBefore = initialB + amt

            val (balAAfter, balBAfter, drift) = simulateMergeBalanceImpact(balABefore, balBBefore, amt)

            assertEquals("Account A drift must be 0 for amount $amt", balABefore, balAAfter, 0.000001)
            assertEquals("Account B drift must be 0 for amount $amt", balBBefore, balBAfter, 0.000001)
            assertEquals("Combined net drift must be 0 for amount $amt", 0.0, drift, 0.000001)
        }
    }

    @Test
    fun testBalanceInvariance_sequentialMultipleMerges_zeroAccumulatedDrift() {
        var balA = 1_000_000.0
        var balB = 500_000.0
        val initialCombined = balA + balB

        val amounts = listOf(500.0, 1250.50, 999.99, 15000.0, 42.10, 8888.88)

        // First apply expenses and incomes
        for (amt in amounts) {
            balA -= amt
            balB += amt
        }

        val combinedAfterOperations = balA + balB
        assertEquals("Pre-merge combined balance must equal initial", initialCombined, combinedAfterOperations, 0.000001)

        // Now merge each pair sequentially
        for (amt in amounts) {
            val (newA, newB, drift) = simulateMergeBalanceImpact(balA, balB, amt)
            balA = newA
            balB = newB
            assertEquals("Individual merge drift must be 0", 0.0, drift, 0.000001)
        }

        val combinedAfterAllMerges = balA + balB
        assertEquals("Post-all-merges combined balance must equal initial", initialCombined, combinedAfterAllMerges, 0.000001)
    }

    // =========================================================================
    // 2. 1-TO-1 MATCHING & DUPLICATE PREVENTION
    // =========================================================================

    @Test
    fun testOneToOneMatching_moreExpensesThanIncomes() {
        val now = 1_000_000_000L
        val exp1 = Transaction(id = 1L, accountId = 10L, amount = 10000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 1", timestamp = now)
        val exp2 = Transaction(id = 2L, accountId = 10L, amount = 10000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 2", timestamp = now + 1000L)
        val exp3 = Transaction(id = 3L, accountId = 10L, amount = 10000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 3", timestamp = now + 2000L)

        // Only 1 income of 10000.0
        val inc1 = Transaction(id = 10L, accountId = 20L, amount = 10000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 1", timestamp = now + 5000L)

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(exp1, exp2, exp3, inc1))

        assertEquals("Must produce exactly 1 pair even when 3 candidate expenses exist", 1, pairs.size)
        assertEquals("First expense gets paired", 1L, pairs[0].expenseTransaction.id)
        assertEquals("Income 10 is paired", 10L, pairs[0].incomeTransaction.id)
    }

    @Test
    fun testOneToOneMatching_moreIncomesThanExpenses() {
        val now = 1_000_000_000L
        // 1 expense of 10000.0
        val exp1 = Transaction(id = 1L, accountId = 10L, amount = 10000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 1", timestamp = now)

        val inc1 = Transaction(id = 10L, accountId = 20L, amount = 10000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 1", timestamp = now + 1000L)
        val inc2 = Transaction(id = 20L, accountId = 20L, amount = 10000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 2", timestamp = now + 2000L)
        val inc3 = Transaction(id = 30L, accountId = 20L, amount = 10000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 3", timestamp = now + 3000L)

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(exp1, inc1, inc2, inc3))

        assertEquals("Must produce exactly 1 pair when only 1 candidate expense exists", 1, pairs.size)
        assertEquals("Expense 1 gets paired", 1L, pairs[0].expenseTransaction.id)
        assertEquals("First matching income gets paired", 10L, pairs[0].incomeTransaction.id)
    }

    @Test
    fun testOneToOneMatching_symmetricMultiplePairs_allIdsDistinct() {
        val now = 1_000_000_000L
        val exp1 = Transaction(id = 1L, accountId = 10L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 1", timestamp = now)
        val exp2 = Transaction(id = 2L, accountId = 10L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 2", timestamp = now + 2000L)
        val exp3 = Transaction(id = 3L, accountId = 10L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 3", timestamp = now + 4000L)

        val inc1 = Transaction(id = 11L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 1", timestamp = now + 1000L)
        val inc2 = Transaction(id = 12L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 2", timestamp = now + 3000L)
        val inc3 = Transaction(id = 13L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 3", timestamp = now + 5000L)

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(exp1, exp2, exp3, inc1, inc2, inc3))

        assertEquals("Must produce exactly 3 pairs", 3, pairs.size)

        val matchedExpenseIds = pairs.map { it.expenseTransaction.id }
        val matchedIncomeIds = pairs.map { it.incomeTransaction.id }

        assertEquals("All expense IDs must be distinct", matchedExpenseIds.toSet().size, matchedExpenseIds.size)
        assertEquals("All income IDs must be distinct", matchedIncomeIds.toSet().size, matchedIncomeIds.size)
    }

    // =========================================================================
    // 3. 10-MINUTE THRESHOLD BOUNDARIES
    // =========================================================================

    @Test
    fun testTenMinuteBoundary_exactBoundaryAndPrecision() {
        val now = 1_000_000_000L
        val exp = Transaction(id = 1L, accountId = 10L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp", timestamp = now)

        // 1. Exact 10 minutes (600,000 ms) -> MATCH
        val incExact = Transaction(id = 2L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc Exact", timestamp = now + 600_000L)
        val pairExact = InternalTransferMatcher.findTransferPairs(listOf(exp, incExact))
        assertEquals("Exact 600,000 ms (10 min) must match", 1, pairExact.size)
        assertEquals(600_000L, pairExact[0].timeDifferenceMillis)

        // 2. 10 minutes + 1 ms (600,001 ms) -> NO MATCH
        val incOver1ms = Transaction(id = 3L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc +1ms", timestamp = now + 600_001L)
        val pairOver1ms = InternalTransferMatcher.findTransferPairs(listOf(exp, incOver1ms))
        assertTrue("600,001 ms must NOT match", pairOver1ms.isEmpty())

        // 3. 10 minutes - 1 ms (599,999 ms) -> MATCH
        val incUnder1ms = Transaction(id = 4L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc -1ms", timestamp = now + 599_999L)
        val pairUnder1ms = InternalTransferMatcher.findTransferPairs(listOf(exp, incUnder1ms))
        assertEquals("599,999 ms must match", 1, pairUnder1ms.size)
    }

    @Test
    fun testTenMinuteBoundary_timeReversal_incomeBeforeExpense() {
        val now = 1_000_000_000L
        // Income arrives at T, Expense is recorded at T + 5 minutes
        val incBefore = Transaction(id = 10L, accountId = 20L, amount = 7000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc Early", timestamp = now)
        val expAfter = Transaction(id = 1L, accountId = 10L, amount = 7000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp Later", timestamp = now + 300_000L) // 5 min later

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(incBefore, expAfter))
        assertEquals("Income preceding Expense within 10 min must match", 1, pairs.size)
        assertEquals(1L, pairs[0].expenseTransaction.id)
        assertEquals(10L, pairs[0].incomeTransaction.id)
        assertEquals(300_000L, pairs[0].timeDifferenceMillis)

        // Income arrives 10 min + 1 ms BEFORE expense -> NO MATCH
        val incTooEarly = Transaction(id = 11L, accountId = 20L, amount = 7000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc Too Early", timestamp = now - 600_001L)
        val pairsTooEarly = InternalTransferMatcher.findTransferPairs(listOf(incTooEarly, expAfter))
        assertTrue("Income 600,001 ms before Expense must NOT match", pairsTooEarly.isEmpty())
    }

    // =========================================================================
    // 4. CURRENCY MATCHING VULNERABILITY CHECK (ADVERSARIAL STRESS TEST)
    // =========================================================================

    @Test
    fun testCurrencyMatching_adversarialInvestigation() {
        val now = 1_000_000_000L
        // Expense in USD (100.0 USD), Income in KZT (100.0 KZT)
        val expUsd = Transaction(
            id = 1L,
            accountId = 10L,
            amount = 100.0,
            currency = "USD",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Exp USD",
            timestamp = now
        )
        val incKzt = Transaction(
            id = 2L,
            accountId = 20L,
            amount = 100.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            categoryId = 1L,
            merchant = "Inc KZT",
            timestamp = now + 60_000L
        )

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(expUsd, incKzt))

        // Document actual behavior:
        // InternalTransferMatcher does NOT currently check currency!
        // It pairs 100 USD with 100 KZT because abs(amount - amount) < 0.01.
        val matchesAcrossCurrencies = pairs.isNotEmpty()

        // This boolean documents the actual vulnerability:
        println("Empirical finding: Does InternalTransferMatcher match cross-currency pairs without currency validation? $matchesAcrossCurrencies")
        assertTrue("Empirical proof that InternalTransferMatcher pairs transactions with differing currencies (USD vs KZT)", matchesAcrossCurrencies)
    }

    // =========================================================================
    // 5. AMOUNT PRECISION & FRACTIONAL TOLERANCES
    // =========================================================================

    @Test
    fun testAmountPrecision_toleranceBoundary001() {
        val now = 1_000_000_000L
        val exp = Transaction(id = 1L, accountId = 10L, amount = 100.00, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp", timestamp = now)

        // Difference = 0.005 (< 0.01) -> MATCH
        val incWithinEpsilon = Transaction(id = 2L, accountId = 20L, amount = 100.005, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc", timestamp = now + 1000L)
        val pairWithin = InternalTransferMatcher.findTransferPairs(listOf(exp, incWithinEpsilon))
        assertEquals(1, pairWithin.size)

        // Difference = 0.015 (> 0.01) -> NO MATCH
        val incOutsideEpsilon = Transaction(id = 3L, accountId = 20L, amount = 100.015, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc", timestamp = now + 1000L)
        val pairOutside = InternalTransferMatcher.findTransferPairs(listOf(exp, incOutsideEpsilon))
        assertTrue(pairOutside.isEmpty())
    }

    // =========================================================================
    // 6. DISMISSAL KEYS & LIFECYCLE
    // =========================================================================

    @Test
    fun testDismissalKey_filteringInState() {
        val now = 1_000_000_000L
        val exp1 = Transaction(id = 100L, accountId = 10L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 1", timestamp = now)
        val inc1 = Transaction(id = 200L, accountId = 20L, amount = 5000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 1", timestamp = now + 1000L)

        val exp2 = Transaction(id = 300L, accountId = 10L, amount = 8000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp 2", timestamp = now + 2000L)
        val inc2 = Transaction(id = 400L, accountId = 20L, amount = 8000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc 2", timestamp = now + 3000L)

        val allPairs = InternalTransferMatcher.findTransferPairs(listOf(exp1, inc1, exp2, inc2))
        assertEquals(2, allPairs.size)

        // Dismiss pair 1 (key: "100_200")
        val dismissedKeys = setOf("100_200")
        val filteredCandidates = allPairs.filter { "${it.expenseTransaction.id}_${it.incomeTransaction.id}" !in dismissedKeys }

        assertEquals("Only pair 2 remains after dismissing pair 1", 1, filteredCandidates.size)
        assertEquals(300L, filteredCandidates[0].expenseTransaction.id)
        assertEquals(400L, filteredCandidates[0].incomeTransaction.id)
    }
}
