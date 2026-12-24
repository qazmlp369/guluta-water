package com.xp.drink_anytime.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import com.xp.drink_anytime.MainActivity
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.reminder.ReminderHealthInspector
import com.xp.drink_anytime.ui.components.growthStageIndex
import com.xp.drink_anytime.ui.components.mascotStageDrawable
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
interface HydrationWidgetEntryPoint {
    fun hydrationRepository(): HydrationRepository
    fun settingsRepository(): SettingsRepository
    fun buildDailyTimelineUseCase(): BuildDailyTimelineUseCase
}

/**
 * 咕噜獭 5 款全尺寸多彩桌面快捷打卡卡片家族（全安卓品牌通用）。
 */
enum class HydrationWidgetStyle(
    val sizeBadge: String,
    val title: String,
    val subtitle: String,
    val providerClass: Class<*>,
    val pinRequestCode: Int,
) {
    LARGE_4X2(
        sizeBadge = "4×2",
        title = "咕噜獭补水站",
        subtitle = "云雾三彩全能卡 · 进度、提醒与双档秒记",
        providerClass = HydrationLargeWidgetProvider::class.java,
        pinRequestCode = 5110,
    ),
    BAR_4X1(
        sizeBadge = "4×1",
        title = "桌面秒喝栏",
        subtitle = "薰衣草柔雾宽条 · 单行自带双档记杯",
        providerClass = HydrationBar4x1WidgetProvider::class.java,
        pinRequestCode = 5111,
    ),
    COMPACT_2X2(
        sizeBadge = "2×2",
        title = "小獭养成盒",
        subtitle = "冰川晴空方卡 · 萌宠陪伴与进度条",
        providerClass = HydrationCompactWidgetProvider::class.java,
        pinRequestCode = 5112,
    ),
    PILL_2X1(
        sizeBadge = "2×1",
        title = "元气补水条",
        subtitle = "暖杏蜜桃迷你条 · 仅占 1 行超省空间",
        providerClass = HydrationPill2x1WidgetProvider::class.java,
        pinRequestCode = 5113,
    ),
    VERTICAL_1X2(
        sizeBadge = "1×2",
        title = "竖屏萌宠杯",
        subtitle = "薄荷嫩芽竖卡 · 填补桌面侧边单列空位",
        providerClass = HydrationVertical1x2WidgetProvider::class.java,
        pinRequestCode = 5114,
    ),
}

enum class PinWidgetResult {
    /** 已成功向桌面发出添加请求（原生浮层已弹出或已落桌）。 */
    REQUESTED,
    /** 小米 HyperOS 拦截了 `MIUIOP(10017)`（桌面快捷方式），需弹窗引导开启或双指捏合添加。 */
    NEED_XIAOMI_SHORTCUT_PERMISSION,
    /** 当前桌面不支持代码直添，需引导用户按品牌桌面手势手动添加。 */
    UNSUPPORTED_MANUAL_REQUIRED,
}

/**
 * 桌面快捷卡片统一刷新引擎（全 5 款尺寸同步联动，未放置任何卡片时 0ms 短路返回）。
 */
object HydrationWidgetUpdater {

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        widgetScope.launch {
            runCatching { refreshAllBlocking(appContext) }
        }
    }

    /**
     * 全安卓通用一键钉选卡片到桌面（支持 5 款任意尺寸）：
     * - 小米/红米设备先检测 `MIUIOP(10017)` 防止被系统静默吃掉；
     * - OPPO/vivo/华为/荣耀/三星/原生 Android 全部走标准 `AppWidgetManager.requestPinAppWidget()`。
     */
    fun requestPinWidget(context: Context, style: HydrationWidgetStyle): PinWidgetResult {
        if (!ReminderHealthInspector.isXiaomiDesktopShortcutGranted(context)) {
            return PinWidgetResult.NEED_XIAOMI_SHORTCUT_PERMISSION
        }
        val label = "${style.title}（${style.sizeBadge}）"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = AppWidgetManager.getInstance(context)
            if (manager.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(context, style.providerClass)
                val pinnedIntent = Intent(context, HydrationWidgetReceiver::class.java).apply {
                    action = HydrationWidgetReceiver.ACTION_WIDGET_PINNED
                    putExtra(HydrationWidgetReceiver.EXTRA_WIDGET_LABEL, label)
                }
                val callbackPi = PendingIntent.getBroadcast(
                    context,
                    style.pinRequestCode,
                    pinnedIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val requested = runCatching {
                    manager.requestPinAppWidget(provider, null, callbackPi)
                }.getOrDefault(false)
                if (requested) {
                    Toast.makeText(
                        context,
                        "正在添加「$label」到桌面…",
                        Toast.LENGTH_SHORT,
                    ).show()
                    refreshAllAsync(context)
                    return PinWidgetResult.REQUESTED
                }
            }
        }
        return PinWidgetResult.UNSUPPORTED_MANUAL_REQUIRED
    }

    suspend fun refreshAllBlocking(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val largeIds = manager.getAppWidgetIds(ComponentName(appContext, HydrationLargeWidgetProvider::class.java))
        val bar4x1Ids = manager.getAppWidgetIds(ComponentName(appContext, HydrationBar4x1WidgetProvider::class.java))
        val compactIds = manager.getAppWidgetIds(ComponentName(appContext, HydrationCompactWidgetProvider::class.java))
        val pill2x1Ids = manager.getAppWidgetIds(ComponentName(appContext, HydrationPill2x1WidgetProvider::class.java))
        val vertical1x2Ids = manager.getAppWidgetIds(ComponentName(appContext, HydrationVertical1x2WidgetProvider::class.java))

        if (largeIds.isEmpty() && bar4x1Ids.isEmpty() && compactIds.isEmpty() &&
            pill2x1Ids.isEmpty() && vertical1x2Ids.isEmpty()
        ) {
            return
        }

        val ep = EntryPointAccessors.fromApplication(appContext, HydrationWidgetEntryPoint::class.java)
        val settings = ep.settingsRepository().getSnapshot()

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayMl = runCatching {
            ep.hydrationRepository().observeRecordsSince(todayStart).first().sumOf { it.effectiveAmountMl }
        }.getOrDefault(0)

        val goalMl = settings.dailyGoalMl.coerceAtLeast(1)
        val remainMl = (goalMl - todayMl).coerceAtLeast(0)
        val percent = ((todayMl * 100f) / goalMl).toInt().coerceIn(0, 999)
        val progress = percent.coerceIn(0, 100)
        val stage = growthStageIndex(percent)
        val mascotRes = mascotStageDrawable(settings.mascot.species, stage)
        val smallMl = settings.quickCupVolumes.getOrElse(0) { 150 }
        val primaryMl = settings.quickCupVolumes.getOrElse(1) { 250 }

        val remainHint = if (remainMl == 0) {
            "太棒了！今日补水目标已达成"
        } else {
            "距今日目标还差 $remainMl ml"
        }

        val nextRemindText = if (!settings.reminderEnabled) {
            "提醒已静音"
        } else {
            val now = System.currentTimeMillis()
            val target = if (settings.nextReminderTimeMillis > now) {
                settings.nextReminderTimeMillis
            } else {
                ep.buildDailyTimelineUseCase().computeNextTriggerMillis(settings, now)
            }
            "${SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(target))} 提醒"
        }

        val openAppPi = createOpenAppPendingIntent(appContext)
        val smallDrinkPi = createDrinkPendingIntent(appContext, REQUEST_CODE_SMALL, smallMl)
        val primaryDrinkPi = createDrinkPendingIntent(appContext, REQUEST_CODE_PRIMARY, primaryMl)

        // 1. 4×2 咕噜獭补水站
        if (largeIds.isNotEmpty()) {
            val views = RemoteViews(appContext.packageName, R.layout.widget_hydration_large).apply {
                setImageViewResource(R.id.widget_mascot_image, mascotRes)
                setTextViewText(R.id.widget_title, "咕噜獭补水站 · ${settings.mascot.displayName}")
                setTextViewText(R.id.widget_percent_badge, "$percent%")
                setTextViewText(R.id.widget_current_ml, todayMl.toString())
                setTextViewText(R.id.widget_goal_ml, "/ $goalMl ml")
                setTextViewText(R.id.widget_remain_hint, remainHint)
                setTextViewText(R.id.widget_next_remind, nextRemindText)
                setProgressBar(R.id.widget_progress, 100, progress, false)
                setTextViewText(R.id.widget_btn_small, "+$smallMl ml · 小口")
                setTextViewText(R.id.widget_btn_primary, "+$primaryMl ml · 喝一杯")

                setOnClickPendingIntent(R.id.widget_header_area, openAppPi)
                setOnClickPendingIntent(R.id.widget_btn_small, smallDrinkPi)
                setOnClickPendingIntent(R.id.widget_btn_primary, primaryDrinkPi)
            }
            for (id in largeIds) manager.updateAppWidget(id, views)
        }

        // 2. 4×1 桌面秒喝栏
        if (bar4x1Ids.isNotEmpty()) {
            val views = RemoteViews(appContext.packageName, R.layout.widget_hydration_bar_4x1).apply {
                setImageViewResource(R.id.widget_b4x1_mascot, mascotRes)
                setTextViewText(R.id.widget_b4x1_ml, "$todayMl / ${goalMl}ml")
                setTextViewText(R.id.widget_b4x1_percent, "$percent%")
                setProgressBar(R.id.widget_b4x1_progress, 100, progress, false)
                setTextViewText(R.id.widget_b4x1_btn_small, "+$smallMl")
                setTextViewText(R.id.widget_b4x1_btn_primary, "+$primaryMl")

                setOnClickPendingIntent(R.id.widget_b4x1_header, openAppPi)
                setOnClickPendingIntent(R.id.widget_b4x1_btn_small, smallDrinkPi)
                setOnClickPendingIntent(R.id.widget_b4x1_btn_primary, primaryDrinkPi)
            }
            for (id in bar4x1Ids) manager.updateAppWidget(id, views)
        }

        // 3. 2×2 小獭养成盒
        if (compactIds.isNotEmpty()) {
            val views = RemoteViews(appContext.packageName, R.layout.widget_hydration_compact).apply {
                setImageViewResource(R.id.widget_compact_mascot, mascotRes)
                setTextViewText(R.id.widget_compact_percent, "$percent%")
                setTextViewText(R.id.widget_compact_ml, "$todayMl / ${goalMl}ml")
                setProgressBar(R.id.widget_compact_progress, 100, progress, false)
                setTextViewText(R.id.widget_compact_btn, "+$primaryMl ml · 喝水")

                setOnClickPendingIntent(R.id.widget_compact_header, openAppPi)
                setOnClickPendingIntent(R.id.widget_compact_btn, primaryDrinkPi)
            }
            for (id in compactIds) manager.updateAppWidget(id, views)
        }

        // 4. 2×1 元气补水条
        if (pill2x1Ids.isNotEmpty()) {
            val views = RemoteViews(appContext.packageName, R.layout.widget_hydration_pill_2x1).apply {
                setImageViewResource(R.id.widget_p2x1_mascot, mascotRes)
                setTextViewText(R.id.widget_p2x1_percent, "$percent%")
                setTextViewText(R.id.widget_p2x1_ml, "${todayMl}ml")
                setTextViewText(R.id.widget_p2x1_btn, "+$primaryMl")

                setOnClickPendingIntent(R.id.widget_p2x1_header, openAppPi)
                setOnClickPendingIntent(R.id.widget_p2x1_btn, primaryDrinkPi)
            }
            for (id in pill2x1Ids) manager.updateAppWidget(id, views)
        }

        // 5. 1×2 竖屏萌宠杯
        if (vertical1x2Ids.isNotEmpty()) {
            val views = RemoteViews(appContext.packageName, R.layout.widget_hydration_vertical_1x2).apply {
                setImageViewResource(R.id.widget_v1x2_mascot, mascotRes)
                setTextViewText(R.id.widget_v1x2_percent, "$percent%")
                setTextViewText(R.id.widget_v1x2_ml, "${todayMl}ml")
                setTextViewText(R.id.widget_v1x2_btn, "+$primaryMl")

                setOnClickPendingIntent(R.id.widget_v1x2_header, openAppPi)
                setOnClickPendingIntent(R.id.widget_v1x2_btn, primaryDrinkPi)
            }
            for (id in vertical1x2Ids) manager.updateAppWidget(id, views)
        }
    }

    private fun createOpenAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun createDrinkPendingIntent(context: Context, requestCode: Int, ml: Int): PendingIntent {
        val intent = Intent(context, HydrationWidgetReceiver::class.java).apply {
            action = HydrationWidgetReceiver.ACTION_WIDGET_DRINK
            putExtra(HydrationWidgetReceiver.EXTRA_DRINK_ML, ml)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private const val REQUEST_CODE_OPEN_APP = 5100
    private const val REQUEST_CODE_SMALL = 5101
    private const val REQUEST_CODE_PRIMARY = 5102
}
