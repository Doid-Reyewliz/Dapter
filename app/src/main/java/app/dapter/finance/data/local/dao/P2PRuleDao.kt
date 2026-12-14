package app.dapter.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.dapter.finance.data.local.entity.P2PRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface P2PRuleDao {
    @Query("SELECT * FROM p2p_rules ORDER BY matchCount DESC, lastUsedTimestamp DESC")
    fun getAllRules(): Flow<List<P2PRuleEntity>>

    @Query("SELECT * FROM p2p_rules ORDER BY matchCount DESC, lastUsedTimestamp DESC")
    suspend fun getAllRulesSync(): List<P2PRuleEntity>

    @Query("SELECT * FROM p2p_rules WHERE LOWER(contactPattern) = LOWER(:contact) LIMIT 1")
    suspend fun findRuleByExactPattern(contact: String): P2PRuleEntity?

    @Query("SELECT * FROM p2p_rules WHERE id = :id LIMIT 1")
    suspend fun getRuleById(id: Long): P2PRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: P2PRuleEntity): Long

    @Update
    suspend fun updateRule(rule: P2PRuleEntity)

    @Query("UPDATE p2p_rules SET matchCount = matchCount + 1, lastUsedTimestamp = :timestamp WHERE id = :id")
    suspend fun incrementMatchCount(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM p2p_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM p2p_rules")
    suspend fun deleteAllRules()
}
