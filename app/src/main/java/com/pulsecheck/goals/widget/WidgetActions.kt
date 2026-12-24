package com.pulsecheck.goals.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.pulsecheck.goals.PulseCheckApplication

object WidgetActionParams {
    val TaskId = ActionParameters.Key<Long>("task_id")
    val PeriodKey = ActionParameters.Key<String>("period_key")
}

/** Tap 1: enter inline two-tap confirmation mode for the tapped row. */
class StartConfirmAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[WidgetActionParams.TaskId] ?: return
        val periodKey = parameters[WidgetActionParams.PeriodKey] ?: return
        val expiresAt = System.currentTimeMillis() + WidgetStateKeys.CONFIRM_TIMEOUT_MS

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[WidgetStateKeys.PENDING_TASK_ID] = taskId
                this[WidgetStateKeys.PENDING_PERIOD_KEY] = periodKey
                this[WidgetStateKeys.PENDING_EXPIRES_AT_MS] = expiresAt
            }
        }

        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        ConfirmTimeoutScheduler.schedule(context, appWidgetId, expiresAt)
        GoalsWidget().update(context, glanceId)
    }
}

/** Tap 2 (✓): confirm completion, clear pending state, and refresh all widgets. */
class ConfirmCompleteAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[WidgetActionParams.TaskId] ?: return
        val periodKey = parameters[WidgetActionParams.PeriodKey] ?: return

        clearPending(context, glanceId)
        val app = context.applicationContext as PulseCheckApplication
        app.repository.markCompletedByKey(taskId, periodKey)
        GoalsWidget().update(context, glanceId)
    }
}

/** Tap 2 (✕): cancel confirmation and revert row. */
class CancelConfirmAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        clearPending(context, glanceId)
        GoalsWidget().update(context, glanceId)
    }
}

/** Manual refresh button in widget header. */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        clearPending(context, glanceId)
        val app = context.applicationContext as PulseCheckApplication
        app.repository.syncWidgetAndSchedule()
    }
}

private suspend fun clearPending(context: Context, glanceId: GlanceId) {
    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
        prefs.toMutablePreferences().apply {
            this[WidgetStateKeys.PENDING_TASK_ID] = WidgetStateKeys.NO_PENDING_TASK
            this[WidgetStateKeys.PENDING_PERIOD_KEY] = ""
            this[WidgetStateKeys.PENDING_EXPIRES_AT_MS] = 0L
        }
    }
    val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
    ConfirmTimeoutScheduler.cancel(context, appWidgetId)
}
