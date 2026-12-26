package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.data.GamepadStyle
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.theme.MonoTextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal val LocalOctagonalStickGate = compositionLocalOf { false }

@Composable
internal fun AnalogStickPad(
    label: String,
    accent: Color,
    size: Dp,
    freeStick: Boolean = false,
    freeZoneWidth: Dp = size,
    freeZoneHeight: Dp = size,
    stickClickEnabled: Boolean = false,
    stickClickLocked: Boolean = false,
    hapticsEnabled: Boolean = true,
    onStickClickTap: () -> Unit = {},
    onStickClickDoubleTap: () -> Unit = {},
    onAxisChanged: (normX: Float, normY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var freeOrigin by remember { mutableStateOf<Offset?>(null) }
    var active by remember { mutableStateOf(false) }
    val latestAxisCallback by rememberUpdatedState(onAxisChanged)
    val latestStickClickTap by rememberUpdatedState(onStickClickTap)
    val latestStickClickDoubleTap by rememberUpdatedState(onStickClickDoubleTap)
    val latestStickClickLocked by rememberUpdatedState(stickClickLocked)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)
    val skin = LocalControllerSkin.current
    val surface = LocalControllerSurface.current
    val tactilePress = LocalControllerTactilePress.current
    val gamepadStyle = LocalGamepadStyle.current
    val isSkinned = skin.isKeycapSkinned && !surface.isAmoled
    val isReal = skin.isReal && !surface.isAmoled
    val keycap = skin.resolvedKeycapTheme
    val isOverlay = surface == ControllerSurface.STREAM_OVERLAY
    val isPressedDown = active || stickClickLocked
    val capLiftDp by animateDpAsState(
        targetValue = when {
            !tactilePress -> 0.dp
            isPressedDown -> 0.dp
            isSkinned || isReal -> 4.dp
            else -> 2.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "stickCapLift"
    )
    val capScale by animateFloatAsState(
        targetValue = if (tactilePress && isPressedDown) 0.95f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "stickCapScale"
    )
    val ringBase = if (isSkinned) {
        if (isOverlay) keycap.modSkirt.copy(alpha = 0.56f) else keycap.modSkirt
    } else {
        surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    val outlineColor = if (isSkinned) {
        keycap.alphaSkirt.copy(alpha = if (isOverlay) 0.72f else 0.85f)
    } else {
        surfaceIdleBorder(MaterialTheme.colorScheme.outline)
    }
    val activeAccentColor = if (isSkinned) keycap.accentFace else accent
    val lockedRingColor = MaterialTheme.colorScheme.tertiary
    val isGyroDriven = LocalGyroDrivenStickLabel.current == label

    val boxW = if (freeStick) freeZoneWidth.coerceAtLeast(size) else size
    val boxH = if (freeStick) freeZoneHeight.coerceAtLeast(size) else size
    val hasExpandedFreeZone = freeStick && (boxW > size + 2.dp || boxH > size + 2.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(boxW)
            .height(boxH)
            .pointerInput(label, size, freeStick, stickClickEnabled) {
                val stickDiamPx = size.toPx().coerceAtLeast(1f)
                val maxRadius = (stickDiamPx * 0.34f).coerceAtLeast(1f)
                val tapSlopPx = 14.dp.toPx()
                var lastTapUpMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTimeMs = System.currentTimeMillis()
                    var maxMovePx = 0f
                    var releasedCleanly = false

                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val origin = if (freeStick) down.position else center
                    freeOrigin = if (freeStick) origin else null
                    active = true

                    fun dispatch(pos: Offset) {
                        val dx = pos.x - origin.x
                        val dy = pos.y - origin.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxRadius) {
                            Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        val rawX = clamped.x / maxRadius
                        val rawY = clamped.y / maxRadius
                        val mag = hypot(rawX, rawY)
                        val deadzone = 0.08f
                        if (mag <= deadzone) {
                            latestAxisCallback(0f, 0f)
                        } else {
                            val rescaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
                            latestAxisCallback((rawX / mag) * rescaled, (rawY / mag) * rescaled)
                        }
                    }

                    down.consume()
                    dispatch(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            val moveDist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (moveDist > maxMovePx) maxMovePx = moveDist
                            if (!change.pressed) {
                                releasedCleanly = true
                                break
                            }
                            dispatch(change.position)
                        }
                    } finally {
                        active = false
                        freeOrigin = null
                        knobOffset = Offset.Zero
                        latestAxisCallback(0f, 0f)
                    }

                    if (stickClickEnabled && releasedCleanly) {
                        val upTimeMs = System.currentTimeMillis()
                        val holdMs = upTimeMs - downTimeMs
                        if (maxMovePx <= tapSlopPx && holdMs <= 240L) {
                            if (latestStickClickLocked) {
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            } else if (upTimeMs - lastTapUpMs <= 310L) {
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                                }
                                latestStickClickDoubleTap()
                            } else {
                                lastTapUpMs = upTimeMs
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            }
                        } else {
                            lastTapUpMs = 0L
                        }
                    }
                }
            }
    ) {
        val octagonalGate = LocalOctagonalStickGate.current
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val stickDiamPx = size.toPx().coerceAtMost(this.size.minDimension)
            val outerR = stickDiamPx / 2f - 4.dp.toPx()
            val knobR = outerR * 0.42f

            if (hasExpandedFreeZone) {
                val zoneRadius = (this.size.minDimension / 2f - 1.dp.toPx()).coerceAtLeast(outerR)
                drawCircle(
                    color = (if (active) activeAccentColor else outlineColor).copy(alpha = if (active) 0.10f else 0.06f),
                    radius = zoneRadius,
                    center = center
                )
                drawCircle(
                    color = (if (active) activeAccentColor else outlineColor).copy(alpha = if (active) 0.40f else 0.22f),
                    radius = zoneRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Always draw the whole floating stick ring at the exact touch-down origin (never clipped)
            // so every press visually and logically starts from exact (0, 0) under the thumb.
            val activeOrigin = if (freeStick) freeOrigin else null
            val drawCenter = activeOrigin ?: center

            if (freeStick && active && drawCenter != center) {
                drawCircle(
                    color = outlineColor.copy(alpha = 0.20f),
                    radius = outerR * 0.55f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            if (octagonalGate) {
                val gatePath = Path().apply {
                    for (i in 0 until 8) {
                        val angle = (i * 45.0 - 22.5) * (PI / 180.0)
                        val px = drawCenter.x + (cos(angle) * outerR).toFloat()
                        val py = drawCenter.y + (sin(angle) * outerR).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(path = gatePath, color = ringBase)
                drawPath(
                    path = gatePath,
                    color = when {
                        stickClickLocked -> lockedRingColor
                        active -> activeAccentColor
                        else -> outlineColor
                    },
                    style = Stroke(
                        width = when {
                            stickClickLocked -> 3.dp.toPx()
                            active -> 2.5.dp.toPx()
                            else -> 1.5.dp.toPx()
                        }
                    )
                )
            } else {
                drawCircle(color = ringBase, radius = outerR, center = drawCenter)
                drawCircle(
                    color = when {
                        stickClickLocked -> lockedRingColor
                        active -> activeAccentColor
                        else -> outlineColor
                    },
                    radius = outerR,
                    center = drawCenter,
                    style = Stroke(
                        width = when {
                            stickClickLocked -> 3.dp.toPx()
                            active -> 2.5.dp.toPx()
                            else -> 1.5.dp.toPx()
                        }
                    )
                )
            }
            drawCircle(
                color = if (isSkinned) keycap.modInk.copy(alpha = 0.20f) else outlineColor.copy(alpha = 0.45f),
                radius = outerR * 0.45f,
                center = drawCenter,
                style = Stroke(width = 1.dp.toPx())
            )

            val puckCenter = drawCenter + knobOffset
            val liftPx = capLiftDp.toPx()
            val capR = knobR * capScale
            if (active) {
                drawLine(
                    color = (if (stickClickLocked) lockedRingColor else activeAccentColor).copy(alpha = 0.65f),
                    start = drawCenter,
                    end = puckCenter,
                    strokeWidth = 3.dp.toPx()
                )
            }

            val puckAccent = if (stickClickLocked) lockedRingColor else activeAccentColor
            val stickCapCenter = if (surface.isAmoled || !tactilePress) {
                puckCenter
            } else {
                puckCenter + Offset(0f, -liftPx * if (isSkinned || isReal) 0.55f else 0.45f)
            }
            if (isSkinned) {
                val skirtColor = when {
                    stickClickLocked -> lockedRingColor.copy(alpha = 0.72f)
                    active -> if (isOverlay) keycap.accentSkirt.copy(alpha = 0.78f) else keycap.accentSkirt
                    else -> if (isOverlay) keycap.alphaSkirt.copy(alpha = 0.72f) else keycap.alphaSkirt
                }
                val capFaceColor = when {
                    stickClickLocked -> lockedRingColor
                    active -> if (isOverlay) keycap.accentFace.copy(alpha = 0.88f) else keycap.accentFace
                    else -> if (isOverlay) keycap.alphaFace.copy(alpha = 0.76f) else keycap.alphaFace
                }
                if (tactilePress) {
                    drawCircle(
                        color = skirtColor,
                        radius = capR,
                        center = puckCenter + Offset(0f, liftPx * 0.45f)
                    )
                }
                drawCircle(
                    color = capFaceColor,
                    radius = capR * 0.96f,
                    center = stickCapCenter
                )
                drawCircle(
                    color = if (active || stickClickLocked) {
                        keycap.accentInk.copy(alpha = 0.28f)
                    } else {
                        keycap.alphaSkirt.copy(alpha = 0.55f)
                    },
                    radius = capR * 0.96f,
                    center = stickCapCenter,
                    style = Stroke(width = if (stickClickLocked) 2.5.dp.toPx() else 1.4.dp.toPx())
                )
                drawCircle(
                    color = if (active || stickClickLocked) {
                        keycap.accentInk.copy(alpha = 0.34f)
                    } else {
                        keycap.alphaInk.copy(alpha = 0.22f)
                    },
                    radius = capR * 0.68f,
                    center = stickCapCenter,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            } else if (isReal) {
                val hardwareCapFill = when (gamepadStyle) {
                    GamepadStyle.XBOX -> Color(0xFF1F242B)
                    GamepadStyle.DUALSENSE -> Color(0xFF232730)
                    GamepadStyle.NINTENDO -> Color(0xFF282C34)
                }
                val hardwareCapSkirt = when (gamepadStyle) {
                    GamepadStyle.XBOX -> Color(0xFF12161B)
                    GamepadStyle.DUALSENSE -> Color(0xFF14181F)
                    GamepadStyle.NINTENDO -> Color(0xFF181B20)
                }
                if (tactilePress) {
                    drawCircle(
                        color = if (active || stickClickLocked) {
                            puckAccent.copy(alpha = 0.34f)
                        } else {
                            hardwareCapSkirt.copy(alpha = 0.72f)
                        },
                        radius = capR,
                        center = puckCenter + Offset(0f, liftPx * 0.5f)
                    )
                }
                drawCircle(
                    color = when {
                        stickClickLocked -> lockedRingColor.copy(alpha = 0.46f)
                        active -> accent.copy(alpha = 0.30f)
                        else -> hardwareCapFill.copy(alpha = 0.92f)
                    },
                    radius = capR,
                    center = stickCapCenter
                )
                drawCircle(
                    color = when {
                        stickClickLocked -> lockedRingColor
                        active -> puckAccent
                        gamepadStyle == GamepadStyle.NINTENDO -> accent.copy(alpha = 0.85f)
                        gamepadStyle == GamepadStyle.DUALSENSE -> Color(0xFF5C9DFF).copy(alpha = 0.68f)
                        else -> puckAccent.copy(alpha = 0.72f)
                    },
                    radius = capR,
                    center = stickCapCenter,
                    style = Stroke(width = if (stickClickLocked) 2.5.dp.toPx() else 1.9.dp.toPx())
                )

                val textureInk = if (active || stickClickLocked) Color.White.copy(alpha = 0.44f) else Color.White.copy(alpha = 0.24f)
                when (gamepadStyle) {
                    GamepadStyle.XBOX -> {
                        val innerTickR = capR * 0.74f
                        val outerTickR = capR * 0.90f
                        for (i in 0 until 12) {
                            val angle = (i * 30.0) * (PI / 180.0)
                            val cx = cos(angle).toFloat()
                            val sy = sin(angle).toFloat()
                            drawLine(
                                color = textureInk,
                                start = stickCapCenter + Offset(cx * innerTickR, sy * innerTickR),
                                end = stickCapCenter + Offset(cx * outerTickR, sy * outerTickR),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = textureInk.copy(alpha = textureInk.alpha * 0.78f),
                            radius = capR * 0.56f,
                            center = stickCapCenter,
                            style = Stroke(width = 1.1.dp.toPx())
                        )
                    }
                    GamepadStyle.DUALSENSE -> {
                        drawCircle(
                            color = if (active) Color(0xFF5C9DFF).copy(alpha = 0.52f) else textureInk,
                            radius = capR * 0.84f,
                            center = stickCapCenter,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        drawCircle(
                            color = textureInk.copy(alpha = textureInk.alpha * 0.75f),
                            radius = capR * 0.62f,
                            center = stickCapCenter,
                            style = Stroke(width = 1.1.dp.toPx())
                        )
                    }
                    GamepadStyle.NINTENDO -> {
                        val innerNotchR = capR * 0.64f
                        val outerNotchR = capR * 0.89f
                        for (i in 0 until 4) {
                            val angle = (i * 90.0) * (PI / 180.0)
                            val cx = cos(angle).toFloat()
                            val sy = sin(angle).toFloat()
                            drawLine(
                                color = if (active || stickClickLocked) {
                                    Color.White.copy(alpha = 0.65f)
                                } else {
                                    textureInk.copy(alpha = (textureInk.alpha * 1.25f).coerceAtMost(0.65f))
                                },
                                start = stickCapCenter + Offset(cx * innerNotchR, sy * innerNotchR),
                                end = stickCapCenter + Offset(cx * outerNotchR, sy * outerNotchR),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = textureInk.copy(alpha = textureInk.alpha * 0.65f),
                            radius = capR * 0.58f,
                            center = stickCapCenter,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            } else {
                // Clean Dock default (Material 3 translucent puck & ring, no hardware textures)
                if (!surface.isAmoled && tactilePress) {
                    drawCircle(
                        color = puckAccent.copy(alpha = if (active || stickClickLocked) 0.24f else 0.12f),
                        radius = capR,
                        center = puckCenter + Offset(0f, liftPx * 0.45f)
                    )
                }
                drawCircle(
                    color = when {
                        stickClickLocked -> lockedRingColor.copy(alpha = 0.42f)
                        active -> accent.copy(alpha = 0.35f)
                        else -> accent.copy(alpha = 0.16f)
                    },
                    radius = capR,
                    center = stickCapCenter
                )
                drawCircle(
                    color = puckAccent,
                    radius = capR,
                    center = stickCapCenter,
                    style = Stroke(width = if (stickClickLocked) 2.5.dp.toPx() else 2.dp.toPx())
                )
            }
        }
        val labelOffsetY = if (surface.isAmoled || !tactilePress) 0.dp else -capLiftDp * if (isSkinned || isReal) 0.55f else 0.45f
        val idleLabelColor = when {
            isSkinned && stickClickLocked -> keycap.accentInk
            isSkinned -> keycap.alphaInk
            isReal -> Color.White.copy(alpha = 0.90f)
            else -> accent
        }
        if (!active) {
            if (stickClickLocked) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.offset(y = labelOffsetY)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "${label}3 sticky locked",
                        tint = if (isSkinned) keycap.accentInk else lockedRingColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${label}3",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSkinned) keycap.accentInk else lockedRingColor
                    )
                }
            } else if (isGyroDriven) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.offset(y = labelOffsetY)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = idleLabelColor
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isSkinned) keycap.accentFace else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isSkinned) keycap.accentSkirt else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                    ) {
                        Text(
                            text = "GYRO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSkinned) keycap.accentInk else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = idleLabelColor,
                    modifier = Modifier.offset(y = labelOffsetY)
                )
            }
        }
    }
}

internal fun hatLabel(hat: Int): String = when (hat) {
    BluetoothHidController.GAMEPAD_HAT_UP -> "N"
    BluetoothHidController.GAMEPAD_HAT_UP_RIGHT -> "NE"
    BluetoothHidController.GAMEPAD_HAT_RIGHT -> "E"
    BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT -> "SE"
    BluetoothHidController.GAMEPAD_HAT_DOWN -> "S"
    BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT -> "SW"
    BluetoothHidController.GAMEPAD_HAT_LEFT -> "W"
    BluetoothHidController.GAMEPAD_HAT_UP_LEFT -> "NW"
    else -> "C"
}

@Composable
internal fun GyroToggleChip(
    enabled: Boolean,
    available: Boolean,
    onToggle: () -> Unit,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    val active = enabled && available
    val bgColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (!showLabel) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        !available -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Surface(
        onClick = onToggle,
        enabled = available,
        shape = RoundedCornerShape(if (showLabel) 10.dp else 14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = if (showLabel) {
            modifier.heightIn(min = 48.dp)
        } else {
            modifier
                .widthIn(min = 48.dp)
                .heightIn(min = 48.dp)
        }
    ) {
        if (showLabel) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = if (active) "Disable gyro aim" else "Enable gyro aim",
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        when {
                            !available -> R.string.gamepad_no_gyro
                            active -> R.string.gamepad_gyro_on
                            else -> R.string.gamepad_gyro_off
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = fgColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = when {
                        !available -> stringResource(R.string.gamepad_no_gyro)
                        active -> "Disable gyro aim"
                        else -> "Enable gyro aim"
                    },
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun GyroActiveStatusBanner(
    targetLabel: String,
    dsuRunning: Boolean,
    dsuPort: Int,
    onTapAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (dsuRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val bg = if (dsuRunning) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f)
    }
    val fg = if (dsuRunning) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val udpText = if (dsuRunning) "UDP :$dsuPort ON" else "Enable UDP"
    Surface(
        onClick = onTapAction,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .testTag("gyro_active_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ScreenRotation,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Gyro → $targetLabel · $udpText",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DualSenseTouchpadSurface(
    hapticsEnabled: Boolean,
    onMove: (dx: Int, dy: Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val latestMove by rememberUpdatedState(onMove)
    val latestClick by rememberUpdatedState(onClick)
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var pressed by remember { mutableStateOf(false) }

    val padShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )
    val skin = LocalControllerSkin.current
    val surface = LocalControllerSurface.current
    val isSkinned = skin.isKeycapSkinned && !surface.isAmoled
    val isReal = skin.isReal && !surface.isAmoled
    val keycap = skin.resolvedKeycapTheme
    val isOverlay = surface == ControllerSurface.STREAM_OVERLAY
    val padBg = when {
        isSkinned && pressed -> if (isOverlay) keycap.modSkirt.copy(alpha = 0.65f) else keycap.modSkirt
        isSkinned -> if (isOverlay) keycap.modFace.copy(alpha = 0.56f) else keycap.modFace
        pressed -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
        else -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    val lightBarBase = if (isReal) Color(0xFF4C8BFF) else MaterialTheme.colorScheme.primary
    val lightBarColor = when {
        isSkinned && pressed -> keycap.accentFace
        isSkinned -> keycap.accentFace.copy(alpha = 0.55f)
        pressed -> lightBarBase
        else -> lightBarBase.copy(alpha = if (isReal) 0.68f else 0.45f)
    }
    val dotColor = if (isSkinned) {
        keycap.modInk.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    }
    val borderColor = when {
        isSkinned && pressed -> keycap.accentFace
        isSkinned -> keycap.alphaSkirt.copy(alpha = 0.58f)
        pressed -> lightBarBase
        else -> surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
    }
    val labelTint = if (isSkinned) {
        keycap.modInk.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Surface(
        shape = padShape,
        color = padBg,
        border = BorderStroke(if (pressed) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(padShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    val startTime = down.uptimeMillis
                    val startPos = down.position
                    var lastPos = startPos
                    var residualX = 0f
                    var residualY = 0f
                    var moved = false
                    val slopPx = 10.dp.toPx()

                    touchPos = down.position
                    pressed = true

                    try {
                        do {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                            if (pointer != null && pointer.pressed) {
                                val delta = pointer.position - lastPos
                                lastPos = pointer.position
                                touchPos = pointer.position
                                if (!moved && (pointer.position - startPos).getDistance() > slopPx) {
                                    moved = true
                                }
                                if (moved) {
                                    residualX += delta.x * 1.5f
                                    residualY += delta.y * 1.5f
                                    val dx = residualX.roundToInt()
                                    val dy = residualY.roundToInt()
                                    if (dx != 0 || dy != 0) {
                                        residualX -= dx
                                        residualY -= dy
                                        latestMove(dx, dy)
                                    }
                                }
                                pointer.consume()
                            } else {
                                event.changes.forEach { it.consume() }
                                break
                            }
                        } while (event.changes.any { it.pressed })

                        val elapsed = (SystemClock.uptimeMillis() - startTime).coerceAtLeast(0L)
                        if (!moved && elapsed < 300L) {
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestClick()
                        }
                    } finally {
                        pressed = false
                        touchPos = null
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barWidth = 3.dp.toPx()
                val barTop = size.height * 0.14f
                val barBottom = size.height * 0.86f
                drawLine(
                    color = lightBarColor,
                    start = Offset(barWidth * 1.5f, barTop),
                    end = Offset(barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lightBarColor,
                    start = Offset(size.width - barWidth * 1.5f, barTop),
                    end = Offset(size.width - barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )

                val cols = 9
                val rows = 3
                val padX = size.width * 0.16f
                val padY = size.height * 0.24f
                val stepX = (size.width - padX * 2f) / (cols - 1)
                val stepY = (size.height - padY * 2f) / (rows - 1)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawCircle(
                            color = dotColor,
                            radius = 1.4.dp.toPx(),
                            center = Offset(padX + c * stepX, padY + r * stepY)
                        )
                    }
                }

                touchPos?.let { p ->
                    drawCircle(
                        color = lightBarColor.copy(alpha = 0.26f),
                        radius = 16.dp.toPx(),
                        center = p
                    )
                    drawCircle(
                        color = lightBarColor,
                        radius = 6.dp.toPx(),
                        center = p
                    )
                }
            }

            if (!pressed) {
                Text(
                    text = stringResource(R.string.gamepad_touchpad_label),
                    style = MonoTextStyle.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
                    color = labelTint,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}
