package com.example.core.moonlight

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class DiscoveredMoonlightHost(
    val serviceName: String,
    val hostAddress: String,
    val port: Int = 47989
)

/**
 * Discovers Sunshine / Apollo / Vibepollo / GameStream hosts via mDNS (`_nvstream._tcp.`)
 * so embedded Moonlight stays connected when a paired host's DHCP IP address changes.
 */
class MoonlightHostDiscovery(private val context: Context) {

    private val discoveryMutex = Mutex()

    suspend fun discoverHosts(timeoutMs: Long = DEFAULT_TIMEOUT_MS): List<DiscoveredMoonlightHost> =
        discoveryMutex.withLock {
            withContext(Dispatchers.IO) {
                val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
                    ?: return@withContext emptyList()
                val found = ConcurrentHashMap<String, DiscoveredMoonlightHost>()
                val pendingNames = ConcurrentHashMap.newKeySet<String>()
                val resolveMutex = Mutex()

                withTimeoutOrNull(timeoutMs) {
                    suspendCancellableCoroutine<List<DiscoveredMoonlightHost>> { cont ->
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

                            override fun onServiceFound(service: NsdServiceInfo) {
                                val name = service.serviceName ?: return
                                if (!service.serviceType.orEmpty().contains("_nvstream._tcp")) return
                                if (!pendingNames.add(name)) return
                                resolveServiceSafely(nsd, service, resolveMutex) { host ->
                                    if (host != null && host.hostAddress.isNotBlank()) {
                                        found[host.hostAddress.lowercase()] = host
                                    }
                                }
                            }

                            override fun onServiceLost(service: NsdServiceInfo) = Unit

                            override fun onDiscoveryStopped(serviceType: String) {
                                if (cont.isActive) cont.resume(found.values.toList())
                            }

                            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                                stopQuietly()
                                if (cont.isActive) cont.resume(found.values.toList())
                            }

                            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                                if (cont.isActive) cont.resume(found.values.toList())
                            }
                        }
                        discoveryListener = listener

                        cont.invokeOnCancellation {
                            stopQuietly()
                        }

                        try {
                            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
                        } catch (_: Throwable) {
                            stopQuietly()
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    }
                }
                found.values.toList()
            }
        }

    private fun resolveServiceSafely(
        nsd: NsdManager,
        serviceInfo: NsdServiceInfo,
        resolveMutex: Mutex,
        onResult: (DiscoveredMoonlightHost?) -> Unit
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
                    val ip = updated.hostAddresses.firstOrNull { !it.isLoopbackAddress }?.hostAddress
                        ?: updated.hostAddresses.firstOrNull()?.hostAddress
                    val port = updated.port.takeIf { it in 1..65535 } ?: 47989
                    onResult(
                        ip?.takeIf { it.isNotBlank() }?.let {
                            DiscoveredMoonlightHost(
                                serviceName = updated.serviceName.orEmpty(),
                                hostAddress = it,
                                port = port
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
                    val port = info.port.takeIf { it in 1..65535 } ?: 47989
                    onResult(
                        ip.takeIf { it.isNotBlank() }?.let {
                            DiscoveredMoonlightHost(
                                serviceName = info.serviceName.orEmpty(),
                                hostAddress = it,
                                port = port
                            )
                        }
                    )
                }
            }
            // Serialize legacy NsdManager.resolveService calls to avoid FAILURE_ALREADY_ACTIVE (errorCode 3).
            synchronized(resolveMutex) {
                runCatching {
                    @Suppress("DEPRECATION")
                    nsd.resolveService(serviceInfo, listener)
                }.onFailure { onResult(null) }
            }
        }
    }

    companion object {
        const val SERVICE_TYPE = "_nvstream._tcp."
        const val DEFAULT_TIMEOUT_MS = 3_500L

        fun normalizeIdentityValue(raw: String): String =
            raw.trim().lowercase().filter { it.isLetterOrDigit() }
    }
}
