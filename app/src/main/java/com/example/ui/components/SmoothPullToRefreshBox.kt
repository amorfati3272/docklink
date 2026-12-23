package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/**
 * Pull-to-refresh container for the Dock screen that smoothly translates content downward
 * with rubber-band damping and reveals a subtle animated sync beam along the top edge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmoothPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxPullOffset: Dp = 64.dp,
    threshold: Dp = 72.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val state = rememberPullToRefreshState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxPullPx = with(density) { maxPullOffset.toPx() }
    var triggeredThresholdHaptic by remember { mutableStateOf(false) }

    LaunchedEffect(state.distanceFraction, isRefreshing, enabled) {
        if (!enabled) {
            triggeredThresholdHaptic = false
            return@LaunchedEffect
        }
        if (state.distanceFraction >= 1f && !triggeredThresholdHaptic && !isRefreshing) {
            triggeredThresholdHaptic = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (state.distanceFraction < 0.2f) {
            triggeredThresholdHaptic = false
        }
    }

    val targetOffsetPx = if (!enabled) {
        0f
    } else if (isRefreshing) {
        maxPullPx * 0.22f
    } else {
        val rawFraction = state.distanceFraction.coerceAtLeast(0f)
        if (rawFraction <= 0f) 0f else maxPullPx * (1f - exp(-rawFraction * 1.15f))
    }

    val smoothedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = if (!isRefreshing && state.distanceFraction > 0f && enabled) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "smooth_pull_deck_offset"
    )

    val pullProgress = if (maxPullPx > 0f) {
        (smoothedOffsetPx / (maxPullPx * 0.65f)).coerceIn(0f, 1.15f)
    } else {
        0f
    }
    val thresholdReached = enabled && !isRefreshing && state.distanceFraction >= 1f

    Box(
        modifier = modifier.pullToRefresh(
            isRefreshing = isRefreshing,
            state = state,
            enabled = enabled,
            threshold = threshold,
            onRefresh = onRefresh
        )
    ) {
        if (enabled && (smoothedOffsetPx > 1f || isRefreshing)) {
            val revealHeightDp = with(density) { smoothedOffsetPx.coerceAtLeast(0f).toDp() }
            DockTopPullAnimationOverlay(
                revealHeight = revealHeightDp,
                pullProgress = pullProgress.coerceIn(0f, 1f),
                thresholdReached = thresholdReached,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            )
        }

        Box(
            modifier = Modifier.graphicsLayer {
                translationY = smoothedOffsetPx
            },
            content = content
        )
    }
}

@Composable
private fun DockTopPullAnimationOverlay(
    revealHeight: Dp,
    pullProgress: Float,
    thresholdReached: Boolean,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor by animateColorAsState(
        targetValue = when {
            isRefreshing || thresholdReached -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 220),
        label = "pull_top_accent_color"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "dock_pull_top_beam")
    val beamSweep by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dock_pull_beam_sweep"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.height(revealHeight.coerceAtLeast(4.dp)),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .align(Alignment.TopCenter)
        ) {
            val width = size.width
            if (isRefreshing) {
                val center = width * beamSweep
                val span = width * 0.42f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.55f),
                            secondaryColor.copy(alpha = 0.9f),
                            primaryColor.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        startX = center - span,
                        endX = center + span
                    )
                )
            } else {
                val halfWidth = (width * 0.45f) * pullProgress
                val mid = width * 0.5f
                if (halfWidth > 1f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = 0.85f * pullProgress),
                                Color.Transparent
                            ),
                            startX = mid - halfWidth,
                            endX = mid + halfWidth
                        ),
                        start = Offset(mid - halfWidth, size.height / 2f),
                        end = Offset(mid + halfWidth, size.height / 2f),
                        strokeWidth = size.height
                    )
                }
            }
        }
    }
}
