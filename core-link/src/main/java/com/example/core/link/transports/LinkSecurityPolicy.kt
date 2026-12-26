package com.example.core.link.transports

import android.content.Context
import java.net.InetAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Central security policy for Device Link and local network transports:
 * - Constant-time shared PIN / pairing token verification
 * - Per-IP authentication failure rate limiting and temporary lockout
 * - Trusted peer allowlist and opt-in gate for destructive remote actions
 * - Cryptographically random per-device hotspot WPA2 passphrase (never hardcoded)
 * - Private/LAN/Tailscale host check to block cleartext HTTP to public internet hosts
 */
class LinkSecurityPolicy(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val failedAttempts = ConcurrentHashMap<String, AuthThrottleState>()

    private data class AuthThrottleState(
        val failures: Int = 0,
        val lockedUntilMs: Long = 0L
    )

    @Volatile
    private var cachedAuthToken: String = prefs.getString(KEY_LINK_PIN, null).orEmpty()

    var allowDestructiveRemoteCommands: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_DESTRUCTIVE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ALLOW_DESTRUCTIVE, value).apply()
        }

    fun updateAuthToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        cachedAuthToken = clean
        prefs.edit().putString(KEY_LINK_PIN, clean).apply()
    }

    fun getOrCreateAuthToken(): String {
        val current = cachedAuthToken.ifBlank { prefs.getString(KEY_LINK_PIN, null).orEmpty() }
        if (current.isNotBlank()) {
            cachedAuthToken = current
            return current
        }
        val fresh = generateSixDigitPin()
        updateAuthToken(fresh)
        return fresh
    }

    fun getOrCreateHotspotPassphrase(): String {
        val existing = prefs.getString(KEY_HOTSPOT_PASS, null)?.takeIf { it.length >= 12 }
        if (existing != null) return existing
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val rng = SecureRandom()
        val generated = buildString(14) {
            repeat(14) { append(alphabet[rng.nextInt(alphabet.length)]) }
        }
        prefs.edit().putString(KEY_HOTSPOT_PASS, generated).apply()
        return generated
    }

    fun isTrustedPeer(peerKey: String?): Boolean {
        val clean = peerKey?.trim().orEmpty()
        if (clean.isBlank()) return false
        val saved = prefs.getStringSet(KEY_TRUSTED_PEERS, emptySet()).orEmpty()
        return clean in saved
    }

    fun markPeerTrusted(peerKey: String) {
        val clean = peerKey.trim()
        if (clean.isBlank()) return
        val updated = prefs.getStringSet(KEY_TRUSTED_PEERS, emptySet()).orEmpty().toMutableSet()
        updated.add(clean)
        prefs.edit().putStringSet(KEY_TRUSTED_PEERS, updated).apply()
    }

    fun trustedPeerCount(): Int =
        prefs.getStringSet(KEY_TRUSTED_PEERS, emptySet()).orEmpty().size

    fun tlsPinCount(): Int =
        prefs.getStringSet(KEY_TLS_PINS, emptySet()).orEmpty().size

    fun clearTrustedPeers() {
        prefs.edit()
            .remove(KEY_TRUSTED_PEERS)
            .remove(KEY_TLS_PINS)
            .apply()
    }

    /**
     * Trust-On-First-Use (TOFU) verification for peer self-signed TLS certificates.
     * Stores the SHA-256 fingerprint on first connection and rejects silent cert changes.
     */
    fun verifyOrPinTlsFingerprint(peerKey: String, sha256Hex: String): Boolean {
        val cleanKey = peerKey.trim().lowercase()
        val cleanFp = sha256Hex.trim().lowercase()
        if (cleanKey.isBlank() || cleanFp.isBlank()) return false
        val saved = prefs.getStringSet(KEY_TLS_PINS, emptySet()).orEmpty().toMutableSet()
        val existingPrefix = "$cleanKey="
        val existing = saved.firstOrNull { it.startsWith(existingPrefix) }
        if (existing != null) {
            return existing.removePrefix(existingPrefix) == cleanFp
        }
        saved.add("$cleanKey=$cleanFp")
        prefs.edit().putStringSet(KEY_TLS_PINS, saved).apply()
        return true
    }

    fun remainingLockoutSeconds(clientKey: String, nowMs: Long = System.currentTimeMillis()): Long {
        val state = failedAttempts[clientKey] ?: return 0L
        val remaining = state.lockedUntilMs - nowMs
        return if (remaining > 0L) (remaining + 999L) / 1000L else 0L
    }

    fun verifyToken(candidate: String?, clientKey: String, nowMs: Long = System.currentTimeMillis()): AuthCheckResult {
        val lockoutSec = remainingLockoutSeconds(clientKey, nowMs)
        if (lockoutSec > 0L) {
            return AuthCheckResult.LockedOut(lockoutSec)
        }
        val expected = getOrCreateAuthToken()
        val provided = candidate?.trim().orEmpty()
        val matched = expected.isNotBlank() && provided.isNotBlank() && MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            provided.toByteArray(Charsets.UTF_8)
        )
        if (matched) {
            failedAttempts.remove(clientKey)
            return AuthCheckResult.Allowed
        }
        val prev = failedAttempts[clientKey] ?: AuthThrottleState()
        val nextFailures = prev.failures + 1
        val lockedUntil = if (nextFailures >= MAX_AUTH_FAILURES) {
            nowMs + LOCKOUT_DURATION_MS
        } else {
            0L
        }
        failedAttempts[clientKey] = AuthThrottleState(
            failures = if (lockedUntil > 0L) 0 else nextFailures,
            lockedUntilMs = lockedUntil
        )
        return if (lockedUntil > 0L) {
            AuthCheckResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
        } else {
            AuthCheckResult.Rejected(attemptsRemaining = (MAX_AUTH_FAILURES - nextFailures).coerceAtLeast(0))
        }
    }

    sealed interface AuthCheckResult {
        data object Allowed : AuthCheckResult
        data class Rejected(val attemptsRemaining: Int) : AuthCheckResult
        data class LockedOut(val retryAfterSeconds: Long) : AuthCheckResult
    }

    companion object {
        private const val PREFS_NAME = "docklink_security"
        private const val KEY_LINK_PIN = "link_pin"
        private const val KEY_TRUSTED_PEERS = "trusted_peers"
        private const val KEY_TLS_PINS = "trusted_tls_pins"
        private const val KEY_ALLOW_DESTRUCTIVE = "allow_destructive_remote_ops"
        private const val KEY_HOTSPOT_PASS = "hotspot_wpa2_passphrase"
        private const val MAX_AUTH_FAILURES = 5
        private const val LOCKOUT_DURATION_MS = 60_000L

        val DESTRUCTIVE_RPC_OPS: Set<String> = setOf(
            "reboot",
            "shutdown",
            "uninstall_app",
            "clear_data"
        )

        fun generateSixDigitPin(): String {
            val code = 100_000 + SecureRandom().nextInt(900_000)
            return code.toString()
        }

        /**
         * Returns true if [host] is a loopback, private LAN, link-local, mDNS `.local`,
         * or Tailscale (`100.64.0.0/10` / `.ts.net`) address where plaintext HTTP is expected.
         * Public internet hosts must use HTTPS.
         */
        fun isPrivateOrLocalHost(rawHost: String): Boolean {
            val host = rawHost.trim().lowercase().trimStart('[').trimEnd(']')
            if (host.isBlank()) return false
            if (host == "localhost" || host == "::1" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".ts.net")) {
                return true
            }
            // Fast IPv4 check without DNS lookup
            val ipv4Parts = host.split('.')
            if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
                val a = ipv4Parts[0].toInt()
                val b = ipv4Parts[1].toInt()
                return when {
                    a == 127 -> true // Loopback
                    a == 10 -> true // 10.0.0.0/8
                    a == 192 && b == 168 -> true // 192.168.0.0/16
                    a == 172 && b in 16..31 -> true // 172.16.0.0/12
                    a == 169 && b == 254 -> true // Link-local
                    a == 100 && b in 64..127 -> true // Tailscale CGNAT 100.64.0.0/10
                    else -> false
                }
            }
            // IPv6 ULA (fc00::/7) or link-local (fe80::/10)
            if (host.contains(':')) {
                return runCatching {
                    val addr = InetAddress.getByName(host)
                    addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress ||
                        host.startsWith("fc") || host.startsWith("fd")
                }.getOrDefault(false)
            }
            return false
        }
    }
}
