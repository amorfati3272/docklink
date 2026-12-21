package com.example.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize

/**
 * Shared Material 3 motion specs for smooth expand/collapse rows, inline editors,
 * and dynamic pipeline sections across DockLink.
 */
object DockMotion {
    val sizeSpring = spring<IntSize>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val rowEnter: EnterTransition =
        expandVertically(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top
        ) + fadeIn(
            animationSpec = tween(durationMillis = 180, delayMillis = 40, easing = FastOutSlowInEasing)
        )

    val rowExit: ExitTransition =
        shrinkVertically(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top
        ) + fadeOut(
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
        )

    val panelEnter: EnterTransition =
        expandVertically(
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top
        ) + fadeIn(
            animationSpec = tween(durationMillis = 200, delayMillis = 40, easing = FastOutSlowInEasing)
        )

    val panelExit: ExitTransition =
        shrinkVertically(
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top
        ) + fadeOut(
            animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
        )

    val chipEnter: EnterTransition =
        expandHorizontally(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            expandFrom = Alignment.End
        ) + fadeIn(
            animationSpec = tween(durationMillis = 180, delayMillis = 30, easing = FastOutSlowInEasing)
        )

    val chipExit: ExitTransition =
        shrinkHorizontally(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.End
        ) + fadeOut(
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
        )
}
