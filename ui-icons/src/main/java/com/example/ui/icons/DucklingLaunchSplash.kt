package com.example.ui.icons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

enum class DucklingMascotVariant {
    DOCK_LINK,
    DOCK_CONTROL,
    DOCK_SCRCPY,
    DOCK_STREAM,
    DOCK_WEAR
}

/**
 * Brief animated kawaii duckling launch splash overlay shared across all DockLink apps.
 * Plays a bespoke short mascot animation (wing clap, controller mash, cast pulse,
 * headphone groove + mini TV, or watch wrist-flick) and fades out smoothly.
 */
@Composable
fun DucklingLaunchSplash(
    variant: DucklingMascotVariant,
    appLabel: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    var hasFinished by rememberSaveable(variant.name) { mutableStateOf(false) }
    var visible by remember { mutableStateOf(!hasFinished) }

    val entrance = remember { Animatable(0f) }
    val actionPhase = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (hasFinished) {
            visible = false
            return@LaunchedEffect
        }
        launch {
            entrance.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
        actionPhase.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 980, easing = LinearEasing)
        )
        delay(120L)
        visible = false
        delay(260L)
        hasFinished = true
    }

    if (hasFinished) return

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 240)),
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { contentDescription = appLabel }
    ) {
        val bgBrush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF23262E),
                Color(0xFF13151A)
            )
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val mascotSize = if (compact) 112.dp else 164.dp
                Canvas(modifier = Modifier.size(mascotSize)) {
                    val enterScale = 0.78f + 0.22f * entrance.value
                    val phase = actionPhase.value
                    val bounceY = -sin(phase * PI * 3.0).toFloat() * size.height * 0.032f
                    withTransform({
                        translate(left = 0f, top = bounceY)
                        scale(scaleX = enterScale, scaleY = enterScale, pivot = center)
                    }) {
                        drawDucklingMascot(variant = variant, phase = phase)
                    }
                }
                if (!compact) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = appLabel,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = Color(0xFFFFE46B)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDucklingMascot(
    variant: DucklingMascotVariant,
    phase: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.52f

    val duckYellow = Color(0xFFFFD84D)
    val duckShade = Color(0xFFF4BC2C)
    val beakOrange = Color(0xFFFF8F2B)
    val cheekPink = Color(0xFFFF8FA3)
    val tealAccent = Color(0xFF39D2B4)
    val darkInk = Color(0xFF231D0A)

    // Soft glowing backdrop halo
    drawCircle(
        color = Color(0xFFFFE46B).copy(alpha = 0.14f + 0.06f * sin(phase * PI * 4.0).toFloat()),
        radius = w * 0.44f,
        center = Offset(cx, cy)
    )

    // Feet
    drawOval(
        color = beakOrange,
        topLeft = Offset(cx - w * 0.18f, cy + h * 0.24f),
        size = Size(w * 0.14f, h * 0.08f)
    )
    drawOval(
        color = beakOrange,
        topLeft = Offset(cx + w * 0.04f, cy + h * 0.24f),
        size = Size(w * 0.14f, h * 0.08f)
    )

    // Chubby body
    drawOval(
        color = duckYellow,
        topLeft = Offset(cx - w * 0.26f, cy - h * 0.02f),
        size = Size(w * 0.52f, h * 0.34f)
    )

    // Head
    drawCircle(
        color = duckYellow,
        radius = w * 0.24f,
        center = Offset(cx, cy - h * 0.12f)
    )

    // Little tuft on top of head
    val tuftPath = Path().apply {
        moveTo(cx - w * 0.04f, cy - h * 0.34f)
        quadraticTo(cx - w * 0.02f, cy - h * 0.44f, cx + w * 0.03f, cy - h * 0.36f)
        quadraticTo(cx + w * 0.09f, cy - h * 0.42f, cx + w * 0.06f, cy - h * 0.33f)
        close()
    }
    drawPath(tuftPath, color = duckYellow)

    // Wings with bespoke motion per app
    val clapAngle = when (variant) {
        DucklingMascotVariant.DOCK_LINK -> sin(phase * PI * 6.0).toFloat() * 34f
        DucklingMascotVariant.DOCK_CONTROL -> sin(phase * PI * 8.0).toFloat() * 14f
        DucklingMascotVariant.DOCK_SCRCPY -> sin(phase * PI * 4.0).toFloat() * 16f
        DucklingMascotVariant.DOCK_STREAM -> sin(phase * PI * 6.0).toFloat() * 20f
        DucklingMascotVariant.DOCK_WEAR -> sin(phase * PI * 5.0).toFloat() * 28f
    }
    rotate(degrees = -18f - clapAngle, pivot = Offset(cx - w * 0.22f, cy + h * 0.08f)) {
        drawOval(
            color = duckShade,
            topLeft = Offset(cx - w * 0.36f, cy + h * 0.02f),
            size = Size(w * 0.17f, h * 0.13f)
        )
    }
    rotate(degrees = 18f + clapAngle, pivot = Offset(cx + w * 0.22f, cy + h * 0.08f)) {
        drawOval(
            color = duckShade,
            topLeft = Offset(cx + w * 0.19f, cy + h * 0.02f),
            size = Size(w * 0.17f, h * 0.13f)
        )
    }

    // Eyes (with cheerful blink mid-animation)
    val blink = phase in 0.46f..0.54f
    val eyeY = cy - h * 0.14f
    if (blink) {
        drawLine(
            color = darkInk,
            start = Offset(cx - w * 0.12f, eyeY),
            end = Offset(cx - w * 0.05f, eyeY),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = darkInk,
            start = Offset(cx + w * 0.05f, eyeY),
            end = Offset(cx + w * 0.12f, eyeY),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round
        )
    } else {
        drawCircle(color = darkInk, radius = w * 0.032f, center = Offset(cx - w * 0.085f, eyeY))
        drawCircle(color = darkInk, radius = w * 0.032f, center = Offset(cx + w * 0.085f, eyeY))
        drawCircle(color = Color.White, radius = w * 0.011f, center = Offset(cx - w * 0.095f, eyeY - h * 0.012f))
        drawCircle(color = Color.White, radius = w * 0.011f, center = Offset(cx + w * 0.075f, eyeY - h * 0.012f))
    }

    // Rosy cheeks
    drawCircle(color = cheekPink.copy(alpha = 0.55f), radius = w * 0.042f, center = Offset(cx - w * 0.14f, cy - h * 0.075f))
    drawCircle(color = cheekPink.copy(alpha = 0.55f), radius = w * 0.042f, center = Offset(cx + w * 0.14f, cy - h * 0.075f))

    // Cute orange beak
    drawOval(
        color = beakOrange,
        topLeft = Offset(cx - w * 0.065f, cy - h * 0.095f),
        size = Size(w * 0.13f, h * 0.072f)
    )

    // Bespoke accessory overlay per DockLink app variant
    when (variant) {
        DucklingMascotVariant.DOCK_LINK -> {
            // Sparkle claps around wings
            val pulse = ((phase * 3f) % 1f)
            drawCircle(
                color = tealAccent.copy(alpha = (1f - pulse) * 0.7f),
                radius = w * (0.04f + pulse * 0.05f),
                center = Offset(cx - w * 0.34f, cy - h * 0.06f),
                style = Stroke(width = w * 0.016f)
            )
            drawCircle(
                color = tealAccent.copy(alpha = (1f - pulse) * 0.7f),
                radius = w * (0.04f + pulse * 0.05f),
                center = Offset(cx + w * 0.34f, cy - h * 0.06f),
                style = Stroke(width = w * 0.016f)
            )
        }
        DucklingMascotVariant.DOCK_CONTROL -> {
            // Gamepad held in front with animated buttons
            val padY = cy + h * 0.07f + sin(phase * PI * 8.0).toFloat() * h * 0.012f
            drawRoundRect(
                color = Color(0xFF2B303A),
                topLeft = Offset(cx - w * 0.19f, padY),
                size = Size(w * 0.38f, h * 0.15f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )
            drawCircle(color = tealAccent, radius = w * 0.025f, center = Offset(cx + w * 0.08f, padY + h * 0.06f))
            drawCircle(color = Color(0xFFFF6B8A), radius = w * 0.025f, center = Offset(cx + w * 0.13f, padY + h * 0.09f))
            drawLine(
                color = Color(0xFFE6E9F0),
                start = Offset(cx - w * 0.12f, padY + h * 0.075f),
                end = Offset(cx - w * 0.06f, padY + h * 0.075f),
                strokeWidth = w * 0.022f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE6E9F0),
                start = Offset(cx - w * 0.09f, padY + h * 0.045f),
                end = Offset(cx - w * 0.09f, padY + h * 0.105f),
                strokeWidth = w * 0.022f,
                cap = StrokeCap.Round
            )
        }
        DucklingMascotVariant.DOCK_SCRCPY -> {
            // Teal smartphone + animated cast wave arcs
            val phoneLeft = cx + w * 0.16f
            val phoneTop = cy - h * 0.04f
            drawRoundRect(
                color = Color(0xFF1F2A33),
                topLeft = Offset(phoneLeft, phoneTop),
                size = Size(w * 0.16f, h * 0.25f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = tealAccent,
                topLeft = Offset(phoneLeft + w * 0.018f, phoneTop + h * 0.024f),
                size = Size(w * 0.124f, h * 0.19f),
                cornerRadius = CornerRadius(w * 0.018f, w * 0.018f)
            )
            val waveAlpha = 0.35f + 0.55f * ((sin(phase * PI * 6.0).toFloat() + 1f) * 0.5f)
            drawArc(
                color = tealAccent.copy(alpha = waveAlpha),
                startAngle = -60f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(phoneLeft + w * 0.08f, phoneTop - h * 0.08f),
                size = Size(w * 0.18f, h * 0.18f),
                style = Stroke(width = w * 0.02f, cap = StrokeCap.Round)
            )
        }
        DucklingMascotVariant.DOCK_STREAM -> {
            // Teal headphones band + earcups
            drawArc(
                color = tealAccent,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.26f, cy - h * 0.37f),
                size = Size(w * 0.52f, h * 0.44f),
                style = Stroke(width = w * 0.038f, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = Color(0xFF23303B),
                topLeft = Offset(cx - w * 0.28f, cy - h * 0.19f),
                size = Size(w * 0.075f, h * 0.15f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = Color(0xFF23303B),
                topLeft = Offset(cx + w * 0.205f, cy - h * 0.19f),
                size = Size(w * 0.075f, h * 0.15f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            // Mini retro TV badge in front
            drawRoundRect(
                color = Color(0xFF2B303A),
                topLeft = Offset(cx - w * 0.14f, cy + h * 0.08f),
                size = Size(w * 0.28f, h * 0.17f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = tealAccent.copy(alpha = 0.85f),
                topLeft = Offset(cx - w * 0.11f, cy + h * 0.105f),
                size = Size(w * 0.22f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
            )
        }
        DucklingMascotVariant.DOCK_WEAR -> {
            // Teal smartwatch glowing on right wing
            val watchCenter = Offset(cx + w * 0.25f, cy + h * 0.08f)
            val glowAlpha = 0.25f + 0.45f * ((sin(phase * PI * 6.0).toFloat() + 1f) * 0.5f)
            drawCircle(color = tealAccent.copy(alpha = glowAlpha), radius = w * 0.11f, center = watchCenter)
            drawCircle(color = Color(0xFF1F2A33), radius = w * 0.075f, center = watchCenter)
            drawCircle(color = tealAccent, radius = w * 0.055f, center = watchCenter)
        }
    }
}
