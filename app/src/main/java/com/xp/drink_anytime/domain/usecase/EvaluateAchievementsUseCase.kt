package com.xp.drink_anytime.domain.usecase

import com.xp.drink_anytime.domain.model.Achievement
import com.xp.drink_anytime.domain.model.AchievementCategory
import com.xp.drink_anytime.domain.model.AchievementIconKey
import com.xp.drink_anytime.domain.model.HydrationMetrics
import javax.inject.Inject

class EvaluateAchievementsUseCase @Inject constructor() {

    operator fun invoke(metrics: HydrationMetrics): List<Achievement> = listOf(
        // 连续坚持（5 枚）
        Achievement("streak_1", "初次打卡", "完成首次每日饮水打卡", AchievementCategory.STREAK, AchievementIconKey.CHECK, metrics.currentStreakDays, 1),
        Achievement("streak_7", "一周自律", "连续 7 天保持饮水记录", AchievementCategory.STREAK, AchievementIconKey.FIRE, metrics.currentStreakDays, 7),
        Achievement("streak_30", "月度潮汐", "连续 30 天坚持科学补水", AchievementCategory.STREAK, AchievementIconKey.FIRE, metrics.currentStreakDays, 30),
        Achievement("streak_100", "百日恒流", "连续 100 天不间断饮水打卡", AchievementCategory.STREAK, AchievementIconKey.TROPHY, metrics.currentStreakDays, 100),
        Achievement("streak_365", "长期主义", "连续 365 天保持健康水合习惯", AchievementCategory.STREAK, AchievementIconKey.TROPHY, metrics.currentStreakDays, 365),

        // 单日水量（5 枚）
        Achievement("vol_500", "小试牛刀", "单日有效补水达到 500 ml", AchievementCategory.DAILY_VOLUME, AchievementIconKey.WATER, metrics.maxDailyEffectiveMl, 500),
        Achievement("vol_1000", "渐入佳境", "单日有效补水达到 1000 ml", AchievementCategory.DAILY_VOLUME, AchievementIconKey.WATER, metrics.maxDailyEffectiveMl, 1000),
        Achievement("vol_2000", "水润满分", "单日有效补水达到 2000 ml", AchievementCategory.DAILY_VOLUME, AchievementIconKey.WATER, metrics.maxDailyEffectiveMl, 2000),
        Achievement("vol_3000", "补水专家", "单日有效补水达到 3000 ml", AchievementCategory.DAILY_VOLUME, AchievementIconKey.BOLT, metrics.maxDailyEffectiveMl, 3000),
        Achievement("vol_5000", "澄水之境", "单日有效补水达到 5000 ml", AchievementCategory.DAILY_VOLUME, AchievementIconKey.TROPHY, metrics.maxDailyEffectiveMl, 5000),

        // 节律习惯（5 枚）
        Achievement("habit_morning_1", "晨光首杯", "在 05:00-09:59 之间饮下晨起第一杯水", AchievementCategory.HABIT, AchievementIconKey.SUN, metrics.morningDays, 1),
        Achievement("habit_morning_7", "晨露七日", "近 7 天内坚持晨起补水满 7 天", AchievementCategory.HABIT, AchievementIconKey.SUN, metrics.morningRecent7Days, 7),
        Achievement("habit_night_1", "睡前微润", "在 20:00-23:59 之间适量补充睡前水", AchievementCategory.HABIT, AchievementIconKey.MOON, metrics.nightDays, 1),
        Achievement("habit_night_7", "月光七日", "近 7 天内养成温和睡前补水习惯", AchievementCategory.HABIT, AchievementIconKey.MOON, metrics.nightRecent7Days, 7),
        Achievement("habit_drinks_3", "电解平衡", "科学记录至少 3 种不同水合系数的饮品", AchievementCategory.HABIT, AchievementIconKey.BOLT, metrics.distinctDrinkTypesUsed, 3),

        // 长期积累（5 枚）
        Achievement("cum_10", "润物无声", "累计有饮水记录达到 10 天", AchievementCategory.CUMULATIVE, AchievementIconKey.CLOCK, metrics.distinctActiveDays, 10),
        Achievement("cum_50", "水滴石穿", "累计有饮水记录达到 50 天", AchievementCategory.CUMULATIVE, AchievementIconKey.CLOCK, metrics.distinctActiveDays, 50),
        Achievement("cum_100", "纯净之心", "累计有饮水记录达到 100 天", AchievementCategory.CUMULATIVE, AchievementIconKey.WATER, metrics.distinctActiveDays, 100),
        Achievement("cum_200", "自然之友", "累计有饮水记录达到 200 天", AchievementCategory.CUMULATIVE, AchievementIconKey.CHECK, metrics.distinctActiveDays, 200),
        Achievement("cum_365", "澄水之王", "累计有饮水记录达到 365 天", AchievementCategory.CUMULATIVE, AchievementIconKey.TROPHY, metrics.distinctActiveDays, 365),
    )
}
