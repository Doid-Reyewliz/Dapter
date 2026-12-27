package app.dapter.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.dapter.finance.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsSync(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getTransactionsByAccount(accountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    suspend fun getTransactionsBetweenSync(startTime: Long, endTime: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE splitParentId IN (:parentIds)")
    suspend fun getSplitChildrenForParentsSync(parentIds: List<Long>): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>): List<Long>

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id")
    suspend fun updateTransactionCategory(id: Long, categoryId: Long)

    @Query("UPDATE transactions SET categoryId = :categoryId, subcategoryId = :subcategoryId WHERE id = :id")
    suspend fun updateTransactionCategoryAndSubcategory(id: Long, categoryId: Long, subcategoryId: Long?)

    @Transaction
    suspend fun updateTransactionsCategoryAndSubcategoryBatch(updates: List<Triple<Long, Long, Long?>>) {
        for (item in updates) {
            updateTransactionCategoryAndSubcategory(item.first, item.second, item.third)
        }
    }

    @Query("UPDATE transactions SET subcategoryId = NULL WHERE subcategoryId = :subcategoryId")
    suspend fun clearSubcategory(subcategoryId: Long): Int

    @Query("UPDATE transactions SET categoryId = :targetCategoryId WHERE merchant LIKE '%' || :nameQuery || '%' ESCAPE '\\' OR rawNotificationText LIKE '%' || :nameQuery || '%' ESCAPE '\\' OR note LIKE '%' || :nameQuery || '%' ESCAPE '\\'")
    suspend fun updateCategoryForTransactionsByName(targetCategoryId: Long, nameQuery: String): Int

    @Query("UPDATE transactions SET categoryId = :targetCategoryId, subcategoryId = :targetSubcategoryId WHERE merchant LIKE '%' || :nameQuery || '%' ESCAPE '\\' OR rawNotificationText LIKE '%' || :nameQuery || '%' ESCAPE '\\' OR note LIKE '%' || :nameQuery || '%' ESCAPE '\\'")
    suspend fun updateSubcategoryForTransactionsByName(targetCategoryId: Long, targetSubcategoryId: Long?, nameQuery: String): Int

    @Query("UPDATE transactions SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignTransactionsCategory(oldCategoryId: Long, newCategoryId: Long): Int

    @Query("UPDATE transactions SET accountId = :accountId WHERE id = :id")
    suspend fun updateTransactionAccount(id: Long, accountId: Long)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long): Int

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteTransactionsByAccount(accountId: Long)

    @Query("UPDATE transactions SET isExcludedFromAnalytics = :isExcluded WHERE id = :id")
    suspend fun updateTransactionExcluded(id: Long, isExcluded: Boolean)

    @Query("UPDATE transactions SET isVerifiedFromStatement = 1, mccCode = :mccCode WHERE id = :id")
    suspend fun markTransactionVerifiedFromStatement(id: Long, mccCode: String?)

    @Query("UPDATE transactions SET splitParentId = :splitParentId WHERE id = :id")
    suspend fun updateSplitParentId(id: Long, splitParentId: Long?)

    @Query("UPDATE transactions SET splitParentId = :splitParentId, isExcludedFromAnalytics = :isExcluded WHERE id = :id")
    suspend fun updateSplitParentAndExcluded(id: Long, splitParentId: Long?, isExcluded: Boolean)

    @Query("UPDATE transactions SET splitParentId = NULL, isExcludedFromAnalytics = 0 WHERE splitParentId = :parentId")
    suspend fun clearSplitChildren(parentId: Long)

    @Query("SELECT * FROM transactions WHERE splitParentId = :parentId")
    suspend fun getSplitChildren(parentId: Long): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    /**
     * Nulls out verbose raw SMS/Push notification text on statement-verified transactions or
     * transactions older than [cutoffMillis] to keep SQLite database size compact.
     */
    @Query(
        "UPDATE transactions SET rawNotificationText = NULL " +
            "WHERE rawNotificationText IS NOT NULL AND (isVerifiedFromStatement = 1 OR timestamp < :cutoffMillis)"
    )
    suspend fun pruneStaleRawNotificationText(cutoffMillis: Long): Int

    /**
     * Caps unusually long raw notification payloads to [maxLength] characters while retaining
     * short-term parsing/reconciliation context.
     */
    @Query(
        "UPDATE transactions SET rawNotificationText = SUBSTR(rawNotificationText, 1, :maxLength) " +
            "WHERE rawNotificationText IS NOT NULL AND LENGTH(rawNotificationText) > :maxLength"
    )
    suspend fun truncateOversizedRawNotificationText(maxLength: Int = 256): Int
}
