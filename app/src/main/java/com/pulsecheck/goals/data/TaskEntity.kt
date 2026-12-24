package com.pulsecheck.goals.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    /** Hour of day (0..23) when a new cycle begins. Defaults to 4:00 AM. */
    val resetHour: Int = 4,
    /** Minute of hour (0..59) when a new cycle begins. */
    val resetMinute: Int = 0,
    /** Bitmask for SPECIFIC_DAYS using DayOfWeek.value - 1 (Mon = bit 0 .. Sun = bit 6). */
    val activeDaysMask: Int = ALL_DAYS_MASK,
    /** ISO day of week (1 = Monday .. 7 = Sunday) when WEEKLY cycles start. */
    val weeklyResetDay: Int = 1,
    /** Day of month (1..28) when MONTHLY cycles start. */
    val monthlyResetDay: Int = 1,
    /** ARGB accent color stored as Long (e.g., 0xFF0F766E). */
    val colorHex: Long = DEFAULT_ACCENT_COLOR,
    /** Number of increments required to complete a cycle (1 = standard check-off). */
    val targetCount: Int = DEFAULT_TARGET_COUNT,
    val isPaused: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    val isIncremental: Boolean
        get() = targetCount > 1

    companion object {
        const val ALL_DAYS_MASK: Int = 0b1111111
        const val DEFAULT_ACCENT_COLOR: Long = 0xFF0F766E
        const val DEFAULT_RESET_HOUR: Int = 4
        const val DEFAULT_RESET_MINUTE: Int = 0
        const val DEFAULT_TARGET_COUNT: Int = 1
        const val MAX_TARGET_COUNT: Int = 999

        val ACCENT_COLORS: List<Long> = listOf(
            0xFF0F766E, // Teal
            0xFF2563EB, // Blue
            0xFF7C3AED, // Violet
            0xFFDB2777, // Rose
            0xFFD97706, // Amber
            0xFF16A34A, // Emerald
        )
    }
}
