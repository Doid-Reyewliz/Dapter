package com.example

import com.example.data.local.DashboardWidget
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.ContributionHeatmapBuilder
import com.example.domain.model.CoverStyle
import com.example.domain.model.DailyAllowanceCalculator
import com.example.domain.model.PaceStatus
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class EnhancementsFeatureTest {

    @Test
    fun testCoverStyleDefaultsAndParsing() {
        assertEquals(CoverStyle.AURORA, CoverStyle.defaultFor(BankBrand.KASPI))
        assertEquals(CoverStyle.WAVE, CoverStyle.defaultFor(BankBrand.HALYK))
        assertEquals(CoverStyle.MESH, CoverStyle.defaultFor(BankBrand.FREEDOM))

        assertEquals(CoverStyle.NORTHERN_LIGHTS, CoverStyle.fromRaw("northern_lights", BankBrand.KASPI))
        assertEquals(CoverStyle.SUNSET, CoverStyle.fromRaw("SUNSET", BankBrand.HALYK))
        assertEquals(CoverStyle.AURORA, CoverStyle.fromRaw(null, BankBrand.KASPI))
        assertEquals(CoverStyle.WAVE, CoverStyle.fromRaw("", BankBrand.HALYK))
        assertEquals(CoverStyle.MESH, CoverStyle.fromRaw("NON_EXISTENT_STYLE", BankBrand.FREEDOM))
    }

    @Test
    fun testLimitBudgetPaceStatusesAndDailyAllowance() {
        val budget = Budget(
            id = 1L,
            categoryId = 1L,
            amountLimit = 90000.0,
            rolloverAmount = 10000.0, // effectiveLimit = 100,000
            monthKey = "2026-05",
            budgetType = BudgetType.LIMIT,
            title = "Food & Groceries",
            categoryIds = listOf(1L, 2L)
        )

        // Day 15 of 30 -> expectedProgress = 0.50f, remainingDays = 16
        val onTrack = DailyAllowanceCalculator.calculateBudgetPace(budget, spentAmount = 50000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.ON_TRACK, onTrack.status)
        assertEquals(50000.0, onTrack.remainingAmount, 0.01)
        assertEquals(50000.0 / 16.0, onTrack.dailyAllowance, 0.01)

        // actualProgress = 0.56f (> 0.50 + 0.03 = 0.53) -> WARNING
        val warning = DailyAllowanceCalculator.calculateBudgetPace(budget, spentAmount = 56000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.WARNING, warning.status)

        // actualProgress = 0.70f (> 0.50 + 0.12 = 0.62) -> OVER_PACE
        val overPace = DailyAllowanceCalculator.calculateBudgetPace(budget, spentAmount = 70000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.OVER_PACE, overPace.status)

        // spentAmount > 100,000 -> EXCEEDED, dailyAllowance = 0
        val exceeded = DailyAllowanceCalculator.calculateBudgetPace(budget, spentAmount = 115000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.EXCEEDED, exceeded.status)
        assertEquals(0.0, exceeded.dailyAllowance, 0.01)
        assertEquals(-15000.0, exceeded.remainingAmount, 0.01)
    }

    @Test
    fun testTargetAndExpectedBudgetPaces() {
        val targetBudget = Budget(
            id = 2L,
            categoryId = 9L,
            amountLimit = 200000.0,
            monthKey = "2026-05",
            budgetType = BudgetType.TARGET,
            title = "Emergency Savings"
        )

        val met = DailyAllowanceCalculator.calculateBudgetPace(targetBudget, spentAmount = 210000.0, dayOfMonth = 20, totalDaysInMonth = 30)
        assertEquals(PaceStatus.TARGET_MET, met.status)

        // Day 24 of 30 -> expected = 0.80, actual = 0.30 -> actual + 0.10 < expected -> TARGET_BEHIND
        val behind = DailyAllowanceCalculator.calculateBudgetPace(targetBudget, spentAmount = 60000.0, dayOfMonth = 24, totalDaysInMonth = 30)
        assertEquals(PaceStatus.TARGET_BEHIND, behind.status)

        val expectedBudget = Budget(
            id = 3L,
            categoryId = 7L,
            amountLimit = 50000.0,
            monthKey = "2026-05",
            budgetType = BudgetType.EXPECTED,
            title = "Utilities"
        )
        val expectedOk = DailyAllowanceCalculator.calculateBudgetPace(expectedBudget, spentAmount = 52000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.ON_TRACK, expectedOk.status)

        val expectedHigh = DailyAllowanceCalculator.calculateBudgetPace(expectedBudget, spentAmount = 60000.0, dayOfMonth = 15, totalDaysInMonth = 30)
        assertEquals(PaceStatus.WARNING, expectedHigh.status)
    }

    @Test
    fun testMonthlyDailyAllowanceSummaryWithMultiCategoryBudgets() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.APRIL) // 30 days
            set(Calendar.DAY_OF_MONTH, 21)      // remainingDays = 30 - 21 + 1 = 10
        }
        val budgets = listOf(
            Budget(id = 1, categoryId = 1, amountLimit = 60000.0, monthKey = "2026-04", budgetType = BudgetType.LIMIT, categoryIds = listOf(1L, 2L)),
            Budget(id = 2, categoryId = 3, amountLimit = 40000.0, monthKey = "2026-04", budgetType = BudgetType.LIMIT),
            Budget(id = 3, categoryId = 9, amountLimit = 50000.0, monthKey = "2026-04", budgetType = BudgetType.TARGET),
            Budget(id = 4, categoryId = 8, amountLimit = 20000.0, monthKey = "2026-04", budgetType = BudgetType.EXPECTED)
        )
        val spentByCategory = mapOf(1L to 15000.0, 2L to 5000.0, 3L to 10000.0, 9L to 25000.0, 8L to 12000.0)

        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = budgets,
            spentForBudget = { b -> b.effectiveCategoryIds.sumOf { spentByCategory[it] ?: 0.0 } },
            calendar = cal
        )

        assertEquals(100000.0, summary.totalLimitBudget, 0.01)
        assertEquals(30000.0, summary.totalSpentOnLimits, 0.01)
        assertEquals(70000.0, summary.remainingBudget, 0.01)
        assertEquals(10, summary.remainingDaysInMonth)
        assertEquals(7000.0, summary.dailyAllowance, 0.01)
        assertEquals(2, summary.activeLimitBudgetsCount)
        assertEquals(25000.0, summary.totalTargetSaved, 0.01)
        assertEquals(50000.0, summary.totalTargetGoal, 0.01)
        assertEquals(12000.0, summary.totalExpectedSpent, 0.01)
        assertEquals(20000.0, summary.totalExpectedGoal, 0.01)
    }

    @Test
    fun testDashboardWidgetEncodingAndFallback() {
        assertEquals(DashboardWidget.DEFAULT_ORDER, DashboardWidget.decodeOrder(null))
        assertEquals(DashboardWidget.DEFAULT_ORDER, DashboardWidget.decodeOrder("CORRUPT_1,CORRUPT_2"))

        val custom = listOf(
            DashboardWidget.CONTRIBUTION_HEATMAP,
            DashboardWidget.LEAK_HUNTER,
            DashboardWidget.ACCOUNTS
        )
        val decoded = DashboardWidget.decodeOrder(DashboardWidget.encodeList(custom))
        assertEquals(DashboardWidget.entries.size, decoded.size)
        assertEquals(DashboardWidget.CONTRIBUTION_HEATMAP, decoded[0])
        assertEquals(DashboardWidget.LEAK_HUNTER, decoded[1])
        assertEquals(DashboardWidget.ACCOUNTS, decoded[2])
        assertTrue(decoded.containsAll(DashboardWidget.entries))

        val hidden = setOf(DashboardWidget.CASHFLOW_FORECAST, DashboardWidget.FINANCIAL_HEALTH)
        val decodedSet = DashboardWidget.decodeSet(DashboardWidget.encodeSet(hidden))
        assertEquals(hidden, decodedSet)
        assertEquals(emptySet<DashboardWidget>(), DashboardWidget.decodeSet("UNKNOWN_WIDGET"))
    }

    @Test
    fun testContributionHeatmapBuilderGridAndAggregation() {
        // Wednesday 2026-04-15 (dayOfWeekIndex = 2, Thu/Fri/Sat/Sun = future)
        val refCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.APRIL)
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayTs = refCal.timeInMillis
        val yesterdayTs = todayTs - 86_400_000L

        val txs = listOf(
            Transaction(id = 1, accountId = 1, amount = 12000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1, merchant = "Magnum", timestamp = todayTs),
            Transaction(id = 2, accountId = 1, amount = 50000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 9, merchant = "Bonus", timestamp = todayTs),
            Transaction(id = 3, accountId = 1, amount = 4500.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2, merchant = "Cafe", timestamp = yesterdayTs),
            // Split child and excluded transaction should be ignored
            Transaction(id = 4, accountId = 1, amount = 9999.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1, merchant = "Child", timestamp = todayTs, splitParentId = 1L),
            Transaction(id = 5, accountId = 1, amount = 8888.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1, merchant = "Excluded", timestamp = todayTs, isExcludedFromAnalytics = true),
            // Transfer should not count toward income or expense
            Transaction(id = 6, accountId = 1, amount = 25000.0, currency = "KZT", type = TransactionType.TRANSFER, categoryId = 11, merchant = "Transfer", timestamp = todayTs)
        )

        val days = ContributionHeatmapBuilder.build(
            transactions = txs,
            weeks = 26,
            referenceCal = refCal,
            locale = Locale.US,
            amountInKzt = { it.amount }
        )

        assertEquals(26 * 7, days.size)

        val todayCell = days.first { it.dateKey == "2026-04-15" }
        assertFalse(todayCell.isFuture)
        assertEquals(2, todayCell.dayOfWeekIndex) // Wednesday
        assertEquals(12000.0, todayCell.expense, 0.01)
        assertEquals(50000.0, todayCell.income, 0.01)
        assertEquals(38000.0, todayCell.netFlow, 0.01)
        assertEquals(3, todayCell.transactionCount)

        val yesterdayCell = days.first { it.dateKey == "2026-04-14" }
        assertFalse(yesterdayCell.isFuture)
        assertEquals(4500.0, yesterdayCell.expense, 0.01)

        val futureCell = days.first { it.dateKey == "2026-04-16" }
        assertTrue(futureCell.isFuture)
        assertEquals(0.0, futureCell.expense, 0.01)
        assertEquals(0, futureCell.transactionCount)
    }
}
