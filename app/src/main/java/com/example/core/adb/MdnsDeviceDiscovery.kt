package com.example.core.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.core.model.DiscoveredAdbService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Discovers Wireless Debugging ADB services on the local network using Android NsdManager (mDNS):
 * - _adb-tls-connect._tcp. (Android 11+ Wireless Debugging connect port)
 * - _adb-tls-pairing._tcp. (Android 11+ Wireless Debugging pairing port)
 * - _adb._tcp. (ADB over TCP/IP 5555)
 */
class MdnsDeviceDiscovery(context: Context) {

    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private var multicastLock: WifiManager.MulticastLock? = null
    private val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<DiscoveredAdbService>>(emptyList())
    val discoveredServices: StateFlow<List<DiscoveredAdbService>> = _discoveredServices.asStateFlow()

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

    private fun createListener(
        manager: NsdManager,
        serviceType: String
    ): NsdManager.DiscoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            @Suppress("DEPRECATION")
            runCatching {
                manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit

                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val hostAddress = resolved.host?.hostAddress ?: return
                        val port = resolved.port
                        if (port <= 0) return
                        val item = DiscoveredAdbService(
                            serviceName = resolved.serviceName,
                            host = hostAddress,
                            port = port,
                            serviceType = serviceType,
                            isPairingService = serviceType == SERVICE_ADB_TLS_PAIRING
                        )
                        _discoveredServices.update { current ->
                            val filtered = current.filterNot { it.host == item.host && it.port == item.port }
                            filtered + item
                        }
                    }
                })
            }
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            _discoveredServices.update { list ->
                list.filterNot { it.serviceName == serviceInfo.serviceName }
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
