package com.example.core.tailnet

enum class TailnetEffectiveSource(val label: String) {
    TAILSCALE_APP("Tailscale App"),
    EMBEDDED_ACTIVE("Embedded Active"),
    EMBEDDED_READY("Embedded Ready"),
    INSTALL_NEEDED("Not Connected")
}

data class EmbeddedTailnetConfig(
    val controlUrl: String = DEFAULT_CONTROL_URL,
    val hostname: String = "docklink-android",
    val authKey: String = "",
    val upstreamProxyAddress: String = "127.0.0.1:1055",
    val useBuiltInBrowserForTailnet: Boolean = true,
    val acceptDns: Boolean = true,
    val acceptRoutes: Boolean = true,
    val exitNode: String = "",
    val advertiseRoutes: String = "",
    val bypassLocalLan: Boolean = true,
    val mtu: Int = 1280
) {
    val isHeadscale: Boolean
        get() {
            val clean = controlUrl.trim().trimEnd('/')
            return clean.isNotBlank() && !clean.equals(DEFAULT_CONTROL_URL, ignoreCase = true)
        }

    companion object {
        const val DEFAULT_CONTROL_URL = "https://controlplane.tailscale.com"
        const val DEFAULT_HEADSCALE_HINT = "https://hs.example.com"
    }
}

data class TailnetPeerInfo(
    val id: Long = 0L,
    val hostname: String = "",
    val dnsName: String = "",
    val tailnetIp: String = "",
    val nodeKeyHex: String = "",
    val allowedIps: List<String> = emptyList(),
    val endpoints: List<String> = emptyList(),
    val derpRegion: String = "",
    val isOnline: Boolean = false,
    val isExitNodeOption: Boolean = false
)

data class TailnetControlRegistrationResult(
    val machineAuthorized: Boolean = false,
    val authUrl: String = "",
    val error: String = "",
    val userLogin: String = ""
)

data class TailnetControlMapSnapshot(
    val nodeIpV4: String = "",
    val nodeIpV6: String = "",
    val assignedAddresses: List<String> = emptyList(),
    val magicDnsName: String = "",
    val magicDnsSuffix: String = "",
    val dnsServers: List<String> = emptyList(),
    val peers: List<TailnetPeerInfo> = emptyList(),
    val derpRegions: Map<Int, String> = emptyMap()
)

data class EmbeddedTailnetState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val localBridgePort: Int = 0,
    val localProxyAvailable: Boolean = false,
    val upstreamProxyActive: Boolean = false,
    val hasNativeTsnet: Boolean = false,
    val vpnTunnelActive: Boolean = false,
    val handshakeEstablished: Boolean = false,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val controlPlaneReachable: Boolean = false,
    val controlLatencyMs: Long? = null,
    val isHeadscaleControl: Boolean = false,
    val assignedLabel: String = "",
    val nodeIpV4: String = "",
    val nodeIpV6: String = "",
    val magicDnsName: String = "",
    val magicDnsSuffix: String = "",
    val machineKeyPublic: String = "",
    val nodeKeyPublic: String = "",
    val pendingAuthUrl: String = "",
    val tailnetPeers: List<TailnetPeerInfo> = emptyList(),
    val derpRegionCount: Int = 0,
    val acceptDnsActive: Boolean = true,
    val acceptRoutesActive: Boolean = true,
    val bypassLocalLanActive: Boolean = true,
    val activeExitNode: String = "",
    val activeAdvertiseRoutes: String = "",
    val effectiveMtu: Int = 1280,
    val statusDetail: String = "Disconnected",
    val error: String? = null
) {
    val hasActiveTailnetTransport: Boolean
        get() = vpnTunnelActive || hasNativeTsnet || upstreamProxyActive

    val localProxyRule: String?
        get() = if (isConnected && localBridgePort in 1..65535 && (hasNativeTsnet || upstreamProxyActive || vpnTunnelActive)) {
            "127.0.0.1:$localBridgePort"
        } else {
            null
        }
}
