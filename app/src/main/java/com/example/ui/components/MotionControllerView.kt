package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.Pause
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// MOTION CONTROLLER STAGE (6 Independent 16-bit Sensor Axes + Action Buttons)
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
