package com.xp.drink_anytime

import com.xp.drink_anytime.data.repository.HydrationRepositoryImpl
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationMetrics
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotConfig
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderSlotStatus
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.domain.usecase.CalculateSprintPlanUseCase
import com.xp.drink_anytime.domain.usecase.EvaluateAchievementsUseCase
import com.xp.drink_anytime.reminder.DeviceRomFamily
import com.xp.drink_anytime.reminder.ReminderHealthStatus
import com.xp.drink_anytime.ui.components.growthStageIndex
import com.xp.drink_anytime.ui.theme.computeScreenAdaptation
import com.xp.drink_anytime.widget.HydrationWidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DomainUseCasesTest {

    @Test
    fun drinkTypeHydrationFactorsCalculateAccurately() {
        assertEquals(250, DrinkType.WATER.toEffectiveMl(250))
        assertEquals(200, DrinkType.COFFEE.toEffectiveMl(250))
        assertEquals(285, DrinkType.TEA.toEffectiveMl(300))
        assertEquals(288, DrinkType.ELECTROLYTE.toEffectiveMl(250))
    }

    @Test
    fun buildDailyTimelineMarksDoneMissedQuietNextAndUpcoming() {
        val useCase = BuildDailyTimelineUseCase()
        // 模拟用户今天仅在 09:05 和 11:50 真实喝过水，08:00、10:00、11:00 未喝
        val slots = useCase.buildSlots(
            startHour = 8,
            endHour = 20,
            intervalMinutes = 60,
            noonQuietEnabled = true,
            nowMinuteOfDay = 12 * 60 + 15, // 12:15
            todayDrinkMinutes = listOf(9 * 60 + 5, 11 * 60 + 50),
        )

        assertTrue(slots.isNotEmpty())
        val slot13 = slots.first { it.label == "13:00" }
        assertEquals(ReminderSlotStatus.QUIET, slot13.status)

        val nextSlot = slots.first { it.status == ReminderSlotStatus.NEXT }
        assertEquals("14:00", nextSlot.label)

        val doneSlots = slots.filter { it.status == ReminderSlotStatus.DONE }.map { it.label }
        assertEquals(listOf("09:00", "12:00"), doneSlots)

        val missedSlots = slots.filter { it.status == ReminderSlotStatus.MISSED }.map { it.label }
        assertEquals(listOf("08:00", "10:00", "11:00"), missedSlots)
    }

    @Test
    fun computeNextTriggerSkipsNoonQuietWindow() {
        val useCase = BuildDailyTimelineUseCase()
        val settings = UserSettings(startHour = 8, endHour = 22, intervalMinutes = 60, noonQuietEnabled = true)

        val base = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 10)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nextMillis = useCase.computeNextTriggerMillis(settings, baseMillis = base)
        val resultCal = Calendar.getInstance().apply { timeInMillis = nextMillis }
        assertEquals(14, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun calculateSprintPlanDistributesPulsesEvenly() {
        val useCase = CalculateSprintPlanUseCase()
        val plan = useCase(totalMl = 1000, durationHours = 3, preferredCupMl = 250)
        assertEquals(4, plan.reminderCount)
        assertEquals(45, plan.intervalMinutes)
        assertEquals(250, plan.doseMl)
    }

    @Test
    fun evaluateAchievementsReturnsAll20AndTracksUnlock() {
        val useCase = EvaluateAchievementsUseCase()
        val metrics = HydrationMetrics(
            currentStreakDays = 14,
            maxDailyEffectiveMl = 2200,
            distinctActiveDays = 42,
            morningDays = 10,
            morningRecent7Days = 7,
            nightDays = 5,
            nightRecent7Days = 3,
            totalRecords = 120,
            distinctDrinkTypesUsed = 4,
        )
        val badges = useCase(metrics)
        assertEquals(20, badges.size)
        assertTrue(badges.first { it.id == "streak_7" }.isUnlocked)
        assertTrue(badges.first { it.id == "vol_2000" }.isUnlocked)
        assertTrue(badges.first { it.id == "habit_drinks_3" }.isUnlocked)
        assertTrue(!badges.first { it.id == "streak_100" }.isUnlocked)
    }

    @Test
    fun mascotConfigAndQuickVolumesWorkAsExpected() {
        assertEquals(6, MascotSpecies.entries.size)
        assertEquals(6, MascotColorStyle.entries.size)
        assertEquals(MascotSpecies.PENGUIN, MascotSpecies.fromId("penguin"))
        assertEquals(MascotSpecies.PUPPY, MascotSpecies.fromId("puppy"))
        assertEquals(MascotColorStyle.MINT_LEAF, MascotColorStyle.fromId("mint"))

        val defaultMascot = MascotConfig(species = MascotSpecies.OTTER, nickname = "  ")
        assertEquals("小水獭", defaultMascot.displayName)
        val customMascot = MascotConfig(species = MascotSpecies.SNAKE, nickname = "青豆")
        assertEquals("青豆", customMascot.displayName)

        assertEquals(listOf(150, 250, 400, 300), UserSettings().quickCupVolumes)
    }

    @Test
    fun reminderHealthStatusCountsMissingPermissionsAccurately() {
        val allOk = ReminderHealthStatus(
            notificationGranted = true,
            exactAlarmGranted = true,
            fullScreenIntentGranted = true,
            ignoringBatteryOpt = true,
        )
        assertTrue(allOk.allGreen)
        assertEquals(0, allOk.issueCount)

        val partial = ReminderHealthStatus(
            notificationGranted = true,
            exactAlarmGranted = false,
            fullScreenIntentGranted = false,
            ignoringBatteryOpt = true,
        )
        assertTrue(!partial.allGreen)
        assertEquals(2, partial.issueCount)
    }

    @Test
    fun mascotGrowthStageMapsPercentToFourStagesAccurately() {
        assertEquals(0, growthStageIndex(0))
        assertEquals(0, growthStageIndex(24))
        assertEquals(1, growthStageIndex(25))
        assertEquals(1, growthStageIndex(49))
        assertEquals(2, growthStageIndex(50))
        assertEquals(2, growthStageIndex(74))
        assertEquals(3, growthStageIndex(75))
        assertEquals(3, growthStageIndex(180))
    }

    @Test
    fun allAndroidRomDetectionAndFiveWidgetStylesWork() {
        assertEquals(DeviceRomFamily.XIAOMI_HYPEROS, DeviceRomFamily.detect("Redmi", "Xiaomi"))
        assertEquals(DeviceRomFamily.OPPO_COLOROS, DeviceRomFamily.detect("OPPO", "OPPO"))
        assertEquals(DeviceRomFamily.OPPO_COLOROS, DeviceRomFamily.detect("OnePlus", "OnePlus"))
        assertEquals(DeviceRomFamily.VIVO_ORIGINOS, DeviceRomFamily.detect("iQOO", "vivo"))
        assertEquals(DeviceRomFamily.HUAWEI_HONOR, DeviceRomFamily.detect("HONOR", "HONOR"))
        assertEquals(DeviceRomFamily.SAMSUNG_ONEUI, DeviceRomFamily.detect("samsung", "samsung"))
        assertEquals(DeviceRomFamily.GENERIC_ANDROID, DeviceRomFamily.detect("google", "Google"))

        assertEquals(5, HydrationWidgetStyle.entries.size)
        val badges = HydrationWidgetStyle.entries.map { it.sizeBadge }.toSet()
        assertEquals(setOf("4×2", "4×1", "2×2", "2×1", "1×2"), badges)
    }

    @Test
    fun reminderSoundTypesAndDisplayLabelsWork() {
        assertEquals(ReminderSoundType.DEFAULT, ReminderSoundType.fromId(null))
        assertEquals(ReminderSoundType.SYSTEM_RINGTONE, ReminderSoundType.fromId("system"))
        assertEquals(ReminderSoundType.LOCAL_AUDIO, ReminderSoundType.fromId("audio"))
        assertEquals(ReminderSoundType.VOICE_RECORD, ReminderSoundType.fromId("voice"))

        val defaultSettings = UserSettings()
        assertEquals("默认清脆提示音", defaultSettings.soundDisplayLabel)

        val voiceSettings = UserSettings(
            reminderSoundType = ReminderSoundType.VOICE_RECORD,
            customSoundName = "我的专属语音 (4s)",
        )
        assertEquals("我的专属语音 (4s)", voiceSettings.soundDisplayLabel)
    }

    @Test
    fun localEpochDayBridgesYearBoundaryAndLeapYearWithoutGap() {
        fun millisOf(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long =
            Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZeroBased)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        val dec30 = HydrationRepositoryImpl.localEpochDay(millisOf(2026, Calendar.DECEMBER, 30))
        val dec31 = HydrationRepositoryImpl.localEpochDay(millisOf(2026, Calendar.DECEMBER, 31))
        val jan01 = HydrationRepositoryImpl.localEpochDay(millisOf(2027, Calendar.JANUARY, 1))
        val jan02 = HydrationRepositoryImpl.localEpochDay(millisOf(2027, Calendar.JANUARY, 2))
        assertEquals(dec30 + 1L, dec31)
        assertEquals(dec31 + 1L, jan01)
        assertEquals(jan01 + 1L, jan02)

        // 同日 00:05 与 23:55 必须落入同一个本地日序号
        val earlySameDay = HydrationRepositoryImpl.localEpochDay(millisOf(2027, Calendar.JANUARY, 1, 0))
        val lateSameDay = HydrationRepositoryImpl.localEpochDay(millisOf(2027, Calendar.JANUARY, 1, 23))
        assertEquals(earlySameDay, lateSameDay)

        // 闰年 2 月 28 -> 2 月 29 -> 3 月 1 严格连续
        val feb28 = HydrationRepositoryImpl.localEpochDay(millisOf(2024, Calendar.FEBRUARY, 28))
        val feb29 = HydrationRepositoryImpl.localEpochDay(millisOf(2024, Calendar.FEBRUARY, 29))
        val mar01 = HydrationRepositoryImpl.localEpochDay(millisOf(2024, Calendar.MARCH, 1))
        assertEquals(feb28 + 1L, feb29)
        assertEquals(feb29 + 1L, mar01)
    }

    @Test
    fun computeMetricsFromCountsRecentConsecutiveDaysAndMorningNight() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        fun dayHourMillis(daysAgo: Int, hour: Int): Long = (cal.clone() as Calendar).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val records = listOf(
            HydrationRecord(1, 300, 300, DrinkType.WATER, dayHourMillis(0, 8)),
            HydrationRecord(2, 250, 200, DrinkType.COFFEE, dayHourMillis(0, 21)),
            HydrationRecord(3, 500, 500, DrinkType.WATER, dayHourMillis(1, 7)),
            HydrationRecord(4, 400, 380, DrinkType.TEA, dayHourMillis(2, 15)),
        )
        val metrics = HydrationRepositoryImpl.computeMetricsFrom(records)
        assertEquals(3, metrics.currentStreakDays)
        assertEquals(3, metrics.distinctActiveDays)
        assertEquals(500, metrics.maxDailyEffectiveMl)
        assertEquals(2, metrics.morningDays)
        assertEquals(1, metrics.nightDays)
        assertEquals(3, metrics.distinctDrinkTypesUsed)
    }

    @Test
    fun screenAdaptationHandlesPhoneSplitLandscapeAndTabletAccurately() {
        // 1. Redmi K70 2K 竖屏（1440×3200, baseDensity=3.5）严格锚定 375dp
        val k70 = computeScreenAdaptation(1440, 3200, baseDensity = 3.5f, baseFontScale = 1.0f)
        assertEquals(375f, k70.metrics.logicalWidthDp, 0.5f)
        assertTrue(!k70.metrics.isWideLayout)

        // 2. 小米自由小窗 / 左右分屏窄窗（640×1200）：按实际小窗宽等比缩放，不按物理整屏放大
        val freeform = computeScreenAdaptation(640, 1200, baseDensity = 3.5f, baseFontScale = 1.0f)
        assertEquals(375f, freeform.metrics.logicalWidthDp, 0.5f)
        assertTrue(freeform.density < 2.0f)

        // 3. 手机横屏旋转（3200×1440）：按短边 1440 锚定 375dp，绝不放大成放大镜，且自动进入居中宽屏态
        val landscape = computeScreenAdaptation(3200, 1440, baseDensity = 3.5f, baseFontScale = 1.0f)
        assertEquals(k70.density, landscape.density, 0.01f)
        assertTrue(landscape.metrics.isLandscape)
        assertTrue(landscape.metrics.isWideLayout)

        // 4. 平板 / 折叠屏大屏展开（2560×1600, baseDensity=2.0 -> 短边 800dp >= 560dp）
        val tablet = computeScreenAdaptation(2560, 1600, baseDensity = 2.0f, baseFontScale = 1.5f)
        assertTrue(tablet.density <= 2.0f * 1.15f + 0.01f)
        assertEquals(1.08f, tablet.fontScale, 0.001f)
        assertTrue(tablet.metrics.isWideLayout)
    }

    @Test
    fun sprintModeRespectsAllowedTimeWindowAndNoonQuiet() {
        val timeline = BuildDailyTimelineUseCase()
        val calc = CalculateSprintPlanUseCase()
        val settings = UserSettings(
            startHour = 7,
            startMinute = 0,
            endHour = 21,
            endMinute = 0,
            noonQuietEnabled = true,
            noonQuietStartMinutes = 12 * 60 + 30,
            noonQuietEndMinutes = 14 * 60,
            sprintGoalMl = 1000,
            sprintDurationHours = 2,
        )
        val plan = calc(totalMl = 1000, durationHours = 2, preferredCupMl = 250)

        fun timeOf(year: Int, month: Int, day: Int, hour: Int, min: Int): Long =
            Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        // 1. 复现昨夜场景：23:54 切冲刺，绝不能排凌晨 00:54 / 01:19，必须顺延到次日 07:00 启动！
        val lateNight = timeOf(2026, Calendar.DECEMBER, 23, 23, 54)
        assertTrue(!timeline.isWithinAllowedWindow(settings, lateNight))
        val nightSchedule = timeline.computeSprintSchedule(settings, plan, baseMillis = lateNight, configuredEndMillis = 0L)
        assertTrue(nightSchedule.deferredToNextWindow)
        assertTrue(nightSchedule.triggerMillisList.isNotEmpty())
        val firstCal = Calendar.getInstance().apply { timeInMillis = nightSchedule.triggerMillisList.first() }
        assertEquals(24, firstCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, firstCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, firstCal.get(Calendar.MINUTE))
        assertTrue(nightSchedule.triggerMillisList.all { timeline.isWithinAllowedWindow(settings, it) })

        // 2. 傍晚 20:00 开 3 小时冲刺（结束时间 21:00）：超过 21:00 的波次必须被截断，绝不跨夜！
        val eveningSettings = settings.copy(sprintDurationHours = 3)
        val eveningPlan = calc(totalMl = 1000, durationHours = 3, preferredCupMl = 250) // 每 45 分钟
        val evening = timeOf(2026, Calendar.DECEMBER, 24, 20, 0)
        val eveningSchedule = timeline.computeSprintSchedule(eveningSettings, eveningPlan, baseMillis = evening, configuredEndMillis = 0L)
        assertTrue(!eveningSchedule.deferredToNextWindow)
        assertTrue(eveningSchedule.clippedByNightWindow)
        assertEquals(1, eveningSchedule.triggerMillisList.size)
        val eveningFirst = Calendar.getInstance().apply { timeInMillis = eveningSchedule.triggerMillisList.first() }
        assertEquals(20, eveningFirst.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, eveningFirst.get(Calendar.MINUTE))

        // 3. 中午 12:00 开冲刺：跨过 12:30–14:00 午休免打扰，所有波次均避开午休！
        val noonStart = timeOf(2026, Calendar.DECEMBER, 24, 12, 0)
        val noonSchedule = timeline.computeSprintSchedule(eveningSettings, eveningPlan, baseMillis = noonStart, configuredEndMillis = 0L)
        assertTrue(noonSchedule.triggerMillisList.isNotEmpty())
        assertTrue(noonSchedule.triggerMillisList.all { timeline.isWithinAllowedWindow(eveningSettings, it, respectNoonQuiet = true) })
    }

    @Test
    fun smallSipVolumesWorkAcrossDrinkTypesAndSprintPlan() {
        // 验证女生小口饮水量（10ml / 30ml / 50ml / 80ml）换算准确，不丢失也不被抬高
        assertEquals(10, DrinkType.WATER.toEffectiveMl(10))
        assertEquals(30, DrinkType.WATER.toEffectiveMl(30))
        assertEquals(48, DrinkType.TEA.toEffectiveMl(50))
        assertEquals(64, DrinkType.COFFEE.toEffectiveMl(80))

        // 冲刺模式支持小口 50ml / 80ml 合理拆分
        val calc = CalculateSprintPlanUseCase()
        val smallPlan = calc(totalMl = 400, durationHours = 2, preferredCupMl = 80)
        assertEquals(5, smallPlan.reminderCount)
        assertEquals(80, smallPlan.doseMl)
        assertEquals(24, smallPlan.intervalMinutes)
    }
}
