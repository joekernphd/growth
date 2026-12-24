package com.pulsecheck.goals

import android.app.Application
import android.util.Log
import com.pulsecheck.goals.data.PulseCheckDatabase
import com.pulsecheck.goals.data.PulseCheckRepository
import com.pulsecheck.goals.worker.RolloverScheduler
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PulseCheckApplication : Application() {
    lateinit var database: PulseCheckDatabase
        private set

    lateinit var repository: PulseCheckRepository
        private set

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Unhandled background coroutine error", throwable)
    }

    val applicationScope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onCreate() {
        super.onCreate()
        database = PulseCheckDatabase.getInstance(this)
        repository = PulseCheckRepository(this, database)

        applicationScope.launch {
            RolloverScheduler.ensurePeriodicSafetyNet(this@PulseCheckApplication)
            repository.syncWidgetAndSchedule()
        }
    }

    private companion object {
        const val TAG = "PulseCheckApplication"
    }
}
