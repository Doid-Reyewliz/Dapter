package app.dapter.finance.recap

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.recap.MonthlyRecapEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Unit tests for Milestone 3 (R1): MonthlyRecapEngine aggregation & multi-currency conversion.
 */
class MonthlyRecapEngineTest {

    private val categories = listOf(
        Category(id = 1L, name = "Groceries", iconName = "shopping_cart", colorHex = "#10B981", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Dining", iconName = "restaurant", colorHex = "#F59E0B", type = TransactionType.EXPENSE),
        Category(id = 3L, name = "Salary", iconName = "payments", colorHex = "#059669", type = TransactionType.INCOME)
    )

    private fun utcTimestamp(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun `computeMonthlyRecap aggregates income expenses savingsRate and topCategories`() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 3L, amount = 500_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Salary", timestamp = utcTimestamp(2026, 11, 5)),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 120_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Magnum", timestamp = utcTimestamp(2026, 11, 10)),
            Transaction(id = 3L, accountId = 1L, categoryId = 2L, amount = 80_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Cafe", timestamp = utcTimestamp(2026, 11, 14))
        )

        val recap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions = txs,
            categories = categories,
            year = 2026,
            month = 11
        )

        assertEquals("2026-11", recap.monthKey)
        assertEquals(500_000.0, recap.totalIncome, 0.001)
        assertEquals(200_000.0, recap.totalExpenses, 0.001)
        assertEquals(300_000.0, recap.netBalance, 0.001)
        assertEquals(60.0, recap.savingsRate, 0.001)
        assertEquals(3, recap.totalTransactionCount)
        assertEquals(2, recap.topCategories.size)
        assertEquals("Groceries", recap.topCategories[0].categoryName)
        assertEquals(60.0, recap.topCategories[0].percentageOfTotal, 0.01)
        assertNotNull(recap.largestExpense)
        assertEquals("Magnum", recap.largestExpense?.merchant)
    }

    @Test
    fun `computeMonthlyRecap handles empty month gracefully`() {
        val recap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions = emptyList(),
            categories = categories,
            year = 2026,
            month = 11
        )

        assertEquals(0.0, recap.totalIncome, 0.001)
        assertEquals(0.0, recap.totalExpenses, 0.001)
        assertEquals(0.0, recap.netBalance, 0.001)
        assertEquals(0.0, recap.savingsRate, 0.001)
        assertEquals(0, recap.totalTransactionCount)
        assertNull(recap.largestExpense)
    }

    @Test
    fun `parseYearMonth parses valid key and falls back safely`() {
        assertEquals(2026 to 11, MonthlyRecapEngine.parseYearMonth("2026-11"))
        val fallback = MonthlyRecapEngine.parseYearMonth("invalid")
        assertEquals(true, fallback.second in 1..12)
    }
}
