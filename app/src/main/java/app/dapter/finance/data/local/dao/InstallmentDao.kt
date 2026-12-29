package app.dapter.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.dapter.finance.data.local.entity.InstallmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstallmentDao {
    @Query("SELECT * FROM installments ORDER BY isClosed ASC, nextDueDateMillis ASC")
    fun getAllInstallments(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments ORDER BY isClosed ASC, nextDueDateMillis ASC")
    suspend fun getAllInstallmentsSync(): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE isClosed = 0 ORDER BY nextDueDateMillis ASC")
    suspend fun getActiveInstallmentsSync(): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): InstallmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallment(entity: InstallmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(entities: List<InstallmentEntity>)

    @Update
    suspend fun updateInstallment(entity: InstallmentEntity)

    @Query("DELETE FROM installments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM installments")
    suspend fun deleteAll()
}
