package com.pulsecheck.goals

import com.pulsecheck.goals.data.ScheduleType
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ScheduleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleEngineTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun dailyTaskUsesPreviousLogicalDateBeforeResetTime() {
        val task = TaskEntity(
            id = 1L,
            title = "Take medication",
            scheduleType = ScheduleType.DAILY,
            resetHour = 4,
            resetMinute = 0,
            createdAtEpochMs = ZonedDateTime.of(LocalDate.of(2026, 12, 1), LocalTime.MIN, zone)
                .toInstant().toEpochMilli(),
        )

        val beforeReset = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(3, 30), zone)
        val afterReset = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(4, 0), zone)

        val beforeWindow = ScheduleEngine.currentPeriodFor(task, beforeReset)
        val afterWindow = ScheduleEngine.currentPeriodFor(task, afterReset)

        assertNotNull(beforeWindow)
        assertEquals("D:2026-12-22", beforeWindow!!.key)
        assertNotNull(afterWindow)
        assertEquals("D:2026-12-23", afterWindow!!.key)
    }

    @Test
    fun specificDaysTaskReturnsNullOnOffDay() {
        // Mon, Wed, Fri => bits 0, 2, 4 => 0b0010101
        val task = TaskEntity(
            id = 2L,
            title = "Walk",
            scheduleType = ScheduleType.SPECIFIC_DAYS,
            activeDaysMask = 0b0010101,
            resetHour = 4,
            resetMinute = 0,
        )

        val wednesday = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), zone)
        val thursday = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), zone)

        assertEquals(DayOfWeek.WEDNESDAY, wednesday.dayOfWeek)
        assertNotNull(ScheduleEngine.currentPeriodFor(task, wednesday))
        assertNull(ScheduleEngine.currentPeriodFor(task, thursday))
    }

    @Test
    fun weeklyTaskAnchorsToConfiguredResetDay() {
        val task = TaskEntity(
            id = 3L,
            title = "Weekly review",
            scheduleType = ScheduleType.WEEKLY,
            weeklyResetDay = DayOfWeek.MONDAY.value,
            resetHour = 4,
            resetMinute = 0,
        )

        val wednesday = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), zone)
        val window = ScheduleEngine.currentPeriodFor(task, wednesday)

        assertNotNull(window)
        assertEquals("W:2026-12-21", window!!.key)
        assertEquals(LocalDate.of(2026, 12, 28), window.end.toLocalDate())
    }

    @Test
    fun monthlyTaskHandlesBeforeAndAfterResetDay() {
        val task = TaskEntity(
            id = 4L,
            title = "Monthly backup",
            scheduleType = ScheduleType.MONTHLY,
            monthlyResetDay = 15,
            resetHour = 6,
            resetMinute = 0,
        )

        val before15 = ZonedDateTime.of(LocalDate.of(2026, 12, 10), LocalTime.of(9, 0), zone)
        val on15AfterReset = ZonedDateTime.of(LocalDate.of(2026, 12, 15), LocalTime.of(6, 0), zone)

        assertEquals("M:2026-11-15", ScheduleEngine.currentPeriodFor(task, before15)?.key)
        assertEquals("M:2026-12-15", ScheduleEngine.currentPeriodFor(task, on15AfterReset)?.key)
    }

    @Test
    fun pausedTaskHasNoCurrentPeriod() {
        val task = TaskEntity(
            id = 5L,
            title = "Paused habit",
            scheduleType = ScheduleType.DAILY,
            isPaused = true,
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(12, 0), zone)
        assertNull(ScheduleEngine.currentPeriodFor(task, now))
    }

    @Test
    fun nextRolloverTimeReturnsEarliestFutureBoundary() {
        val early = TaskEntity(
            id = 1L,
            title = "Early reset",
            scheduleType = ScheduleType.DAILY,
            resetHour = 4,
            resetMinute = 0,
        )
        val late = TaskEntity(
            id = 2L,
            title = "Late reset",
            scheduleType = ScheduleType.DAILY,
            resetHour = 9,
            resetMinute = 0,
        )

        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(12, 0), zone)
        val next = ScheduleEngine.nextRolloverTime(listOf(late, early), now)

        assertEquals(ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(4, 0), zone), next)
    }

    @Test
    fun nextRolloverTimeReturnsNullWhenAllTasksPaused() {
        val paused = TaskEntity(
            id = 1L,
            title = "Paused",
            scheduleType = ScheduleType.DAILY,
            isPaused = true,
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(12, 0), zone)
        assertNull(ScheduleEngine.nextRolloverTime(listOf(paused), now))
    }

    @Test
    fun nextRolloverTimeFindsUpcomingActiveDayForOffDaySpecificDaysTask() {
        // Mon, Wed, Fri => 0b0010101
        val task = TaskEntity(
            id = 2L,
            title = "Walk",
            scheduleType = ScheduleType.SPECIFIC_DAYS,
            activeDaysMask = 0b0010101,
            resetHour = 4,
            resetMinute = 0,
        )
        // Thursday 10:00 -> next active day is Friday 04:00
        val thursday = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), zone)
        val next = ScheduleEngine.nextRolloverTime(listOf(task), thursday)

        assertEquals(ZonedDateTime.of(LocalDate.of(2026, 12, 25), LocalTime.of(4, 0), zone), next)
    }

    @Test
    fun effectiveTodayUsesPreviousDayBeforeAllResetTimes() {
        val taskA = TaskEntity(id = 1L, title = "A", resetHour = 4, resetMinute = 0)
        val taskB = TaskEntity(id = 2L, title = "B", resetHour = 6, resetMinute = 0)
        val twoAm = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(2, 0), zone)
        val fiveAm = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(5, 0), zone)

        assertEquals(LocalDate.of(2026, 12, 23), ScheduleEngine.effectiveToday(listOf(taskA, taskB), twoAm))
        assertEquals(LocalDate.of(2026, 12, 24), ScheduleEngine.effectiveToday(listOf(taskA, taskB), fiveAm))
    }
}
