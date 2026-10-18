package app.dapter.finance

import app.dapter.finance.domain.heuristics.InternalTransferMatcher
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.system.measureNanoTime

class MainUiStateEmpiricalChallengeTest {

    private val rates = mapOf(
        "KZT" to 1.0,
        "USD" to 500.0,
        "EUR" to 550.0,
        "RUB" to 5.5
    )

    // =========================================================================
    // 1. DYNAMIC FALLBACK EQUIVALENCE ACROSS ALL 16 PROPERTIES (RICH DATASET)
    // =========================================================================

    @Test
    fun testEquivalence_all16Properties_withRichData() {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis

        // Setup accounts
        val accounts = listOf(
            Account(id = 1L, name = "Kaspi", type = AccountType.DEBIT_CARD, balance = 100000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F00"),
            Account(id = 2L, name = "Freedom USD", type = AccountType.SAVINGS, balance = 200.0, currency = "USD", bankBrand = BankBrand.FREEDOM, colorHex = "#0FA"),
            Account(id = 3L, name = "Archived", type = AccountType.CASH, balance = 50000.0, currency = "KZT", bankBrand = BankBrand.CASH, colorHex = "#888", isArchived = true)
        )

        // Setup categories & subcategories
        val catFood = Category(id = 10L, name = "Food & Groceries", iconName = "restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE)
        val catSalary = Category(id = 20L, name = "Salary", iconName = "work", colorHex = "#4CAF50", type = TransactionType.INCOME)
        val subGroceries = Subcategory(id = 101L, categoryId = 10L, name = "Supermarket")

        // Setup transactions
        val txSalary = Transaction(
            id = 1L, accountId = 1L, amount = 500000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 20L, merchant = "Employer Inc", timestamp = now - 1000L
        )
        val txParentExpense = Transaction(
            id = 2L, accountId = 1L, amount = 20000.0, currency = "KZT", type = TransactionType.EXPENSE,
            categoryId = 10L, subcategoryId = 101L, merchant = "Magnum", timestamp = now - 2000L,
            note = "Big grocery run", tags = listOf("family", "weekend")
        )
        // Child reimbursement (reduces net expense of parent)
        val txChildReimburse = Transaction(
            id = 3L, accountId = 1L, amount = 5000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 10L, merchant = "Friend Repay", timestamp = now - 1900L, splitParentId = 2L
        )
        // Foreign currency expense
        val txUsdExpense = Transaction(
            id = 4L, accountId = 2L, amount = 50.0, currency = "USD", type = TransactionType.EXPENSE,
            categoryId = 10L, merchant = "Amazon US", timestamp = now - 3000L
        )
        // Excluded transaction
        val txExcluded = Transaction(
            id = 5L, accountId = 1L, amount = 100000.0, currency = "KZT", type = TransactionType.EXPENSE,
            categoryId = 10L, merchant = "Ignored Tax", timestamp = now - 4000L, isExcludedFromAnalytics = true
        )
        // Transfer transaction
        val txTransfer = Transaction(
            id = 6L, accountId = 1L, toAccountId = 2L, amount = 50000.0, currency = "KZT", type = TransactionType.TRANSFER,
            categoryId = 0L, merchant = "Internal Move", timestamp = now - 5000L
        )

        val transactions = listOf(txSalary, txParentExpense, txChildReimburse, txUsdExpense, txExcluded, txTransfer)
        val recurringRules = listOf(
            RecurringRule(id = 1L, accountId = 1L, title = "Gym", amount = 15000.0, frequency = RecurringFrequency.MONTHLY, nextDueDate = now + 86400000L, categoryId = 10L)
        )

        // Precompute fields as MainViewModel does
        val groupedChildren = MainUiStateCalculations.computeGroupedChildren(transactions)
        val totalBalance = MainUiStateCalculations.computeTotalBalance(accounts, rates)
        val filteredTxs = MainUiStateCalculations.computeFilteredTransactions(
            transactions = transactions,
            selectedAccountId = null,
            selectedCategoryId = null,
            selectedSubcategoryId = null,
            selectedDateRange = DateRangeFilter.ALL_TIME,
            customDateRangeStart = null,
            customDateRangeEnd = null,
            searchQuery = "",
            categories = listOf(catFood, catSalary),
            subcategories = listOf(subGroceries),
            groupedChildrenMap = groupedChildren
        )
        val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(transactions)
        val monthlyInc = MainUiStateCalculations.computeMonthlyIncome(monthlyTxs, groupedChildren, rates)
        val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)
        val monthlyNet = monthlyInc - monthlyExp
        val savingsRt = if (monthlyInc > 0) ((monthlyInc - monthlyExp) / monthlyInc * 100.0).coerceIn(-100.0, 100.0) else 0.0
        val dailyAvg = MainUiStateCalculations.computeDailyAverageSpending(monthlyExp)
        val projectedExp = MainUiStateCalculations.computeProjectedMonthlyExpense(dailyAvg)
        val forecast = app.dapter.finance.domain.model.CashflowForecaster.calculate(totalBalance, transactions, recurringRules)
        val sixMonths = MainUiStateCalculations.computeSixMonthComparison(transactions, listOf(catFood, catSalary), rates)
        val cashFlowDays = MainUiStateCalculations.computeCashFlowDays(transactions, rates)
        val catSpending = MainUiStateCalculations.computeCategorySpendingMap(monthlyTxs, rates)
        val largestExp = MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTxs, rates)
        val lastMonthData = sixMonths.getOrNull(sixMonths.size - 2)
        val lastMonthExpense = lastMonthData?.expense ?: 0.0
        val deltaPct = if (lastMonthExpense > 0.0) ((monthlyExp - lastMonthExpense) / lastMonthExpense) * 100.0 else null

        // 1. Dynamic State (no precomputed fields)
        val stateDynamic = MainUiState(
            accounts = accounts,
            transactions = transactions,
            categories = listOf(catFood, catSalary),
            subcategories = listOf(subGroceries),
            recurringRules = recurringRules,
            exchangeRates = rates,
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        // 2. Precomputed State (all precomputed fields populated)
        val statePrecomputed = stateDynamic.copy(
            precomputedGroupedChildrenMap = groupedChildren,
            precomputedTotalBalance = totalBalance,
            precomputedFilteredTransactions = filteredTxs,
            precomputedMonthlyTransactions = monthlyTxs,
            precomputedMonthlyIncome = monthlyInc,
            precomputedMonthlyExpense = monthlyExp,
            precomputedMonthlyNetFlow = monthlyNet,
            precomputedSavingsRate = savingsRt,
            precomputedDailyAverageSpending = dailyAvg,
            precomputedProjectedMonthlyExpense = projectedExp,
            precomputedCashflowForecast = forecast,
            precomputedSixMonthComparison = sixMonths,
            precomputedCashFlowDays = cashFlowDays,
            precomputedCategorySpendingMap = catSpending,
            precomputedLargestMonthlyExpense = largestExp,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = deltaPct,
            hasPrecomputedMonthlyExpenseDeltaPercent = true
        )

        // VERIFY STRICT EQUIVALENCE ACROSS ALL 16 COMPUTED PROPERTIES:
        assertEquals("groupedChildrenMap equivalence", stateDynamic.groupedChildrenMap, statePrecomputed.groupedChildrenMap)
        assertEquals("totalBalance equivalence", stateDynamic.totalBalance, statePrecomputed.totalBalance, 0.001)
        assertEquals("totalBalanceKzt alias equivalence", stateDynamic.totalBalanceKzt, statePrecomputed.totalBalanceKzt, 0.001)
        assertEquals("filteredTransactions equivalence", stateDynamic.filteredTransactions, statePrecomputed.filteredTransactions)
        assertEquals("monthlyTransactions equivalence", stateDynamic.monthlyTransactions, statePrecomputed.monthlyTransactions)
        assertEquals("monthlyIncome equivalence", stateDynamic.monthlyIncome, statePrecomputed.monthlyIncome, 0.001)
        assertEquals("monthlyExpense equivalence", stateDynamic.monthlyExpense, statePrecomputed.monthlyExpense, 0.001)
        assertEquals("monthlyNetFlow equivalence", stateDynamic.monthlyNetFlow, statePrecomputed.monthlyNetFlow, 0.001)
        assertEquals("savingsRate equivalence", stateDynamic.savingsRate, statePrecomputed.savingsRate, 0.001)
        assertEquals("dailyAverageSpending equivalence", stateDynamic.dailyAverageSpending, statePrecomputed.dailyAverageSpending, 0.001)
        assertEquals("projectedMonthlyExpense equivalence", stateDynamic.projectedMonthlyExpense, statePrecomputed.projectedMonthlyExpense, 0.001)
        assertEquals("categorySpendingMap equivalence", stateDynamic.categorySpendingMap, statePrecomputed.categorySpendingMap)
        assertEquals("largestMonthlyExpense equivalence", stateDynamic.largestMonthlyExpense, statePrecomputed.largestMonthlyExpense)
        assertEquals("monthlyExpenseDeltaPercent equivalence", stateDynamic.monthlyExpenseDeltaPercent, statePrecomputed.monthlyExpenseDeltaPercent)
        assertEquals("cashflowForecast projectedEndOfMonthBalance equivalence", stateDynamic.cashflowForecast.projectedEndOfMonthBalance, statePrecomputed.cashflowForecast.projectedEndOfMonthBalance, 0.001)

        // SixMonthComparison list comparison
        assertEquals("sixMonthComparison size equivalence", stateDynamic.sixMonthComparison.size, statePrecomputed.sixMonthComparison.size)
        for (i in stateDynamic.sixMonthComparison.indices) {
            val d = stateDynamic.sixMonthComparison[i]
            val p = statePrecomputed.sixMonthComparison[i]
            assertEquals("month $i key", d.monthKey, p.monthKey)
            assertEquals("month $i expense", d.expense, p.expense, 0.001)
            assertEquals("month $i income", d.income, p.income, 0.001)
            assertEquals("month $i netFlow", d.netFlow, p.netFlow, 0.001)
            assertEquals("month $i topCategory", d.topCategoryName, p.topCategoryName)
            assertEquals("month $i count", d.transactionCount, p.transactionCount)
        }

        // CashFlowDays comparison
        assertEquals("cashFlowDays size equivalence", stateDynamic.cashFlowDays.size, statePrecomputed.cashFlowDays.size)
        for (i in stateDynamic.cashFlowDays.indices) {
            val d = stateDynamic.cashFlowDays[i]
            val p = statePrecomputed.cashFlowDays[i]
            assertEquals("day $i dateString", d.dateString, p.dateString)
            assertEquals("day $i income", d.income, p.income, 0.001)
            assertEquals("day $i expense", d.expense, p.expense, 0.001)
            assertEquals("day $i netFlow", d.netFlow, p.netFlow, 0.001)
        }
    }

    // =========================================================================
    // 2. EDGE CASES: EMPTY LISTS & NULL INPUTS
    // =========================================================================

    @Test
    fun testEdgeCases_emptyLists() {
        val emptyDynamicState = MainUiState()
        val emptyPrecomputedState = emptyDynamicState.copy(
            precomputedGroupedChildrenMap = emptyMap(),
            precomputedTotalBalance = 0.0,
            precomputedFilteredTransactions = emptyList(),
            precomputedMonthlyTransactions = emptyList(),
            precomputedMonthlyIncome = 0.0,
            precomputedMonthlyExpense = 0.0,
            precomputedMonthlyNetFlow = 0.0,
            precomputedSavingsRate = 0.0,
            precomputedDailyAverageSpending = 0.0,
            precomputedProjectedMonthlyExpense = 0.0,
            precomputedCategorySpendingMap = emptyMap(),
            precomputedLargestMonthlyExpense = null,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = null,
            hasPrecomputedMonthlyExpenseDeltaPercent = true,
            precomputedCashFlowDays = MainUiStateCalculations.computeCashFlowDays(emptyList(), emptyMap()),
            precomputedSixMonthComparison = MainUiStateCalculations.computeSixMonthComparison(emptyList(), emptyList(), emptyMap())
        )

        // Equivalence
        assertEquals(0.0, emptyDynamicState.totalBalance, 0.001)
        assertEquals(emptyDynamicState.totalBalance, emptyPrecomputedState.totalBalance, 0.001)

        assertEquals(0, emptyDynamicState.filteredTransactions.size)
        assertEquals(emptyDynamicState.filteredTransactions, emptyPrecomputedState.filteredTransactions)

        assertEquals(0.0, emptyDynamicState.monthlyIncome, 0.001)
        assertEquals(emptyDynamicState.monthlyIncome, emptyPrecomputedState.monthlyIncome, 0.001)

        assertEquals(0.0, emptyDynamicState.monthlyExpense, 0.001)
        assertEquals(emptyDynamicState.monthlyExpense, emptyPrecomputedState.monthlyExpense, 0.001)

        assertEquals(0.0, emptyDynamicState.savingsRate, 0.001)
        assertEquals(emptyDynamicState.savingsRate, emptyPrecomputedState.savingsRate, 0.001)

        assertNull(emptyDynamicState.largestMonthlyExpense)
        assertNull(emptyPrecomputedState.largestMonthlyExpense)

        assertNull(emptyDynamicState.monthlyExpenseDeltaPercent)
        assertNull(emptyPrecomputedState.monthlyExpenseDeltaPercent)

        assertEquals(28, emptyDynamicState.cashFlowDays.size)
        assertEquals(emptyDynamicState.cashFlowDays.size, emptyPrecomputedState.cashFlowDays.size)

        assertEquals(6, emptyDynamicState.sixMonthComparison.size)
        assertEquals(emptyDynamicState.sixMonthComparison.size, emptyPrecomputedState.sixMonthComparison.size)
    }

    // =========================================================================
    // 3. EDGE CASES: UNKNOWN CURRENCY, WHITESPACE, CASE SENSITIVITY
    // =========================================================================

    @Test
    fun testEdgeCases_unknownCurrenciesAndWhitespace() {
        val accounts = listOf(
            Account(id = 1L, name = "Weird 1", type = AccountType.CASH, balance = 100.0, currency = "xyz", bankBrand = BankBrand.CASH, colorHex = "#000"),
            Account(id = 2L, name = "Weird 2", type = AccountType.CASH, balance = 200.0, currency = "  USD  ", bankBrand = BankBrand.CASH, colorHex = "#000"),
            Account(id = 3L, name = "Weird 3", type = AccountType.CASH, balance = 50.0, currency = "", bankBrand = BankBrand.CASH, colorHex = "#000")
        )

        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 10.0, currency = "UNKNOWN", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "X"),
            Transaction(id = 2L, accountId = 2L, amount = 20.0, currency = "usd", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Y")
        )

        val stateDynamic = MainUiState(accounts = accounts, transactions = txs, exchangeRates = rates)
        val precomputedBalance = MainUiStateCalculations.computeTotalBalance(accounts, rates)
        val statePrecomputed = stateDynamic.copy(precomputedTotalBalance = precomputedBalance)

        // 100 * 1.0 (unknown XYZ defaults to 1.0) + 200 * 500 (trimmed USD) + 50 * 1.0 (empty currency defaults to 1.0)
        // = 100 + 100,000 + 50 = 100,150.0
        assertEquals(100150.0, stateDynamic.totalBalance, 0.001)
        assertEquals(stateDynamic.totalBalance, statePrecomputed.totalBalance, 0.001)

        // Tx 1: 10 * 1.0 = 10.0. Tx 2: 20 * 500 = 10,000.0. Total = 10,010.0
        assertEquals(10010.0, stateDynamic.monthlyExpense, 0.001)
    }

    // =========================================================================
    // 4. EDGE CASES: SPLIT CHILDREN NET FLOW INVARIANCE
    // =========================================================================

    @Test
    fun testEdgeCases_splitChildrenNetFlowInvariance() {
        val parent = Transaction(
            id = 100L, accountId = 1L, amount = 15000.0, currency = "KZT", type = TransactionType.EXPENSE,
            categoryId = 1L, merchant = "Team Lunch", timestamp = System.currentTimeMillis()
        )
        // Colleague 1 repay 5,000
        val child1 = Transaction(
            id = 101L, accountId = 1L, amount = 5000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 1L, merchant = "Alice Repay", splitParentId = 100L, timestamp = System.currentTimeMillis()
        )
        // Colleague 2 repay 4,000
        val child2 = Transaction(
            id = 102L, accountId = 1L, amount = 4000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 1L, merchant = "Bob Repay", splitParentId = 100L, timestamp = System.currentTimeMillis()
        )

        val allTxs = listOf(parent, child1, child2)
        val stateDynamic = MainUiState(transactions = allTxs, selectedDateRange = DateRangeFilter.ALL_TIME)
        val groupedChildren = MainUiStateCalculations.computeGroupedChildren(allTxs)
        val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(allTxs)
        val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)

        val statePrecomputed = stateDynamic.copy(
            precomputedGroupedChildrenMap = groupedChildren,
            precomputedMonthlyTransactions = monthlyTxs,
            precomputedMonthlyExpense = monthlyExp,
            precomputedFilteredTransactions = MainUiStateCalculations.computeFilteredTransactions(
                transactions = allTxs,
                selectedAccountId = null,
                selectedCategoryId = null,
                selectedSubcategoryId = null,
                selectedDateRange = DateRangeFilter.ALL_TIME,
                customDateRangeStart = null,
                customDateRangeEnd = null,
                searchQuery = "",
                categories = emptyList(),
                subcategories = emptyList(),
                groupedChildrenMap = groupedChildren
            )
        )

        // 1. Grouped children map has 2 children
        assertEquals(2, stateDynamic.groupedChildrenMap[100L]?.size)
        assertEquals(stateDynamic.groupedChildrenMap, statePrecomputed.groupedChildrenMap)

        // 2. Filtered transactions must only contain parent (1 item), NOT children
        assertEquals(1, stateDynamic.filteredTransactions.size)
        assertEquals(100L, stateDynamic.filteredTransactions.first().id)
        assertEquals(stateDynamic.filteredTransactions, statePrecomputed.filteredTransactions)

        // 3. Effective amount for parent is 15,000 - 5,000 - 4,000 = 6,000 KZT
        assertEquals(6000.0, stateDynamic.effectiveTxAmountInKzt(parent), 0.001)

        // 4. Monthly expense is 6,000 KZT, NOT 15,000 KZT
        assertEquals(6000.0, stateDynamic.monthlyExpense, 0.001)
        assertEquals(stateDynamic.monthlyExpense, statePrecomputed.monthlyExpense, 0.001)
    }

    // =========================================================================
    // 5. O(1) PERFORMANCE STRESS HARNESS
    // =========================================================================

    @Test
    fun testO1Performance_stressHarness() {
        val numTransactions = 2000
        val numAccounts = 20
        val baseTime = System.currentTimeMillis()

        val accounts = (1L..numAccounts).map { id ->
            Account(id = id, name = "Account $id", type = AccountType.DEBIT_CARD, balance = 10000.0 * id, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#000")
        }

        val categories = (1L..10L).map { id ->
            Category(id = id, name = "Category $id", iconName = "icon", colorHex = "#000", type = TransactionType.EXPENSE)
        }

        val transactions = (1L..numTransactions).map { id ->
            Transaction(
                id = id,
                accountId = (id % numAccounts) + 1,
                amount = 100.0 + (id % 500),
                currency = "KZT",
                type = if (id % 4 == 0L) TransactionType.INCOME else TransactionType.EXPENSE,
                categoryId = (id % 10) + 1,
                merchant = "Merchant $id",
                timestamp = baseTime - (id * 3600000L), // spread over past hours/days
                note = "Note $id"
            )
        }

        // 1. Dynamic state (all precomputed fields null)
        val stateDynamic = MainUiState(
            accounts = accounts,
            transactions = transactions,
            categories = categories,
            exchangeRates = rates,
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        // Measure dynamic evaluation time for single pass
        val dynamicSinglePassNanos = measureNanoTime {
            val f = stateDynamic.filteredTransactions
            val m = stateDynamic.monthlyTransactions
            val exp = stateDynamic.monthlyExpense
            val inc = stateDynamic.monthlyIncome
            val flow = stateDynamic.cashFlowDays
            val six = stateDynamic.sixMonthComparison
            val cat = stateDynamic.categorySpendingMap
            val bal = stateDynamic.totalBalance
            assertNotNull(f)
            assertNotNull(m)
            assertTrue(exp >= 0)
            assertTrue(inc >= 0)
            assertNotNull(flow)
            assertNotNull(six)
            assertNotNull(cat)
            assertTrue(bal > 0)
        }

        // 2. Precomputed state
        val groupedChildren = MainUiStateCalculations.computeGroupedChildren(transactions)
        val totalBalance = MainUiStateCalculations.computeTotalBalance(accounts, rates)
        val filteredTxs = MainUiStateCalculations.computeFilteredTransactions(
            transactions, null, null, null, DateRangeFilter.ALL_TIME, null, null, "", categories, emptyList(), groupedChildren
        )
        val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(transactions)
        val monthlyInc = MainUiStateCalculations.computeMonthlyIncome(monthlyTxs, groupedChildren, rates)
        val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)
        val cashDays = MainUiStateCalculations.computeCashFlowDays(transactions, rates)
        val sixMonths = MainUiStateCalculations.computeSixMonthComparison(transactions, categories, rates)
        val catMap = MainUiStateCalculations.computeCategorySpendingMap(monthlyTxs, rates)
        val largest = MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTxs, rates)

        val statePrecomputed = stateDynamic.copy(
            precomputedGroupedChildrenMap = groupedChildren,
            precomputedTotalBalance = totalBalance,
            precomputedFilteredTransactions = filteredTxs,
            precomputedMonthlyTransactions = monthlyTxs,
            precomputedMonthlyIncome = monthlyInc,
            precomputedMonthlyExpense = monthlyExp,
            precomputedCashFlowDays = cashDays,
            precomputedSixMonthComparison = sixMonths,
            precomputedCategorySpendingMap = catMap,
            precomputedLargestMonthlyExpense = largest,
            hasPrecomputedLargestMonthlyExpense = true
        )

        // Measure 1,000 getter accesses on precomputed state
        val iterations = 1000
        val precomputed1000PassesNanos = measureNanoTime {
            for (i in 0 until iterations) {
                val f = statePrecomputed.filteredTransactions
                val m = statePrecomputed.monthlyTransactions
                val exp = statePrecomputed.monthlyExpense
                val inc = statePrecomputed.monthlyIncome
                val flow = statePrecomputed.cashFlowDays
                val six = statePrecomputed.sixMonthComparison
                val cat = statePrecomputed.categorySpendingMap
                val bal = statePrecomputed.totalBalance
                assertNotNull(f)
                assertNotNull(m)
                assertTrue(exp >= 0)
                assertTrue(inc >= 0)
                assertNotNull(flow)
                assertNotNull(six)
                assertNotNull(cat)
                assertTrue(bal > 0)
            }
        }

        val avgPrecomputedNanos = precomputed1000PassesNanos / iterations
        val dynamicMs = dynamicSinglePassNanos / 1_000_000.0
        val precomputedMs1000 = precomputed1000PassesNanos / 1_000_000.0

        println("STRESS HARNESS RESULTS (N = $numTransactions transactions):")
        println("Dynamic single evaluation: ${dynamicMs} ms")
        println("Precomputed 1,000 evaluations total: ${precomputedMs1000} ms (avg ${avgPrecomputedNanos / 1_000.0} us per access)")

        // Verification assertions:
        // 1. 1,000 accesses of precomputed fields should take under 100 milliseconds
        assertTrue("1,000 precomputed accesses should take < 100ms, took $precomputedMs1000 ms", precomputedMs1000 < 100.0)
        // 2. Precomputed average access must be dramatically faster than dynamic computation
        assertTrue("Precomputed access must be faster than dynamic calculation", avgPrecomputedNanos < dynamicSinglePassNanos)
    }

    // =========================================================================
    // 6. NULLABLE FLAGS INTEGRITY
    // =========================================================================

    @Test
    fun testNullableFlagsIntegrity_nullPrecomputedReturnsInstantly() {
        // When there are no expenses, largestMonthlyExpense is null
        val stateWithFlag = MainUiState(
            transactions = emptyList(),
            precomputedLargestMonthlyExpense = null,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = null,
            hasPrecomputedMonthlyExpenseDeltaPercent = true
        )

        assertNull("Precomputed null largest expense returns null", stateWithFlag.largestMonthlyExpense)
        assertNull("Precomputed null delta percent returns null", stateWithFlag.monthlyExpenseDeltaPercent)
    }

    // =========================================================================
    // 7. INTERNAL TRANSFER MATCHER TIGHTENED HEURISTIC STRESS TESTS
    // =========================================================================

    @Test
    fun testInternalTransferMatcher_boundaryExclusions() {
        val now = 1_700_000_000_000L

        val expenseValid = Transaction(id = 1L, accountId = 1L, amount = 10000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "ATM", timestamp = now)
        val incomeValid = Transaction(id = 2L, accountId = 2L, amount = 10000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 1L, merchant = "ATM", timestamp = now + 300_000L) // 5 min later

        // 1. Valid pair
        val pairs1 = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, incomeValid))
        assertEquals(1, pairs1.size)
        assertEquals(1L, pairs1[0].expenseTransaction.id)
        assertEquals(2L, pairs1[0].incomeTransaction.id)

        // 2. Split child expense -> MUST BE EXCLUDED
        val expenseSplitChild = expenseValid.copy(id = 3L, splitParentId = 99L)
        val pairsSplitExpense = InternalTransferMatcher.findTransferPairs(listOf(expenseSplitChild, incomeValid))
        assertEquals("Split child expense must never be candidate", 0, pairsSplitExpense.size)

        // 3. Split child income -> MUST BE EXCLUDED
        val incomeSplitChild = incomeValid.copy(id = 4L, splitParentId = 99L)
        val pairsSplitIncome = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, incomeSplitChild))
        assertEquals("Split child income must never be candidate", 0, pairsSplitIncome.size)

        // 4. Excluded from analytics -> MUST BE EXCLUDED
        val expenseExcluded = expenseValid.copy(id = 5L, isExcludedFromAnalytics = true)
        val pairsExcludedExpense = InternalTransferMatcher.findTransferPairs(listOf(expenseExcluded, incomeValid))
        assertEquals("Excluded from analytics expense must never be candidate", 0, pairsExcludedExpense.size)

        val incomeExcluded = incomeValid.copy(id = 6L, isExcludedFromAnalytics = true)
        val pairsExcludedIncome = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, incomeExcluded))
        assertEquals("Excluded from analytics income must never be candidate", 0, pairsExcludedIncome.size)

        // 5. 10-minute window boundary precision (600_000 ms vs 600_001 ms)
        val incomeExact10Min = incomeValid.copy(id = 7L, timestamp = now + 600_000L)
        val pairs10Min = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, incomeExact10Min))
        assertEquals("Exact 600,000ms boundary should be accepted", 1, pairs10Min.size)

        val income10MinPlus1Ms = incomeValid.copy(id = 8L, timestamp = now + 600_001L)
        val pairs10MinPlus = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, income10MinPlus1Ms))
        assertEquals("600,001ms boundary should be rejected", 0, pairs10MinPlus.size)

        // 6. Same account transfer pair -> MUST BE EXCLUDED
        val incomeSameAccount = incomeValid.copy(id = 9L, accountId = 1L)
        val pairsSameAcc = InternalTransferMatcher.findTransferPairs(listOf(expenseValid, incomeSameAccount))
        assertEquals("Same account transactions cannot be internal transfers", 0, pairsSameAcc.size)
    }
}
