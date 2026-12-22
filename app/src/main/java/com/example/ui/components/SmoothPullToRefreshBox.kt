package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/**
 * Pull-to-refresh container that smoothly translates the content downward with
 * rubber-band damping instead of rendering a floating spinner indicator icon.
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
    val maxPullPx = with(LocalDensity.current) { maxPullOffset.toPx() }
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
        maxPullPx * 0.34f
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

    Box(
        modifier = modifier.pullToRefresh(
            isRefreshing = isRefreshing,
            state = state,
            enabled = enabled,
            threshold = threshold,
            onRefresh = onRefresh
        )
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                translationY = smoothedOffsetPx
            },
            content = content
        )
    }
}
