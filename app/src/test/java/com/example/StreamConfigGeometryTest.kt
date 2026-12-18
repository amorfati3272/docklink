package com.example

import com.example.core.model.DisplayAspectRatio
import com.example.core.model.DisplayOrientation
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamConfigGeometryTest {

    @Test
    fun computesExactDimensionsForAllRatiosAndOrientations() {
        val base = StreamConfig()

        val uhd16x9 = base.withDisplayGeometry(ResolutionTier.P2160, DisplayAspectRatio.RATIO_16_9, DisplayOrientation.HORIZONTAL)
        assertEquals(3840, uhd16x9.width)
        assertEquals(2160, uhd16x9.height)

        val uhdVertical = uhd16x9.withDisplayGeometry(orient = DisplayOrientation.VERTICAL)
        assertEquals(2160, uhdVertical.width)
        assertEquals(3840, uhdVertical.height)

        val sd480Wide = base.withDisplayGeometry(ResolutionTier.P480, DisplayAspectRatio.RATIO_21_9, DisplayOrientation.HORIZONTAL)
        assertEquals(1120, sd480Wide.width)
        assertEquals(480, sd480Wide.height)

        val fhd18x9Vertical = base.withDisplayGeometry(ResolutionTier.P1080, DisplayAspectRatio.RATIO_18_9, DisplayOrientation.VERTICAL)
        assertEquals(1080, fhd18x9Vertical.width)
        assertEquals(2160, fhd18x9Vertical.height)
    }

    @Test
    fun allGeometryCombinationsStayMacroblockAligned() {
        val base = StreamConfig()
        for (tier in ResolutionTier.entries) {
            for (ratio in DisplayAspectRatio.entries) {
                for (orient in DisplayOrientation.entries) {
                    val cfg = base.withDisplayGeometry(tier, ratio, orient)
                    assertEquals("Width must be divisible by 8 for $tier $ratio $orient", 0, cfg.width % 8)
                    assertEquals("Height must be divisible by 8 for $tier $ratio $orient", 0, cfg.height % 8)
                }
            }
        }
    }
}
