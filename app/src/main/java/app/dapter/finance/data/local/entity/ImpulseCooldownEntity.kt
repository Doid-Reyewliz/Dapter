package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.ImpulseCooldownStatus

@Entity(
    tableName = "impulse_cooldowns",
    indices = [Index(value = ["status"])]
)
data class ImpulseCooldownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currency: String = "KZT",
    val createdAt: Long = System.currentTimeMillis(),
    val durationHours: Int = 48,
    val status: String = "PENDING",
    val note: String = ""
) {
    fun toDomain(): ImpulseCooldown = ImpulseCooldown(
        id = id,
        title = title,
        targetAmount = targetAmount,
        currency = currency,
        createdAt = createdAt,
        durationHours = durationHours,
        status = try { ImpulseCooldownStatus.valueOf(status) } catch (e: Exception) { ImpulseCooldownStatus.PENDING },
        note = note
    )

    companion object {
        fun fromDomain(item: ImpulseCooldown): ImpulseCooldownEntity = ImpulseCooldownEntity(
            id = item.id,
            title = item.title,
            targetAmount = item.targetAmount,
            currency = item.currency,
            createdAt = item.createdAt,
            durationHours = item.durationHours,
            status = item.status.name,
            note = item.note
        )
    }
}
