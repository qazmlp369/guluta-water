package com.xp.drink_anytime.domain.model

enum class ReminderSlotStatus {
    DONE,
    MISSED,
    NEXT,
    QUIET,
    UPCOMING,
}

data class ReminderSlot(
    val minuteOfDay: Int,
    val label: String,
    val status: ReminderSlotStatus,
    val subText: String? = null,
)

data class SprintPlan(
    val totalMl: Int,
    val durationHours: Int,
    val reminderCount: Int,
    val doseMl: Int,
    val intervalMinutes: Int,
)
