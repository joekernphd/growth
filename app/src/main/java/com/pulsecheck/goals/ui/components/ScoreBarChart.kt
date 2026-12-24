package com.pulsecheck.goals.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsecheck.goals.domain.PeriodScorePoint

@Composable
fun ScoreBarChart(
    points: List<PeriodScorePoint>,
    modifier: Modifier = Modifier,
) {
    val barTrack = MaterialTheme.colorScheme.surfaceVariant
    val barActive = MaterialTheme.colorScheme.primary
    val barNormal = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        points.forEach { point ->
            val target = if (point.scheduled == 0) 0f else (point.percentage / 100f).coerceIn(0f, 1f)
            val animated by animateFloatAsState(
                targetValue = target,
                animationSpec = tween(durationMillis = 450),
                label = "barHeight_${point.label}",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (point.scheduled == 0) "·" else "${point.percentage}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (point.isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (point.isCurrent) MaterialTheme.colorScheme.primary else labelColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(0.68f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(barTrack),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (animated > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animated.coerceAtLeast(0.06f))
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (point.isCurrent) barActive else barNormal),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (point.isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (point.isCurrent) MaterialTheme.colorScheme.onSurface else labelColor,
                    maxLines = 1,
                )
            }
        }
    }
}
