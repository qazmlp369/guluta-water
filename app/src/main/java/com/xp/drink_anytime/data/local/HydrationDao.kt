package com.xp.drink_anytime.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HydrationDao {

    @Insert
    suspend fun insert(entity: HydrationRecordEntity): Long

    @Query("DELETE FROM hydration_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM hydration_records WHERE timestamp >= :startMillis ORDER BY timestamp DESC")
    fun observeRecordsSince(startMillis: Long): Flow<List<HydrationRecordEntity>>

    @Query("SELECT * FROM hydration_records ORDER BY timestamp DESC")
    fun observeAllRecords(): Flow<List<HydrationRecordEntity>>

    @Query("SELECT * FROM hydration_records ORDER BY timestamp DESC")
    suspend fun getAllRecordsSnapshot(): List<HydrationRecordEntity>

    @Query("SELECT timestamp FROM hydration_records ORDER BY timestamp DESC")
    suspend fun getAllRecordTimestamps(): List<Long>

    @Query("SELECT * FROM hydration_records ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestRecord(): HydrationRecordEntity?
}
