package com.example

import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.wear.DoublePinchDetector
import com.example.core.wear.PinchEvent
import com.example.core.wear.PinchGestureMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HidAndPinchTest {

    @Test
    fun doublePinchDetector_firesOnValidDoubleTapWithCalmGyro() {
        val detector = DoublePinchDetector(thresholdMs2 = 2.8f)

        // First fingertip tap impulse
        assertFalse(detector.onSample(0f, 3.4f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 1000L))
        // Decay below hysteresis (55% of 2.8 = 1.54) to re-arm
        assertFalse(detector.onSample(0f, 0.3f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 1080L))
        // Second fingertip tap 260ms later -> triggers left click!
        assertTrue(detector.onSample(0f, 3.6f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 1260L))

        // Immediate third tap within 450ms cooldown must be ignored
        assertFalse(detector.onSample(0f, 0.2f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 1320L))
        assertFalse(detector.onSample(0f, 4.0f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 1500L))
    }

    @Test
    fun doublePinchDetector_dragHoldGrabsOnDoublePinchAndReleasesOnTap() {
        val detector = DoublePinchDetector(
            thresholdMs2 = 2.8f,
            mode = PinchGestureMode.DOUBLE_PINCH_DRAG_HOLD
        )

        assertNull(detector.onSampleEvent(0f, 3.2f, 0f, 0.2f, 1000L))
        assertNull(detector.onSampleEvent(0f, 0.2f, 0f, 0.1f, 1080L))
        assertEquals(PinchEvent.HoldStart, detector.onSampleEvent(0f, 3.4f, 0f, 0.2f, 1250L))
        assertTrue(detector.isHolding)

        // Decay and wait past 450ms cooldown, then a single tap releases hold
        assertNull(detector.onSampleEvent(0f, 0.2f, 0f, 0.1f, 1350L))
        assertEquals(PinchEvent.HoldRelease, detector.onSampleEvent(0f, 3.3f, 0f, 0.2f, 1850L))
        assertFalse(detector.isHolding)
    }

    @Test
    fun doublePinchDetector_singlePinchHoldTogglesCleanly() {
        val detector = DoublePinchDetector(
            thresholdMs2 = 2.5f,
            mode = PinchGestureMode.SINGLE_PINCH_HOLD
        )

        assertEquals(PinchEvent.HoldStart, detector.onSampleEvent(0f, 3.0f, 0f, 0.1f, 1000L))
        assertTrue(detector.isHolding)
        assertNull(detector.onSampleEvent(0f, 0.2f, 0f, 0.1f, 1100L))
        assertEquals(PinchEvent.HoldRelease, detector.onSampleEvent(0f, 3.0f, 0f, 0.1f, 1600L))
        assertFalse(detector.isHolding)
    }

    @Test
    fun doublePinchDetector_rejectsFastWristSwingAndTooSlowTap() {
        val detector = DoublePinchDetector(thresholdMs2 = 2.8f)

        // Fast wrist movement (gyro > 3.2 rad/s) must never arm/trigger
        assertFalse(detector.onSample(0f, 5.0f, 0f, gyroMagnitudeRadSec = 4.5f, timestampMs = 1000L))
        assertFalse(detector.onSample(0f, 0.1f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 1100L))
        assertFalse(detector.onSample(0f, 4.0f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 1250L))

        // Now reset and test a second tap that arrives too late (>580ms)
        detector.reset()
        assertFalse(detector.onSample(0f, 3.2f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 2000L))
        assertFalse(detector.onSample(0f, 0.1f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 2100L))
        assertFalse(detector.onSample(0f, 3.2f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 2750L))
    }

    @Test
    fun hidKeyMap_mapsLettersDigitsSymbolsAndControlKeys() {
        val a = HidKeyMap.mapChar('a')
        assertNotNull(a)
        assertEquals(0x04.toByte(), a!!.usage)
        assertEquals(0.toByte(), a.modifiers)

        val upperZ = HidKeyMap.mapChar('Z')
        assertNotNull(upperZ)
        assertEquals((0x04 + 25).toByte(), upperZ!!.usage)
        assertEquals(BluetoothHidController.MOD_SHIFT, upperZ.modifiers)

        val zero = HidKeyMap.mapChar('0')
        assertNotNull(zero)
        assertEquals(0x27.toByte(), zero!!.usage)

        val at = HidKeyMap.mapChar('@')
        assertNotNull(at)
        assertEquals(0x1F.toByte(), at!!.usage)
        assertEquals(BluetoothHidController.MOD_SHIFT, at.modifiers)

        val enter = HidKeyMap.mapChar('\n')
        assertNotNull(enter)
        assertEquals(HidKeyMap.KEY_ENTER, enter!!.usage)

        // Verify composite HID descriptor starts with Usage Page (Generic Desktop)
        assertEquals(0x05.toByte(), BluetoothHidController.HID_REPORT_DESCRIPTOR[0])
        assertEquals(0x01.toByte(), BluetoothHidController.HID_REPORT_DESCRIPTOR[1])
    }
}
