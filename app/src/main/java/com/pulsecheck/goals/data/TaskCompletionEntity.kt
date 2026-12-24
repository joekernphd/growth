package com.pulsecheck.goals.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "task_completions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["taskId", "periodKey"], unique = true),
        Index(value = ["periodKey"]),
        Index(value = ["completedAtEpochMs"]),
    ],
)
data class TaskCompletionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val taskId: Long,
    /** Canonical cycle key, e.g. "D:2026-12-23", "W:2026-12-21", or "M:2026-12-01". */
    val periodKey: String,
    val periodStartEpochMs: Long,
    val periodEndEpochMs: Long,
    val completedAtEpochMs: Long,
    /** Number of increments recorded in this period (1 for standard check-off goals). */
    val progressCount: Int = 1,
)
