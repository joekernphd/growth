package com.pulsecheck.goals.data

import android.content.Context
import com.pulsecheck.goals.domain.PeriodWindow
import com.pulsecheck.goals.domain.ScheduleEngine
import com.pulsecheck.goals.widget.WidgetUpdater
import com.pulsecheck.goals.worker.RolloverScheduler
import kotlinx.coroutines.flow.Flow
import java.time.ZonedDateTime

class PulseCheckRepository(
    private val context: Context,
    private val database: PulseCheckDatabase,
) {
    private val taskDao = database.taskDao()
    private val completionDao = database.completionDao()

    fun observeTasks(): Flow<List<TaskEntity>> = taskDao.observeAll()

    fun observeCompletions(): Flow<List<TaskCompletionEntity>> = completionDao.observeAll()

    suspend fun getAllTasks(): List<TaskEntity> = taskDao.getAll()

    suspend fun getAllCompletions(): List<TaskCompletionEntity> = completionDao.getAll()

    suspend fun upsertTask(task: TaskEntity): Long {
        val sanitized = task.copy(
            title = task.title.trim(),
            notes = task.notes.trim(),
            resetHour = task.resetHour.coerceIn(0, 23),
            resetMinute = task.resetMinute.coerceIn(0, 59),
            weeklyResetDay = task.weeklyResetDay.coerceIn(1, 7),
            monthlyResetDay = task.monthlyResetDay.coerceIn(1, 28),
            targetCount = task.targetCount.coerceIn(1, TaskEntity.MAX_TARGET_COUNT),
        )
        val savedId = if (sanitized.id == 0L) {
            val nextOrder = taskDao.nextSortOrder()
            taskDao.insert(
                sanitized.copy(
                    sortOrder = nextOrder,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
        } else {
            taskDao.update(sanitized)
            sanitized.id
        }
        syncWidgetAndSchedule()
        return savedId
    }

    suspend fun reorderTasks(orderedTasks: List<TaskEntity>) {
        if (orderedTasks.isEmpty()) return
        val reindexed = orderedTasks.mapIndexed { index, task ->
            task.copy(sortOrder = index)
        }
        taskDao.updateAll(reindexed)
        syncWidgetAndSchedule()
    }

    suspend fun setTaskPaused(task: TaskEntity, paused: Boolean) {
        taskDao.update(task.copy(isPaused = paused))
        syncWidgetAndSchedule()
    }

    suspend fun deleteTask(task: TaskEntity) {
        taskDao.delete(task)
        syncWidgetAndSchedule()
    }

    suspend fun markCompleted(taskId: Long, period: PeriodWindow) {
        val target = taskDao.getById(taskId)?.targetCount?.coerceAtLeast(1) ?: 1
        setCompletionProgress(taskId, period, target)
    }

    suspend fun setCompletionProgress(
        taskId: Long,
        period: PeriodWindow,
        progressCount: Int,
        notifyWidget: Boolean = true,
    ) {
        if (progressCount <= 0) {
            completionDao.deleteForTaskAndPeriod(taskId, period.key)
        } else {
            val nowMs = System.currentTimeMillis()
            val existing = completionDao.getForTaskAndPeriod(taskId, period.key)
            if (existing == null) {
                completionDao.insertIgnore(
                    TaskCompletionEntity(
                        taskId = taskId,
                        periodKey = period.key,
                        periodStartEpochMs = period.start.toInstant().toEpochMilli(),
                        periodEndEpochMs = period.end.toInstant().toEpochMilli(),
                        completedAtEpochMs = nowMs,
                        progressCount = progressCount,
                    ),
                )
            } else {
                completionDao.updateProgress(
                    taskId = taskId,
                    periodKey = period.key,
                    progressCount = progressCount,
                    completedAtEpochMs = nowMs,
                )
            }
        }
        if (notifyWidget) WidgetUpdater.updateAll(context)
    }

    suspend fun incrementCompletion(
        taskId: Long,
        period: PeriodWindow,
        delta: Int = 1,
        notifyWidget: Boolean = true,
    ): Int {
        val task = taskDao.getById(taskId) ?: return 0
        val target = task.targetCount.coerceAtLeast(1)
        val previous = completionDao.getForTaskAndPeriod(taskId, period.key)?.progressCount ?: 0
        val next = (previous + delta).coerceIn(0, target)
        setCompletionProgress(taskId, period, next, notifyWidget = notifyWidget)
        return previous
    }

    suspend fun markCompletedByKey(
        taskId: Long,
        periodKey: String,
        now: ZonedDateTime = ZonedDateTime.now(),
        notifyWidget: Boolean = true,
    ): Boolean {
        val task = taskDao.getById(taskId) ?: return false
        val current = ScheduleEngine.currentPeriodFor(task, now) ?: return false
        if (current.key != periodKey) {
            if (notifyWidget) WidgetUpdater.updateAll(context)
            return false
        }
        val target = task.targetCount.coerceAtLeast(1)
        val previous = completionDao.getForTaskAndPeriod(taskId, current.key)?.progressCount ?: 0
        val next = if (target > 1) (previous + 1).coerceAtMost(target) else 1
        setCompletionProgress(taskId, current, next, notifyWidget = notifyWidget)
        return true
    }

    suspend fun markIncomplete(taskId: Long, periodKey: String, notifyWidget: Boolean = true) {
        completionDao.deleteForTaskAndPeriod(taskId, periodKey)
        if (notifyWidget) WidgetUpdater.updateAll(context)
    }

    suspend fun syncWidgetAndSchedule() {
        WidgetUpdater.updateAll(context)
        val activeTasks = taskDao.getActive()
        RolloverScheduler.scheduleNext(context, activeTasks)
    }
}
