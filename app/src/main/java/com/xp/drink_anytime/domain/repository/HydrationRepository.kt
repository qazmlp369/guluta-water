package com.xp.drink_anytime.domain.repository

import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationMetrics
import com.xp.drink_anytime.domain.model.HydrationRecord
import kotlinx.coroutines.flow.Flow

interface HydrationRepository {
    fun observeRecordsSince(startMillis: Long): Flow<List<HydrationRecord>>
    fun observeAllRecords(): Flow<List<HydrationRecord>>
    suspend fun addRecord(rawAmountMl: Int, drinkType: DrinkType, timestamp: Long = System.currentTimeMillis()): HydrationRecord
    suspend fun deleteRecordById(id: Long)
    suspend fun getLatestRecord(): HydrationRecord?
    suspend fun computeMetrics(): HydrationMetrics
    suspend fun computeCurrentStreakDays(): Int
}
