package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.pow

data class DockScreenRippleWave(
    val id: Long,
    val originInWindow: Offset,
    val color: Color
)

/**
 * Lightweight coordinator for unbounded, full-screen ripple waves emanating from Dock deck
 * cards and the Dock header so touch feedback sweeps smoothly past card borders.
 */
class DockScreenRippleState {
    val waves = mutableStateListOf<DockScreenRippleWave>()
    private var nextId: Long = 1L

    fun trigger(originInWindow: Offset, color: Color) {
        if (waves.size >= 4) {
            waves.removeAt(0)
        }
        waves.add(
            DockScreenRippleWave(
                id = nextId++,
                originInWindow = originInWindow,
                color = color
            )
        )
    }

    fun remove(id: Long) {
        waves.removeAll { it.id == id }
    }
}

val LocalDockScreenRipple = compositionLocalOf<DockScreenRippleState?> { null }

/**
 * Non-interactive overlay rendering expanding radial ripples across the full Dock screen.
 */
@Composable
fun DockScreenRippleOverlay(
    state: DockScreenRippleState,
    modifier: Modifier = Modifier
) {
    var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val progressById = remember { mutableStateMapOf<Long, Float>() }

    state.waves.forEach { wave ->
        key(wave.id) {
            LaunchedEffect(wave.id) {
                val anim = Animatable(0f)
                progressById[wave.id] = 0f
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                ) {
                    progressById[wave.id] = value
                }
                progressById.remove(wave.id)
                state.remove(wave.id)
            }
        }
    }

    Canvas(
        modifier = modifier
            .onGloballyPositioned { overlayCoords = it }
            .testTag("dock_screen_ripple_overlay")
    ) {
        if (state.waves.isEmpty()) return@Canvas
        val coords = overlayCoords
        val ringMaxStrokePx = 18.dp.toPx()

        state.waves.forEach { wave ->
            val progress = (progressById[wave.id] ?: 0f).coerceIn(0f, 1f)
            if (progress <= 0f || progress >= 1f) return@forEach

            val localOrigin = if (coords != null && coords.isAttached) {
                coords.windowToLocal(wave.originInWindow)
            } else {
                Offset(size.width / 2f, size.height / 2f)
            }

            val farX = maxOf(localOrigin.x, size.width - localOrigin.x)
            val farY = maxOf(localOrigin.y, size.height - localOrigin.y)
            val maxRadius = hypot(farX, farY).coerceAtLeast(1f)
            val radius = (maxRadius * progress).coerceAtLeast(1f)

            val fillAlpha = (1f - progress).pow(1.35f) * 0.22f
            val ringAlpha = (1f - progress).pow(1.1f) * 0.24f

            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to wave.color.copy(alpha = fillAlpha * 0.25f),
                        0.68f to wave.color.copy(alpha = fillAlpha),
                        1.0f to Color.Transparent
                    ),
                    center = localOrigin,
                    radius = radius
                ),
                radius = radius,
                center = localOrigin
            )

            val strokeWidth = ringMaxStrokePx * (1f - progress * 0.45f)
            drawCircle(
                color = wave.color.copy(alpha = ringAlpha),
                radius = (radius * 0.92f).coerceAtLeast(1f),
                center = localOrigin,
                style = Stroke(width = strokeWidth)
            )
        }
    }
}
