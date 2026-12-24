package com.pulsecheck.goals.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object ConfirmTimeoutScheduler {
    const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
    const val EXTRA_EXPIRES_AT_MS = "extra_expires_at_ms"

    fun schedule(context: Context, appWidgetId: Int, expiresAtMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = buildIntent(context, appWidgetId, expiresAtMs)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(appWidgetId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.set(AlarmManager.RTC, expiresAtMs, pendingIntent)
    }

    fun cancel(context: Context, appWidgetId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = buildIntent(context, appWidgetId, 0L)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(appWidgetId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun buildIntent(context: Context, appWidgetId: Int, expiresAtMs: Long): Intent =
        Intent(context, ConfirmTimeoutReceiver::class.java).apply {
            action = "com.pulsecheck.goals.ACTION_CONFIRM_TIMEOUT_$appWidgetId"
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_EXPIRES_AT_MS, expiresAtMs)
        }

    private fun requestCodeFor(appWidgetId: Int): Int = 10_000 + appWidgetId
}
