package com.xp.drink_anytime.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.xp.drink_anytime.MainActivity
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.domain.usecase.CalculateSprintPlanUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 咕噜獭精准闹钟调度器：
 * - 优先使用系统最高优先级 `setAlarmClock()`（可穿透 Android Doze / 小米 HyperOS / OPPO ColorOS 深度息屏）；
 * - 冲刺模式基于 `sprintEndTimeMillis` 精准推进剩余波次，到期自动恢复日常节律，杜绝无限循环重排；
 * - 提供独立 `scheduleTestReminderInSeconds()` 通道，方便用户点完立刻锁屏实测亮屏弹窗与手表震动。
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val buildDailyTimelineUseCase: BuildDailyTimelineUseCase,
    private val calculateSprintPlanUseCase: CalculateSprintPlanUseCase,
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    suspend fun syncSchedule(baseMillis: Long = System.currentTimeMillis()) {
        val settings = settingsRepository.getSnapshot()
        cancelRegularAlarms()

        if (!settings.reminderEnabled) {
            settingsRepository.updateNextReminderTime(0L)
            return
        }

        if (settings.reminderMode == ReminderMode.SPRINT) {
            val plan = calculateSprintPlanUseCase(
                totalMl = settings.sprintGoalMl,
                durationHours = settings.sprintDurationHours,
                preferredCupMl = settings.selectedVolumeMl,
            )

            // 若已有明确截止时间且当前已超过截止时间，平滑回归日常节律
            if (settings.sprintEndTimeMillis > 0L && baseMillis + 30_000L >= settings.sprintEndTimeMillis) {
                settingsRepository.updateReminderMode(ReminderMode.BIO)
                settingsRepository.updateSprintConfig(
                    goalMl = settings.sprintGoalMl,
                    durationHours = settings.sprintDurationHours,
                    endTimeMillis = 0L,
                )
                val nextDaily = buildDailyTimelineUseCase.computeNextTriggerMillis(
                    settings = settings.copy(reminderMode = ReminderMode.BIO),
                    baseMillis = baseMillis,
                )
                scheduleExactOrFallback(
                    requestCode = REQUEST_CODE_BIO,
                    triggerAtMillis = nextDaily,
                    suggestedMl = settings.selectedVolumeMl,
                    isTest = false,
                )
                settingsRepository.updateNextReminderTime(nextDaily)
                return
            }

            // 冲刺模式同样严格遵守用户设置的提醒时间区间与午休免打扰，绝不在深夜排闹钟！
            val sprintSchedule = buildDailyTimelineUseCase.computeSprintSchedule(
                settings = settings,
                plan = plan,
                baseMillis = baseMillis,
                configuredEndMillis = settings.sprintEndTimeMillis,
                maxSlots = MAX_SPRINT_SLOTS,
            )

            if (sprintSchedule.effectiveEndMillis != settings.sprintEndTimeMillis) {
                settingsRepository.updateSprintConfig(
                    goalMl = settings.sprintGoalMl,
                    durationHours = settings.sprintDurationHours,
                    endTimeMillis = sprintSchedule.effectiveEndMillis,
                )
            }

            val triggers = sprintSchedule.triggerMillisList
            if (triggers.isEmpty()) {
                val nextDaily = buildDailyTimelineUseCase.computeNextTriggerMillis(
                    settings = settings.copy(reminderMode = ReminderMode.BIO),
                    baseMillis = baseMillis,
                )
                scheduleExactOrFallback(
                    requestCode = REQUEST_CODE_BIO,
                    triggerAtMillis = nextDaily,
                    suggestedMl = settings.selectedVolumeMl,
                    isTest = false,
                )
                settingsRepository.updateNextReminderTime(nextDaily)
                return
            }

            triggers.forEachIndexed { idx, triggerAt ->
                scheduleExactOrFallback(
                    requestCode = REQUEST_CODE_BASE + idx + 1,
                    triggerAtMillis = triggerAt,
                    suggestedMl = plan.doseMl,
                    isTest = false,
                )
            }
            settingsRepository.updateNextReminderTime(triggers.first())
        } else {
            val nextTrigger = buildDailyTimelineUseCase.computeNextTriggerMillis(
                settings = settings,
                baseMillis = baseMillis,
            )
            scheduleExactOrFallback(
                requestCode = REQUEST_CODE_BIO,
                triggerAtMillis = nextTrigger,
                suggestedMl = settings.selectedVolumeMl,
                isTest = false,
            )
            settingsRepository.updateNextReminderTime(nextTrigger)
        }
    }

    suspend fun scheduleSnooze(delayMinutes: Int = 10, suggestedMl: Int = 250) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleExactOrFallback(
            requestCode = REQUEST_CODE_SNOOZE,
            triggerAtMillis = triggerAt,
            suggestedMl = suggestedMl,
            isTest = false,
        )
        settingsRepository.updateNextReminderTime(triggerAt)
    }

    /**
     * 安排一次独立的倒计时实测真闹钟（默认 5 秒后触发）：
     * 使用专属 `REQUEST_CODE_TEST`，不会覆盖或打乱用户的正常饮水提醒计划。
     */
    fun scheduleTestReminderInSeconds(seconds: Int = 5, suggestedMl: Int = 250): Long {
        val triggerAt = System.currentTimeMillis() + seconds.coerceIn(2, 60) * 1_000L
        scheduleExactOrFallback(
            requestCode = REQUEST_CODE_TEST,
            triggerAtMillis = triggerAt,
            suggestedMl = suggestedMl,
            isTest = true,
        )
        return triggerAt
    }

    fun cancelAllAlarms() {
        cancelRegularAlarms()
        cancelByCode(REQUEST_CODE_TEST)
    }

    private fun cancelRegularAlarms() {
        cancelByCode(REQUEST_CODE_BIO)
        cancelByCode(REQUEST_CODE_SNOOZE)
        for (i in 1..MAX_SPRINT_SLOTS) {
            cancelByCode(REQUEST_CODE_BASE + i)
        }
    }

    private fun cancelByCode(code: Int) {
        val manager = alarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pi != null) {
            manager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExactOrFallback(
        requestCode: Int,
        triggerAtMillis: Long,
        suggestedMl: Int,
        isTest: Boolean,
    ) {
        val manager = alarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, suggestedMl)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        try {
            if (canExact) {
                // 使用 setAlarmClock 穿透深度息屏 Doze，确保息屏与锁屏 100% 准点唤醒
                val showIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE_SHOW_APP,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                manager.setAlarmClock(info, pi)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    companion object {
        private const val REQUEST_CODE_SHOW_APP = 2999
        private const val REQUEST_CODE_BIO = 3000
        private const val REQUEST_CODE_SNOOZE = 3001
        private const val REQUEST_CODE_TEST = 3002
        private const val REQUEST_CODE_BASE = 3010
        private const val MAX_SPRINT_SLOTS = 20
    }
}
