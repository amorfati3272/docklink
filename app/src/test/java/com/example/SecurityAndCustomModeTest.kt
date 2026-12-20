package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.model.CustomDockMode
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class SecurityAndCustomModeTest {

    @Test
    fun isPrivateOrLocalHost_allowsPrivateLanTailscaleAndLocalhost() {
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("127.0.0.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("localhost"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("192.168.1.42"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("10.0.0.5"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("172.16.4.9"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("100.64.12.34"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("100.127.255.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("my-nas.local"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("dock-pc.tailnet.ts.net"))
    }

    @Test
    fun isPrivateOrLocalHost_rejectsPublicHosts() {
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("example.com"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("8.8.8.8"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("172.32.0.1"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("100.63.255.255"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost(""))
    }

    @Test
    fun linkSecurityPolicy_rateLimitsAfterFiveFailedAttemptsAndTrustsVerifiedPeers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val policy = LinkSecurityPolicy(context)
        policy.updateAuthToken("654321")
        policy.clearTrustedPeers()

        val attackerIp = "192.168.1.99"
        val baseTime = 1_000_000L
        repeat(4) { attempt ->
            val res = policy.verifyToken("000000", attackerIp, nowMs = baseTime + attempt)
            assertTrue("Expected Rejected before 5th attempt", res is LinkSecurityPolicy.AuthCheckResult.Rejected)
        }
        val fifth = policy.verifyToken("000000", attackerIp, nowMs = baseTime + 5)
        assertTrue("5th failure should trigger lockout", fifth is LinkSecurityPolicy.AuthCheckResult.LockedOut)
        assertTrue(
            "Locked IP should report remaining lockout",
            policy.remainingLockoutSeconds(attackerIp, nowMs = baseTime + 10) > 0
        )

        // After 61s lockout expires, valid PIN succeeds
        val afterLockout = policy.verifyToken("654321", attackerIp, nowMs = baseTime + 65_000L)
        assertEquals(LinkSecurityPolicy.AuthCheckResult.Allowed, afterLockout)

        assertFalse(policy.isTrustedPeer("peer-alpha"))
        policy.markPeerTrusted("peer-alpha")
        assertTrue(policy.isTrustedPeer("peer-alpha"))

        val pass = policy.getOrCreateHotspotPassphrase()
        assertTrue("Generated passphrase should be >= 12 chars", pass.length >= 12)
        assertFalse("Passphrase must not be hardcoded docklink1234", pass == "docklink1234")
    }

    @Test
    fun autoFps_formatsLabelAndOmitsMaxFpsFlag() {
        assertEquals("Auto", StreamConfig.formatFpsLabel(0))
        assertEquals("Auto", StreamConfig.formatFpsChipLabel(0))
        assertEquals("60fps", StreamConfig.formatFpsLabel(60))
        assertTrue(StreamConfig.FPS_PRESETS.first() == 0)

        val autoCfg = StreamConfig(mode = RemoteMode.VIRTUAL_DISPLAY, maxFps = 0)
        val cmd = autoCfg.buildScrcpyCommand("192.168.1.42:5555")
        assertFalse("Auto FPS must omit --max-fps", cmd.contains("--max-fps="))

        val fixedCfg = StreamConfig(mode = RemoteMode.VIRTUAL_DISPLAY, maxFps = 90)
        val fixedCmd = fixedCfg.buildScrcpyCommand("192.168.1.42:5555")
        assertTrue(fixedCmd.contains("--max-fps=90"))
    }

    @Test
    fun customDockMode_roundTripsJsonAndAppliesToStreamConfig() {
        val original = listOf(
            CustomDockMode(
                id = "cmode_couch",
                name = "Couch 4K",
                iconKey = "tv",
                emoji = "🛋️",
                baseModeId = RemoteMode.VIRTUAL_DISPLAY.id,
                resolutionTierId = ResolutionTier.P2160.id,
                maxFps = 0,
                bitrateMbps = 20f,
                pinToDockDeck = true
            ),
            CustomDockMode(
                id = "cmode_retro",
                name = "Retro 120",
                iconKey = "gamepad",
                emoji = "",
                baseModeId = RemoteMode.GAME_MODE.id,
                resolutionTierId = ResolutionTier.P720.id,
                maxFps = 120,
                bitrateMbps = 0f,
                pinToDockDeck = false
            )
        )

        val raw = CustomDockMode.serializeList(original)
        val restored = CustomDockMode.deserializeList(raw)
        assertEquals(2, restored.size)
        assertEquals("Couch 4K", restored[0].name)
        assertTrue(restored[0].usesEmoji)
        assertEquals("🛋️", restored[0].emoji)
        assertEquals(0, restored[0].maxFps)
        assertTrue(restored[0].pinToDockDeck)

        assertFalse(restored[1].usesEmoji)
        assertEquals("gamepad", restored[1].iconKey)
        assertEquals(120, restored[1].maxFps)
        assertFalse(restored[1].pinToDockDeck)

        val applied = restored[0].applyTo(StreamConfig())
        assertEquals(RemoteMode.VIRTUAL_DISPLAY, applied.mode)
        assertEquals(ResolutionTier.P2160, applied.resolutionTier)
        assertEquals(0, applied.maxFps)
        assertEquals(20f, applied.bitrateMbps, 0.01f)
    }
}
