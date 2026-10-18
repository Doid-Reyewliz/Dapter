package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Goal

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val currency: String = "KZT",
    val deadlineMillis: Long? = null,
    val colorHex: String = "#00A887",
    val iconName: String = "savings",
    val isCompleted: Boolean = false
) {
    fun toDomain(): Goal = Goal(
        id = id,
        title = title,
        targetAmount = targetAmount,
        currentAmount = currentAmount,
        currency = currency,
        deadlineMillis = deadlineMillis,
        colorHex = colorHex,
        iconName = iconName,
        isCompleted = isCompleted
    )

    companion object {
        fun fromDomain(goal: Goal): GoalEntity = GoalEntity(
            id = goal.id,
            title = goal.title,
            targetAmount = goal.targetAmount,
            currentAmount = goal.currentAmount,
            currency = goal.currency,
            deadlineMillis = goal.deadlineMillis,
            colorHex = goal.colorHex,
            iconName = goal.iconName,
            isCompleted = goal.isCompleted
        )
    }
}
