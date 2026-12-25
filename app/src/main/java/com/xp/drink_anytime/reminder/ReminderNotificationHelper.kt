package com.xp.drink_anytime.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import androidx.core.app.NotificationCompat
import com.xp.drink_anytime.MainActivity
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.ui.components.mascotThumbnailDrawable
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全场景补水提醒通知中心（手机横幅 + 锁屏全屏弹窗 + 智能手表/智能手环蓝牙同步）：
 *
 * 穿戴设备（小米手环/手表、华为手环/手表、OPPO Watch、WearOS）兼容要点：
 * 1. 显式 `setLocalOnly(false)` + `setOnlyAlertOnce(false)`，确保每次提醒都透传至手表/手环并重新震动；
 * 2. 通过 `NotificationCompat.WearableExtender()` 注入独立腕上快捷操作，抬腕直接点击即可打卡或延迟；
 * 3. 标题与正文动态拼接当前进度与时间，防止运动健康类穿戴桥接 App 将连续两条相同内容当重复通知过滤；
 * 4. 锁屏 `ReminderActivity` 拉起时**绝不自动撤回本通知**，保障手环有充足时间同步震动，仅在用户确认后撤回。
 */
@Singleton
class ReminderNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val manager: NotificationManager?
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun showHydrationReminder(
        suggestedMl: Int,
        settings: UserSettings,
        todayEffectiveMl: Int = 0,
        isTest: Boolean = false,
    ): Boolean {
        if (!ReminderHealthInspector.isNotificationEnabled(context)) return false

        val channelId = ensureChannel(settings.vibrationEnabled)
        val safeMl = suggestedMl.coerceIn(10, 1000)
        val goalMl = settings.dailyGoalMl.coerceAtLeast(1)
        val remainMl = (goalMl - todayEffectiveMl).coerceAtLeast(0)
        val percent = ((todayEffectiveMl * 100f) / goalMl).toInt().coerceIn(0, 999)
        val mascotName = settings.mascot.displayName
        val isSprint = settings.reminderMode == ReminderMode.SPRINT && !isTest
        val accentColor = if (isSprint) 0xFFF97316.toInt() else 0xFF3B82F6.toInt()

        // 1. 亮屏玩手机时点击通知横幅 → 直接跳入 App 首页主界面（自动停声，绝不重复弹锁屏闹钟页！）
        val openMainIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_HOME_FROM_REMINDER
            putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, safeMl)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openMainPending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + 10,
            openMainIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        // 2. 仅在锁屏 / 息屏状态下作为 FullScreenIntent 全屏拉起滑屏提醒页
        val fullScreenIntent = Intent(context, ReminderActivity::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, safeMl)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
            putExtra(ReminderReceiver.EXTRA_FROM_NOTIFICATION, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            fullScreenIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val drinkNowIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_QUICK_DRINK
            putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, safeMl)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
        }
        val drinkNowPending = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 1,
            drinkNowIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_10M
            putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, safeMl)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 2,
            snoozeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val titlePrefix = if (isTest) "【测试】" else ""
        val title = if (isSprint) {
            "${titlePrefix}🔥 冲刺补水 · 本次 ${safeMl}ml"
        } else {
            "${titlePrefix}💧 该喝水啦 · 建议 ${safeMl}ml"
        }
        val shortText = if (remainMl > 0) {
            "${mascotName}喊你小口慢饮 · 今日已喝 $todayEffectiveMl/${goalMl}ml（还差 ${remainMl}ml）"
        } else {
            "${mascotName}为你点赞 · 今日已达标（${todayEffectiveMl}ml），保持轻盈补水"
        }

        val largeIcon = createCircularMascotBadge(settings.mascot.species, isSprint)

        val drinkAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            "已喝 ${safeMl}ml",
            drinkNowPending,
        ).setShowsUserInterface(false).build()

        val snoozeAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            "10分钟后再喊",
            snoozePending,
        ).setShowsUserInterface(false).build()

        // 智能手表 / WearOS 专属穿戴扩展：抬腕直接点按一键打卡或延迟
        val wearableExtender = NotificationCompat.WearableExtender()
            .addAction(drinkAction)
            .addAction(snoozeAction)
            .setContentIntentAvailableOffline(true)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(shortText)
            )
            .setSubText("今日 ${percent}%")
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setLocalOnly(false)
            .setOnlyAlertOnce(false)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openMainPending)
            .setFullScreenIntent(fullScreenPending, true)
            .addAction(drinkAction)
            .addAction(snoozeAction)
            .extend(wearableExtender)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            var defaults = Notification.DEFAULT_LIGHTS
            if (settings.vibrationEnabled) defaults = defaults or Notification.DEFAULT_VIBRATE
            builder.setDefaults(defaults)
        }

        // 先清理同 ID 的历史滞留通知，确保每次到点/测试都能重新触发响铃、亮屏与手环震动
        manager?.cancel(NOTIFICATION_ID)
        manager?.notify(NOTIFICATION_ID, builder.build())
        return true
    }

    fun dismissReminderNotification() {
        manager?.cancel(NOTIFICATION_ID)
    }

    /**
     * 生成精致圆形柔彩萌宠徽章作为通知右侧 LargeIcon：
     * 柔彩圆底（日常冰蓝 / 冲刺暖杏）+ 细描边 + 居中等比手绘萌宠，在亮屏横幅与深浅色通知栏中自然高级。
     */
    private fun createCircularMascotBadge(species: MascotSpecies, isSprint: Boolean): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        val raw = BitmapFactory.decodeResource(context.resources, mascotThumbnailDrawable(species), opts)
            ?: return@runCatching null
        val size = 144
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val cx = size / 2f
        val cy = size / 2f
        val radius = size / 2f - 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSprint) 0xFFFFEFE3.toInt() else 0xFFEBF3FF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius, bgPaint)

        val clipPath = Path().apply { addCircle(cx, cy, radius - 3f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        val inset = size * 0.12f
        val avail = size - inset * 2f
        val scale = minOf(avail / raw.width.coerceAtLeast(1), avail / raw.height.coerceAtLeast(1))
        val drawW = raw.width * scale
        val drawH = raw.height * scale
        val left = (size - drawW) / 2f
        val top = (size - drawH) / 2f
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(raw, null, RectF(left, top, left + drawW, top + drawH), bmpPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSprint) 0xFFFDC8A1.toInt() else 0xFFC5DCFD.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawCircle(cx, cy, radius - 1.5f, borderPaint)
        raw.recycle()
        output
    }.getOrNull()

    /**
     * 高优提醒通知通道（v3）：
     * - 负责手机横幅、锁屏可见、震动与智能手表/手环蓝牙同步；
     * - 通道本身保持静音，提醒声音统一交由 [ReminderSoundPlayer] 播放（支持系统铃声/本地音频/专属录音），
     *   彻底消除国产机锁屏切页吞声或双响铃重影！
     */
    private fun ensureChannel(vibration: Boolean): String {
        val channelId = "clearwater_reminder_v3_${if (vibration) "v" else "n"}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            cleanupLegacyChannelsOnce()
            val existing = manager?.getNotificationChannel(channelId)
            if (existing == null) {
                val label = if (vibration) {
                    "喝水提醒（高优震动 · 支持锁屏与手表）"
                } else {
                    "喝水提醒（轻柔横幅 · 支持锁屏与手表）"
                }
                val channel = NotificationChannel(
                    channelId,
                    label,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "准点喝水提醒、锁屏滑屏打卡与智能手表/手环同步通知"
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    enableLights(true)
                    setBypassDnd(false)
                    enableVibration(vibration)
                    if (vibration) {
                        vibrationPattern = longArrayOf(0, 220, 140, 220)
                    }
                    setSound(null, null)
                }
                manager?.createNotificationChannel(channel)
            }
        }
        return channelId
    }

    /** 一次性清理历史版本残留的旧通知渠道，保持系统通知设置页整洁无重名项。 */
    fun cleanupLegacyChannelsOnce() {
        if (legacyChannelsCleaned || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        legacyChannelsCleaned = true
        val nm = manager ?: return
        for (legacyId in LEGACY_CHANNEL_IDS) {
            runCatching { nm.deleteNotificationChannel(legacyId) }
        }
    }

    companion object {
        const val NOTIFICATION_ID = 4096

        @Volatile
        private var legacyChannelsCleaned: Boolean = false

        private val LEGACY_CHANNEL_IDS = listOf(
            "clearwater_tide_s_v",
            "clearwater_tide_s_n",
            "clearwater_tide_m_v",
            "clearwater_tide_m_n",
            "clearwater_reminder_v2_s_v",
            "clearwater_reminder_v2_s_n",
            "clearwater_reminder_v2_m_v",
            "clearwater_reminder_v2_m_n",
        )
    }
}
