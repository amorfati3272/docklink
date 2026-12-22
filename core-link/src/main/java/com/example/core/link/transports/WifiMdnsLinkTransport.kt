package com.example.core.link.transports

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Play-Services-free LAN discovery and advertisement using Android NsdManager (mDNS)
 * for `_docklink-link._tcp.`, paired with [LinkTcpChannel] for P2P Link control.
 */
class WifiMdnsLinkTransport(
    context: Context,
    private val tcpChannel: LinkTcpChannel
) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var multicastLock: WifiManager.MulticastLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredServiceName: String? = null
    private val resolveQueue = Channel<NsdServiceInfo>(Channel.UNLIMITED)

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    init {
        scope.launch {
            for (info in resolveQueue) {
                val mgr = nsdManager ?: continue
                withTimeoutOrNull(2_500L) {
                    resolveService(mgr, info)
                }
            }
        }
    }

    fun startAdvertising(deviceLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()) {
        val mgr = nsdManager ?: return
        val port = tcpChannel.startServer(LINK_TCP_PORT)
        if (registrationListener != null) return

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = serviceInfo.serviceName
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                registrationListener = null
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = null
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }

        val info = NsdServiceInfo().apply {
            serviceName = "DockLink-${deviceLabel.take(24)}"
            serviceType = LINK_MDNS_SERVICE_TYPE
            setPort(port)
        }
        registrationListener = listener
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { registrationListener = null }
    }

    fun stopAdvertising() {
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { nsdManager?.unregisterService(listener) }
    }

    fun startDiscovery(localIps: Set<String> = emptySet()) {
        val mgr = nsdManager ?: return
        if (_isScanning.value) return
        _peers.value = emptyList()
        _isScanning.value = true

        runCatching {
            val lock = wifiManager?.createMulticastLock("DockLinkPeerMdnsLock")
            lock?.setReferenceCounted(true)
            lock?.acquire()
            multicastLock = lock
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceName == registeredServiceName) return
                resolveQueue.trySend(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _peers.update { list -> list.filterNot { it.name == serviceInfo.serviceName } }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isScanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
                runCatching { mgr.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
        }
        discoveryListener = listener
        runCatching { mgr.discoverServices(LINK_MDNS_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure {
                discoveryListener = null
                _isScanning.value = false
            }
    }

    fun stopDiscovery() {
        val listener = discoveryListener
        discoveryListener = null
        if (listener != null) {
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
        _isScanning.value = false
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveService(manager: NsdManager, serviceInfo: NsdServiceInfo) =
        suspendCancellableCoroutine<Unit> { cont ->
            runCatching {
                manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val host = resolved.host?.hostAddress.orEmpty()
                        val port = resolved.port
                        if (host.isNotBlank() && port in 1..65535 && resolved.serviceName != registeredServiceName) {
                            val cleanName = resolved.serviceName.removePrefix("DockLink-").ifBlank { resolved.serviceName }
                            val peer = DiscoveredLinkPeer(
                                id = "mdns:$host:$port",
                                name = cleanName,
                                transport = LinkTransportType.WIFI_MDNS,
                                address = "$host:$port",
                                detail = "mDNS • $host:$port (Play-free)",
                                isPlayServicesFree = true
                            )
                            _peers.update { cur ->
                                cur.filterNot { it.id == peer.id } + peer
                            }
                        }
                        if (cont.isActive) cont.resume(Unit)
                    }
                })
            }.onFailure {
                if (cont.isActive) cont.resume(Unit)
            }
        }
}
