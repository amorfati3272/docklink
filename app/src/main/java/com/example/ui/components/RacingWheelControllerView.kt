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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.theme.MonoTextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// RACING WHEEL STAGE (16-bit Steering + Accelerator, Brake, Clutch + Paddles)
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
                            contentPadding = PaddingValues(0.dp),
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
                    fun angle(p: Offset) = atan2(p.y - size.height / 2f, p.x - size.width / 2f)
                    var previous = angle(down.position)
                    var degrees = 0f
                    try {
                        while (true) {
                            val point = awaitPointerEvent().changes.firstOrNull { it.id == down.id && it.pressed } ?: break
                            val next = angle(point.position)
                            val delta = (next - previous) * 180f / PI.toFloat()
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
