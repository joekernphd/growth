package com.pulsecheck.goals.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.launch

class ConfirmTimeoutReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            ConfirmTimeoutScheduler.EXTRA_APP_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        val app = context.applicationContext as PulseCheckApplication
        app.applicationScope.launch {
            try {
                ConfirmTimeoutScheduler.clearIfExpired(app, appWidgetId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
