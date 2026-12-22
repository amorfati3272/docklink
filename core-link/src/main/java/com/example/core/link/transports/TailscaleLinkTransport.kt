package com.example.core.link.transports

import com.example.core.network.NetworkInspector
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Tailscale Mesh long-distance remote control discovery & reachability engine.
 * Probes saved Tailscale (100.64.0.0/10 / *.ts.net) peers and custom Tailscale hosts
 * on DockLink's P2P Link port ([LINK_TCP_PORT]) so long-distance Link works across any network.
 */
class TailscaleLinkTransport(
    private val networkInspector: NetworkInspector
) {
    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    private val customHosts = LinkedHashMap<String, String>() // host -> label

    fun addManualPeer(host: String, label: String = "") {
        val clean = host.trim()
        if (clean.isBlank()) return
        customHosts[clean] = label.trim().ifBlank { clean }
    }

    fun isTailscaleHost(host: String): Boolean {
        val clean = host.trim().lowercase()
        return networkInspector.isTailscaleAddress(clean) || clean.endsWith(".ts.net")
    }

    suspend fun refreshTailscalePeers(
        savedDevices: List<TargetDeviceEntity>,
        extraPeerHosts: List<Pair<String, String>> = emptyList()
    ): List<DiscoveredLinkPeer> = withContext(Dispatchers.IO) {
        val net = networkInspector.readSnapshot()
        val candidates = linkedMapOf<String, String>()

        savedDevices.filter { it.host.isNotBlank() }.forEach { dev ->
            val h = dev.host.trim()
            if (isTailscaleHost(h) || h.startsWith("10.")) {
                candidates[h] = dev.name
            }
        }
        extraPeerHosts.filter { (ip, _) -> ip.isNotBlank() }.forEach { (ip, name) ->
            val h = ip.trim()
            candidates.putIfAbsent(h, name.ifBlank { h })
        }
        customHosts.forEach { (host, label) ->
            candidates.putIfAbsent(host, label)
        }

        val resolved = coroutineScope {
            candidates.entries.map { (host, label) ->
                async {
                    val rtt = networkInspector.probeTcpPort(host, LINK_TCP_PORT, timeoutMs = 1_400)
                    val isSelf = host == net.tailscaleIp || host == net.lanIp
                    if (isSelf) return@async null
                    val netTag = when {
                        isTailscaleHost(host) -> "Tailnet"
                        host.startsWith("10.") -> "VPN/LAN"
                        else -> "LAN"
                    }
                    DiscoveredLinkPeer(
                        id = "wifi:$host:$LINK_TCP_PORT",
                        name = label,
                        transport = LinkTransportType.WIFI_MDNS,
                        address = "$host:$LINK_TCP_PORT",
                        detail = if (rtt != null) {
                            "$netTag • $host (${rtt}ms · TLS)"
                        } else {
                            "$netTag • $host (Saved)"
                        },
                        isPlayServicesFree = true,
                        rttMs = rtt
                    )
                }
            }.awaitAll().filterNotNull()
        }.sortedWith(compareBy<DiscoveredLinkPeer> { it.rttMs == null }.thenBy { it.rttMs ?: Long.MAX_VALUE })

        _peers.value = resolved
        resolved
    }
}
