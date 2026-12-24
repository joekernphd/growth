package com.pulsecheck.goals.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pulsecheck.goals.data.PulseCheckRepository
import com.pulsecheck.goals.data.TaskCompletionEntity
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ActiveTaskItem
import com.pulsecheck.goals.domain.PeriodAnalytics
import com.pulsecheck.goals.domain.PeriodWindow
import com.pulsecheck.goals.domain.ScheduleEngine
import com.pulsecheck.goals.domain.ScoreCalculator
import com.pulsecheck.goals.domain.ScoreRange
import com.pulsecheck.goals.domain.ScoreSummary
import com.pulsecheck.goals.domain.TreeGrowthCalculator
import com.pulsecheck.goals.domain.TreeGrowthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class TasksUiState(
    val activeItems: List<ActiveTaskItem> = emptyList(),
    val todayScore: ScoreSummary = ScoreSummary(0, 0, 0, 0, null),
    val inactiveToday: List<TaskEntity> = emptyList(),
    val pausedTasks: List<TaskEntity> = emptyList(),
    val yesterdayMissedCount: Int = 0,
)

data class ScoresUiState(
    val selectedRange: ScoreRange = ScoreRange.DAILY,
    val periodOffset: Int = 0,
    val periodLabel: String = "",
    val canGoForward: Boolean = false,
    val analytics: PeriodAnalytics = PeriodAnalytics(
        summary = ScoreSummary(0, 0, 0, 0, null),
        trendPoints = emptyList(),
        taskBreakdowns = emptyList(),
        missedEntries = emptyList(),
    ),
)

private data class ScoresControl(
    val range: ScoreRange = ScoreRange.DAILY,
    val offset: Int = 0,
    val refreshTick: Int = 0,
)

class MainViewModel(private val repository: PulseCheckRepository) : ViewModel() {

    private val dayLabelFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
    private val shortRangeFmt = DateTimeFormatter.ofPattern("MMM d")
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

    private val scoresControl = MutableStateFlow(ScoresControl())
    private val tasksTick = MutableStateFlow(0)

    val tasksUiState: StateFlow<TasksUiState> = combine(
        repository.observeTasks(),
        repository.observeCompletions(),
        tasksTick,
    ) { tasks, completions, _ ->
        buildTasksUiState(tasks, completions)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState(),
    )

    val scoresUiState: StateFlow<ScoresUiState> = combine(
        repository.observeTasks(),
        repository.observeCompletions(),
        scoresControl,
    ) { tasks, completions, control ->
        buildScoresUiState(tasks, completions, control)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScoresUiState(),
    )

    val growthUiState: StateFlow<TreeGrowthState> = combine(
        repository.observeTasks(),
        repository.observeCompletions(),
        tasksTick,
    ) { tasks, completions, _ ->
        val now = ZonedDateTime.now()
        val effectiveToday = ScheduleEngine.effectiveToday(tasks, now)
        TreeGrowthCalculator.calculate(
            completions = completions,
            now = now,
            zoneId = now.zone,
            today = effectiveToday,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TreeGrowthState(),
    )

    fun refreshNow() {
        tasksTick.update { it + 1 }
        scoresControl.update { it.copy(refreshTick = it.refreshTick + 1) }
        viewModelScope.launch {
            repository.syncWidgetAndSchedule()
        }
    }

    fun selectScoreRange(range: ScoreRange) {
        scoresControl.update { it.copy(range = range, offset = 0) }
    }

    fun shiftScorePeriod(delta: Int) {
        scoresControl.update { current ->
            val next = (current.offset + delta).coerceAtMost(0)
            current.copy(offset = next)
        }
    }

    fun jumpToWeekOf(date: LocalDate) {
        val now = ZonedDateTime.now()
        val currentMonday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val targetMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weeksDiff = ChronoUnit.WEEKS.between(currentMonday, targetMonday).toInt().coerceAtMost(0)
        scoresControl.update { current ->
            current.copy(range = ScoreRange.WEEKLY, offset = weeksDiff)
        }
    }

    fun jumpToDay(date: LocalDate) {
        val now = ZonedDateTime.now()
        val daysDiff = ChronoUnit.DAYS.between(now.toLocalDate(), date).toInt().coerceAtMost(0)
        scoresControl.update { current ->
            current.copy(range = ScoreRange.DAILY, offset = daysDiff)
        }
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.upsertTask(task)
        }
    }

    fun reorderTasks(orderedTasks: List<TaskEntity>) {
        viewModelScope.launch {
            repository.reorderTasks(orderedTasks)
        }
    }

    fun setTaskPaused(task: TaskEntity, paused: Boolean) {
        viewModelScope.launch {
            repository.setTaskPaused(task, paused)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    fun markCompleted(taskId: Long, period: PeriodWindow) {
        viewModelScope.launch {
            repository.markCompleted(taskId, period)
        }
    }

    fun setCompletionProgress(taskId: Long, period: PeriodWindow, progressCount: Int) {
        viewModelScope.launch {
            repository.setCompletionProgress(taskId, period, progressCount)
        }
    }

    fun markIncomplete(taskId: Long, periodKey: String) {
        viewModelScope.launch {
            repository.markIncomplete(taskId, periodKey)
        }
    }

    private fun buildTasksUiState(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
    ): TasksUiState {
        val now = ZonedDateTime.now()
        val activeItems = ScoreCalculator.buildActiveTaskItems(tasks, completions, now)
        val activeIds = activeItems.map { it.task.id }.toSet()
        val paused = tasks.filter { it.isPaused }
        val inactiveToday = tasks.filter { !it.isPaused && it.id !in activeIds }
        val yesterday = ScheduleEngine.effectiveToday(tasks, now).minusDays(1)
        val yesterdayMissed = ScoreCalculator.computeDaySummary(
            tasks = tasks,
            completions = completions,
            date = yesterday,
            zoneId = now.zone,
            now = now,
        ).missed

        return TasksUiState(
            activeItems = activeItems,
            todayScore = ScoreCalculator.computeCurrentScore(activeItems),
            inactiveToday = inactiveToday,
            pausedTasks = paused,
            yesterdayMissedCount = yesterdayMissed,
        )
    }

    private fun buildScoresUiState(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        control: ScoresControl,
    ): ScoresUiState {
        val now = ZonedDateTime.now()
        val zone = now.zone
        val today = ScheduleEngine.effectiveToday(tasks, now)
        val locale = Locale.getDefault()
        val dayFmt = dayLabelFmt.withLocale(locale)
        val rangeFmt = shortRangeFmt.withLocale(locale)
        val monthFmt = monthYearFmt.withLocale(locale)

        return when (control.range) {
            ScoreRange.DAILY -> {
                val targetDate = today.plusDays(control.offset.toLong())
                val label = when (control.offset) {
                    0 -> "Today · ${targetDate.format(rangeFmt)}"
                    -1 -> "Yesterday · ${targetDate.format(rangeFmt)}"
                    else -> targetDate.format(dayFmt)
                }
                ScoresUiState(
                    selectedRange = ScoreRange.DAILY,
                    periodOffset = control.offset,
                    periodLabel = label,
                    canGoForward = control.offset < 0,
                    analytics = ScoreCalculator.computeDailyAnalytics(
                        tasks = tasks,
                        completions = completions,
                        date = targetDate,
                        zoneId = zone,
                        now = now,
                        today = today,
                    ),
                )
            }

            ScoreRange.WEEKLY -> {
                val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val targetMonday = currentMonday.plusWeeks(control.offset.toLong())
                val targetSunday = targetMonday.plusDays(6)
                val label = when (control.offset) {
                    0 -> "This week · ${targetMonday.format(rangeFmt)} – ${targetSunday.format(rangeFmt)}"
                    -1 -> "Last week · ${targetMonday.format(rangeFmt)} – ${targetSunday.format(rangeFmt)}"
                    else -> "${targetMonday.format(rangeFmt)} – ${targetSunday.format(rangeFmt)}"
                }
                ScoresUiState(
                    selectedRange = ScoreRange.WEEKLY,
                    periodOffset = control.offset,
                    periodLabel = label,
                    canGoForward = control.offset < 0,
                    analytics = ScoreCalculator.computeWeeklyAnalytics(
                        tasks = tasks,
                        completions = completions,
                        weekStart = targetMonday,
                        zoneId = zone,
                        now = now,
                        today = today,
                    ),
                )
            }

            ScoreRange.MONTHLY -> {
                val targetYm = YearMonth.from(today).plusMonths(control.offset.toLong())
                ScoresUiState(
                    selectedRange = ScoreRange.MONTHLY,
                    periodOffset = control.offset,
                    periodLabel = targetYm.atDay(1).format(monthFmt),
                    canGoForward = control.offset < 0,
                    analytics = ScoreCalculator.computeMonthlyAnalytics(
                        tasks = tasks,
                        completions = completions,
                        yearMonth = targetYm,
                        zoneId = zone,
                        now = now,
                        today = today,
                    ),
                )
            }
        }
    }

    class Factory(private val repository: PulseCheckRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return MainViewModel(repository) as T
        }
    }
}
