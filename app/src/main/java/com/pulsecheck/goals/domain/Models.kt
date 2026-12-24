package com.pulsecheck.goals.domain

import com.pulsecheck.goals.data.TaskEntity
import java.time.LocalDate
import java.time.ZonedDateTime

data class PeriodWindow(
    val key: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val logicalDate: LocalDate,
) {
    fun isOpenAt(now: ZonedDateTime): Boolean = !now.isBefore(start) && now.isBefore(end)
    fun hasEndedAt(now: ZonedDateTime): Boolean = !now.isBefore(end)
}

data class ActiveTaskItem(
    val task: TaskEntity,
    val period: PeriodWindow,
    val isCompleted: Boolean,
    val currentStreak: Int,
    val scheduleSummary: String,
    val resetCountdown: String,
    val progressCount: Int = if (isCompleted) task.targetCount.coerceAtLeast(1) else 0,
    val targetCount: Int = task.targetCount.coerceAtLeast(1),
) {
    val isIncremental: Boolean
        get() = targetCount > 1
}

data class ScoreSummary(
    val completed: Int,
    val scheduled: Int,
    val missed: Int,
    val inProgress: Int,
    /** Null when nothing was scheduled in the period. */
    val percentage: Int?,
)

data class MissedPeriodEntry(
    val task: TaskEntity,
    val period: PeriodWindow,
    val label: String,
)

data class SubPeriodStatus(
    val key: String,
    val label: String,
    val subLabel: String,
    val targetDate: LocalDate,
    val completed: Int,
    val scheduled: Int,
    val missed: Int,
    val percentage: Int?,
    val isFuture: Boolean,
    val isCurrent: Boolean,
    val progressCount: Int = 0,
    val targetCount: Int = 1,
)

data class TaskScoreBreakdown(
    val task: TaskEntity,
    val completed: Int,
    val scheduled: Int,
    val missed: Int,
    val inProgress: Int,
    val percentage: Int?,
    val currentStreak: Int,
    val bestStreak: Int,
    val isCompletedNow: Boolean,
    /** Populated when the breakdown represents a single period (e.g., Daily view). */
    val periodWindow: PeriodWindow? = null,
    val isCompletedInPeriod: Boolean = false,
    val progressCount: Int = 0,
    val targetCount: Int = task.targetCount.coerceAtLeast(1),
    /** Populated for Weekly (7 days) and Monthly (individual weeks) expandable views. */
    val subPeriods: List<SubPeriodStatus> = emptyList(),
) {
    val isIncremental: Boolean
        get() = targetCount > 1
}

data class PeriodScorePoint(
    val label: String,
    val completed: Int,
    val scheduled: Int,
    val percentage: Int,
    val isCurrent: Boolean,
)

data class PeriodAnalytics(
    val summary: ScoreSummary,
    val trendPoints: List<PeriodScorePoint>,
    val taskBreakdowns: List<TaskScoreBreakdown>,
    val missedEntries: List<MissedPeriodEntry>,
)

enum class ScoreRange(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
}
