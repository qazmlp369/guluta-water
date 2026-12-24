package com.xp.drink_anytime.data.repository

import com.xp.drink_anytime.data.local.HydrationDao
import com.xp.drink_anytime.data.local.HydrationRecordEntity
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationMetrics
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.repository.HydrationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HydrationRepositoryImpl @Inject constructor(
    private val dao: HydrationDao,
) : HydrationRepository {

    override fun observeRecordsSince(startMillis: Long): Flow<List<HydrationRecord>> =
        dao.observeRecordsSince(startMillis).map { list -> list.map { it.toDomain() } }

    override fun observeAllRecords(): Flow<List<HydrationRecord>> =
        dao.observeAllRecords().map { list -> list.map { it.toDomain() } }

    override suspend fun addRecord(
        rawAmountMl: Int,
        drinkType: DrinkType,
        timestamp: Long,
    ): HydrationRecord {
        val effective = drinkType.toEffectiveMl(rawAmountMl)
        val entity = HydrationRecordEntity(
            amountMl = rawAmountMl,
            timestamp = timestamp,
            drinkType = drinkType.id,
            effectiveAmountMl = effective,
        )
        val newId = dao.insert(entity)
        return entity.copy(id = newId).toDomain()
    }

    override suspend fun deleteRecordById(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun getLatestRecord(): HydrationRecord? =
        dao.getLatestRecord()?.toDomain()

    override suspend fun computeMetrics(): HydrationMetrics = withContext(Dispatchers.IO) {
        val all = dao.getAllRecordsSnapshot().map { it.toDomain() }
        computeMetricsFrom(all)
    }

    /** 首页冷启动极轻打卡连胜统计：仅投影单列 timestamp（8B/行），零 Entity 实体反序列化开销。 */
    override suspend fun computeCurrentStreakDays(): Int = withContext(Dispatchers.IO) {
        val timestamps = dao.getAllRecordTimestamps()
        if (timestamps.isEmpty()) return@withContext 0
        val cal = Calendar.getInstance()
        val activeDays = HashSet<Long>(32)
        for (ts in timestamps) {
            activeDays.add(dayEpochKey(ts, cal))
        }
        val todayKey = dayEpochKey(System.currentTimeMillis(), cal)
        var streak = 0
        var cursor = if (activeDays.contains(todayKey)) todayKey else todayKey - 1L
        while (activeDays.contains(cursor)) {
            streak++
            cursor--
        }
        streak
    }

    companion object {
        fun computeMetricsFrom(all: List<HydrationRecord>): HydrationMetrics {
            if (all.isEmpty()) return HydrationMetrics()

            val dayTotals = mutableMapOf<Long, Int>()
            val morningDayKeys = mutableSetOf<Long>()
            val nightDayKeys = mutableSetOf<Long>()
            val morningRecent7Keys = mutableSetOf<Long>()
            val nightRecent7Keys = mutableSetOf<Long>()
            val usedDrinks = mutableSetOf<DrinkType>()

            val cal = Calendar.getInstance()
            val todayKey = dayEpochKey(System.currentTimeMillis(), cal)
            val recent7StartKey = todayKey - 6L

            for (r in all) {
                usedDrinks.add(r.drinkType)
                cal.timeInMillis = r.timestamp
                val key = dayEpochKey(r.timestamp, cal)
                dayTotals[key] = (dayTotals[key] ?: 0) + r.effectiveAmountMl

                val hour = cal.get(Calendar.HOUR_OF_DAY)
                if (hour in 5..9) {
                    morningDayKeys.add(key)
                    if (key >= recent7StartKey) morningRecent7Keys.add(key)
                }
                if (hour in 20..23) {
                    nightDayKeys.add(key)
                    if (key >= recent7StartKey) nightRecent7Keys.add(key)
                }
            }

            var streak = 0
            var cursor = if (dayTotals.containsKey(todayKey)) todayKey else todayKey - 1L
            while (dayTotals.containsKey(cursor)) {
                streak++
                cursor--
            }

            return HydrationMetrics(
                currentStreakDays = streak,
                maxDailyEffectiveMl = dayTotals.values.maxOrNull() ?: 0,
                distinctActiveDays = dayTotals.size,
                morningDays = morningDayKeys.size,
                morningRecent7Days = morningRecent7Keys.size,
                nightDays = nightDayKeys.size,
                nightRecent7Days = nightRecent7Keys.size,
                totalRecords = all.size,
                distinctDrinkTypesUsed = usedDrinks.size,
            )
        }

        fun localEpochDay(timestampMillis: Long, reusableCal: Calendar = Calendar.getInstance()): Long {
            reusableCal.timeInMillis = timestampMillis
            val offset = reusableCal.timeZone.getOffset(timestampMillis)
            return Math.floorDiv(timestampMillis + offset, 86_400_000L)
        }

        private fun dayEpochKey(timestampMillis: Long, reusableCal: Calendar): Long =
            localEpochDay(timestampMillis, reusableCal)
    }
}
