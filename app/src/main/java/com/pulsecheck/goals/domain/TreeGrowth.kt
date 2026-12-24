package com.pulsecheck.goals.domain

import com.pulsecheck.goals.data.TaskCompletionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException

enum class TreeStage(
    val displayName: String,
    val minDays: Int,
    val description: String,
) {
    SEED(
        displayName = "Seed",
        minDays = 0,
        description = "Planted and ready. Complete a goal today to help it sprout.",
    ),
    SPROUT(
        displayName = "Sprout",
        minDays = 1,
        description = "First green leaves are breaking through the soil.",
    ),
    SEEDLING(
        displayName = "Seedling",
        minDays = 3,
        description = "A slender stem is reaching up toward the light.",
    ),
    SAPLING(
        displayName = "Sapling",
        minDays = 7,
        description = "Branches are forming and your consistency is taking root.",
    ),
    YOUNG_TREE(
        displayName = "Young Tree",
        minDays = 14,
        description = "Strong bark and a growing canopy show steady progress.",
    ),
    MATURE_TREE(
        displayName = "Mature Tree",
        minDays = 30,
        description = "A flourishing tree in bloom, shaped by daily habits.",
    ),
    ANCIENT_TREE(
        displayName = "Ancient Tree",
        minDays = 60,
        description = "A magnificent tree with deep roots and lasting fruit.",
    ),
    ;

    fun nextStage(): TreeStage? {
        val idx = entries.indexOf(this)
        return entries.getOrNull(idx + 1)
    }

    companion object {
        fun forDays(growthDays: Int): TreeStage {
            return entries.lastOrNull { growthDays >= it.minDays } ?: SEED
        }
    }
}

data class GrowthDayStatus(
    val date: LocalDate,
    val completed: Boolean,
    val isToday: Boolean,
)

data class TreeGrowthState(
    val growthDays: Int = 0,
    val totalCompletions: Int = 0,
    val stage: TreeStage = TreeStage.SEED,
    val nextStage: TreeStage? = TreeStage.SPROUT,
    val stageProgress: Float = 0f,
    val daysToNextStage: Int = 1,
    val overallProgress: Float = 0f,
    val grewToday: Boolean = false,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val recentDays: List<GrowthDayStatus> = emptyList(),
)

object TreeGrowthCalculator {

    private const val MAX_VISUAL_GROWTH_DAYS = 60f

    fun calculate(
        completions: List<TaskCompletionEntity>,
        now: ZonedDateTime = ZonedDateTime.now(),
        zoneId: ZoneId = now.zone,
        today: LocalDate = now.toLocalDate(),
    ): TreeGrowthState {
        val activeDays = completions
            .map { resolveGrowthDate(it, zoneId) }
            .filter { !it.isAfter(today) }
            .toSet()

        val growthDays = activeDays.size
        val stage = TreeStage.forDays(growthDays)
        val nextStage = stage.nextStage()

        val stageProgress: Float
        val daysToNextStage: Int
        if (nextStage == null) {
            stageProgress = 1f
            daysToNextStage = 0
        } else {
            val span = (nextStage.minDays - stage.minDays).coerceAtLeast(1)
            val intoStage = (growthDays - stage.minDays).coerceAtLeast(0)
            stageProgress = (intoStage.toFloat() / span.toFloat()).coerceIn(0f, 1f)
            daysToNextStage = (nextStage.minDays - growthDays).coerceAtLeast(0)
        }

        val overallProgress = (growthDays.toFloat() / MAX_VISUAL_GROWTH_DAYS).coerceIn(0f, 1f)
        val grewToday = today in activeDays
        val (currentStreak, bestStreak) = computeDayStreaks(activeDays, today)

        val recentDays = (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            GrowthDayStatus(
                date = date,
                completed = date in activeDays,
                isToday = date == today,
            )
        }

        return TreeGrowthState(
            growthDays = growthDays,
            totalCompletions = completions.size,
            stage = stage,
            nextStage = nextStage,
            stageProgress = stageProgress,
            daysToNextStage = daysToNextStage,
            overallProgress = overallProgress,
            grewToday = grewToday,
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            recentDays = recentDays,
        )
    }

    private fun resolveGrowthDate(
        completion: TaskCompletionEntity,
        zoneId: ZoneId,
    ): LocalDate {
        if (completion.periodKey.startsWith("D:")) {
            val datePart = completion.periodKey.removePrefix("D:")
            try {
                return LocalDate.parse(datePart)
            } catch (_: DateTimeParseException) {
                // Fall back to timestamp resolution below.
            }
        }
        // For weekly/monthly completions logged retroactively after the period closed,
        // attribute the growth day to that past period rather than today.
        val isRetroactive = completion.periodEndEpochMs > completion.periodStartEpochMs &&
            (completion.completedAtEpochMs >= completion.periodEndEpochMs ||
                completion.completedAtEpochMs < completion.periodStartEpochMs)
        val epochMs = if (isRetroactive) completion.periodStartEpochMs else completion.completedAtEpochMs
        return Instant.ofEpochMilli(epochMs)
            .atZone(zoneId)
            .toLocalDate()
    }

    private fun computeDayStreaks(
        activeDays: Set<LocalDate>,
        today: LocalDate,
    ): Pair<Int, Int> {
        if (activeDays.isEmpty()) return 0 to 0

        val sorted = activeDays.sorted()
        var best = 1
        var running = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1].plusDays(1)) {
                running += 1
                if (running > best) best = running
            } else {
                running = 1
            }
        }

        var cursor = if (today in activeDays) today else today.minusDays(1)
        var current = 0
        while (cursor in activeDays) {
            current += 1
            cursor = cursor.minusDays(1)
        }

        return current to best
    }
}
