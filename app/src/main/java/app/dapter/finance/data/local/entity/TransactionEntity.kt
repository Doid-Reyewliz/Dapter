package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["subcategoryId"]),
        Index(value = ["splitParentId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val toAccountId: Long? = null,
    val amount: Double,
    val currency: String,
    val type: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchant: String,
    val timestamp: Long,
    val note: String,
    val tagsString: String,
    val isAutoCaptured: Boolean,
    val rawNotificationText: String? = null,
    val splitParentId: Long? = null,
    val isVerifiedFromStatement: Boolean = false,
    val isExcludedFromAnalytics: Boolean = false,
    val mccCode: String? = null
) {
    fun toDomain(): Transaction = Transaction(
        id = id,
        accountId = accountId,
        toAccountId = toAccountId,
        amount = amount,
        currency = currency,
        type = try { TransactionType.valueOf(type) } catch (e: Exception) { TransactionType.EXPENSE },
        categoryId = categoryId,
        subcategoryId = subcategoryId,
        merchant = merchant,
        timestamp = timestamp,
        note = note,
        tags = if (tagsString.isBlank()) emptyList() else tagsString.split(",").map { it.trim() },
        isAutoCaptured = isAutoCaptured,
        rawNotificationText = rawNotificationText,
        splitParentId = splitParentId,
        isVerifiedFromStatement = isVerifiedFromStatement,
        isExcludedFromAnalytics = isExcludedFromAnalytics,
        mccCode = mccCode
    )

    companion object {
        fun fromDomain(tx: Transaction): TransactionEntity = TransactionEntity(
            id = tx.id,
            accountId = tx.accountId,
            toAccountId = tx.toAccountId,
            amount = tx.amount,
            currency = tx.currency,
            type = tx.type.name,
            categoryId = tx.categoryId,
            subcategoryId = tx.subcategoryId,
            merchant = tx.merchant,
            timestamp = tx.timestamp,
            note = tx.note,
            tagsString = tx.tags.joinToString(","),
            isAutoCaptured = tx.isAutoCaptured,
            rawNotificationText = tx.rawNotificationText,
            splitParentId = tx.splitParentId,
            isVerifiedFromStatement = tx.isVerifiedFromStatement,
            isExcludedFromAnalytics = tx.isExcludedFromAnalytics,
            mccCode = tx.mccCode
        )
    }
}
