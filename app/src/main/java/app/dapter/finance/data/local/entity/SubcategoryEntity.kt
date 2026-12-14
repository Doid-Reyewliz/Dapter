package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Subcategory

@Entity(
    tableName = "subcategories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["categoryId"])]
)
data class SubcategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val iconName: String = "",
    val keywords: String = ""
) {
    fun toDomain(): Subcategory = Subcategory(
        id = id,
        categoryId = categoryId,
        name = name,
        iconName = iconName,
        keywords = if (keywords.isBlank()) emptyList() else keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    )

    companion object {
        fun fromDomain(sub: Subcategory): SubcategoryEntity = SubcategoryEntity(
            id = sub.id,
            categoryId = sub.categoryId,
            name = sub.name,
            iconName = sub.iconName,
            keywords = sub.keywords.filter { it.isNotBlank() }.joinToString(",")
        )
    }
}
