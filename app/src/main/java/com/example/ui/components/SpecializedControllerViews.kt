package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.HidControllerProfile
import com.example.ui.theme.MonoTextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// 1. RACING WHEEL STAGE (16-bit Steering + Accelerator, Brake, Clutch + Paddles)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun RacingWheelStage(
    isFullScreen: Boolean,
    hapticsEnabled: Boolean,
    showReadouts: Boolean,
    threePedalShifter: Boolean = true,
    onSendWheelReport: (
        buttonsMask: Int,
        hat: Int,
        steering: Int,
        accelerator: Int,
        brake: Int,
        clutch: Int,
        priority: Boolean
    ) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val latestSend by rememberUpdatedState(onSendWheelReport)
    val latestReset by rememberUpdatedState(onReset)

    var steeringNorm by remember { mutableFloatStateOf(0f) } // -1..1
    var gasNorm by remember { mutableFloatStateOf(0f) }      // 0..1
    var brakeNorm by remember { mutableFloatStateOf(0f) }    // 0..1
    var clutchNorm by remember { mutableFloatStateOf(0f) }   // 0..1
    var buttonsMask by remember { mutableIntStateOf(0) }
    var tiltSteerEnabled by remember { mutableStateOf(false) }
    var multiTurn by remember { mutableStateOf(false) }

    fun dispatch(priority: Boolean = false) {
        latestSend(
            buttonsMask,
            BluetoothHidController.GAMEPAD_HAT_CENTER,
            (steeringNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (gasNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            (brakeNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            (clutchNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            priority
        )
    }

    fun setBtn(bit: Int, pressed: Boolean) {
        val next = if (pressed) buttonsMask or bit else buttonsMask and bit.inv()
        if (next != buttonsMask) {
            buttonsMask = next
            dispatch(priority = true)
        }
    }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    // Optional Tilt-to-Steer via Accelerometer (display rotation compensated)
    DisposableEffect(tiltSteerEnabled, context) {
        if (!tiltSteerEnabled) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose {}
        val accel = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return@DisposableEffect onDispose {}
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val listener = object : SensorEventListener {
            var filtered = 0f
            override fun onSensorChanged(event: SensorEvent) {
                @Suppress("DEPRECATION")
                val rot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { context.display?.rotation }.getOrNull() ?: wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                } else {
                    wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
                val rawX = event.values[0]
                val rawY = event.values[1]
                // Lateral gravity component aligned with steering wheel tilt
                val lateralG = when (rot) {
                    Surface.ROTATION_90 -> rawY
                    Surface.ROTATION_270 -> -rawY
                    Surface.ROTATION_180 -> rawX
                    else -> -rawX
                }
                val target = (lateralG / 6.2f).coerceIn(-1f, 1f)
                val dead = if (abs(target) < 0.04f) 0f else target
                filtered += (dead - filtered) * 0.35f
                steeringNorm = filtered
                dispatch(priority = false)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sm.unregisterListener(listener)
            steeringNorm = 0f
            dispatch(priority = true)
        }
    }

    val wheelWidget: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpecHoldButton(
                    label = "SHIFT −",
                    pressed = (buttonsMask and (1 shl 0)) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 0, it) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wheel_shift_down")
                )
                Surface(
                    onClick = {
                        tiltSteerEnabled = !tiltSteerEnabled
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (tiltSteerEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (tiltSteerEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wheel_tilt_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = stringResource(R.string.gamepad_wheel_tilt_steer),
                            tint = if (tiltSteerEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.gamepad_wheel_tilt_steer),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                SpecHoldButton(
                    label = "SHIFT +",
                    pressed = (buttonsMask and (1 shl 1)) != 0,
                    accent = MaterialTheme.colorScheme.primary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 1, it) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wheel_shift_up")
                )
            }

            SteeringWheelDial(
                steeringNorm = steeringNorm,
                tiltActive = tiltSteerEnabled,
                multiTurn = multiTurn,
                onSteerChanged = { norm ->
                    if (!tiltSteerEnabled) {
                        steeringNorm = norm
                        dispatch(priority = norm == 0f)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("racing_steering_wheel")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecHoldButton(
                    label = "HBRAKE",
                    pressed = (buttonsMask and (1 shl 2)) != 0,
                    accent = MaterialTheme.colorScheme.error,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 2, it) },
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("wheel_handbrake")
                )
                SpecHoldButton(
                    label = "DRS",
                    pressed = (buttonsMask and (1 shl 3)) != 0,
                    accent = MaterialTheme.colorScheme.tertiary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 3, it) },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("wheel_drs")
                )
                SpecHoldButton(
                    label = "VIEW",
                    pressed = (buttonsMask and (1 shl 4)) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 4, it) },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("wheel_view")
                )
                TextButton(
                    onClick = { multiTurn = !multiTurn },
                    enabled = !tiltSteerEnabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wheel_900")
                ) {
                    Text(
                        text = stringResource(if (multiTurn) R.string.wheel_mode_900 else R.string.wheel_mode_slide),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                SpecHoldButton(
                    label = "MENU",
                    pressed = (buttonsMask and (1 shl 5)) != 0,
                    accent = MaterialTheme.colorScheme.primary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 5, it) },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("wheel_menu")
                )
            }
        }
    }

    val pedalsWidget: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (threePedalShifter) {
                    VerticalAnalogPedal(
                        label = "CLUTCH",
                        value = clutchNorm,
                        accent = MaterialTheme.colorScheme.tertiary,
                        hapticsEnabled = hapticsEnabled,
                        onValueChanged = { v ->
                            clutchNorm = v
                            dispatch(priority = v == 0f)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("wheel_pedal_clutch")
                    )
                }
                VerticalAnalogPedal(
                    label = "BRAKE",
                    value = brakeNorm,
                    accent = MaterialTheme.colorScheme.error,
                    hapticsEnabled = hapticsEnabled,
                    onValueChanged = { v ->
                        brakeNorm = v
                        dispatch(priority = v == 0f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("wheel_pedal_brake")
                )
                VerticalAnalogPedal(
                    label = "GAS",
                    value = gasNorm,
                    accent = MaterialTheme.colorScheme.primary,
                    hapticsEnabled = hapticsEnabled,
                    onValueChanged = { v ->
                        gasNorm = v
                        dispatch(priority = v == 0f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("wheel_pedal_gas")
                )
            }
            if (threePedalShifter) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("N", "1", "2", "3", "4", "5", "6", "R").forEachIndexed { i, gear ->
                        val mask = 127 shl 6
                        val bit = if (i == 0) 0 else 1 shl (5 + i)
                        val isSelected = (buttonsMask and mask) == bit
                        TextButton(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wheel_gear_${gear.lowercase()}"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            onClick = {
                                buttonsMask = (buttonsMask and mask.inv()) or bit
                                dispatch(priority = true)
                            }
                        ) {
                            Text(if (isSelected) "[$gear]" else gear)
                        }
                    }
                }
            }
            if (showReadouts) {
                val deg = (steeringNorm * 450f).roundToInt()
                Text(
                    text = if (threePedalShifter) {
                        "STR ${if (deg >= 0) "+" else ""}${deg}°  •  GAS ${(gasNorm * 100).roundToInt()}%  BRK ${(brakeNorm * 100).roundToInt()}%  CLT ${(clutchNorm * 100).roundToInt()}%"
                    } else {
                        "STR ${if (deg >= 0) "+" else ""}${deg}°  •  GAS ${(gasNorm * 100).roundToInt()}%  BRK ${(brakeNorm * 100).roundToInt()}%"
                    },
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (isFullScreen) {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            wheelWidget(Modifier.weight(1.15f).fillMaxHeight())
            pedalsWidget(Modifier.weight(0.95f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            wheelWidget(Modifier.fillMaxWidth().weight(1.15f))
            pedalsWidget(Modifier.fillMaxWidth().weight(0.95f))
        }
    }
}

@Composable
private fun SteeringWheelDial(
    steeringNorm: Float,
    tiltActive: Boolean,
    multiTurn: Boolean,
    onSteerChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnSteer by rememberUpdatedState(onSteerChanged)
    val ringColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val accent = MaterialTheme.colorScheme.primary
    val markerColor = MaterialTheme.colorScheme.error
    val spokeColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.pointerInput(tiltActive, multiTurn) {
            if (tiltActive) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (multiTurn) {
                    fun angle(p: Offset) = kotlin.math.atan2(p.y - size.height / 2f, p.x - size.width / 2f)
                    var previous = angle(down.position)
                    var degrees = 0f
                    try {
                        while (true) {
                            val point = awaitPointerEvent().changes.firstOrNull { it.id == down.id && it.pressed } ?: break
                            val next = angle(point.position)
                            val delta = (next - previous) * 180f / kotlin.math.PI.toFloat()
                            degrees = (degrees + (delta + 540f) % 360f - 180f).coerceIn(-450f, 450f)
                            latestOnSteer(degrees / 450f)
                            previous = next
                            point.consume()
                        }
                    } finally {
                        latestOnSteer(0f)
                    }
                    return@awaitEachGesture
                }
                val startX = down.position.x
                val halfSpan = (size.width * 0.42f).coerceAtLeast(80f)
                var currentNorm = ((down.position.x - size.width / 2f) / halfSpan).coerceIn(-1f, 1f)
                // If user grabs near center, steer smoothly from grab delta; near rim, map smoothly
                val nearCenter = abs(down.position.x - size.width / 2f) < size.width * 0.2f
                if (!nearCenter) {
                    latestOnSteer(currentNorm)
                }
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    currentNorm = if (nearCenter) {
                        ((change.position.x - startX) / halfSpan).coerceIn(-1f, 1f)
                    } else {
                        ((change.position.x - size.width / 2f) / halfSpan).coerceIn(-1f, 1f)
                    }
                    latestOnSteer(currentNorm)
                }
                latestOnSteer(0f)
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (minOf(size.width, size.height) * 0.44f).coerceAtLeast(36.dp.toPx())
            val center = Offset(size.width / 2f, size.height / 2f)
            val rimStroke = (radius * 0.19f).coerceIn(10.dp.toPx(), 20.dp.toPx())

            // Outer steering track arc
            drawCircle(
                color = spokeColor.copy(alpha = 0.45f),
                radius = radius + rimStroke * 0.7f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating wheel body (-135..+135 visual degrees in Slide mode, true -450..+450 in 900° mode)
            rotate(degrees = steeringNorm * (if (multiTurn) 450f else 135f), pivot = center) {
                // Spokes (T-shape racing wheel)
                drawLine(
                    color = spokeColor,
                    start = Offset(center.x - radius * 0.85f, center.y),
                    end = Offset(center.x + radius * 0.85f, center.y),
                    strokeWidth = rimStroke * 0.65f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = spokeColor,
                    start = center,
                    end = Offset(center.x, center.y + radius * 0.85f),
                    strokeWidth = rimStroke * 0.65f,
                    cap = StrokeCap.Round
                )
                // Main wheel rim
                drawCircle(
                    color = ringColor,
                    radius = radius,
                    center = center,
                    style = Stroke(width = rimStroke)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.7f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                // Red top-dead-center stripe
                drawLine(
                    color = markerColor,
                    start = Offset(center.x, center.y - radius - rimStroke * 0.45f),
                    end = Offset(center.x, center.y - radius + rimStroke * 0.45f),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Hub
                drawCircle(
                    color = accent.copy(alpha = 0.25f),
                    radius = radius * 0.26f,
                    center = center
                )
                drawCircle(
                    color = accent,
                    radius = radius * 0.26f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Text(
            text = "${(steeringNorm * 450f).roundToInt()}°",
            style = MonoTextStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VerticalAnalogPedal(
    label: String,
    value: Float,
    accent: Color,
    hapticsEnabled: Boolean,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnValue by rememberUpdatedState(onValueChanged)
    val trackColor = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val borderColor = if (value > 0.03f) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = trackColor,
        border = BorderStroke(if (value > 0.03f) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                }
                fun frac(y: Float): Float {
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    return (1f - (y / h)).coerceIn(0f, 1f)
                }
                latestOnValue(frac(down.position.y))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    latestOnValue(frac(change.position.y))
                }
                latestOnValue(0f)
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillH = size.height * value.coerceIn(0f, 1f)
                if (fillH > 0f) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.36f),
                        topLeft = Offset(0f, size.height - fillH),
                        size = Size(size.width, fillH),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                }
                // Tread lines
                val steps = 5
                for (i in 1 until steps) {
                    val y = size.height * (i.toFloat() / steps)
                    drawLine(
                        color = borderColor.copy(alpha = 0.35f),
                        start = Offset(size.width * 0.2f, y),
                        end = Offset(size.width * 0.8f, y),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${(value * 100f).roundToInt()}%",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (value > 0.05f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. FLIGHT STICK STAGE (Pitch, Roll, Yaw, Throttle + 16 Cockpit Buttons)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FlightStickStage(
    isFullScreen: Boolean,
    hapticsEnabled: Boolean,
    showReadouts: Boolean,
    hotasMode: Boolean = true,
    onSendFlightReport: (
        buttonsMask: Int,
        hat: Int,
        roll: Int,
        pitch: Int,
        yaw: Int,
        throttle: Int,
        priority: Boolean
    ) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestSend by rememberUpdatedState(onSendFlightReport)
    val latestReset by rememberUpdatedState(onReset)

    var precision by remember { mutableStateOf(false) }
    var rollNorm by remember { mutableFloatStateOf(0f) }      // -1..1
    var pitchNorm by remember { mutableFloatStateOf(0f) }     // -1..1
    var yawNorm by remember { mutableFloatStateOf(0f) }       // -1..1
    var throttleNorm by remember { mutableFloatStateOf(0f) }  // 0..1 (sticky!)
    var buttonsMask by remember { mutableIntStateOf(0) }

    fun dispatch(priority: Boolean = false) {
        val axisScale = if (precision) 16383f else 32767f
        latestSend(
            buttonsMask,
            BluetoothHidController.GAMEPAD_HAT_CENTER,
            (rollNorm.coerceIn(-1f, 1f) * axisScale).roundToInt(),
            (pitchNorm.coerceIn(-1f, 1f) * axisScale).roundToInt(),
            (yawNorm.coerceIn(-1f, 1f) * axisScale).roundToInt(),
            (throttleNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            priority
        )
    }

    fun setBtn(bit: Int, pressed: Boolean) {
        val next = if (pressed) buttonsMask or bit else buttonsMask and bit.inv()
        if (next != buttonsMask) {
            buttonsMask = next
            dispatch(priority = true)
        }
    }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    val throttleAndButtons: @Composable (Modifier) -> Unit = { mod ->
        Row(
            modifier = mod,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hotasMode) {
                // Sticky Vertical Throttle Quadrant (stays where dragged)
                StickyThrottleFader(
                    value = throttleNorm,
                    accent = MaterialTheme.colorScheme.tertiary,
                    hapticsEnabled = hapticsEnabled,
                    onValueChanged = { v ->
                        throttleNorm = v
                        dispatch(priority = false)
                    },
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .testTag("flight_throttle_fader")
                )
            }
            // Cockpit Switches Grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpecHoldButton(
                        label = "FIRE",
                        pressed = (buttonsMask and (1 shl 0)) != 0,
                        accent = MaterialTheme.colorScheme.error,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 0, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .testTag("flight_btn_fire")
                    )
                    SpecHoldButton(
                        label = "WPN",
                        pressed = (buttonsMask and (1 shl 1)) != 0,
                        accent = MaterialTheme.colorScheme.tertiary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 1, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .testTag("flight_btn_wpn")
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpecHoldButton(
                        label = "FLAPS",
                        pressed = (buttonsMask and (1 shl 2)) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 2, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                    )
                    SpecHoldButton(
                        label = "GEAR",
                        pressed = (buttonsMask and (1 shl 3)) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 3, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpecHoldButton(
                        label = "BRK",
                        pressed = (buttonsMask and (1 shl 4)) != 0,
                        accent = MaterialTheme.colorScheme.secondary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 4, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                    )
                    SpecHoldButton(
                        label = "CM",
                        pressed = (buttonsMask and (1 shl 5)) != 0,
                        accent = MaterialTheme.colorScheme.secondary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { setBtn(1 shl 5, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                    )
                }
            }
        }
    }

    val stickAndYaw: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FlightYokePad(
                rollNorm = rollNorm,
                pitchNorm = pitchNorm,
                accent = MaterialTheme.colorScheme.primary,
                onAxesChanged = { r, p ->
                    rollNorm = r
                    pitchNorm = p
                    dispatch(priority = r == 0f && p == 0f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("flight_pitch_roll_pad")
            )
            CenterReturnSlider(
                label = stringResource(R.string.gamepad_flight_yaw),
                value = yawNorm,
                accent = MaterialTheme.colorScheme.secondary,
                onValueChanged = { y ->
                    yawNorm = y
                    dispatch(priority = y == 0f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("flight_yaw_slider")
            )
            TextButton(
                onClick = {
                    precision = !precision
                    dispatch(priority = true)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("flight_precision_toggle_btn")
            ) {
                Text(if (precision) "Precision 50%" else "Full range")
            }
            if (showReadouts) {
                Text(
                    text = "R ${(rollNorm * 100).roundToInt()}  P ${(pitchNorm * 100).roundToInt()}  Y ${(yawNorm * 100).roundToInt()}  THR ${(throttleNorm * 100).roundToInt()}%",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (isFullScreen) {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            throttleAndButtons(Modifier.weight(0.95f).fillMaxHeight())
            stickAndYaw(Modifier.weight(1.15f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            stickAndYaw(Modifier.fillMaxWidth().weight(1.25f))
            throttleAndButtons(Modifier.fillMaxWidth().weight(0.85f))
        }
    }
}

@Composable
private fun StickyThrottleFader(
    value: Float,
    accent: Color,
    hapticsEnabled: Boolean,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnValue by rememberUpdatedState(onValueChanged)
    val trackBg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outline = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = trackBg,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                }
                fun frac(y: Float): Float {
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    return (1f - (y / h)).coerceIn(0f, 1f)
                }
                latestOnValue(frac(down.position.y))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    latestOnValue(frac(change.position.y))
                }
                // Intentionally sticky: throttle stays where pilot sets it!
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillH = size.height * value.coerceIn(0f, 1f)
                drawRoundRect(
                    color = accent.copy(alpha = 0.34f),
                    topLeft = Offset(0f, size.height - fillH),
                    size = Size(size.width, fillH),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                // 50% cruise & 85% MIL/AB detent markers
                listOf(0.15f, 0.5f, 0.85f).forEach { mark ->
                    val y = size.height * mark
                    drawLine(
                        color = outline,
                        start = Offset(8.dp.toPx(), y),
                        end = Offset(size.width - 8.dp.toPx(), y),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                // Handle bar
                val handleY = (size.height - fillH).coerceIn(10.dp.toPx(), size.height - 10.dp.toPx())
                drawLine(
                    color = accent,
                    start = Offset(6.dp.toPx(), handleY),
                    end = Offset(size.width - 6.dp.toPx(), handleY),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${(value * 100f).roundToInt()}%",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = stringResource(R.string.gamepad_flight_throttle),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun FlightYokePad(
    rollNorm: Float,
    pitchNorm: Float,
    accent: Color,
    onAxesChanged: (roll: Float, pitch: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnAxes by rememberUpdatedState(onAxesChanged)
    val bg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val gridColor = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.6f)),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = (size.width * 0.44f).coerceAtLeast(1f)
                val ry = (size.height * 0.44f).coerceAtLeast(1f)
                fun emit(pos: Offset) {
                    val r = ((pos.x - cx) / rx).coerceIn(-1f, 1f)
                    val p = ((pos.y - cy) / ry).coerceIn(-1f, 1f)
                    latestOnAxes(r, p)
                }
                emit(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    emit(change.position)
                }
                latestOnAxes(0f, 0f)
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            // HUD Crosshair
            drawLine(gridColor, Offset(cx, 12.dp.toPx()), Offset(cx, size.height - 12.dp.toPx()), 1.dp.toPx())
            drawLine(gridColor, Offset(12.dp.toPx(), cy), Offset(size.width - 12.dp.toPx(), cy), 1.dp.toPx())
            val ringR = minOf(size.width, size.height) * 0.36f
            drawCircle(gridColor.copy(alpha = 0.6f), radius = ringR, center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))

            val knobX = cx + rollNorm * (size.width * 0.42f)
            val knobY = cy + pitchNorm * (size.height * 0.42f)
            drawLine(accent.copy(alpha = 0.55f), Offset(cx, cy), Offset(knobX, knobY), 3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(accent.copy(alpha = 0.25f), radius = 26.dp.toPx(), center = Offset(knobX, knobY))
            drawCircle(accent, radius = 14.dp.toPx(), center = Offset(knobX, knobY))
        }
    }
}

@Composable
private fun CenterReturnSlider(
    label: String,
    value: Float,
    accent: Color,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValue by rememberUpdatedState(onValueChanged)
    val bg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outline = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, if (abs(value) > 0.04f) accent else outline),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                fun toNorm(x: Float): Float {
                    val half = (size.width / 2f).coerceAtLeast(1f)
                    return ((x - half) / half).coerceIn(-1f, 1f)
                }
                latestOnValue(toNorm(down.position.x))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    latestOnValue(toNorm(change.position.x))
                }
                latestOnValue(0f)
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                drawLine(outline, Offset(cx, 6.dp.toPx()), Offset(cx, size.height - 6.dp.toPx()), 1.5.dp.toPx())
                val barW = value * (size.width / 2f)
                if (abs(barW) > 1f) {
                    val left = if (barW >= 0f) cx else cx + barW
                    drawRoundRect(
                        color = accent.copy(alpha = 0.35f),
                        topLeft = Offset(left, 4.dp.toPx()),
                        size = Size(abs(barW), size.height - 8.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
                val thumbX = (cx + barW).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx())
                drawLine(accent, Offset(thumbX, 6.dp.toPx()), Offset(thumbX, size.height - 6.dp.toPx()), 4.dp.toPx(), cap = StrokeCap.Round)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. MOTION CONTROLLER STAGE (6 Independent 16-bit Sensor Axes + Action Buttons)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MotionControllerStage(
    isFullScreen: Boolean,
    hapticsEnabled: Boolean,
    sensitivity: Float,
    onSendMotionReport: (
        buttonsMask: Int,
        hat: Int,
        accelX: Int,
        accelY: Int,
        accelZ: Int,
        gyroPitch: Int,
        gyroYaw: Int,
        gyroRoll: Int,
        priority: Boolean
    ) -> Unit,
    onReset: () -> Unit,
    dsuServerRunning: Boolean = false,
    dsuPort: Int = 26760,
    onOpenTuneForUdp: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val latestSend by rememberUpdatedState(onSendMotionReport)
    val latestReset by rememberUpdatedState(onReset)
    val latestSens by rememberUpdatedState(sensitivity)

    var streaming by remember { mutableStateOf(true) }
    var buttonsMask by remember { mutableIntStateOf(0) }
    var axNorm by remember { mutableFloatStateOf(0f) }
    var ayNorm by remember { mutableFloatStateOf(0f) }
    var azNorm by remember { mutableFloatStateOf(0f) }
    var gxNorm by remember { mutableFloatStateOf(0f) }
    var gyNorm by remember { mutableFloatStateOf(0f) }
    var gzNorm by remember { mutableFloatStateOf(0f) }

    var refAx by remember { mutableFloatStateOf(0f) }
    var refAy by remember { mutableFloatStateOf(0f) }
    var refAz by remember { mutableFloatStateOf(0f) }
    var rawAx by remember { mutableFloatStateOf(0f) }
    var rawAy by remember { mutableFloatStateOf(0f) }
    var rawAz by remember { mutableFloatStateOf(0f) }

    fun dispatch(priority: Boolean = false) {
        latestSend(
            buttonsMask,
            BluetoothHidController.GAMEPAD_HAT_CENTER,
            (axNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (ayNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (azNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (gxNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (gyNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            (gzNorm.coerceIn(-1f, 1f) * 32767f).roundToInt(),
            priority
        )
    }

    fun setBtn(bit: Int, pressed: Boolean) {
        val next = if (pressed) buttonsMask or bit else buttonsMask and bit.inv()
        if (next != buttonsMask) {
            buttonsMask = next
            dispatch(priority = true)
        }
    }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    DisposableEffect(streaming, context) {
        if (!streaming) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose {}
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        rawAx = event.values[0]
                        rawAy = event.values[1]
                        rawAz = event.values[2]
                        val scale = 9.81f / latestSens.coerceIn(0.5f, 3.5f)
                        axNorm = ((rawAx - refAx) / scale).coerceIn(-1f, 1f)
                        ayNorm = ((rawAy - refAy) / scale).coerceIn(-1f, 1f)
                        azNorm = ((rawAz - refAz) / scale).coerceIn(-1f, 1f)
                        dispatch(priority = false)
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        val gyroMaxRad = 5.5f / latestSens.coerceIn(0.5f, 3.5f)
                        gxNorm = (event.values[0] / gyroMaxRad).coerceIn(-1f, 1f)
                        gyNorm = (event.values[1] / gyroMaxRad).coerceIn(-1f, 1f)
                        gzNorm = (event.values[2] / gyroMaxRad).coerceIn(-1f, 1f)
                        dispatch(priority = false)
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        gyro?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(listener) }
    }

    val axesPanel: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GyroActiveStatusBanner(
                targetLabel = "6-Axis IMU",
                dsuRunning = dsuServerRunning,
                dsuPort = dsuPort,
                onTapAction = { onOpenTuneForUdp?.invoke() },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = {
                        streaming = !streaming
                        if (!streaming) {
                            axNorm = 0f; ayNorm = 0f; azNorm = 0f
                            gxNorm = 0f; gyNorm = 0f; gzNorm = 0f
                            dispatch(priority = true)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (streaming) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (streaming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("motion_toggle_stream")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (streaming) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(if (streaming) R.string.gamepad_motion_streaming else R.string.gamepad_motion_paused),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = {
                        refAx = rawAx
                        refAy = rawAy
                        refAz = rawAz
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("motion_zero_axes")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.gamepad_motion_recenter),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                SensorAxisBar("ACC X", axNorm, MaterialTheme.colorScheme.primary)
                SensorAxisBar("ACC Y", ayNorm, MaterialTheme.colorScheme.primary)
                SensorAxisBar("ACC Z", azNorm, MaterialTheme.colorScheme.primary)
                SensorAxisBar("GYR X", gxNorm, MaterialTheme.colorScheme.tertiary)
                SensorAxisBar("GYR Y", gyNorm, MaterialTheme.colorScheme.tertiary)
                SensorAxisBar("GYR Z", gzNorm, MaterialTheme.colorScheme.tertiary)
            }
        }
    }

    val actionsPanel: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecHoldButton(
                    label = "TRIGGER L",
                    pressed = (buttonsMask and (1 shl 6)) != 0,
                    accent = MaterialTheme.colorScheme.primary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 6, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
                SpecHoldButton(
                    label = "TRIGGER R",
                    pressed = (buttonsMask and (1 shl 7)) != 0,
                    accent = MaterialTheme.colorScheme.tertiary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 7, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecHoldButton(
                    label = "A / GRIP",
                    pressed = (buttonsMask and (1 shl 0)) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 0, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
                SpecHoldButton(
                    label = "B / BACK",
                    pressed = (buttonsMask and (1 shl 1)) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 1, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.85f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecHoldButton(
                    label = "X",
                    pressed = (buttonsMask and (1 shl 2)) != 0,
                    accent = MaterialTheme.colorScheme.primary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 2, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
                SpecHoldButton(
                    label = "Y",
                    pressed = (buttonsMask and (1 shl 3)) != 0,
                    accent = MaterialTheme.colorScheme.tertiary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 3, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
                SpecHoldButton(
                    label = "MENU",
                    pressed = (buttonsMask and (1 shl 9)) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { setBtn(1 shl 9, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                )
            }
        }
    }

    if (isFullScreen) {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            axesPanel(Modifier.weight(1.1f).fillMaxHeight())
            actionsPanel(Modifier.weight(0.95f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            axesPanel(Modifier.fillMaxWidth().weight(1.15f))
            actionsPanel(Modifier.fillMaxWidth().weight(0.95f))
        }
    }
}

@Composable
private fun SensorAxisBar(
    label: String,
    value: Float,
    accent: Color
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MonoTextStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(track)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val w = value.coerceIn(-1f, 1f) * cx
                if (abs(w) > 1f) {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(if (w >= 0f) cx else cx + w, 0f),
                        size = Size(abs(w), size.height),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                }
                drawLine(Color.White.copy(alpha = 0.35f), Offset(cx, 0f), Offset(cx, size.height), 1.5.dp.toPx())
            }
        }
        Text(
            text = "${(value * 100f).roundToInt()}%",
            style = MonoTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(42.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. BUTTON BOX STAGE (32–128 Customizable Buttons with Banks, Latch & Rename)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ButtonBoxStage(
    totalButtons: Int,
    customLabels: Map<Int, String>,
    hapticsEnabled: Boolean,
    onRenameButton: (buttonIndex: Int, newLabel: String) -> Unit,
    onSendButtonBoxReport: (Set<Int>) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestSend by rememberUpdatedState(onSendButtonBoxReport)
    val latestReset by rememberUpdatedState(onReset)

    val safeTotal = HidControllerProfile.sanitizeButtonBoxCount(totalButtons)
    val bankCount = (safeTotal / 16).coerceAtLeast(2)
    var activeBank by remember(safeTotal) { mutableIntStateOf(0) }
    if (activeBank >= bankCount) activeBank = 0

    var noteLabels by remember { mutableStateOf(false) }
    var latchMode by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var pressedSet by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var editingButtonIndex by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    fun updatePressed(next: Set<Int>) {
        if (next != pressedSet) {
            pressedSet = next
            latestSend(next)
        }
    }

    editingButtonIndex?.let { btnIdx ->
        var draft by remember(btnIdx) { mutableStateOf(customLabels[btnIdx] ?: "") }
        AlertDialog(
            onDismissRequest = { editingButtonIndex = null },
            title = { Text(stringResource(R.string.gamepad_button_box_rename_title, btnIdx)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(12) },
                    label = { Text(stringResource(R.string.gamepad_button_box_rename_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_box_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameButton(btnIdx, draft)
                        editingButtonIndex = null
                    },
                    modifier = Modifier.testTag("button_box_rename_save")
                ) {
                    Text(stringResource(R.string.shortcut_save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingButtonIndex = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Controls strip: Latch / Edit / Release All + Bank Switcher (fitted rows, no sliding)
        TextButton(
            onClick = { noteLabels = !noteLabels },
            modifier = Modifier.testTag("pad_labels")
        ) {
            Text(stringResource(if (noteLabels) R.string.button_box_note_labels else R.string.button_box_button_labels))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { latchMode = !latchMode },
                shape = RoundedCornerShape(10.dp),
                color = if (latchMode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, if (latchMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_latch_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_latch_mode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = { editMode = !editMode },
                shape = RoundedCornerShape(10.dp),
                color = if (editMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_edit_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_edit_mode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = { updatePressed(emptySet()) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_release_all")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val columns = if (maxWidth >= 720.dp) 8 else 4
            val banks = (0 until bankCount).toList()
            val bankRows = if (banks.size <= columns) listOf(banks) else banks.chunked(4)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Bank selector strip (up to 8 banks for 128 buttons — split cleanly into 1 or 2 fitted rows)
                bankRows.forEach { rowBanks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowBanks.forEach { bankIdx ->
                            val selected = activeBank == bankIdx
                            val startNum = bankIdx * 16 + 1
                            val endNum = startNum + 15
                            Surface(
                                onClick = { activeBank = bankIdx },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("button_box_bank_${bankIdx + 1}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = "$startNum–$endNum",
                                        style = MonoTextStyle,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Tactile Button Grid (16 buttons per bank: 4×4 compact or 2×8 on >= 720.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in 0 until (16 / columns)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until columns) {
                                val btnIdx = activeBank * 16 + row * columns + col + 1
                                val isActive = btnIdx in pressedSet
                                val note = btnIdx - 1
                                val label = customLabels[btnIdx] ?: if (noteLabels) {
                            NOTE_NAMES[note % 12] + (note / 12 - 1)
                        } else {
                            "B$btnIdx"
                        }
                        val accent = when (col) {
                            0 -> MaterialTheme.colorScheme.primary
                            1 -> MaterialTheme.colorScheme.secondary
                            2 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        if (editMode || latchMode) {
                            Surface(
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = latchMode)
                                    }
                                    if (editMode) {
                                        editingButtonIndex = btnIdx
                                    } else {
                                        val next = if (isActive) pressedSet - btnIdx else pressedSet + btnIdx
                                        updatePressed(next)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) accent.copy(alpha = surfaceActiveFillAlpha(0.28f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                border = BorderStroke(
                                    if (isActive || editMode) 1.5.dp else 1.dp,
                                    if (isActive) accent else if (editMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .testTag("button_box_btn_$btnIdx")
                            ) {
                                ButtonBoxCellContent(btnIdx = btnIdx, label = label, active = isActive, accent = accent, editMode = editMode)
                            }
                        } else {
                            // Momentary holdable pushbutton
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) accent.copy(alpha = surfaceActiveFillAlpha(0.28f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                border = BorderStroke(
                                    if (isActive) 1.5.dp else 1.dp,
                                    if (isActive) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .testTag("button_box_btn_$btnIdx")
                                    .pointerInput(btnIdx) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                            }
                                            updatePressed(pressedSet + btnIdx)
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!ch.pressed) {
                                                    ch.consume()
                                                    break
                                                }
                                                ch.consume()
                                            }
                                            updatePressed(pressedSet - btnIdx)
                                        }
                                    }
                            ) {
                                ButtonBoxCellContent(btnIdx = btnIdx, label = label, active = isActive, accent = accent, editMode = false)
                            }
                        }
                    }
                }
            }
        }
            }
        }
    }
}

@Composable
private fun ButtonBoxCellContent(
    btnIdx: Int,
    label: String,
    active: Boolean,
    accent: Color,
    editMode: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$btnIdx",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else MaterialTheme.colorScheme.outlineVariant)
            )
        }
        Text(
            text = if (editMode) "✎ $label" else label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (active) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 5. ADVANCED GAMEPAD EXTRA AXES & BUTTONS STRIP (16-bit Slider + Dial + M1-M4)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AdvancedGamepadExtrasStrip(
    hapticsEnabled: Boolean,
    resetNonce: Int = 0,
    onUpdateAdvancedExtras: (extraButtons8: Int, slider16: Int, dial16: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestUpdate by rememberUpdatedState(onUpdateAdvancedExtras)
    var sliderNorm by remember { mutableFloatStateOf(0f) }
    var dialNorm by remember { mutableFloatStateOf(0f) }
    var extraMask by remember { mutableIntStateOf(0) }

    fun emit() {
        latestUpdate(
            extraMask,
            (sliderNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            (dialNorm.coerceIn(0f, 1f) * 65535f).roundToInt()
        )
    }

    LaunchedEffect(resetNonce) {
        if (resetNonce > 0) {
            sliderNorm = 0f
            dialNorm = 0f
            extraMask = 0
            latestUpdate(0, 0, 0)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            latestUpdate(0, 0, 0)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalAnalogAxisBar(
            label = stringResource(R.string.gamepad_adv_slider),
            value = sliderNorm,
            accent = MaterialTheme.colorScheme.primary,
            onValueChanged = { v ->
                sliderNorm = v
                emit()
            },
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp)
                .testTag("adv_gamepad_slider")
        )
        HorizontalAnalogAxisBar(
            label = stringResource(R.string.gamepad_adv_dial),
            value = dialNorm,
            accent = MaterialTheme.colorScheme.tertiary,
            onValueChanged = { v ->
                dialNorm = v
                emit()
            },
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp)
                .testTag("adv_gamepad_dial")
        )
        listOf("M1" to 0, "M2" to 1, "M3" to 2, "M4" to 3).forEach { (lbl, bitIdx) ->
            val bit = 1 shl bitIdx
            SpecHoldButton(
                label = lbl,
                pressed = (extraMask and bit) != 0,
                accent = MaterialTheme.colorScheme.secondary,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { p ->
                    val next = if (p) extraMask or bit else extraMask and bit.inv()
                    if (next != extraMask) {
                        extraMask = next
                        emit()
                    }
                },
                modifier = Modifier
                    .weight(0.55f)
                    .height(48.dp)
                    .testTag("adv_gamepad_btn_${lbl.lowercase()}")
            )
        }
    }
}

@Composable
private fun HorizontalAnalogAxisBar(
    label: String,
    value: Float,
    accent: Color,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValue by rememberUpdatedState(onValueChanged)
    val bg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outline = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, if (value > 0.02f) accent else outline),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                fun frac(x: Float): Float = (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                latestOnValue(frac(down.position.x))
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        break
                    }
                    ch.consume()
                    latestOnValue(frac(ch.position.x))
                }
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width * value.coerceIn(0f, 1f)
                if (w > 0f) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.32f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }
            }
            Text(
                text = "$label ${(value * 100f).roundToInt()}%",
                style = MonoTextStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpecHoldButton(
    label: String,
    pressed: Boolean,
    accent: Color,
    hapticsEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnPress by rememberUpdatedState(onPressChanged)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (pressed) accent.copy(alpha = surfaceActiveFillAlpha(0.30f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(if (pressed) 1.5.dp else 1.dp, if (pressed) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                }
                latestOnPress(true)
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        break
                    }
                    ch.consume()
                }
                latestOnPress(false)
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (pressed) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
