package com.example.core.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Statistics
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.crypto.Key
import com.wireguard.crypto.KeyPair
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

data class DockVpnStats(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val latestHandshakeEpochMs: Long = 0L,
    val peerCount: Int = 0
)

class DockVpnTunnel(
    private val tunnelName: String,
    private val onStateChanged: (Tunnel.State) -> Unit = {}
) : Tunnel {
    override fun getName(): String = tunnelName
    override fun onStateChange(newState: Tunnel.State) {
        onStateChanged(newState)
    }
}

/**
 * Coordinates Android's single-slot [VpnService] using WireGuard [GoBackend] so DockLink's
 * WireGuard client and Embedded Tailnet / Headscale node safely share kernel TUN routing
 * without conflicting with each other.
 */
object DockVpnBackendHost {
    private val backendLock = ReentrantLock()
    @Volatile
    private var goBackend: GoBackend? = null
    private val activeTunnels = mutableMapOf<String, DockVpnTunnel>()
    @Volatile
    private var activeOwner: String? = null

    fun prepareVpnConsentIntent(context: Context): Intent? =
        runCatching { VpnService.prepare(context) }.getOrNull()

    fun hasVpnConsent(context: Context): Boolean =
        prepareVpnConsentIntent(context) == null

    fun activeOwner(): String? = activeOwner

    private fun getOrCreateBackend(context: Context): GoBackend = backendLock.withLock {
        goBackend ?: GoBackend(context.applicationContext).also { goBackend = it }
    }

    fun bringUp(
        context: Context,
        owner: String,
        tunnelName: String,
        config: Config,
        onStateChanged: (Tunnel.State) -> Unit = {}
    ): Result<DockVpnTunnel> = backendLock.withLock {
        runCatching {
            val consent = prepareVpnConsentIntent(context)
            if (consent != null) {
                throw SecurityException("VPN permission not yet granted")
            }
            val backend = getOrCreateBackend(context)

            // Stop any other active DockLink VPN owner first (Android permits 1 active VpnService).
            val previousOwner = activeOwner
            if (previousOwner != null && previousOwner != owner) {
                activeTunnels[previousOwner]?.let { prev ->
                    runCatching { backend.setState(prev, Tunnel.State.DOWN, null) }
                }
            }

            val tunnel = activeTunnels[owner]?.let { existing ->
                runCatching { backend.setState(existing, Tunnel.State.DOWN, null) }
                DockVpnTunnel(tunnelName, onStateChanged)
            } ?: DockVpnTunnel(tunnelName, onStateChanged)

            activeTunnels[owner] = tunnel
            backend.setState(tunnel, Tunnel.State.UP, config)
            activeOwner = owner
            tunnel
        }
    }

    fun updatePeers(
        context: Context,
        owner: String,
        config: Config
    ): Result<Unit> = backendLock.withLock {
        runCatching {
            val backend = getOrCreateBackend(context)
            val tunnel = activeTunnels[owner] ?: error("Tunnel $owner is not active")
            backend.setState(tunnel, Tunnel.State.UP, config)
            Unit
        }
    }

    fun bringDown(owner: String) {
        backendLock.withLock {
            val backend = goBackend ?: return
            val tunnel = activeTunnels[owner] ?: return
            runCatching { backend.setState(tunnel, Tunnel.State.DOWN, null) }
            if (activeOwner == owner) {
                activeOwner = null
            }
        }
    }

    fun readStatistics(owner: String): DockVpnStats? = backendLock.withLock {
        val backend = goBackend ?: return null
        val tunnel = activeTunnels[owner] ?: return null
        if (activeOwner != owner) return null
        return runCatching {
            val stats: Statistics = backend.getStatistics(tunnel)
            val peers = stats.peers()
            var maxHandshake = 0L
            for (peer in peers) {
                val hs = stats.peer(peer)?.latestHandshakeEpochMillis ?: 0L
                if (hs > maxHandshake) maxHandshake = hs
            }
            DockVpnStats(
                rxBytes = stats.totalRx(),
                txBytes = stats.totalTx(),
                latestHandshakeEpochMs = maxHandshake,
                peerCount = peers.size
            )
        }.getOrNull()
    }
}

object WireGuardKeyUtils {
    fun generateKeyPair(): Pair<String, String> {
        val kp = KeyPair()
        return kp.privateKey.toBase64() to kp.publicKey.toBase64()
    }

    fun derivePublicKey(privateKeyBase64: String): String? = runCatching {
        val clean = privateKeyBase64.trim()
        if (clean.isBlank()) return null
        KeyPair(Key.fromBase64(clean)).publicKey.toBase64()
    }.getOrNull()

    fun isValidKey(keyBase64: String): Boolean = runCatching {
        val clean = keyBase64.trim()
        clean.isNotBlank() && Key.fromBase64(clean).bytes.size == 32
    }.getOrDefault(false)

    fun base64ToBytes(keyBase64: String): ByteArray? = runCatching {
        Key.fromBase64(keyBase64.trim()).bytes
    }.getOrNull()

    fun hexToBase64Key(hexInput: String): String? = runCatching {
        val hex = hexInput.trim()
            .removePrefix("nodekey:")
            .removePrefix("mkey:")
            .removePrefix("discokey:")
            .trim()
        if (hex.length != 64) return null
        val raw = ByteArray(32) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        Key.fromBytes(raw).toBase64()
    }.getOrNull()

    fun base64ToHexKey(base64: String): String? = runCatching {
        val bytes = Key.fromBase64(base64.trim()).bytes
        bytes.joinToString("") { "%02x".format(it) }
    }.getOrNull()
}

/**
 * Pure-Kotlin binary CIDR arithmetic for WireGuard split-tunneling (`Bypass Local LAN`).
 */
object CidrExclusionUtils {
    private val LAN_EXCLUSIONS_V4 = listOf(
        "10.0.0.0/8",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "224.0.0.0/4",
        "255.255.255.255/32"
    )

    private data class Cidr4(val network: Long, val prefix: Int) {
        val mask: Long get() = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
        val start: Long get() = network and mask
        val end: Long get() = start or (mask.inv() and 0xFFFFFFFFL)

        fun contains(other: Cidr4): Boolean =
            other.start >= start && other.end <= end

        fun overlaps(other: Cidr4): Boolean =
            other.start <= end && start <= other.end

        fun split(): Pair<Cidr4, Cidr4> {
            val nextPrefix = prefix + 1
            val bit = 1L shl (32 - nextPrefix)
            return Cidr4(start, nextPrefix) to Cidr4(start or bit, nextPrefix)
        }

        override fun toString(): String =
            "${(start ushr 24) and 0xFF}.${(start ushr 16) and 0xFF}.${(start ushr 8) and 0xFF}.${start and 0xFF}/$prefix"
    }

    private fun parseCidr4(text: String): Cidr4? {
        val parts = text.trim().split("/")
        val ipStr = parts[0]
        val octets = ipStr.split(".")
        if (octets.size != 4) return null
        var addr = 0L
        for (o in octets) {
            val v = o.toIntOrNull() ?: return null
            if (v !in 0..255) return null
            addr = (addr shl 8) or v.toLong()
        }
        val prefix = parts.getOrNull(1)?.toIntOrNull() ?: 32
        if (prefix !in 0..32) return null
        return Cidr4(addr, prefix)
    }

    private fun subtractCidr4(source: Cidr4, exclusions: List<Cidr4>): List<Cidr4> {
        var current = listOf(source)
        for (excl in exclusions) {
            val next = mutableListOf<Cidr4>()
            for (item in current) {
                if (!item.overlaps(excl)) {
                    next.add(item)
                } else if (!excl.contains(item) && item.prefix < 32) {
                    val (left, right) = item.split()
                    next.addAll(subtractCidr4(left, listOf(excl)))
                    next.addAll(subtractCidr4(right, listOf(excl)))
                }
            }
            current = next
        }
        return current
    }

    fun computeEffectiveAllowedIps(rawAllowedIps: String, bypassLocalLan: Boolean): List<String> {
        val entries = rawAllowedIps.split(",", ";", "\n", " ")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("0.0.0.0/0") }

        if (!bypassLocalLan) return entries

        val exclusions = LAN_EXCLUSIONS_V4.mapNotNull(::parseCidr4)
        val result = mutableListOf<String>()
        for (entry in entries) {
            val v4 = parseCidr4(entry)
            if (v4 != null && exclusions.any { v4.overlaps(it) } && entry == "0.0.0.0/0") {
                result.addAll(subtractCidr4(v4, exclusions).map { it.toString() })
            } else {
                result.add(entry)
            }
        }
        return result.ifEmpty { listOf("100.64.0.0/10") }
    }
}
