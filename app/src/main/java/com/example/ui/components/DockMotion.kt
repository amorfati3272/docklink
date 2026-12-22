package com.example.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize

/**
 * Shared Material 3 motion specs for silky, consistent navigation transitions,
 * content switches, expand/collapse rows, and dynamic pipeline panels across DockLink.
 */
object DockMotion {
    private val SmoothEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    val sizeSpring = spring<IntSize>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    val navEnter: EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = 210, easing = SmoothEasing)) +
            scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(durationMillis = 240, easing = SmoothEasing)
            ) +
            slideInVertically(
                initialOffsetY = { (it * 0.025f).toInt() },
                animationSpec = tween(durationMillis = 240, easing = SmoothEasing)
            )

    val navExit: ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = 140, easing = SmoothEasing)) +
            scaleOut(
                targetScale = 0.99f,
                animationSpec = tween(durationMillis = 150, easing = SmoothEasing)
            )

    val navPopEnter: EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = 200, easing = SmoothEasing)) +
            scaleIn(
                initialScale = 0.99f,
                animationSpec = tween(durationMillis = 220, easing = SmoothEasing)
            )

    val navPopExit: ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = 140, easing = SmoothEasing)) +
            slideOutVertically(
                targetOffsetY = { (it * 0.025f).toInt() },
                animationSpec = tween(durationMillis = 170, easing = SmoothEasing)
            )

    val contentSwitch: ContentTransform =
        (fadeIn(animationSpec = tween(durationMillis = 190, delayMillis = 30, easing = SmoothEasing)) +
            scaleIn(initialScale = 0.99f, animationSpec = tween(durationMillis = 210, easing = SmoothEasing)))
            .togetherWith(
                fadeOut(animationSpec = tween(durationMillis = 120, easing = SmoothEasing))
            )

    val rowEnter: EnterTransition =
        expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            expandFrom = Alignment.Top
        ) + fadeIn(
            animationSpec = tween(durationMillis = 180, delayMillis = 25, easing = SmoothEasing)
        )

    val rowExit: ExitTransition =
        shrinkVertically(
            animationSpec = tween(durationMillis = 170, easing = SmoothEasing),
            shrinkTowards = Alignment.Top
        ) + fadeOut(
            animationSpec = tween(durationMillis = 110, easing = SmoothEasing)
        )

    val panelEnter: EnterTransition =
        expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ) + fadeIn(
            animationSpec = tween(durationMillis = 200, delayMillis = 30, easing = SmoothEasing)
        )

    val panelExit: ExitTransition =
        shrinkVertically(
            animationSpec = tween(durationMillis = 180, easing = SmoothEasing),
            shrinkTowards = Alignment.Top
        ) + fadeOut(
            animationSpec = tween(durationMillis = 120, easing = SmoothEasing)
        )

    val chipEnter: EnterTransition =
        expandHorizontally(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            expandFrom = Alignment.End
        ) + fadeIn(
            animationSpec = tween(durationMillis = 170, delayMillis = 20, easing = SmoothEasing)
        )

    val chipExit: ExitTransition =
        shrinkHorizontally(
            animationSpec = tween(durationMillis = 160, easing = SmoothEasing),
            shrinkTowards = Alignment.End
        ) + fadeOut(
            animationSpec = tween(durationMillis = 110, easing = SmoothEasing)
        )
}
