package app.dapter.finance.domain.model

/**
 * Captures the previous category assignment for a single transaction before an automated learn move.
 */
data class PreviousTxCategoryState(
    val txId: Long,
    val previousCategoryId: Long,
    val previousSubcategoryId: Long?
)

/**
 * Represents a reversible merchant category learning action that retroactively categorized
 * unassigned historical transactions and offers 2-tier undo ("Only this one" vs full "Undo").
 */
data class LearnedCategoryMove(
    val editedTxId: Long,
    val merchant: String,
    val targetCategoryId: Long,
    val targetCategoryName: String,
    val targetSubcategoryId: Long?,
    val previousEditedState: PreviousTxCategoryState?,
    val movedPastTransactions: List<PreviousTxCategoryState>,
    val previousP2PRule: P2PRule?,
    val createdRuleId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)
