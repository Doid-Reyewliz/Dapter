package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.P2PRule

@Entity(
    tableName = "p2p_rules",
    indices = [Index(value = ["contactPattern"])]
)
data class P2PRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactPattern: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchantOverride: String = "",
    val matchCount: Int = 1,
    val lastUsedTimestamp: Long = System.currentTimeMillis()
) {
    fun toDomain(): P2PRule = P2PRule(
        id = id,
        contactPattern = contactPattern,
        categoryId = categoryId,
        subcategoryId = subcategoryId,
        merchantOverride = merchantOverride,
        matchCount = matchCount,
        lastUsedTimestamp = lastUsedTimestamp
    )

    companion object {
        fun fromDomain(rule: P2PRule): P2PRuleEntity = P2PRuleEntity(
            id = rule.id,
            contactPattern = rule.contactPattern,
            categoryId = rule.categoryId,
            subcategoryId = rule.subcategoryId,
            merchantOverride = rule.merchantOverride,
            matchCount = rule.matchCount,
            lastUsedTimestamp = rule.lastUsedTimestamp
        )
    }
}
