package com.example.ai

import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FinancialContextBuilderTest {

    private val timeZone: TimeZone = TimeZone.getTimeZone("Asia/Almaty")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `build computes calendar-aligned windows and excludes excluded transactions`() {
        // Wednesday 2026-04-15 15:00
        // This week: Mon 2026-04-13 .. Wed 2026-04-15 15:00
        // Last week: Mon 2026-04-06 .. Sun 2026-04-12 23:59:59.999
        // This month: 2026-04-01 .. 2026-04-15 15:00
        // Last month: 2026-03-01 .. 2026-03-31 23:59:59.999
        val now = millisAt(2026, 4, 15, 15, 0)

        val accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 150_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635",
                lastFourDigits = "4321",
                isArchived = false
            ),
            Account(
                id = 2L,
                name = "Old Card",
                type = AccountType.DEBIT_CARD,
                balance = 999_000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = "#008248",
                lastFourDigits = "9876",
                isArchived = true
            )
        )

        val categories = listOf(
            Category(id = 1L, name = "Фастфуд", iconName = "fastfood", colorHex = "#FF0000", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Продукты", iconName = "shopping_cart", colorHex = "#00FF00", type = TransactionType.EXPENSE),
            Category(id = 3L, name = "Зарплата", iconName = "work", colorHex = "#0000FF", type = TransactionType.INCOME),
            Category(id = 4L, name = "Здоровье", iconName = "healing", colorHex = "#00FFFF", type = TransactionType.EXPENSE)
        )

        val transactions = listOf(
            // This week expense
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 2_500.0,
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                merchant = "Magnum",
                timestamp = millisAt(2026, 4, 14, 10, 0),
                rawNotificationText = "SECRET_SMS_RAW_1234"
            ),
            // Last week expense (Fastfood)
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 4_800.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "KFC",
                timestamp = millisAt(2026, 4, 9, 18, 30),
                rawNotificationText = "RAW_CARD_4321_TEXT"
            ),
            // Excluded from analytics (must be ignored)
            Transaction(
                id = 3L,
                accountId = 1L,
                amount = 50_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Excluded Merchant",
                timestamp = millisAt(2026, 4, 10, 12, 0),
                isExcludedFromAnalytics = true
            ),
            // This month income
            Transaction(
                id = 4L,
                accountId = 1L,
                amount = 350_000.0,
                type = TransactionType.INCOME,
                categoryId = 3L,
                merchant = "Employer",
                timestamp = millisAt(2026, 4, 5, 9, 0)
            ),
            // Last month expense
            Transaction(
                id = 5L,
                accountId = 1L,
                amount = 12_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                merchant = "Small",
                timestamp = millisAt(2026, 3, 20, 14, 0)
            ),
            // This week income
            Transaction(
                id = 6L,
                accountId = 1L,
                amount = 25_000.0,
                type = TransactionType.INCOME,
                categoryId = 3L,
                merchant = "Bonus",
                timestamp = millisAt(2026, 4, 14, 12, 0)
            ),
            // Last month income
            Transaction(
                id = 7L,
                accountId = 1L,
                amount = 300_000.0,
                type = TransactionType.INCOME,
                categoryId = 3L,
                merchant = "Employer",
                timestamp = millisAt(2026, 3, 5, 9, 0)
            ),
            // Transfer (must not count as expense or income)
            Transaction(
                id = 8L,
                accountId = 1L,
                amount = 40_000.0,
                type = TransactionType.TRANSFER,
                categoryId = 2L,
                merchant = "Own Card",
                timestamp = millisAt(2026, 4, 14, 15, 0)
            ),
            // Non-finite amount (must be filtered out)
            Transaction(
                id = 9L,
                accountId = 1L,
                amount = Double.NaN,
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                merchant = "Corrupt",
                timestamp = millisAt(2026, 4, 14, 16, 0)
            )
        )

        val subscriptions = listOf(
            DetectedSubscription(
                merchant = "Spotify",
                averageAmount = 2_490.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 3
            )
        )

        val rules = listOf(
            RecurringRule(
                id = 1L,
                accountId = 1L,
                title = "spotify", // duplicate of detected subscription
                amount = 2_490.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 86_400_000L,
                categoryId = 1L
            ),
            RecurringRule(
                id = 2L,
                accountId = 1L,
                title = "Аренда",
                amount = 180_000.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 86_400_000L,
                categoryId = 2L
            )
        )

        val budgets = listOf(
            Budget(
                id = 1L,
                categoryId = 1L,
                amountLimit = 15_000.0,
                monthKey = "2026-04",
                title = "Фастфуд и Продукты",
                categoryIds = listOf(1L, 2L)
            )
        )

        val ctx = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = accounts,
            categories = categories,
            subscriptions = subscriptions,
            recurringRules = rules,
            budgets = budgets,
            nowMillis = now,
            timeZone = timeZone
        )

        // Archived account excluded
        assertEquals(150_000.0, ctx.totalBalance, 0.01)
        assertEquals(1, ctx.accountSummaries.size)

        // Spending & income windows (transfers and NaN excluded)
        assertEquals(2_500.0, ctx.thisWeekExpense, 0.01)
        assertEquals(4_800.0, ctx.lastWeekExpense, 0.01)
        assertEquals(7_300.0, ctx.thisMonthExpense, 0.01)
        assertEquals(25_000.0, ctx.thisWeekIncome, 0.01)
        assertEquals(375_000.0, ctx.thisMonthIncome, 0.01)
        assertEquals(12_000.0, ctx.lastMonthExpense, 0.01)
        assertEquals(300_000.0, ctx.lastMonthIncome, 0.01)

        // All category names include zero-transaction categories
        assertTrue(ctx.allCategoryNames.contains("Здоровье"))

        // Timeframe merchant lists
        assertEquals(1, ctx.topMerchantsThisWeek.size)
        assertEquals("Magnum", ctx.topMerchantsThisWeek.first().merchant)
        assertEquals(1, ctx.topMerchantsLastMonth.size)
        assertEquals("Small", ctx.topMerchantsLastMonth.first().merchant)

        // Subscriptions deduplicated & sorted descending
        assertEquals(2, ctx.subscriptions.size)
        assertEquals("Аренда", ctx.subscriptions.first().name)
        assertEquals("Spotify", ctx.subscriptions[1].name)

        // Budget calculation
        assertEquals(1, ctx.budgets.size)
        assertEquals(7_300.0, ctx.budgets.first().spent, 0.01)
        assertEquals(7_700.0, ctx.budgets.first().remaining, 0.01)

        // Privacy checks: no rawNotificationText or lastFourDigits in promptSummary or LLM prompt
        val prompt = ctx.toLlmPrompt("Сколько я потратил?")
        assertFalse(ctx.promptSummary.contains("SECRET_SMS_RAW_1234"))
        assertFalse(ctx.promptSummary.contains("RAW_CARD_4321_TEXT"))
        assertFalse(ctx.promptSummary.contains("4321"))
        assertFalse(ctx.promptSummary.contains("9876"))
        assertFalse(prompt.contains("SECRET_SMS_RAW_1234"))
        assertTrue(prompt.contains("Kaspi Gold"))
    }

    @Test
    fun `build keeps multi-currency totals separated and sums primaryCurrency consistently`() {
        val now = millisAt(2026, 4, 15, 15, 0)
        val accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635"
            ),
            Account(
                id = 2L,
                name = "USD Card",
                type = AccountType.DEBIT_CARD,
                balance = 500.0,
                currency = "USD",
                bankBrand = BankBrand.HALYK,
                colorHex = "#008248"
            )
        )
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#00FF00", type = TransactionType.EXPENSE)
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 10_000.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Magnum",
                timestamp = millisAt(2026, 4, 14, 10, 0)
            ),
            Transaction(
                id = 2L,
                accountId = 2L,
                amount = 50.0,
                currency = "USD",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Amazon",
                timestamp = millisAt(2026, 4, 14, 12, 0)
            )
        )

        val ctx = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = accounts,
            categories = categories,
            nowMillis = now,
            timeZone = timeZone
        )

        assertEquals("KZT", ctx.primaryCurrency)
        assertEquals(100_000.0, ctx.totalBalance, 0.01)
        assertEquals(2, ctx.accountSummaries.size)
        assertEquals(10_000.0, ctx.thisWeekExpense, 0.01)
        assertEquals(2, ctx.categoryTotalsThisWeek.size)
        assertTrue(ctx.categoryTotalsThisWeek.any { it.currency == "KZT" && it.totalAmount == 10_000.0 })
        assertTrue(ctx.categoryTotalsThisWeek.any { it.currency == "USD" && it.totalAmount == 50.0 })
    }

    @Test
    fun `build 6-arg PROJECT md contract overload works`() {
        val now = millisAt(2026, 4, 15, 12, 0)
        val ctx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )
        assertEquals(0.0, ctx.totalBalance, 0.01)
        assertEquals("KZT", ctx.primaryCurrency)
    }
}
