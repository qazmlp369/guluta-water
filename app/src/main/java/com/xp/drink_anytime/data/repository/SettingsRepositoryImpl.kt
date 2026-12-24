package com.xp.drink_anytime.data.repository

import com.xp.drink_anytime.data.local.UserSettingsDataStore
import com.xp.drink_anytime.domain.model.AppThemePalette
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: UserSettingsDataStore,
) : SettingsRepository {

    override val settings: Flow<UserSettings> = dataStore.settingsFlow

    override suspend fun getSnapshot(): UserSettings = dataStore.getSnapshot()

    override suspend fun updateDailyGoal(goalMl: Int) = dataStore.updateDailyGoal(goalMl)

    override suspend fun updateDailyGoalAndWeight(goalMl: Int, weightKg: Int) =
        dataStore.updateDailyGoalAndWeight(goalMl, weightKg)

    override suspend fun updateWeightAndGoal(weightKg: Int) = dataStore.updateWeightAndGoal(weightKg)

    override suspend fun updateThemePalette(palette: AppThemePalette) = dataStore.updateThemePalette(palette)

    override suspend fun updateSelectedDrink(drinkType: DrinkType) = dataStore.updateSelectedDrink(drinkType)

    override suspend fun updateSelectedVolume(volumeMl: Int) = dataStore.updateSelectedVolume(volumeMl)

    override suspend fun updateCustomVolume(volumeMl: Int) = dataStore.updateCustomVolume(volumeMl)

    override suspend fun updateQuickCupVolume(index: Int, volumeMl: Int) =
        dataStore.updateQuickCupVolume(index, volumeMl)

    override suspend fun updateMascot(species: MascotSpecies, colorStyle: MascotColorStyle, nickname: String) =
        dataStore.updateMascot(species, colorStyle, nickname)

    override suspend fun updateReminderEnabled(enabled: Boolean) = dataStore.updateReminderEnabled(enabled)

    override suspend fun updateReminderMode(mode: ReminderMode) = dataStore.updateReminderMode(mode)

    override suspend fun updateWakeWindow(startHour: Int, endHour: Int, startMinute: Int, endMinute: Int) =
        dataStore.updateWakeWindow(startHour, endHour, startMinute, endMinute)

    override suspend fun updateIntervalMinutes(intervalMinutes: Int) = dataStore.updateIntervalMinutes(intervalMinutes)

    override suspend fun updateNoonQuiet(enabled: Boolean) = dataStore.updateNoonQuiet(enabled)

    override suspend fun updateNoonQuietWindow(startMinutes: Int, endMinutes: Int) =
        dataStore.updateNoonQuietWindow(startMinutes, endMinutes)

    override suspend fun updateSoundAndVibration(soundEnabled: Boolean, vibrationEnabled: Boolean) =
        dataStore.updateSoundAndVibration(soundEnabled, vibrationEnabled)

    override suspend fun updateCustomReminderSound(
        type: ReminderSoundType,
        uriOrPath: String,
        displayName: String,
    ) = dataStore.updateCustomReminderSound(type, uriOrPath, displayName)

    override suspend fun updateSprintConfig(goalMl: Int, durationHours: Int, endTimeMillis: Long) =
        dataStore.updateSprintConfig(goalMl, durationHours, endTimeMillis)

    override suspend fun updateNextReminderTime(nextTimeMillis: Long) = dataStore.updateNextReminderTime(nextTimeMillis)
}
