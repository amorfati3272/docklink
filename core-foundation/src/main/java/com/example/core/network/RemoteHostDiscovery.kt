package com.example.core.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Supported LAN discovery definitions for embedded remote desktop protocols.
 * Combines mDNS (`NsdManager`) service browsing with a fast TCP subnet scan fallback
 * so users never have to type an IP address manually when searching on the same Wi-Fi/LAN.
 */
enum class RemoteDiscoveryService(
    val id: String,
    val label: String,
    val mdnsTypes: List<String>,
    val tcpPorts: List<Int>,
    val defaultPort: Int
) {
    MOONLIGHT(
        id = "moonlight",
        label = "Moonlight",
        mdnsTypes = listOf("_nvstream._tcp."),
        tcpPorts = listOf(47989, 47984),
        defaultPort = 47989
    ),
    RDP(
        id = "rdp",
        label = "RDP",
        mdnsTypes = listOf("_rdp._tcp.", "_msrdp._tcp."),
        tcpPorts = listOf(3389),
        defaultPort = 3389
    ),
    VNC(
        id = "vnc",
        label = "VNC",
        mdnsTypes = listOf("_rfb._tcp."),
        tcpPorts = listOf(5900, 5901),
        defaultPort = 5900
    ),
    STEAM(
        id = "steam",
        label = "Steam Link",
        mdnsTypes = listOf("_steam._tcp.", "_steamlink._tcp."),
        tcpPorts = listOf(27036, 27031),
        defaultPort = 27036
    ),
    RUSTDESK(
        id = "rustdesk",
        label = "RustDesk",
        mdnsTypes = listOf("_rustdesk._tcp."),
        tcpPorts = listOf(21118, 21115),
        defaultPort = 21118
    ),
    NOMACHINE(
        id = "nomachine",
        label = "NoMachine",
        mdnsTypes = listOf("_nx._tcp.", "_nomachine._tcp."),
        tcpPorts = listOf(4000, 4022),
        defaultPort = 4000
    ),
    XPRA(
        id = "xpra",
        label = "Xpra",
        mdnsTypes = listOf("_xpra._tcp."),
        tcpPorts = listOf(14500, 10000),
        defaultPort = 14500
    ),
    SELKIES(
        id = "selkies",
        label = "Selkies",
        mdnsTypes = listOf("_selkies._tcp.", "_http._tcp."),
        tcpPorts = listOf(8080, 8443),
        defaultPort = 8080
    ),
    DESKFLOW(
        id = "deskflow",
        label = "Deskflow",
        mdnsTypes = listOf("_deskflow._tcp.", "_synergy._tcp."),
        tcpPorts = listOf(24800),
        defaultPort = 24800
    );

    companion object {
        fun fromId(id: String?): RemoteDiscoveryService? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class DiscoveredRemoteHost(
    val serviceId: String,
    val hostAddress: String,
    val port: Int,
    val displayName: String,
    val source: String = "LAN"
) {
    fun chipLabel(): String {
        val cleanName = displayName.trim()
        return if (cleanName.isNotBlank() && !cleanName.equals(hostAddress, ignoreCase = true)) {
            "$cleanName · $hostAddress"
        } else {
            hostAddress
        }
    }
}

/**
 * Discovers reachable remote desktop hosts on the local network using mDNS plus
 * a bounded concurrent TCP port scan across the active IPv4 /24 subnet.
 */
class RemoteHostDiscovery(private val context: Context) {

    fun hasLocalNetworkPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 37) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun discover(
        service: RemoteDiscoveryService,
        extraPorts: List<Int> = emptyList(),
        mdnsTimeoutMs: Long = MDNS_TIMEOUT_MS,
        enableSubnetScan: Boolean = true
    ): List<DiscoveredRemoteHost> = withContext(Dispatchers.IO) {
        if (!hasLocalNetworkPermission()) {
            return@withContext emptyList()
        }
        val results = ConcurrentHashMap<String, DiscoveredRemoteHost>()
        val portsToScan = (service.tcpPorts + extraPorts)
            .filter { it in 1..65535 }
            .distinct()

        // 1. mDNS browse across all advertised service types for this protocol
        coroutineScope {
            val mdnsJobs = service.mdnsTypes.map { serviceType ->
                async {
                    browseMdns(
                        service = service,
                        serviceType = serviceType,
                        timeoutMs = mdnsTimeoutMs
                    )
                }
            }
            mdnsJobs.awaitAll().flatten().forEach { host ->
                results[host.hostAddress.lowercase()] = host
            }
        }

        // 2. Fast bounded TCP port scan across local IPv4 /24 subnets (catches hosts without mDNS)
        if (enableSubnetScan && portsToScan.isNotEmpty()) {
            val localAddresses = resolveLocalIpv4Addresses()
            val semaphore = Semaphore(MAX_CONCURRENT_PROBES)
            val candidates = buildSubnetCandidates(localAddresses)
            coroutineScope {
                val jobs = candidates.map { candidateIp ->
                    async {
                        if (results.containsKey(candidateIp.lowercase())) return@async null
                        semaphore.withPermit {
                            val openPort = portsToScan.firstOrNull { port ->
                                probeTcpPort(candidateIp, port, TCP_CONNECT_TIMEOUT_MS)
                            } ?: return@withPermit null
                            val resolvedName = runCatching {
                                val inet = InetAddress.getByName(candidateIp)
                                val hostName = inet.canonicalHostName
                                if (hostName.isNullOrBlank() || hostName == candidateIp) {
                                    candidateIp
                                } else {
                                    hostName.substringBefore('.')
                                }
                            }.getOrDefault(candidateIp)
                            DiscoveredRemoteHost(
                                serviceId = service.id,
                                hostAddress = candidateIp,
                                port = openPort,
                                displayName = resolvedName,
                                source = "LAN"
                            )
                        }
                    }
                }
                jobs.awaitAll().filterNotNull().forEach { host ->
                    results.putIfAbsent(host.hostAddress.lowercase(), host)
                }
            }
        }

        results.values.sortedWith(
            compareBy<DiscoveredRemoteHost> { if (it.source == "mDNS") 0 else 1 }
                .thenBy { it.displayName.lowercase() }
                .thenBy { it.hostAddress }
        )
    }

    private suspend fun browseMdns(
        service: RemoteDiscoveryService,
        serviceType: String,
        timeoutMs: Long
    ): List<DiscoveredRemoteHost> = withContext(Dispatchers.IO) {
        val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return@withContext emptyList()
        val found = ConcurrentHashMap<String, DiscoveredRemoteHost>()
        val pendingNames = ConcurrentHashMap.newKeySet<String>()
        val resolveMutex = Mutex()
        val normalizedType = serviceType.trimEnd('.').lowercase()

        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<List<DiscoveredRemoteHost>> { cont ->
                val stopped = AtomicBoolean(false)
                var discoveryListener: NsdManager.DiscoveryListener? = null

                fun stopQuietly() {
                    if (stopped.compareAndSet(false, true)) {
                        discoveryListener?.let { listener ->
                            runCatching { nsd.stopServiceDiscovery(listener) }
                        }
                    }
                }

                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String) = Unit

                    override fun onServiceFound(info: NsdServiceInfo) {
                        val name = info.serviceName ?: return
                        val foundType = info.serviceType.orEmpty().trimEnd('.').lowercase()
                        if (!foundType.contains(normalizedType)) return
                        // For generic _http._tcp. browsing (Selkies), filter by keyword to reduce noise.
                        if (normalizedType == "_http._tcp" &&
                            !name.contains("selkies", ignoreCase = true) &&
                            !name.contains("webrtc", ignoreCase = true) &&
                            !name.contains("desktop", ignoreCase = true)
                        ) {
                            return
                        }
                        if (!pendingNames.add(name)) return
                        resolveServiceSafely(nsd, service, info, resolveMutex) { host ->
                            if (host != null && host.hostAddress.isNotBlank()) {
                                found[host.hostAddress.lowercase()] = host
                            }
                        }
                    }

                    override fun onServiceLost(info: NsdServiceInfo) = Unit

                    override fun onDiscoveryStopped(type: String) {
                        if (cont.isActive) cont.resume(found.values.toList())
                    }

                    override fun onStartDiscoveryFailed(type: String, errorCode: Int) {
                        stopQuietly()
                        if (cont.isActive) cont.resume(found.values.toList())
                    }

                    override fun onStopDiscoveryFailed(type: String, errorCode: Int) {
                        if (cont.isActive) cont.resume(found.values.toList())
                    }
                }
                discoveryListener = listener
                cont.invokeOnCancellation { stopQuietly() }

                try {
                    nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                } catch (_: Throwable) {
                    stopQuietly()
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        }
        found.values.toList()
    }

    private fun resolveServiceSafely(
        nsd: NsdManager,
        service: RemoteDiscoveryService,
        serviceInfo: NsdServiceInfo,
        resolveMutex: Mutex,
        onResult: (DiscoveredRemoteHost?) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val executor = Executor { command -> Thread(command).start() }
            val callback = object : NsdManager.ServiceInfoCallback {
                private val done = AtomicBoolean(false)

                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    if (done.compareAndSet(false, true)) onResult(null)
                }

                override fun onServiceUpdated(updated: NsdServiceInfo) {
                    if (!done.compareAndSet(false, true)) return
                    runCatching { nsd.unregisterServiceInfoCallback(this) }
                    val ip = updated.hostAddresses
                        .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }?.hostAddress
                        ?: updated.hostAddresses.firstOrNull { !it.isLoopbackAddress }?.hostAddress
                    val port = updated.port.takeIf { it in 1..65535 } ?: service.defaultPort
                    val name = updated.serviceName.orEmpty().trim().ifBlank { ip.orEmpty() }
                    onResult(
                        ip?.takeIf { it.isNotBlank() }?.let {
                            DiscoveredRemoteHost(
                                serviceId = service.id,
                                hostAddress = it,
                                port = port,
                                displayName = name,
                                source = "mDNS"
                            )
                        }
                    )
                }

                override fun onServiceLost() {
                    if (done.compareAndSet(false, true)) {
                        runCatching { nsd.unregisterServiceInfoCallback(this) }
                        onResult(null)
                    }
                }

                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            runCatching { nsd.registerServiceInfoCallback(serviceInfo, executor, callback) }
                .onFailure { onResult(null) }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    onResult(null)
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val ip = info.host?.hostAddress.orEmpty()
                    val port = info.port.takeIf { it in 1..65535 } ?: service.defaultPort
                    val name = info.serviceName.orEmpty().trim().ifBlank { ip }
                    onResult(
                        ip.takeIf { it.isNotBlank() }?.let {
                            DiscoveredRemoteHost(
                                serviceId = service.id,
                                hostAddress = it,
                                port = port,
                                displayName = name,
                                source = "mDNS"
                            )
                        }
                    )
                }
            }
            synchronized(resolveMutex) {
                runCatching {
                    @Suppress("DEPRECATION")
                    nsd.resolveService(serviceInfo, listener)
                }.onFailure { onResult(null) }
            }
        }
    }

    private fun resolveLocalIpv4Addresses(): List<String> = runCatching {
        val result = mutableListOf<String>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val ifaceName = iface.name.orEmpty().lowercase()
            if (ifaceName.startsWith("tun") || ifaceName.startsWith("tap") ||
                ifaceName.startsWith("wg") || ifaceName.startsWith("rmnet") ||
                ifaceName.startsWith("ccmni") || ifaceName.startsWith("pdp")
            ) {
                continue
            }
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    addr.hostAddress?.let { result.add(it) }
                }
            }
        }
        result.distinct()
    }.getOrDefault(emptyList())

    internal fun buildSubnetCandidates(localAddresses: List<String>): List<String> {
        val selfSet = localAddresses.toSet()
        val prefixes = localAddresses.mapNotNull { ip ->
            val parts = ip.split('.')
            if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
                "${parts[0]}.${parts[1]}.${parts[2]}"
            } else {
                null
            }
        }.distinct()
        val out = LinkedHashSet<String>()
        for (prefix in prefixes) {
            for (lastOctet in 1..254) {
                val candidate = "$prefix.$lastOctet"
                if (candidate !in selfSet) out.add(candidate)
            }
        }
        return out.toList()
    }

    private fun probeTcpPort(host: String, port: Int, timeoutMs: Int): Boolean =
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        }.getOrDefault(false)

    companion object {
        const val MDNS_TIMEOUT_MS = 2_400L
        private const val TCP_CONNECT_TIMEOUT_MS = 180
        private const val MAX_CONCURRENT_PROBES = 36
    }
}
