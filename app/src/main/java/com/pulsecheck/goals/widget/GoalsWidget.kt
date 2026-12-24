package com.pulsecheck.goals.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as SolidColorProvider
import com.pulsecheck.goals.MainActivity
import com.pulsecheck.goals.PulseCheckApplication
import com.pulsecheck.goals.R
import com.pulsecheck.goals.domain.ActiveTaskItem
import com.pulsecheck.goals.domain.ScoreCalculator
import com.pulsecheck.goals.domain.ScoreSummary
import java.time.ZonedDateTime

private object WidgetColors {
    val background = ColorProvider(day = Color(0xFFF7FAF9), night = Color(0xFF111918))
    val rowSurface = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF192422))
    val rowCompleted = ColorProvider(day = Color(0xFFEDF3F1), night = Color(0xFF151F1D))
    val badgeSurface = ColorProvider(day = Color(0xFFDFF4EE), night = Color(0xFF133A34))
    val badgeText = ColorProvider(day = Color(0xFF0D5C55), night = Color(0xFF99F6E4))
    val textPrimary = ColorProvider(day = Color(0xFF11201E), night = Color(0xFFECF4F2))
    val textMuted = ColorProvider(day = Color(0xFF526663), night = Color(0xFF9CB3AF))
    val onAccent = SolidColorProvider(Color.White)

    fun accentSoftSurface(accentHex: Long): SolidColorProvider {
        val base = Color(accentHex)
        return ColorProvider(
            day = Color(
                red = base.red * 0.15f + 0.85f,
                green = base.green * 0.15f + 0.85f,
                blue = base.blue * 0.15f + 0.85f,
                alpha = 1f,
            ),
            night = Color(
                red = base.red * 0.28f + 0.08f,
                green = base.green * 0.28f + 0.08f,
                blue = base.blue * 0.28f + 0.08f,
                alpha = 1f,
            ),
        )
    }

    fun accentText(accentHex: Long): SolidColorProvider {
        val base = Color(accentHex)
        return ColorProvider(
            day = Color(
                red = base.red * 0.72f,
                green = base.green * 0.72f,
                blue = base.blue * 0.72f,
                alpha = 1f,
            ),
            night = Color(
                red = base.red * 0.50f + 0.50f,
                green = base.green * 0.50f + 0.50f,
                blue = base.blue * 0.50f + 0.50f,
                alpha = 1f,
            ),
        )
    }
}

class GoalsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(width = 220.dp, height = 120.dp),
            DpSize(width = 250.dp, height = 210.dp),
        ),
    )
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as PulseCheckApplication
        val initialTasks = app.repository.getAllTasks()
        val initialCompletions = app.repository.getAllCompletions()

        provideContent {
            val prefs = currentState<Preferences>()
            val tasks by app.repository.observeTasks().collectAsState(initial = initialTasks)
            val completions by app.repository.observeCompletions().collectAsState(initial = initialCompletions)

            val now = ZonedDateTime.now()
            val activeTasks = tasks.filterNot { it.isPaused }
            val items = ScoreCalculator.buildActiveTaskItems(activeTasks, completions, now)
            val score = ScoreCalculator.computeCurrentScore(items)

            val pendingTaskId = prefs[WidgetStateKeys.PENDING_TASK_ID] ?: WidgetStateKeys.NO_PENDING_TASK
            val pendingPeriodKey = prefs[WidgetStateKeys.PENDING_PERIOD_KEY] ?: ""
            val pendingAction = prefs[WidgetStateKeys.PENDING_ACTION] ?: WidgetStateKeys.ACTION_COMPLETE
            val pendingExpiresAt = prefs[WidgetStateKeys.PENDING_EXPIRES_AT_MS] ?: 0L
            val isPendingActive = pendingTaskId != WidgetStateKeys.NO_PENDING_TASK &&
                System.currentTimeMillis() < pendingExpiresAt

            GlanceTheme {
                GoalsWidgetContent(
                    items = items,
                    score = score,
                    pendingTaskId = if (isPendingActive) pendingTaskId else WidgetStateKeys.NO_PENDING_TASK,
                    pendingPeriodKey = if (isPendingActive) pendingPeriodKey else "",
                    pendingAction = if (isPendingActive) pendingAction else "",
                )
            }
        }
    }
}

@Composable
private fun GoalsWidgetContent(
    items: List<ActiveTaskItem>,
    score: ScoreSummary,
    pendingTaskId: Long,
    pendingPeriodKey: String,
    pendingAction: String,
) {
    val size = LocalSize.current
    val compact = size.height < 180.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.background)
            .cornerRadius(22.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        WidgetHeader(score = score, compact = compact)
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (items.isEmpty()) {
            EmptyWidgetState()
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items = items, itemId = { it.task.id }) { item ->
                    val isPending = item.task.id == pendingTaskId && item.period.key == pendingPeriodKey
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        when {
                            isPending && !item.isCompleted && pendingAction == WidgetStateKeys.ACTION_COMPLETE -> {
                                ConfirmTaskRow(item = item)
                            }
                            isPending && item.isCompleted && pendingAction == WidgetStateKeys.ACTION_UNCOMPLETE -> {
                                ConfirmUndoRow(item = item)
                            }
                            item.isCompleted -> {
                                CompletedTaskRow(item = item, compact = compact)
                            }
                            else -> {
                                ActiveTaskRow(item = item, compact = compact)
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeader(score: ScoreSummary, compact: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Goals",
            style = TextStyle(
                color = WidgetColors.textPrimary,
                fontSize = if (compact) 15.sp else 17.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        val badgeLabel = when {
            score.scheduled == 0 -> "No tasks"
            score.percentage == 100 -> "Done · 100%"
            else -> "${score.completed}/${score.scheduled} · ${score.percentage ?: 0}%"
        }
        Box(
            modifier = GlanceModifier
                .background(WidgetColors.badgeSurface)
                .cornerRadius(99.dp)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = badgeLabel,
                style = TextStyle(
                    color = WidgetColors.badgeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
private fun ActiveTaskRow(item: ActiveTaskItem, compact: Boolean) {
    val accent = SolidColorProvider(Color(item.task.colorHex))
    val params = actionParametersOf(
        WidgetActionParams.TaskId to item.task.id,
        WidgetActionParams.PeriodKey to item.period.key,
        WidgetActionParams.ActionMode to WidgetStateKeys.ACTION_COMPLETE,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetColors.rowSurface)
            .cornerRadius(14.dp)
            .clickable(actionRunCallback<StartConfirmAction>(params))
            .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(if (compact) 24.dp else 28.dp)
                .background(accent)
                .cornerRadius(2.dp),
        ) {}
        Spacer(modifier = GlanceModifier.width(10.dp))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.task.title,
                maxLines = 1,
                style = TextStyle(
                    color = WidgetColors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            if (!compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (item.isIncremental) {
                            "${item.progressCount}/${item.targetCount}  ·  ${item.resetCountdown}"
                        } else {
                            item.resetCountdown
                        },
                        maxLines = 1,
                        style = TextStyle(
                            color = WidgetColors.textMuted,
                            fontSize = 11.sp,
                        ),
                    )
                    if (item.currentStreak > 0) {
                        Text(
                            text = "  ·  ${item.currentStreak} streak",
                            maxLines = 1,
                            style = TextStyle(
                                color = WidgetColors.accentText(item.task.colorHex),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Image(
            provider = ImageProvider(R.drawable.ic_circle_outline),
            contentDescription = "Tap to confirm ${item.task.title}",
            modifier = GlanceModifier.size(24.dp),
            colorFilter = ColorFilter.tint(accent),
        )
    }
}

@Composable
private fun ConfirmTaskRow(item: ActiveTaskItem) {
    val accent = SolidColorProvider(Color(item.task.colorHex))
    val softSurface = WidgetColors.accentSoftSurface(item.task.colorHex)
    val labelColor = WidgetColors.accentText(item.task.colorHex)
    val params = actionParametersOf(
        WidgetActionParams.TaskId to item.task.id,
        WidgetActionParams.PeriodKey to item.period.key,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(softSurface)
            .cornerRadius(14.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionRunCallback<CancelConfirmAction>()),
        ) {
            Text(
                text = if (item.isIncremental) {
                    "Log +1? (${item.progressCount}/${item.targetCount})"
                } else {
                    "Mark done?"
                },
                maxLines = 1,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = item.task.title,
                maxLines = 1,
                style = TextStyle(
                    color = WidgetColors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(36.dp)
                .background(accent)
                .cornerRadius(18.dp)
                .clickable(actionRunCallback<ConfirmCompleteAction>(params)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_check),
                contentDescription = "Confirm completed",
                modifier = GlanceModifier.size(20.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onAccent),
            )
        }
    }
}

@Composable
private fun ConfirmUndoRow(item: ActiveTaskItem) {
    val accent = SolidColorProvider(Color(item.task.colorHex))
    val softSurface = WidgetColors.accentSoftSurface(item.task.colorHex)
    val labelColor = WidgetColors.accentText(item.task.colorHex)
    val params = actionParametersOf(
        WidgetActionParams.TaskId to item.task.id,
        WidgetActionParams.PeriodKey to item.period.key,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(softSurface)
            .cornerRadius(14.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionRunCallback<CancelConfirmAction>()),
        ) {
            Text(
                text = "Undo completion?",
                maxLines = 1,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = item.task.title,
                maxLines = 1,
                style = TextStyle(
                    color = WidgetColors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(36.dp)
                .background(accent)
                .cornerRadius(18.dp)
                .clickable(actionRunCallback<ConfirmUncompleteAction>(params)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_undo),
                contentDescription = "Confirm undo",
                modifier = GlanceModifier.size(19.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onAccent),
            )
        }
    }
}

@Composable
private fun CompletedTaskRow(item: ActiveTaskItem, compact: Boolean) {
    val accent = SolidColorProvider(Color(item.task.colorHex))
    val streakColor = WidgetColors.accentText(item.task.colorHex)
    val params = actionParametersOf(
        WidgetActionParams.TaskId to item.task.id,
        WidgetActionParams.PeriodKey to item.period.key,
        WidgetActionParams.ActionMode to WidgetStateKeys.ACTION_UNCOMPLETE,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetColors.rowCompleted)
            .cornerRadius(14.dp)
            .clickable(actionRunCallback<StartConfirmAction>(params))
            .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(if (compact) 22.dp else 24.dp)
                .background(accent)
                .cornerRadius(2.dp),
        ) {}
        Spacer(modifier = GlanceModifier.width(10.dp))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.task.title,
                maxLines = 1,
                style = TextStyle(
                    color = WidgetColors.textMuted,
                    fontSize = 13.sp,
                    textDecoration = TextDecoration.LineThrough,
                ),
            )
            if (!compact && item.currentStreak > 0) {
                Text(
                    text = "${item.currentStreak} streak",
                    maxLines = 1,
                    style = TextStyle(
                        color = streakColor,
                        fontSize = 11.sp,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(22.dp)
                .background(accent)
                .cornerRadius(11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_check),
                contentDescription = "Completed, tap to undo",
                modifier = GlanceModifier.size(14.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onAccent),
            )
        }
    }
}

@Composable
private fun EmptyWidgetState() {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.rowSurface)
            .cornerRadius(14.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Nothing due right now",
                style = TextStyle(
                    color = WidgetColors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "Tap to add or manage goals",
                style = TextStyle(
                    color = WidgetColors.textMuted,
                    fontSize = 12.sp,
                ),
            )
        }
    }
}
