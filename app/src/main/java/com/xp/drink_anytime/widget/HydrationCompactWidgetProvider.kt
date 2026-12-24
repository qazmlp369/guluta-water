package com.xp.drink_anytime.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 2×2 咕噜獭迷你萌宠桌面打卡卡片 Provider（萌宠成长 + 百分比进度 + 单键秒记，兼容小米曝光刷新）。 */
class HydrationCompactWidgetProvider : AppWidgetProvider() {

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
