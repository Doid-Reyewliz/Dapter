package app.dapter.finance.domain.model

enum class TransactionType(val title: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer")
}

data class Transaction(
    val id: Long = 0,
    val accountId: Long,
    val toAccountId: Long? = null,
    val amount: Double,
    val currency: String = "KZT",
    val type: TransactionType,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchant: String,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
    val tags: List<String> = emptyList(),
    val isAutoCaptured: Boolean = false,
    val rawNotificationText: String? = null,
    val splitParentId: Long? = null,
    val isVerifiedFromStatement: Boolean = false,
    val isExcludedFromAnalytics: Boolean = false,
    val mccCode: String? = null
)
