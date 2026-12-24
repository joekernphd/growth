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
    var selectedTab by remember { mutableStateOf(AppTab.TASKS) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskPendingDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var pendingRetroactive by remember { mutableStateOf<RetroactiveChange?>(null) }

    val tasksState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val scoresState by viewModel.scoresUiState.collectAsStateWithLifecycle()
    val growthState by viewModel.growthUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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
                        if (item.isCompleted) {
                            viewModel.markIncomplete(item.task.id, item.period.key)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Marked \"${item.task.title}\" incomplete",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markCompleted(item.task.id, item.period)
                                }
                            }
                        } else {
                            viewModel.markCompleted(item.task.id, item.period)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Completed \"${item.task.title}\"",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markIncomplete(item.task.id, item.period.key)
                                }
                            }
                        }
                    },
                    onSwipeComplete = { item ->
                        viewModel.markCompleted(item.task.id, item.period)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = "Completed \"${item.task.title}\"",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.markIncomplete(item.task.id, item.period.key)
                            }
                        }
                    },
                    onSwipeUncomplete = { item ->
                        viewModel.markIncomplete(item.task.id, item.period.key)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = "Marked \"${item.task.title}\" incomplete",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.markCompleted(item.task.id, item.period)
                            }
                        }
                    },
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
                    onRequestRetroactiveChange = { task, period, markDone ->
                        if (scoresState.periodOffset < 0) {
                            pendingRetroactive = RetroactiveChange(
                                task = task,
                                period = period,
                                markDone = markDone,
                                dayLabel = scoresState.periodLabel,
                            )
                        } else if (markDone) {
                            viewModel.markCompleted(task.id, period)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Completed \"${task.title}\"",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markIncomplete(task.id, period.key)
                                }
                            }
                        } else {
                            viewModel.markIncomplete(task.id, period.key)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Marked \"${task.title}\" incomplete",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markCompleted(task.id, period)
                                }
                            }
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
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = if (nextPaused) "Paused \"${task.title}\"" else "Resumed \"${task.title}\"",
                        duration = SnackbarDuration.Short,
                    )
                }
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
                        scope.launch {
                            snackbarHostState.showSnackbar("Deleted \"${pendingDelete.title}\"")
                        }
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
                        if (retro.markDone) {
                            viewModel.markCompleted(retro.task.id, retro.period)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Marked \"${retro.task.title}\" completed",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markIncomplete(retro.task.id, retro.period.key)
                                }
                            }
                        } else {
                            viewModel.markIncomplete(retro.task.id, retro.period.key)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Marked \"${retro.task.title}\" incomplete",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.markCompleted(retro.task.id, retro.period)
                                }
                            }
                        }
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
