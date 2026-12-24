package com.pulsecheck.goals.domain

import com.pulsecheck.goals.data.ScheduleType
import com.pulsecheck.goals.data.TaskEntity
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object ScheduleEngine {

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d")

    private fun formatShortDate(date: LocalDate): String =
        date.format(shortDateFormatter.withLocale(Locale.getDefault()))

    fun resetTimeOf(task: TaskEntity): LocalTime =
        LocalTime.of(task.resetHour.coerceIn(0, 23), task.resetMinute.coerceIn(0, 59))

    fun isDayEnabled(mask: Int, dayOfWeek: DayOfWeek): Boolean {
        val bit = 1 shl (dayOfWeek.value - 1)
        return (mask and bit) != 0
    }

    fun toggleDay(mask: Int, dayOfWeek: DayOfWeek): Int {
        val bit = 1 shl (dayOfWeek.value - 1)
        return mask xor bit
    }

    /**
     * Returns the logical cycle date for [now] given the task's reset time.
     * For example, if reset is 4:00 AM and it's 2:30 AM on Dec 23, the logical date is Dec 22.
     */
    fun logicalDateAt(now: ZonedDateTime, resetTime: LocalTime): LocalDate {
        return if (now.toLocalTime().isBefore(resetTime)) {
            now.toLocalDate().minusDays(1)
        } else {
            now.toLocalDate()
        }
    }

    /**
     * Returns the effective "today" across [tasks] at [now].
     * When all active tasks have reset times later than [now]'s time-of-day (e.g., 2:00 AM with
     * 4:00 AM resets), nobody's new calendar cycle has begun yet, so the logical date is yesterday.
     */
    fun effectiveToday(tasks: List<TaskEntity>, now: ZonedDateTime): LocalDate {
        val active = tasks.filterNot { it.isPaused }
        if (active.isEmpty()) return now.toLocalDate()
        val nowTime = now.toLocalTime()
        return if (active.all { nowTime.isBefore(resetTimeOf(it)) }) {
            now.toLocalDate().minusDays(1)
        } else {
            now.toLocalDate()
        }
    }

    /**
     * Returns the active [PeriodWindow] for [task] at [now], or null if the task is paused
     * or not scheduled for the current cycle (e.g., an inactive day for SPECIFIC_DAYS).
     */
    fun currentPeriodFor(task: TaskEntity, now: ZonedDateTime): PeriodWindow? {
        if (task.isPaused) return null
        val resetTime = resetTimeOf(task)
        val zone = now.zone
        val logicalDate = logicalDateAt(now, resetTime)

        return when (task.scheduleType) {
            ScheduleType.DAILY -> buildDailyWindow(logicalDate, resetTime, zone)
            ScheduleType.SPECIFIC_DAYS -> {
                if (isDayEnabled(task.activeDaysMask, logicalDate.dayOfWeek)) {
                    buildDailyWindow(logicalDate, resetTime, zone)
                } else {
                    null
                }
            }

            ScheduleType.WEEKLY -> {
                val targetDow = task.weeklyResetDay.coerceIn(1, 7)
                val diff = (logicalDate.dayOfWeek.value - targetDow + 7) % 7
                val startDate = logicalDate.minusDays(diff.toLong())
                buildWeeklyWindow(startDate, resetTime, zone)
            }

            ScheduleType.MONTHLY -> {
                val resetDay = task.monthlyResetDay.coerceIn(1, 28)
                val startDate = if (logicalDate.dayOfMonth >= resetDay) {
                    YearMonth.from(logicalDate).atDay(resetDay)
                } else {
                    YearMonth.from(logicalDate).minusMonths(1).atDay(resetDay)
                }
                buildMonthlyWindow(startDate, resetTime, zone)
            }
        }
    }

    /**
     * Enumerates all scheduled [PeriodWindow]s for [task] whose logical start date falls
     * within [fromInclusive]..[toInclusive], excluding windows that ended before the task
     * was created or haven't started yet relative to [now].
     */
    fun periodsInRange(
        task: TaskEntity,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): List<PeriodWindow> {
        if (task.isPaused || fromInclusive.isAfter(toInclusive)) return emptyList()

        val resetTime = resetTimeOf(task)
        val createdInstant = Instant.ofEpochMilli(task.createdAtEpochMs)
        val windows = mutableListOf<PeriodWindow>()

        when (task.scheduleType) {
            ScheduleType.DAILY -> {
                var date = fromInclusive
                while (!date.isAfter(toInclusive)) {
                    val w = buildDailyWindow(date, resetTime, zoneId)
                    if (isWindowCountable(w, createdInstant, now)) {
                        windows.add(w)
                    }
                    date = date.plusDays(1)
                }
            }

            ScheduleType.SPECIFIC_DAYS -> {
                var date = fromInclusive
                while (!date.isAfter(toInclusive)) {
                    if (isDayEnabled(task.activeDaysMask, date.dayOfWeek)) {
                        val w = buildDailyWindow(date, resetTime, zoneId)
                        if (isWindowCountable(w, createdInstant, now)) {
                            windows.add(w)
                        }
                    }
                    date = date.plusDays(1)
                }
            }

            ScheduleType.WEEKLY -> {
                val targetDow = task.weeklyResetDay.coerceIn(1, 7)
                // Walk from the cycle containing fromInclusive so a weekly goal is counted
                // in the week it spans.
                val startDiff = (fromInclusive.dayOfWeek.value - targetDow + 7) % 7
                var startDate = fromInclusive.minusDays(startDiff.toLong())
                while (!startDate.isAfter(toInclusive)) {
                    val w = buildWeeklyWindow(startDate, resetTime, zoneId)
                    val overlapsRange = !startDate.plusDays(6).isBefore(fromInclusive)
                    if (overlapsRange && isWindowCountable(w, createdInstant, now)) {
                        windows.add(w)
                    }
                    startDate = startDate.plusDays(7)
                }
            }

            ScheduleType.MONTHLY -> {
                val resetDay = task.monthlyResetDay.coerceIn(1, 28)
                var ym = YearMonth.from(fromInclusive).minusMonths(1)
                val endYm = YearMonth.from(toInclusive)
                while (!ym.isAfter(endYm)) {
                    val startDate = ym.atDay(resetDay)
                    val endDateExclusive = startDate.plusMonths(1)
                    val w = buildMonthlyWindow(startDate, resetTime, zoneId)
                    val overlapsRange =
                        !startDate.isAfter(toInclusive) && !endDateExclusive.minusDays(1).isBefore(fromInclusive)
                    if (overlapsRange && isWindowCountable(w, createdInstant, now)) {
                        windows.add(w)
                    }
                    ym = ym.plusMonths(1)
                }
            }
        }

        return windows
    }

    /**
     * Finds the earliest future cycle boundary across all active tasks so background
     * workers/alarms can refresh the widget right when tasks reset.
     */
    fun nextRolloverTime(tasks: List<TaskEntity>, now: ZonedDateTime): ZonedDateTime? {
        val zone = now.zone
        return tasks.filterNot { it.isPaused }.mapNotNull { task ->
            val resetTime = resetTimeOf(task)
            val current = currentPeriodFor(task, now)
            if (current != null) {
                current.end
            } else {
                // For SPECIFIC_DAYS currently on an off-day, find the next active day reset.
                if (task.scheduleType == ScheduleType.SPECIFIC_DAYS) {
                    val logicalDate = logicalDateAt(now, resetTime)
                    (1..7).firstNotNullOfOrNull { offset ->
                        val candidate = logicalDate.plusDays(offset.toLong())
                        if (isDayEnabled(task.activeDaysMask, candidate.dayOfWeek)) {
                            candidate.atTime(resetTime).atZone(zone)
                        } else {
                            null
                        }
                    }
                } else {
                    null
                }
            }
        }.filter { it.isAfter(now) }.minOrNull()
    }

    fun formatScheduleSummary(task: TaskEntity): String {
        return when (task.scheduleType) {
            ScheduleType.DAILY -> "Daily"
            ScheduleType.SPECIFIC_DAYS -> {
                val days = DayOfWeek.entries
                    .filter { isDayEnabled(task.activeDaysMask, it) }
                    .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                if (days.isEmpty()) "No days" else days
            }

            ScheduleType.WEEKLY -> {
                val dow = DayOfWeek.of(task.weeklyResetDay.coerceIn(1, 7))
                    .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                "Weekly · $dow"
            }

            ScheduleType.MONTHLY -> "Monthly · Day ${task.monthlyResetDay.coerceIn(1, 28)}"
        }
    }

    fun formatResetCountdown(window: PeriodWindow, now: ZonedDateTime): String {
        val duration = Duration.between(now, window.end)
        if (duration.isNegative || duration.isZero) return "Resetting now"

        val totalMinutes = duration.toMinutes()
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val minutes = totalMinutes % 60

        return when {
            days > 0 -> if (hours > 0) "Resets in ${days}d ${hours}h" else "Resets in ${days}d"
            hours > 0 -> if (minutes > 0) "Resets in ${hours}h ${minutes}m" else "Resets in ${hours}h"
            else -> "Resets in ${minutes.coerceAtLeast(1)}m"
        }
    }

    fun formatWindowLabel(task: TaskEntity, window: PeriodWindow): String {
        return when (task.scheduleType) {
            ScheduleType.DAILY, ScheduleType.SPECIFIC_DAYS ->
                formatShortDate(window.logicalDate)

            ScheduleType.WEEKLY -> {
                val endInclusive = window.logicalDate.plusDays(6)
                "${formatShortDate(window.logicalDate)} – ${formatShortDate(endInclusive)}"
            }

            ScheduleType.MONTHLY -> {
                val endInclusive = window.logicalDate.plusMonths(1).minusDays(1)
                "${formatShortDate(window.logicalDate)} – ${formatShortDate(endInclusive)}"
            }
        }
    }

    private fun isWindowCountable(
        window: PeriodWindow,
        createdInstant: Instant,
        now: ZonedDateTime,
    ): Boolean {
        val started = !window.start.isAfter(now)
        val existedDuringWindow = window.end.toInstant().isAfter(createdInstant)
        return started && existedDuringWindow
    }

    private fun buildDailyWindow(date: LocalDate, resetTime: LocalTime, zone: ZoneId): PeriodWindow {
        val start = date.atTime(resetTime).atZone(zone)
        val end = date.plusDays(1).atTime(resetTime).atZone(zone)
        return PeriodWindow(key = "D:$date", start = start, end = end, logicalDate = date)
    }

    private fun buildWeeklyWindow(startDate: LocalDate, resetTime: LocalTime, zone: ZoneId): PeriodWindow {
        val start = startDate.atTime(resetTime).atZone(zone)
        val end = startDate.plusDays(7).atTime(resetTime).atZone(zone)
        return PeriodWindow(key = "W:$startDate", start = start, end = end, logicalDate = startDate)
    }

    private fun buildMonthlyWindow(startDate: LocalDate, resetTime: LocalTime, zone: ZoneId): PeriodWindow {
        val start = startDate.atTime(resetTime).atZone(zone)
        val end = startDate.plusMonths(1).atTime(resetTime).atZone(zone)
        return PeriodWindow(key = "M:$startDate", start = start, end = end, logicalDate = startDate)
    }
}
