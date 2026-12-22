package com.example

import com.example.core.model.StreamConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Core app-level unit sanity checks.
 */
class DockCoreUnitTest {
    @Test
    fun streamConfig_alignToStep_alignsToMultiple() {
        assertEquals(1920, StreamConfig.alignToStep(1920, 8))
        assertEquals(1080, StreamConfig.alignToStep(1082, 8))
        assertTrue(StreamConfig.alignToStep(100, 16) >= StreamConfig.MIN_STREAM_EDGE)
    }
}
