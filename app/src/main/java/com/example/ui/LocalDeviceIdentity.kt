package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.model.SavedDeviceProfile
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Resolves the local device's network addresses and hardware identifier so self-connections
 * (e.g. connecting to this phone's own IP over Wireless ADB) are recognized and merged with
 * "This Device / Local ADB" instead of appearing as a separate remote device.
 */
object LocalDeviceIdentity {

    private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "::1", "0.0.0.0")

    fun resolveLocalIpv4Set(extraIp: String? = null): Set<String> {
        val result = linkedSetOf<String>()
        result.addAll(LOOPBACK_HOSTS)
        extraIp?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { result.add(it) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address) {
                        addr.hostAddress?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let {
                            result.add(it)
                        }
                    }
                }
            }
        }
        return result
    }

    @SuppressLint("HardwareIds")
    fun resolveLocalAndroidId(context: Context): String = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.trim()
            .orEmpty()
    }.getOrDefault("")

    fun isLocalHost(host: String?, localIps: Set<String>): Boolean {
        val clean = host?.trim()?.substringBefore(':')?.lowercase().orEmpty()
        if (clean.isBlank()) return false
        return clean in LOOPBACK_HOSTS || clean in localIps
    }

    fun isLocalProfile(
        profile: SavedDeviceProfile,
        localIps: Set<String>,
        localAndroidId: String
    ): Boolean {
        if (isLocalHost(profile.adbHost, localIps)) return true
        if (isLocalHost(profile.tailscaleHost, localIps)) return true
        if (localAndroidId.isNotBlank() &&
            profile.hardwareId.isNotBlank() &&
            profile.hardwareId.equals(localAndroidId, ignoreCase = true)
        ) return true
        return false
    }

    fun isLocalTelemetry(
        telemetry: PeerDeviceTelemetry,
        localIps: Set<String>
    ): Boolean {
        if (telemetry.source.equals("local", ignoreCase = true)) return true
        if (telemetry.deviceKey.equals("local", ignoreCase = true)) return true
        if (isLocalHost(telemetry.ipAddress, localIps)) return true
        if (isLocalHost(telemetry.endpoint, localIps)) return true
        return false
    }

    fun isLocalPeer(
        peer: DiscoveredLinkPeer,
        localIps: Set<String>
    ): Boolean {
        if (isLocalHost(peer.address, localIps)) return true
        return false
    }
}
