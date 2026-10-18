package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val type: String,
    val keywords: String = ""
) {
    fun toDomain(): Category = Category(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        type = try { TransactionType.valueOf(type) } catch (e: Exception) { TransactionType.EXPENSE },
        keywords = if (keywords.isBlank()) emptyList() else keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    )

    companion object {
        fun fromDomain(cat: Category): CategoryEntity = CategoryEntity(
            id = cat.id,
            name = cat.name,
            iconName = cat.iconName,
            colorHex = cat.colorHex,
            type = cat.type.name,
            keywords = cat.keywords.filter { it.isNotBlank() }.joinToString(",")
        )
    }
}
