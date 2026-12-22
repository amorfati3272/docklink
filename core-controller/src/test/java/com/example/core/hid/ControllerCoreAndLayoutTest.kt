package com.example.core.hid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerCoreAndLayoutTest {

    @Test
    fun padFrame_keyPressPreservesAllAnalogAxes() {
        val held = PadFrame(
            buttons = 1 shl 0,
            hat = 2,
            lx = 18000,
            ly = -12000,
            rx = -8000,
            ry = 24000,
            lt = 40000,
            rt = 65535
        )
        val pressed = held.key(1 shl 3, true)
        assertEquals((1 shl 0) or (1 shl 3), pressed.buttons)
        assertEquals(18000, pressed.lx)
        assertEquals(-12000, pressed.ly)
        assertEquals(-8000, pressed.rx)
        assertEquals(24000, pressed.ry)
        assertEquals(40000, pressed.lt)
        assertEquals(65535, pressed.rt)
        assertEquals(2, pressed.hat)

        val released = pressed.key(1 shl 0, false)
        assertEquals(1 shl 3, released.buttons)
        assertEquals(18000, released.lx)
        assertEquals(40000, released.lt)
    }

    @Test
    fun padTuning_appliesDeadZoneLimitAndAntiDeadZoneSymmetrically() {
        val tuning = PadTuning(dead = 10, anti = 5, curve = 100, limit = 90, trigger = 80)
        assertEquals(0, tuning.axis(2000))
        assertEquals(0, tuning.axis(-2000))
        assertEquals(32767, tuning.axis(32767))
        assertEquals(-32767, tuning.axis(-32767))
        assertEquals(32767, tuning.axis(29500))
        assertTrue(tuning.axis(4000) >= (32767 * 0.05).toInt())
        assertEquals(-tuning.axis(16000), tuning.axis(-16000))
        assertEquals(65535, tuning.pedal(52428))
        assertEquals(65535, tuning.pedal(65535))
        assertEquals(0, tuning.pedal(0))
    }

    @Test
    fun hidProfileDescriptors_padOnlyOmitsCompositePrefixAndPid() {
        val composite = HidProfileDescriptors.buildCompositeDescriptor(
            HidControllerProfile.WINDOWS_DINPUT,
            padOnly = false
        )
        val padOnly = HidProfileDescriptors.buildCompositeDescriptor(
            HidControllerProfile.WINDOWS_DINPUT,
            padOnly = true
        )
        assertTrue(padOnly.size < composite.size)
        assertEquals(0xC0.toByte(), padOnly.last())
        assertFalse(padOnly.contentEquals(composite))
    }

    @Test
    fun fullscreenLayout_validatesBoundsAndClampsMove() {
        val stick = ControlPlacement(
            id = "left_stick",
            kind = ControlKind.STICK,
            action = "MOVE",
            x = 0.05f,
            y = 0.55f,
            width = 0.2f,
            height = 0.3f
        )
        val layout = FullscreenLayout(
            family = ControllerFamily.XBOX,
            context = FullscreenContext.STREAM,
            preset = LayoutPreset.FPS_CLAW,
            controls = listOf(stick)
        )
        assertTrue(layout.transparentBackground)
        assertTrue(layout.protectVideoCenter)
        assertFalse(layout.showReadouts)

        val moved = layout.move("left_stick", 0.95f, -0.2f).controls.first()
        assertEquals(0.8f, moved.x, 0.0001f)
        assertEquals(0f, moved.y, 0.0001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fullscreenLayout_rejectsDuplicateControlIds() {
        val a = ControlPlacement("btn_a", ControlKind.BUTTON, "A", 0.1f, 0.1f, 0.1f, 0.1f)
        FullscreenLayout(
            family = ControllerFamily.DUALSENSE,
            context = FullscreenContext.CONTROL,
            controls = listOf(a, a.copy(x = 0.3f))
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun controllerConfiguration_requiresMatchingFamily() {
        ControllerConfiguration(
            transportId = "bluetooth",
            deviceProfileId = "default",
            styleId = "xbox",
            control = FullscreenLayout(ControllerFamily.XBOX, FullscreenContext.CONTROL),
            stream = FullscreenLayout(ControllerFamily.NINTENDO, FullscreenContext.STREAM)
        )
    }
}
