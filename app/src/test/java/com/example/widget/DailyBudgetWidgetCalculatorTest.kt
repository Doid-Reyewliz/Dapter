package com.example.widget

import com.example.data.currency.CurrencyRateService
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyBudgetWidgetCalculatorTest {

    private fun calendarFor(year: Int, monthZeroBased: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun account(currency: String = "KZT") = Account(
        id = 1L,
        name = "Main",
        type = AccountType.DEBIT_CARD,
        balance = 100_000.0,
        currency = currency,
        bankBrand = BankBrand.KASPI,
        colorHex = "#F14635"
    )

    @Test
    fun compute_positiveDailyAllowance() {
        // April 2026 has 30 days; on day 21 there are 10 remaining days (21..30 inclusive)
        val cal = calendarFor(2026, Calendar.APRIL, 21)
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 100_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            )
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 20_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Magnum",
                timestamp = calendarFor(2026, Calendar.APRIL, 5).timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertTrue(snapshot.hasBudgets)
        assertEquals(1, snapshot.activeLimitBudgetsCount)
        assertEquals(10, snapshot.remainingDaysInMonth)
        assertEquals(100_000.0, snapshot.totalLimitBudget, 0.01)
        assertEquals(20_000.0, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(80_000.0, snapshot.remainingBudget, 0.01)
        assertEquals(8_000.0, snapshot.dailyAllowance, 0.01)
        assertEquals("KZT", snapshot.currency)
    }

    @Test
    fun compute_exceededBudget_clampsDailyAllowanceToZeroAndKeepsNegativeRemaining() {
        val cal = calendarFor(2026, Calendar.APRIL, 25)
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 50_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            )
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 65_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Tech",
                timestamp = cal.timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertTrue(snapshot.hasBudgets)
        assertEquals(0.0, snapshot.dailyAllowance, 0.01)
        assertEquals(-15_000.0, snapshot.remainingBudget, 0.01)
        assertEquals(65_000.0, snapshot.totalSpentOnLimits, 0.01)
    }

    @Test
    fun compute_noBudgetsConfigured_returnsHasBudgetsFalse() {
        val cal = calendarFor(2026, Calendar.APRIL, 10)
        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("USD")),
            budgets = emptyList(),
            transactions = emptyList(),
            calendar = cal
        )

        assertFalse(snapshot.hasBudgets)
        assertEquals(0, snapshot.activeLimitBudgetsCount)
        assertEquals(0.0, snapshot.dailyAllowance, 0.01)
        assertEquals(0.0, snapshot.remainingBudget, 0.01)
        assertEquals("USD", snapshot.currency)
    }

    @Test
    fun compute_zeroAmountLimit_returnsHasBudgetsFalse() {
        val cal = calendarFor(2026, Calendar.APRIL, 10)
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 0.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = emptyList(),
            calendar = cal
        )

        assertFalse(snapshot.hasBudgets)
        assertEquals(1, snapshot.activeLimitBudgetsCount)
        assertEquals(0.0, snapshot.totalLimitBudget, 0.01)
    }

    @Test
    fun compute_includesRolloverAmount() {
        val cal = calendarFor(2026, Calendar.APRIL, 21) // 10 days remaining
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 80_000.0,
                rolloverAmount = 20_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = emptyList(),
            calendar = cal
        )

        assertEquals(100_000.0, snapshot.totalLimitBudget, 0.01)
        assertEquals(100_000.0, snapshot.remainingBudget, 0.01)
        assertEquals(10_000.0, snapshot.dailyAllowance, 0.01)
    }

    @Test
    fun compute_filtersByCurrentMonthAndExpenseTypeOnly() {
        val cal = calendarFor(2026, Calendar.APRIL, 21) // 10 days remaining
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 100_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            ),
            Budget(
                id = 2L,
                categoryId = 10L,
                amountLimit = 500_000.0,
                monthKey = "2026-03", // previous month, must be ignored
                budgetType = BudgetType.LIMIT
            )
        )
        val transactions = listOf(
            // Valid April expense
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 10_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Cafe",
                timestamp = calendarFor(2026, Calendar.APRIL, 1).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            ),
            // Income in April -> ignored
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 50_000.0,
                type = TransactionType.INCOME,
                categoryId = 10L,
                merchant = "Refund",
                timestamp = cal.timeInMillis
            ),
            // Transfer in April -> ignored
            Transaction(
                id = 3L,
                accountId = 1L,
                toAccountId = 2L,
                amount = 25_000.0,
                type = TransactionType.TRANSFER,
                categoryId = 10L,
                merchant = "Transfer",
                timestamp = cal.timeInMillis
            ),
            // Expense in March -> ignored
            Transaction(
                id = 4L,
                accountId = 1L,
                amount = 40_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Old Expense",
                timestamp = calendarFor(2026, Calendar.MARCH, 31).timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertEquals(1, snapshot.activeLimitBudgetsCount)
        assertEquals(100_000.0, snapshot.totalLimitBudget, 0.01)
        assertEquals(10_000.0, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(90_000.0, snapshot.remainingBudget, 0.01)
        assertEquals(9_000.0, snapshot.dailyAllowance, 0.01)
    }

    @Test
    fun compute_excludesTargetAndExpectedBudgetsFromLimitAllowance() {
        val cal = calendarFor(2026, Calendar.APRIL, 21) // 10 days remaining
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 100_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            ),
            Budget(
                id = 2L,
                categoryId = 11L,
                amountLimit = 200_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.TARGET
            ),
            Budget(
                id = 3L,
                categoryId = 12L,
                amountLimit = 50_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.EXPECTED
            )
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 30_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 11L,
                merchant = "Savings",
                timestamp = cal.timeInMillis
            ),
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 20_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 12L,
                merchant = "Utility",
                timestamp = cal.timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertEquals(1, snapshot.activeLimitBudgetsCount)
        assertEquals(100_000.0, snapshot.totalLimitBudget, 0.01)
        assertEquals(0.0, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(10_000.0, snapshot.dailyAllowance, 0.01)
    }

    @Test
    fun compute_supportsMultiCategoryIdsAndBlankMonthKey() {
        val cal = calendarFor(2026, Calendar.APRIL, 21) // 10 days remaining
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                categoryIds = listOf(10L, 20L),
                amountLimit = 100_000.0,
                monthKey = "", // blank monthKey applies to current month
                budgetType = BudgetType.LIMIT
            )
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 15_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Groceries",
                timestamp = cal.timeInMillis
            ),
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 25_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 20L,
                merchant = "Dining",
                timestamp = cal.timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertTrue(snapshot.hasBudgets)
        assertEquals(40_000.0, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(60_000.0, snapshot.remainingBudget, 0.01)
        assertEquals(6_000.0, snapshot.dailyAllowance, 0.01)
    }

    @Test
    fun compute_convertsForeignCurrencyExpensesToKzt() {
        val cal = calendarFor(2026, Calendar.APRIL, 21) // 10 days remaining
        val usdRate = CurrencyRateService.DEFAULT_RATES["USD"] ?: 500.0
        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 10L,
                amountLimit = 100_000.0,
                monthKey = "2026-04",
                budgetType = BudgetType.LIMIT
            )
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 10.0,
                currency = "USD",
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "App Store",
                timestamp = cal.timeInMillis
            )
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account("KZT")),
            budgets = budgets,
            transactions = transactions,
            calendar = cal
        )

        assertEquals(10.0 * usdRate, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(100_000.0 - 10.0 * usdRate, snapshot.remainingBudget, 0.01)
    }

    @Test
    fun compute_defaultsCurrencyToKztWhenAccountsEmpty() {
        val cal = calendarFor(2026, Calendar.APRIL, 15)
        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = emptyList(),
            budgets = emptyList(),
            transactions = emptyList(),
            calendar = cal
        )
        assertEquals("KZT", snapshot.currency)
    }

    @Test
    fun formatAmount_formatsIntegersWithoutDecimalsAndMapsCurrencySymbols() {
        assertEquals("8 000 ₸", DailyBudgetWidgetCalculator.formatAmount(8000.0, "KZT"))
        assertEquals("1 234.5 $", DailyBudgetWidgetCalculator.formatAmount(1234.5, "USD"))
        assertEquals("-15 000 ₸", DailyBudgetWidgetCalculator.formatAmount(-15000.0, "KZT"))
        assertEquals("500 €", DailyBudgetWidgetCalculator.formatAmount(500.0, "EUR"))
    }
}
