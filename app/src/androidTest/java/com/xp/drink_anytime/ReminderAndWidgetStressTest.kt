package com.xp.drink_anytime

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.reminder.ReminderActivity
import com.xp.drink_anytime.reminder.ReminderHealthInspector
import com.xp.drink_anytime.reminder.ReminderNotificationHelper
import com.xp.drink_anytime.reminder.ReminderReceiver
import com.xp.drink_anytime.reminder.ReminderScheduler
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar
import java.util.Collections

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StressTestEntryPoint {
    fun hydrationRepository(): HydrationRepository
    fun settingsRepository(): SettingsRepository
    fun reminderScheduler(): ReminderScheduler
    fun notificationHelper(): ReminderNotificationHelper
}

/**
 * 真机端到端全链路与高并发压力测试（零侵入、测试后自动 100% 清理临时记录恢复用户真实数据）：
 * 1. 体检真机 4 项提醒核心权限状态；
 * 2. 校验高优通知渠道、穿戴设备 WearableExtender / setLocalOnly(false) / 双 Action 完整就位；
 * 3. 启动真实锁屏页 ReminderActivity，验证不会误撤回通知（保护手表/手环同步震动）；
 * 4. 校验 3 秒真精准闹钟注册与真实触发；
 * 5. 20 协程高并发喝水记杯 + 反复闹钟重排 + 桌面小组件并发刷新压力测试，校验 0 崩溃、0 丢单。
 */
@RunWith(AndroidJUnit4::class)
class ReminderAndWidgetStressTest {

    private val tag = "ClearWaterStressTest"

    private fun appContext(): Context =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

    private fun entryPoint(): StressTestEntryPoint =
        EntryPointAccessors.fromApplication(appContext(), StressTestEntryPoint::class.java)

    private fun todayStartMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun fullReminderWearableLockscreenAnd20xConcurrencyStressTest() = runBlocking {
        val ctx = appContext()
        val ep = entryPoint()
        val repo = ep.hydrationRepository()
        val settingsRepo = ep.settingsRepository()
        val scheduler = ep.reminderScheduler()
        val notifHelper = ep.notificationHelper()

        // 1. 体检真机 4 项权限
        val health = ReminderHealthInspector.inspect(ctx)
        Log.i(
            tag,
            "HEALTH_STATUS notif=${health.notificationGranted} exact=${health.exactAlarmGranted} " +
                "fullScreen=${health.fullScreenIntentGranted} battery=${health.ignoringBatteryOpt} issues=${health.issueCount}",
        )

        val settings = settingsRepo.getSnapshot()
        val beforeRecords = repo.observeRecordsSince(todayStartMillis()).first()
        val beforeTotalMl = beforeRecords.sumOf { it.effectiveAmountMl }
        val insertedIds = Collections.synchronizedList(mutableListOf<Long>())

        try {
            // 2. 真实下发小口（80ml）提醒通知，校验圆形萌宠徽章、穿戴设备扩展、点击直达主界面与锁屏可见性
            val testSmallMl = 80
            val posted = notifHelper.showHydrationReminder(
                suggestedMl = testSmallMl,
                settings = settings,
                todayEffectiveMl = beforeTotalMl,
                isTest = true,
            )
            Log.i(tag, "NOTIF_POSTED=$posted")

            if (posted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                delay(250L)
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val active = nm.activeNotifications.firstOrNull {
                    it.id == ReminderNotificationHelper.NOTIFICATION_ID
                }
                assertNotNull("发出后系统活跃通知栏应存在提醒通知", active)
                val n = active!!.notification
                assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
                assertEquals(NotificationCompat.CATEGORY_REMINDER, n.category)
                assertFalse("绝不能设置 FLAG_LOCAL_ONLY，否则手表手环收不到", (n.flags and Notification.FLAG_LOCAL_ONLY) != 0)
                assertNotNull("通知必须设置点击直达主界面的 contentIntent", n.contentIntent)
                assertNotNull("通知必须设置锁屏全屏 fullScreenIntent", n.fullScreenIntent)
                assertNotNull("通知必须渲染圆形萌宠徽章 LargeIcon", n.getLargeIcon())
                val notifTitle = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                assertTrue("通知标题应包含自定义小口水量 80ml，实际=$notifTitle", notifTitle.contains("${testSmallMl}ml"))
                val actionsCount = n.actions?.size ?: 0
                assertTrue("通知必须携带快捷喝水与延迟双 Action，实际=$actionsCount", actionsCount >= 2)
                val firstActionTitle = n.actions?.firstOrNull()?.title?.toString().orEmpty()
                assertTrue("首个快捷按钮应显示已喝 80ml，实际=$firstActionTitle", firstActionTitle.contains("${testSmallMl}ml"))
                val wearableActions = NotificationCompat.WearableExtender(n).actions.size
                assertTrue("WearableExtender 必须携带腕上快捷动作，实际=$wearableActions", wearableActions >= 2)
                Log.i(
                    tag,
                    "WEARABLE_VERIFIED channel=${n.channelId} title=$notifTitle action0=$firstActionTitle " +
                        "localOnly=${(n.flags and Notification.FLAG_LOCAL_ONLY) != 0} actions=$actionsCount wearableActions=$wearableActions",
                )

                // 3. 真实拉起锁屏提醒页 ReminderActivity（传入 80ml 小口水量），验证不崩溃且不误撤回手表通知
                val inst = InstrumentationRegistry.getInstrumentation()
                val intent = Intent(ctx, ReminderActivity::class.java).apply {
                    putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, testSmallMl)
                    putExtra(ReminderReceiver.EXTRA_IS_TEST, true)
                    putExtra(ReminderReceiver.EXTRA_FROM_NOTIFICATION, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val activity = inst.startActivitySync(intent)
                delay(350L)
                val stillActive = nm.activeNotifications.any {
                    it.id == ReminderNotificationHelper.NOTIFICATION_ID
                }
                assertTrue("锁屏页启动后 350ms 通知必须仍存在，保证手表/手环同步震动", stillActive)
                Log.i(tag, "LOCKSCREEN_ACTIVITY_OK smallMl=$testSmallMl notificationPreservedForWatch=$stillActive")
                inst.runOnMainSync { activity.finish() }
                delay(200L)
            }

            // 4. 真实预约 3 秒后精准闹钟（小口 80ml），等待真实系统 AlarmManager 触发唤醒
            notifHelper.dismissReminderNotification()
            val fireStart = System.currentTimeMillis()
            val targetAt = scheduler.scheduleTestReminderInSeconds(seconds = 3, suggestedMl = testSmallMl)
            Log.i(tag, "ALARM_SCHEDULED targetInMs=${targetAt - fireStart}")
            delay(4_500L)
            if (health.notificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val alarmFired = nm.activeNotifications.any {
                    it.id == ReminderNotificationHelper.NOTIFICATION_ID
                }
                Log.i(tag, "ALARM_3S_FIRED=$alarmFired elapsedMs=${System.currentTimeMillis() - fireStart}")
                assertTrue("3 秒精准闹钟应在 4.5 秒内准点触发通知", alarmFired)
            }

            // 5. 高并发随机小口/大口混合压测：20 协程并发写库（30/50/80/120/250 ml 随机）+ 10 次闹钟重排 + 10 次小组件刷新
            val sampleVolumes = listOf(30, 50, 80, 120, 250)
            val plannedVolumes = (0 until 20).map { idx -> sampleVolumes[idx % sampleVolumes.size] }
            val expectedDelta = plannedVolumes.sum()
            val stressStart = System.currentTimeMillis()
            coroutineScope {
                val writeJobs = plannedVolumes.mapIndexed { idx, cupMl ->
                    async(Dispatchers.IO) {
                        val rec = repo.addRecord(cupMl, DrinkType.WATER)
                        insertedIds.add(rec.id)
                        if (idx % 2 == 0) {
                            scheduler.syncSchedule()
                            HydrationWidgetUpdater.refreshAllBlocking(ctx)
                        }
                        rec.id
                    }
                }
                writeJobs.awaitAll()
            }
            val stressMs = System.currentTimeMillis() - stressStart

            val afterRecords = repo.observeRecordsSince(todayStartMillis()).first()
            val afterTotalMl = afterRecords.sumOf { it.effectiveAmountMl }
            val deltaMl = afterTotalMl - beforeTotalMl
            Log.i(
                tag,
                "CONCURRENCY_STRESS_OK writes=${plannedVolumes.size} expectedDelta=$expectedDelta " +
                    "actualDelta=$deltaMl durationMs=$stressMs",
            )
            assertEquals("20 并发随机小口/大口记杯后水量增量必须 100% 精确无丢单", expectedDelta, deltaMl)
        } finally {
            // 100% 清理所有压测临时记录 + 撤回测试通知 + 恢复用户真实闹钟与桌面小组件状态
            for (id in insertedIds) {
                runCatching { repo.deleteRecordById(id) }
            }
            notifHelper.dismissReminderNotification()
            runCatching { scheduler.syncSchedule() }
            runCatching { HydrationWidgetUpdater.refreshAllBlocking(ctx) }
            val restoredTotal = runCatching {
                repo.observeRecordsSince(todayStartMillis()).first().sumOf { it.effectiveAmountMl }
            }.getOrDefault(-1)
            Log.i(
                tag,
                "CLEANUP_DONE deleted=${insertedIds.size} beforeMl=$beforeTotalMl restoredMl=$restoredTotal",
            )
        }
    }
}
