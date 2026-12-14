package app.dapter.finance.domain.model

enum class DebtType {
    LENT,      // «Мне должны»
    BORROWED   // «Я должен»
}

data class Debt(
    val id: Long = System.currentTimeMillis(),
    val personName: String,
    val initialAmount: Double,
    val currentAmount: Double,
    val type: DebtType,
    val currency: String = "KZT",
    val dueDateMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isSettled: Boolean = false,
    val note: String = "",
    val linkedAccountId: Long? = null
) {
    val progress: Float
        get() = if (initialAmount > 0.0) {
            ((initialAmount - currentAmount) / initialAmount).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }

    val isOverdue: Boolean
        get() = dueDateMillis != null && !isSettled && dueDateMillis < System.currentTimeMillis()
}
