package com.pulsecheck.goals.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

object ConfirmTimeoutScheduler {
    const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
    const val EXTRA_EXPIRES_AT_MS = "extra_expires_at_ms"

    private val pendingTimers = ConcurrentHashMap<Int, Job>()

    fun schedule(context: Context, appWidgetId: Int, expiresAtMs: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = buildIntent(appContext, appWidgetId, expiresAtMs)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(appWidgetId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Backup alarm in case the app process is terminated before the timeout elapses.
        alarmManager.set(AlarmManager.RTC, expiresAtMs, pendingIntent)

        // In-process timer guarantees prompt ~5s revert while the process is alive,
        // since AlarmManager.set() is inexact and batched on modern Android.
        pendingTimers.remove(appWidgetId)?.cancel()
        val app = appContext as? PulseCheckApplication ?: return
        val delayMs = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        lateinit var timerJob: Job
        timerJob = app.applicationScope.launch {
            try {
                delay(delayMs)
                clearIfExpired(appContext, appWidgetId)
            } finally {
                pendingTimers.remove(appWidgetId, timerJob)
            }
        }
        pendingTimers[appWidgetId] = timerJob
    }

    fun cancel(context: Context, appWidgetId: Int) {
        pendingTimers.remove(appWidgetId)?.cancel()
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = buildIntent(appContext, appWidgetId, 0L)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(appWidgetId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    suspend fun clearIfExpired(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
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
        }
    }

    private fun buildIntent(context: Context, appWidgetId: Int, expiresAtMs: Long): Intent =
        Intent(context, ConfirmTimeoutReceiver::class.java).apply {
            action = "com.pulsecheck.goals.ACTION_CONFIRM_TIMEOUT_$appWidgetId"
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_EXPIRES_AT_MS, expiresAtMs)
        }

    private fun requestCodeFor(appWidgetId: Int): Int = 10_000 + appWidgetId
}
