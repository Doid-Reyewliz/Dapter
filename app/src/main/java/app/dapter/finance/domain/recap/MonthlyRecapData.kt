package app.dapter.finance.domain.recap

import app.dapter.finance.domain.model.Transaction

/**
 * Aggregated monthly financial summary for Wrapped-style Recap cards, PNG posters, and PDF reports.
 */
data class MonthlyRecapData(
    val monthKey: String, // e.g. "2026-11"
    val monthDisplayName: String, // e.g. "November 2026"
    val totalIncome: Double,
    val totalExpenses: Double,
    val netBalance: Double,
    val savingsRate: Double,
    val topCategories: List<TopCategoryRecapItem>,
    val totalTransactionCount: Int,
    val dailyAverageSpending: Double,
    val largestExpense: Transaction?
)

/**
 * Top spending category entry within a [MonthlyRecapData] report.
 */
data class TopCategoryRecapItem(
    val categoryId: Long,
    val categoryName: String,
    val iconName: String,
    val colorHex: String,
    val amount: Double,
    val percentageOfTotal: Double
)
