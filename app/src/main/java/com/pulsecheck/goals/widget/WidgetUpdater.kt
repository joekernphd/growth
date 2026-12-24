package com.pulsecheck.goals.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        GoalsWidget().updateAll(context.applicationContext)
    }
}
