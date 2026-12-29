package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hid.ControllerVibrationEngine
import com.example.ui.icons.filled.Bolt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun HoldablePadButton(
    label: String,
    pressed: Boolean,
    accent: Color,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isCircle: Boolean = false,
    cornerRadiusDp: Int = 14,
    hapticsEnabled: Boolean = true,
    isTrigger: Boolean = false,
    turbo: Boolean = false,
    stickyLocked: Boolean = false,
    visualHeight: androidx.compose.ui.unit.Dp? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestTurbo by rememberUpdatedState(turbo)
    val shape = if (isCircle) CircleShape else RoundedCornerShape(cornerRadiusDp.dp)
    val innerShape = if (isCircle) CircleShape else RoundedCornerShape((cornerRadiusDp - 1).coerceAtLeast(4).dp)
    val isLit = pressed || stickyLocked
    val skin = LocalControllerSkin.current
    val surface = LocalControllerSurface.current
    val tactilePress = LocalControllerTactilePress.current
    val isSkinned = skin.isKeycapSkinned && !surface.isAmoled
    val isReal = skin.isReal && !surface.isAmoled
    val keycap = skin.resolvedKeycapTheme
    val isOverlay = surface == ControllerSurface.STREAM_OVERLAY

    val travelY by animateDpAsState(
        targetValue = if (tactilePress && isLit) (if (isSkinned || isReal) 3.dp else 2.dp) else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "padButtonTravel"
    )

    val activeFillAlpha = surfaceActiveFillAlpha(if (isTrigger) 0.48f else 0.28f)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val stickyBorderColor = if (isDark) Color.White else MaterialTheme.colorScheme.tertiary
    val borderWidth = when {
        stickyLocked -> 2.8.dp
        pressed && isTrigger -> 2.5.dp
        pressed -> 2.dp
        else -> 1.dp
    }
    val showSkirt = tactilePress && (isSkinned || isReal)
    val skirtColor = when {
        !showSkirt -> Color.Transparent
        isLit && isSkinned -> if (isOverlay) keycap.accentSkirt.copy(alpha = 0.72f) else keycap.accentSkirt
        isLit -> accent.copy(alpha = 0.68f)
        isSkinned -> if (isOverlay) keycap.modSkirt.copy(alpha = 0.58f) else keycap.modSkirt
        else -> if (isOverlay) Color(0xFF14171D).copy(alpha = 0.58f) else Color(0xFF14171D)
    }
    val faceFill = when {
        isSkinned && isLit -> if (isOverlay) keycap.accentFace.copy(alpha = 0.84f) else keycap.accentFace
        isSkinned -> if (isOverlay) keycap.modFace.copy(alpha = 0.62f) else keycap.modFace
        isLit -> accent.copy(alpha = activeFillAlpha)
        isReal -> if (isOverlay) Color(0xFF242830).copy(alpha = 0.72f) else Color(0xFF242830)
        else -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    val faceBorder = BorderStroke(
        width = borderWidth,
        color = when {
            stickyLocked -> stickyBorderColor
            isSkinned && pressed -> keycap.accentFace
            isSkinned -> keycap.alphaSkirt.copy(alpha = 0.48f)
            pressed -> accent
            isReal -> Color(0xFF434A56)
            else -> surfaceIdleBorder(MaterialTheme.colorScheme.outline)
        }
    )
    val contentTint = when {
        isSkinned && isLit -> keycap.accentInk
        isSkinned -> keycap.modInk
        isReal && isLit -> if (accent.luminance() > 0.55f) Color(0xFF14181F) else Color.White
        isReal -> Color(0xFFE5EAF2)
        pressed -> MaterialTheme.colorScheme.onSurface
        else -> accent
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pointerInput(label, turbo) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = isTrigger)
                    }
                    var turboJob: Job? = null
                    if (latestTurbo) {
                        turboJob = scope.launch {
                            while (true) {
                                latestCallback(true)
                                delay(45L)
                                latestCallback(false)
                                delay(45L)
                            }
                        }
                    } else {
                        latestCallback(true)
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val stillDown = event.changes.any { it.id == down.id && it.pressed }
                            event.changes.forEach { if (it.id == down.id) it.consume() }
                            if (!stillDown) break
                        }
                    } finally {
                        turboJob?.cancel()
                        latestCallback(false)
                    }
                }
            }
            .then(
                if (showSkirt) {
                    Modifier
                        .clip(shape)
                        .background(skirtColor)
                        .padding(start = 1.5.dp, end = 1.5.dp, top = 1.dp, bottom = 4.5.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Surface(
            shape = innerShape,
            color = faceFill,
            border = faceBorder,
            modifier = (if (visualHeight != null) {
                Modifier
                    .fillMaxWidth()
                    .height(visualHeight)
            } else {
                Modifier.fillMaxSize()
            })
                .offset(y = travelY)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (isTrigger && pressed) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(0.72f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (isSkinned) keycap.accentInk.copy(alpha = 0.72f) else accent)
                    )
                }
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentTint,
                        modifier = Modifier.size(22.dp)
                    )
                } else if (turbo) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = contentTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = contentTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentTint
                    )
                }
            }
        }
    }
}

@Composable
internal fun AnalogTriggerSlider(
    label: String,
    value: Float,
    fillFromRight: Boolean,
    accent: Color,
    hapticsEnabled: Boolean,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    visualHeight: androidx.compose.ui.unit.Dp? = null
) {
    val clamped = value.coerceIn(0f, 1f)
    val active = clamped > 0.02f
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestCallback by rememberUpdatedState(onValueChanged)
    val skin = LocalControllerSkin.current
    val surface = LocalControllerSurface.current
    val tactilePress = LocalControllerTactilePress.current
    val isSkinned = skin.isKeycapSkinned && !surface.isAmoled
    val keycap = skin.resolvedKeycapTheme
    val isOverlay = surface == ControllerSurface.STREAM_OVERLAY

    val travelY by animateDpAsState(
        targetValue = if (tactilePress) (clamped * 2.5f).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "triggerTravel"
    )

    val showSkirt = tactilePress && isSkinned
    val skirtColor = when {
        !showSkirt -> Color.Transparent
        active -> if (isOverlay) keycap.accentSkirt.copy(alpha = 0.72f) else keycap.accentSkirt
        else -> if (isOverlay) keycap.modSkirt.copy(alpha = 0.56f) else keycap.modSkirt
    }
    val baseColor = if (isSkinned) {
        if (isOverlay) keycap.modFace.copy(alpha = 0.60f) else keycap.modFace
    } else {
        surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    val barAccent = if (isSkinned) keycap.accentFace else accent
    val outlineColor = when {
        isSkinned && active -> keycap.accentFace
        isSkinned -> keycap.alphaSkirt.copy(alpha = 0.52f)
        active -> accent
        else -> surfaceIdleBorder(MaterialTheme.colorScheme.outline)
    }
    val pct = (clamped * 100f).roundToInt()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(label, fillFromRight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.coerceAtLeast(1).toFloat()

                    fun computeFraction(x: Float): Float {
                        val raw = if (fillFromRight) (widthPx - x) / widthPx else x / widthPx
                        return raw.coerceIn(0f, 1f)
                    }

                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                    }
                    latestCallback(computeFraction(down.position.x))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            latestCallback(computeFraction(change.position.x))
                        }
                    } finally {
                        latestCallback(0f)
                    }
                }
            }
            .then(
                if (showSkirt) {
                    Modifier
                        .background(skirtColor)
                        .padding(start = 1.5.dp, end = 1.5.dp, top = 1.dp, bottom = 4.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Surface(
            shape = RoundedCornerShape(if (isSkinned) 10.dp else 12.dp),
            color = baseColor,
            border = BorderStroke(if (active) 2.5.dp else 1.dp, outlineColor),
            modifier = (if (visualHeight != null) {
                Modifier
                    .fillMaxWidth()
                    .height(visualHeight)
            } else {
                Modifier.fillMaxSize()
            })
                .offset(y = travelY)
                .clip(RoundedCornerShape(if (isSkinned) 10.dp else 12.dp))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fillW = size.width * clamped
                    if (fillW > 0.5f) {
                        val startX = if (fillFromRight) size.width - fillW else 0f
                        drawRect(
                            color = barAccent.copy(alpha = if (isSkinned) 0.56f else 0.38f),
                            topLeft = Offset(startX, 0f),
                            size = Size(fillW, size.height)
                        )
                        val indicatorX = if (fillFromRight) startX else fillW
                        drawLine(
                            color = barAccent,
                            start = Offset(indicatorX, 0f),
                            end = Offset(indicatorX, size.height),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                    val cueColor = (if (isSkinned) keycap.modInk else accent).copy(alpha = if (active) 0.45f else 0.32f)
                    val cy = size.height / 2f
                    val step = 5.dp.toPx()
                    val base = if (fillFromRight) size.width - 10.dp.toPx() else 10.dp.toPx()
                    val dir = if (fillFromRight) -1f else 1f
                    if (!active) {
                        drawLine(
                            color = cueColor,
                            start = Offset(base, cy - 5.dp.toPx()),
                            end = Offset(base + dir * step, cy),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = cueColor,
                            start = Offset(base, cy + 5.dp.toPx()),
                            end = Offset(base + dir * step, cy),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                val labelColor = when {
                    isSkinned && clamped > 0.52f -> keycap.accentInk
                    isSkinned -> keycap.modInk
                    clamped > 0.6f && accent.luminance() < 0.55f -> Color.White
                    else -> accent
                }
                Text(
                    text = if (active) "$label $pct%" else label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = labelColor,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}
