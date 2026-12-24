package com.xp.drink_anytime.ui.stats

import androidx.compose.runtime.Immutable
import com.xp.drink_anytime.domain.model.Achievement
import com.xp.drink_anytime.domain.model.DrinkType

enum class StatsRange(val label: String) {
    WEEK("周"),
    MONTH("月"),
    YEAR("年"),
}

@Immutable
data class DailyBarPoint(
    val fullLabel: String,
    val shortLabel: String,
    val effectiveMl: Int,
    val isCurrent: Boolean,
    val detailBadge: String = "",
)

@Immutable
data class DrinkRatioSlice(
    val drinkType: DrinkType,
    val percent: Int,
)

@Immutable
data class HeatmapDayCell(
    val dateLabel: String,
    val effectiveMl: Int,
    val ratio: Float,
    val isToday: Boolean = false,
)

@Immutable
data class YearlyMonthHeatCell(
    val monthNumber: Int,
    val monthLabel: String,
    val reachedDays: Int,
    val elapsedDays: Int,
    val totalLiters: Float,
    val avgRatio: Float,
    val isCurrentMonth: Boolean = false,
)

@Immutable
data class StatsUiState(
    val range: StatsRange = StatsRange.WEEK,
    val dailyGoalMl: Int = 2000,
    val bars: List<DailyBarPoint> = emptyList(),
    val averageMl: Int = 0,
    val totalLiters: Float = 0f,
    val growthPercent: Int = 0,
    val goalHitDays: Int = 0,
    val goalTotalDays: Int = 7,
    val goalHitRatePercent: Int = 0,
    val streakDays: Int = 0,
    val drinkDistribution: List<DrinkRatioSlice> = emptyList(),
    val heatmapCells: List<HeatmapDayCell> = emptyList(),
    val heatmapGoalReachedCount: Int = 0,
    val yearlyHeatCells: List<YearlyMonthHeatCell> = emptyList(),
    val yearlyTotalReachedDays: Int = 0,
    val currentYear: Int = 2026,
    val achievements: List<Achievement> = emptyList(),
    val unlockedCount: Int = 0,
)
