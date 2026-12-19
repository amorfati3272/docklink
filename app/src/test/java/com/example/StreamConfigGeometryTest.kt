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

        val uhd16x9 = base.withDisplayGeometry(ResolutionTier.P2160, DisplayAspectRatio.RATIO_16_9, orient = DisplayOrientation.HORIZONTAL)
        assertEquals(3840, uhd16x9.width)
        assertEquals(2160, uhd16x9.height)

        val uhdVertical = uhd16x9.withDisplayGeometry(orient = DisplayOrientation.VERTICAL)
        assertEquals(2160, uhdVertical.width)
        assertEquals(3840, uhdVertical.height)

        val sd480Wide = base.withDisplayGeometry(ResolutionTier.P480, DisplayAspectRatio.RATIO_21_9, orient = DisplayOrientation.HORIZONTAL)
        assertEquals(1120, sd480Wide.width)
        assertEquals(480, sd480Wide.height)

        val fhd18x9Vertical = base.withDisplayGeometry(ResolutionTier.P1080, DisplayAspectRatio.RATIO_18_9, orient = DisplayOrientation.VERTICAL)
        assertEquals(1080, fhd18x9Vertical.width)
        assertEquals(2160, fhd18x9Vertical.height)
    }

    @Test
    fun allGeometryCombinationsStayMacroblockAligned() {
        val base = StreamConfig()
        for (tier in ResolutionTier.entries) {
            for (ratio in DisplayAspectRatio.entries) {
                for (orient in DisplayOrientation.entries) {
                    val cfg = base.withDisplayGeometry(tier, ratio, orient = orient)
                    assertEquals("Width must be divisible by 8 for $tier $ratio $orient", 0, cfg.width % 8)
                    assertEquals("Height must be divisible by 8 for $tier $ratio $orient", 0, cfg.height % 8)
                }
            }
        }
    }

    @Test
    fun customResolutionAlignsToEvenAndFlipsOrientationCleanly() {
        val base = StreamConfig()

        val exactEven = base.withCustomResolution(1340, 800)
        assertEquals(true, exactEven.isCustomResolution)
        assertEquals(1340, exactEven.width)
        assertEquals(800, exactEven.height)
        assertEquals(DisplayOrientation.HORIZONTAL, exactEven.orientation)

        val oddAdjusted = base.withCustomResolution(1923, 1202)
        assertEquals(true, oddAdjusted.isCustomResolution)
        assertEquals(1922, oddAdjusted.width)
        assertEquals(1202, oddAdjusted.height)
        assertEquals(DisplayOrientation.HORIZONTAL, oddAdjusted.orientation)

        val flipped = oddAdjusted.withOrientation(DisplayOrientation.VERTICAL)
        assertEquals(true, flipped.isCustomResolution)
        assertEquals(1202, flipped.width)
        assertEquals(1922, flipped.height)
        assertEquals(DisplayOrientation.VERTICAL, flipped.orientation)
    }

    @Test
    fun customAspectRatioSupportsIntegerAndDecimalRatios() {
        val base = StreamConfig().withDisplayGeometry(ResolutionTier.P1080, DisplayAspectRatio.RATIO_16_9, orient = DisplayOrientation.HORIZONTAL)

        val r16x10 = base.withCustomAspectRatio(16f, 10f)
        assertEquals(false, r16x10.isCustomResolution)
        assertEquals(true, r16x10.aspectRatioOption.isCustom)
        assertEquals("16:10", r16x10.aspectRatioOption.label)
        assertEquals(1728, r16x10.width)
        assertEquals(1080, r16x10.height)

        val rDecimal = base.withCustomAspectRatio(19.5f, 9f)
        assertEquals("19.5:9", rDecimal.aspectRatioOption.label)
        assertEquals(2344, rDecimal.width)
        assertEquals(1080, rDecimal.height)
        assertEquals(0, rDecimal.width % 8)

        val portrait = base.withCustomAspectRatio(9f, 16f)
        assertEquals(DisplayOrientation.VERTICAL, portrait.orientation)
        assertEquals(1080, portrait.width)
        assertEquals(1920, portrait.height)
    }
}
