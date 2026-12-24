package com.pulsecheck.goals.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ScheduleEngine
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object RolloverScheduler {
    private const val UNIQUE_NEXT_ROLLOVER = "pulsecheck_next_rollover"
    private const val UNIQUE_PERIODIC_SAFETY = "pulsecheck_periodic_refresh"
    private const val ALARM_REQUEST_CODE = 20_001

    fun scheduleNext(context: Context, tasks: List<TaskEntity>, now: ZonedDateTime = ZonedDateTime.now()) {
        val next = ScheduleEngine.nextRolloverTime(tasks, now)
        if (next == null) {
            cancelNext(context)
            return
        }
        val delayMs = Duration.between(now, next).toMillis().coerceAtLeast(1_000L) + 1_500L

        val request = OneTimeWorkRequestBuilder<ScheduleRolloverWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NEXT_ROLLOVER,
            ExistingWorkPolicy.REPLACE,
            request,
        )

        // Inexact alarm backup so widget refreshes promptly without needing exact-alarm permission.
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RolloverAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            next.toInstant().toEpochMilli() + 2_000L,
            pendingIntent,
        )
    }

    fun cancelNext(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NEXT_ROLLOVER)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RolloverAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun ensurePeriodicSafetyNet(context: Context) {
        val periodic = PeriodicWorkRequestBuilder<ScheduleRolloverWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_SAFETY,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic,
        )
    }
}
