package com.xp.drink_anytime.domain.model

enum class AchievementCategory(val title: String) {
    STREAK("连续坚持"),
    DAILY_VOLUME("单日水量"),
    HABIT("节律习惯"),
    CUMULATIVE("长期积累"),
}

enum class AchievementIconKey {
    FIRE, WATER, SUN, MOON, BOLT, TROPHY, CLOCK, CHECK
}

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val iconKey: AchievementIconKey,
    val currentValue: Int,
    val targetValue: Int,
) {
    val isUnlocked: Boolean get() = currentValue >= targetValue
    val progress: Float get() = (currentValue.toFloat() / targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class HydrationMetrics(
    val currentStreakDays: Int = 0,
    val maxDailyEffectiveMl: Int = 0,
    val distinctActiveDays: Int = 0,
    val morningDays: Int = 0,
    val morningRecent7Days: Int = 0,
    val nightDays: Int = 0,
    val nightRecent7Days: Int = 0,
    val totalRecords: Int = 0,
    val distinctDrinkTypesUsed: Int = 0,
)
