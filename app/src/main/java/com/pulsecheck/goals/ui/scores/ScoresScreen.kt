package com.pulsecheck.goals.ui.scores

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsecheck.goals.data.TaskEntity
import com.pulsecheck.goals.domain.MissedPeriodEntry
import com.pulsecheck.goals.domain.PeriodWindow
import com.pulsecheck.goals.domain.ScoreRange
import com.pulsecheck.goals.domain.TaskScoreBreakdown
import com.pulsecheck.goals.ui.ScoresUiState
import com.pulsecheck.goals.ui.components.ScoreBarChart
import com.pulsecheck.goals.ui.components.ScoreRing
import com.pulsecheck.goals.ui.components.SwipeToChartContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(
    uiState: ScoresUiState,
    onSelectRange: (ScoreRange) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onRequestRetroactiveChange: (TaskEntity, PeriodWindow, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.analytics.summary
    val isDailyView = uiState.selectedRange == ScoreRange.DAILY

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "range_picker") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ScoreRange.entries.forEachIndexed { index, range ->
                    SegmentedButton(
                        selected = uiState.selectedRange == range,
                        onClick = { onSelectRange(range) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ScoreRange.entries.size,
                        ),
                    ) {
                        Text(range.label)
                    }
                }
            }
        }

        item(key = "period_nav") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { onShiftPeriod(-1) }) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous period")
                }
                Text(
                    text = uiState.periodLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = { onShiftPeriod(1) },
                    enabled = uiState.canGoForward,
                ) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Next period")
                }
            }
        }

        item(key = "score_hero") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ScoreRing(
                            percentage = summary.percentage,
                            size = 92.dp,
                            strokeWidth = 10.dp,
                            caption = "${summary.completed}/${summary.scheduled}",
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatColumn(
                                label = "Done",
                                value = "${summary.completed}",
                                valueColor = MaterialTheme.colorScheme.primary,
                            )
                            StatColumn(
                                label = "Missed",
                                value = "${summary.missed}",
                                valueColor = if (summary.missed > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            StatColumn(
                                label = "Open",
                                value = "${summary.inProgress}",
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (uiState.analytics.trendPoints.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = when (uiState.selectedRange) {
                                ScoreRange.DAILY -> "Last 7 days"
                                ScoreRange.WEEKLY -> "Last 8 weeks"
                                ScoreRange.MONTHLY -> "Last 6 months"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ScoreBarChart(points = uiState.analytics.trendPoints)
                    }
                }
            }
        }

        if (uiState.analytics.taskBreakdowns.isEmpty()) {
            item(key = "empty_scores") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No scheduled goals in this period",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Check off goals from the widget or app to build your score history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item(key = "breakdown_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "By goal",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isDailyView) {
                        Text(
                            text = "Swipe right to complete · left to undo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(
                items = uiState.analytics.taskBreakdowns,
                key = { "breakdown_${it.task.id}" },
            ) { breakdown ->
                val window = breakdown.periodWindow
                val dailyEnabled = isDailyView && window != null
                var hintTrigger by remember { mutableIntStateOf(0) }
                SwipeToChartContainer(
                    accentColor = Color(breakdown.task.colorHex),
                    isCompleted = breakdown.isCompletedInPeriod,
                    enabled = dailyEnabled,
                    hintTrigger = hintTrigger,
                    onSwipeComplete = {
                        if (window != null) {
                            onRequestRetroactiveChange(breakdown.task, window, true)
                        }
                    },
                    onSwipeUncomplete = {
                        if (window != null) {
                            onRequestRetroactiveChange(breakdown.task, window, false)
                        }
                    },
                ) {
                    TaskBreakdownCard(
                        breakdown = breakdown,
                        isDailyView = dailyEnabled,
                        onTapHint = if (dailyEnabled) {
                            { hintTrigger += 1 }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        if (uiState.analytics.missedEntries.isNotEmpty()) {
            item(key = "missed_header") {
                Text(
                    text = "Missed (${uiState.analytics.missedEntries.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
            }
            items(
                items = uiState.analytics.missedEntries.take(20),
                key = { "missed_${it.task.id}_${it.period.key}" },
            ) { entry ->
                MissedEntryCard(
                    entry = entry,
                    onMarkComplete = if (isDailyView) {
                        { onRequestRetroactiveChange(entry.task, entry.period, true) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TaskBreakdownCard(
    breakdown: TaskScoreBreakdown,
    isDailyView: Boolean,
    onTapHint: (() -> Unit)? = null,
) {
    val accent = Color(breakdown.task.colorHex)
    val progress = ((breakdown.percentage ?: 0) / 100f).coerceIn(0f, 1f)
    val doneInSingle = isDailyView && breakdown.isCompletedInPeriod

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onTapHint != null) Modifier.clickable(onClick = onTapHint) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (doneInSingle) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isDailyView) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (doneInSingle) accent else Color.Transparent)
                            .then(
                                if (!doneInSingle) {
                                    Modifier.border(2.dp, accent, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (doneInSingle) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Completed",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Text(
                    text = breakdown.task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (doneInSingle) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (doneInSingle) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isDailyView) {
                        when {
                            doneInSingle -> "Done"
                            breakdown.missed > 0 -> "Missed"
                            else -> "Open"
                        }
                    } else if (breakdown.percentage != null) {
                        "${breakdown.percentage}%"
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        doneInSingle -> accent
                        isDailyView && breakdown.missed > 0 -> MaterialTheme.colorScheme.error
                        isDailyView -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
            }
            if (!isDailyView) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${breakdown.completed}/${breakdown.scheduled} done" +
                        if (breakdown.missed > 0) " · ${breakdown.missed} missed" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (breakdown.missed > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = "Streak ${breakdown.currentStreak} · Best ${breakdown.bestStreak}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MissedEntryCard(
    entry: MissedPeriodEntry,
    onMarkComplete: (() -> Unit)?,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onMarkComplete != null) Modifier.clickable(onClick = onMarkComplete) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = entry.task.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (onMarkComplete != null) "Mark done · ${entry.label}" else entry.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
