package com.xp.drink_anytime.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * 全安卓通用提醒系统健康体检状态：
 * - 覆盖 Android 标准 4 项核心权限（通知 / 精准闹钟 / 锁屏全屏弹窗 / 电池防杀后台）；
 * - 结合 [DeviceRomFamily] 自动适配小米 HyperOS、OPPO ColorOS、vivo OriginOS、华为/荣耀鸿蒙及原生 Android。
 */
@Immutable
data class ReminderHealthStatus(
    val notificationGranted: Boolean = true,
    val exactAlarmGranted: Boolean = true,
    val fullScreenIntentGranted: Boolean = true,
    val ignoringBatteryOpt: Boolean = true,
    val romFamily: DeviceRomFamily = DeviceRomFamily.GENERIC_ANDROID,
    val romExtraPermissionGranted: Boolean = true,
) {
    val showRomExtraEntry: Boolean
        get() = romFamily.needsSpecialRomPermissionCheck

    /** 仅对系统提供可编程检测接口的 ROM（如小米 OP 10020/10021）将其计入红灯项；其他 ROM 展示为一键保障入口。 */
    val allGreen: Boolean
        get() = notificationGranted &&
            exactAlarmGranted &&
            fullScreenIntentGranted &&
            ignoringBatteryOpt &&
            (romFamily != DeviceRomFamily.XIAOMI_HYPEROS || romExtraPermissionGranted)

    val issueCount: Int
        get() = buildList {
            add(notificationGranted)
            add(exactAlarmGranted)
            add(fullScreenIntentGranted)
            add(ignoringBatteryOpt)
            if (romFamily == DeviceRomFamily.XIAOMI_HYPEROS) add(romExtraPermissionGranted)
        }.count { !it }
}

object ReminderHealthInspector {

    private const val MIUI_OP_INSTALL_SHORTCUT = 10017
    private const val MIUI_OP_SHOW_WHEN_LOCKED = 10020
    private const val MIUI_OP_BACKGROUND_START_ACTIVITY = 10021

    fun isXiaomiOrRedmi(): Boolean = DeviceRomAdapter.currentRom() == DeviceRomFamily.XIAOMI_HYPEROS

    fun inspect(context: Context): ReminderHealthStatus {
        val notifOk = isNotificationEnabled(context)
        val exactOk = isExactAlarmGranted(context)
        val fullScreenOk = isFullScreenIntentGranted(context)
        val batteryOk = isIgnoringBatteryOptimizations(context)
        val rom = DeviceRomAdapter.currentRom()
        val romExtraOk = when (rom) {
            DeviceRomFamily.XIAOMI_HYPEROS -> isXiaomiLockscreenAndBgPopupGranted(context)
            else -> batteryOk && fullScreenOk
        }
        return ReminderHealthStatus(
            notificationGranted = notifOk,
            exactAlarmGranted = exactOk,
            fullScreenIntentGranted = fullScreenOk,
            ignoringBatteryOpt = batteryOk,
            romFamily = rom,
            romExtraPermissionGranted = romExtraOk,
        )
    }

    fun isNotificationEnabled(context: Context): Boolean {
        val runtimeOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun isExactAlarmGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    fun isFullScreenIntentGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.canUseFullScreenIntent()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * 检查小米 MIUI / HyperOS 的「桌面快捷方式(10017)」权限。
     * 非小米设备直接返回 true，走标准 Android `requestPinAppWidget()`。
     */
    fun isXiaomiDesktopShortcutGranted(context: Context): Boolean {
        if (!isXiaomiOrRedmi()) return true
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
        return checkMiuiOp(appOps, context.packageName, MIUI_OP_INSTALL_SHORTCUT)
    }

    /**
     * 检查小米 MIUI / HyperOS 的「锁屏显示(10020)」与「后台弹出界面(10021)」权限。
     */
    fun isXiaomiLockscreenAndBgPopupGranted(context: Context): Boolean {
        if (!isXiaomiOrRedmi()) return true
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
        val showWhenLocked = checkMiuiOp(appOps, context.packageName, MIUI_OP_SHOW_WHEN_LOCKED)
        val bgStart = checkMiuiOp(appOps, context.packageName, MIUI_OP_BACKGROUND_START_ACTIVITY)
        return showWhenLocked && bgStart
    }

    private fun checkMiuiOp(appOps: AppOpsManager, pkg: String, opCode: Int): Boolean {
        return runCatching {
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val mode = method.invoke(appOps, opCode, Process.myUid(), pkg) as? Int
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            appDetailsIntent(context)
        }
        launchSafely(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appDetailsIntent(context)
        }
        launchSafely(context, intent)
    }

    fun openFullScreenIntentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            openNotificationSettingsIntent(context)
        }
        launchSafely(context, intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        val launched = runCatching {
            context.startActivity(directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (!launched) {
            launchSafely(context, appDetailsIntent(context))
        }
    }

    /** 按当前手机品牌直达对应 ROM 专属权限管理页（小米 / OPPO / vivo / 华为 / 荣耀 / 原生）。 */
    fun openRomPermissionSettings(context: Context) {
        DeviceRomAdapter.openRomPermissionPage(context)
    }

    fun openAppDetailsSettings(context: Context) {
        launchSafely(context, appDetailsIntent(context))
    }

    private fun openNotificationSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            appDetailsIntent(context)
        }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    private fun launchSafely(context: Context, intent: Intent) {
        val ok = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching {
                context.startActivity(appDetailsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
