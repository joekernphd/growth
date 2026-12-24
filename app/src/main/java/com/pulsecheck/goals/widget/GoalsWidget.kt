package com.pulsecheck.goals.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
    val confirmSurface = ColorProvider(day = Color(0xFFD7F3E8), night = Color(0xFF123B34))
    val primary = ColorProvider(day = Color(0xFF0F766E), night = Color(0xFF2DD4BF))
    val onPrimary = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF062622))
    val badgeSurface = ColorProvider(day = Color(0xFFDFF4EE), night = Color(0xFF133A34))
    val badgeText = ColorProvider(day = Color(0xFF0D5C55), night = Color(0xFF99F6E4))
    val textPrimary = ColorProvider(day = Color(0xFF11201E), night = Color(0xFFECF4F2))
    val textMuted = ColorProvider(day = Color(0xFF526663), night = Color(0xFF9CB3AF))
    val actionSurface = ColorProvider(day = Color(0xFFE7EFED), night = Color(0xFF22312E))
    val dangerSurface = ColorProvider(day = Color(0xFFFEE4E2), night = Color(0xFF4A1D1B))
    val dangerIcon = ColorProvider(day = Color(0xFFB42318), night = Color(0xFFF97066))
    val streakText = ColorProvider(day = Color(0xFFC2410C), night = Color(0xFFFB923C))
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
        val now = ZonedDateTime.now()
        val items = app.repository.getActiveWidgetItems(now)
        val score = ScoreCalculator.computeCurrentScore(items)

        provideContent {
            val prefs = currentState<Preferences>()
            val pendingTaskId = prefs[WidgetStateKeys.PENDING_TASK_ID] ?: WidgetStateKeys.NO_PENDING_TASK
            val pendingPeriodKey = prefs[WidgetStateKeys.PENDING_PERIOD_KEY] ?: ""
            val pendingExpiresAt = prefs[WidgetStateKeys.PENDING_EXPIRES_AT_MS] ?: 0L
            val isPendingActive = pendingTaskId != WidgetStateKeys.NO_PENDING_TASK &&
                System.currentTimeMillis() < pendingExpiresAt

            GlanceTheme {
                GoalsWidgetContent(
                    items = items,
                    score = score,
                    pendingTaskId = if (isPendingActive) pendingTaskId else WidgetStateKeys.NO_PENDING_TASK,
                    pendingPeriodKey = if (isPendingActive) pendingPeriodKey else "",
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
                        if (isPending && !item.isCompleted) {
                            ConfirmTaskRow(item = item)
                        } else if (item.isCompleted) {
                            CompletedTaskRow(item = item, compact = compact)
                        } else {
                            ActiveTaskRow(item = item, compact = compact)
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
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .defaultWeight()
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

        Box(
            modifier = GlanceModifier
                .size(30.dp)
                .background(WidgetColors.actionSurface)
                .cornerRadius(15.dp)
                .clickable(actionRunCallback<RefreshWidgetAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = "Refresh goals",
                modifier = GlanceModifier.size(16.dp),
                colorFilter = ColorFilter.tint(WidgetColors.textPrimary),
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier
                .size(30.dp)
                .background(WidgetColors.primary)
                .cornerRadius(15.dp)
                .clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = "Open PulseCheck",
                modifier = GlanceModifier.size(17.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onPrimary),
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
                        text = item.resetCountdown,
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
                                color = WidgetColors.streakText,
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
    val params = actionParametersOf(
        WidgetActionParams.TaskId to item.task.id,
        WidgetActionParams.PeriodKey to item.period.key,
    )

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetColors.confirmSurface)
            .cornerRadius(14.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "Mark done?",
                maxLines = 1,
                style = TextStyle(
                    color = WidgetColors.badgeText,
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

        Spacer(modifier = GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .background(WidgetColors.dangerSurface)
                .cornerRadius(17.dp)
                .clickable(actionRunCallback<CancelConfirmAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_close),
                contentDescription = "Cancel",
                modifier = GlanceModifier.size(18.dp),
                colorFilter = ColorFilter.tint(WidgetColors.dangerIcon),
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .background(WidgetColors.primary)
                .cornerRadius(17.dp)
                .clickable(actionRunCallback<ConfirmCompleteAction>(params)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_check),
                contentDescription = "Confirm completed",
                modifier = GlanceModifier.size(20.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onPrimary),
            )
        }
    }
}

@Composable
private fun CompletedTaskRow(item: ActiveTaskItem, compact: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetColors.rowCompleted)
            .cornerRadius(14.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(if (compact) 22.dp else 24.dp)
                .background(WidgetColors.primary)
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
                    text = "Done · ${item.currentStreak} streak",
                    maxLines = 1,
                    style = TextStyle(
                        color = WidgetColors.badgeText,
                        fontSize = 11.sp,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(22.dp)
                .background(WidgetColors.primary)
                .cornerRadius(11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_check),
                contentDescription = "Completed",
                modifier = GlanceModifier.size(14.dp),
                colorFilter = ColorFilter.tint(WidgetColors.onPrimary),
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
