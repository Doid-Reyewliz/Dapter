package app.dapter.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomParserRuleDao {
    @Query("SELECT * FROM custom_parser_rules ORDER BY priority DESC, id ASC")
    fun getAllRules(): Flow<List<CustomParserRuleEntity>>

    @Query("SELECT * FROM custom_parser_rules ORDER BY priority DESC, id ASC")
    suspend fun getAllRulesSync(): List<CustomParserRuleEntity>

    @Query("SELECT * FROM custom_parser_rules WHERE isEnabled = 1 ORDER BY priority DESC, id ASC")
    fun getActiveRules(): Flow<List<CustomParserRuleEntity>>

    @Query("SELECT * FROM custom_parser_rules WHERE isEnabled = 1 ORDER BY priority DESC, id ASC")
    suspend fun getActiveRulesSync(): List<CustomParserRuleEntity>

    @Query("SELECT * FROM custom_parser_rules WHERE id = :id LIMIT 1")
    suspend fun getRuleById(id: Long): CustomParserRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: CustomParserRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<CustomParserRuleEntity>): List<Long>

    @Update
    suspend fun updateRule(rule: CustomParserRuleEntity)

    @Query("DELETE FROM custom_parser_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM custom_parser_rules")
    suspend fun deleteAllRules()

    @Query("UPDATE custom_parser_rules SET matchCount = matchCount + 1 WHERE id = :id")
    suspend fun incrementMatchCount(id: Long)
}
