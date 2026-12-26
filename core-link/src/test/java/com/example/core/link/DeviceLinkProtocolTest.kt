package com.example.core.link

import com.example.core.link.transports.DOCKLINK_RFCOMM_UUID
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LINK_MDNS_SERVICE_TYPE
import com.example.core.link.transports.LINK_TCP_PORT
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.NEARBY_SERVICE_ID
import com.example.core.link.transports.TransportLinkStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLinkProtocolTest {

    @Test
    fun linkSecurityPolicy_classifiesPrivateLocalAndPublicHosts() {
        // Loopback, mDNS, Tailscale MagicDNS
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("localhost"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("127.0.0.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("::1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("workstation.local"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("nas.lan"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("gaming-pc.tailnet.ts.net"))

        // RFC 1918 + link-local + Tailscale CGNAT 100.64.0.0/10
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("10.0.0.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("192.168.1.42"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("172.16.0.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("172.31.255.254"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("169.254.10.20"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("100.64.0.1"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("100.127.255.254"))
        assertTrue(LinkSecurityPolicy.isPrivateOrLocalHost("[fd7a:115c:a1e0::1]"))

        // Public hosts must NOT be treated as private/local
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost(""))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("8.8.8.8"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("1.1.1.1"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("172.15.0.1"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("172.32.0.1"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("100.63.255.255"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("100.128.0.1"))
        assertFalse(LinkSecurityPolicy.isPrivateOrLocalHost("example.com"))
    }

    @Test
    fun linkSecurityPolicy_pinGenerationAndDestructiveOpAllowlist() {
        repeat(20) {
            val pin = LinkSecurityPolicy.generateSixDigitPin()
            assertEquals(6, pin.length)
            assertTrue(pin.all { it.isDigit() })
            assertTrue(pin.toInt() in 100_000..999_999)
        }
        assertTrue("reboot" in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS)
        assertTrue("shutdown" in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS)
        assertTrue("uninstall_app" in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS)
        assertTrue("clear_data" in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS)
        assertFalse("ping" in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS)
    }

    @Test
    fun linkTransportType_fromIdAndCycleOrder() {
        assertEquals(LinkTransportType.AUTO, LinkTransportType.fromId("auto"))
        assertEquals(LinkTransportType.AUTO, LinkTransportType.fromId("unknown_transport"))
        assertEquals(LinkTransportType.AUTO, LinkTransportType.fromId(null))
        assertEquals(LinkTransportType.WIFI_MDNS, LinkTransportType.fromId("wifi_mdns"))
        // Legacy IDs map cleanly to Wi-Fi mDNS
        assertEquals(LinkTransportType.WIFI_MDNS, LinkTransportType.fromId("docklink"))
        assertEquals(LinkTransportType.WIFI_MDNS, LinkTransportType.fromId("tailscale"))
        assertEquals(LinkTransportType.BT_RFCOMM, LinkTransportType.fromId("rfcomm"))
        assertEquals(LinkTransportType.WEAR_DATA_LAYER, LinkTransportType.fromId("wear"))
        assertEquals(LinkTransportType.WIRELESS_ADB, LinkTransportType.fromId("adb"))

        assertEquals(
            listOf(
                LinkTransportType.AUTO,
                LinkTransportType.NEARBY,
                LinkTransportType.WIFI_MDNS,
                LinkTransportType.BT_RFCOMM,
                LinkTransportType.WIRELESS_ADB
            ),
            LinkTransportType.cycleOrder
        )
        assertEquals(38765, LINK_TCP_PORT)
        assertEquals("_docklink-link._tcp.", LINK_MDNS_SERVICE_TYPE)
        assertEquals("com.example.docklink.link", NEARBY_SERVICE_ID)
        assertEquals("8d2c6a90-4b3e-4d5a-9c84-5b6e2f1a9042", DOCKLINK_RFCOMM_UUID.toString())
    }

    @Test
    fun linkTransportState_directPeerConnectedSemantics() {
        val peer = DiscoveredLinkPeer(
            id = "mdns:1",
            name = "Pixel Tablet",
            transport = LinkTransportType.WIFI_MDNS,
            address = "192.168.1.25:38765",
            detail = "LAN TLS",
            isPlayServicesFree = true
        )
        assertFalse(LinkTransportState().isDirectPeerConnected)
        assertFalse(
            LinkTransportState(
                activeTransport = LinkTransportType.WIRELESS_ADB,
                connectedPeer = peer,
                status = TransportLinkStatus.CONNECTED
            ).isDirectPeerConnected
        )
        assertTrue(
            LinkTransportState(
                activeTransport = LinkTransportType.WIFI_MDNS,
                connectedPeer = peer,
                status = TransportLinkStatus.CONNECTED
            ).isDirectPeerConnected
        )
    }

    @Test
    fun deviceLinkEnumsAndMediaSessionInfo_roundTripCorrectly() {
        assertEquals(RingerMode.SILENT, RingerMode.fromInt(0))
        assertEquals(RingerMode.VIBRATE, RingerMode.fromInt(1))
        assertEquals(RingerMode.NORMAL, RingerMode.fromInt(99))

        assertEquals(DndMode.OFF, DndMode.fromZenInt(0))
        assertEquals(DndMode.PRIORITY, DndMode.fromZenInt(1))
        assertEquals(DndMode.SILENCE, DndMode.fromZenInt(2))
        assertEquals(DndMode.ALARMS, DndMode.fromZenInt(3))
        assertEquals(DndMode.OFF, DndMode.fromZenInt(-1))

        assertEquals(ForcedOrientation.LANDSCAPE, ForcedOrientation.fromInt(1))
        assertEquals(ForcedOrientation.PORTRAIT, ForcedOrientation.fromInt(42))

        assertEquals(ThermalThrottleStatus.SEVERE, ThermalThrottleStatus.fromLevel(3))
        assertEquals(ThermalThrottleStatus.UNKNOWN, ThermalThrottleStatus.fromLevel(99))

        assertFalse(MediaSessionInfo().hasActiveTrack)
        assertTrue(MediaSessionInfo(title = "Track A").hasActiveTrack)
        assertTrue(MediaSessionInfo(packageName = "com.spotify.music").hasActiveTrack)
    }

    @Test
    fun linkDisplayPresetHelper_selectsTargetAppropriatePresets() {
        assertEquals(
            LinkDisplayFormFactor.WATCH,
            LinkDisplayPresetHelper.detectFormFactor("454x454")
        )
        assertEquals(
            LinkDisplayFormFactor.WATCH,
            LinkDisplayPresetHelper.detectFormFactor("1080x2400", isWatchHint = true)
        )
        assertEquals(
            LinkDisplayFormFactor.TV,
            LinkDisplayPresetHelper.detectFormFactor("1920x1080")
        )
        assertEquals(
            LinkDisplayFormFactor.TV,
            LinkDisplayPresetHelper.detectFormFactor("", isTvHint = true)
        )
        assertEquals(
            LinkDisplayFormFactor.PHONE,
            LinkDisplayPresetHelper.detectFormFactor("1080x2400")
        )

        assertTrue(LinkDisplayPresetHelper.presetsFor(LinkDisplayFormFactor.WATCH).isEmpty())
        assertTrue(
            LinkDisplayPresetHelper.presetsFor(LinkDisplayFormFactor.TV)
                .any { it.resolution == "3840x2160" }
        )
        assertTrue(
            LinkDisplayPresetHelper.presetsFor(LinkDisplayFormFactor.PHONE)
                .any { it.resolution == "1080x2400" }
        )
    }

    @Test
    fun linkScreenshotPreview_equalityUsesContentBytes() {
        val a = LinkScreenshotPreview("shot.png", byteArrayOf(1, 2, 3), "/sdcard/shot.png", 100L)
        val b = LinkScreenshotPreview("shot.png", byteArrayOf(1, 2, 3), "/sdcard/shot.png", 100L)
        val c = LinkScreenshotPreview("shot.png", byteArrayOf(9, 2, 3), "/sdcard/shot.png", 100L)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertFalse(a == c)
    }
}
