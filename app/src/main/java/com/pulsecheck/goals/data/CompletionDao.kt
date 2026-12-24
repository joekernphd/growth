package com.pulsecheck.goals.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CompletionDao {
    @Query("SELECT * FROM task_completions")
    fun observeAll(): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions")
    suspend fun getAll(): List<TaskCompletionEntity>

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId AND periodKey = :periodKey LIMIT 1")
    suspend fun getForTaskAndPeriod(taskId: Long, periodKey: String): TaskCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(completion: TaskCompletionEntity): Long

    @Query(
        "UPDATE task_completions SET progressCount = :progressCount, completedAtEpochMs = :completedAtEpochMs " +
            "WHERE taskId = :taskId AND periodKey = :periodKey",
    )
    suspend fun updateProgress(
        taskId: Long,
        periodKey: String,
        progressCount: Int,
        completedAtEpochMs: Long,
    ): Int

    @Query("DELETE FROM task_completions WHERE taskId = :taskId AND periodKey = :periodKey")
    suspend fun deleteForTaskAndPeriod(taskId: Long, periodKey: String): Int
}
