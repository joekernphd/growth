package com.pulsecheck.goals.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pulsecheck.goals.PulseCheckApplication

class ScheduleRolloverWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PulseCheckApplication
        app.repository.syncWidgetAndSchedule()
        return Result.success()
    }
}
