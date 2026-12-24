package com.pulsecheck.goals.widget

import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

object WidgetStateKeys {
    val PENDING_TASK_ID = longPreferencesKey("pending_task_id")
    val PENDING_PERIOD_KEY = stringPreferencesKey("pending_period_key")
    val PENDING_EXPIRES_AT_MS = longPreferencesKey("pending_expires_at_ms")

    const val NO_PENDING_TASK = -1L
    const val CONFIRM_TIMEOUT_MS = 8_000L
}
