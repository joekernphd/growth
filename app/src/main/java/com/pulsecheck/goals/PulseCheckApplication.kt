package com.pulsecheck.goals

import android.app.Application
import com.pulsecheck.goals.data.PulseCheckDatabase
import com.pulsecheck.goals.data.PulseCheckRepository
import com.pulsecheck.goals.worker.RolloverScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PulseCheckApplication : Application() {
    lateinit var database: PulseCheckDatabase
        private set

    lateinit var repository: PulseCheckRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = PulseCheckDatabase.getInstance(this)
        repository = PulseCheckRepository(this, database)

        appScope.launch {
            RolloverScheduler.ensurePeriodicSafetyNet(this@PulseCheckApplication)
            repository.syncWidgetAndSchedule()
        }
    }
}
