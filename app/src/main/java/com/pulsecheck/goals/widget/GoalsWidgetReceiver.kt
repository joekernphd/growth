package com.pulsecheck.goals.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.pulsecheck.goals.PulseCheckApplication
import kotlinx.coroutines.launch

class GoalsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GoalsWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as PulseCheckApplication
        app.applicationScope.launch {
            app.repository.syncWidgetAndSchedule()
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { appWidgetId ->
            ConfirmTimeoutScheduler.cancel(context, appWidgetId)
        }
    }
}
