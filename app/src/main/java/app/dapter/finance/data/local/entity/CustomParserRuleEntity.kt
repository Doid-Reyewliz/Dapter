package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "custom_parser_rules",
    indices = [Index(value = ["isEnabled", "priority"])]
)
data class CustomParserRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val sourceFilter: String = "",
    val pattern: String,
    val transactionType: String = "EXPENSE",
    val targetAccountId: Long? = null,
    val defaultCategoryId: Long? = null,
    val isEnabled: Boolean = true,
    val priority: Int = 0,
    val matchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val packageFilter: String
        get() = sourceFilter

    val defaultTransactionType: String
        get() = transactionType

    val isRegexMode: Boolean
        get() = pattern.startsWith("(?<") || (!pattern.contains("{amount}") && !pattern.contains("{merchant}"))

    @Ignore
    constructor(
        id: Long = 0,
        name: String,
        packageFilter: String = "",
        pattern: String,
        isRegexMode: Boolean = false,
        defaultTransactionType: String = "EXPENSE",
        targetAccountId: Long? = null,
        defaultCategoryId: Long? = null,
        isEnabled: Boolean = true,
        priority: Int = 0,
        matchCount: Int = 0,
        createdAt: Long = System.currentTimeMillis()
    ) : this(
        id = id,
        name = name,
        sourceFilter = packageFilter,
        pattern = pattern,
        transactionType = defaultTransactionType,
        targetAccountId = targetAccountId,
        defaultCategoryId = defaultCategoryId,
        isEnabled = isEnabled,
        priority = priority,
        matchCount = matchCount,
        createdAt = createdAt
    )
}
