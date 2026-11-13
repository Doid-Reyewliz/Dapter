package com.example.domain.ai

import kotlinx.coroutines.flow.StateFlow

enum class LlmModelStatus {
    NOT_INSTALLED,
    LOADING,
    READY,
    ERROR
}

data class LlmResponse(
    val answer: String,
    val isFallback: Boolean,
    val modelName: String? = null,
    val latencyMs: Long = 0L,
    val errorMessage: String? = null
)

data class AccountSummary(
    val name: String,
    val bankName: String,
    val balance: Double,
    val currency: String,
    val type: String
)

data class CategorySpendSummary(
    val categoryId: Long,
    val categoryName: String,
    val totalAmount: Double,
    val transactionCount: Int,
    val currency: String
)

data class MerchantSpendSummary(
    val merchant: String,
    val totalAmount: Double,
    val transactionCount: Int,
    val currency: String
)

data class SubscriptionSummary(
    val name: String,
    val amount: Double,
    val currency: String,
    val cycleDescription: String,
    val source: String
)

data class BudgetSummary(
    val title: String,
    val limit: Double,
    val spent: Double,
    val remaining: Double,
    val currency: String,
    val monthKey: String
)

data class FinancialContext(
    val generatedAtMillis: Long,
    val primaryCurrency: String,
    val totalBalance: Double,
    val accountSummaries: List<AccountSummary>,
    val thisWeekExpense: Double,
    val lastWeekExpense: Double,
    val thisMonthExpense: Double,
    val thisMonthIncome: Double,
    val lastMonthExpense: Double,
    val categoryTotalsThisWeek: List<CategorySpendSummary>,
    val categoryTotalsLastWeek: List<CategorySpendSummary>,
    val categoryTotalsThisMonth: List<CategorySpendSummary>,
    val categoryTotalsLastMonth: List<CategorySpendSummary>,
    val topMerchantsThisMonth: List<MerchantSpendSummary>,
    val topMerchantsLastWeek: List<MerchantSpendSummary>,
    val subscriptions: List<SubscriptionSummary>,
    val budgets: List<BudgetSummary>,
    val promptSummary: String,
    val thisWeekIncome: Double = 0.0,
    val lastMonthIncome: Double = 0.0,
    val topMerchantsThisWeek: List<MerchantSpendSummary> = emptyList(),
    val topMerchantsLastMonth: List<MerchantSpendSummary> = emptyList(),
    val allCategoryNames: List<String> = emptyList(),
    val thisMonthExpensesByCurrency: Map<String, Double> = emptyMap(),
    val rolling7DaysExpense: Double? = null,
    val categoryTotalsRolling7Days: List<CategorySpendSummary>? = null,
    val topMerchantsRolling7Days: List<MerchantSpendSummary>? = null
) {
    fun toLlmPrompt(question: String): String {
        return buildString {
            appendLine("<|im_start|>system")
            appendLine(
                "You are Dapter's 100% offline personal finance assistant. " +
                    "Answer concisely and accurately in the user's language (Russian or English) " +
                    "using ONLY the provided financial summary. Never invent numbers."
            )
            appendLine()
            appendLine("Financial Summary:")
            appendLine(promptSummary)
            appendLine("<|im_end|>")
            appendLine("<|im_start|>user")
            appendLine(question.trim())
            appendLine("<|im_end|>")
            append("<|im_start|>assistant")
        }
    }
}

interface LocalLlmEngine {
    val modelStatus: StateFlow<LlmModelStatus>
    suspend fun generateAnswer(question: String, context: FinancialContext): LlmResponse
    suspend fun loadModelFromUri(uriString: String): Result<Unit>
}
