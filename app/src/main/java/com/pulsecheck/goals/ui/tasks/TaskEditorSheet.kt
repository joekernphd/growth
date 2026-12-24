package com.pulsecheck.goals.ui.tasks

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsecheck.goals.data.ScheduleType
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.ScheduleEngine
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    initialTask: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onTogglePause: (TaskEntity) -> Unit,
    onRequestDelete: (TaskEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val isEditing = initialTask != null
    val taskKey = initialTask?.id ?: 0L

    var title by rememberSaveable(taskKey) { mutableStateOf(initialTask?.title ?: "") }
    var notes by rememberSaveable(taskKey) { mutableStateOf(initialTask?.notes ?: "") }
    var scheduleType by rememberSaveable(taskKey) { mutableStateOf(initialTask?.scheduleType ?: ScheduleType.DAILY) }
    var resetHour by rememberSaveable(taskKey) {
        mutableIntStateOf((initialTask?.resetHour ?: TaskEntity.DEFAULT_RESET_HOUR).coerceIn(0, 23))
    }
    var resetMinute by rememberSaveable(taskKey) {
        mutableIntStateOf((initialTask?.resetMinute ?: TaskEntity.DEFAULT_RESET_MINUTE).coerceIn(0, 59))
    }
    var activeDaysMask by rememberSaveable(taskKey) {
        mutableIntStateOf(initialTask?.activeDaysMask ?: 0b0010101)
    }
    var weeklyResetDay by rememberSaveable(taskKey) {
        mutableIntStateOf((initialTask?.weeklyResetDay ?: 1).coerceIn(1, 7))
    }
    var monthlyResetDay by rememberSaveable(taskKey) {
        mutableIntStateOf((initialTask?.monthlyResetDay ?: 1).coerceIn(1, 28))
    }
    var colorHex by rememberSaveable(taskKey) {
        mutableLongStateOf(initialTask?.colorHex ?: TaskEntity.DEFAULT_ACCENT_COLOR)
    }
    var targetCount by rememberSaveable(taskKey) {
        mutableIntStateOf((initialTask?.targetCount ?: TaskEntity.DEFAULT_TARGET_COUNT).coerceIn(1, TaskEntity.MAX_TARGET_COUNT))
    }

    var showTimePicker by rememberSaveable(taskKey) { mutableStateOf(false) }

    val formattedTime = remember(resetHour, resetMinute, is24Hour) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        LocalTime.of(resetHour.coerceIn(0, 23), resetMinute.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }
    val canSave = title.isNotBlank() &&
        (scheduleType != ScheduleType.SPECIFIC_DAYS || activeDaysMask != 0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (isEditing) "Edit Goal" else "New Goal",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Goal or reminder") },
                placeholder = { Text("e.g., Take daily medication") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Quick cue or motivation") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // Accent color picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TaskEntity.ACCENT_COLORS.forEach { preset ->
                        val selected = preset == colorHex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(preset))
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { colorHex = preset },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Schedule type selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Refresh schedule",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ScheduleType.entries.forEach { type ->
                        FilterChip(
                            selected = scheduleType == type,
                            onClick = { scheduleType = type },
                            label = { Text(type.displayName) },
                        )
                    }
                }
            }

            // Schedule-specific options
            when (scheduleType) {
                ScheduleType.DAILY -> Unit

                ScheduleType.SPECIFIC_DAYS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Active days",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DayOfWeek.entries.forEach { dow ->
                                val enabled = ScheduleEngine.isDayEnabled(activeDaysMask, dow)
                                FilterChip(
                                    selected = enabled,
                                    onClick = { activeDaysMask = ScheduleEngine.toggleDay(activeDaysMask, dow) },
                                    label = {
                                        Text(dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                    },
                                )
                            }
                        }
                        if (activeDaysMask == 0) {
                            Text(
                                text = "Select at least one day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                ScheduleType.WEEKLY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Week resets every",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DayOfWeek.entries.forEach { dow ->
                                FilterChip(
                                    selected = weeklyResetDay == dow.value,
                                    onClick = { weeklyResetDay = dow.value },
                                    label = {
                                        Text(dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                    },
                                )
                            }
                        }
                    }
                }

                ScheduleType.MONTHLY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Month resets on day",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Day 1–28 ensures every month resets evenly",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { monthlyResetDay = (monthlyResetDay - 1).coerceAtLeast(1) },
                            enabled = monthlyResetDay > 1,
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Previous day")
                        }
                        Text(
                            text = "$monthlyResetDay",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { monthlyResetDay = (monthlyResetDay + 1).coerceAtMost(28) },
                            enabled = monthlyResetDay < 28,
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Next day")
                        }
                    }
                }
            }

            // Target count (1 = standard check-off, 2+ = incremental goal)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target per cycle",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (targetCount == 1) {
                                "Simple check-off (increase for e.g. 8 glasses)"
                            } else {
                                "Incremental goal · $targetCount steps to complete"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { targetCount = (targetCount - 1).coerceAtLeast(1) },
                        enabled = targetCount > 1,
                    ) {
                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease target")
                    }
                    Text(
                        text = "$targetCount",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = { targetCount = (targetCount + 1).coerceAtMost(TaskEntity.MAX_TARGET_COUNT) },
                        enabled = targetCount < TaskEntity.MAX_TARGET_COUNT,
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Increase target")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 2, 4, 8, 10).forEach { preset ->
                        FilterChip(
                            selected = targetCount == preset,
                            onClick = { targetCount = preset },
                            label = { Text(if (preset == 1) "1×" else "${preset}×") },
                        )
                    }
                }
            }

            // Reset time row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .clickable { showTimePicker = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reset time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "New cycle starts at $formattedTime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Change",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (initialTask != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTogglePause(initialTask) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (initialTask.isPaused) {
                                Icons.Outlined.PlayCircle
                            } else {
                                Icons.Outlined.PauseCircle
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (initialTask.isPaused) "Resume" else "Pause")
                    }
                    OutlinedButton(
                        onClick = { onRequestDelete(initialTask) },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val saved = (initialTask ?: TaskEntity(title = title.trim())).copy(
                            title = title.trim(),
                            notes = notes.trim(),
                            scheduleType = scheduleType,
                            resetHour = resetHour,
                            resetMinute = resetMinute,
                            activeDaysMask = activeDaysMask,
                            weeklyResetDay = weeklyResetDay,
                            monthlyResetDay = monthlyResetDay,
                            colorHex = colorHex,
                            targetCount = targetCount,
                        )
                        onSave(saved)
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (isEditing) "Save" else "Add Goal")
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = resetHour,
            initialMinute = resetMinute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Choose reset time") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetHour = timePickerState.hour
                        resetMinute = timePickerState.minute
                        showTimePicker = false
                    },
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
