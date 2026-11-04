package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val counterpartyName: String,
    val counterpartyPhone: String? = null,
    val direction: String,
    val principalAmount: Double,
    val paidAmount: Double = 0.0,
    val currency: String = "KZT",
    val createdAt: Long = System.currentTimeMillis(),
    val dueDateMillis: Long? = null,
    val note: String = "",
    val linkedAccountId: Long? = null,
    val isClosed: Boolean = false,
    val reminderEnabled: Boolean = false
) {
    fun toDomain(): Debt {
        val debtType = try {
            DebtType.valueOf(direction)
        } catch (_: Exception) {
            DebtType.LENT
        }
        val remaining = (principalAmount - paidAmount).coerceAtLeast(0.0)
        return Debt(
            id = id,
            personName = counterpartyName,
            initialAmount = principalAmount,
            currentAmount = remaining,
            type = debtType,
            currency = currency,
            dueDateMillis = dueDateMillis,
            createdAt = createdAt,
            isSettled = isClosed || remaining <= 0.0,
            note = note,
            linkedAccountId = linkedAccountId
        )
    }

    companion object {
        fun fromDomain(debt: Debt): DebtEntity {
            val paid = (debt.initialAmount - debt.currentAmount).coerceAtLeast(0.0)
            return DebtEntity(
                id = debt.id,
                counterpartyName = debt.personName,
                counterpartyPhone = null,
                direction = debt.type.name,
                principalAmount = debt.initialAmount,
                paidAmount = paid,
                currency = debt.currency,
                createdAt = debt.createdAt,
                dueDateMillis = debt.dueDateMillis,
                note = debt.note,
                linkedAccountId = debt.linkedAccountId,
                isClosed = debt.isSettled || debt.currentAmount <= 0.0,
                reminderEnabled = false
            )
        }
    }
}
