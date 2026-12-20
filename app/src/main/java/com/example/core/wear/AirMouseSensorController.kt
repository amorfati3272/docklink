package com.example.core.wear

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class PinchGestureMode(val label: String, val shortLabel: String, val description: String) {
    SINGLE_CLICK_DOUBLE_HOLD(
        label = "1x Click / 2x Hold",
        shortLabel = "1C / 2H",
        description = "Single pinch sends Left Click. Double-pinch holds Left Button; next pinch releases."
    ),
    DOUBLE_PINCH_CLICK(
        label = "Double-Pinch Click",
        shortLabel = "2x Click",
        description = "Tap fingertips twice quickly to send a Left Click."
    ),
    DOUBLE_PINCH_DRAG_HOLD(
        label = "Double-Pinch Drag",
        shortLabel = "2x Hold",
        description = "Double-pinch to press & hold Left Button while aiming; tap again to release."
    ),
    SINGLE_PINCH_HOLD(
        label = "Pinch & Hold",
        shortLabel = "1x Hold",
        description = "Single pinch presses & holds Left Button; release impulse or tap releases."
    )
}

sealed interface PinchEvent {
    data object Click : PinchEvent
    data object HoldStart : PinchEvent
    data object HoldRelease : PinchEvent
}

data class SensorTelemetrySample(
    val timestampMs: Long = 0L,
    val linAx: Float = 0f,
    val linAy: Float = 0f,
    val linAz: Float = 0f,
    val linMag: Float = 0f,
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val gyroZ: Float = 0f,
    val gyroMag: Float = 0f,
    val gravX: Float = 0f,
    val gravY: Float = 0f,
    val gravZ: Float = 0f,
    val isLeftHeld: Boolean = false,
    val eventMarker: String? = null
)

data class HardwareSensorInfo(
    val name: String,
    val typeName: String,
    val vendor: String,
    val maxHz: Int
)

/**
 * Pure-Kotlin DSP state machine that detects fingertip micro-impulses transmitted through the
 * wrist tendons using linear acceleration + gyroscope motion gating.
 *
 * Supports:
 * - [PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD]: One pinch -> Left Click; two quick pinches -> Hold Left; next pinch -> Release.
 * - [PinchGestureMode.DOUBLE_PINCH_CLICK]: Two crisp impulses (130..580ms) -> Left Click.
 * - [PinchGestureMode.DOUBLE_PINCH_DRAG_HOLD]: Double-pinch grabs & holds Left Button; next tap releases.
 * - [PinchGestureMode.SINGLE_PINCH_HOLD]: First pinch grabs & holds Left Button; next impulse releases.
 */
class DoublePinchDetector(
    @Volatile var thresholdMs2: Float = 2.8f,
    private val minIntervalMs: Long = 130L,
    private val maxIntervalMs: Long = 580L,
    private val comboWindowMs: Long = 420L,
    private val cooldownMs: Long = 450L,
    @Volatile var maxGyroRadPerSec: Float = 3.2f,
    @Volatile var mode: PinchGestureMode = PinchGestureMode.DOUBLE_PINCH_CLICK
) {
    private var armed = true
    private var firstTapMs = 0L
    private var pendingSingleClickMs = 0L
    private var lastTriggerMs = 0L

    @Volatile
    var isHolding: Boolean = false
        private set

    fun reset() {
        armed = true
        firstTapMs = 0L
        pendingSingleClickMs = 0L
        lastTriggerMs = 0L
        isHolding = false
    }

    /**
     * Legacy helper returning `true` when a double-pinch click completes.
     */
    fun onSample(
        linAx: Float,
        linAy: Float,
        linAz: Float,
        gyroMagnitudeRadSec: Float,
        timestampMs: Long
    ): Boolean = onSampleEvent(linAx, linAy, linAz, gyroMagnitudeRadSec, timestampMs) == PinchEvent.Click

    /**
     * Feed a linear acceleration sample (m/s^2) and current gyro speed (rad/s) at [timestampMs].
     * Returns a [PinchEvent] on the exact frame a gesture completes, or null otherwise.
     */
    fun onSampleEvent(
        linAx: Float,
        linAy: Float,
        linAz: Float,
        gyroMagnitudeRadSec: Float,
        timestampMs: Long
    ): PinchEvent? {
        val mag = sqrt(linAx * linAx + linAy * linAy + linAz * linAz)

        // Commit pending single-pinch Left Click if no second pinch arrived inside comboWindowMs
        // (checked before armed/gyro gates so wrist movement right after a pinch won't drop the click).
        if (mode == PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD &&
            pendingSingleClickMs > 0L &&
            timestampMs - pendingSingleClickMs > comboWindowMs
        ) {
            val triggerTime = pendingSingleClickMs
            pendingSingleClickMs = 0L
            lastTriggerMs = triggerTime
            if (mag < thresholdMs2 * 0.55f) {
                armed = true
            }
            return PinchEvent.Click
        }

        // Expire stale first tap for double-tap modes
        if (firstTapMs > 0L && timestampMs - firstTapMs > maxIntervalMs) {
            firstTapMs = 0L
        }

        // Hysteresis re-arm once impulse decays below 55% of threshold
        if (!armed) {
            if (mag < thresholdMs2 * 0.55f) {
                armed = true
            }
            return null
        }

        // Reject during post-trigger refractory cooldown or fast wrist swings
        if (timestampMs - lastTriggerMs < cooldownMs) return null
        if (gyroMagnitudeRadSec > maxGyroRadPerSec) return null

        if (mag >= thresholdMs2) {
            armed = false
            return when (mode) {
                PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD -> handleComboTap(timestampMs)
                PinchGestureMode.DOUBLE_PINCH_CLICK -> handleDoubleTap(timestampMs, isDragMode = false)
                PinchGestureMode.DOUBLE_PINCH_DRAG_HOLD -> {
                    if (isHolding) {
                        isHolding = false
                        firstTapMs = 0L
                        lastTriggerMs = timestampMs
                        PinchEvent.HoldRelease
                    } else {
                        handleDoubleTap(timestampMs, isDragMode = true)
                    }
                }
                PinchGestureMode.SINGLE_PINCH_HOLD -> {
                    lastTriggerMs = timestampMs
                    firstTapMs = 0L
                    if (!isHolding) {
                        isHolding = true
                        PinchEvent.HoldStart
                    } else {
                        isHolding = false
                        PinchEvent.HoldRelease
                    }
                }
            }
        }
        return null
    }

    private fun handleComboTap(timestampMs: Long): PinchEvent? {
        if (isHolding) {
            isHolding = false
            pendingSingleClickMs = 0L
            lastTriggerMs = timestampMs
            return PinchEvent.HoldRelease
        }
        if (pendingSingleClickMs == 0L) {
            pendingSingleClickMs = timestampMs
            return null
        }
        val dt = timestampMs - pendingSingleClickMs
        return if (dt in minIntervalMs..comboWindowMs) {
            pendingSingleClickMs = 0L
            lastTriggerMs = timestampMs
            isHolding = true
            PinchEvent.HoldStart
        } else if (dt > comboWindowMs) {
            pendingSingleClickMs = timestampMs
            PinchEvent.Click
        } else {
            // Tendon bounce (< minIntervalMs) — ignore while keeping the first pinch armed
            null
        }
    }

    private fun handleDoubleTap(timestampMs: Long, isDragMode: Boolean): PinchEvent? {
        if (firstTapMs == 0L) {
            firstTapMs = timestampMs
            return null
        }
        val dt = timestampMs - firstTapMs
        if (dt in minIntervalMs..maxIntervalMs) {
            firstTapMs = 0L
            lastTriggerMs = timestampMs
            return if (isDragMode) {
                isHolding = true
                PinchEvent.HoldStart
            } else {
                PinchEvent.Click
            }
        } else if (dt > maxIntervalMs) {
            firstTapMs = timestampMs
        }
        return null
    }
}

/**
 * Hardware SensorManager controller powering:
 * - WearMouse Air Mouse (gyroscope wrist pointer)
 * - Double-Pinch Click & Pinch-and-Hold Drag gestures
 * - Real-time Sensor Lab telemetry streaming (Linear Accel, Gyroscope, Gravity)
 */
class AirMouseSensorController(
    private val context: Context,
    private val onPointerDelta: (dx: Int, dy: Int) -> Unit,
    private val onDoublePinchClick: () -> Unit,
    private val onLeftButtonHoldChanged: (Boolean) -> Unit = {},
    private val onImpulseLevel: (Float) -> Unit = {},
    private val onTelemetrySample: (SensorTelemetrySample) -> Unit = {}
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val linearAccelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)

    private val pinchDetector = DoublePinchDetector()

    @Volatile var pointerSensitivity: Float = 14f
    @Volatile var airMouseEnabled: Boolean = false
    @Volatile var pinchClickEnabled: Boolean = true
    @Volatile var impulseMeterEnabled: Boolean = false
    @Volatile var telemetryEnabled: Boolean = false

    private var isListening = false
    private var latestGyroX = 0f
    private var latestGyroY = 0f
    private var latestGyroZ = 0f
    private var latestGyroMag = 0f
    private var latestGravX = 0f
    private var latestGravY = 0f
    private var latestGravZ = 0f
    private var lastTelemetryEmitMs = 0L
    private var lastImpulseEmitMs = 0L
    private var lastImpulseValue = -1f
    private var residualX = 0f
    private var residualY = 0f
    @Volatile private var gyroBiasX = 0f
    @Volatile private var gyroBiasZ = 0f

    // High-pass gravity estimator used when TYPE_LINEAR_ACCELERATION is unavailable
    private val gravity = FloatArray(3)
    private var gravityInitialized = false

    fun hasGyroscope(): Boolean = gyroSensor != null
    fun hasPinchSensor(): Boolean = linearAccelSensor != null || rawAccelSensor != null

    fun setPinchSensitivity(level: Int) {
        // 0 = Low (harder tap), 1 = Medium, 2 = High (light tap)
        pinchDetector.thresholdMs2 = when (level) {
            0 -> 4.2f
            2 -> 2.0f
            else -> 2.8f
        }
    }

    fun setThresholdMs2(value: Float) {
        pinchDetector.thresholdMs2 = value.coerceIn(0.8f, 8.0f)
    }

    fun setMaxGyroGate(value: Float) {
        pinchDetector.maxGyroRadPerSec = value.coerceIn(0.8f, 10.0f)
    }

    fun setPinchMode(mode: PinchGestureMode) {
        if (pinchDetector.isHolding) {
            forceReleaseHold()
        }
        pinchDetector.mode = mode
        pinchDetector.reset()
    }

    fun forceReleaseHold() {
        if (pinchDetector.isHolding) {
            pinchDetector.reset()
            onLeftButtonHoldChanged(false)
        }
    }

    fun recenter() {
        residualX = 0f
        residualY = 0f
        gyroBiasX = latestGyroX.coerceIn(-0.45f, 0.45f)
        gyroBiasZ = latestGyroZ.coerceIn(-0.45f, 0.45f)
        pinchDetector.reset()
    }

    fun listHardwareSensors(): List<HardwareSensorInfo> {
        val list = sensorManager?.getSensorList(Sensor.TYPE_ALL).orEmpty()
        return list.map { s ->
            val maxHz = if (s.minDelay > 0) (1_000_000 / s.minDelay).coerceAtMost(1000) else 0
            HardwareSensorInfo(
                name = s.name,
                typeName = sensorTypeLabel(s.type),
                vendor = s.vendor,
                maxHz = maxHz
            )
        }.sortedBy { it.typeName }
    }

    fun start() {
        if (isListening || sensorManager == null) return
        pinchDetector.reset()
        gravityInitialized = false
        residualX = 0f
        residualY = 0f
        gyroBiasX = 0f
        gyroBiasZ = 0f
        lastTelemetryEmitMs = 0L
        gyroSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        val accel = linearAccelSensor ?: rawAccelSensor
        accel?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        gravitySensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        forceReleaseHold()
        sensorManager?.unregisterListener(this)
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                latestGyroX = event.values[0]
                latestGyroY = event.values[1]
                latestGyroZ = event.values[2]
                latestGyroMag = sqrt(
                    latestGyroX * latestGyroX + latestGyroY * latestGyroY + latestGyroZ * latestGyroZ
                )

                if (airMouseEnabled) {
                    val deadzone = 0.08f
                    val adjZ = latestGyroZ - gyroBiasZ
                    val adjX = latestGyroX - gyroBiasX
                    val yaw = if (abs(adjZ) > deadzone) -adjZ else 0f
                    val pitch = if (abs(adjX) > deadzone) -adjX else 0f
                    if (yaw != 0f || pitch != 0f) {
                        residualX += yaw * pointerSensitivity
                        residualY += pitch * pointerSensitivity
                        val dx = residualX.roundToInt()
                        val dy = residualY.roundToInt()
                        if (dx != 0 || dy != 0) {
                            residualX -= dx
                            residualY -= dy
                            onPointerDelta(dx, dy)
                        }
                    }
                }
            }

            Sensor.TYPE_GRAVITY -> {
                latestGravX = event.values[0]
                latestGravY = event.values[1]
                latestGravZ = event.values[2]
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                processLinearAccel(event.values[0], event.values[1], event.values[2], event.timestamp / 1_000_000L)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                if (!gravityInitialized) {
                    gravity[0] = ax
                    gravity[1] = ay
                    gravity[2] = az
                    gravityInitialized = true
                    return
                }
                val alpha = 0.8f
                gravity[0] = alpha * gravity[0] + (1f - alpha) * ax
                gravity[1] = alpha * gravity[1] + (1f - alpha) * ay
                gravity[2] = alpha * gravity[2] + (1f - alpha) * az
                if (gravitySensor == null) {
                    latestGravX = gravity[0]
                    latestGravY = gravity[1]
                    latestGravZ = gravity[2]
                }
                processLinearAccel(
                    ax - gravity[0],
                    ay - gravity[1],
                    az - gravity[2],
                    event.timestamp / 1_000_000L
                )
            }
        }
    }

    private fun processLinearAccel(lx: Float, ly: Float, lz: Float, nowMs: Long) {
        val mag = sqrt(lx * lx + ly * ly + lz * lz)
        if (impulseMeterEnabled && nowMs - lastImpulseEmitMs >= 100L) {
            val normalized = (mag / (pinchDetector.thresholdMs2 * 1.4f)).coerceIn(0f, 1f)
            if (abs(normalized - lastImpulseValue) >= 0.05f || (normalized < 0.04f && lastImpulseValue >= 0.04f)) {
                lastImpulseEmitMs = nowMs
                lastImpulseValue = normalized
                onImpulseLevel(normalized)
            }
        }

        var marker: String? = null
        if (pinchClickEnabled) {
            when (pinchDetector.onSampleEvent(lx, ly, lz, latestGyroMag, nowMs)) {
                PinchEvent.Click -> {
                    marker = "CLICK"
                    vibrateConfirm(25L)
                    onDoublePinchClick()
                }
                PinchEvent.HoldStart -> {
                    marker = "HOLD_ON"
                    vibrateConfirm(40L)
                    onLeftButtonHoldChanged(true)
                }
                PinchEvent.HoldRelease -> {
                    marker = "HOLD_OFF"
                    vibrateConfirm(18L)
                    onLeftButtonHoldChanged(false)
                }
                null -> Unit
            }
        }

        // Only allocate and emit telemetry when the live oscilloscope is actually visible (~20Hz)
        if (telemetryEnabled && (marker != null || nowMs - lastTelemetryEmitMs >= 50L)) {
            lastTelemetryEmitMs = nowMs
            onTelemetrySample(
                SensorTelemetrySample(
                    timestampMs = nowMs,
                    linAx = lx,
                    linAy = ly,
                    linAz = lz,
                    linMag = mag,
                    gyroX = latestGyroX,
                    gyroY = latestGyroY,
                    gyroZ = latestGyroZ,
                    gyroMag = latestGyroMag,
                    gravX = latestGravX,
                    gravY = latestGravY,
                    gravZ = latestGravZ,
                    isLeftHeld = pinchDetector.isHolding,
                    eventMarker = marker
                )
            )
        }
    }

    private fun vibrateConfirm(durationMs: Long) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun sensorTypeLabel(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "Accelerometer"
        Sensor.TYPE_LINEAR_ACCELERATION -> "Linear Accel"
        Sensor.TYPE_GYROSCOPE -> "Gyroscope"
        Sensor.TYPE_GRAVITY -> "Gravity"
        Sensor.TYPE_ROTATION_VECTOR -> "Rotation Vector"
        Sensor.TYPE_GAME_ROTATION_VECTOR -> "Game Rotation"
        Sensor.TYPE_MAGNETIC_FIELD -> "Magnetometer"
        Sensor.TYPE_PRESSURE -> "Barometer"
        Sensor.TYPE_LIGHT -> "Light"
        Sensor.TYPE_PROXIMITY -> "Proximity"
        Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT -> "Off-Body Detect"
        Sensor.TYPE_STEP_DETECTOR -> "Step Detector"
        Sensor.TYPE_STEP_COUNTER -> "Step Counter"
        Sensor.TYPE_HEART_RATE -> "Heart Rate (PPG)"
        else -> "Vendor/Custom (#$type)"
    }
}
