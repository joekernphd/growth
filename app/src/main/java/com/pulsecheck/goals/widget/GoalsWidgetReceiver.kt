package com.pulsecheck.goals.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GoalsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GoalsWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as PulseCheckApplication
        CoroutineScope(Dispatchers.IO).launch {
            app.repository.syncWidgetAndSchedule()
        }
    }
}
