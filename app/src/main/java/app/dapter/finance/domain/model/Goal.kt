package app.dapter.finance.domain.model

data class Goal(
    val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val currency: String = "KZT",
    val deadlineMillis: Long? = null,
    val colorHex: String = "#00A887",
    val iconName: String = "savings",
    val isCompleted: Boolean = false
) {
    val progress: Float
        get() = if (targetAmount <= 0.0) 0f else (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f)

    val remainingAmount: Double
        get() = (targetAmount - currentAmount).coerceAtLeast(0.0)

    val percentage: Int
        get() = (progress * 100).toInt()
}
