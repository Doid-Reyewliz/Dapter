package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.InstallmentProvider

@Entity(
    tableName = "installments",
    indices = [Index(value = ["isClosed", "nextDueDateMillis"])]
)
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val provider: String = InstallmentProvider.KASPI_0_0_12.name,
    val totalAmount: Double,
    val currency: String = "KZT",
    val totalMonths: Int,
    val paidMonths: Int = 0,
    val monthlyPayment: Double,
    val billingDayOfMonth: Int = 15,
    val startDateMillis: Long,
    val nextDueDateMillis: Long,
    val linkedAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val isClosed: Boolean = false
) {
    fun toDomain(): Installment = Installment(
        id = id,
        title = title,
        provider = InstallmentProvider.fromString(provider),
        totalAmount = totalAmount,
        currency = currency,
        totalMonths = totalMonths,
        paidMonths = paidMonths,
        monthlyPayment = monthlyPayment,
        billingDayOfMonth = billingDayOfMonth,
        startDateMillis = startDateMillis,
        nextDueDateMillis = nextDueDateMillis,
        linkedAccountId = linkedAccountId,
        categoryId = categoryId,
        note = note,
        isClosed = isClosed
    )

    companion object {
        fun fromDomain(installment: Installment): InstallmentEntity = InstallmentEntity(
            id = installment.id,
            title = installment.title,
            provider = installment.provider.name,
            totalAmount = installment.totalAmount,
            currency = installment.currency,
            totalMonths = installment.totalMonths,
            paidMonths = installment.paidMonths,
            monthlyPayment = installment.monthlyPayment,
            billingDayOfMonth = installment.billingDayOfMonth,
            startDateMillis = installment.startDateMillis,
            nextDueDateMillis = installment.nextDueDateMillis,
            linkedAccountId = installment.linkedAccountId,
            categoryId = installment.categoryId,
            note = installment.note,
            isClosed = installment.isClosed
        )
    }
}
