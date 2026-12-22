package com.example.core.remotetools

import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.UserInfo
import java.io.File
import java.security.MessageDigest
import java.util.Base64

data class SshHostKeyMismatch(
    val host: String,
    val port: Int,
    val keyType: String,
    val expectedFingerprint: String,
    val actualFingerprint: String,
    val actualKeyBase64: String
)

class SshHostKeyMismatchException(
    val mismatch: SshHostKeyMismatch
) : SecurityException(
    "SSH host key changed for ${mismatch.host}:${mismatch.port} (${mismatch.keyType}). " +
        "Expected ${mismatch.expectedFingerprint}, got ${mismatch.actualFingerprint}."
)

sealed interface SshHostKeyDecision {
    data class Verified(val fingerprint: String) : SshHostKeyDecision
    data class PinnedNew(val fingerprint: String) : SshHostKeyDecision
    data class Mismatch(val mismatch: SshHostKeyMismatch) : SshHostKeyDecision
}

/**
 * Persistent Trust-On-First-Use (TOFU) SSH `known_hosts` store with strict SHA-256 fingerprint
 * verification.
 *
 * - First connection to an unseen `host:port` pins its host key and records its `SHA256:...` fingerprint.
 * - Subsequent connections verify the server's presented key byte-for-byte against the pinned entry.
 * - Any host key change is rejected immediately unless the user explicitly calls [trustHostKey].
 */
class SshKnownHostsStore(
    private val storageFile: File? = null
) : HostKeyRepository {

    private data class StoredKey(
        val hostId: String,
        val keyType: String,
        val keyBytes: ByteArray,
        val keyBase64: String,
        val fingerprint: String
    )

    private val lock = Any()
    private val entries = linkedMapOf<String, StoredKey>()

    @Volatile
    var lastVerifiedFingerprint: String = ""
        private set

    @Volatile
    var lastMismatch: SshHostKeyMismatch? = null
        private set

    init {
        loadFromDisk()
    }

    fun verifyOrPin(
        host: String,
        port: Int,
        keyType: String,
        keyBytes: ByteArray
    ): SshHostKeyDecision = synchronized(lock) {
        val hostId = formatHostId(host, port)
        val normType = normalizeKeyType(keyType)
        val mapKey = "$hostId|$normType"
        val actualFp = computeSha256Fingerprint(keyBytes)
        val actualB64 = Base64.getEncoder().encodeToString(keyBytes)

        val existing = entries[mapKey]
        if (existing == null) {
            entries[mapKey] = StoredKey(
                hostId = hostId,
                keyType = normType,
                keyBytes = keyBytes.copyOf(),
                keyBase64 = actualB64,
                fingerprint = actualFp
            )
            saveToDisk()
            lastMismatch = null
            lastVerifiedFingerprint = actualFp
            return@synchronized SshHostKeyDecision.PinnedNew(actualFp)
        }

        if (existing.keyBytes.contentEquals(keyBytes)) {
            lastMismatch = null
            lastVerifiedFingerprint = existing.fingerprint
            return@synchronized SshHostKeyDecision.Verified(existing.fingerprint)
        }

        val mismatch = SshHostKeyMismatch(
            host = host,
            port = port,
            keyType = normType,
            expectedFingerprint = existing.fingerprint,
            actualFingerprint = actualFp,
            actualKeyBase64 = actualB64
        )
        lastMismatch = mismatch
        SshHostKeyDecision.Mismatch(mismatch)
    }

    fun trustHostKey(mismatch: SshHostKeyMismatch) {
        val decoded = Base64.getDecoder().decode(mismatch.actualKeyBase64)
        trustHostKey(mismatch.host, mismatch.port, mismatch.keyType, decoded)
    }

    fun trustHostKey(host: String, port: Int, keyType: String, keyBytes: ByteArray) = synchronized(lock) {
        val hostId = formatHostId(host, port)
        val normType = normalizeKeyType(keyType)
        val fp = computeSha256Fingerprint(keyBytes)
        val b64 = Base64.getEncoder().encodeToString(keyBytes)
        entries["$hostId|$normType"] = StoredKey(
            hostId = hostId,
            keyType = normType,
            keyBytes = keyBytes.copyOf(),
            keyBase64 = b64,
            fingerprint = fp
        )
        lastMismatch = null
        lastVerifiedFingerprint = fp
        saveToDisk()
    }

    fun removeHost(host: String, port: Int = 22) = synchronized(lock) {
        val hostId = formatHostId(host, port)
        entries.keys.removeAll { it.startsWith("$hostId|") }
        saveToDisk()
    }

    fun getFingerprint(host: String, port: Int = 22, keyType: String? = null): String? = synchronized(lock) {
        val hostId = formatHostId(host, port)
        val match = if (keyType != null) {
            entries["$hostId|${normalizeKeyType(keyType)}"]
        } else {
            entries.values.firstOrNull { it.hostId == hostId }
        }
        match?.fingerprint
    }

    // --- JSch HostKeyRepository implementation ---

    override fun check(host: String?, key: ByteArray?): Int {
        if (host.isNullOrBlank() || key == null || key.isEmpty()) return HostKeyRepository.NOT_INCLUDED
        val (cleanHost, port) = parseJschHost(host)
        val keyType = extractSshKeyType(key)
        return synchronized(lock) {
            val hostId = formatHostId(cleanHost, port)
            val normType = normalizeKeyType(keyType)
            val existing = entries["$hostId|$normType"]
            if (existing == null) {
                HostKeyRepository.NOT_INCLUDED
            } else if (existing.keyBytes.contentEquals(key)) {
                lastMismatch = null
                lastVerifiedFingerprint = existing.fingerprint
                HostKeyRepository.OK
            } else {
                lastMismatch = SshHostKeyMismatch(
                    host = cleanHost,
                    port = port,
                    keyType = normType,
                    expectedFingerprint = existing.fingerprint,
                    actualFingerprint = computeSha256Fingerprint(key),
                    actualKeyBase64 = Base64.getEncoder().encodeToString(key)
                )
                HostKeyRepository.CHANGED
            }
        }
    }

    override fun add(hostkey: HostKey?, ui: UserInfo?) {
        if (hostkey == null) return
        val (cleanHost, port) = parseJschHost(hostkey.host.orEmpty())
        val raw = runCatching { Base64.getDecoder().decode(hostkey.key) }.getOrNull() ?: return
        trustHostKey(cleanHost, port, hostkey.type.orEmpty(), raw)
    }

    override fun remove(host: String?, type: String?) {
        if (host.isNullOrBlank()) return
        val (cleanHost, port) = parseJschHost(host)
        synchronized(lock) {
            val hostId = formatHostId(cleanHost, port)
            if (type.isNullOrBlank()) {
                entries.keys.removeAll { it.startsWith("$hostId|") }
            } else {
                entries.remove("$hostId|${normalizeKeyType(type)}")
            }
            saveToDisk()
        }
    }

    override fun remove(host: String?, type: String?, key: ByteArray?) {
        remove(host, type)
    }

    override fun getKnownHostsRepositoryID(): String = storageFile?.absolutePath ?: "memory-known-hosts"

    override fun getHostKey(): Array<HostKey> = synchronized(lock) {
        entries.values.mapNotNull { stored ->
            runCatching { HostKey(stored.hostId, stored.keyBytes) }.getOrNull()
        }.toTypedArray()
    }

    override fun getHostKey(host: String?, type: String?): Array<HostKey> {
        if (host.isNullOrBlank()) return emptyArray()
        val (cleanHost, port) = parseJschHost(host)
        val hostId = formatHostId(cleanHost, port)
        return synchronized(lock) {
            entries.values
                .filter { it.hostId == hostId && (type.isNullOrBlank() || it.keyType == normalizeKeyType(type)) }
                .mapNotNull { stored -> runCatching { HostKey(stored.hostId, stored.keyBytes) }.getOrNull() }
                .toTypedArray()
        }
    }

    /**
     * JSch `UserInfo` paired with `StrictHostKeyChecking = ask` so that:
     * - First-seen hosts (TOFU) are automatically pinned and accepted.
     * - Changed host keys are NEVER accepted (JSch already aborts on `CHANGED` before calling `promptYesNo`).
     */
    fun createTofuUserInfo(): UserInfo = object : UserInfo {
        override fun getPassphrase(): String? = null
        override fun getPassword(): String? = null
        override fun promptPassword(message: String?): Boolean = false
        override fun promptPassphrase(message: String?): Boolean = false
        override fun promptYesNo(message: String?): Boolean {
            // Only auto-accept first-time authenticity prompts; reject any warning/changed-key prompt.
            val msg = message.orEmpty()
            return msg.contains("authenticity of host", ignoreCase = true) &&
                !msg.contains("WARNING", ignoreCase = true) &&
                !msg.contains("changed", ignoreCase = true)
        }

        override fun showMessage(message: String?) = Unit
    }

    private fun loadFromDisk() {
        val file = storageFile ?: return
        if (!file.exists()) return
        runCatching {
            file.readLines(Charsets.UTF_8).forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val parts = line.split(' ').filter { it.isNotBlank() }
                if (parts.size < 3) return@forEach
                val hostId = parts[0]
                val keyType = normalizeKeyType(parts[1])
                val b64 = parts[2]
                val bytes = runCatching { Base64.getDecoder().decode(b64) }.getOrNull() ?: return@forEach
                val fp = computeSha256Fingerprint(bytes)
                entries["$hostId|$keyType"] = StoredKey(hostId, keyType, bytes, b64, fp)
            }
        }
    }

    private fun saveToDisk() {
        val file = storageFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val text = entries.values.joinToString("\n") { "${it.hostId} ${it.keyType} ${it.keyBase64}" }
            file.writeText(text, Charsets.UTF_8)
        }
    }

    companion object {
        fun computeSha256Fingerprint(keyBytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(keyBytes)
            val encoded = Base64.getEncoder().withoutPadding().encodeToString(digest)
            return "SHA256:$encoded"
        }

        fun formatHostId(host: String, port: Int): String {
            val clean = host.trim().lowercase().removePrefix("[").removeSuffix("]")
            return if (port == 22) clean else "[$clean]:$port"
        }

        private fun parseJschHost(raw: String): Pair<String, Int> {
            val trimmed = raw.trim()
            if (trimmed.startsWith("[") && trimmed.contains("]:")) {
                val hostPart = trimmed.substringAfter("[").substringBefore("]:")
                val portPart = trimmed.substringAfter("]:").toIntOrNull() ?: 22
                return hostPart to portPart
            }
            return trimmed to 22
        }

        private fun normalizeKeyType(raw: String): String =
            raw.trim().lowercase().ifBlank { "ssh-unknown" }

        /** Parses the leading SSH wire-format key-type string (4-byte BE len + ASCII name). */
        fun extractSshKeyType(keyBytes: ByteArray): String {
            if (keyBytes.size < 4) return "ssh-unknown"
            val len = ((keyBytes[0].toInt() and 0xFF) shl 24) or
                ((keyBytes[1].toInt() and 0xFF) shl 16) or
                ((keyBytes[2].toInt() and 0xFF) shl 8) or
                (keyBytes[3].toInt() and 0xFF)
            if (len <= 0 || 4 + len > keyBytes.size || len > 64) return "ssh-unknown"
            return String(keyBytes, 4, len, Charsets.US_ASCII)
        }
    }
}
