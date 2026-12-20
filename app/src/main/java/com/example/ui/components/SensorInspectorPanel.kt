package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.wear.HardwareSensorInfo
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.SensorTelemetrySample
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import java.util.Locale

/**
 * Multi-channel real-time Canvas oscilloscope plotting:
 * - Linear Acceleration magnitude |a| (Cyan)
 * - Gyroscope angular speed |ω| (Amber)
 * - Dashed Pinch Impulse Threshold line (Emerald)
 * - Vertical event markers when CLICK / HOLD_ON / HOLD_OFF triggers
 */
@Composable
fun SensorOscilloscope(
    samples: List<SensorTelemetrySample>,
    thresholdMs2: Float,
    maxScale: Float = 8f,
    height: Dp = 150.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF070B12),
        border = BorderStroke(1.dp, Color(0xFF23324B)),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Background horizontal scale grid (25%, 50%, 75%)
            val gridColor = Color(0xFF1A2538)
            for (i in 1..3) {
                val y = h * (i / 4f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            // Threshold dashed line (Emerald)
            val threshRatio = (thresholdMs2 / maxScale).coerceIn(0f, 1f)
            val threshY = h * (1f - threshRatio)
            drawLine(
                color = MeshEmerald.copy(alpha = 0.85f),
                start = Offset(0f, threshY),
                end = Offset(w, threshY),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            if (samples.size < 2) return@Canvas

            val accelPath = Path()
            val gyroPath = Path()
            val count = samples.size
            val dx = w / (count - 1).coerceAtLeast(1)

            samples.forEachIndexed { idx, s ->
                val x = idx * dx
                val aY = h * (1f - (s.linMag / maxScale).coerceIn(0f, 1f))
                val gY = h * (1f - (s.gyroMag / maxScale).coerceIn(0f, 1f))

                if (idx == 0) {
                    accelPath.moveTo(x, aY)
                    gyroPath.moveTo(x, gY)
                } else {
                    accelPath.lineTo(x, aY)
                    gyroPath.lineTo(x, gY)
                }

                // Draw vertical trigger marker on gesture events
                if (s.eventMarker != null) {
                    val markerColor = when (s.eventMarker) {
                        "HOLD_ON" -> MeshEmerald
                        "HOLD_OFF" -> AlertCoral
                        else -> SignalCyan
                    }
                    drawLine(
                        color = markerColor.copy(alpha = 0.9f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Gyro trace behind Linear Accel trace
            drawPath(
                path = gyroPath,
                color = TelemetryAmber.copy(alpha = 0.8f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = accelPath,
                color = SignalCyan,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Full Phone / Tablet Sensor Lab panel for inspecting live Linear Accel, Gyro, Gravity waveforms,
 * tuning Pinch & Hold thresholds, testing Air Mouse live, and exporting CSV snapshots.
 */
@Composable
fun SensorLabPanel(
    samples: List<SensorTelemetrySample>,
    latest: SensorTelemetrySample,
    peakAccel: Float,
    isFrozen: Boolean,
    airMouseEnabled: Boolean,
    pinchMode: PinchGestureMode,
    thresholdMs2: Float,
    maxGyroGate: Float,
    isLeftHeld: Boolean,
    eventCount: Int,
    hardwareSensors: List<HardwareSensorInfo>,
    onToggleFreeze: () -> Unit,
    onResetPeak: () -> Unit,
    onToggleAirMouse: () -> Unit,
    onSelectPinchMode: (PinchGestureMode) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onGyroGateChange: (Float) -> Unit,
    onForceReleaseHold: () -> Unit
) {
    val context = LocalContext.current
    var copiedNotice by remember { mutableStateOf(false) }
    var showHardwareList by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Live Oscilloscope Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(
                1.dp,
                if (isLeftHeld) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Live IMU Oscilloscope",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Primary: |a| Linear Accel • Tertiary: |ω| Gyro • Dashed: Threshold",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (isLeftHeld) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isLeftHeld) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = if (isLeftHeld) "HELD" else "EVT: $eventCount",
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            color = if (isLeftHeld) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                SensorOscilloscope(
                    samples = samples,
                    thresholdMs2 = thresholdMs2,
                    maxScale = 8f,
                    height = 156.dp,
                    modifier = Modifier.testTag("sensor_lab_oscilloscope")
                )

                // Live Numeric Axis Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorMetricBox(
                        title = "LINEAR ACCEL (m/s²)",
                        primary = String.format(Locale.US, "|a| %.2f  Peak %.2f", latest.linMag, peakAccel),
                        axes = String.format(
                            Locale.US,
                            "X %+.2f  Y %+.2f  Z %+.2f",
                            latest.linAx,
                            latest.linAy,
                            latest.linAz
                        ),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SensorMetricBox(
                        title = "GYROSCOPE (rad/s)",
                        primary = String.format(Locale.US, "|ω| %.2f  Gate %.1f", latest.gyroMag, maxGyroGate),
                        axes = String.format(
                            Locale.US,
                            "X %+.2f  Y %+.2f  Z %+.2f",
                            latest.gyroX,
                            latest.gyroY,
                            latest.gyroZ
                        ),
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                SensorMetricBox(
                    title = "GRAVITY / WRIST TILT (m/s²)",
                    primary = String.format(
                        Locale.US,
                        "gX %+.2f   gY %+.2f   gZ %+.2f",
                        latest.gravX,
                        latest.gravY,
                        latest.gravZ
                    ),
                    axes = "Use gravity tilt + linear spikes to design custom pinch-and-hold gestures",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.fillMaxWidth()
                )

                // Freeze / Reset Peak / Copy CSV actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleFreeze,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sensor_lab_freeze_btn")
                    ) {
                        Icon(
                            imageVector = if (isFrozen) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFrozen) "Resume" else "Freeze")
                    }
                    OutlinedButton(
                        onClick = onResetPeak,
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("sensor_lab_reset_peak_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Peak")
                    }
                    Button(
                        onClick = {
                            val csv = buildSensorCsv(samples)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("DockLink Sensor CSV", csv))
                            copiedNotice = true
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("sensor_lab_copy_csv_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (copiedNotice) "Copied!" else "Copy CSV")
                    }
                }
            }
        }

        // 2. Pinch & Hold Mode + Live Threshold Tuners
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pinch & Hold Calibration",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = airMouseEnabled,
                        onClick = onToggleAirMouse,
                        label = { Text(if (airMouseEnabled) "Gyro Aim: ON" else "Gyro Aim") },
                        leadingIcon = {
                            Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sensor_lab_gyro_aim_chip")
                    )
                }

                // Pinch Gesture Mode chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PinchGestureMode.entries.forEach { mode ->
                        FilterChip(
                            selected = pinchMode == mode,
                            onClick = { onSelectPinchMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sensor_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = pinchMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isLeftHeld) {
                    Button(
                        onClick = onForceReleaseHold,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sensor_lab_release_hold_btn")
                    ) {
                        Text("LEFT MOUSE HELD — Tap to Release", fontWeight = FontWeight.Bold)
                    }
                }

                // Impulse Threshold Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Impulse Threshold", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = String.format(Locale.US, "%.2f m/s²", thresholdMs2),
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Slider(
                        value = thresholdMs2,
                        onValueChange = onThresholdChange,
                        valueRange = 1.0f..6.0f,
                        modifier = Modifier.testTag("sensor_lab_threshold_slider")
                    )
                }

                // Gyro Motion Gate Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Gyro Motion Gate (rejects aiming swings)", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = String.format(Locale.US, "%.1f rad/s", maxGyroGate),
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Slider(
                        value = maxGyroGate,
                        onValueChange = onGyroGateChange,
                        valueRange = 1.0f..8.0f,
                        modifier = Modifier.testTag("sensor_lab_gyro_gate_slider")
                    )
                }
            }
        }

        // 3. Hardware Sensors Discovery Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Surface(
                    onClick = { showHardwareList = !showHardwareList },
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sensor_lab_hw_list_toggle")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Device Hardware Sensors (${hardwareSensors.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (showHardwareList) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle hardware sensors list"
                        )
                    }
                }
                if (showHardwareList) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        hardwareSensors.forEach { info ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = info.typeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = info.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (info.maxHz > 0) {
                                    Text(
                                        text = "${info.maxHz} Hz",
                                        style = MonoTextStyle,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact round-screen Wear OS Sensor Monitor & Live Threshold Calibrator.
 */
@Composable
fun WearSensorMiniLab(
    samples: List<SensorTelemetrySample>,
    latest: SensorTelemetrySample,
    peakAccel: Float,
    thresholdMs2: Float,
    onStepThreshold: (Float) -> Unit,
    onResetPeak: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0D131F),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wear_sensor_mini_lab")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "RAW IMU MONITOR",
                style = MaterialTheme.typography.labelSmall,
                color = SignalCyan,
                fontWeight = FontWeight.Bold
            )
            SensorOscilloscope(
                samples = samples,
                thresholdMs2 = thresholdMs2,
                maxScale = 7f,
                height = 66.dp
            )
            Text(
                text = String.format(
                    Locale.US,
                    "|a| %.2f  Pk %.2f  |ω| %.1f",
                    latest.linMag,
                    peakAccel,
                    latest.gyroMag
                ),
                style = MonoTextStyle,
                fontSize = 10.sp,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = String.format(
                    Locale.US,
                    "X%+.1f Y%+.1f Z%+.1f",
                    latest.linAx,
                    latest.linAy,
                    latest.linAz
                ),
                style = MonoTextStyle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            // Live threshold stepper + peak reset (48.dp targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onStepThreshold((thresholdMs2 - 0.3f).coerceAtLeast(1.0f)) },
                    shape = CircleShape,
                    color = Color(0xFF1A2232),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wear_thresh_minus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("-", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%.1f", thresholdMs2),
                        style = MonoTextStyle,
                        fontSize = 12.sp,
                        color = MeshEmerald
                    )
                    Text("Thr", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
                Surface(
                    onClick = { onStepThreshold((thresholdMs2 + 0.3f).coerceAtMost(6.0f)) },
                    shape = CircleShape,
                    color = Color(0xFF1A2232),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wear_thresh_plus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = onResetPeak,
                    shape = CircleShape,
                    color = Color(0xFF1A2232),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wear_peak_reset")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "Reset Peak",
                            tint = TelemetryAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorMetricBox(
    title: String,
    primary: String,
    axes: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = primary,
            style = MonoTextStyle,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = axes,
            style = MonoTextStyle,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun buildSensorCsv(samples: List<SensorTelemetrySample>): String {
    val sb = StringBuilder()
    sb.appendLine("timestamp_ms,linAx,linAy,linAz,linMag,gyroX,gyroY,gyroZ,gyroMag,gravX,gravY,gravZ,held,event")
    samples.forEach { s ->
        sb.appendLine(
            String.format(
                Locale.US,
                "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%b,%s",
                s.timestampMs,
                s.linAx,
                s.linAy,
                s.linAz,
                s.linMag,
                s.gyroX,
                s.gyroY,
                s.gyroZ,
                s.gyroMag,
                s.gravX,
                s.gravY,
                s.gravZ,
                s.isLeftHeld,
                s.eventMarker ?: ""
            )
        )
    }
    return sb.toString()
}
