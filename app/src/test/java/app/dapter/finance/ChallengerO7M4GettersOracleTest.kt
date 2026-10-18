package app.dapter.finance

import app.dapter.finance.domain.heuristics.InternalTransferMatcher
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.CashflowForecaster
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Pure JVM Unit Test Oracle challenging all 16 getters of MainUiState.
 * Evaluates mathematical equivalence between precomputed and dynamic modes across complex multi-currency edge cases.
 */
class ChallengerO7M4GettersOracleTest {

    private val rates = mapOf(
        "KZT" to 1.0,
        "USD" to 500.0,
        "EUR" to 550.0,
        "RUB" to 5.5
    )

    @Test
    fun testAll16Getters_deepEquivalence_complexDataset() {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis

        val accounts = listOf(
            Account(id = 1L, name = "Kaspi KZT", type = AccountType.DEBIT_CARD, balance = 500000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F00"),
            Account(id = 2L, name = "Freedom USD", type = AccountType.SAVINGS, balance = 1500.0, currency = "USD", bankBrand = BankBrand.FREEDOM, colorHex = "#0FA"),
            Account(id = 3L, name = "Halyk EUR", type = AccountType.DEBIT_CARD, balance = 300.0, currency = "EUR", bankBrand = BankBrand.HALYK, colorHex = "#00F"),
            Account(id = 4L, name = "Cash RUB", type = AccountType.CASH, balance = 10000.0, currency = "RUB", bankBrand = BankBrand.CASH, colorHex = "#FF0"),
            Account(id = 5L, name = "Archived Secret", type = AccountType.CASH, balance = 9999999.0, currency = "KZT", bankBrand = BankBrand.CASH, colorHex = "#888", isArchived = true)
        )

        val catFood = Category(id = 10L, name = "Food & Groceries", iconName = "restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE)
        val catTech = Category(id = 20L, name = "Electronics", iconName = "devices", colorHex = "#3F51B5", type = TransactionType.EXPENSE)
        val catSalary = Category(id = 30L, name = "Salary", iconName = "work", colorHex = "#4CAF50", type = TransactionType.INCOME)
        val catFreelance = Category(id = 40L, name = "Freelance", iconName = "laptop", colorHex = "#8BC34A", type = TransactionType.INCOME)
        val subGroceries = Subcategory(id = 101L, categoryId = 10L, name = "Groceries")
        val subDining = Subcategory(id = 102L, categoryId = 10L, name = "Dining Out")

        val txs = mutableListOf<Transaction>()

        // Incomes
        txs.add(Transaction(id = 1L, accountId = 1L, amount = 700000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 30L, merchant = "Company A", timestamp = now - 1000L))
        txs.add(Transaction(id = 2L, accountId = 2L, amount = 600.0, currency = "USD", type = TransactionType.INCOME, categoryId = 40L, merchant = "Upwork Client", timestamp = now - 2000L))

        // Split expense + 2 reimbursements
        txs.add(Transaction(id = 3L, accountId = 1L, amount = 45000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 10L, subcategoryId = 102L, merchant = "Fancy Restaurant", timestamp = now - 3000L, note = "Dinner with team"))
        txs.add(Transaction(id = 4L, accountId = 1L, amount = 15000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 10L, merchant = "Friend Repay 1", timestamp = now - 2900L, splitParentId = 3L))
        txs.add(Transaction(id = 5L, accountId = 1L, amount = 10000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 10L, merchant = "Friend Repay 2", timestamp = now - 2800L, splitParentId = 3L))

        // Foreign currency expense
        txs.add(Transaction(id = 6L, accountId = 3L, amount = 50.0, currency = "EUR", type = TransactionType.EXPENSE, categoryId = 20L, merchant = "Software Sub", timestamp = now - 4000L))

        // Excluded from analytics
        txs.add(Transaction(id = 7L, accountId = 1L, amount = 300000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 10L, merchant = "Tax Payment", timestamp = now - 5000L, isExcludedFromAnalytics = true))

        // Transfer
        txs.add(Transaction(id = 8L, accountId = 1L, toAccountId = 2L, amount = 100000.0, currency = "KZT", type = TransactionType.TRANSFER, categoryId = 0L, merchant = "Self Transfer", timestamp = now - 6000L))

        // Past 5 months
        for (m in 1..5) {
            val pastCal = (cal.clone() as Calendar).apply {
                add(Calendar.MONTH, -m)
                set(Calendar.DAY_OF_MONTH, 15)
                set(Calendar.HOUR_OF_DAY, 12)
            }
            txs.add(Transaction(id = 100L + m, accountId = 1L, amount = 50000.0 * m, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 10L, merchant = "Past Magnum $m", timestamp = pastCal.timeInMillis))
            txs.add(Transaction(id = 200L + m, accountId = 1L, amount = 300000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 30L, merchant = "Past Salary $m", timestamp = pastCal.timeInMillis))
        }

        val recurringRules = listOf(
            RecurringRule(id = 1L, accountId = 1L, title = "Rent", amount = 150000.0, frequency = RecurringFrequency.MONTHLY, nextDueDate = now + 86400000L * 5, categoryId = 10L),
            RecurringRule(id = 2L, accountId = 2L, title = "Cloud Hosting", amount = 20.0, frequency = RecurringFrequency.MONTHLY, nextDueDate = now + 86400000L * 10, categoryId = 20L)
        )

        val groupedChildren = MainUiStateCalculations.computeGroupedChildren(txs)
        val totalBalance = MainUiStateCalculations.computeTotalBalance(accounts, rates)
        val filteredTxs = MainUiStateCalculations.computeFilteredTransactions(
            transactions = txs,
            selectedAccountId = null,
            selectedCategoryId = null,
            selectedSubcategoryId = null,
            selectedDateRange = DateRangeFilter.ALL_TIME,
            customDateRangeStart = null,
            customDateRangeEnd = null,
            searchQuery = "",
            categories = listOf(catFood, catTech, catSalary, catFreelance),
            subcategories = listOf(subGroceries, subDining),
            groupedChildrenMap = groupedChildren
        )
        val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(txs)
        val monthlyInc = MainUiStateCalculations.computeMonthlyIncome(monthlyTxs, groupedChildren, rates)
        val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)
        val monthlyNet = monthlyInc - monthlyExp
        val savingsRt = if (monthlyInc > 0) ((monthlyInc - monthlyExp) / monthlyInc * 100.0).coerceIn(-100.0, 100.0) else 0.0
        val dailyAvg = MainUiStateCalculations.computeDailyAverageSpending(monthlyExp)
        val projectedExp = MainUiStateCalculations.computeProjectedMonthlyExpense(dailyAvg)
        val forecast = CashflowForecaster.calculate(totalBalance, txs, recurringRules)
        val sixMonths = MainUiStateCalculations.computeSixMonthComparison(txs, listOf(catFood, catTech, catSalary, catFreelance), rates)
        val cashFlowDays = MainUiStateCalculations.computeCashFlowDays(txs, rates)
        val catSpending = MainUiStateCalculations.computeCategorySpendingMap(monthlyTxs, rates)
        val largestExp = MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTxs, rates)
        val lastMonthData = sixMonths.getOrNull(sixMonths.size - 2)
        val lastMonthExpense = lastMonthData?.expense ?: 0.0
        val deltaPct = if (lastMonthExpense > 0.0) ((monthlyExp - lastMonthExpense) / lastMonthExpense) * 100.0 else null

        val stateDynamic = MainUiState(
            accounts = accounts,
            transactions = txs,
            categories = listOf(catFood, catTech, catSalary, catFreelance),
            subcategories = listOf(subGroceries, subDining),
            recurringRules = recurringRules,
            exchangeRates = rates,
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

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

        // 1. groupedChildrenMap
        assertEquals("1. groupedChildrenMap", stateDynamic.groupedChildrenMap, statePrecomputed.groupedChildrenMap)

        // 2. totalBalance
        assertEquals(1470000.0, stateDynamic.totalBalance, 0.001)
        assertEquals("2. totalBalance", stateDynamic.totalBalance, statePrecomputed.totalBalance, 0.001)
        assertEquals("2b. totalBalanceKzt", stateDynamic.totalBalanceKzt, statePrecomputed.totalBalanceKzt, 0.001)

        // 3. filteredTransactions
        assertEquals("3. filteredTransactions", stateDynamic.filteredTransactions, statePrecomputed.filteredTransactions)

        // 4. monthlyTransactions
        assertEquals("4. monthlyTransactions", stateDynamic.monthlyTransactions, statePrecomputed.monthlyTransactions)

        // 5. monthlyIncome
        assertEquals(1000000.0, stateDynamic.monthlyIncome, 0.001)
        assertEquals("5. monthlyIncome", stateDynamic.monthlyIncome, statePrecomputed.monthlyIncome, 0.001)

        // 6. monthlyExpense
        assertEquals(47500.0, stateDynamic.monthlyExpense, 0.001)
        assertEquals("6. monthlyExpense", stateDynamic.monthlyExpense, statePrecomputed.monthlyExpense, 0.001)

        // 7. monthlyNetFlow
        assertEquals(952500.0, stateDynamic.monthlyNetFlow, 0.001)
        assertEquals("7. monthlyNetFlow", stateDynamic.monthlyNetFlow, statePrecomputed.monthlyNetFlow, 0.001)

        // 8. savingsRate
        assertEquals(95.25, stateDynamic.savingsRate, 0.001)
        assertEquals("8. savingsRate", stateDynamic.savingsRate, statePrecomputed.savingsRate, 0.001)

        // 9. dailyAverageSpending
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        assertEquals(47500.0 / dayOfMonth, stateDynamic.dailyAverageSpending, 0.001)
        assertEquals("9. dailyAverageSpending", stateDynamic.dailyAverageSpending, statePrecomputed.dailyAverageSpending, 0.001)

        // 10. projectedMonthlyExpense
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        assertEquals((47500.0 / dayOfMonth) * maxDays, stateDynamic.projectedMonthlyExpense, 0.001)
        assertEquals("10. projectedMonthlyExpense", stateDynamic.projectedMonthlyExpense, statePrecomputed.projectedMonthlyExpense, 0.001)

        // 11. cashflowForecast
        assertEquals("11. cashflowForecast endOfMonth", stateDynamic.cashflowForecast.projectedEndOfMonthBalance, statePrecomputed.cashflowForecast.projectedEndOfMonthBalance, 0.001)
        assertEquals("11. cashflowForecast burnRate", stateDynamic.cashflowForecast.dailyBurnRate, statePrecomputed.cashflowForecast.dailyBurnRate, 0.001)
        assertEquals("11. cashflowForecast incomeRate", stateDynamic.cashflowForecast.dailyIncomeRate, statePrecomputed.cashflowForecast.dailyIncomeRate, 0.001)

        // 12. sixMonthComparison
        assertEquals("12. sixMonthComparison size", 6, stateDynamic.sixMonthComparison.size)
        assertEquals("12. sixMonthComparison size equiv", stateDynamic.sixMonthComparison.size, statePrecomputed.sixMonthComparison.size)
        for (i in 0 until 6) {
            val d = stateDynamic.sixMonthComparison[i]
            val p = statePrecomputed.sixMonthComparison[i]
            assertEquals("month $i key", d.monthKey, p.monthKey)
            assertEquals("month $i exp", d.expense, p.expense, 0.001)
            assertEquals("month $i inc", d.income, p.income, 0.001)
            assertEquals("month $i topCategory", d.topCategoryName, p.topCategoryName)
        }

        // 13. cashFlowDays
        assertEquals("13. cashFlowDays size", 28, stateDynamic.cashFlowDays.size)
        assertEquals("13. cashFlowDays size equiv", stateDynamic.cashFlowDays.size, statePrecomputed.cashFlowDays.size)
        for (i in 0 until 28) {
            val d = stateDynamic.cashFlowDays[i]
            val p = statePrecomputed.cashFlowDays[i]
            assertEquals("day $i dateString", d.dateString, p.dateString)
            assertEquals("day $i expense", d.expense, p.expense, 0.001)
            assertEquals("day $i income", d.income, p.income, 0.001)
        }

        // 14. categorySpendingMap
        assertEquals("14. categorySpendingMap", stateDynamic.categorySpendingMap, statePrecomputed.categorySpendingMap)

        // 15. largestMonthlyExpense
        assertNotNull("15. largestMonthlyExpense dynamic", stateDynamic.largestMonthlyExpense)
        assertEquals(3L, stateDynamic.largestMonthlyExpense?.id)
        assertEquals("15. largestMonthlyExpense equiv", stateDynamic.largestMonthlyExpense?.id, statePrecomputed.largestMonthlyExpense?.id)

        // 16. monthlyExpenseDeltaPercent
        assertNotNull("16. monthlyExpenseDeltaPercent dynamic", stateDynamic.monthlyExpenseDeltaPercent)
        assertEquals("16. monthlyExpenseDeltaPercent equiv", stateDynamic.monthlyExpenseDeltaPercent!!, statePrecomputed.monthlyExpenseDeltaPercent!!, 0.001)
    }

    @Test
    fun testNullableFlags_preventFallbackWhenExplicitlyNull() {
        val state = MainUiState(
            transactions = emptyList(),
            precomputedLargestMonthlyExpense = null,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = null,
            hasPrecomputedMonthlyExpenseDeltaPercent = true
        )

        assertNull("Largest expense returns null without fallback", state.largestMonthlyExpense)
        assertNull("Delta percent returns null without fallback", state.monthlyExpenseDeltaPercent)
    }
}
