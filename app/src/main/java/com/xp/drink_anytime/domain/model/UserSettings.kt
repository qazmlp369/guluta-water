package com.xp.drink_anytime.domain.model

enum class ReminderMode(val id: String) {
    BIO("bio"),
    SPRINT("sprint");

    companion object {
        fun fromId(id: String?): ReminderMode =
            entries.firstOrNull { it.id == id } ?: BIO
    }
}

/** 提醒提示音来源：系统默认 / 系统铃声库 / 导入本地音频 / 现场录制语音。 */
enum class ReminderSoundType(val id: String, val label: String) {
    DEFAULT("default", "默认清脆提示音"),
    SYSTEM_RINGTONE("system", "系统铃声"),
    LOCAL_AUDIO("audio", "本地音频"),
    VOICE_RECORD("voice", "专属录音");

    companion object {
        fun fromId(id: String?): ReminderSoundType =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class UserSettings(
    val dailyGoalMl: Int = 2000,
    val weightKg: Int = 60,
    val themePalette: AppThemePalette = AppThemePalette.NATURAL_EDITORIAL,
    val selectedDrink: DrinkType = DrinkType.WATER,
    val selectedVolumeMl: Int = 250,
    val customVolumeMl: Int = 300,
    val quickCupVolumes: List<Int> = DEFAULT_QUICK_VOLUMES,
    val mascot: MascotConfig = MascotConfig(),
    val reminderEnabled: Boolean = true,
    val reminderMode: ReminderMode = ReminderMode.BIO,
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
    val reminderSoundType: ReminderSoundType = ReminderSoundType.DEFAULT,
    val customSoundUri: String = "",
    val customSoundName: String = "",
    val sprintGoalMl: Int = 1000,
    val sprintDurationHours: Int = 3,
    val sprintEndTimeMillis: Long = 0L,
    val nextReminderTimeMillis: Long = 0L,
) {
    val soundDisplayLabel: String
        get() = when (reminderSoundType) {
            ReminderSoundType.DEFAULT -> ReminderSoundType.DEFAULT.label
            ReminderSoundType.SYSTEM_RINGTONE ->
                customSoundName.ifBlank { "系统铃声" }
            ReminderSoundType.LOCAL_AUDIO ->
                customSoundName.ifBlank { "自定义本地音频" }
            ReminderSoundType.VOICE_RECORD ->
                customSoundName.ifBlank { "我的专属提醒录音" }
        }

    companion object {
        val DEFAULT_QUICK_VOLUMES = listOf(150, 250, 400, 300)
    }
}
