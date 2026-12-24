package com.pulsecheck.goals.ui.tasks

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ActiveTaskItem
import com.pulsecheck.goals.domain.ScheduleEngine
import com.pulsecheck.goals.ui.TasksUiState
import com.pulsecheck.goals.ui.components.ScoreRing
import com.pulsecheck.goals.ui.components.SwipeToChartContainer
import com.pulsecheck.goals.widget.GoalsWidgetReceiver

@Composable
fun TasksScreen(
    uiState: TasksUiState,
    onToggleActiveTask: (ActiveTaskItem) -> Unit,
    onAdjustProgress: (ActiveTaskItem, Int) -> Unit,
    onSwipeComplete: (ActiveTaskItem) -> Unit,
    onSwipeUncomplete: (ActiveTaskItem) -> Unit,
    onReorderActiveTasks: (List<TaskEntity>) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var localActiveItems by remember { mutableStateOf(uiState.activeItems) }
    var draggingTaskId by remember { mutableStateOf<Long?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uiState.activeItems, draggingTaskId) {
        if (draggingTaskId == null) {
            localActiveItems = uiState.activeItems
        }
    }

    val latestReorderCallback by rememberUpdatedState(onReorderActiveTasks)
    val latestItems by rememberUpdatedState(localActiveItems)

    LazyColumn(
        state = listState,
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
                            "Long-press your home screen to add the growth widget.",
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

        if (localActiveItems.isNotEmpty()) {
            item(key = "header_due") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Due now (${localActiveItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (localActiveItems.size > 1) {
                        Text(
                            text = "Hold & drag to reorder",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            itemsIndexed(
                items = localActiveItems,
                key = { _, item -> "active_${item.task.id}" },
            ) { index, item ->
                val isDragging = draggingTaskId == item.task.id
                val itemKey = "active_${item.task.id}"
                val canMoveUp = index > 0
                val canMoveDown = index < localActiveItems.lastIndex

                val canSwipeRight = if (item.isIncremental) {
                    item.progressCount < item.targetCount
                } else {
                    !item.isCompleted
                }
                val canSwipeLeft = if (item.isIncremental) {
                    item.progressCount > 0
                } else {
                    item.isCompleted
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) draggingOffsetY else 0f
                            val scale = if (isDragging) 1.03f else 1f
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = if (isDragging) 16f else 0f
                        }
                        .semantics {
                            val moveActions = buildList {
                                if (canMoveUp) {
                                    add(
                                        CustomAccessibilityAction("Move up") {
                                            val updated = latestItems.toMutableList()
                                            val moved = updated.removeAt(index)
                                            updated.add(index - 1, moved)
                                            localActiveItems = updated
                                            latestReorderCallback(updated.map { it.task })
                                            true
                                        },
                                    )
                                }
                                if (canMoveDown) {
                                    add(
                                        CustomAccessibilityAction("Move down") {
                                            val updated = latestItems.toMutableList()
                                            val moved = updated.removeAt(index)
                                            updated.add(index + 1, moved)
                                            localActiveItems = updated
                                            latestReorderCallback(updated.map { it.task })
                                            true
                                        },
                                    )
                                }
                            }
                            if (moveActions.isNotEmpty()) {
                                customActions = moveActions
                            }
                        }
                        .pointerInput(item.task.id, localActiveItems.size > 1) {
                            if (localActiveItems.size <= 1) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingTaskId = item.task.id
                                    draggingOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    val finalOrder = latestItems.map { it.task }
                                    draggingTaskId = null
                                    draggingOffsetY = 0f
                                    latestReorderCallback(finalOrder)
                                },
                                onDragCancel = {
                                    draggingTaskId = null
                                    draggingOffsetY = 0f
                                    localActiveItems = uiState.activeItems
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    draggingOffsetY += dragAmount.y
                                    val currentList = latestItems
                                    val currentIndex = currentList.indexOfFirst { it.task.id == item.task.id }
                                    if (currentIndex == -1) return@detectDragGesturesAfterLongPress

                                    val visibleItems = listState.layoutInfo.visibleItemsInfo
                                    val currentInfo = visibleItems.firstOrNull { it.key == itemKey }
                                        ?: return@detectDragGesturesAfterLongPress
                                    val currentCenter = currentInfo.offset + (currentInfo.size / 2f) + draggingOffsetY

                                    val targetEntry = currentList.indices.firstNotNullOfOrNull { candidateIdx ->
                                        if (candidateIdx == currentIndex) return@firstNotNullOfOrNull null
                                        val candidateKey = "active_${currentList[candidateIdx].task.id}"
                                        val info = visibleItems.firstOrNull { it.key == candidateKey }
                                            ?: return@firstNotNullOfOrNull null
                                        val top = info.offset.toFloat()
                                        val bottom = (info.offset + info.size).toFloat()
                                        if (currentCenter in top..bottom) candidateIdx to info else null
                                    }

                                    if (targetEntry != null) {
                                        val (targetIndex, targetInfo) = targetEntry
                                        val updated = currentList.toMutableList()
                                        val moved = updated.removeAt(currentIndex)
                                        updated.add(targetIndex, moved)
                                        localActiveItems = updated
                                        draggingOffsetY += (currentInfo.offset - targetInfo.offset).toFloat()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                            )
                        },
                ) {
                    SwipeToChartContainer(
                        accentColor = Color(item.task.colorHex),
                        isCompleted = item.isCompleted,
                        enabled = draggingTaskId == null,
                        canSwipeRight = canSwipeRight,
                        canSwipeLeft = canSwipeLeft,
                        rightActionLabel = if (item.isIncremental) {
                            "Release for +1 (${item.progressCount + 1}/${item.targetCount})"
                        } else {
                            "Release to complete"
                        },
                        leftActionLabel = if (item.isIncremental) {
                            "Release for −1 (${(item.progressCount - 1).coerceAtLeast(0)}/${item.targetCount})"
                        } else {
                            "Release to unchart"
                        },
                        rightAccessibilityLabel = if (item.isIncremental) "Add 1 progress" else "Mark complete",
                        leftAccessibilityLabel = if (item.isIncremental) "Remove 1 progress" else "Mark incomplete",
                        onSwipeComplete = { onSwipeComplete(item) },
                        onSwipeUncomplete = { onSwipeUncomplete(item) },
                    ) {
                        ActiveTaskCard(
                            item = item,
                            onToggle = { onToggleActiveTask(item) },
                            onAdjustProgress = { nextCount -> onAdjustProgress(item, nextCount) },
                            onEdit = { onEditTask(item.task) },
                        )
                    }
                }
            }
        }

        if (uiState.inactiveToday.isNotEmpty()) {
            item(key = "header_inactive") {
                SectionLabel("Not scheduled today (${uiState.inactiveToday.size})")
            }
            items(uiState.inactiveToday, key = { "inactive_${it.id}" }) { task ->
                SimpleTaskCard(
                    task = task,
                    subtitle = ScheduleEngine.formatScheduleSummary(task),
                    badgeText = "Off day",
                    onEdit = { onEditTask(task) },
                )
            }
        }

        if (uiState.pausedTasks.isNotEmpty()) {
            item(key = "header_paused") {
                SectionLabel("Paused (${uiState.pausedTasks.size})")
            }
            items(uiState.pausedTasks, key = { "paused_${it.id}" }) { task ->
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
                        "Swipe right to complete · hold to reorder"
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
    onAdjustProgress: (Int) -> Unit,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (item.isCompleted) accent else accent.copy(alpha = 0.14f))
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.isCompleted) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Completed",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (item.isIncremental) {
                        Text(
                            text = "${item.progressCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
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
                                color = accent,
                            )
                        }
                    }
                }

                if (item.isIncremental) {
                    Spacer(modifier = Modifier.width(8.dp))
                    IncrementalStepper(
                        progressCount = item.progressCount,
                        targetCount = item.targetCount,
                        accent = accent,
                        onDecrement = { onAdjustProgress(item.progressCount - 1) },
                        onIncrement = { onAdjustProgress(item.progressCount + 1) },
                    )
                }
            }

            if (item.isIncremental) {
                val fraction = (item.progressCount.toFloat() / item.targetCount.toFloat()).coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun IncrementalStepper(
    progressCount: Int,
    targetCount: Int,
    accent: Color,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = progressCount > 0, onClick = onDecrement),
            shape = CircleShape,
            color = accent.copy(alpha = if (progressCount > 0) 0.14f else 0.05f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = "Decrease progress",
                    tint = if (progressCount > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = "$progressCount/$targetCount",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
        Surface(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = progressCount < targetCount, onClick = onIncrement),
            shape = CircleShape,
            color = accent.copy(alpha = if (progressCount < targetCount) 0.14f else 0.05f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Increase progress",
                    tint = if (progressCount < targetCount) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp),
                )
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
                    .background(Color(task.colorHex).copy(alpha = if (task.isPaused) 0.45f else 0.9f)),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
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
