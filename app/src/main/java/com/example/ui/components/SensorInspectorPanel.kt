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
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
