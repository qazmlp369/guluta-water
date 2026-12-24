package com.xp.drink_anytime.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 4×2 咕噜獭柔彩仪表桌面卡片 Provider（萌宠成长 + 进度条 + 下次提醒 + 双档一键打卡，兼容小米曝光刷新）。 */
class HydrationLargeWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "miui.appwidget.action.APPWIDGET_UPDATE") {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    HydrationWidgetUpdater.refreshAllBlocking(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                HydrationWidgetUpdater.refreshAllBlocking(context)
            } finally {
                pending.finish()
            }
        }
    }
}
