package com.pulsecheck.goals

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.PeriodWindow
import com.pulsecheck.goals.ui.MainViewModel
import com.pulsecheck.goals.ui.growth.GrowthScreen
import com.pulsecheck.goals.ui.scores.ScoresScreen
import com.pulsecheck.goals.ui.tasks.TaskEditorSheet
import com.pulsecheck.goals.ui.tasks.TasksScreen
import com.pulsecheck.goals.ui.theme.PulseCheckTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class AppTab(val label: String) {
    TASKS("Goals"),
    SCORES("Scores"),
    GROWTH("Growth"),
}

private data class RetroactiveChange(
    val task: TaskEntity,
    val period: PeriodWindow,
    val markDone: Boolean,
    val dayLabel: String,
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as PulseCheckApplication
        MainViewModel.Factory(app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PulseCheckTheme {
                PulseCheckApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNow()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PulseCheckApp(viewModel: MainViewModel) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.TASKS) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskPendingDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var pendingRetroactive by remember { mutableStateOf<RetroactiveChange?>(null) }

    val tasksState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val scoresState by viewModel.scoresUiState.collectAsStateWithLifecycle()
    val growthState by viewModel.growthUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var snackbarJob by remember { mutableStateOf<Job?>(null) }

    fun showSnackbarMessage(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        // Cancel any pending snackbar coroutine and immediately dismiss the visible message
        // so consecutive actions never stack or queue old undo prompts.
        snackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarJob = scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (res == SnackbarResult.ActionPerformed) {
                onAction?.invoke()
            }
        }
    }

    fun showUndoSnackbar(message: String, onUndo: () -> Unit) {
        showSnackbarMessage(message = message, actionLabel = "Undo", onAction = onUndo)
    }

    fun applyProgressChange(
        task: TaskEntity,
        period: PeriodWindow,
        previousCount: Int,
        nextCount: Int,
    ) {
        val target = task.targetCount.coerceAtLeast(1)
        val clampedNext = nextCount.coerceIn(0, target)
        if (clampedNext == previousCount) return
        viewModel.setCompletionProgress(task.id, period, clampedNext)
        val message = when {
            clampedNext >= target -> "Completed \"${task.title}\" ($clampedNext/$target)"
            clampedNext == 0 -> "Reset \"${task.title}\" (0/$target)"
            else -> "Logged \"${task.title}\" ($clampedNext/$target)"
        }
        showUndoSnackbar(message) {
            viewModel.setCompletionProgress(task.id, period, previousCount)
        }
    }

    fun applyCompletionChange(
        task: TaskEntity,
        period: PeriodWindow,
        markDone: Boolean,
        completedMessage: String = "Completed \"${task.title}\"",
    ) {
        if (markDone) {
            viewModel.markCompleted(task.id, period)
            showUndoSnackbar(completedMessage) {
                viewModel.markIncomplete(task.id, period.key)
            }
        } else {
            viewModel.markIncomplete(task.id, period.key)
            showUndoSnackbar("Marked \"${task.title}\" incomplete") {
                viewModel.markCompleted(task.id, period)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            AppTab.TASKS -> "growth"
                            AppTab.SCORES -> "Scores & History"
                            AppTab.GROWTH -> "Growth"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (selectedTab == AppTab.TASKS) {
                FloatingActionButton(
                    onClick = {
                        editingTask = null
                        editorVisible = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add goal")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == AppTab.TASKS,
                    onClick = { selectedTab = AppTab.TASKS },
                    icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                    label = { Text(AppTab.TASKS.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SCORES,
                    onClick = { selectedTab = AppTab.SCORES },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                    label = { Text(AppTab.SCORES.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.GROWTH,
                    onClick = { selectedTab = AppTab.GROWTH },
                    icon = { Icon(Icons.Outlined.Park, contentDescription = null) },
                    label = { Text(AppTab.GROWTH.label) },
                )
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            AppTab.TASKS -> {
                TasksScreen(
                    uiState = tasksState,
                    onToggleActiveTask = { item ->
                        if (item.isIncremental) {
                            val next = if (item.isCompleted) 0 else (item.progressCount + 1)
                            applyProgressChange(
                                task = item.task,
                                period = item.period,
                                previousCount = item.progressCount,
                                nextCount = next,
                            )
                        } else {
                            applyCompletionChange(
                                task = item.task,
                                period = item.period,
                                markDone = !item.isCompleted,
                            )
                        }
                    },
                    onAdjustProgress = { item, nextCount ->
                        applyProgressChange(
                            task = item.task,
                            period = item.period,
                            previousCount = item.progressCount,
                            nextCount = nextCount,
                        )
                    },
                    onSwipeComplete = { item ->
                        if (item.isIncremental) {
                            applyProgressChange(
                                task = item.task,
                                period = item.period,
                                previousCount = item.progressCount,
                                nextCount = item.progressCount + 1,
                            )
                        } else {
                            applyCompletionChange(
                                task = item.task,
                                period = item.period,
                                markDone = true,
                            )
                        }
                    },
                    onSwipeUncomplete = { item ->
                        if (item.isIncremental) {
                            applyProgressChange(
                                task = item.task,
                                period = item.period,
                                previousCount = item.progressCount,
                                nextCount = item.progressCount - 1,
                            )
                        } else {
                            applyCompletionChange(
                                task = item.task,
                                period = item.period,
                                markDone = false,
                            )
                        }
                    },
                    onReorderActiveTasks = viewModel::reorderTasks,
                    onEditTask = { task ->
                        editingTask = task
                        editorVisible = true
                    },
                    modifier = Modifier.padding(innerPadding),
                )
            }

            AppTab.SCORES -> {
                ScoresScreen(
                    uiState = scoresState,
                    onSelectRange = viewModel::selectScoreRange,
                    onShiftPeriod = viewModel::shiftScorePeriod,
                    onJumpToWeek = viewModel::jumpToWeekOf,
                    onJumpToDay = viewModel::jumpToDay,
                    onAdjustDailyProgress = { task, period, previousCount, nextCount ->
                        applyProgressChange(
                            task = task,
                            period = period,
                            previousCount = previousCount,
                            nextCount = nextCount,
                        )
                    },
                    onRequestRetroactiveChange = { task, period, markDone ->
                        if (scoresState.periodOffset < 0) {
                            pendingRetroactive = RetroactiveChange(
                                task = task,
                                period = period,
                                markDone = markDone,
                                dayLabel = scoresState.periodLabel,
                            )
                        } else {
                            applyCompletionChange(
                                task = task,
                                period = period,
                                markDone = markDone,
                            )
                        }
                    },
                    modifier = Modifier.padding(innerPadding),
                )
            }

            AppTab.GROWTH -> {
                GrowthScreen(
                    uiState = growthState,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }

    if (editorVisible) {
        TaskEditorSheet(
            initialTask = editingTask,
            onDismiss = { editorVisible = false },
            onSave = { task ->
                viewModel.saveTask(task)
                editorVisible = false
            },
            onTogglePause = { task ->
                val nextPaused = !task.isPaused
                viewModel.setTaskPaused(task, nextPaused)
                editorVisible = false
                showSnackbarMessage(
                    message = if (nextPaused) "Paused \"${task.title}\"" else "Resumed \"${task.title}\"",
                )
            },
            onRequestDelete = { task ->
                editorVisible = false
                taskPendingDelete = task
            },
        )
    }

    val pendingDelete = taskPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { taskPendingDelete = null },
            title = { Text("Delete goal?") },
            text = {
                Text("This will permanently delete \"${pendingDelete.title}\" and its completion history.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTask(pendingDelete)
                        taskPendingDelete = null
                        showSnackbarMessage("Deleted \"${pendingDelete.title}\"")
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { taskPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    val retro = pendingRetroactive
    if (retro != null) {
        val currentStateText = if (retro.markDone) "incomplete / missed" else "completed"
        val nextStateText = if (retro.markDone) "completed" else "incomplete"
        AlertDialog(
            onDismissRequest = { pendingRetroactive = null },
            title = { Text("Update past day?") },
            text = {
                Text(
                    "Change \"${retro.task.title}\" for ${retro.dayLabel} from $currentStateText to $nextStateText?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRetroactive = null
                        applyCompletionChange(
                            task = retro.task,
                            period = retro.period,
                            markDone = retro.markDone,
                            completedMessage = "Marked \"${retro.task.title}\" completed",
                        )
                    },
                ) {
                    Text(if (retro.markDone) "Mark done" else "Mark incomplete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRetroactive = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
