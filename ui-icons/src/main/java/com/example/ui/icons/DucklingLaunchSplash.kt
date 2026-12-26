package com.example.ui.icons

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DucklingMascotVariant {
    DOCK_LINK,
    DOCK_CONTROL,
    DOCK_SCRCPY,
    DOCK_STREAM,
    DOCK_WEAR
}

private val DuckCreamBg = Color(0xFFFAF2DD)
private val DuckYellow = Color(0xFFFEEB75)
private val DuckOutline = Color(0xFF6B3418)
private val DuckBlush = Color(0xFFF8BA8E)
private val DuckBeak = Color(0xFFF49D4C)
private val DuckFoot = Color(0xFFD9722E)
private val DuckSlateDark = Color(0xFF3E4B5B)
private val DuckSlateMid = Color(0xFF516072)
private val DuckTeal = Color(0xFF52D1BC)
private val DuckTealBright = Color(0xFF8BECE0)
private val DuckCyan = Color(0xFF4AD8E0)
private val DuckHeadphoneBand = Color(0xFF6E9D9B)
private val DuckSparkGold = Color(0xFFFFC94D)

/**
 * Brief animated mascot intro played once on cold app launch (tap anywhere to skip).
 * Each Dock app showcases its matching duckling with a bespoke playful animation.
 */
@Composable
fun DucklingLaunchSplash(
    variant: DucklingMascotVariant,
    appLabel: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }

    var shouldShow by rememberSaveable(variant.name) { mutableStateOf(animationsEnabled) }
    var visible by remember { mutableStateOf(shouldShow) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(shouldShow) {
        if (!shouldShow) {
            visible = false
            return@LaunchedEffect
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1050, easing = LinearEasing)
        )
        visible = false
        delay(280L)
        shouldShow = false
    }

    if (!shouldShow) return

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 250)),
        modifier = modifier.fillMaxSize()
    ) {
        val bg = MaterialTheme.colorScheme.background
        val halo = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        val badgeSize = if (compact) 118.dp else 172.dp
        val canvasSize = if (compact) 108.dp else 156.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .background(
                    Brush.radialGradient(
                        colors = listOf(halo, Color.Transparent),
                        radius = if (compact) 260f else 560f
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    visible = false
                    shouldShow = false
                }
                .semantics { contentDescription = appLabel }
                .testTag("duckling_launch_splash_${variant.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(DuckCreamBg),
                    contentAlignment = Alignment.Center
                ) {
                    DucklingMascotCanvas(
                        variant = variant,
                        progress = progress.value,
                        modifier = Modifier.size(canvasSize)
                    )
                }
                Spacer(modifier = Modifier.height(if (compact) 8.dp else 16.dp))
                Text(
                    text = appLabel,
                    style = if (compact) {
                        MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun DucklingMascotCanvas(
    variant: DucklingMascotVariant,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val s = minOf(size.width, size.height)
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        val strokeW = s * 0.044f

        // Smooth pop-in entrance (0..0.18) with joyful spring overshoot
        val enterT = (progress / 0.18f).coerceIn(0f, 1f)
        val popScale = if (enterT < 1f) {
            0.70f + 0.36f * sin(enterT * PI.toFloat() * 0.65f) / sin(PI.toFloat() * 0.65f)
        } else {
            1f
        }

        // Compute per-variant beat/bounce choreography
        val clap1 = bellPulse(progress, center = 0.33f, halfWidth = 0.13f)
        val clap2 = bellPulse(progress, center = 0.62f, halfWidth = 0.13f)
        val doublePulse = maxOf(clap1, clap2)

        val hopY = when (variant) {
            DucklingMascotVariant.DOCK_LINK -> -s * 0.045f * doublePulse
            DucklingMascotVariant.DOCK_CONTROL -> -s * 0.025f * sin(progress * 4f * PI.toFloat()).coerceAtLeast(0f)
            DucklingMascotVariant.DOCK_SCRCPY -> -s * 0.03f * doublePulse
            DucklingMascotVariant.DOCK_STREAM -> -s * 0.038f * kotlin.math.abs(sin(progress * 3f * PI.toFloat()))
            DucklingMascotVariant.DOCK_WEAR -> -s * 0.032f * doublePulse
        }

        val bodyTilt = when (variant) {
            DucklingMascotVariant.DOCK_LINK -> (clap1 * -4f) + (clap2 * 4f)
            DucklingMascotVariant.DOCK_CONTROL -> sin(progress * 6f * PI.toFloat()) * 3.5f
            DucklingMascotVariant.DOCK_SCRCPY -> (clap1 * -3f) + (clap2 * 3f)
            DucklingMascotVariant.DOCK_STREAM -> sin(progress * 3f * PI.toFloat()) * 7.5f
            DucklingMascotVariant.DOCK_WEAR -> -6f * doublePulse
        }

        val squashX = 1f + 0.045f * doublePulse
        val squashY = 1f - 0.035f * doublePulse
        val chirp = when (variant) {
            DucklingMascotVariant.DOCK_LINK -> doublePulse
            DucklingMascotVariant.DOCK_STREAM -> kotlin.math.abs(sin(progress * 3f * PI.toFloat())) * 0.7f
            else -> doublePulse * 0.6f
        }

        translate(left = ox, top = oy + hopY) {
            rotate(degrees = bodyTilt, pivot = Offset(s * 0.50f, s * 0.56f)) {
                scale(
                    scaleX = popScale * squashX,
                    scaleY = popScale * squashY,
                    pivot = Offset(s * 0.50f, s * 0.58f)
                ) {
                    // 1. Feet behind body
                    drawDuckFeet(s, strokeW, doublePulse)

                    // 2. Back headphones band for DockStream
                    if (variant == DucklingMascotVariant.DOCK_STREAM) {
                        drawHeadphonesBand(s, strokeW)
                    }

                    // 3. Chubby yellow duckling body + tuft
                    drawDuckBody(s, strokeW)

                    // 4. Face: eyes, rosy blush cheeks, chirping beak
                    drawDuckFace(s, strokeW, chirp)

                    // 5. Headphones earcups over sides for DockStream
                    if (variant == DucklingMascotVariant.DOCK_STREAM) {
                        drawHeadphoneEarcups(s, strokeW)
                    }

                    // 6. Signature wings + prop + motion effects per app
                    when (variant) {
                        DucklingMascotVariant.DOCK_LINK -> drawWingClap(s, strokeW, clap1, clap2)
                        DucklingMascotVariant.DOCK_CONTROL -> drawControllerMash(s, strokeW, progress)
                        DucklingMascotVariant.DOCK_SCRCPY -> drawPhoneMirrorPulse(s, strokeW, progress, doublePulse)
                        DucklingMascotVariant.DOCK_STREAM -> drawStreamMiniTv(s, strokeW, progress)
                        DucklingMascotVariant.DOCK_WEAR -> drawWatchWristFlick(s, strokeW, progress, doublePulse)
                    }
                }
            }
        }
    }
}

private fun bellPulse(t: Float, center: Float, halfWidth: Float): Float {
    val d = kotlin.math.abs(t - center)
    if (d >= halfWidth) return 0f
    val u = 1f - d / halfWidth
    return sin(u * PI.toFloat() * 0.5f).let { it * it }
}

private fun DrawScope.drawDuckFeet(s: Float, strokeW: Float, bounce: Float) {
    val footLift = s * 0.015f * bounce
    val leftRect = Offset(s * 0.29f, s * 0.78f - footLift)
    val rightRect = Offset(s * 0.59f, s * 0.78f - footLift)
    val footSize = Size(s * 0.12f, s * 0.09f)
    listOf(leftRect to -16f, rightRect to 16f).forEach { (pos, angle) ->
        rotate(angle, pivot = Offset(pos.x + footSize.width / 2f, pos.y + footSize.height / 2f)) {
            drawOval(color = DuckFoot, topLeft = pos, size = footSize)
            drawOval(
                color = DuckOutline,
                topLeft = pos,
                size = footSize,
                style = Stroke(width = strokeW * 0.9f)
            )
        }
    }
}

private fun DrawScope.drawDuckBody(s: Float, strokeW: Float) {
    val bodyPath = Path().apply {
        moveTo(s * 0.44f, s * 0.215f)
        // Little cowlick tuft on top
        cubicTo(s * 0.42f, s * 0.145f, s * 0.465f, s * 0.125f, s * 0.515f, s * 0.165f)
        cubicTo(s * 0.545f, s * 0.19f, s * 0.575f, s * 0.205f, s * 0.61f, s * 0.225f)
        // Right cheek & plump lower belly
        cubicTo(s * 0.77f, s * 0.29f, s * 0.84f, s * 0.47f, s * 0.84f, s * 0.60f)
        cubicTo(s * 0.84f, s * 0.765f, s * 0.705f, s * 0.845f, s * 0.50f, s * 0.845f)
        // Left plump belly & cheek
        cubicTo(s * 0.295f, s * 0.845f, s * 0.16f, s * 0.765f, s * 0.16f, s * 0.60f)
        cubicTo(s * 0.16f, s * 0.44f, s * 0.24f, s * 0.255f, s * 0.44f, s * 0.215f)
        close()
    }
    drawPath(path = bodyPath, color = DuckYellow)
    drawPath(
        path = bodyPath,
        color = DuckOutline,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Inner tuft curl flourish
    val curlPath = Path().apply {
        moveTo(s * 0.445f, s * 0.215f)
        cubicTo(s * 0.47f, s * 0.24f, s * 0.515f, s * 0.235f, s * 0.525f, s * 0.21f)
    }
    drawPath(
        path = curlPath,
        color = DuckOutline,
        style = Stroke(width = strokeW * 0.78f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawDuckFace(s: Float, strokeW: Float, chirp: Float) {
    // Rosy peach blush cheeks
    drawOval(
        color = DuckBlush,
        topLeft = Offset(s * 0.215f, s * 0.405f),
        size = Size(s * 0.115f, s * 0.095f)
    )
    drawOval(
        color = DuckBlush,
        topLeft = Offset(s * 0.67f, s * 0.405f),
        size = Size(s * 0.115f, s * 0.095f)
    )

    // Eyes
    val eyeR = s * 0.032f
    drawCircle(color = DuckOutline, radius = eyeR, center = Offset(s * 0.345f, s * 0.39f))
    drawCircle(color = DuckOutline, radius = eyeR, center = Offset(s * 0.645f, s * 0.39f))

    // Stacked two-part orange duckling beak (opens slightly when chirping)
    val drop = s * 0.015f * chirp
    val lowerTopLeft = Offset(s * 0.456f, s * 0.415f + drop)
    val lowerSize = Size(s * 0.088f, s * 0.062f)
    drawOval(color = DuckBeak, topLeft = lowerTopLeft, size = lowerSize)
    drawOval(
        color = DuckOutline,
        topLeft = lowerTopLeft,
        size = lowerSize,
        style = Stroke(width = strokeW * 0.78f)
    )

    val upperTopLeft = Offset(s * 0.446f, s * 0.365f)
    val upperSize = Size(s * 0.108f, s * 0.068f)
    drawOval(color = DuckBeak, topLeft = upperTopLeft, size = upperSize)
    drawOval(
        color = DuckOutline,
        topLeft = upperTopLeft,
        size = upperSize,
        style = Stroke(width = strokeW * 0.78f)
    )
}

private fun DrawScope.drawWingClap(s: Float, strokeW: Float, clap1: Float, clap2: Float) {
    val clap = maxOf(clap1, clap2)
    // Left wing sweeps from outer side inward toward center belly to clap!
    val leftX = s * (0.145f + 0.245f * clap)
    val leftY = s * (0.56f - 0.025f * clap)
    val leftAngle = -28f + 56f * clap
    drawFlapWing(
        center = Offset(leftX, leftY),
        width = s * 0.17f,
        height = s * 0.115f,
        angleDeg = leftAngle,
        strokeW = strokeW
    )

    // Right wing sweeps symmetrically inward toward center belly!
    val rightX = s * (0.855f - 0.245f * clap)
    val rightY = s * (0.56f - 0.025f * clap)
    val rightAngle = 28f - 56f * clap
    drawFlapWing(
        center = Offset(rightX, rightY),
        width = s * 0.17f,
        height = s * 0.115f,
        angleDeg = rightAngle,
        strokeW = strokeW
    )

    // Joyful clap burst lines & sparkles when wings meet!
    val burst = ((clap - 0.55f) / 0.45f).coerceIn(0f, 1f)
    if (burst > 0.01f) {
        val origin = Offset(s * 0.50f, s * 0.54f)
        val angles = listOf(-128f, -90f, -52f)
        angles.forEach { deg ->
            val rad = deg * (PI.toFloat() / 180f)
            val r0 = s * (0.06f + 0.04f * burst)
            val r1 = s * (0.12f + 0.08f * burst)
            drawLine(
                color = DuckSparkGold.copy(alpha = 1f - burst * 0.4f),
                start = Offset(origin.x + cos(rad) * r0, origin.y + sin(rad) * r0),
                end = Offset(origin.x + cos(rad) * r1, origin.y + sin(rad) * r1),
                strokeWidth = strokeW * 0.55f,
                cap = StrokeCap.Round
            )
        }
        drawSparkleStar(
            center = Offset(s * 0.34f, s * (0.26f - 0.05f * burst)),
            radius = s * 0.036f * burst,
            color = DuckSparkGold.copy(alpha = 0.95f)
        )
        drawSparkleStar(
            center = Offset(s * 0.67f, s * (0.24f - 0.05f * burst)),
            radius = s * 0.032f * burst,
            color = DuckBeak.copy(alpha = 0.95f)
        )
    }
}

private fun DrawScope.drawControllerMash(s: Float, strokeW: Float, progress: Float) {
    // 4 snappy alternating taps (L -> R -> L -> R)
    val leftTap = maxOf(
        bellPulse(progress, 0.26f, 0.09f),
        bellPulse(progress, 0.58f, 0.09f)
    )
    val rightTap = maxOf(
        bellPulse(progress, 0.42f, 0.09f),
        bellPulse(progress, 0.74f, 0.09f)
    )
    val padTilt = (rightTap - leftTap) * 5.5f

    rotate(degrees = padTilt, pivot = Offset(s * 0.50f, s * 0.64f)) {
        // Gamepad silhouette
        val padPath = Path().apply {
            moveTo(s * 0.31f, s * 0.54f)
            lineTo(s * 0.69f, s * 0.54f)
            cubicTo(s * 0.76f, s * 0.54f, s * 0.79f, s * 0.68f, s * 0.74f, s * 0.75f)
            cubicTo(s * 0.70f, s * 0.79f, s * 0.64f, s * 0.77f, s * 0.60f, s * 0.71f)
            lineTo(s * 0.40f, s * 0.71f)
            cubicTo(s * 0.36f, s * 0.77f, s * 0.30f, s * 0.79f, s * 0.26f, s * 0.75f)
            cubicTo(s * 0.21f, s * 0.68f, s * 0.24f, s * 0.54f, s * 0.31f, s * 0.54f)
            close()
        }
        drawPath(path = padPath, color = DuckSlateMid)
        drawPath(
            path = padPath,
            color = DuckOutline,
            style = Stroke(width = strokeW * 0.85f, join = StrokeJoin.Round)
        )

        // D-pad on left
        val dCenter = Offset(s * 0.36f, s * 0.625f)
        val dArm = s * 0.042f
        val dColor = if (leftTap > 0.45f) DuckTealBright else DuckOutline
        drawLine(dColor, Offset(dCenter.x - dArm, dCenter.y), Offset(dCenter.x + dArm, dCenter.y), strokeW * 0.62f, StrokeCap.Round)
        drawLine(dColor, Offset(dCenter.x, dCenter.y - dArm), Offset(dCenter.x, dCenter.y + dArm), strokeW * 0.62f, StrokeCap.Round)

        // ABXY buttons on right
        val rBtn = s * 0.019f
        val abxy = listOf(
            Offset(s * 0.635f, s * 0.592f) to Color(0xFF66C58E), // X
            Offset(s * 0.595f, s * 0.625f) to Color(0xFF5FA5E6), // Y
            Offset(s * 0.675f, s * 0.625f) to Color(0xFFE86A6A), // A
            Offset(s * 0.635f, s * 0.658f) to Color(0xFFF6C65B)  // B
        )
        abxy.forEachIndexed { idx, (pos, col) ->
            val glow = if (rightTap > 0.45f && (idx == 0 || idx == 2)) 1.38f else 1f
            drawCircle(color = col, radius = rBtn * glow, center = pos)
        }

        // Wings holding & tapping controller
        drawFlapWing(
            center = Offset(s * (0.24f + 0.04f * leftTap), s * (0.62f - 0.02f * leftTap)),
            width = s * 0.16f,
            height = s * 0.10f,
            angleDeg = 14f + 16f * leftTap,
            strokeW = strokeW
        )
        drawFlapWing(
            center = Offset(s * (0.76f - 0.04f * rightTap), s * (0.62f - 0.02f * rightTap)),
            width = s * 0.16f,
            height = s * 0.10f,
            angleDeg = -14f - 16f * rightTap,
            strokeW = strokeW
        )
    }

    // Popping sparks on button taps
    if (leftTap > 0.4f) {
        drawSparkleStar(Offset(s * 0.30f, s * (0.49f - 0.04f * leftTap)), s * 0.03f * leftTap, DuckTeal)
    }
    if (rightTap > 0.4f) {
        drawSparkleStar(Offset(s * 0.70f, s * (0.49f - 0.04f * rightTap)), s * 0.032f * rightTap, DuckSparkGold)
    }
}

private fun DrawScope.drawPhoneMirrorPulse(s: Float, strokeW: Float, progress: Float, pulse: Float) {
    val lift = -s * 0.028f * pulse
    translate(top = lift) {
        // Smartphone body
        val phoneW = s * 0.24f
        val phoneH = s * 0.34f
        val phoneLeft = s * 0.50f - phoneW / 2f
        val phoneTop = s * 0.51f
        drawRoundRect(
            color = DuckSlateDark,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
        )
        drawRoundRect(
            color = DuckOutline,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(s * 0.04f, s * 0.04f),
            style = Stroke(width = strokeW * 0.72f)
        )

        // Glowing teal screen
        val pad = s * 0.025f
        val scrW = phoneW - pad * 2f
        val scrH = phoneH * 0.74f
        drawRoundRect(
            color = DuckTeal,
            topLeft = Offset(phoneLeft + pad, phoneTop + pad * 1.15f),
            size = Size(scrW, scrH),
            cornerRadius = CornerRadius(s * 0.018f, s * 0.018f)
        )
        // Animated sheen sweep across screen
        val sheenY = phoneTop + pad + (scrH * ((progress * 1.8f) % 1f)) * 0.65f
        drawLine(
            color = DuckTealBright.copy(alpha = 0.75f),
            start = Offset(phoneLeft + pad * 1.4f, sheenY + scrH * 0.16f),
            end = Offset(phoneLeft + phoneW - pad * 1.4f, sheenY),
            strokeWidth = s * 0.032f,
            cap = StrokeCap.Round
        )
        // Tiny home button dot
        drawCircle(
            color = DuckSlateMid,
            radius = s * 0.014f,
            center = Offset(s * 0.50f, phoneTop + phoneH - s * 0.032f)
        )

        // Little wings gripping the smartphone
        val flutter = sin(progress * 6f * PI.toFloat()) * 7f
        drawFlapWing(
            center = Offset(s * 0.355f, s * 0.65f),
            width = s * 0.145f,
            height = s * 0.095f,
            angleDeg = 18f + flutter,
            strokeW = strokeW
        )
        drawFlapWing(
            center = Offset(s * 0.645f, s * 0.65f),
            width = s * 0.145f,
            height = s * 0.095f,
            angleDeg = -18f - flutter,
            strokeW = strokeW
        )

        // 3 wireless cast ripple arcs above the smartphone
        val wavePhase = (progress * 2.2f) % 1f
        for (i in 0..2) {
            val w = (wavePhase + i * 0.28f) % 1f
            val r = s * (0.045f + 0.095f * w)
            val alpha = (1f - w).coerceIn(0f, 1f) * 0.9f
            drawArc(
                color = if (i == 1) DuckTeal.copy(alpha = alpha) else DuckSlateDark.copy(alpha = alpha),
                startAngle = -140f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(s * 0.50f - r, phoneTop - r * 0.85f),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokeW * 0.45f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawHeadphonesBand(s: Float, strokeW: Float) {
    val rect = Size(s * 0.68f, s * 0.62f)
    val topLeft = Offset(s * 0.16f, s * 0.105f)
    drawArc(
        color = DuckHeadphoneBand,
        startAngle = 185f,
        sweepAngle = 170f,
        useCenter = false,
        topLeft = topLeft,
        size = rect,
        style = Stroke(width = strokeW * 1.45f, cap = StrokeCap.Round)
    )
    drawArc(
        color = DuckOutline,
        startAngle = 185f,
        sweepAngle = 170f,
        useCenter = false,
        topLeft = topLeft,
        size = rect,
        style = Stroke(width = strokeW * 0.62f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawHeadphoneEarcups(s: Float, strokeW: Float) {
    val cupW = s * 0.115f
    val cupH = s * 0.175f
    listOf(Offset(s * 0.115f, s * 0.305f) to -12f, Offset(s * 0.77f, s * 0.305f) to 12f).forEach { (pos, rot) ->
        rotate(rot, pivot = Offset(pos.x + cupW / 2f, pos.y + cupH / 2f)) {
            drawOval(color = DuckHeadphoneBand, topLeft = pos, size = Size(cupW, cupH))
            drawOval(
                color = DuckCreamBg,
                topLeft = Offset(pos.x + cupW * 0.22f, pos.y + cupH * 0.12f),
                size = Size(cupW * 0.56f, cupH * 0.76f)
            )
            drawOval(
                color = DuckOutline,
                topLeft = pos,
                size = Size(cupW, cupH),
                style = Stroke(width = strokeW * 0.78f)
            )
        }
    }
}

private fun DrawScope.drawStreamMiniTv(s: Float, strokeW: Float, progress: Float) {
    val beat = kotlin.math.abs(sin(progress * 3f * PI.toFloat()))
    val tvW = s * 0.37f
    val tvH = s * 0.24f
    val tvLeft = s * 0.50f - tvW / 2f
    val tvTop = s * 0.56f

    // Cute V-antennas on top of TV
    val antBase = Offset(s * 0.50f, tvTop)
    drawLine(DuckOutline, antBase, Offset(s * 0.44f, tvTop - s * 0.065f), strokeW * 0.58f, StrokeCap.Round)
    drawLine(DuckOutline, antBase, Offset(s * 0.56f, tvTop - s * 0.065f), strokeW * 0.58f, StrokeCap.Round)

    // Retro cream TV body
    drawRoundRect(
        color = DuckCreamBg,
        topLeft = Offset(tvLeft, tvTop),
        size = Size(tvW, tvH),
        cornerRadius = CornerRadius(s * 0.045f, s * 0.045f)
    )
    drawRoundRect(
        color = DuckOutline,
        topLeft = Offset(tvLeft, tvTop),
        size = Size(tvW, tvH),
        cornerRadius = CornerRadius(s * 0.045f, s * 0.045f),
        style = Stroke(width = strokeW * 0.78f)
    )

    // Cyan screen
    val scrLeft = tvLeft + s * 0.032f
    val scrTop = tvTop + s * 0.032f
    val scrW = tvW * 0.64f
    val scrH = tvH - s * 0.064f
    drawRoundRect(
        color = DuckCyan,
        topLeft = Offset(scrLeft, scrTop),
        size = Size(scrW, scrH),
        cornerRadius = CornerRadius(s * 0.025f, s * 0.025f)
    )
    drawRoundRect(
        color = DuckOutline,
        topLeft = Offset(scrLeft, scrTop),
        size = Size(scrW, scrH),
        cornerRadius = CornerRadius(s * 0.025f, s * 0.025f),
        style = Stroke(width = strokeW * 0.45f)
    )

    // Pulsing Play triangle
    val cx = scrLeft + scrW * 0.52f
    val cy = scrTop + scrH * 0.50f
    val pScale = 1f + 0.24f * beat
    val playPath = Path().apply {
        moveTo(cx - s * 0.032f * pScale, cy - s * 0.042f * pScale)
        lineTo(cx + s * 0.046f * pScale, cy)
        lineTo(cx - s * 0.032f * pScale, cy + s * 0.042f * pScale)
        close()
    }
    drawPath(path = playPath, color = Color.White)

    // Mini dials on right side of TV
    val dialX = tvLeft + tvW - s * 0.048f
    drawCircle(DuckOutline, radius = s * 0.018f, center = Offset(dialX, tvTop + tvH * 0.34f))
    drawCircle(DuckOutline, radius = s * 0.015f, center = Offset(dialX, tvTop + tvH * 0.68f))

    // Little wings hugging TV sides
    drawFlapWing(
        center = Offset(tvLeft - s * 0.01f, tvTop + tvH * 0.52f),
        width = s * 0.145f,
        height = s * 0.095f,
        angleDeg = 20f + beat * 8f,
        strokeW = strokeW
    )
    drawFlapWing(
        center = Offset(tvLeft + tvW + s * 0.01f, tvTop + tvH * 0.52f),
        width = s * 0.145f,
        height = s * 0.095f,
        angleDeg = -20f - beat * 8f,
        strokeW = strokeW
    )

    // Floating audio sparkle pops above TV
    if (beat > 0.35f) {
        drawSparkleStar(Offset(s * 0.38f, tvTop - s * (0.07f + 0.04f * beat)), s * 0.028f * beat, DuckCyan)
        drawSparkleStar(Offset(s * 0.62f, tvTop - s * (0.08f + 0.04f * beat)), s * 0.026f * beat, DuckSparkGold)
    }
}

private fun DrawScope.drawWatchWristFlick(s: Float, strokeW: Float, progress: Float, flick: Float) {
    // Left wing waves happily
    drawFlapWing(
        center = Offset(s * 0.145f, s * (0.52f - 0.03f * flick)),
        width = s * 0.155f,
        height = s * 0.105f,
        angleDeg = -32f - 18f * flick,
        strokeW = strokeW
    )

    // Right wing lifts proudly to show off the smartwatch!
    val wingCenter = Offset(s * (0.78f - 0.03f * flick), s * (0.54f - 0.06f * flick))
    rotate(degrees = -22f - 16f * flick, pivot = wingCenter) {
        drawFlapWing(
            center = wingCenter,
            width = s * 0.175f,
            height = s * 0.12f,
            angleDeg = 0f,
            strokeW = strokeW
        )

        // Smartwatch band across wing
        val watchCenter = Offset(wingCenter.x - s * 0.01f, wingCenter.y)
        rotate(degrees = 26f, pivot = watchCenter) {
            drawRoundRect(
                color = DuckSlateDark,
                topLeft = Offset(watchCenter.x - s * 0.045f, watchCenter.y - s * 0.11f),
                size = Size(s * 0.09f, s * 0.22f),
                cornerRadius = CornerRadius(s * 0.02f, s * 0.02f)
            )
            // Watch bezel & glowing teal screen
            val watchR = s * 0.068f
            drawCircle(color = DuckOutline, radius = watchR + strokeW * 0.28f, center = watchCenter)
            drawCircle(color = DuckSlateDark, radius = watchR, center = watchCenter)
            drawCircle(color = DuckTeal, radius = watchR * 0.74f, center = watchCenter)
            drawCircle(color = Color(0xFF1F3B3B), radius = watchR * 0.56f, center = watchCenter)

            // Animated tiny clock hand sweeping on flick
            val handAngle = (-90f + progress * 360f) * (PI.toFloat() / 180f)
            val handLen = watchR * 0.42f
            drawLine(
                color = DuckTealBright,
                start = watchCenter,
                end = Offset(watchCenter.x + cos(handAngle) * handLen, watchCenter.y + sin(handAngle) * handLen),
                strokeWidth = strokeW * 0.34f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = DuckTealBright,
                start = watchCenter,
                end = Offset(watchCenter.x + handLen * 0.75f, watchCenter.y),
                strokeWidth = strokeW * 0.34f,
                cap = StrokeCap.Round
            )
        }
    }

    // Glowing pulse ring & sparkle around watch on wrist flick!
    if (flick > 0.25f) {
        val pulseR = s * (0.08f + 0.09f * flick)
        drawCircle(
            color = DuckTealBright.copy(alpha = (1f - flick * 0.55f) * 0.85f),
            radius = pulseR,
            center = Offset(s * 0.77f, s * (0.52f - 0.06f * flick)),
            style = Stroke(width = strokeW * 0.42f)
        )
        drawSparkleStar(
            center = Offset(s * 0.86f, s * (0.37f - 0.04f * flick)),
            radius = s * 0.034f * flick,
            color = DuckSparkGold
        )
    }
}

private fun DrawScope.drawFlapWing(
    center: Offset,
    width: Float,
    height: Float,
    angleDeg: Float,
    strokeW: Float
) {
    rotate(degrees = angleDeg, pivot = center) {
        val topLeft = Offset(center.x - width / 2f, center.y - height / 2f)
        val size = Size(width, height)
        drawOval(color = DuckYellow, topLeft = topLeft, size = size)
        drawOval(
            color = DuckOutline,
            topLeft = topLeft,
            size = size,
            style = Stroke(width = strokeW * 0.88f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color) {
    if (radius <= 0.5f) return
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
