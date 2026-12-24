package com.xp.drink_anytime.reminder

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * 定时提醒、通知栏/手表快捷打卡与延迟贪睡广播中枢：
 * - 深度息屏唤醒时短暂持握 8 秒 `PARTIAL_WAKE_LOCK`，保证协程读库与发送穿戴/锁屏通知不被休眠截断；
 * - 测试闹钟（`EXTRA_IS_TEST = true`）不覆盖用户正常节律计划，便于随时熄屏演练。
 */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var hydrationRepository: HydrationRepository
    @Inject lateinit var buildDailyTimelineUseCase: BuildDailyTimelineUseCase
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var notificationHelper: ReminderNotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: ACTION_TRIGGER_REMINDER
        val suggestedMl = intent.getIntExtra(EXTRA_SUGGESTED_ML, 250).coerceIn(50, 1000)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        val pendingResult = goAsync()

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ClearWater:ReminderWake")?.apply {
                setReferenceCounted(false)
                acquire(8_000L)
            }
        }.getOrNull()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_TRIGGER_REMINDER -> {
                        val settings = settingsRepository.getSnapshot()
                        if (isTest || settings.reminderEnabled) {
                            // 响铃前二次硬门禁：非手动测试闹钟必须严格落在用户允许提醒的时间区间内且不在午休免打扰中，
                            // 彻底兜底一切系统延迟派发或冲刺跨夜闹钟，绝不在半夜打扰睡眠！
                            if (!isTest) {
                                val nowMillis = System.currentTimeMillis()
                                if (!buildDailyTimelineUseCase.isWithinAllowedWindow(settings, nowMillis, respectNoonQuiet = true)) {
                                    reminderScheduler.syncSchedule(baseMillis = nowMillis)
                                    HydrationWidgetUpdater.refreshAllBlocking(context)
                                    return@launch
                                }
                            }
                            val todayMl = queryTodayEffectiveMl()
                            // 锁屏或息屏时主动短暂点亮屏幕，避免 HyperOS 等系统仅发静默通知不亮屏
                            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            val isLockedOrOff = (pm?.isInteractive == false) || (km?.isKeyguardLocked == true)
                            if (isLockedOrOff) {
                                wakeScreenBriefly(pm)
                            }
                            notificationHelper.showHydrationReminder(
                                suggestedMl = suggestedMl,
                                settings = settings,
                                todayEffectiveMl = todayMl,
                                isTest = isTest,
                            )
                            // 统一由 ReminderSoundPlayer 播发用户自定义声音（系统音 / 本地音频 / 专属录音），
                            // 锁屏、亮屏均 100% 发声且与 ReminderActivity 自动互斥绝不双响！
                            if (settings.soundEnabled) {
                                ReminderSoundPlayer.play(context, settings)
                            }
                            // 锁屏/息屏时同时尝试直接拉起 ReminderActivity（兜底小米 HyperOS 剥离通知 fullscreenIntent 的场景；
                            // 一旦开启「锁屏显示」与「后台弹出界面」，100% 秒弹滑屏喝水页，且保留通知供手表同步）
                            if (isLockedOrOff) {
                                runCatching {
                                    val fullIntent = Intent(context, ReminderActivity::class.java).apply {
                                        putExtra(EXTRA_SUGGESTED_ML, suggestedMl)
                                        putExtra(EXTRA_IS_TEST, isTest)
                                        putExtra(EXTRA_FROM_NOTIFICATION, true)
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                Intent.FLAG_ACTIVITY_NO_USER_ACTION,
                                        )
                                    }
                                    context.startActivity(fullIntent)
                                }
                            }
                            // 正常提醒自动推进下一波；实测闹钟不打乱用户日常节奏
                            if (!isTest) {
                                reminderScheduler.syncSchedule()
                            }
                        }
                    }
                    ACTION_QUICK_DRINK -> {
                        ReminderSoundPlayer.stop()
                        notificationHelper.dismissReminderNotification()
                        hydrationRepository.addRecord(suggestedMl, DrinkType.WATER)
                        reminderScheduler.syncSchedule()
                        HydrationWidgetUpdater.refreshAllBlocking(context)
                    }
                    ACTION_SNOOZE_10M -> {
                        ReminderSoundPlayer.stop()
                        notificationHelper.dismissReminderNotification()
                        reminderScheduler.scheduleSnooze(delayMinutes = 10, suggestedMl = suggestedMl)
                        HydrationWidgetUpdater.refreshAllBlocking(context)
                    }
                }
            } finally {
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                pendingResult.finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly(pm: PowerManager?) {
        if (pm == null) return
        runCatching {
            val screenLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "ClearWater:ScreenWake",
            )
            screenLock.setReferenceCounted(false)
            screenLock.acquire(4_000L)
        }
    }

    private suspend fun queryTodayEffectiveMl(): Int {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return runCatching {
            hydrationRepository.observeRecordsSince(todayStart).first().sumOf { it.effectiveAmountMl }
        }.getOrDefault(0)
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.xp.drink_anytime.action.TRIGGER_REMINDER"
        const val ACTION_QUICK_DRINK = "com.xp.drink_anytime.action.QUICK_DRINK"
        const val ACTION_SNOOZE_10M = "com.xp.drink_anytime.action.SNOOZE_10M"
        const val EXTRA_SUGGESTED_ML = "extra_suggested_ml"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_FROM_NOTIFICATION = "extra_from_notification"
    }
}
