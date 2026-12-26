package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// FLIGHT STICK STAGE (Pitch, Roll, Yaw, Throttle + 16 Cockpit Buttons)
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
