package com.xp.drink_anytime.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.reminder.ReminderNotificationHelper
import com.xp.drink_anytime.reminder.ReminderScheduler
import com.xp.drink_anytime.reminder.ReminderSoundPlayer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 桌面快捷卡片按钮点击接收器：
 * 用户在桌面直接点击 `+150 ml` / `+250 ml`，后台瞬间写入 Room、顺延下一次提醒并刷新桌面卡片，无需打开 App。
 */
@AndroidEntryPoint
class HydrationWidgetReceiver : BroadcastReceiver() {

    @Inject lateinit var hydrationRepository: HydrationRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var notificationHelper: ReminderNotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_WIDGET_DRINK -> {
                        val ml = intent.getIntExtra(EXTRA_DRINK_ML, 250).coerceIn(10, 1000)
                        ReminderSoundPlayer.stop()
                        hydrationRepository.addRecord(ml, DrinkType.WATER)
                        notificationHelper.dismissReminderNotification()
                        reminderScheduler.syncSchedule()
                        HydrationWidgetUpdater.refreshAllBlocking(context)
                    }
                    ACTION_WIDGET_REFRESH -> {
                        HydrationWidgetUpdater.refreshAllBlocking(context)
                    }
                    ACTION_WIDGET_PINNED -> {
                        val label = intent.getStringExtra(EXTRA_WIDGET_LABEL) ?: "桌面喝水卡片"
                        HydrationWidgetUpdater.refreshAllBlocking(context)
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                context.applicationContext,
                                "已成功添加「$label」到桌面，直接点击即可记杯！",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_DRINK = "com.xp.drink_anytime.action.WIDGET_DRINK"
        const val ACTION_WIDGET_REFRESH = "com.xp.drink_anytime.action.WIDGET_REFRESH"
        const val ACTION_WIDGET_PINNED = "com.xp.drink_anytime.action.WIDGET_PINNED"
        const val EXTRA_DRINK_ML = "extra_drink_ml"
        const val EXTRA_WIDGET_LABEL = "extra_widget_label"
    }
}
