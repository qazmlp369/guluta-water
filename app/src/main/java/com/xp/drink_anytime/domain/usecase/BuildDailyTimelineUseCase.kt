package com.xp.drink_anytime.domain.usecase

import com.xp.drink_anytime.domain.model.ReminderSlot
import com.xp.drink_anytime.domain.model.ReminderSlotStatus
import com.xp.drink_anytime.domain.model.SprintPlan
import com.xp.drink_anytime.domain.model.UserSettings
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

/**
 * 冲刺模式在提醒时间区间与午休免打扰约束下的精确调度计划。
 */
data class SprintScheduleResult(
    /** 实际允许触发的冲刺波次时间戳列表（全部严格落在用户设定的提醒区间内）。 */
    val triggerMillisList: List<Long>,
    /** 有效截止时间（若在非提醒时段启动，已自动顺延至下一窗口起点 + 冲刺时长）。 */
    val effectiveEndMillis: Long,
    /** 当前时刻处于非提醒时段（睡眠/午休），整个冲刺已顺延至下一允许时间点启动。 */
    val deferredToNextWindow: Boolean,
    /** 部分波次超出今日提醒结束时间，已自动截断静音不再打扰夜间睡眠。 */
    val clippedByNightWindow: Boolean,
)

class BuildDailyTimelineUseCase @Inject constructor() {

    companion object {
        const val NOON_START_MIN = 12 * 60 + 30 // 12:30
        const val NOON_END_MIN = 14 * 60        // 14:00
    }

    operator fun invoke(
        settings: UserSettings,
        nowMillis: Long = System.currentTimeMillis(),
        todayDrinkMinutes: List<Int> = emptyList(),
    ): List<ReminderSlot> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return buildSlots(
            startHour = settings.startHour,
            endHour = settings.endHour,
            intervalMinutes = settings.intervalMinutes,
            noonQuietEnabled = settings.noonQuietEnabled,
            nowMinuteOfDay = nowMinuteOfDay,
            startMinute = settings.startMinute,
            endMinute = settings.endMinute,
            noonStartMin = settings.noonQuietStartMinutes,
            noonEndMin = settings.noonQuietEndMinutes,
            todayDrinkMinutes = todayDrinkMinutes,
        )
    }

    /**
     * 基于真实今日喝水记录构建提醒时间线：
     * - 过去的时间节点只有在对应区间内存在真实喝水记录时才标记为 DONE（已喝），
     *   从未喝过的过去时段标记为 MISSED（未喝），杜绝下午刚安装却显示早上已喝的问题。
     */
    fun buildSlots(
        startHour: Int,
        endHour: Int,
        intervalMinutes: Int,
        noonQuietEnabled: Boolean,
        nowMinuteOfDay: Int,
        startMinute: Int = 0,
        endMinute: Int = 0,
        noonStartMin: Int = NOON_START_MIN,
        noonEndMin: Int = NOON_END_MIN,
        todayDrinkMinutes: List<Int> = emptyList(),
    ): List<ReminderSlot> {
        val safeStart = (startHour * 60 + startMinute).coerceIn(0, 22 * 60)
        val safeEnd = (endHour * 60 + endMinute).coerceIn(safeStart + 60, 23 * 60 + 55)
        val safeInterval = intervalMinutes.coerceIn(10, 240)
        val beforeTolerance = (safeInterval / 2).coerceAtLeast(15)
        val afterTolerance = ((safeInterval - 1) / 2).coerceAtLeast(15)

        val result = mutableListOf<ReminderSlot>()
        var current = safeStart
        var nextAssigned = false

        while (current <= safeEnd) {
            val isQuiet = noonQuietEnabled && current in noonStartMin until noonEndMin
            val drankNearSlot = todayDrinkMinutes.any { drinkMin ->
                drinkMin in (current - beforeTolerance)..(current + afterTolerance)
            }
            val status = when {
                isQuiet -> ReminderSlotStatus.QUIET
                drankNearSlot -> ReminderSlotStatus.DONE
                current <= nowMinuteOfDay -> ReminderSlotStatus.MISSED
                !nextAssigned -> {
                    nextAssigned = true
                    ReminderSlotStatus.NEXT
                }
                else -> ReminderSlotStatus.UPCOMING
            }
            val hh = current / 60
            val mm = current % 60
            result.add(
                ReminderSlot(
                    minuteOfDay = current,
                    label = String.format(Locale.US, "%02d:%02d", hh, mm),
                    status = status,
                )
            )
            current += safeInterval
        }
        return result
    }

    /**
     * 计算下一次提醒的精确 Unix 时间戳（支持自定义起止时段、自定义午休静音与夜间顺延）。
     */
    fun computeNextTriggerMillis(
        settings: UserSettings,
        baseMillis: Long = System.currentTimeMillis(),
        delayMinutesOverride: Int? = null,
    ): Long {
        val delayMins = (delayMinutesOverride ?: settings.intervalMinutes).coerceAtLeast(1)
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseMillis + delayMins * 60_000L
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val startMin = (settings.startHour * 60 + settings.startMinute).coerceIn(0, 22 * 60)
        val endMin = (settings.endHour * 60 + settings.endMinute).coerceIn(startMin + 60, 23 * 60 + 55)
        val noonStart = settings.noonQuietStartMinutes.coerceIn(10 * 60, 16 * 60)
        val noonEnd = settings.noonQuietEndMinutes.coerceIn(noonStart + 30, 18 * 60)
        val targetMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        when {
            targetMin < startMin -> {
                cal.set(Calendar.HOUR_OF_DAY, startMin / 60)
                cal.set(Calendar.MINUTE, startMin % 60)
            }
            targetMin > endMin -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, startMin / 60)
                cal.set(Calendar.MINUTE, startMin % 60)
            }
            settings.noonQuietEnabled && targetMin in noonStart until noonEnd -> {
                cal.set(Calendar.HOUR_OF_DAY, noonEnd / 60)
                cal.set(Calendar.MINUTE, noonEnd % 60)
            }
        }
        return cal.timeInMillis
    }

    /**
     * 判断某个时间戳是否严格落在用户允许提醒的时间区间内（并遵守午休免打扰）。
     * 供调度器与广播接收器双重核验，彻底杜绝夜间或午休误响。
     */
    fun isWithinAllowedWindow(
        settings: UserSettings,
        timeMillis: Long,
        respectNoonQuiet: Boolean = true,
    ): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val minOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMin = (settings.startHour * 60 + settings.startMinute).coerceIn(0, 22 * 60)
        val endMin = (settings.endHour * 60 + settings.endMinute).coerceIn(startMin + 60, 23 * 60 + 55)
        if (minOfDay < startMin || minOfDay > endMin) return false
        if (respectNoonQuiet && settings.noonQuietEnabled) {
            val noonStart = settings.noonQuietStartMinutes.coerceIn(10 * 60, 16 * 60)
            val noonEnd = settings.noonQuietEndMinutes.coerceIn(noonStart + 30, 18 * 60)
            if (minOfDay in noonStart until noonEnd) return false
        }
        return true
    }

    /**
     * 将任意候选时间对齐到最近的一个合法提醒时间点（若已在允许区间内则原样返回）。
     */
    fun clampToAllowedWindow(
        settings: UserSettings,
        candidateMillis: Long,
        respectNoonQuiet: Boolean = true,
    ): Long {
        if (isWithinAllowedWindow(settings, candidateMillis, respectNoonQuiet)) {
            return candidateMillis
        }
        val startMin = (settings.startHour * 60 + settings.startMinute).coerceIn(0, 22 * 60)
        val endMin = (settings.endHour * 60 + settings.endMinute).coerceIn(startMin + 60, 23 * 60 + 55)
        val noonStart = settings.noonQuietStartMinutes.coerceIn(10 * 60, 16 * 60)
        val noonEnd = settings.noonQuietEndMinutes.coerceIn(noonStart + 30, 18 * 60)

        val cal = Calendar.getInstance().apply {
            timeInMillis = candidateMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val minOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        when {
            minOfDay < startMin -> {
                cal.set(Calendar.HOUR_OF_DAY, startMin / 60)
                cal.set(Calendar.MINUTE, startMin % 60)
            }
            minOfDay > endMin -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, startMin / 60)
                cal.set(Calendar.MINUTE, startMin % 60)
            }
            respectNoonQuiet && settings.noonQuietEnabled && minOfDay in noonStart until noonEnd -> {
                cal.set(Calendar.HOUR_OF_DAY, noonEnd / 60)
                cal.set(Calendar.MINUTE, noonEnd % 60)
            }
        }
        return cal.timeInMillis
    }

    /**
     * 计算冲刺模式在提醒时间区间与午休免打扰约束下的全部合法波次：
     * 1. 若当前已在非提醒时段（如深夜或午休），顺延至下一允许窗口起点（如次日 07:00）再开始冲刺；
     * 2. 若冲刺跨越了当日提醒结束时间，超出结束时间的深夜波次全部截断不排，保护夜间睡眠；
     * 3. 途中落入午休免打扰的波次自动顺延至午休结束后。
     */
    fun computeSprintSchedule(
        settings: UserSettings,
        plan: SprintPlan,
        baseMillis: Long = System.currentTimeMillis(),
        configuredEndMillis: Long = settings.sprintEndTimeMillis,
        maxSlots: Int = 20,
    ): SprintScheduleResult {
        val intervalMs = plan.intervalMinutes.coerceAtLeast(10) * 60_000L
        val durationMs = settings.sprintDurationHours.coerceIn(1, 12) * 3_600_000L
        val nowAllowed = isWithinAllowedWindow(settings, baseMillis, respectNoonQuiet = true)
        val alignedStart = clampToAllowedWindow(settings, baseMillis, respectNoonQuiet = true)
        val deferred = !nowAllowed

        // 计算本次冲刺所处那一天的提醒结束时间上限（绝不越过结束时间打扰睡眠）
        val startDayEndMillis = endOfAllowedWindowMillis(settings, alignedStart)

        // 若处于非提醒时段，则把本次冲刺的有效截止期对齐到「下一窗口起点 + 冲刺时长」
        val rawEndMillis = when {
            deferred -> alignedStart + durationMs
            configuredEndMillis > baseMillis + 30_000L -> configuredEndMillis
            else -> baseMillis + durationMs
        }
        val clippedByNight = rawEndMillis > startDayEndMillis
        val cappedEndMillis = rawEndMillis.coerceAtMost(startDayEndMillis)

        val triggers = mutableListOf<Long>()
        var cursor = if (deferred) alignedStart else baseMillis + intervalMs
        val targetCount = plan.reminderCount.coerceIn(1, maxSlots)

        while (triggers.size < targetCount && cursor <= cappedEndMillis + 60_000L) {
            if (!isWithinAllowedWindow(settings, cursor, respectNoonQuiet = true)) {
                val cal = Calendar.getInstance().apply { timeInMillis = cursor }
                val minOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val endMin = (settings.endHour * 60 + settings.endMinute).coerceIn(60, 23 * 60 + 55)
                if (minOfDay > endMin || cursor > startDayEndMillis) {
                    // 已超当日提醒结束时间：立即截断，绝不排入夜间睡眠时段
                    return SprintScheduleResult(
                        triggerMillisList = triggers,
                        effectiveEndMillis = cappedEndMillis,
                        deferredToNextWindow = deferred,
                        clippedByNightWindow = true,
                    )
                }
                // 落入午休免打扰：顺延到午休结束后继续
                val shifted = clampToAllowedWindow(settings, cursor, respectNoonQuiet = true)
                if (shifted > cappedEndMillis + 60_000L || shifted > startDayEndMillis) {
                    return SprintScheduleResult(
                        triggerMillisList = triggers,
                        effectiveEndMillis = cappedEndMillis,
                        deferredToNextWindow = deferred,
                        clippedByNightWindow = clippedByNight || shifted > startDayEndMillis,
                    )
                }
                cursor = shifted
            }
            if (cursor > baseMillis + 10_000L && cursor <= startDayEndMillis) {
                if (triggers.isEmpty() || cursor > triggers.last() + 60_000L) {
                    triggers.add(cursor)
                }
            }
            cursor += intervalMs
        }

        // 若当前虽在允许窗口内，但距离结束时间已不足一个间隔（如 20:50，结束 21:00）：
        // 若仍有 >= 5 分钟余量，就在结束时间补最后 1 次收官提醒；否则顺延至明日提醒起点
        var finalDeferred = deferred
        var finalEnd = cappedEndMillis
        if (triggers.isEmpty()) {
            if (!deferred && startDayEndMillis - baseMillis >= 5 * 60_000L) {
                triggers.add(startDayEndMillis)
            } else if (!deferred) {
                val nextWindowStart = computeNextTriggerMillis(
                    settings = settings,
                    baseMillis = startDayEndMillis + 60_000L,
                    delayMinutesOverride = 1,
                )
                finalDeferred = true
                finalEnd = (nextWindowStart + durationMs).coerceAtMost(
                    endOfAllowedWindowMillis(settings, nextWindowStart),
                )
                triggers.add(nextWindowStart)
            }
        }

        return SprintScheduleResult(
            triggerMillisList = triggers,
            effectiveEndMillis = finalEnd,
            deferredToNextWindow = finalDeferred,
            clippedByNightWindow = clippedByNight || (!finalDeferred && triggers.size < targetCount),
        )
    }

    private fun endOfAllowedWindowMillis(settings: UserSettings, referenceDayMillis: Long): Long {
        val startMin = (settings.startHour * 60 + settings.startMinute).coerceIn(0, 22 * 60)
        val endMin = (settings.endHour * 60 + settings.endMinute).coerceIn(startMin + 60, 23 * 60 + 55)
        return Calendar.getInstance().apply {
            timeInMillis = referenceDayMillis
            set(Calendar.HOUR_OF_DAY, endMin / 60)
            set(Calendar.MINUTE, endMin % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
