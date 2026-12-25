package com.xp.drink_anytime.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xp.drink_anytime.domain.model.AppThemePalette
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.clearWaterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clearwater_settings_v2"
)

@Singleton
class UserSettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private object Keys {
        val DAILY_GOAL_ML = intPreferencesKey("daily_goal_ml")
        val WEIGHT_KG = intPreferencesKey("weight_kg")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val SELECTED_DRINK = stringPreferencesKey("selected_drink")
        val SELECTED_VOLUME = intPreferencesKey("selected_volume")
        val CUSTOM_VOLUME = intPreferencesKey("custom_volume")
        val QUICK_VOLUMES_CSV = stringPreferencesKey("quick_volumes_csv")
        val MASCOT_SPECIES = stringPreferencesKey("mascot_species")
        val MASCOT_COLOR = stringPreferencesKey("mascot_color")
        val MASCOT_NICKNAME = stringPreferencesKey("mascot_nickname")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_MODE = stringPreferencesKey("reminder_mode")
        val START_HOUR = intPreferencesKey("start_hour")
        val START_MINUTE = intPreferencesKey("start_minute")
        val END_HOUR = intPreferencesKey("end_hour")
        val END_MINUTE = intPreferencesKey("end_minute")
        val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
        val NOON_QUIET = booleanPreferencesKey("noon_quiet")
        val NOON_START_MIN = intPreferencesKey("noon_start_min")
        val NOON_END_MIN = intPreferencesKey("noon_end_min")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val REMINDER_SOUND_TYPE = stringPreferencesKey("reminder_sound_type")
        val CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        val CUSTOM_SOUND_NAME = stringPreferencesKey("custom_sound_name")
        val SPRINT_GOAL_ML = intPreferencesKey("sprint_goal_ml")
        val SPRINT_DURATION_HOURS = intPreferencesKey("sprint_duration_hours")
        val SPRINT_END_MILLIS = longPreferencesKey("sprint_end_millis")
        val NEXT_REMINDER_MILLIS = longPreferencesKey("next_reminder_millis")
        val LAST_DISMISSED_ANNOUNCEMENT_ID = longPreferencesKey("last_dismissed_announcement_id")
        val IGNORED_UPDATE_VERSION_CODE = intPreferencesKey("ignored_update_version_code")
        val LAST_HEARTBEAT_DATE = stringPreferencesKey("last_heartbeat_date")
        val ANONYMOUS_DEVICE_ID = stringPreferencesKey("anonymous_device_id")
    }

    val settingsFlow: Flow<UserSettings> = context.clearWaterDataStore.data.map { prefs ->
        val customVol = prefs[Keys.CUSTOM_VOLUME] ?: 300
        val parsedQuick = parseQuickVolumes(prefs[Keys.QUICK_VOLUMES_CSV], customVol)
        UserSettings(
            dailyGoalMl = prefs[Keys.DAILY_GOAL_ML] ?: 2000,
            weightKg = prefs[Keys.WEIGHT_KG] ?: 60,
            themePalette = AppThemePalette.fromId(prefs[Keys.THEME_PALETTE]),
            selectedDrink = DrinkType.fromId(prefs[Keys.SELECTED_DRINK]),
            selectedVolumeMl = prefs[Keys.SELECTED_VOLUME] ?: 250,
            customVolumeMl = parsedQuick[3],
            quickCupVolumes = parsedQuick,
            mascot = MascotConfig(
                species = MascotSpecies.fromId(prefs[Keys.MASCOT_SPECIES]),
                colorStyle = MascotColorStyle.fromId(prefs[Keys.MASCOT_COLOR]),
                nickname = prefs[Keys.MASCOT_NICKNAME] ?: "",
            ),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: true,
            reminderMode = ReminderMode.fromId(prefs[Keys.REMINDER_MODE]),
            startHour = prefs[Keys.START_HOUR] ?: 8,
            startMinute = prefs[Keys.START_MINUTE] ?: 0,
            endHour = prefs[Keys.END_HOUR] ?: 22,
            endMinute = prefs[Keys.END_MINUTE] ?: 0,
            intervalMinutes = prefs[Keys.INTERVAL_MINUTES] ?: 60,
            noonQuietEnabled = prefs[Keys.NOON_QUIET] ?: true,
            noonQuietStartMinutes = prefs[Keys.NOON_START_MIN] ?: (12 * 60 + 30),
            noonQuietEndMinutes = prefs[Keys.NOON_END_MIN] ?: (14 * 60),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            reminderSoundType = ReminderSoundType.fromId(prefs[Keys.REMINDER_SOUND_TYPE]),
            customSoundUri = prefs[Keys.CUSTOM_SOUND_URI].orEmpty(),
            customSoundName = prefs[Keys.CUSTOM_SOUND_NAME].orEmpty(),
            sprintGoalMl = prefs[Keys.SPRINT_GOAL_ML] ?: 1000,
            sprintDurationHours = prefs[Keys.SPRINT_DURATION_HOURS] ?: 3,
            sprintEndTimeMillis = prefs[Keys.SPRINT_END_MILLIS] ?: 0L,
            nextReminderTimeMillis = prefs[Keys.NEXT_REMINDER_MILLIS] ?: 0L,
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun updateDailyGoal(goalMl: Int) {
        context.clearWaterDataStore.edit { it[Keys.DAILY_GOAL_ML] = goalMl.coerceIn(500, 6000) }
    }

    suspend fun updateDailyGoalAndWeight(goalMl: Int, weightKg: Int) {
        context.clearWaterDataStore.edit {
            it[Keys.WEIGHT_KG] = weightKg.coerceIn(30, 220)
            it[Keys.DAILY_GOAL_ML] = goalMl.coerceIn(500, 6000)
        }
    }

    suspend fun updateWeightAndGoal(weightKg: Int) {
        val safeWeight = weightKg.coerceIn(30, 220)
        val recommendedGoal = ((safeWeight * 33) / 50) * 50
        context.clearWaterDataStore.edit {
            it[Keys.WEIGHT_KG] = safeWeight
            it[Keys.DAILY_GOAL_ML] = recommendedGoal.coerceIn(1000, 6000)
        }
    }

    suspend fun updateThemePalette(palette: AppThemePalette) {
        context.clearWaterDataStore.edit { it[Keys.THEME_PALETTE] = palette.id }
    }

    suspend fun updateSelectedDrink(drinkType: DrinkType) {
        context.clearWaterDataStore.edit { it[Keys.SELECTED_DRINK] = drinkType.id }
    }

    suspend fun updateSelectedVolume(volumeMl: Int) {
        context.clearWaterDataStore.edit { it[Keys.SELECTED_VOLUME] = volumeMl.coerceIn(10, 1000) }
    }

    suspend fun updateCustomVolume(volumeMl: Int) {
        updateQuickCupVolume(index = 3, volumeMl = volumeMl)
    }

    suspend fun updateQuickCupVolume(index: Int, volumeMl: Int) {
        val safeVol = volumeMl.coerceIn(10, 1000)
        val safeIdx = index.coerceIn(0, 3)
        context.clearWaterDataStore.edit { prefs ->
            val current = parseQuickVolumes(prefs[Keys.QUICK_VOLUMES_CSV], prefs[Keys.CUSTOM_VOLUME] ?: 300).toMutableList()
            current[safeIdx] = safeVol
            prefs[Keys.QUICK_VOLUMES_CSV] = current.joinToString(",")
            if (safeIdx == 3) {
                prefs[Keys.CUSTOM_VOLUME] = safeVol
            }
        }
    }

    suspend fun updateMascot(species: MascotSpecies, colorStyle: MascotColorStyle, nickname: String) {
        context.clearWaterDataStore.edit {
            it[Keys.MASCOT_SPECIES] = species.id
            it[Keys.MASCOT_COLOR] = colorStyle.id
            it[Keys.MASCOT_NICKNAME] = nickname.trim().take(10)
        }
    }

    private fun parseQuickVolumes(csv: String?, fallbackMyCup: Int): List<Int> {
        val parts = csv?.split(",")?.mapNotNull { it.trim().toIntOrNull()?.coerceIn(10, 1000) }
        if (parts != null && parts.size == 4) return parts
        return listOf(150, 250, 400, fallbackMyCup.coerceIn(10, 1000))
    }

    suspend fun updateReminderEnabled(enabled: Boolean) {
        context.clearWaterDataStore.edit { it[Keys.REMINDER_ENABLED] = enabled }
    }

    suspend fun updateReminderMode(mode: ReminderMode) {
        context.clearWaterDataStore.edit { it[Keys.REMINDER_MODE] = mode.id }
    }

    suspend fun updateWakeWindow(startHour: Int, endHour: Int, startMinute: Int = 0, endMinute: Int = 0) {
        val safeStartTotal = (startHour * 60 + startMinute).coerceIn(0, 22 * 60)
        val safeEndTotal = (endHour * 60 + endMinute).coerceIn(safeStartTotal + 60, 23 * 60 + 55)
        context.clearWaterDataStore.edit {
            it[Keys.START_HOUR] = safeStartTotal / 60
            it[Keys.START_MINUTE] = safeStartTotal % 60
            it[Keys.END_HOUR] = safeEndTotal / 60
            it[Keys.END_MINUTE] = safeEndTotal % 60
        }
    }

    suspend fun updateIntervalMinutes(minutes: Int) {
        context.clearWaterDataStore.edit { it[Keys.INTERVAL_MINUTES] = minutes.coerceIn(10, 240) }
    }

    suspend fun updateNoonQuiet(enabled: Boolean) {
        context.clearWaterDataStore.edit { it[Keys.NOON_QUIET] = enabled }
    }

    suspend fun updateNoonQuietWindow(startMinutes: Int, endMinutes: Int) {
        val safeStart = startMinutes.coerceIn(10 * 60, 16 * 60)
        val safeEnd = endMinutes.coerceIn(safeStart + 30, 18 * 60)
        context.clearWaterDataStore.edit {
            it[Keys.NOON_START_MIN] = safeStart
            it[Keys.NOON_END_MIN] = safeEnd
        }
    }

    suspend fun updateSoundAndVibration(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        context.clearWaterDataStore.edit {
            it[Keys.SOUND_ENABLED] = soundEnabled
            it[Keys.VIBRATION_ENABLED] = vibrationEnabled
        }
    }

    suspend fun updateCustomReminderSound(
        type: ReminderSoundType,
        uriOrPath: String,
        displayName: String,
    ) {
        context.clearWaterDataStore.edit {
            it[Keys.REMINDER_SOUND_TYPE] = type.id
            it[Keys.CUSTOM_SOUND_URI] = uriOrPath
            it[Keys.CUSTOM_SOUND_NAME] = displayName.trim().take(40)
            it[Keys.SOUND_ENABLED] = true
        }
    }

    suspend fun updateSprintConfig(goalMl: Int, durationHours: Int, endTimeMillis: Long) {
        context.clearWaterDataStore.edit {
            it[Keys.SPRINT_GOAL_ML] = goalMl.coerceIn(300, 4000)
            it[Keys.SPRINT_DURATION_HOURS] = durationHours.coerceIn(1, 12)
            it[Keys.SPRINT_END_MILLIS] = endTimeMillis
        }
    }

    suspend fun updateNextReminderTime(nextTimeMillis: Long) {
        context.clearWaterDataStore.edit { it[Keys.NEXT_REMINDER_MILLIS] = nextTimeMillis }
    }

    suspend fun getLastDismissedAnnouncementId(): Long =
        context.clearWaterDataStore.data.first()[Keys.LAST_DISMISSED_ANNOUNCEMENT_ID] ?: 0L

    suspend fun markAnnouncementDismissed(id: Long) {
        context.clearWaterDataStore.edit { prefs ->
            val current = prefs[Keys.LAST_DISMISSED_ANNOUNCEMENT_ID] ?: 0L
            if (id > current) {
                prefs[Keys.LAST_DISMISSED_ANNOUNCEMENT_ID] = id
            }
        }
    }

    suspend fun getIgnoredUpdateVersionCode(): Int =
        context.clearWaterDataStore.data.first()[Keys.IGNORED_UPDATE_VERSION_CODE] ?: 0

    suspend fun markUpdateVersionIgnored(versionCode: Int) {
        context.clearWaterDataStore.edit { prefs ->
            val current = prefs[Keys.IGNORED_UPDATE_VERSION_CODE] ?: 0
            if (versionCode > current) {
                prefs[Keys.IGNORED_UPDATE_VERSION_CODE] = versionCode
            }
        }
    }

    suspend fun getLastHeartbeatDate(): String =
        context.clearWaterDataStore.data.first()[Keys.LAST_HEARTBEAT_DATE].orEmpty()

    suspend fun setLastHeartbeatDate(date: String) {
        context.clearWaterDataStore.edit { it[Keys.LAST_HEARTBEAT_DATE] = date }
    }

    suspend fun getOrCreateAnonymousDeviceId(): String {
        val existing = context.clearWaterDataStore.data.first()[Keys.ANONYMOUS_DEVICE_ID].orEmpty()
        if (existing.length >= 8) return existing
        val generated = UUID.randomUUID().toString()
        context.clearWaterDataStore.edit { prefs ->
            if (prefs[Keys.ANONYMOUS_DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.ANONYMOUS_DEVICE_ID] = generated
            }
        }
        return context.clearWaterDataStore.data.first()[Keys.ANONYMOUS_DEVICE_ID].orEmpty().ifBlank { generated }
    }
}
