package com.example.core.hid

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Hardware vibrator engine for DockLink's virtual controllers.
 * Drives both tactile button/trigger/pedal feedback and incoming host-to-controller
 * Bluetooth HID rumble Output reports (Left Strong + Right Weak motor bytes 0..255).
 */
class ControllerVibrationEngine(context: Context) {

    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)

    @Volatile var enabled: Boolean = true
    @Volatile var intensity: Float = 0.75f
    @Volatile private var lastPulseMs: Long = 0L

    val hasVibrator: Boolean
        get() = vibrator?.hasVibrator() == true

    fun pulseButton() {
        if (!enabled || !hasVibrator) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPulseMs < 18L) return
        lastPulseMs = now
        vibrateOneShot(durationMs = 16L, level = 0.58f)
    }

    fun pulseHeavy() {
        if (!enabled || !hasVibrator) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPulseMs < 24L) return
        lastPulseMs = now
        vibrateOneShot(durationMs = 30L, level = 0.92f)
    }

    fun pulseDetent() {
        if (!enabled || !hasVibrator) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPulseMs < 28L) return
        lastPulseMs = now
        vibrateOneShot(durationMs = 12L, level = 0.42f)
    }

    /**
     * Plays real host-requested controller rumble from BT HID Output Report bytes (0..255).
     */
    fun playHostRumble(strongMotor: Int, weakMotor: Int) {
        if (!enabled || !hasVibrator) return
        val s = strongMotor.coerceIn(0, 255)
        val w = weakMotor.coerceIn(0, 255)
        val peak = max(s, (w * 0.75f).roundToInt())
        if (peak < 8) {
            stop()
            return
        }
        val level = (peak / 255f).coerceIn(0.15f, 1f)
        val durationMs = if (s > w) 140L else 95L
        vibrateOneShot(durationMs = durationMs, level = level)
    }

    /**
     * Drives the hardware vibrator for USB-HID PID Force Feedback effects.
     * Supports both sustained constant-force playback and periodic waveform modulation
     * (sine, square, triangle, sawtooth) scaled by the user's global vibration intensity.
     */
    fun playForceFeedback(
        level: Float,
        durationMs: Long,
        periodMs: Int = 0,
        waveformSteps: IntArray? = null
    ) {
        if (!enabled || !hasVibrator) {
            stop()
            return
        }
        val clampedLevel = level.coerceIn(0f, 1f)
        if (clampedLevel < 0.03f || durationMs <= 0L) {
            stop()
            return
        }
        val vib = vibrator ?: return
        val safeDuration = durationMs.coerceIn(20L, 4_000L)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && periodMs >= 20 && vib.hasAmplitudeControl()) {
                val safePeriod = periodMs.coerceIn(20, 500)
                val stepCount = if (waveformSteps != null && waveformSteps.isNotEmpty()) waveformSteps.size else 4
                val stepMs = (safePeriod / stepCount).toLong().coerceAtLeast(10L)
                val timings = LongArray(stepCount) { stepMs }
                val amplitudes = if (waveformSteps != null && waveformSteps.size == stepCount) {
                    IntArray(stepCount) { idx ->
                        val stepNorm = (waveformSteps[idx].coerceIn(0, 255) / 255f) * clampedLevel
                        if (stepNorm < 0.03f) 0 else scaledAmplitude(stepNorm)
                    }
                } else {
                    val hi = scaledAmplitude(clampedLevel)
                    val mid = scaledAmplitude(clampedLevel * 0.55f)
                    intArrayOf(hi, mid, 0, mid)
                }
                val repeatIdx = if (safeDuration > safePeriod) 0 else -1
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, repeatIdx))
            } else {
                vibrateOneShot(durationMs = safeDuration, level = clampedLevel)
            }
        }
    }

    fun playTestPattern() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val ampLow = scaledAmplitude(0.55f)
        val ampHigh = scaledAmplitude(1.0f)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (vib.hasAmplitudeControl()) {
                    vib.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 65L, 55L, 125L),
                            intArrayOf(0, ampLow, 0, ampHigh),
                            -1
                        )
                    )
                } else {
                    vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 65L, 55L, 125L), -1))
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0L, 65L, 55L, 125L), -1)
            }
        }
    }

    fun stop() {
        runCatching { vibrator?.cancel() }
    }

    private fun vibrateOneShot(durationMs: Long, level: Float) {
        val vib = vibrator ?: return
        val amp = scaledAmplitude(level)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vib.hasAmplitudeControl()) {
                    VibrationEffect.createOneShot(durationMs, amp)
                } else {
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }

    private fun scaledAmplitude(level: Float): Int {
        val eff = (intensity.coerceIn(0.2f, 1.0f) * level.coerceIn(0.1f, 1.0f))
        return (eff * 255f).roundToInt().coerceIn(18, 255)
    }

    companion object {
        fun resolveVibrator(context: Context): Vibrator? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }

        fun quickPulse(context: Context, enabled: Boolean, intensity: Float, heavy: Boolean = false) {
            if (!enabled) return
            val vib = resolveVibrator(context.applicationContext) ?: return
            if (!vib.hasVibrator()) return
            val durationMs = if (heavy) 28L else 14L
            val level = if (heavy) 0.90f else 0.56f
            val amp = (intensity.coerceIn(0.2f, 1.0f) * level * 255f).roundToInt().coerceIn(18, 255)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = if (vib.hasAmplitudeControl()) {
                        VibrationEffect.createOneShot(durationMs, amp)
                    } else {
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                    vib.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(durationMs)
                }
            }
        }
    }
}
