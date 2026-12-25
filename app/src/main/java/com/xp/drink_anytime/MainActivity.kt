package com.xp.drink_anytime

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.xp.drink_anytime.reminder.ReminderNotificationHelper
import com.xp.drink_anytime.reminder.ReminderSoundPlayer
import com.xp.drink_anytime.ui.components.WidgetStudioBridge
import com.xp.drink_anytime.ui.navigation.ClearWaterAppRoot
import com.xp.drink_anytime.ui.theme.ClearWaterTheme
import com.xp.drink_anytime.widget.HydrationWidgetStyle
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import com.xp.drink_anytime.widget.PinWidgetResult
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 咕噜獭唯一宿主 Activity：
 * - 主动向系统请求同分辨率下最高刷新率模式（120Hz / 144Hz），杜绝系统降频锁 60Hz；
 * - 根部零 Flow 订阅、零首帧二次重组，对齐日常账本极速冷启动壳结构；
 * - 承接长按桌面图标快捷方式（打开「桌面小卡片工坊」或一键添加「咕噜獭补水站 4×2」），
 *   彻底移除原生 AlertDialog，统一走柔彩绘本风 Compose 弹窗！
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var notificationHelper: ReminderNotificationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        requestHighestRefreshRate()
        handleWidgetShortcutIntent(intent)

        setContent {
            ClearWaterTheme {
                ClearWaterAppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetShortcutIntent(intent)
    }

    private fun handleWidgetShortcutIntent(incoming: Intent?) {
        when (incoming?.action) {
            ACTION_OPEN_HOME_FROM_REMINDER -> {
                incoming.action = null
                ReminderSoundPlayer.stop()
                notificationHelper.dismissReminderNotification()
                WidgetStudioBridge.navigateToHome()
            }
            ACTION_OPEN_WIDGET_STUDIO -> {
                incoming.action = null
                WidgetStudioBridge.openGallery()
            }
            ACTION_PIN_WIDGET_LARGE -> {
                incoming.action = null
                window.decorView.post {
                    val style = HydrationWidgetStyle.LARGE_4X2
                    val result = HydrationWidgetUpdater.requestPinWidget(this, style)
                    if (result != PinWidgetResult.REQUESTED) {
                        WidgetStudioBridge.showGuide(
                            style = style,
                            needXiaomiPermission = result == PinWidgetResult.NEED_XIAOMI_SHORTCUT_PERMISSION,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighestRefreshRate()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            requestHighestRefreshRate()
        }
    }

    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val targetDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        } ?: return
        val currentMode = targetDisplay.mode ?: return
        val bestMode = targetDisplay.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: return
        val attrs = window.attributes
        if (attrs.preferredDisplayModeId != bestMode.modeId || attrs.preferredRefreshRate != bestMode.refreshRate) {
            attrs.preferredDisplayModeId = bestMode.modeId
            attrs.preferredRefreshRate = bestMode.refreshRate
            window.attributes = attrs
        }
    }

    companion object {
        const val ACTION_OPEN_HOME_FROM_REMINDER = "com.xp.drink_anytime.action.OPEN_HOME_FROM_REMINDER"
        const val ACTION_OPEN_WIDGET_STUDIO = "com.xp.drink_anytime.action.OPEN_WIDGET_STUDIO"
        const val ACTION_PIN_WIDGET_LARGE = "com.xp.drink_anytime.action.PIN_WIDGET_LARGE"
    }
}
