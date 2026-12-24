package com.pulsecheck.goals.ui.scores

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.pulsecheck.goals.domain.SubPeriodStatus
import com.pulsecheck.goals.domain.TaskScoreBreakdown
import com.pulsecheck.goals.ui.ScoresUiState
import com.pulsecheck.goals.ui.components.ScoreBarChart
import com.pulsecheck.goals.ui.components.ScoreRing
import com.pulsecheck.goals.ui.components.SwipeToChartContainer
import java.time.LocalDate

private val LongSetSaver = listSaver<Set<Long>, Long>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(
    uiState: ScoresUiState,
    onSelectRange: (ScoreRange) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onJumpToWeek: (LocalDate) -> Unit,
    onJumpToDay: (LocalDate) -> Unit,
    onAdjustDailyProgress: (TaskEntity, PeriodWindow, Int, Int) -> Unit,
    onRequestRetroactiveChange: (TaskEntity, PeriodWindow, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.analytics.summary
    val isDailyView = uiState.selectedRange == ScoreRange.DAILY
    val isWeeklyView = uiState.selectedRange == ScoreRange.WEEKLY
    val isMonthlyView = uiState.selectedRange == ScoreRange.MONTHLY

    var expandedTaskIds by rememberSaveable(
        uiState.selectedRange,
        uiState.periodOffset,
        stateSaver = LongSetSaver,
    ) {
        mutableStateOf(emptySet())
    }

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
                    Text(
                        text = when {
                            isDailyView -> "Swipe right to complete · left to undo"
                            isWeeklyView -> "Tap a goal to see daily check-offs"
                            else -> "Tap a goal to see weekly health"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(
                items = uiState.analytics.taskBreakdowns,
                key = { "breakdown_${it.task.id}" },
            ) { breakdown ->
                val window = breakdown.periodWindow
                val dailyEnabled = isDailyView && window != null
                val expandable = (isWeeklyView || isMonthlyView) && breakdown.subPeriods.isNotEmpty()
                val isExpanded = breakdown.task.id in expandedTaskIds
                var hintTrigger by remember { mutableIntStateOf(0) }

                val canSwipeRight = if (dailyEnabled && breakdown.isIncremental) {
                    breakdown.progressCount < breakdown.targetCount
                } else {
                    !breakdown.isCompletedInPeriod
                }
                val canSwipeLeft = if (dailyEnabled && breakdown.isIncremental) {
                    breakdown.progressCount > 0
                } else {
                    breakdown.isCompletedInPeriod
                }

                SwipeToChartContainer(
                    accentColor = Color(breakdown.task.colorHex),
                    isCompleted = breakdown.isCompletedInPeriod,
                    enabled = dailyEnabled,
                    canSwipeRight = canSwipeRight,
                    canSwipeLeft = canSwipeLeft,
                    rightActionLabel = if (breakdown.isIncremental) {
                        "Release for +1 (${breakdown.progressCount + 1}/${breakdown.targetCount})"
                    } else {
                        "Release to complete"
                    },
                    leftActionLabel = if (breakdown.isIncremental) {
                        "Release for −1 (${(breakdown.progressCount - 1).coerceAtLeast(0)}/${breakdown.targetCount})"
                    } else {
                        "Release to unchart"
                    },
                    rightAccessibilityLabel = if (breakdown.isIncremental) "Add 1 progress" else "Mark complete",
                    leftAccessibilityLabel = if (breakdown.isIncremental) "Remove 1 progress" else "Mark incomplete",
                    hintTrigger = hintTrigger,
                    onSwipeComplete = {
                        if (window != null) {
                            if (breakdown.isIncremental) {
                                onAdjustDailyProgress(
                                    breakdown.task,
                                    window,
                                    breakdown.progressCount,
                                    breakdown.progressCount + 1,
                                )
                            } else {
                                onRequestRetroactiveChange(breakdown.task, window, true)
                            }
                        }
                    },
                    onSwipeUncomplete = {
                        if (window != null) {
                            if (breakdown.isIncremental) {
                                onAdjustDailyProgress(
                                    breakdown.task,
                                    window,
                                    breakdown.progressCount,
                                    breakdown.progressCount - 1,
                                )
                            } else {
                                onRequestRetroactiveChange(breakdown.task, window, false)
                            }
                        }
                    },
                ) {
                    TaskBreakdownCard(
                        breakdown = breakdown,
                        isDailyView = dailyEnabled,
                        isWeeklyView = isWeeklyView,
                        isMonthlyView = isMonthlyView,
                        isExpanded = isExpanded,
                        onToggleExpand = if (expandable) {
                            {
                                expandedTaskIds = if (isExpanded) {
                                    expandedTaskIds - breakdown.task.id
                                } else {
                                    expandedTaskIds + breakdown.task.id
                                }
                            }
                        } else {
                            null
                        },
                        onTapHint = if (dailyEnabled) {
                            { hintTrigger += 1 }
                        } else {
                            null
                        },
                        onAdjustProgress = if (dailyEnabled && window != null) {
                            { nextCount ->
                                onAdjustDailyProgress(
                                    breakdown.task,
                                    window,
                                    breakdown.progressCount,
                                    nextCount,
                                )
                            }
                        } else {
                            null
                        },
                        onTapSubPeriod = { sub ->
                            if (!sub.isFuture) {
                                if (isMonthlyView) {
                                    onJumpToWeek(sub.targetDate)
                                } else if (isWeeklyView) {
                                    onJumpToDay(sub.targetDate)
                                }
                            }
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
    isWeeklyView: Boolean,
    isMonthlyView: Boolean,
    isExpanded: Boolean,
    onToggleExpand: (() -> Unit)? = null,
    onTapHint: (() -> Unit)? = null,
    onAdjustProgress: ((Int) -> Unit)? = null,
    onTapSubPeriod: (SubPeriodStatus) -> Unit = {},
) {
    val accent = Color(breakdown.task.colorHex)
    val progress = ((breakdown.percentage ?: 0) / 100f).coerceIn(0f, 1f)
    val doneInSingle = isDailyView && breakdown.isCompletedInPeriod

    val cardClick = onToggleExpand ?: onTapHint

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (cardClick != null) Modifier.clickable(onClick = cardClick) else Modifier),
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
                        } else if (breakdown.isIncremental) {
                            Text(
                                text = "${breakdown.progressCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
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

                if (isDailyView && breakdown.isIncremental && onAdjustProgress != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    DailyProgressStepper(
                        progressCount = breakdown.progressCount,
                        targetCount = breakdown.targetCount,
                        accent = accent,
                        onDecrement = { onAdjustProgress(breakdown.progressCount - 1) },
                        onIncrement = { onAdjustProgress(breakdown.progressCount + 1) },
                    )
                } else {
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

                if (onToggleExpand != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse details" else "Expand details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (isDailyView && breakdown.isIncremental) {
                val dailyFrac = (breakdown.progressCount.toFloat() / breakdown.targetCount.toFloat()).coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { dailyFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                )
            } else if (!isDailyView) {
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

            AnimatedVisibility(visible = isExpanded && breakdown.subPeriods.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (isWeeklyView) {
                        Text(
                            text = "Days completed · tap a day to open",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WeeklyDaysRow(
                            days = breakdown.subPeriods,
                            accent = accent,
                            isIncremental = breakdown.isIncremental,
                            onTapDay = onTapSubPeriod,
                        )
                    } else if (isMonthlyView) {
                        Text(
                            text = "Weekly health · tap a week to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonthlyWeeksList(
                            weeks = breakdown.subPeriods,
                            accent = accent,
                            onTapWeek = onTapSubPeriod,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyDaysRow(
    days: List<SubPeriodStatus>,
    accent: Color,
    isIncremental: Boolean,
    onTapDay: (SubPeriodStatus) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEach { day ->
            val isCompleted = day.scheduled > 0 && day.completed >= day.scheduled
            val isMissed = day.missed > 0
            val isOffDay = !day.isFuture && day.scheduled == 0

            val chipBg = when {
                isCompleted -> accent
                isMissed -> MaterialTheme.colorScheme.errorContainer
                day.isFuture -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                isOffDay -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                else -> accent.copy(alpha = 0.14f)
            }
            val labelColor = when {
                isCompleted -> Color.White
                isMissed -> MaterialTheme.colorScheme.onErrorContainer
                day.isFuture || isOffDay -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                else -> accent
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(chipBg)
                    .then(
                        if (day.isCurrent) {
                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = !day.isFuture) { onTapDay(day) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = day.label.take(2),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (day.isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = labelColor,
                )
                Text(
                    text = day.subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor.copy(alpha = 0.9f),
                )
                when {
                    isCompleted -> Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Completed",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                    isIncremental && day.scheduled > 0 && !day.isFuture -> Text(
                        text = "${day.progressCount}/${day.targetCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                    )
                    isMissed -> Text(
                        text = "×",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = labelColor,
                    )
                    else -> Text(
                        text = if (isOffDay || day.isFuture) "–" else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyWeeksList(
    weeks: List<SubPeriodStatus>,
    accent: Color,
    onTapWeek: (SubPeriodStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        weeks.forEach { week ->
            val pct = week.percentage
            val healthColor = when {
                week.isFuture || pct == null -> MaterialTheme.colorScheme.outlineVariant
                pct >= 80 -> accent
                pct >= 40 -> Color(0xFFD97706)
                else -> MaterialTheme.colorScheme.error
            }
            val barFraction = ((pct ?: 0) / 100f).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (week.isFuture) 0.35f else 0.65f))
                    .clickable(enabled = !week.isFuture) { onTapWeek(week) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (week.isCurrent) "${week.label} · Now" else week.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (week.isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (week.isFuture) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = week.subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (week.isFuture || pct == null) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            } else {
                                healthColor
                            },
                        )
                        if (!week.isFuture) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "Open week",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (!week.isFuture && week.scheduled > 0) {
                    LinearProgressIndicator(
                        progress = { barFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = healthColor,
                        trackColor = MaterialTheme.colorScheme.surface,
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyProgressStepper(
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
                .size(26.dp)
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
                    modifier = Modifier.size(14.dp),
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
                .size(26.dp)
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
                    modifier = Modifier.size(14.dp),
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
