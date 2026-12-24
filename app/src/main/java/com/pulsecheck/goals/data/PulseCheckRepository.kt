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

    suspend fun setTaskPaused(task: TaskEntity, paused: Boolean) {
        taskDao.update(task.copy(isPaused = paused))
        syncWidgetAndSchedule()
    }

    suspend fun deleteTask(task: TaskEntity) {
        taskDao.delete(task)
        syncWidgetAndSchedule()
    }

    suspend fun markCompleted(taskId: Long, period: PeriodWindow) {
        val entity = TaskCompletionEntity(
            taskId = taskId,
            periodKey = period.key,
            periodStartEpochMs = period.start.toInstant().toEpochMilli(),
            periodEndEpochMs = period.end.toInstant().toEpochMilli(),
            completedAtEpochMs = System.currentTimeMillis(),
        )
        completionDao.insertIgnore(entity)
        WidgetUpdater.updateAll(context)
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
        val entity = TaskCompletionEntity(
            taskId = taskId,
            periodKey = current.key,
            periodStartEpochMs = current.start.toInstant().toEpochMilli(),
            periodEndEpochMs = current.end.toInstant().toEpochMilli(),
            completedAtEpochMs = System.currentTimeMillis(),
        )
        completionDao.insertIgnore(entity)
        if (notifyWidget) WidgetUpdater.updateAll(context)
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
