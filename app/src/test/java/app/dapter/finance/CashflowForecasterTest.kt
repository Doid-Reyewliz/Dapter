package app.dapter.finance

import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.CashflowForecaster
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CashflowForecasterTest {

    @Test
    fun testSurplusWhenIncomeExceedsExpenses() {
        val now = System.currentTimeMillis()
        val txs = listOf(
            Transaction(id = 1, accountId = 1, amount = 300000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 1, merchant = "Salary", timestamp = now - 86400000L),
            Transaction(id = 2, accountId = 1, amount = 90000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2, merchant = "Groceries", timestamp = now - 86400000L)
        )
        val forecast = CashflowForecaster.calculate(
            totalBalance = 500000.0,
            transactions = txs,
            recurringRules = emptyList(),
            daysWindow = 30
        )

        assertEquals(3000.0, forecast.dailyBurnRate, 0.01)
        assertEquals(10000.0, forecast.dailyIncomeRate, 0.01)
        assertEquals(7000.0, forecast.netDailyRate, 0.01)
        assertEquals(BurnStatus.SURPLUS, forecast.burnStatus)
        assertTrue(forecast.currentRunwayDays >= 365)
    }

    @Test
    fun testCautionWhenRunwayIsBetween15And30Days() {
        val now = System.currentTimeMillis()
        // Daily burn: 300000 / 30 = 10000/day. No income.
        // Balance = 200000. Runway = 200000 / 10000 = 20 days -> CAUTION
        val txs = listOf(
            Transaction(id = 1, accountId = 1, amount = 300000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2, merchant = "Rent", timestamp = now - 86400000L)
        )
        val forecast = CashflowForecaster.calculate(
            totalBalance = 200000.0,
            transactions = txs,
            recurringRules = emptyList(),
            daysWindow = 30
        )

        assertEquals(10000.0, forecast.dailyBurnRate, 0.01)
        assertEquals(20, forecast.currentRunwayDays)
        assertEquals(BurnStatus.CAUTION, forecast.burnStatus)
    }

    @Test
    fun testCriticalWhenRunwayIsUnder14Days() {
        val now = System.currentTimeMillis()
        // Daily burn: 300000 / 30 = 10000/day.
        // Balance = 70000. Runway = 70000 / 10000 = 7 days -> CRITICAL
        val txs = listOf(
            Transaction(id = 1, accountId = 1, amount = 300000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2, merchant = "Rent", timestamp = now - 86400000L)
        )
        val forecast = CashflowForecaster.calculate(
            totalBalance = 70000.0,
            transactions = txs,
            recurringRules = emptyList(),
            daysWindow = 30
        )

        assertEquals(7, forecast.currentRunwayDays)
        assertEquals(BurnStatus.CRITICAL, forecast.burnStatus)
    }

    @Test
    fun testRecurringRulesIncludedInMonthEndProjection() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, 1) // Due tomorrow (within month)

        val recurring = listOf(
            RecurringRule(
                id = 1,
                accountId = 1,
                title = "Gym subscription",
                amount = 25000.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = cal.timeInMillis,
                categoryId = 3
            )
        )

        val forecast = CashflowForecaster.calculate(
            totalBalance = 100000.0,
            transactions = emptyList(),
            recurringRules = recurring,
            daysWindow = 30
        )

        assertEquals(25000.0, forecast.pendingRecurringAmount, 0.01)
        assertEquals(75000.0, forecast.projectedEndOfMonthBalance, 0.01)
    }
}
