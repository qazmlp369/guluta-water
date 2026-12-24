package com.xp.drink_anytime.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 4×1「桌面秒喝栏」薰衣草柔雾单行双档快捷条 Provider。 */
class HydrationBar4x1WidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "miui.appwidget.action.APPWIDGET_UPDATE") {
            refresh(context)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refresh(context)
    }

    private fun refresh(context: Context) {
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
