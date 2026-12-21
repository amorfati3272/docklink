package com.example.core.network

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import com.example.core.model.NetworkSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

/**
 * Reads live dock network interfaces (Wi-Fi/Ethernet LAN IP + Tailscale 100.64.0.0/10 mesh IP),
 * dock battery/thermal telemetry, and performs real TCP reachability probes for Sunshine/ADB hosts.
 */
class NetworkInspector(private val context: Context) {

    /**
     * Observes live Wi-Fi, Ethernet, Cellular, and Tailscale VPN interface transitions via
     * [ConnectivityManager] callbacks so DockLink reacts immediately without waiting for polling.
     */
    fun observeNetworkChanges(): Flow<NetworkSnapshot> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        trySend(readSnapshot())

        if (cm == null) {
            awaitClose {}
            return@callbackFlow
        }

        val emitLatest = {
            trySend(readSnapshot())
            Unit
        }

        val lanCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = emitLatest()
            override fun onLost(network: Network) = emitLatest()
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = emitLatest()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = emitLatest()
        }

        val vpnCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = emitLatest()
            override fun onLost(network: Network) = emitLatest()
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = emitLatest()
        }

        val lanRegistered = runCatching {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
            cm.registerNetworkCallback(request, lanCallback)
            true
        }.getOrDefault(false)

        val vpnRegistered = runCatching {
            val vpnRequest = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            cm.registerNetworkCallback(vpnRequest, vpnCallback)
            true
        }.getOrDefault(false)

        awaitClose {
            if (lanRegistered) runCatching { cm.unregisterNetworkCallback(lanCallback) }
            if (vpnRegistered) runCatching { cm.unregisterNetworkCallback(vpnCallback) }
        }
    }.conflate().distinctUntilChanged()

    fun readSnapshot(): NetworkSnapshot {
        var lanIp: String? = null
        var tailscaleIp: String? = null
        var wgActive = false
        var activeIf = "Offline"

        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (isTailscaleAddress(ip) || name.contains("tailscale") || (name.startsWith("tun") && isTailscaleAddress(ip))) {
                            tailscaleIp = ip
                        } else if (name.startsWith("wg") || name.contains("wireguard") ||
                            (name.startsWith("tun") && !isTailscaleAddress(ip) && !name.contains("tailscale"))
                        ) {
                            wgActive = true
                            if (lanIp == null) {
                                lanIp = ip
                                activeIf = iface.name
                            }
                        } else if (lanIp == null && (name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en"))) {
                            lanIp = ip
                            activeIf = iface.name
                        } else if (lanIp == null) {
                            lanIp = ip
                            activeIf = iface.name
                        }
                    }
                }
            }
        }

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        return NetworkSnapshot(
            lanIp = lanIp,
            tailscaleIp = tailscaleIp,
            isTailscaleActive = tailscaleIp != null,
            isWireGuardVpnActive = wgActive,
            activeInterfaceName = activeIf,
            dockBatteryPct = pct,
            dockIsCharging = charging,
            dockTempC = tempTenths / 10f
        )
    }

    /**
     * Checks if an IPv4 address belongs to Tailscale's CGNAT range (100.64.0.0/10: 100.64.x.x - 100.127.x.x).
     */
    fun isTailscaleAddress(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        val first = parts[0].toIntOrNull() ?: return false
        val second = parts[1].toIntOrNull() ?: return false
        return first == 100 && second in 64..127
    }

    /**
     * Performs a real TCP connect latency probe against a target host:port (e.g., Sunshine 47990 or ADB 5555).
     */
    suspend fun probeTcpPort(host: String, port: Int, timeoutMs: Int = 1800): Long? =
        withContext(Dispatchers.IO) {
            if (host.isBlank() || port !in 1..65535) return@withContext null
            val startNs = System.nanoTime()
            runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(host.trim(), port), timeoutMs)
                }
                ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            }.getOrNull()
        }
}
