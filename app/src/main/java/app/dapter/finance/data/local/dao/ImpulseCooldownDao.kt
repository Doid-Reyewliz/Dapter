package app.dapter.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ImpulseCooldownDao {
    @Query("SELECT * FROM impulse_cooldowns ORDER BY createdAt DESC")
    fun getAllCooldowns(): Flow<List<ImpulseCooldownEntity>>

    @Query("SELECT * FROM impulse_cooldowns WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun getPendingCooldowns(): Flow<List<ImpulseCooldownEntity>>

    @Query("SELECT * FROM impulse_cooldowns ORDER BY createdAt DESC")
    suspend fun getAllCooldownsSync(): List<ImpulseCooldownEntity>

    @Query("SELECT * FROM impulse_cooldowns WHERE id = :id LIMIT 1")
    suspend fun getCooldownById(id: Long): ImpulseCooldownEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCooldown(item: ImpulseCooldownEntity): Long

    @Update
    suspend fun updateCooldown(item: ImpulseCooldownEntity)

    @Query("UPDATE impulse_cooldowns SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM impulse_cooldowns WHERE id = :id")
    suspend fun deleteCooldownById(id: Long)

    @Query("DELETE FROM impulse_cooldowns")
    suspend fun deleteAllCooldowns()
}
