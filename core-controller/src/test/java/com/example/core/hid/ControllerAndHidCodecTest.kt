package com.example.core.hid

import com.example.core.wear.DoublePinchDetector
import com.example.core.wear.PinchEvent
import com.example.core.wear.PinchGestureMode
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerAndHidCodecTest {

    @Test
    fun hidControllerProfile_lookupAndButtonBoxCountSanitization() {
        assertEquals(HidControllerProfile.WINDOWS_DINPUT, HidControllerProfile.fromId(null))
        assertEquals(HidControllerProfile.WINDOWS_DINPUT, HidControllerProfile.fromId("unknown"))
        assertEquals(HidControllerProfile.RACING_WHEEL, HidControllerProfile.fromId("racing_wheel"))
        assertEquals(HidControllerProfile.ADVANCED_GAMEPAD, HidControllerProfile.fromId("advanced_gamepad"))

        assertEquals(32, HidControllerProfile.sanitizeButtonBoxCount(12))
        assertEquals(32, HidControllerProfile.sanitizeButtonBoxCount(32))
        assertEquals(64, HidControllerProfile.sanitizeButtonBoxCount(60))
        assertEquals(96, HidControllerProfile.sanitizeButtonBoxCount(95))
        assertEquals(128, HidControllerProfile.sanitizeButtonBoxCount(140))
    }

    @Test
    fun compositeDescriptors_areValidAndEndWithEndCollectionForEveryProfile() {
        for (profile in HidControllerProfile.entries) {
            val descriptor = HidProfileDescriptors.buildCompositeDescriptor(profile, buttonBoxCount = 128)
            assertTrue("Descriptor for $profile should be non-empty", descriptor.size > 80)
            assertEquals(
                "Descriptor for $profile must end with HID End Collection (0xC0)",
                0xC0.toByte(),
                descriptor.last()
            )
            // Must contain Report ID 1 (Mouse), 2 (Keyboard), 3 (Consumer), 4 (Gamepad)
            assertTrue(containsReportId(descriptor, BluetoothHidController.REPORT_ID_MOUSE))
            assertTrue(containsReportId(descriptor, BluetoothHidController.REPORT_ID_KEYBOARD))
            assertTrue(containsReportId(descriptor, BluetoothHidController.REPORT_ID_CONSUMER))
            assertTrue(containsReportId(descriptor, BluetoothHidController.REPORT_ID_GAMEPAD))
        }
    }

    @Test
    fun defaultNeutralReport_matchesExpectedByteSizes() {
        val dinput = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.WINDOWS_DINPUT)
        assertEquals(9, dinput.size)
        assertEquals(BluetoothHidController.GAMEPAD_HAT_CENTER.toByte(), dinput[2])

        val androidPad = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.ANDROID_GAMEPAD)
        assertEquals(9, androidPad.size)

        val wheel = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.RACING_WHEEL)
        assertEquals(11, wheel.size)
        assertEquals(BluetoothHidController.GAMEPAD_HAT_CENTER.toByte(), wheel[2])

        val flight = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.FLIGHT_STICK)
        assertEquals(11, flight.size)

        val motion = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.MOTION_CONTROLLER)
        assertEquals(15, motion.size)
        assertEquals(BluetoothHidController.GAMEPAD_HAT_CENTER.toByte(), motion[2])

        assertEquals(4, HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.BUTTON_BOX, 32).size)
        assertEquals(8, HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.BUTTON_BOX, 64).size)
        assertEquals(16, HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.BUTTON_BOX, 128).size)

        val adv = HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.ADVANCED_GAMEPAD)
        assertEquals(20, adv.size)
        assertEquals(BluetoothHidController.GAMEPAD_HAT_CENTER.toByte(), adv[3])
    }

    @Test
    fun remapButtonsForAndroidGamepad_mapsExactGenericKlBitIndices() {
        assertEquals(1 shl 0, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_A))
        assertEquals(1 shl 1, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_B))
        assertEquals(1 shl 3, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_X))
        assertEquals(1 shl 4, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_Y))
        assertEquals(1 shl 6, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_L1))
        assertEquals(1 shl 7, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_R1))
        assertEquals(1 shl 8, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_L2))
        assertEquals(1 shl 9, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_R2))
        assertEquals(1 shl 10, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_SELECT))
        assertEquals(1 shl 11, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_START))
        assertEquals(1 shl 12, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_HOME))
        assertEquals(1 shl 13, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_L3))
        assertEquals(1 shl 14, HidProfileDescriptors.remapButtonsForAndroidGamepad(BluetoothHidController.GAMEPAD_BTN_R3))
    }

    @Test
    fun pidForceFeedbackEngine_allocatesSlotsAndReportsPoolAndFullStatus() {
        val engine = HidPidForceFeedbackEngine(TestScope())

        val pool = engine.buildGetReportPayload(HidPidForceFeedbackEngine.REPORT_ID_PID_POOL)
        assertNotNull(pool)
        assertEquals(4, pool!!.size)
        assertEquals(HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(), pool[2])

        // Allocate all MAX_EFFECTS slots via Create New Effect (ID 13)
        for (expectedIdx in 1..HidPidForceFeedbackEngine.MAX_EFFECTS) {
            assertTrue(
                engine.handleFeatureSetReport(
                    HidPidForceFeedbackEngine.REPORT_ID_PID_CREATE_NEW_EFFECT,
                    byteArrayOf(1)
                )
            )
            val load = engine.buildGetReportPayload(HidPidForceFeedbackEngine.REPORT_ID_PID_BLOCK_LOAD)!!
            assertEquals(expectedIdx, load[0].toInt() and 0xFF)
            assertEquals(1, load[1].toInt() and 0xFF) // BLOCK_LOAD_SUCCESS
        }

        // Next allocation must report BLOCK_LOAD_FULL (2)
        assertTrue(
            engine.handleFeatureSetReport(
                HidPidForceFeedbackEngine.REPORT_ID_PID_CREATE_NEW_EFFECT,
                byteArrayOf(1)
            )
        )
        val fullLoad = engine.buildGetReportPayload(HidPidForceFeedbackEngine.REPORT_ID_PID_BLOCK_LOAD)!!
        assertEquals(0, fullLoad[0].toInt() and 0xFF)
        assertEquals(2, fullLoad[1].toInt() and 0xFF) // BLOCK_LOAD_FULL

        // PID State report (ID 16) returns 2 bytes
        val pidState = engine.buildGetReportPayload(HidPidForceFeedbackEngine.REPORT_ID_PID_STATE)
        assertNotNull(pidState)
        assertEquals(2, pidState!!.size)
        assertNull(engine.buildGetReportPayload(99))
    }

    @Test
    fun doublePinchDetector_singlePinchHoldAndDragHoldModes() {
        val singleHold = DoublePinchDetector(
            thresholdMs2 = 2.5f,
            mode = PinchGestureMode.SINGLE_PINCH_HOLD
        )
        assertEquals(PinchEvent.HoldStart, singleHold.onSampleEvent(3.0f, 0f, 0f, 0.2f, 1000L))
        assertTrue(singleHold.isHolding)
        assertNull(singleHold.onSampleEvent(0.2f, 0f, 0f, 0.1f, 1100L))
        assertEquals(PinchEvent.HoldRelease, singleHold.onSampleEvent(3.0f, 0f, 0f, 0.2f, 1600L))
        assertFalse(singleHold.isHolding)

        val doubleDrag = DoublePinchDetector(
            thresholdMs2 = 2.5f,
            mode = PinchGestureMode.DOUBLE_PINCH_DRAG_HOLD
        )
        assertNull(doubleDrag.onSampleEvent(3.0f, 0f, 0f, 0.1f, 1000L))
        assertNull(doubleDrag.onSampleEvent(0.1f, 0f, 0f, 0.1f, 1080L))
        assertEquals(PinchEvent.HoldStart, doubleDrag.onSampleEvent(3.0f, 0f, 0f, 0.1f, 1250L))
        assertTrue(doubleDrag.isHolding)
        assertNull(doubleDrag.onSampleEvent(0.1f, 0f, 0f, 0.1f, 1350L))
        assertEquals(PinchEvent.HoldRelease, doubleDrag.onSampleEvent(3.0f, 0f, 0f, 0.1f, 1800L))
        assertFalse(doubleDrag.isHolding)
    }

    private fun containsReportId(descriptor: ByteArray, reportId: Int): Boolean {
        val target = reportId.toByte()
        for (i in 0 until descriptor.size - 1) {
            if (descriptor[i] == 0x85.toByte() && descriptor[i + 1] == target) return true
        }
        return false
    }
}
