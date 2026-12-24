package com.pulsecheck.goals.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared horizontal swipe wrapper used on both the Goals tab and Daily Scores view:
 * - Swipe RIGHT to chart (complete)
 * - Swipe LEFT to unchart (mark incomplete)
 * - High threshold (~40% of card width, min 136dp) to prevent accidental triggers
 * - Tactile wiggle + haptic lock animation when crossing or uncrossing the threshold
 */
@Composable
fun SwipeToChartContainer(
    accentColor: Color,
    isCompleted: Boolean,
    enabled: Boolean = true,
    canSwipeRight: Boolean = !isCompleted,
    canSwipeLeft: Boolean = isCompleted,
    rightActionLabel: String = "Release to complete",
    leftActionLabel: String = "Release to unchart",
    rightAccessibilityLabel: String = "Mark complete",
    leftAccessibilityLabel: String = "Mark incomplete",
    hintTrigger: Int = 0,
    onSwipeComplete: () -> Unit,
    onSwipeUncomplete: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val offsetX = remember { Animatable(0f) }
    val wiggleRotation = remember { Animatable(0f) }
    val badgeScale = remember { Animatable(1f) }

    var widthPx by remember { mutableFloatStateOf(0f) }
    val minThresholdPx = with(density) { 136.dp.toPx() }
    val thresholdPx = if (widthPx > 0f) (widthPx * 0.40f).coerceAtLeast(minThresholdPx) else minThresholdPx
    val maxDragPx = thresholdPx * 1.28f

    var thresholdLocked by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }

    val dragValue = offsetX.value
    val isSwipingRight = dragValue > 1f
    val isSwipingLeft = dragValue < -1f
    val canTriggerRight = canSwipeRight
    val canTriggerLeft = canSwipeLeft

    val isActionableDirection = (isSwipingRight && canTriggerRight) || (isSwipingLeft && canTriggerLeft)
    val currentlyOverThreshold = isActionableDirection && abs(dragValue) >= thresholdPx

    LaunchedEffect(currentlyOverThreshold, isDragging) {
        if (!isDragging) return@LaunchedEffect
        if (currentlyOverThreshold && !thresholdLocked) {
            thresholdLocked = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            launch {
                wiggleRotation.snapTo(0f)
                wiggleRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 260
                        -14f at 55
                        14f at 120
                        -8f at 185
                        0f at 260
                    },
                )
            }
            launch {
                badgeScale.animateTo(1.22f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
        } else if (!currentlyOverThreshold && thresholdLocked) {
            thresholdLocked = false
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            badgeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy))
        }
    }

    val hintDistancePx = with(density) { 46.dp.toPx() }
    var lastHintTrigger by remember { mutableIntStateOf(hintTrigger) }
    LaunchedEffect(hintTrigger) {
        if (hintTrigger != lastHintTrigger) {
            lastHintTrigger = hintTrigger
            val direction = if (isCompleted) -1f else 1f
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 480
                    direction * hintDistancePx at 120
                    direction * (hintDistancePx * 0.25f) at 240
                    direction * (hintDistancePx * 0.65f) at 350
                    0f at 480
                },
            )
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue = when {
            currentlyOverThreshold && isSwipingRight -> accentColor
            currentlyOverThreshold && isSwipingLeft -> MaterialTheme.colorScheme.secondary
            isSwipingRight && canTriggerRight -> accentColor.copy(alpha = 0.20f)
            isSwipingLeft && canTriggerLeft -> MaterialTheme.colorScheme.surfaceVariant
            else -> Color.Transparent
        },
        label = "swipeBgColor",
    )

    val fgColor = when {
        currentlyOverThreshold -> Color.White
        isSwipingRight && canTriggerRight -> accentColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val draggableState = rememberDraggableState { delta ->
        val raw = offsetX.value + delta
        val clamped = when {
            raw > 0f && canTriggerRight -> raw.coerceAtMost(maxDragPx)
            raw < 0f && canTriggerLeft -> raw.coerceAtLeast(-maxDragPx)
            // Gentle rubber-band resistance for non-applicable direction
            raw > 0f -> (raw * 0.18f).coerceAtMost(32f)
            raw < 0f -> (raw * 0.18f).coerceAtLeast(-32f)
            else -> 0f
        }
        scope.launch { offsetX.snapTo(clamped) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width.toFloat() }
            .semantics {
                val actions = buildList {
                    if (canSwipeRight) {
                        add(
                            CustomAccessibilityAction(rightAccessibilityLabel) {
                                onSwipeComplete()
                                true
                            },
                        )
                    }
                    if (canSwipeLeft) {
                        add(
                            CustomAccessibilityAction(leftAccessibilityLabel) {
                                onSwipeUncomplete()
                                true
                            },
                        )
                    }
                }
                customActions = actions
            },
    ) {
        if (abs(dragValue) > 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(backgroundColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isSwipingRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (isActionableDirection) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isSwipingRight) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        rotationZ = wiggleRotation.value
                                        scaleX = badgeScale.value
                                        scaleY = badgeScale.value
                                    },
                            )
                            Text(
                                text = if (currentlyOverThreshold) rightActionLabel else "Keep swiping",
                                color = fgColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Text(
                                text = if (currentlyOverThreshold) leftActionLabel else "Keep swiping",
                                color = fgColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        rotationZ = wiggleRotation.value
                                        scaleX = badgeScale.value
                                        scaleY = badgeScale.value
                                    },
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = draggableState,
                    onDragStarted = { isDragging = true },
                    onDragStopped = {
                        isDragging = false
                        val shouldComplete = canTriggerRight && offsetX.value >= thresholdPx
                        val shouldUncomplete = canTriggerLeft && offsetX.value <= -thresholdPx
                        scope.launch {
                            if (shouldComplete) {
                                onSwipeComplete()
                            } else if (shouldUncomplete) {
                                onSwipeUncomplete()
                            }
                            thresholdLocked = false
                            badgeScale.snapTo(1f)
                            wiggleRotation.snapTo(0f)
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                ),
        ) {
            content()
        }
    }
}
