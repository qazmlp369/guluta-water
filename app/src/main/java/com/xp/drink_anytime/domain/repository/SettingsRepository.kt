package com.xp.drink_anytime.domain.repository

import com.xp.drink_anytime.domain.model.AppThemePalette
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun getSnapshot(): UserSettings
    suspend fun updateDailyGoal(goalMl: Int)
    suspend fun updateDailyGoalAndWeight(goalMl: Int, weightKg: Int)
    suspend fun updateWeightAndGoal(weightKg: Int)
    suspend fun updateThemePalette(palette: AppThemePalette)
    suspend fun updateSelectedDrink(drinkType: DrinkType)
    suspend fun updateSelectedVolume(volumeMl: Int)
    suspend fun updateCustomVolume(volumeMl: Int)
    suspend fun updateQuickCupVolume(index: Int, volumeMl: Int)
    suspend fun updateMascot(species: MascotSpecies, colorStyle: MascotColorStyle, nickname: String)
    suspend fun updateReminderEnabled(enabled: Boolean)
    suspend fun updateReminderMode(mode: ReminderMode)
    suspend fun updateWakeWindow(startHour: Int, endHour: Int, startMinute: Int = 0, endMinute: Int = 0)
    suspend fun updateIntervalMinutes(intervalMinutes: Int)
    suspend fun updateNoonQuiet(enabled: Boolean)
    suspend fun updateNoonQuietWindow(startMinutes: Int, endMinutes: Int)
    suspend fun updateSoundAndVibration(soundEnabled: Boolean, vibrationEnabled: Boolean)
    suspend fun updateCustomReminderSound(type: ReminderSoundType, uriOrPath: String, displayName: String)
    suspend fun updateSprintConfig(goalMl: Int, durationHours: Int, endTimeMillis: Long = 0L)
    suspend fun updateNextReminderTime(nextTimeMillis: Long)
}
