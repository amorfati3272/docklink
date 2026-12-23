package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.filled.SwapHoriz
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Touch Grid pill that supports BOTH a quick tap (e.g. Mute / Auto toggle) AND smooth
 * horizontal scrubbing across the pill width (e.g. adjusting Volume or Brightness with live fill bar).
 */
@Composable
internal fun SwipeableGridSliderPill(
    label: String,
    fraction: Float,
    stepCount: Int,
    active: Boolean,
    accent: Color,
    icon: ImageVector,
    onTap: () -> Unit,
    onFractionChange: (Float) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentFraction by rememberUpdatedState(fraction.coerceIn(0f, 1f))
    val currentOnFractionChange by rememberUpdatedState(onFractionChange)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction.coerceIn(0f, 1f)) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    val displayFraction = (if (isDragging) dragFraction else currentFraction).coerceIn(0f, 1f)
    val safeSteps = stepCount.coerceAtLeast(1)
    val hapticStepSize = (safeSteps / 20).coerceAtLeast(1)

    Surface(
        onClick = onTap,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isDragging -> accent
                active -> accent.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { if (it.width > 0) widthPx = it.width.toFloat() }
            .pointerInput(safeSteps) {
                var lastHapticBucket = -1
                var lastSentStep = -1
                var lastSendTimeMs = 0L
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = currentFraction
                        val step = (dragFraction * safeSteps).roundToInt()
                        lastSentStep = step
                        lastHapticBucket = step / hapticStepSize
                        lastSendTimeMs = android.os.SystemClock.uptimeMillis()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val w = widthPx.coerceAtLeast(64f)
                        dragFraction = (dragFraction + dragAmount / w).coerceIn(0f, 1f)
                        val newStep = (dragFraction * safeSteps).roundToInt().coerceIn(0, safeSteps)
                        val newBucket = newStep / hapticStepSize
                        if (newBucket != lastHapticBucket) {
                            lastHapticBucket = newBucket
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        val now = android.os.SystemClock.uptimeMillis()
                        if (newStep != lastSentStep && now - lastSendTimeMs >= 42L) {
                            lastSentStep = newStep
                            lastSendTimeMs = now
                            currentOnFractionChange(dragFraction)
                        }
                    },
                    onDragEnd = {
                        currentOnFractionChange(dragFraction)
                        isDragging = false
                    },
                    onDragCancel = {
                        currentOnFractionChange(dragFraction)
                        isDragging = false
                    }
                )
            }
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (displayFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction)
                        .matchParentSize()
                        .background(
                            color = accent.copy(
                                alpha = when {
                                    isDragging -> 0.30f
                                    active -> 0.22f
                                    else -> 0.16f
                                }
                            )
                        )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isDragging || active || displayFraction > 0.05f) {
                            accent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isDragging || active) FontWeight.Bold else FontWeight.Medium,
                        color = if (isDragging || active) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/**
 * Interactive Touch Grid pill that lets you tap to activate/launch the active option OR swipe left/right
 * across the pill to step between modes/providers with haptic snap ticks.
 */
@Composable
internal fun SwipeableGridStepPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    currentIndex: Int,
    totalSteps: Int,
    onTap: () -> Unit,
    onStepDelta: (Int) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { 38.dp.toPx() }
    val currentOnStepDelta by rememberUpdatedState(onStepDelta)
    var isDragging by remember { mutableStateOf(false) }

    Surface(
        onClick = onTap,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isDragging -> accent.copy(alpha = 0.22f)
            active -> accent.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isDragging || active) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .pointerInput(totalSteps) {
                if (totalSteps <= 1) return@pointerInput
                var accumX = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        accumX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount
                        if (abs(accumX) >= thresholdPx) {
                            val dir = if (accumX > 0f) 1 else -1
                            accumX = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnStepDelta(dir)
                        }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                )
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDragging || active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (totalSteps > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val dotsCount = totalSteps.coerceAtMost(5)
                    val activeDot = currentIndex.coerceIn(0, dotsCount - 1)
                    repeat(dotsCount) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == activeDot) 5.dp else 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == activeDot) accent
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
            }
        }
    }
}
