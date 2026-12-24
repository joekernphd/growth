package com.pulsecheck.goals.domain

import com.pulsecheck.goals.data.ScheduleType
import com.pulsecheck.goals.data.TaskCompletionEntity
import com.pulsecheck.goals.data.TaskEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

object ScoreCalculator {

    private val shortDayFmt = DateTimeFormatter.ofPattern("EEE")
    private val monthShortFmt = DateTimeFormatter.ofPattern("MMM")
    private val weekLabelFmt = DateTimeFormatter.ofPattern("M/d")

    /**
     * Builds the list of currently active widget/app tasks for [now], ordered with
     * incomplete tasks first and then by [TaskEntity.sortOrder].
     */
    fun buildActiveTaskItems(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        now: ZonedDateTime,
    ): List<ActiveTaskItem> {
        val completionIndex = completions.map { it.taskId to it.periodKey }.toSet()
        return tasks.mapNotNull { task ->
            val window = ScheduleEngine.currentPeriodFor(task, now) ?: return@mapNotNull null
            val isCompleted = (task.id to window.key) in completionIndex
            val streak = computeStreaks(task, completionIndex, now.zone, now).first
            ActiveTaskItem(
                task = task,
                period = window,
                isCompleted = isCompleted,
                currentStreak = streak,
                scheduleSummary = ScheduleEngine.formatScheduleSummary(task),
                resetCountdown = ScheduleEngine.formatResetCountdown(window, now),
            )
        }.sortedWith(
            compareBy<ActiveTaskItem> { it.isCompleted }
                .thenBy { it.task.sortOrder }
                .thenBy { it.task.id },
        )
    }

    /**
     * Summary score strictly for the currently active task items (shown on the widget header
     * and the Tasks screen hero card).
     */
    fun computeCurrentScore(activeItems: List<ActiveTaskItem>): ScoreSummary {
        val scheduled = activeItems.size
        val completed = activeItems.count { it.isCompleted }
        val inProgress = scheduled - completed
        val pct = if (scheduled == 0) null else ((completed.toFloat() / scheduled) * 100f).roundToInt()
        return ScoreSummary(
            completed = completed,
            scheduled = scheduled,
            missed = 0,
            inProgress = inProgress,
            percentage = pct,
        )
    }

    fun computeDaySummary(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        date: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): ScoreSummary {
        val completionIndex = completions.map { it.taskId to it.periodKey }.toSet()
        return computeRangeSummary(tasks, completionIndex, date, date, zoneId, now)
    }

    fun computeDailyAnalytics(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        date: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
        today: LocalDate = ScheduleEngine.effectiveToday(tasks, now),
    ): PeriodAnalytics {
        val completionIndex = completions.map { it.taskId to it.periodKey }.toSet()
        val summaryAndBreakdowns = computeRange(
            tasks = tasks,
            completionIndex = completionIndex,
            fromInclusive = date,
            toInclusive = date,
            zoneId = zoneId,
            now = now,
        )
        val locale = Locale.getDefault()
        val trend = (6 downTo 0).map { daysAgo ->
            val d = date.minusDays(daysAgo.toLong())
            val s = computeRangeSummary(tasks, completionIndex, d, d, zoneId, now)
            PeriodScorePoint(
                label = d.format(shortDayFmt.withLocale(locale)),
                completed = s.completed,
                scheduled = s.scheduled,
                percentage = s.percentage ?: 0,
                isCurrent = d == today,
            )
        }
        return summaryAndBreakdowns.copy(trendPoints = trend)
    }

    fun computeWeeklyAnalytics(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        weekStart: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
        today: LocalDate = ScheduleEngine.effectiveToday(tasks, now),
    ): PeriodAnalytics {
        val monday = weekStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val completionIndex = completions.map { it.taskId to it.periodKey }.toSet()
        val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val locale = Locale.getDefault()

        val result = computeRange(
            tasks = tasks,
            completionIndex = completionIndex,
            fromInclusive = monday,
            toInclusive = sunday,
            zoneId = zoneId,
            now = now,
        )
        val trend = (7 downTo 0).map { weeksAgo ->
            val ws = monday.minusWeeks(weeksAgo.toLong())
            val we = ws.plusDays(6)
            val s = computeRangeSummary(tasks, completionIndex, ws, we, zoneId, now)
            PeriodScorePoint(
                label = ws.format(weekLabelFmt.withLocale(locale)),
                completed = s.completed,
                scheduled = s.scheduled,
                percentage = s.percentage ?: 0,
                isCurrent = ws == currentMonday,
            )
        }
        return result.copy(trendPoints = trend)
    }

    fun computeMonthlyAnalytics(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        yearMonth: YearMonth,
        zoneId: ZoneId,
        now: ZonedDateTime,
        today: LocalDate = ScheduleEngine.effectiveToday(tasks, now),
    ): PeriodAnalytics {
        val from = yearMonth.atDay(1)
        val to = yearMonth.atEndOfMonth()
        val completionIndex = completions.map { it.taskId to it.periodKey }.toSet()
        val currentYm = YearMonth.from(today)
        val locale = Locale.getDefault()

        val result = computeRange(
            tasks = tasks,
            completionIndex = completionIndex,
            fromInclusive = from,
            toInclusive = to,
            zoneId = zoneId,
            now = now,
        )
        val trend = (5 downTo 0).map { monthsAgo ->
            val ym = yearMonth.minusMonths(monthsAgo.toLong())
            val s = computeRangeSummary(tasks, completionIndex, ym.atDay(1), ym.atEndOfMonth(), zoneId, now)
            PeriodScorePoint(
                label = ym.atDay(1).format(monthShortFmt.withLocale(locale)),
                completed = s.completed,
                scheduled = s.scheduled,
                percentage = s.percentage ?: 0,
                isCurrent = ym == currentYm,
            )
        }
        return result.copy(trendPoints = trend)
    }

    /**
     * Returns `(currentStreak, bestStreak)` for [task] ending at [now].
     * An open current period that is not yet checked off does NOT break the current streak.
     */
    fun computeStreaks(
        task: TaskEntity,
        completionIndex: Set<Pair<Long, String>>,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): Pair<Int, Int> {
        if (task.isPaused) return 0 to 0
        val to = now.toLocalDate()
        val lookbackDays = when (task.scheduleType) {
            ScheduleType.DAILY, ScheduleType.SPECIFIC_DAYS -> 365L
            ScheduleType.WEEKLY -> 365L * 2
            ScheduleType.MONTHLY -> 365L * 3
        }
        val from = to.minusDays(lookbackDays)
        val windows = ScheduleEngine.periodsInRange(task, from, to, zoneId, now)
            .sortedBy { it.start }

        if (windows.isEmpty()) return 0 to 0

        var best = 0
        var running = 0
        for (window in windows) {
            val done = (task.id to window.key) in completionIndex
            if (done) {
                running += 1
                if (running > best) best = running
            } else if (window.hasEndedAt(now)) {
                running = 0
            }
        }

        // Current streak walking backward from most recent window
        var current = 0
        for (i in windows.lastIndex downTo 0) {
            val w = windows[i]
            val done = (task.id to w.key) in completionIndex
            if (done) {
                current += 1
            } else if (w.isOpenAt(now)) {
                // Still open today/this cycle: keep streak intact
                continue
            } else {
                break
            }
        }

        return current to best
    }

    private fun computeRangeSummary(
        tasks: List<TaskEntity>,
        completionIndex: Set<Pair<Long, String>>,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): ScoreSummary {
        var totalCompleted = 0
        var totalScheduled = 0
        var totalMissed = 0
        var totalInProgress = 0

        for (task in tasks) {
            if (task.isPaused) continue
            val windows = ScheduleEngine.periodsInRange(task, fromInclusive, toInclusive, zoneId, now)
            for (w in windows) {
                totalScheduled += 1
                val done = (task.id to w.key) in completionIndex
                when {
                    done -> totalCompleted += 1
                    w.hasEndedAt(now) -> totalMissed += 1
                    else -> totalInProgress += 1
                }
            }
        }

        val pct = if (totalScheduled == 0) null else ((totalCompleted.toFloat() / totalScheduled) * 100f).roundToInt()
        return ScoreSummary(
            completed = totalCompleted,
            scheduled = totalScheduled,
            missed = totalMissed,
            inProgress = totalInProgress,
            percentage = pct,
        )
    }

    private fun computeRange(
        tasks: List<TaskEntity>,
        completionIndex: Set<Pair<Long, String>>,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): PeriodAnalytics {
        var totalCompleted = 0
        var totalScheduled = 0
        var totalMissed = 0
        var totalInProgress = 0

        val breakdowns = mutableListOf<TaskScoreBreakdown>()
        val missedEntries = mutableListOf<MissedPeriodEntry>()

        for (task in tasks) {
            if (task.isPaused) continue
            val windows = ScheduleEngine.periodsInRange(task, fromInclusive, toInclusive, zoneId, now)
            if (windows.isEmpty()) continue

            var completed = 0
            var missed = 0
            var inProgress = 0
            for (w in windows) {
                val done = (task.id to w.key) in completionIndex
                when {
                    done -> completed += 1
                    w.hasEndedAt(now) -> {
                        missed += 1
                        missedEntries.add(
                            MissedPeriodEntry(
                                task = task,
                                period = w,
                                label = ScheduleEngine.formatWindowLabel(task, w),
                            ),
                        )
                    }

                    else -> inProgress += 1
                }
            }

            val scheduled = windows.size
            totalCompleted += completed
            totalScheduled += scheduled
            totalMissed += missed
            totalInProgress += inProgress

            val (currentStreak, bestStreak) = computeStreaks(task, completionIndex, zoneId, now)
            val currentWindow = ScheduleEngine.currentPeriodFor(task, now)
            val isCompletedNow = currentWindow != null && (task.id to currentWindow.key) in completionIndex

            val singleWindow = windows.singleOrNull()
            val isCompletedInSingle = singleWindow != null && (task.id to singleWindow.key) in completionIndex

            breakdowns.add(
                TaskScoreBreakdown(
                    task = task,
                    completed = completed,
                    scheduled = scheduled,
                    missed = missed,
                    inProgress = inProgress,
                    percentage = if (scheduled == 0) null else ((completed.toFloat() / scheduled) * 100f).roundToInt(),
                    currentStreak = currentStreak,
                    bestStreak = bestStreak,
                    isCompletedNow = isCompletedNow,
                    periodWindow = singleWindow,
                    isCompletedInPeriod = isCompletedInSingle,
                ),
            )
        }

        val pct = if (totalScheduled == 0) null else ((totalCompleted.toFloat() / totalScheduled) * 100f).roundToInt()
        return PeriodAnalytics(
            summary = ScoreSummary(
                completed = totalCompleted,
                scheduled = totalScheduled,
                missed = totalMissed,
                inProgress = totalInProgress,
                percentage = pct,
            ),
            trendPoints = emptyList(),
            taskBreakdowns = breakdowns.sortedWith(
                compareByDescending<TaskScoreBreakdown> { it.missed > 0 }
                    .thenBy { it.percentage ?: 101 }
                    .thenBy { it.task.sortOrder },
            ),
            missedEntries = missedEntries.sortedByDescending { it.period.start },
        )
    }
}
