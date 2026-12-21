package com.example.core.camera

import kotlin.math.abs

/**
 * Pure-JVM helpers for normalizing device orientation angles, parsing remote device rotation
 * from ADB dumpsys output, and computing upright Camera2 / TextureView fit transforms.
 */
object CameraRotationHelper {

    fun normalizeDegrees(degrees: Int): Int {
        val mod = ((degrees % 360) + 360) % 360
        return when {
            mod < 45 || mod >= 315 -> 0
            mod < 135 -> 90
            mod < 225 -> 180
            else -> 270
        }
    }

    /**
     * Quantizes raw OrientationEventListener degrees [0..359] into cardinal angles (0/90/180/270)
     * with hysteresis around 45° boundaries so handheld wobble does not rapidly flip the preview.
     */
    fun quantizeWithHysteresis(rawDegrees: Int, previousCardinal: Int): Int {
        if (rawDegrees < 0) return normalizeDegrees(previousCardinal)
        val prev = normalizeDegrees(previousCardinal)
        val raw = ((rawDegrees % 360) + 360) % 360
        val distToPrev = angularDistance(raw, prev)
        if (distToPrev <= 55) return prev
        return normalizeDegrees(raw)
    }

    private fun angularDistance(a: Int, b: Int): Int {
        val diff = abs(a - b) % 360
        return if (diff > 180) 360 - diff else diff
    }

    /**
     * Extracts the target Android device's current display/camera rotation in degrees (0/90/180/270)
     * from `dumpsys input`, `dumpsys window displays`, or `dumpsys display` output.
     */
    fun parseRemoteRotationDegrees(dumpsysOutput: String): Int? {
        if (dumpsysOutput.isBlank()) return null

        // Format 1: "SurfaceOrientation: 1" or "mCurrentOrientation=3"
        val indexMatch = Regex(
            "(?:SurfaceOrientation|mCurrentOrientation|DisplayRotation|mRotation)\\s*[:=]\\s*([0-3]|ROTATION_\\d+)",
            RegexOption.IGNORE_CASE
        ).find(dumpsysOutput)?.groupValues?.getOrNull(1)

        if (indexMatch != null) {
            return when (indexMatch.uppercase()) {
                "0", "ROTATION_0" -> 0
                "1", "ROTATION_90" -> 90
                "2", "ROTATION_180" -> 180
                "3", "ROTATION_270" -> 270
                else -> null
            }
        }

        // Format 2: "rotation=90" or "orientation=270"
        val degMatch = Regex("(?:rotation|orientation)\\s*[:=]\\s*(0|90|180|270)\\b", RegexOption.IGNORE_CASE)
            .find(dumpsysOutput)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (degMatch != null) return degMatch

        return null
    }

    /**
     * Computes the clockwise rotation needed to display a Camera2 buffer upright on screen
     * for a given sensor orientation and display/device rotation.
     */
    fun computeCameraPreviewRotation(
        sensorOrientation: Int,
        isFrontFacing: Boolean,
        deviceRotationDeg: Int
    ): Int {
        val sensor = normalizeDegrees(sensorOrientation)
        val device = normalizeDegrees(deviceRotationDeg)
        return if (isFrontFacing) {
            // Front camera buffer is mirrored horizontally, so device rotation adds oppositely
            val compensated = (sensor + device) % 360
            (360 - compensated) % 360
        } else {
            (sensor - device + 360) % 360
        }
    }

    /**
     * Computes (scaleX, scaleY) for a TextureView inside a viewport container when rotated
     * by [rotationDeg], ensuring the full rotated image stays contained without clipping or stretch.
     */
    fun computeRotatedFitScale(
        viewWidth: Float,
        viewHeight: Float,
        contentWidth: Float,
        contentHeight: Float,
        rotationDeg: Int
    ): Pair<Float, Float> {
        if (viewWidth <= 0f || viewHeight <= 0f || contentWidth <= 0f || contentHeight <= 0f) {
            return 1f to 1f
        }
        val norm = normalizeDegrees(rotationDeg)
        val isQuarterTurn = norm == 90 || norm == 270

        val srcAspect = contentWidth / contentHeight
        val viewAspect = viewWidth / viewHeight

        // Base unrotated draw size (inside fitCenter semantics of the viewport)
        val effW: Float
        val effH: Float
        if (isQuarterTurn) {
            // Content rotated 90°/270° occupies swapped aspect inside the viewport
            val rotatedAspect = 1f / srcAspect
            if (viewAspect > rotatedAspect) {
                effH = viewHeight
                effW = viewHeight * rotatedAspect
            } else {
                effW = viewWidth
                effH = viewWidth / rotatedAspect
            }
            // TextureView itself has dimensions (viewWidth, viewHeight) before rotationZ
            // After 90° rotation, its visual X span comes from viewHeight and Y span from viewWidth.
            return (effH / viewWidth) to (effW / viewHeight)
        } else {
            if (viewAspect > srcAspect) {
                effH = viewHeight
                effW = viewHeight * srcAspect
            } else {
                effW = viewWidth
                effH = viewWidth / srcAspect
            }
            return (effW / viewWidth) to (effH / viewHeight)
        }
    }
}
