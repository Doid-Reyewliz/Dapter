package com.example.domain.model

data class Category(
    val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val type: TransactionType,
    val keywords: List<String> = emptyList()
)

data class Subcategory(
    val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val iconName: String = "",
    val keywords: List<String> = emptyList()
)

enum class BudgetType {
    LIMIT,
    TARGET,
    EXPECTED
}

data class Budget(
    val id: Long = 0,
    val categoryId: Long,
    val amountLimit: Double,
    val rolloverAmount: Double = 0.0,
    val monthKey: String,
    val budgetType: BudgetType = BudgetType.LIMIT,
    val title: String = "",
    val categoryIds: List<Long> = emptyList()
) {
    val effectiveCategoryIds: List<Long>
        get() = if (categoryIds.isNotEmpty()) categoryIds.distinct() else listOf(categoryId)
}

enum class RecurringFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

data class RecurringRule(
    val id: Long = 0,
    val accountId: Long,
    val title: String,
    val amount: Double,
    val frequency: RecurringFrequency,
    val nextDueDate: Long,
    val categoryId: Long,
    val isAutoRecord: Boolean = true
)

data class CashFlowDay(
    val dateString: String,
    val dayOfMonth: Int,
    val income: Double,
    val expense: Double,
    val netFlow: Double
)

data class MonthlyComparisonData(
    val monthKey: String,
    val monthLabel: String,
    val year: Int,
    val expense: Double,
    val income: Double,
    val netFlow: Double,
    val isCurrentMonth: Boolean,
    val topCategoryName: String? = null,
    val transactionCount: Int = 0
)

data class CategoryDistributionItem(
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val iconName: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int,
    val averageAmount: Double
)

data class SubcategoryDistributionItem(
    val subcategoryId: Long?,
    val subcategoryName: String,
    val categoryId: Long,
    val categoryName: String,
    val colorHex: String,
    val iconName: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int,
    val averageAmount: Double
)

