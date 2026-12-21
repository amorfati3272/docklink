package com.example.core.network

import java.net.InetSocketAddress
import java.net.Socket

/**
 * Shared endpoint parsing and TCP reachability helpers used across embedded VPN bridges,
 * Moonlight/Sunshine, VNC, RDP, and extra remote desktop protocols.
 */
object NetworkEndpointUtils {

    private val SCHEME_PREFIXES = listOf(
        "https://",
        "http://",
        "socks5://",
        "vnc://",
        "rdp://",
        "udp://",
        "tcp://"
    )

    /**
     * Strips common URI schemes, paths, and bracketed/suffixed ports, returning the bare host/IP.
     */
    fun sanitizeHost(raw: String): String {
        var clean = raw.trim()
        for (prefix in SCHEME_PREFIXES) {
            if (clean.startsWith(prefix, ignoreCase = true)) {
                clean = clean.substring(prefix.length)
                break
            }
        }
        clean = clean.substringBefore('/').substringBefore('?').trim()
        if (clean.startsWith("[")) {
            val end = clean.indexOf(']')
            if (end > 0) return clean.substring(1, end).trim()
        }
        val firstColon = clean.indexOf(':')
        val lastColon = clean.lastIndexOf(':')
        return if (lastColon > 0 && firstColon == lastColon) {
            clean.substring(0, lastColon).trim()
        } else {
            clean
        }
    }

    /**
     * Parses `host`, `host:port`, `[ipv6]:port`, or `scheme://host:port/path` into `(host, port)`.
     * Falls back to [defaultPort] (coerced to `1..65535`) when no valid port is specified.
     */
    fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> {
        var clean = rawHost.trim()
        for (prefix in SCHEME_PREFIXES) {
            if (clean.startsWith(prefix, ignoreCase = true)) {
                clean = clean.substring(prefix.length)
                break
            }
        }
        clean = clean.substringBefore('/').substringBefore('?').trim()
        val safeDefault = defaultPort.coerceIn(1, 65535)
        if (clean.startsWith("[")) {
            val closeIdx = clean.indexOf(']')
            if (closeIdx > 0) {
                val host = clean.substring(1, closeIdx).trim()
                val after = clean.substring(closeIdx + 1)
                val port = if (after.startsWith(":")) after.substring(1).trim().toIntOrNull() else null
                return host to (port ?: safeDefault).coerceIn(1, 65535)
            }
        }
        val firstColon = clean.indexOf(':')
        val lastColon = clean.lastIndexOf(':')
        return if (lastColon > 0 && firstColon == lastColon) {
            val host = clean.substring(0, lastColon).trim()
            val port = clean.substring(lastColon + 1).trim().toIntOrNull() ?: safeDefault
            host to port.coerceIn(1, 65535)
        } else {
            clean to safeDefault
        }
    }

    /**
     * Attempts a TCP connection to [host]:[port] within [timeoutMs], returning round-trip latency
     * in milliseconds (>= 1ms) on success or `null` on failure.
     */
    fun probeTcpLatencyMs(host: String, port: Int, timeoutMs: Int = 1_600): Long? = runCatching {
        val cleanHost = host.trim()
        if (cleanHost.isBlank() || port !in 1..65535) return null
        val start = System.currentTimeMillis()
        Socket().use { socket ->
            socket.connect(InetSocketAddress(cleanHost, port), timeoutMs)
        }
        (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }.getOrNull()

    /**
     * Returns `true` if a TCP handshake to [host]:[port] succeeds within [timeoutMs].
     */
    fun isTcpReachable(host: String, port: Int, timeoutMs: Int = 1_200): Boolean =
        probeTcpLatencyMs(host, port, timeoutMs) != null
}
