package com.pulsecheck.goals.ui.tasks

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ActiveTaskItem
import com.pulsecheck.goals.domain.ScheduleEngine
import com.pulsecheck.goals.ui.TasksUiState
import com.pulsecheck.goals.ui.components.ScoreRing
import com.pulsecheck.goals.widget.GoalsWidgetReceiver

@Composable
fun TasksScreen(
    uiState: TasksUiState,
    onToggleActiveTask: (ActiveTaskItem) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onSwipePause: (TaskEntity) -> Unit,
    onSwipeRequestDelete: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            TodaySummaryCard(
                uiState = uiState,
                onPinWidget = {
                    val manager = AppWidgetManager.getInstance(context)
                    val provider = ComponentName(context, GoalsWidgetReceiver::class.java)
                    if (manager.isRequestPinAppWidgetSupported) {
                        manager.requestPinAppWidget(provider, null, null)
                    } else {
                        Toast.makeText(
                            context,
                            "Long-press your home screen to add the PulseCheck widget.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            )
        }

        if (uiState.activeItems.isEmpty() && uiState.inactiveToday.isEmpty() && uiState.pausedTasks.isEmpty()) {
            item(key = "empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No goals yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap + to create a daily, weekly, or monthly reminder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (uiState.activeItems.isNotEmpty()) {
            item(key = "header_due") {
                SectionLabel("Due now (${uiState.activeItems.size})")
            }
            items(uiState.activeItems, key = { "active_${it.task.id}" }) { item ->
                SwipeableTaskContainer(
                    isPaused = false,
                    onSwiped = { onSwipePause(item.task) },
                ) {
                    ActiveTaskCard(
                        item = item,
                        onToggle = { onToggleActiveTask(item) },
                        onEdit = { onEditTask(item.task) },
                    )
                }
            }
        }

        if (uiState.inactiveToday.isNotEmpty()) {
            item(key = "header_inactive") {
                SectionLabel("Not scheduled today (${uiState.inactiveToday.size})")
            }
            items(uiState.inactiveToday, key = { "inactive_${it.id}" }) { task ->
                SwipeableTaskContainer(
                    isPaused = false,
                    onSwiped = { onSwipePause(task) },
                ) {
                    SimpleTaskCard(
                        task = task,
                        subtitle = ScheduleEngine.formatScheduleSummary(task),
                        badgeText = "Off day",
                        onEdit = { onEditTask(task) },
                    )
                }
            }
        }

        if (uiState.pausedTasks.isNotEmpty()) {
            item(key = "header_paused") {
                SectionLabel("Paused (${uiState.pausedTasks.size}) · swipe to delete")
            }
            items(uiState.pausedTasks, key = { "paused_${it.id}" }) { task ->
                SwipeableTaskContainer(
                    isPaused = true,
                    onSwiped = { onSwipeRequestDelete(task) },
                ) {
                    SimpleTaskCard(
                        task = task,
                        subtitle = ScheduleEngine.formatScheduleSummary(task),
                        badgeText = "Paused",
                        onEdit = { onEditTask(task) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskContainer(
    isPaused: Boolean,
    onSwiped: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onSwiped()
            }
            // Always snap back: Pause moves the item to the Paused section automatically,
            // and Delete always requires explicit dialog confirmation before removal.
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            if (direction == SwipeToDismissBoxValue.Settled) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                val isStart = direction == SwipeToDismissBoxValue.StartToEnd
                val bgColor = if (isPaused) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val fgColor = if (isPaused) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                val icon = if (isPaused) Icons.Outlined.DeleteOutline else Icons.Outlined.PauseCircle
                val label = if (isPaused) "Delete" else "Pause"

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    contentAlignment = if (isStart) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isStart) {
                            Icon(icon, contentDescription = null, tint = fgColor)
                            Text(label, color = fgColor, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(label, color = fgColor, fontWeight = FontWeight.SemiBold)
                            Icon(icon, contentDescription = null, tint = fgColor)
                        }
                    }
                }
            }
        },
        content = { content() },
    )
}

@Composable
private fun TodaySummaryCard(
    uiState: TasksUiState,
    onPinWidget: () -> Unit,
) {
    val score = uiState.todayScore
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreRing(
                percentage = score.percentage,
                size = 86.dp,
                strokeWidth = 9.dp,
                caption = "${score.completed}/${score.scheduled}",
            )
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        score.scheduled == 0 -> "Ready when you are"
                        score.percentage == 100 -> "All goals completed!"
                        else -> "${score.inProgress} left this cycle"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (uiState.yesterdayMissedCount > 0) {
                        "${uiState.yesterdayMissedCount} missed yesterday · check Scores"
                    } else {
                        "Tap a goal to edit · swipe to pause"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onPinWidget,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Widgets,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Widget",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveTaskCard(
    item: ActiveTaskItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    val accent = Color(item.task.colorHex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (item.isCompleted) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.14f))
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (item.isCompleted) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Completed",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.task.notes.isNotBlank() && !item.isCompleted) {
                    Text(
                        text = item.task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.scheduleSummary} · ${item.resetCountdown}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.currentStreak > 0) {
                        Text(
                            text = "${item.currentStreak} streak",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleTaskCard(
    task: TaskEntity,
    subtitle: String,
    badgeText: String,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(task.colorHex).copy(alpha = if (task.isPaused) 0.4f else 0.85f)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$badgeText · $subtitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
    )
}
