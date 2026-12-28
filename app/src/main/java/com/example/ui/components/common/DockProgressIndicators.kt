package com.example.ui.components.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * App-wide CompositionLocal controlling whether stepped node progress bars (●───●───◉───○)
 * and beautified status pills are enabled.
 */
val LocalBeautifulProgressBars = compositionLocalOf { true }

/**
 * Live multi-step operation shown in the unified floating progress HUD (replaces noisy stacked
 * in-app snackbars during scrcpy handshake, Wireless ADB connect, sndcpy setup, APK installs, etc.).
 */
data class AppOperationProgress(
    val id: String,
    val title: String,
    val steps: List<String>,
    val activeStepIndex: Int,
    val detail: String = "",
    val isError: Boolean = false
)

/**
 * Stepped node progress bar rendered as ●───●───◉───○ with animated connector lines,
 * breathing active halo, and optional step captions below each node.
 *
 * When [LocalBeautifulProgressBars] is false (unless [forceStepped] is true for previews),
 * gracefully falls back to a clean Material 3 [LinearProgressIndicator] with a compact label.
 */
@Composable
fun DockStepProgressBar(
    steps: List<String>,
    activeStepIndex: Int,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    showLabels: Boolean = true,
    compact: Boolean = false,
    forceStepped: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    completedColor: Color = MaterialTheme.colorScheme.secondary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant
) {
    val safeSteps = if (steps.isEmpty()) listOf("Step") else steps
    val clampedActive = activeStepIndex.coerceIn(0, safeSteps.size)
    val useBeautiful = forceStepped || LocalBeautifulProgressBars.current

    if (!useBeautiful) {
        val fraction = if (safeSteps.size <= 1) {
            if (clampedActive >= 1) 1f else 0.45f
        } else {
            (clampedActive.toFloat() / safeSteps.lastIndex.toFloat()).coerceIn(0.08f, 1f)
        }
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LinearProgressIndicator(
                progress = { fraction },
                color = if (isError) MaterialTheme.colorScheme.error else activeColor,
                trackColor = trackColor.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 3.dp else 4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
            if (showLabels) {
                val activeLabel = safeSteps.getOrElse(clampedActive.coerceAtMost(safeSteps.lastIndex)) { "" }
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    val errorColor = MaterialTheme.colorScheme.error
    val transition = rememberInfiniteTransition(label = "dock_step_sweep")
    val sweep by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dock_step_sweep_val"
    )
    val animatedStep by animateFloatAsState(
        targetValue = clampedActive.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dock_step_progress"
    )

    val barHeightDp = if (compact) 4.dp else 5.dp
    val segmentGapDp = if (compact) 4.dp else 5.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp)
        ) {
            val count = safeSteps.size
            val gapPx = segmentGapDp.toPx()
            val totalGap = gapPx * (count - 1).coerceAtLeast(0)
            val segWidth = ((size.width - totalGap) / count.toFloat()).coerceAtLeast(1f)
            val segHeight = size.height
            val radius = CornerRadius(segHeight * 0.5f, segHeight * 0.5f)

            for (i in 0 until count) {
                val left = i * (segWidth + gapPx)
                val topLeft = Offset(left, 0f)
                val segSize = Size(segWidth, segHeight)

                // Recessed pill track
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.28f),
                    topLeft = topLeft,
                    size = segSize,
                    cornerRadius = radius
                )

                val isCompleted = i < clampedActive
                val isActive = i == clampedActive && clampedActive < count

                when {
                    isCompleted -> {
                        val fillColor = if (isError && i == clampedActive - 1) errorColor else completedColor
                        drawRoundRect(
                            color = fillColor,
                            topLeft = topLeft,
                            size = segSize,
                            cornerRadius = radius
                        )
                    }
                    isActive -> {
                        if (isError) {
                            drawRoundRect(
                                color = errorColor,
                                topLeft = topLeft,
                                size = segSize,
                                cornerRadius = radius
                            )
                        } else {
                            // Subtle base fill + smooth luminous gradient sweep across active segment
                            val fillFraction = (0.38f + (animatedStep - i).coerceIn(0f, 0.62f)).coerceIn(0.38f, 1f)
                            drawRoundRect(
                                color = activeColor.copy(alpha = 0.24f),
                                topLeft = topLeft,
                                size = segSize,
                                cornerRadius = radius
                            )
                            val sweepCenter = left + segWidth * sweep
                            val sweepSpan = segWidth * 0.55f
                            val brush = Brush.horizontalGradient(
                                colors = listOf(
                                    activeColor.copy(alpha = 0.15f),
                                    activeColor,
                                    activeColor.copy(alpha = 0.15f)
                                ),
                                startX = sweepCenter - sweepSpan,
                                endX = sweepCenter + sweepSpan
                            )
                            drawRoundRect(
                                brush = brush,
                                topLeft = topLeft,
                                size = Size(segWidth * fillFraction, segHeight),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }

        if (showLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(segmentGapDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeSteps.forEachIndexed { idx, label ->
                    val isCompleted = idx < clampedActive
                    val isActive = idx == clampedActive && clampedActive < safeSteps.size
                    val color by animateColorAsState(
                        targetValue = when {
                            isError && isActive -> errorColor
                            isActive -> activeColor
                            isCompleted -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        label = "dock_step_label_color_$idx"
                    )
                    Text(
                        text = label,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = if (isActive) FontWeight.Bold else if (isCompleted) FontWeight.Medium else FontWeight.Normal,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Drop-in app-wide progress bar.
 * When [LocalBeautifulProgressBars] is enabled, renders an animated stepped node bar (●───◉───○───○)
 * for both indeterminate loading and determinate progress; when disabled, renders the classic
 * Material 3 [LinearProgressIndicator].
 */
@Composable
fun DockLinearProgressBar(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    nodeCount: Int = 4,
    color: Color = MaterialTheme.colorScheme.primary,
    completedColor: Color = MaterialTheme.colorScheme.secondary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    height: Dp = 14.dp,
    forceStepped: Boolean = false
) {
    val useBeautiful = forceStepped || LocalBeautifulProgressBars.current
    if (!useBeautiful) {
        if (progress != null) {
            LinearProgressIndicator(
                progress = progress,
                color = color,
                trackColor = trackColor.copy(alpha = 0.45f),
                modifier = modifier
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        } else {
            LinearProgressIndicator(
                color = color,
                trackColor = trackColor.copy(alpha = 0.45f),
                modifier = modifier
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
        return
    }

    val barHeight = height.coerceIn(4.dp, 6.dp)
    val infinite = rememberInfiniteTransition(label = "dock_linear_capsule")
    val glide by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dock_linear_glide"
    )
    val rawProgress = progress?.invoke()?.coerceIn(0f, 1f)
    val animatedDet by animateFloatAsState(
        targetValue = rawProgress ?: 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_linear_det"
    )

    Canvas(
        modifier = modifier
            .height(barHeight)
            .clip(RoundedCornerShape(99.dp))
    ) {
        val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
        drawRoundRect(
            color = trackColor.copy(alpha = 0.28f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius
        )

        if (rawProgress != null) {
            val fillWidth = (size.width * animatedDet).coerceIn(0f, size.width)
            if (fillWidth > 0.5f) {
                val fillBrush = Brush.horizontalGradient(
                    colors = listOf(completedColor, color),
                    startX = 0f,
                    endX = fillWidth.coerceAtLeast(1f)
                )
                drawRoundRect(
                    brush = fillBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height),
                    cornerRadius = radius
                )
                // Soft glint sweeping along the filled region
                val glintX = fillWidth * glide
                val glintSpan = (size.width * 0.16f).coerceAtLeast(18f)
                if (glintX > -glintSpan && glintX < fillWidth + glintSpan) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            startX = glintX - glintSpan,
                            endX = glintX + glintSpan
                        ),
                        topLeft = Offset.Zero,
                        size = Size(fillWidth, size.height),
                        cornerRadius = radius
                    )
                }
            }
        } else {
            val span = size.width * 0.36f
            val startX = size.width * glide
            val brush = Brush.horizontalGradient(
                colors = listOf(
                    color.copy(alpha = 0f),
                    completedColor.copy(alpha = 0.75f),
                    color,
                    color.copy(alpha = 0f)
                ),
                startX = startX,
                endX = startX + span
            )
            drawRoundRect(
                brush = brush,
                topLeft = Offset(startX, 0f),
                size = Size(span, size.height),
                cornerRadius = radius
            )
        }
    }
}

/**
 * Floating app-wide progress HUD card for active multi-step operations
 * (e.g., scrcpy handshake, Wireless ADB connect, sndcpy audio routing, remote installs).
 * Non-dismissable while actively progressing so the user sees live ●───●───◉───○ feedback
 * without a barrage of stacked toast popups.
 */
@Composable
fun DockFloatingOperationProgressCard(
    operation: AppOperationProgress,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (operation.isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (operation.isError) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (operation.isError) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            }
        ),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .testTag("dock_floating_operation_progress")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = operation.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (operation.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val stepBadge = "${(operation.activeStepIndex + 1).coerceAtMost(operation.steps.size)}/${operation.steps.size}"
                Text(
                    text = stepBadge,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DockStepProgressBar(
                steps = operation.steps,
                activeStepIndex = operation.activeStepIndex,
                isError = operation.isError,
                showLabels = true,
                compact = true
            )

            if (operation.detail.isNotBlank()) {
                Text(
                    text = operation.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (operation.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Swipe-to-dismissable non-progressive notification pill for [androidx.compose.material3.SnackbarHost].
 * Supports horizontal swipe left/right to dismiss smoothly, and adapts visually to
 * [LocalBeautifulProgressBars] with a sleek stepped status accent and animated auto-dismiss hairline.
 */
@Composable
fun DockSwipeableSnackbarCard(
    message: String,
    isWarningOrError: Boolean,
    isLongDuration: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useBeautiful = LocalBeautifulProgressBars.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val flingTargetPx = with(density) { 420.dp.toPx() }
    val offsetX = remember(message) { Animatable(0f) }

    // Subtle countdown hairline for beautiful mode
    val countdown = remember(message) { Animatable(1f) }
    LaunchedEffect(message, useBeautiful) {
        if (useBeautiful) {
            countdown.snapTo(1f)
            countdown.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (isLongDuration) 6500 else 3600,
                    easing = LinearEasing
                )
            )
        }
    }

    val dragAlpha = (1f - (abs(offsetX.value) / (dismissThresholdPx * 2.2f))).coerceIn(0.18f, 1f)
    val accentColor = when {
        isWarningOrError -> MaterialTheme.colorScheme.error
        message.contains("connected", ignoreCase = true) ||
            message.contains("saved", ignoreCase = true) ||
            message.contains("applied", ignoreCase = true) ||
            message.contains("routed", ignoreCase = true) ||
            message.contains("installed", ignoreCase = true) ||
            message.contains("paired", ignoreCase = true) -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isWarningOrError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isWarningOrError) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isWarningOrError) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else if (useBeautiful) {
                accentColor.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .alpha(dragAlpha)
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        offsetX.snapTo(offsetX.value + delta)
                    }
                },
                onDragStopped = { velocity ->
                    val shouldDismiss = abs(offsetX.value) >= dismissThresholdPx || abs(velocity) >= 900f
                    if (shouldDismiss) {
                        val target = if (offsetX.value >= 0f) flingTargetPx else -flingTargetPx
                        scope.launch {
                            offsetX.animateTo(target, tween(durationMillis = 160))
                            onDismiss()
                        }
                    } else {
                        scope.launch {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                        }
                    }
                }
            )
            .testTag("dock_swipeable_snackbar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (useBeautiful) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(accentColor)
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            if (useBeautiful) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(countdown.value.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(accentColor.copy(alpha = 0.65f))
                )
            }
        }
    }
}
