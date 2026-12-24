package com.pulsecheck.goals.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RolloverAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as PulseCheckApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.syncWidgetAndSchedule()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
