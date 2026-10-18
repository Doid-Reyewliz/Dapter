package app.dapter.finance.domain.model

enum class ImpulseCooldownStatus {
    PENDING,
    SAVED,
    PURCHASED
}

data class ImpulseCooldown(
    val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currency: String = "KZT",
    val createdAt: Long = System.currentTimeMillis(),
    val durationHours: Int = 48,
    val status: ImpulseCooldownStatus = ImpulseCooldownStatus.PENDING,
    val note: String = ""
) {
    val expiresAt: Long
        get() = createdAt + durationHours * 3600 * 1000L

    val isExpired: Boolean
        get() = System.currentTimeMillis() >= expiresAt

    val remainingMillis: Long
        get() = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
}
