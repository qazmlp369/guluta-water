package com.xp.drink_anytime

import android.app.Application
import com.xp.drink_anytime.data.local.UserSettingsDataStore
import com.xp.drink_anytime.reminder.ReminderScheduler
import com.xp.drink_anytime.ui.components.StickerBitmapCache
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 冷启动零阻塞设计（对齐并超越 tally_book 启动策略）：
 * - Application.onCreate 绝不阻塞主线程，也绝不并发起 10+ 线程与主线程抢占 CPU 大核；
 * - 单一 IO 协程先极速将 DataStore 载入内存缓存，再温和预解码首屏可见的 6 张小贴纸；
 * - 次要养成/提醒贴纸与闹钟重排 IPC 均延后至首帧稳定后执行。
 */
@HiltAndroidApp
class ClearWaterApp : Application() {

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var settingsDataStore: UserSettingsDataStore

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 1. 先温和预读 DataStore 至内存缓存 + 解码首屏绝对可见的 6 张小贴纸（2 并发不抢大核）
        appScope.launch {
            runCatching { settingsDataStore.getSnapshot() }
            runCatching { StickerBitmapCache.prewarmAboveFoldStickers(this@ClearWaterApp) }
        }
        // 2. 首帧提交稳定后（+360ms）再低优先级预热其余养成与提醒贴纸
        appScope.launch {
            delay(360L)
            runCatching { StickerBitmapCache.prewarmSecondaryStickers(this@ClearWaterApp) }
        }
        // 3. 避开冷启动前 1.2 秒黄金首帧窗口再同步 AlarmManager 闹钟与桌面小组件
        appScope.launch {
            delay(1_200L)
            runCatching { reminderScheduler.syncSchedule() }
            runCatching { HydrationWidgetUpdater.refreshAllBlocking(this@ClearWaterApp) }
        }
    }
}
