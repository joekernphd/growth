package com.pulsecheck.goals.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ConfirmTimeoutReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            ConfirmTimeoutScheduler.EXTRA_APP_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val glanceManager = GlanceAppWidgetManager(appContext)
                val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                val now = System.currentTimeMillis()
                var changed = false
                updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    val expiresAt = prefs[WidgetStateKeys.PENDING_EXPIRES_AT_MS] ?: 0L
                    val taskId = prefs[WidgetStateKeys.PENDING_TASK_ID] ?: WidgetStateKeys.NO_PENDING_TASK
                    if (taskId != WidgetStateKeys.NO_PENDING_TASK && now >= expiresAt) {
                        changed = true
                        prefs.toMutablePreferences().apply {
                            this[WidgetStateKeys.PENDING_TASK_ID] = WidgetStateKeys.NO_PENDING_TASK
                            this[WidgetStateKeys.PENDING_PERIOD_KEY] = ""
                            this[WidgetStateKeys.PENDING_ACTION] = ""
                            this[WidgetStateKeys.PENDING_EXPIRES_AT_MS] = 0L
                        }
                    } else {
                        prefs
                    }
                }
                if (changed) {
                    GoalsWidget().update(appContext, glanceId)
                }
            } catch (_: IllegalArgumentException) {
                // Widget was removed before timeout fired.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
