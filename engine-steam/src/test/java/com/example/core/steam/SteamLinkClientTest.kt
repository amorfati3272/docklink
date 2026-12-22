package com.example.core.steam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SteamLinkClientTest {

    @Test
    fun initialAndDisconnectedState_neverReportsSimulatedStreamingOrFps() {
        val client = SteamLinkClient()
        val initial = client.state.value
        assertFalse(initial.isStreaming)
        assertFalse(initial.isConnected)
        assertEquals(0f, initial.fps, 0.001f)

        client.stopSession()
        val afterDisconnect = client.state.value
        assertFalse(afterDisconnect.isStreaming)
        assertFalse(afterDisconnect.isConnected)
        assertEquals(0f, afterDisconnect.fps, 0.001f)
    }
}
