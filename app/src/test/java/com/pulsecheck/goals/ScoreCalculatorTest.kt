package com.pulsecheck.goals

import com.pulsecheck.goals.data.ScheduleType
import com.pulsecheck.goals.data.TaskCompletionEntity
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ScoreCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class ScoreCalculatorTest {

    private val zone = ZoneId.of("UTC")

    private fun dailyTask(id: Long, created: LocalDate): TaskEntity = TaskEntity(
        id = id,
        title = "Task $id",
        scheduleType = ScheduleType.DAILY,
        resetHour = 4,
        resetMinute = 0,
        createdAtEpochMs = created.atTime(4, 0).atZone(zone).toInstant().toEpochMilli(),
    )

    private fun completion(taskId: Long, date: LocalDate): TaskCompletionEntity {
        val start = date.atTime(4, 0).atZone(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atTime(4, 0).atZone(zone).toInstant().toEpochMilli()
        return TaskCompletionEntity(
            taskId = taskId,
            periodKey = "D:$date",
            periodStartEpochMs = start,
            periodEndEpochMs = end,
            completedAtEpochMs = start + 1_000L,
        )
    }

    @Test
    fun dailyAnalyticsSeparatesMissedAndInProgress() {
        val task1 = dailyTask(1L, LocalDate.of(2026, 12, 20))
        val task2 = dailyTask(2L, LocalDate.of(2026, 12, 20))
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), zone)

        val completions = listOf(completion(1L, LocalDate.of(2026, 12, 22)))

        // Yesterday (closed): 1 done, 1 missed -> 50%
        val yesterday = ScoreCalculator.computeDailyAnalytics(
            tasks = listOf(task1, task2),
            completions = completions,
            date = LocalDate.of(2026, 12, 22),
            zoneId = zone,
            now = now,
        )
        assertEquals(2, yesterday.summary.scheduled)
        assertEquals(1, yesterday.summary.completed)
        assertEquals(1, yesterday.summary.missed)
        assertEquals(0, yesterday.summary.inProgress)
        assertEquals(50, yesterday.summary.percentage)

        // Today (open): 0 done, 0 missed, 2 in progress -> 0%
        val today = ScoreCalculator.computeDailyAnalytics(
            tasks = listOf(task1, task2),
            completions = completions,
            date = LocalDate.of(2026, 12, 23),
            zoneId = zone,
            now = now,
        )
        assertEquals(2, today.summary.scheduled)
        assertEquals(0, today.summary.completed)
        assertEquals(0, today.summary.missed)
        assertEquals(2, today.summary.inProgress)
        assertEquals(0, today.summary.percentage)
    }

    @Test
    fun openCurrentDayDoesNotBreakCurrentStreak() {
        val task = dailyTask(1L, LocalDate.of(2026, 12, 18))
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), zone)

        val index = setOf(
            1L to "D:2026-12-20",
            1L to "D:2026-12-21",
            1L to "D:2026-12-22",
        )
        val (current, best) = ScoreCalculator.computeStreaks(task, index, zone, now)
        assertEquals(3, current)
        assertEquals(3, best)
    }

    @Test
    fun missedPreviousDayResetsCurrentStreakWhileKeepingBest() {
        val task = dailyTask(1L, LocalDate.of(2026, 12, 18))
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), zone)

        val index = setOf(
            1L to "D:2026-12-18",
            1L to "D:2026-12-19",
            1L to "D:2026-12-20",
            // 2026-12-21 missed
            1L to "D:2026-12-22",
        )
        val (current, best) = ScoreCalculator.computeStreaks(task, index, zone, now)
        assertEquals(1, current)
        assertEquals(3, best)
    }

    @Test
    fun monthlyAnalyticsAggregatesRangeAccurately() {
        val task = dailyTask(1L, LocalDate.of(2026, 12, 20))
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), zone)
        // Windows started & active: Dec 20, 21, 22 (closed), 23 (open) => 4 scheduled
        val completions = listOf(
            completion(1L, LocalDate.of(2026, 12, 20)),
            completion(1L, LocalDate.of(2026, 12, 22)),
            completion(1L, LocalDate.of(2026, 12, 23)),
        )

        val monthly = ScoreCalculator.computeMonthlyAnalytics(
            tasks = listOf(task),
            completions = completions,
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            now = now,
        )
        assertEquals(4, monthly.summary.scheduled)
        assertEquals(3, monthly.summary.completed)
        assertEquals(1, monthly.summary.missed)
        assertEquals(0, monthly.summary.inProgress)
        assertEquals(75, monthly.summary.percentage)
        assertEquals(1, monthly.missedEntries.size)
    }

    @Test
    fun computeDaySummaryMatchesDailyAnalyticsAndRespectsEffectiveToday() {
        val task = dailyTask(1L, LocalDate.of(2026, 12, 20))
        // 2:00 AM on Dec 24 -> effective today is Dec 23 (open), Dec 22 is closed/missed
        val twoAm = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(2, 0), zone)
        val dec22Summary = ScoreCalculator.computeDaySummary(
            tasks = listOf(task),
            completions = emptyList(),
            date = LocalDate.of(2026, 12, 22),
            zoneId = zone,
            now = twoAm,
        )
        assertEquals(1, dec22Summary.scheduled)
        assertEquals(1, dec22Summary.missed)

        val dec23Analytics = ScoreCalculator.computeDailyAnalytics(
            tasks = listOf(task),
            completions = emptyList(),
            date = LocalDate.of(2026, 12, 23),
            zoneId = zone,
            now = twoAm,
        )
        assertEquals(1, dec23Analytics.summary.scheduled)
        assertEquals(1, dec23Analytics.summary.inProgress)
        assertEquals(true, dec23Analytics.trendPoints.last().isCurrent)
    }
}
