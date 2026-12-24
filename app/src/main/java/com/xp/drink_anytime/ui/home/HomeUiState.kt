package com.xp.drink_anytime.ui.home

import androidx.compose.runtime.Immutable
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.ui.components.UndoToastData

@Immutable
data class DrinkBreakdown(
    val waterMl: Int = 0,
    val teaMl: Int = 0,
    val coffeeMl: Int = 0,
    val electrolyteMl: Int = 0,
)

@Immutable
data class HomeUiState(
    val isLoaded: Boolean = false,
    val dateHeader: String = "",
    val todayEffectiveMl: Int = 0,
    val dailyGoalMl: Int = 2000,
    val weightKg: Int = 60,
    val streakDays: Int = 0,
    val selectedDrink: DrinkType = DrinkType.WATER,
    val customVolumeMl: Int = 300,
    val quickCupVolumes: List<Int> = UserSettings.DEFAULT_QUICK_VOLUMES,
    val mascot: MascotConfig = MascotConfig(),
    val feedImpulseKey: Int = 0,
    val todayBreakdown: DrinkBreakdown = DrinkBreakdown(),
    val weekGoalDots: List<Boolean> = List(7) { false },
    val todayRecords: List<HydrationRecord> = emptyList(),
    val reminderEnabled: Boolean = true,
    val nextReminderTimeLabel: String = "14:30",
    val nextReminderCountdownValue: String = "--",
    val nextReminderCountdownUnit: String = "",
    val reminderSubSummary: String = "每 60 分 · 午休免打扰",
    val toastData: UndoToastData? = null,
)
