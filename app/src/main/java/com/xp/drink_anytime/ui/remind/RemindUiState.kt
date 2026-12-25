package com.xp.drink_anytime.ui.remind

import androidx.compose.runtime.Immutable
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSlot
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.SprintPlan

@Immutable
data class RemindUiState(
    val reminderEnabled: Boolean = true,
    val mode: ReminderMode = ReminderMode.BIO,
    val startHour: Int = 8,
    val startMinute: Int = 0,
    val endHour: Int = 22,
    val endMinute: Int = 0,
    val intervalMinutes: Int = 60,
    val noonQuietEnabled: Boolean = true,
    val noonQuietStartMinutes: Int = 12 * 60 + 30,
    val noonQuietEndMinutes: Int = 14 * 60,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val soundType: ReminderSoundType = ReminderSoundType.DEFAULT,
    val customSoundUri: String = "",
    val soundDisplayLabel: String = ReminderSoundType.DEFAULT.label,
    val timelineSlots: List<ReminderSlot> = emptyList(),
    val nextTimeLabel: String = "14:30",
    val nextCountdownText: String = "提醒已开启",
    val sprintGoalMl: Int = 1000,
    val sprintDurationHours: Int = 3,
    val sprintPlan: SprintPlan = SprintPlan(1000, 3, 4, 250, 45),
    val sprintWindowNotice: String? = null,
    val sprintDeferredToNextWindow: Boolean = false,
    val preferredReminderMl: Int = 250,
    val defaultPreviewMl: Int = 250,
    val todayDrinkCount: Int = 0,
)
