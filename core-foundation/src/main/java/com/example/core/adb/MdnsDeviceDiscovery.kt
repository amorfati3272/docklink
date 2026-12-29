package com.example.core.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.core.model.DiscoveredAdbService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.NetworkInterface
import kotlin.coroutines.resume

/**
 * Discovers Wireless Debugging ADB services on the local network using Android NsdManager (mDNS):
 * - _adb-tls-connect._tcp. (Android 11+ Wireless Debugging connect port)
 * - _adb-tls-pairing._tcp. (Android 11+ Wireless Debugging pairing port)
 * - _adb._tcp. (ADB over TCP/IP 5555)
 *
 * Uses a serialized resolve queue so simultaneous NsdManager discoveries never drop with
 * FAILURE_ALREADY_ACTIVE, and supports one-shot host port lookups for dynamic port recovery.
 */
class MdnsDeviceDiscovery(context: Context) {

    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var multicastLock: WifiManager.MulticastLock? = null
    private val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val resolveQueue = Channel<Pair<NsdServiceInfo, String>>(Channel.UNLIMITED)

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<DiscoveredAdbService>>(emptyList())
    val discoveredServices: StateFlow<List<DiscoveredAdbService>> = _discoveredServices.asStateFlow()

    init {
        // Process NsdManager.resolveService sequentially to avoid FAILURE_ALREADY_ACTIVE drops
        scope.launch {
            for ((serviceInfo, serviceType) in resolveQueue) {
                val manager = nsdManager ?: continue
                withTimeoutOrNull(2_500L) {
                    resolveSingleService(manager, serviceInfo, serviceType)
                }
            }
        }
    }

    fun startDiscovery() {
        val manager = nsdManager ?: return
        if (_isScanning.value) return

        _discoveredServices.value = emptyList()
        _isScanning.value = true

        runCatching {
            val lock = wifiManager?.createMulticastLock("DockLinkMdnsLock")
            lock?.setReferenceCounted(true)
            lock?.acquire()
            multicastLock = lock
        }

        val serviceTypes = listOf(
            SERVICE_ADB_TLS_CONNECT,
            SERVICE_ADB_TLS_PAIRING,
            SERVICE_ADB_TCP
        )

        serviceTypes.forEach { type ->
            val listener = createListener(manager, type)
            activeListeners += listener
            runCatching {
                manager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager
        activeListeners.forEach { listener ->
            runCatching { manager?.stopServiceDiscovery(listener) }
        }
        activeListeners.clear()
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
        _isScanning.value = false
    }

    /**
     * Resolves the latest Wireless Debugging connect port (`_adb-tls-connect._tcp.` or `_adb._tcp.`)
     * for [host] via mDNS. Used when Android 11+ rotates a target's connect port after reboot/Wi-Fi toggle.
     */
    suspend fun discoverConnectPortForHost(host: String, timeoutMs: Long = 3_500L): Int? {
        val cleanHost = host.trim()
        if (cleanHost.isBlank() || nsdManager == null) return null

        val cached = _discoveredServices.value
            .firstOrNull { !it.isPairingService && it.host == cleanHost && it.port in 1..65535 }
        if (cached != null) return cached.port

        val wasAlreadyScanning = _isScanning.value
        if (!wasAlreadyScanning) {
            startDiscovery()
        }
        return try {
            withTimeoutOrNull(timeoutMs) {
                _discoveredServices.firstOrNull { list ->
                    list.any { !it.isPairingService && it.host == cleanHost && it.port in 1..65535 }
                }?.firstOrNull { !it.isPairingService && it.host == cleanHost && it.port in 1..65535 }?.port
            }
        } finally {
            if (!wasAlreadyScanning) {
                stopDiscovery()
            }
        }
    }

    /**
     * Discovers this device's own Wireless Debugging connect port (`_adb-tls-connect._tcp.` or
     * `_adb._tcp.`) by matching mDNS responses against every local network interface IP
     * (IPv4, IPv6 without zone suffix, and loopback), mirroring Shizuku Next's local discovery.
     */
    suspend fun discoverLocalConnectPort(timeoutMs: Long = 3_500L): Int? {
        if (nsdManager == null) return null
        val localIps = resolveAllLocalAddresses()
        fun matchesLocal(svc: DiscoveredAdbService): Boolean {
            if (svc.isPairingService || svc.port !in 1..65535) return false
            val normalized = svc.host.substringBefore('%').trim().lowercase()
            return normalized in localIps || normalized == "127.0.0.1" || normalized == "::1" || normalized == "localhost"
        }

        _discoveredServices.value.firstOrNull { matchesLocal(it) && it.serviceType == SERVICE_ADB_TLS_CONNECT }?.let {
            return it.port
        }
        _discoveredServices.value.firstOrNull(::matchesLocal)?.let {
            return it.port
        }

        val wasAlreadyScanning = _isScanning.value
        if (!wasAlreadyScanning) {
            startDiscovery()
        }
        return try {
            withTimeoutOrNull(timeoutMs) {
                _discoveredServices.firstOrNull { list ->
                    list.any(::matchesLocal)
                }?.let { list ->
                    list.firstOrNull { matchesLocal(it) && it.serviceType == SERVICE_ADB_TLS_CONNECT }?.port
                        ?: list.firstOrNull(::matchesLocal)?.port
                }
            }
        } finally {
            if (!wasAlreadyScanning) {
                stopDiscovery()
            }
        }
    }

    /**
     * Discovers this device's active Wireless Debugging pairing service (`_adb-tls-pairing._tcp.`).
     */
    suspend fun discoverLocalPairingPort(timeoutMs: Long = 3_500L): Int? {
        if (nsdManager == null) return null
        val localIps = resolveAllLocalAddresses()
        fun matchesLocalPairing(svc: DiscoveredAdbService): Boolean {
            if (!svc.isPairingService || svc.port !in 1..65535) return false
            val normalized = svc.host.substringBefore('%').trim().lowercase()
            return normalized in localIps || normalized == "127.0.0.1" || normalized == "::1" || normalized == "localhost"
        }

        _discoveredServices.value.firstOrNull(::matchesLocalPairing)?.let { return it.port }
        val wasAlreadyScanning = _isScanning.value
        if (!wasAlreadyScanning) {
            startDiscovery()
        }
        return try {
            withTimeoutOrNull(timeoutMs) {
                _discoveredServices.firstOrNull { list -> list.any(::matchesLocalPairing) }
                    ?.firstOrNull(::matchesLocalPairing)?.port
            }
        } finally {
            if (!wasAlreadyScanning) {
                stopDiscovery()
            }
        }
    }

    private fun resolveAllLocalAddresses(): Set<String> {
        val result = mutableSetOf("127.0.0.1", "::1", "localhost")
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!runCatching { iface.isUp }.getOrDefault(false)) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val raw = addrs.nextElement().hostAddress ?: continue
                    result += raw.substringBefore('%').trim().lowercase()
                }
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveSingleService(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        serviceType: String
    ) = suspendCancellableCoroutine<Unit> { cont ->
        runCatching {
            manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val hostAddress = resolved.host?.hostAddress
                    val port = resolved.port
                    if (!hostAddress.isNullOrBlank() && port in 1..65535) {
                        val item = DiscoveredAdbService(
                            serviceName = resolved.serviceName,
                            host = hostAddress,
                            port = port,
                            serviceType = serviceType,
                            isPairingService = serviceType == SERVICE_ADB_TLS_PAIRING
                        )
                        _discoveredServices.update { current ->
                            val filtered = current.filterNot {
                                it.host == item.host && it.serviceType == item.serviceType && it.serviceName == item.serviceName
                            }
                            filtered + item
                        }
                    }
                    if (cont.isActive) cont.resume(Unit)
                }
            })
        }.onFailure {
            if (cont.isActive) cont.resume(Unit)
        }
    }

    private fun createListener(
        manager: NsdManager,
        serviceType: String
    ): NsdManager.DiscoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            resolveQueue.trySend(serviceInfo to serviceType)
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            _discoveredServices.update { list ->
                list.filterNot { it.serviceName == serviceInfo.serviceName && it.serviceType == serviceType }
            }
        }

        override fun onDiscoveryStopped(serviceType: String) = Unit

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            runCatching { manager.stopServiceDiscovery(this) }
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
            runCatching { manager.stopServiceDiscovery(this) }
        }
    }

    companion object {
        const val SERVICE_ADB_TLS_CONNECT = "_adb-tls-connect._tcp."
        const val SERVICE_ADB_TLS_PAIRING = "_adb-tls-pairing._tcp."
        const val SERVICE_ADB_TCP = "_adb._tcp."
    }
}
