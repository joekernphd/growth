package com.pulsecheck.goals

import com.pulsecheck.goals.data.TaskCompletionEntity
import com.pulsecheck.goals.domain.TreeGrowthCalculator
import com.pulsecheck.goals.domain.TreeStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TreeGrowthCalculatorTest {

    private val zone = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(LocalDate.of(2026, 12, 24), LocalTime.of(12, 0), zone)

    private fun dailyCompletion(taskId: Long, date: LocalDate): TaskCompletionEntity {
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
    fun noCompletionsStartsAtSeed() {
        val state = TreeGrowthCalculator.calculate(emptyList(), now, zone)
        assertEquals(0, state.growthDays)
        assertEquals(TreeStage.SEED, state.stage)
        assertEquals(TreeStage.SPROUT, state.nextStage)
        assertEquals(1, state.daysToNextStage)
        assertFalse(state.grewToday)
        assertEquals(0, state.currentStreak)
        assertEquals(0, state.bestStreak)
    }

    @Test
    fun multipleCompletionsOnSameDayCountAsOneGrowthDay() {
        val today = now.toLocalDate()
        val completions = listOf(
            dailyCompletion(1L, today),
            dailyCompletion(2L, today),
            dailyCompletion(3L, today),
        )
        val state = TreeGrowthCalculator.calculate(completions, now, zone)
        assertEquals(1, state.growthDays)
        assertEquals(3, state.totalCompletions)
        assertEquals(TreeStage.SPROUT, state.stage)
        assertTrue(state.grewToday)
        assertEquals(1, state.currentStreak)
    }

    @Test
    fun stageProgressionAndStreaksWorkAcrossDays() {
        val today = now.toLocalDate()
        // 7 consecutive days ending yesterday -> Sapling, streak still intact today
        val completions = (1..7).map { daysAgo ->
            dailyCompletion(1L, today.minusDays(daysAgo.toLong()))
        }
        val state = TreeGrowthCalculator.calculate(completions, now, zone)
        assertEquals(7, state.growthDays)
        assertEquals(TreeStage.SAPLING, state.stage)
        assertEquals(TreeStage.YOUNG_TREE, state.nextStage)
        assertEquals(7, state.daysToNextStage)
        assertFalse(state.grewToday)
        assertEquals(7, state.currentStreak)
        assertEquals(7, state.bestStreak)
    }

    @Test
    fun sixtyDaysReachesAncientTreeMaxStage() {
        val today = now.toLocalDate()
        val completions = (0 until 60).map { daysAgo ->
            dailyCompletion(1L, today.minusDays(daysAgo.toLong()))
        }
        val state = TreeGrowthCalculator.calculate(completions, now, zone)
        assertEquals(60, state.growthDays)
        assertEquals(TreeStage.ANCIENT_TREE, state.stage)
        assertNull(state.nextStage)
        assertEquals(0, state.daysToNextStage)
        assertEquals(1f, state.stageProgress, 0.0001f)
        assertEquals(1f, state.overallProgress, 0.0001f)
    }
}
