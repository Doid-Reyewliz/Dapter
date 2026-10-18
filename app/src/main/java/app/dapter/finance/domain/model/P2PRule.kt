package app.dapter.finance.domain.model

data class P2PRule(
    val id: Long = 0,
    val contactPattern: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchantOverride: String = "",
    val matchCount: Int = 1,
    val lastUsedTimestamp: Long = System.currentTimeMillis()
)
