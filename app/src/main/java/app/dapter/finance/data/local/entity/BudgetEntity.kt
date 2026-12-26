package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Budget

@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["monthKey"]),
        Index(value = ["categoryId"])
    ]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amountLimit: Double,
    val rolloverAmount: Double,
    val monthKey: String
) {
    fun toDomain(): Budget = Budget(
        id = id,
        categoryId = categoryId,
        amountLimit = amountLimit,
        rolloverAmount = rolloverAmount,
        monthKey = monthKey
    )

    companion object {
        fun fromDomain(b: Budget): BudgetEntity = BudgetEntity(
            id = b.id,
            categoryId = b.categoryId,
            amountLimit = b.amountLimit,
            rolloverAmount = b.rolloverAmount,
            monthKey = b.monthKey
        )
    }
}
