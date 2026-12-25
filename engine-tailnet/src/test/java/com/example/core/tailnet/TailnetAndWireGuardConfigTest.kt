package com.example.core.tailnet

import com.example.core.network.NetworkEndpointUtils
import com.example.core.wireguard.EmbeddedWireGuardConfig
import com.example.core.wireguard.EmbeddedWireGuardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TailnetAndWireGuardConfigTest {

    @Test
    fun embeddedTailnetState_localProxyRuleMatchesConnectionState() {
        assertNull(EmbeddedTailnetState().localProxyRule)
        assertNull(EmbeddedTailnetState(isConnected = true, localBridgePort = 0).localProxyRule)
        assertNull(EmbeddedTailnetState(isConnected = false, localBridgePort = 1055, upstreamProxyActive = true).localProxyRule)
        // Local listener alone without upstream proxy or native tsnet must not advertise an active proxy rule
        assertNull(EmbeddedTailnetState(isConnected = true, localBridgePort = 41234, localProxyAvailable = true).localProxyRule)
        assertEquals(
            "127.0.0.1:41234",
            EmbeddedTailnetState(isConnected = true, localBridgePort = 41234, upstreamProxyActive = true).localProxyRule
        )
        assertEquals(
            "127.0.0.1:41234",
            EmbeddedTailnetState(isConnected = true, localBridgePort = 41234, hasNativeTsnet = true).localProxyRule
        )
    }

    @Test
    fun embeddedTailnetConfig_defaultsAreValid() {
        val cfg = EmbeddedTailnetConfig()
        assertEquals("https://controlplane.tailscale.com", cfg.controlUrl)
        assertEquals("127.0.0.1:1055", cfg.upstreamProxyAddress)
        assertTrue(cfg.acceptDns)
        assertTrue(cfg.bypassLocalLan)
        assertEquals(1280, cfg.mtu)
    }

    @Test
    fun embeddedWireGuardConfig_generatesValidWgQuickIniAndClampsMtu() {
        val cfg = EmbeddedWireGuardConfig(
            endpoint = "vpn.example.net:51820",
            peerPublicKey = "peerPubKey123=",
            privateKey = "privKey456=",
            presharedKey = "psk789=",
            tunnelIp = "10.10.0.5",
            allowedIps = "10.10.0.0/24, 192.168.50.0/24",
            dnsServers = "9.9.9.9",
            persistentKeepaliveSec = 25,
            mtu = 9000 // Should clamp to 1500
        )
        val ini = cfg.toWgQuickConfig()
        assertTrue(ini.contains("[Interface]"))
        assertTrue(ini.contains("Address = 10.10.0.5/32"))
        assertTrue(ini.contains("PrivateKey = privKey456="))
        assertTrue(ini.contains("DNS = 9.9.9.9"))
        assertTrue(ini.contains("MTU = 1500"))
        assertTrue(ini.contains("[Peer]"))
        assertTrue(ini.contains("PublicKey = peerPubKey123="))
        assertTrue(ini.contains("PresharedKey = psk789="))
        assertTrue(ini.contains("Endpoint = vpn.example.net:51820"))
        assertTrue(ini.contains("AllowedIPs = 10.10.0.0/24, 192.168.50.0/24"))
        assertTrue(ini.contains("PersistentKeepalive = 25"))
    }

    @Test
    fun embeddedWireGuardConfig_handlesBlankFallbacksAndMinMtu() {
        val cfg = EmbeddedWireGuardConfig(
            tunnelIp = "",
            allowedIps = "",
            presharedKey = "",
            persistentKeepaliveSec = 0,
            mtu = 500 // Should clamp to 1100
        )
        val ini = cfg.toWgQuickConfig()
        assertTrue(ini.contains("Address = 10.8.0.2/32"))
        assertTrue(ini.contains("AllowedIPs = 0.0.0.0/0"))
        assertTrue(ini.contains("MTU = 1100"))
        assertFalse(ini.contains("PresharedKey"))
        assertFalse(ini.contains("PersistentKeepalive"))

        assertNull(EmbeddedWireGuardState().localProxyRule)
        assertEquals(
            "127.0.0.1:45180",
            EmbeddedWireGuardState(isConnected = true, localBridgePort = 45180).localProxyRule
        )
    }

    @Test
    fun networkEndpointUtils_parsesTailnetAndWireGuardEndpoints() {
        assertEquals("127.0.0.1" to 1055, NetworkEndpointUtils.parseHostPort("socks5://127.0.0.1:1055", 1080))
        assertEquals("my-pc.ts.net" to 51820, NetworkEndpointUtils.parseHostPort("my-pc.ts.net", 51820))
        assertEquals("fd7a:115c:a1e0::1" to 1055, NetworkEndpointUtils.parseHostPort("[fd7a:115c:a1e0::1]:1055", 1080))
        assertEquals("100.64.0.10", NetworkEndpointUtils.sanitizeHost("https://100.64.0.10:8443/ui"))
    }

    @Test
    fun tailnetAndWireGuard_smokeChecksHeadscaleFlagKeyDerivationAndVpnProxyState() {
        // Default controlplane (with or without trailing slash) is Tailscale, custom controlUrl is Headscale
        assertFalse(EmbeddedTailnetConfig(controlUrl = "https://controlplane.tailscale.com/").isHeadscale)
        assertTrue(EmbeddedTailnetConfig(controlUrl = "https://hs.docklink.internal:8443").isHeadscale)

        // VPN tunnel active flag exposes localProxyRule and active transport cleanly
        val vpnState = EmbeddedTailnetState(
            isConnected = true,
            localBridgePort = 41890,
            vpnTunnelActive = true,
            isHeadscaleControl = true
        )
        assertTrue(vpnState.hasActiveTailnetTransport)
        assertEquals("127.0.0.1:41890", vpnState.localProxyRule)

        // WireGuard key generation & validation smoke check
        val (priv, pub) = com.example.core.vpn.WireGuardKeyUtils.generateKeyPair()
        assertTrue(com.example.core.vpn.WireGuardKeyUtils.isValidKey(priv))
        assertTrue(com.example.core.vpn.WireGuardKeyUtils.isValidKey(pub))
        assertFalse(com.example.core.vpn.WireGuardKeyUtils.isValidKey("not-a-valid-wg-key"))
        val wgCfg = EmbeddedWireGuardConfig(privateKey = priv, peerPublicKey = pub, endpoint = "198.51.100.10:51820")
        assertEquals(pub, wgCfg.derivedPublicKey())
    }
}
