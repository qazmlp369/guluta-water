package com.xp.drink_anytime.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xp.drink_anytime.data.repository.HydrationRepositoryImpl
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.EvaluateAchievementsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class StatsViewModel @Inject constructor(
    hydrationRepository: HydrationRepository,
    settingsRepository: SettingsRepository,
    private val evaluateAchievementsUseCase: EvaluateAchievementsUseCase,
) : ViewModel() {

    private val selectedRange = MutableStateFlow(StatsRange.WEEK)
    private val foregroundTick = MutableStateFlow(0L)

    fun refreshOnForeground() {
        foregroundTick.value = System.currentTimeMillis()
    }

    val uiState: StateFlow<StatsUiState> = combine(
        hydrationRepository.observeAllRecords(),
        settingsRepository.settings,
        selectedRange,
        foregroundTick,
    ) { allRecords, settings, range, _ ->
        val goal = settings.dailyGoalMl.coerceAtLeast(1)
        // 直接复用内存中的 allRecords 计算全部指标，零重复数据库全表扫描！
        val metrics = HydrationRepositoryImpl.computeMetricsFrom(allRecords)
        val achievements = evaluateAchievementsUseCase(metrics)
        val dayBuckets = bucketByDay(allRecords)
        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val dayOfYearElapsed = nowCal.get(Calendar.DAY_OF_YEAR).coerceAtLeast(1)

        val bars = when (range) {
            StatsRange.WEEK -> buildLast7DaysBars(dayBuckets)
            StatsRange.MONTH -> buildLast7MonthBuckets(dayBuckets)
            StatsRange.YEAR -> buildYear12MonthBars(allRecords, goal, nowCal)
        }

        val (windowStart, prevStart, windowDays) = when (range) {
            StatsRange.WEEK -> Triple(startOfDaysAgo(6), startOfDaysAgo(13), 7)
            StatsRange.MONTH -> Triple(startOfDaysAgo(27), startOfDaysAgo(55), 28)
            StatsRange.YEAR -> Triple(startOfYear(currentYear), startOfYear(currentYear - 1), dayOfYearElapsed)
        }

        val windowRecords = allRecords.filter { it.timestamp >= windowStart }
        val prevRecords = allRecords.filter { it.timestamp in prevStart until windowStart }
        val totalMl = windowRecords.sumOf { it.effectiveAmountMl }
        val prevTotal = prevRecords.sumOf { it.effectiveAmountMl }
        val growth = if (prevTotal > 0) {
            (((totalMl - prevTotal) * 100f) / prevTotal).roundToInt().coerceIn(-99, 99)
        } else if (totalMl > 0) {
            100
        } else {
            0
        }

        val avgMl = totalMl / windowDays.coerceAtLeast(1)
        val todayIdx = localDayIndex(System.currentTimeMillis(), Calendar.getInstance())
        val hitDays = when (range) {
            StatsRange.WEEK -> (0..6).count { (dayBuckets[todayIdx - it] ?: 0) >= goal }
            StatsRange.MONTH -> (0..27).count { (dayBuckets[todayIdx - it] ?: 0) >= goal }
            StatsRange.YEAR -> (0 until dayOfYearElapsed).count { (dayBuckets[todayIdx - it] ?: 0) >= goal }
        }
        val hitRate = ((hitDays * 100f) / windowDays.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)

        val (heatmapCells, heatmapGoalCount) = build28DayHeatmap(dayBuckets, goal)
        val (yearlyHeatCells, yearlyReachedCount) = buildYearlyMonthHeatmap(allRecords, goal, nowCal)

        StatsUiState(
            range = range,
            dailyGoalMl = goal,
            bars = bars,
            averageMl = avgMl,
            totalLiters = totalMl / 1000f,
            growthPercent = growth,
            goalHitDays = hitDays,
            goalTotalDays = windowDays,
            goalHitRatePercent = hitRate,
            streakDays = metrics.currentStreakDays,
            drinkDistribution = buildDrinkDistribution(windowRecords),
            heatmapCells = heatmapCells,
            heatmapGoalReachedCount = heatmapGoalCount,
            yearlyHeatCells = yearlyHeatCells,
            yearlyTotalReachedDays = yearlyReachedCount,
            currentYear = currentYear,
            achievements = achievements,
            unlockedCount = achievements.count { it.isUnlocked },
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState(),
        )

    fun selectRange(range: StatsRange) {
        selectedRange.value = range
    }

    private fun buildLast7DaysBars(dayBuckets: Map<Long, Int>): List<DailyBarPoint> {
        val cnWeekdays = arrayOf("", "日", "一", "二", "三", "四", "五", "六")
        val todayIdx = localDayIndex(System.currentTimeMillis(), Calendar.getInstance())

        return (6 downTo 0).map { offset ->
            val targetCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = todayIdx - offset
            val dow = targetCal.get(Calendar.DAY_OF_WEEK)
            val isToday = offset == 0
            val full = if (isToday) "今日" else String.format(
                Locale.CHINA,
                "%d/%d 周%s",
                targetCal.get(Calendar.MONTH) + 1,
                targetCal.get(Calendar.DAY_OF_MONTH),
                cnWeekdays[dow],
            )
            val ml = dayBuckets[key] ?: 0
            DailyBarPoint(
                fullLabel = full,
                shortLabel = if (isToday) "今" else cnWeekdays[dow],
                effectiveMl = ml,
                isCurrent = isToday,
                detailBadge = "$full · $ml ml",
            )
        }
    }

    private fun buildLast7MonthBuckets(dayBuckets: Map<Long, Int>): List<DailyBarPoint> {
        val todayIdx = localDayIndex(System.currentTimeMillis(), Calendar.getInstance())
        return (6 downTo 0).map { b ->
            val endDay = todayIdx - b * 4L
            val startDay = endDay - 3L
            var sum = 0
            for (d in startDay..endDay) sum += dayBuckets[d] ?: 0
            val avg = sum / 4
            val idx = 7 - b
            val full = if (b == 0) "近4日日均" else "第${idx}段日均"
            DailyBarPoint(
                fullLabel = full,
                shortLabel = if (b == 0) "今" else "P$idx",
                effectiveMl = avg,
                isCurrent = b == 0,
                detailBadge = "$full · $avg ml",
            )
        }
    }

    private fun buildYear12MonthBars(
        allRecords: List<HydrationRecord>,
        goalMl: Int,
        nowCal: Calendar,
    ): List<DailyBarPoint> {
        val year = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH) // 0..11
        val curDom = nowCal.get(Calendar.DAY_OF_MONTH)
        val cal = Calendar.getInstance()

        // 按 (month, dayOfMonth) 聚合当年饮水量
        val monthTotals = IntArray(12)
        val monthDayMaps = Array(12) { mutableMapOf<Int, Int>() }
        for (rec in allRecords) {
            cal.timeInMillis = rec.timestamp
            if (cal.get(Calendar.YEAR) == year) {
                val m = cal.get(Calendar.MONTH)
                val d = cal.get(Calendar.DAY_OF_MONTH)
                monthTotals[m] += rec.effectiveAmountMl
                monthDayMaps[m][d] = (monthDayMaps[m][d] ?: 0) + rec.effectiveAmountMl
            }
        }

        return (0..11).map { m ->
            val daysInMonth = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, m)
                set(Calendar.DAY_OF_MONTH, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
            val elapsed = when {
                m < curMonth -> daysInMonth
                m == curMonth -> curDom.coerceAtLeast(1)
                else -> 0
            }
            val totalMl = monthTotals[m]
            val avgDailyMl = if (elapsed > 0) totalMl / elapsed else 0
            val reached = monthDayMaps[m].values.count { it >= goalMl }
            val monthNum = m + 1
            DailyBarPoint(
                fullLabel = "${monthNum}月",
                shortLabel = "${monthNum}月",
                effectiveMl = avgDailyMl,
                isCurrent = m == curMonth,
                detailBadge = String.format(
                    Locale.US,
                    "%d月 · 共 %.1fL（达标%d天）",
                    monthNum,
                    totalMl / 1000f,
                    reached,
                ),
            )
        }
    }

    private fun build28DayHeatmap(
        dayBuckets: Map<Long, Int>,
        goalMl: Int,
    ): Pair<List<HeatmapDayCell>, Int> {
        val todayIdx = localDayIndex(System.currentTimeMillis(), Calendar.getInstance())
        var reached = 0
        val cells = (27 downTo 0).map { offset ->
            val targetCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val ml = dayBuckets[todayIdx - offset] ?: 0
            if (ml >= goalMl) reached++
            val label = String.format(
                Locale.US,
                "%d/%d",
                targetCal.get(Calendar.MONTH) + 1,
                targetCal.get(Calendar.DAY_OF_MONTH),
            )
            HeatmapDayCell(
                dateLabel = if (offset == 0) "今日" else label,
                effectiveMl = ml,
                ratio = (ml.toFloat() / goalMl).coerceIn(0f, 1.8f),
                isToday = offset == 0,
            )
        }
        return cells to reached
    }

    private fun buildYearlyMonthHeatmap(
        allRecords: List<HydrationRecord>,
        goalMl: Int,
        nowCal: Calendar,
    ): Pair<List<YearlyMonthHeatCell>, Int> {
        val year = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH)
        val curDom = nowCal.get(Calendar.DAY_OF_MONTH)
        val cal = Calendar.getInstance()

        val monthTotals = IntArray(12)
        val monthDayMaps = Array(12) { mutableMapOf<Int, Int>() }
        for (rec in allRecords) {
            cal.timeInMillis = rec.timestamp
            if (cal.get(Calendar.YEAR) == year) {
                val m = cal.get(Calendar.MONTH)
                val d = cal.get(Calendar.DAY_OF_MONTH)
                monthTotals[m] += rec.effectiveAmountMl
                monthDayMaps[m][d] = (monthDayMaps[m][d] ?: 0) + rec.effectiveAmountMl
            }
        }

        var totalReached = 0
        val cells = (0..11).map { m ->
            val daysInMonth = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, m)
                set(Calendar.DAY_OF_MONTH, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
            val elapsed = when {
                m < curMonth -> daysInMonth
                m == curMonth -> curDom.coerceAtLeast(1)
                else -> 0
            }
            val reached = monthDayMaps[m].values.count { it >= goalMl }
            totalReached += reached
            val avgMl = if (elapsed > 0) monthTotals[m].toFloat() / elapsed else 0f
            YearlyMonthHeatCell(
                monthNumber = m + 1,
                monthLabel = "${m + 1}月",
                reachedDays = reached,
                elapsedDays = elapsed,
                totalLiters = monthTotals[m] / 1000f,
                avgRatio = (avgMl / goalMl).coerceIn(0f, 1.8f),
                isCurrentMonth = m == curMonth,
            )
        }
        return cells to totalReached
    }

    private fun buildDrinkDistribution(records: List<HydrationRecord>): List<DrinkRatioSlice> {
        val total = records.sumOf { it.effectiveAmountMl }
        if (total <= 0) return listOf(DrinkRatioSlice(DrinkType.WATER, 100))
        val waterSum = records
            .filter { it.drinkType == DrinkType.WATER || it.drinkType == DrinkType.SPARKLING }
            .sumOf { it.effectiveAmountMl }
        val teaSum = records.filter { it.drinkType == DrinkType.TEA }.sumOf { it.effectiveAmountMl }
        val coffeeSum = records.filter { it.drinkType == DrinkType.COFFEE }.sumOf { it.effectiveAmountMl }
        val elecSum = records.filter { it.drinkType == DrinkType.ELECTROLYTE }.sumOf { it.effectiveAmountMl }

        return listOf(
            DrinkType.WATER to waterSum,
            DrinkType.TEA to teaSum,
            DrinkType.COFFEE to coffeeSum,
            DrinkType.ELECTROLYTE to elecSum,
        ).mapNotNull { (type, sum) ->
            val pct = ((sum * 100f) / total).roundToInt()
            if (pct > 0) DrinkRatioSlice(type, pct) else null
        }.ifEmpty { listOf(DrinkRatioSlice(DrinkType.WATER, 100)) }
    }

    private fun bucketByDay(records: List<HydrationRecord>): Map<Long, Int> {
        val cal = Calendar.getInstance()
        val buckets = mutableMapOf<Long, Int>()
        for (rec in records) {
            val key = localDayIndex(rec.timestamp, cal)
            buckets[key] = (buckets[key] ?: 0) + rec.effectiveAmountMl
        }
        return buckets
    }

    private fun startOfDaysAgo(daysAgo: Int): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun startOfYear(year: Int): Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, Calendar.JANUARY)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun localDayIndex(timestampMillis: Long, cal: Calendar): Long =
        HydrationRepositoryImpl.localEpochDay(timestampMillis, cal)
}
