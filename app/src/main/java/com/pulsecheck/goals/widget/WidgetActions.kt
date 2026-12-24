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
    val ActionMode = ActionParameters.Key<String>("action_mode")
}

/** Tap 1: enter inline two-tap confirmation mode (complete or undo complete). */
class StartConfirmAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[WidgetActionParams.TaskId] ?: return
        val periodKey = parameters[WidgetActionParams.PeriodKey] ?: return
        val mode = parameters[WidgetActionParams.ActionMode] ?: WidgetStateKeys.ACTION_COMPLETE
        val expiresAt = System.currentTimeMillis() + WidgetStateKeys.CONFIRM_TIMEOUT_MS

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[WidgetStateKeys.PENDING_TASK_ID] = taskId
                this[WidgetStateKeys.PENDING_PERIOD_KEY] = periodKey
                this[WidgetStateKeys.PENDING_ACTION] = mode
                this[WidgetStateKeys.PENDING_EXPIRES_AT_MS] = expiresAt
            }
        }
        // Push the visual swap immediately before scheduling the timeout alarm.
        GoalsWidget().update(context, glanceId)

        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        ConfirmTimeoutScheduler.schedule(context, appWidgetId, expiresAt)
    }
}

/** Tap 2 (✓): confirm completion with a single DB write + single widget refresh. */
class ConfirmCompleteAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[WidgetActionParams.TaskId] ?: return
        val periodKey = parameters[WidgetActionParams.PeriodKey] ?: return

        val app = context.applicationContext as PulseCheckApplication
        app.repository.markCompletedByKey(taskId, periodKey, notifyWidget = false)
        clearPending(context, glanceId)
        updateTappedAndSiblings(context, glanceId)
    }
}

/** Tap 2 (Undo): confirm un-completing with a single DB write + widget refresh. */
class ConfirmUncompleteAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val taskId = parameters[WidgetActionParams.TaskId] ?: return
        val periodKey = parameters[WidgetActionParams.PeriodKey] ?: return

        val app = context.applicationContext as PulseCheckApplication
        app.repository.markIncomplete(taskId, periodKey, notifyWidget = false)
        clearPending(context, glanceId)
        updateTappedAndSiblings(context, glanceId)
    }
}

/** Tap on the confirmation label cancels and reverts the row immediately. */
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

private suspend fun updateTappedAndSiblings(context: Context, primaryGlanceId: GlanceId) {
    val widget = GoalsWidget()
    widget.update(context, primaryGlanceId)
    val allIds = GlanceAppWidgetManager(context).getGlanceIds(GoalsWidget::class.java)
    allIds.forEach { id ->
        if (id != primaryGlanceId) {
            widget.update(context, id)
        }
    }
}

private suspend fun clearPending(context: Context, glanceId: GlanceId) {
    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
        prefs.toMutablePreferences().apply {
            this[WidgetStateKeys.PENDING_TASK_ID] = WidgetStateKeys.NO_PENDING_TASK
            this[WidgetStateKeys.PENDING_PERIOD_KEY] = ""
            this[WidgetStateKeys.PENDING_ACTION] = ""
            this[WidgetStateKeys.PENDING_EXPIRES_AT_MS] = 0L
        }
    }
    val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
    ConfirmTimeoutScheduler.cancel(context, appWidgetId)
}
