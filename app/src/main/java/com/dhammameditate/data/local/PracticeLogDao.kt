package com.dhammameditate.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeLogDao {
    @Query("SELECT * FROM practice_log ORDER BY completed_at_epoch_ms DESC")
    fun observeAll(): Flow<List<PracticeLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PracticeLogEntity)

    @Query("DELETE FROM practice_log WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM practice_log")
    suspend fun deleteAll()
}
