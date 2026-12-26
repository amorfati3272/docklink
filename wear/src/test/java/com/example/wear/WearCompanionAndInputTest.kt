package com.example.wear

import com.example.core.link.DeviceLinkState
import com.example.core.link.DisplayControlState
import com.example.core.link.PowerSystemState
import com.example.core.link.QuickTogglesState
import com.example.core.link.SoundMediaState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.WearDataLayerTransport
import com.example.core.link.transports.WearNodeCandidate
import com.example.core.wear.DoublePinchDetector
import com.example.core.wear.PinchEvent
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.WatchQuickShortcut
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import com.google.android.gms.wearable.WearableStatusCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearCompanionAndInputTest {

    @Test
    fun watchQuickShortcut_sanitizeCountAndNormalizeSlots() {
        assertEquals(6, WatchQuickShortcut.sanitizeCount(0))
        assertEquals(6, WatchQuickShortcut.sanitizeCount(6))
        assertEquals(6, WatchQuickShortcut.sanitizeCount(8))
        assertEquals(9, WatchQuickShortcut.sanitizeCount(9))
        assertEquals(9, WatchQuickShortcut.sanitizeCount(12))

        val normalized = WatchQuickShortcut.normalizeSlots(
            listOf("wake_pc", "invalid_id", "wifi")
        )
        assertEquals(9, normalized.size)
        assertEquals(WatchQuickShortcut.WAKE_PC, normalized[0])
        assertEquals(WatchQuickShortcut.WIFI, normalized[1])
        assertEquals(9, normalized.distinct().size)
    }

    @Test
    fun watchQuickShortcut_serializeAndDeserializeRoundTrip() {
        val custom = listOf(
            WatchQuickShortcut.FIND_PHONE,
            WatchQuickShortcut.MEDIA_PLAY_PAUSE,
            WatchQuickShortcut.VOL_UP,
            WatchQuickShortcut.VOL_DOWN,
            WatchQuickShortcut.WAKE_PC,
            WatchQuickShortcut.STREAM_TOGGLE,
            WatchQuickShortcut.WIFI,
            WatchQuickShortcut.BLUETOOTH,
            WatchQuickShortcut.DND
        )
        val csv = WatchQuickShortcut.serializeSlots(custom)
        assertEquals(custom, WatchQuickShortcut.deserializeSlots(csv))
        assertEquals(WatchQuickShortcut.DEFAULT_NINE, WatchQuickShortcut.deserializeSlots(null))
        assertEquals(WatchQuickShortcut.DEFAULT_NINE, WatchQuickShortcut.deserializeSlots("   "))
    }

    @Test
    fun wearDataLayerProtocolConstants_matchWatchAndPhoneContract() {
        assertEquals("docklink_wear_link", WearDataLayerTransport.CAPABILITY_WEAR_LINK)
        assertEquals("/docklink/link_rpc/req", WearDataLayerTransport.PATH_RPC_REQ)
        assertEquals("/docklink/link_rpc/resp", WearDataLayerTransport.PATH_RPC_RESP)
        assertEquals("/docklink/state_push", WearDataLayerTransport.PATH_STATE_PUSH)
        assertEquals(LinkTransportType.WEAR_DATA_LAYER, LinkTransportType.fromId("wear"))
    }

    @Test
    fun doublePinchDetector_detectsDoubleClickAndRejectsHighGyroSwing() {
        val detector = DoublePinchDetector(
            thresholdMs2 = 2.8f,
            mode = PinchGestureMode.DOUBLE_PINCH_CLICK
        )

        // Fast wrist swing (> maxGyroRadPerSec) must not arm or trigger
        assertNull(detector.onSampleEvent(4.0f, 0f, 0f, gyroMagnitudeRadSec = 5.0f, timestampMs = 1000L))
        assertNull(detector.onSampleEvent(4.0f, 0f, 0f, gyroMagnitudeRadSec = 5.0f, timestampMs = 1250L))

        // First crisp pinch while steady
        assertNull(detector.onSampleEvent(3.5f, 0f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 2000L))
        // Decay below 55% hysteresis to re-arm
        assertNull(detector.onSampleEvent(0.3f, 0f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 2060L))
        // Bounce inside < 130ms minInterval must be ignored
        assertNull(detector.onSampleEvent(3.5f, 0f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 2090L))
        assertNull(detector.onSampleEvent(0.2f, 0f, 0f, gyroMagnitudeRadSec = 0.1f, timestampMs = 2130L))
        // Second crisp pinch inside 130..580ms window triggers Click
        val second = detector.onSampleEvent(3.6f, 0f, 0f, gyroMagnitudeRadSec = 0.2f, timestampMs = 2250L)
        assertEquals(PinchEvent.Click, second)
        assertFalse(detector.isHolding)
    }

    @Test
    fun doublePinchDetector_comboModeSupportsSingleClickAndDoubleHold() {
        val detector = DoublePinchDetector(
            thresholdMs2 = 2.5f,
            mode = PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD
        )

        // Single pinch commits as Click once combo window (> 420ms) elapses
        assertNull(detector.onSampleEvent(3.2f, 0f, 0f, 0.1f, 1000L))
        assertNull(detector.onSampleEvent(0.2f, 0f, 0f, 0.1f, 1100L))
        assertEquals(PinchEvent.Click, detector.onSampleEvent(0.2f, 0f, 0f, 0.1f, 1450L))

        // After cooldown (> 450ms), two quick pinches engage HoldStart, next pinch releases
        assertNull(detector.onSampleEvent(3.2f, 0f, 0f, 0.1f, 2000L))
        assertNull(detector.onSampleEvent(0.1f, 0f, 0f, 0.1f, 2080L))
        assertEquals(PinchEvent.HoldStart, detector.onSampleEvent(3.4f, 0f, 0f, 0.1f, 2220L))
        assertTrue(detector.isHolding)

        assertNull(detector.onSampleEvent(0.1f, 0f, 0f, 0.1f, 2300L))
        assertEquals(PinchEvent.HoldRelease, detector.onSampleEvent(3.4f, 0f, 0f, 0.1f, 2800L))
        assertFalse(detector.isHolding)
    }

    @Test
    fun deviceLinkStateDefaults_areSafeForWatchTileRendering() {
        val state = DeviceLinkState()
        assertNotNull(state.soundMedia)
        assertEquals(-1, state.powerSystem.batteryPercent)
        assertEquals("Unknown", state.display.effectiveResolution)

        val customDisplay = DisplayControlState(
            physicalResolution = "1080x2400",
            overrideResolution = "1920x1080",
            physicalDensity = 420,
            overrideDensity = 320
        )
        assertEquals("1920x1080", customDisplay.effectiveResolution)
        assertEquals(320, customDisplay.effectiveDensity)
    }

    @Test
    fun wearConsoleSurfaceRouting_mapsTileAndLauncherExtras() {
        assertEquals(WearPaneTab.LINK, resolveInitialWearTab("link"))
        assertEquals(WearPaneTab.SETTINGS, resolveInitialWearTab("settings"))
        assertEquals(WearPaneTab.SETTINGS, resolveInitialWearTab("wake_pc"))
        assertEquals(WearPaneTab.DOCK, resolveInitialWearTab("unknown"))

        assertEquals(WearDockSurface.TOUCHPAD, resolveInitialDockSurface("touchpad"))
        assertEquals(WearDockSurface.AIR_MOUSE, resolveInitialDockSurface("air_mouse"))
        assertEquals(WearDockSurface.MEDIA, resolveInitialDockSurface("media"))
        assertEquals(WearDockSurface.SLIDES, resolveInitialDockSurface("slides"))
        assertEquals(WearDockSurface.PICKER, resolveInitialDockSurface(null))

        assertEquals(WearSettingsSection.WAKE_PC, resolveInitialSettingsSection("wake_pc"))
        assertEquals(WearSettingsSection.TILE, resolveInitialSettingsSection("tile"))
        assertEquals(WearSettingsSection.SETTINGS, resolveInitialSettingsSection("settings"))
    }

    @Test
    fun watchSyncSummary_distinguishesPartialSyncFromFullSync() {
        val previous = DeviceLinkState(lastSyncedAtMs = 1234L)
        val partial = summarizeFullWatchSync(
            previous = previous,
            powerRes = Result.success(PowerSystemState(batteryPercent = 80)),
            soundRes = Result.failure(IllegalStateException("timeout")),
            displayRes = Result.success(DisplayControlState()),
            togglesRes = Result.success(QuickTogglesState())
        )
        assertTrue(partial.isPartialSync)
        assertEquals(1234L, partial.lastSyncedAtMs)
        assertEquals("Partial sync (3/4)", partial.syncSummary)
        assertEquals("timeout", partial.lastError)

        val full = summarizeFullWatchSync(
            previous = partial,
            powerRes = Result.success(PowerSystemState(batteryPercent = 80)),
            soundRes = Result.success(SoundMediaState()),
            displayRes = Result.success(DisplayControlState()),
            togglesRes = Result.success(QuickTogglesState())
        )
        assertFalse(full.isPartialSync)
        assertEquals("Synced (4/4)", full.syncSummary)
        assertNull(full.lastError)
        assertTrue(full.lastSyncedAtMs >= 1234L)

        assertTrue(
            formatWatchSyncStatus(
                powerOk = true,
                soundOk = false,
                powerError = null,
                soundError = "RPC err",
                connectedPeerName = "Pixel"
            ).startsWith("Partial sync")
        )
        assertEquals(
            "Synced with phone",
            formatWatchSyncStatus(
                powerOk = true,
                soundOk = true,
                powerError = null,
                soundError = null,
                connectedPeerName = "Pixel"
            )
        )
    }

    @Test
    fun wearDataLayer_nodePriorityAnd4000RecoveryHelpers() {
        val sorted = WearDataLayerTransport.sortNodeCandidates(
            listOf(
                WearNodeCandidate("cloud_only", "Watch Cloud", isNearby = false, hasCapability = true),
                WearNodeCandidate("stale_node", "Old Watch", isNearby = false, hasCapability = false),
                WearNodeCandidate("nearby_nocap", "Nearby Watch", isNearby = true, hasCapability = false),
                WearNodeCandidate("best_node", "Pixel Watch", isNearby = true, hasCapability = true)
            )
        )
        assertEquals(listOf("best_node", "nearby_nocap", "cloud_only", "stale_node"), sorted.map { it.id })

        val api4000 = ApiException(Status(WearableStatusCodes.TARGET_NODE_NOT_CONNECTED, "TARGET_NODE_NOT_CONNECTED"))
        val wrapped4000 = RuntimeException("Execution failed", api4000)
        assertTrue(WearDataLayerTransport.isTargetNodeNotConnectedError(api4000))
        assertTrue(WearDataLayerTransport.isTargetNodeNotConnectedError(wrapped4000))
        assertTrue(WearDataLayerTransport.isTargetNodeNotConnectedError(IllegalStateException("4000: TARGET_NODE_NOT_CONNECTED")))
        assertFalse(WearDataLayerTransport.isTargetNodeNotConnectedError(IllegalStateException("Connection timed out")))
        assertTrue(WearDataLayerTransport.formatWearLinkError(wrapped4000).contains("4000"))

        val peers = listOf(
            DiscoveredLinkPeer("wear:best", "Best", LinkTransportType.WEAR_DATA_LAYER, "best", "ready"),
            DiscoveredLinkPeer("wear:stale", "Stale", LinkTransportType.WEAR_DATA_LAYER, "stale", "cloud")
        )
        assertEquals(listOf("best"), WearDataLayerTransport.chooseRetryNodeIds(peers, "stale"))
        assertEquals(listOf("best", "stale"), WearDataLayerTransport.chooseRetryNodeIds(peers, null))
    }
}
