package com.pulsecheck.goals.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val pendingResult = goAsync()
                val app = context.applicationContext as PulseCheckApplication
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        RolloverScheduler.ensurePeriodicSafetyNet(app)
                        app.repository.syncWidgetAndSchedule()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
