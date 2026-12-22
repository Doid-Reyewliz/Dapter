package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule

@Entity(
    tableName = "recurring_rules",
    indices = [
        Index(value = ["isAutoRecord", "nextDueDate"]),
        Index(value = ["accountId"])
    ]
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val title: String,
    val amount: Double,
    val frequency: String,
    val nextDueDate: Long,
    val categoryId: Long,
    val isAutoRecord: Boolean
) {
    fun toDomain(): RecurringRule = RecurringRule(
        id = id,
        accountId = accountId,
        title = title,
        amount = amount,
        frequency = try { RecurringFrequency.valueOf(frequency) } catch (e: Exception) { RecurringFrequency.MONTHLY },
        nextDueDate = nextDueDate,
        categoryId = categoryId,
        isAutoRecord = isAutoRecord
    )

    companion object {
        fun fromDomain(rule: RecurringRule): RecurringRuleEntity = RecurringRuleEntity(
            id = rule.id,
            accountId = rule.accountId,
            title = rule.title,
            amount = rule.amount,
            frequency = rule.frequency.name,
            nextDueDate = rule.nextDueDate,
            categoryId = rule.categoryId,
            isAutoRecord = rule.isAutoRecord
        )
    }
}
