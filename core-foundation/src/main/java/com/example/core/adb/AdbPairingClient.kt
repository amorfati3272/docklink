package com.example.core.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.conscrypt.Conscrypt
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocket

/**
 * Implements Android 11+ Wireless Debugging Pairing (`adb pair <ip>:<port> <code>`).
 * Flow: Conscrypt TLS 1.3 -> exportKeyingMaterial("adb-label\0", 64) ->
 * BoringSSL SPAKE2 over Ed25519 -> HKDF-SHA256 AES-128-GCM -> 8192-byte PeerInfo RSA key exchange.
 */
class AdbPairingClient(private val keyManager: AdbKeyManager) {

    suspend fun pair(
        host: String,
        pairingPort: Int,
        pairingCode: String,
        timeoutMs: Int = 20_000
    ): Result<String> = withContext(Dispatchers.IO) {
        val (cleanHost, effectivePort) = normalizeEndpoint(host, pairingPort)
        val cleanCode = pairingCode.filter(Char::isDigit)
        if (cleanHost.isBlank()) return@withContext Result.failure(IllegalArgumentException("Host IP is required"))
        if (effectivePort !in 1..65535) return@withContext Result.failure(IllegalArgumentException("Invalid pairing port"))
        if (cleanCode.length != 6) return@withContext Result.failure(IllegalArgumentException("Enter the 6-digit pairing code"))

        val scalarModes = listOf(
            Spake25519.PasswordScalarMode.LEFT_SHIFT_3,
            Spake25519.PasswordScalarMode.MOD_L_MULTIPLE_OF_8,
            Spake25519.PasswordScalarMode.RAW_REDUCED
        )

        var lastError: Exception? = null
        for (scalarMode in scalarModes) {
            when (val attempt = attemptPair(cleanHost, effectivePort, cleanCode, timeoutMs, scalarMode)) {
                is AttemptResult.Success -> return@withContext Result.success(attempt.peerGuid)
                is AttemptResult.CryptoMismatch -> {
                    lastError = attempt.error
                    // Continue to next scalar mode in case target adbd uses an older/alternate BoringSSL build.
                }
                is AttemptResult.FatalFailure -> return@withContext Result.failure(attempt.error)
            }
        }
        Result.failure(
            lastError ?: IllegalStateException(
                "Pairing code mismatch or rejected by target. Keep the pairing screen awake on the target (especially Wear OS watches), confirm you used the Pairing port (not Connect port), and verify both devices are on the same Wi-Fi without VPN."
            )
        )
    }

    private sealed class AttemptResult {
        data class Success(val peerGuid: String) : AttemptResult()
        data class CryptoMismatch(val error: Exception) : AttemptResult()
        data class FatalFailure(val error: Exception) : AttemptResult()
    }

    private fun attemptPair(
        cleanHost: String,
        pairingPort: Int,
        cleanCode: String,
        timeoutMs: Int,
        scalarMode: Spake25519.PasswordScalarMode
    ): AttemptResult {
        var rawSocket: Socket? = null
        var sslSocket: SSLSocket? = null
        var stage = "TCP"
        var sentPeerInfo = false
        return try {
            val sslContext = keyManager.createTls13SslContext()
            rawSocket = Socket().apply {
                tcpNoDelay = true
                keepAlive = true
                connect(InetSocketAddress(cleanHost, pairingPort), timeoutMs)
                soTimeout = timeoutMs
            }

            stage = "TLS 1.3"
            val sniHost = cleanHost.substringBefore('%')
            sslSocket = (sslContext.socketFactory.createSocket(rawSocket, sniHost, pairingPort, true) as SSLSocket).apply {
                enabledProtocols = arrayOf("TLSv1.3")
                soTimeout = timeoutMs
                startHandshake()
            }

            stage = "TLS Key Export"
            val exportedKeyMaterial = Conscrypt.exportKeyingMaterial(
                sslSocket,
                EXPORT_KEY_LABEL,
                null,
                EXPORT_KEY_SIZE
            ) ?: throw IllegalStateException("TLS keying material export returned null")

            val codeBytes = cleanCode.toByteArray(Charsets.US_ASCII)
            val password = ByteArray(codeBytes.size + exportedKeyMaterial.size)
            System.arraycopy(codeBytes, 0, password, 0, codeBytes.size)
            System.arraycopy(exportedKeyMaterial, 0, password, codeBytes.size, exportedKeyMaterial.size)

            val input = BufferedInputStream(sslSocket.inputStream, 16384)
            val output = BufferedOutputStream(sslSocket.outputStream, 16384)

            // 1. SPAKE2 Message Exchange (Client = Alice, Server = Bob)
            stage = "SPAKE2"
            val spake = Spake25519(
                role = Spake25519.Role.ALICE,
                myName = CLIENT_NAME.toByteArray(Charsets.US_ASCII),
                theirName = SERVER_NAME.toByteArray(Charsets.US_ASCII),
                passwordScalarMode = scalarMode
            )
            val ourSpakeMsg = spake.generateMessage(password)
            writePairingPacket(output, TYPE_SPAKE2_MSG, ourSpakeMsg)

            val peerSpakePacket = readPairingPacket(input)
            if (peerSpakePacket.version != CURRENT_KEY_HEADER_VERSION) {
                throw IllegalStateException("Unsupported pairing protocol version ${peerSpakePacket.version}")
            }
            if (peerSpakePacket.type != TYPE_SPAKE2_MSG) {
                throw IllegalStateException("Unexpected pairing packet type ${peerSpakePacket.type}")
            }
            val sharedSecret = spake.processMessage(peerSpakePacket.payload)

            // 2. Derive AES-128-GCM key via HKDF-SHA256
            val aesKey = hkdfSha256(
                ikm = sharedSecret,
                salt = ByteArray(0),
                info = HKDF_INFO.toByteArray(Charsets.US_ASCII),
                length = 16
            )

            // 3. Exchange encrypted 8192-byte PeerInfo containing our ADB RSA public key
            stage = "PeerInfo"
            val ourPeerInfo = ByteArray(PEER_INFO_SIZE)
            ourPeerInfo[0] = PEER_INFO_TYPE_ADB_RSA_PUB_KEY
            val pubKeyPayload = keyManager.getAdbPublicKeyPayload()
            val copyLen = minOf(pubKeyPayload.size, PEER_INFO_SIZE - 1)
            System.arraycopy(pubKeyPayload, 0, ourPeerInfo, 1, copyLen)

            val encryptedPeerInfo = aesGcmEncrypt(aesKey, sequenceNumber = 0L, plaintext = ourPeerInfo)
            writePairingPacket(output, TYPE_PEER_INFO, encryptedPeerInfo)
            sentPeerInfo = true

            val theirPeerPacket = readPairingPacket(input)
            if (theirPeerPacket.version != CURRENT_KEY_HEADER_VERSION) {
                throw IllegalStateException("Unsupported PeerInfo version ${theirPeerPacket.version}")
            }
            if (theirPeerPacket.type != TYPE_PEER_INFO) {
                throw IllegalStateException("Expected PeerInfo packet, got type ${theirPeerPacket.type}")
            }
            val decryptedPeer = try {
                aesGcmDecrypt(aesKey, sequenceNumber = 0L, ciphertext = theirPeerPacket.payload)
            } catch (_: Exception) {
                return AttemptResult.CryptoMismatch(
                    IllegalStateException(
                        "Pairing code mismatch or rejected by target. Keep the pairing screen awake (Wear OS watches close the port quickly), verify the 6-digit code & Pairing port, and retry."
                    )
                )
            }

            val peerGuid = parsePeerInfoName(decryptedPeer)
            AttemptResult.Success(peerGuid.ifBlank { "$cleanHost:$pairingPort" })
        } catch (e: EOFException) {
            if (sentPeerInfo) {
                AttemptResult.CryptoMismatch(
                    IllegalStateException(
                        "Target closed connection after key exchange (code mismatch or expired pairing dialog). Keep the pairing screen open and retry."
                    )
                )
            } else {
                AttemptResult.FatalFailure(
                    EOFException("[$stage] Connection closed by target — keep the Wireless Debugging pairing screen awake and check the Pairing port.")
                )
            }
        } catch (e: Exception) {
            val detail = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
            AttemptResult.FatalFailure(IllegalStateException("[$stage] $detail", e))
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket?.close() }
        }
    }

    private fun normalizeEndpoint(host: String, fallbackPort: Int): Pair<String, Int> {
        val trimmed = host.trim()
        if (trimmed.startsWith("[")) {
            val closeIdx = trimmed.indexOf(']')
            if (closeIdx > 1) {
                val ipv6 = trimmed.substring(1, closeIdx)
                val portPart = trimmed.substring(closeIdx + 1).removePrefix(":").toIntOrNull()
                return ipv6 to (portPart ?: fallbackPort)
            }
        }
        val colonCount = trimmed.count { it == ':' }
        if (colonCount == 1) {
            val h = trimmed.substringBefore(':').trim()
            val p = trimmed.substringAfter(':').trim().toIntOrNull()
            if (h.isNotBlank() && p != null && p in 1..65535) {
                return h to p
            }
        }
        return trimmed to fallbackPort
    }

    private data class PairingPacket(val version: Byte, val type: Byte, val payload: ByteArray)

    private fun writePairingPacket(out: BufferedOutputStream, type: Byte, payload: ByteArray) {
        val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
            .put(CURRENT_KEY_HEADER_VERSION)
            .put(type)
            .putInt(payload.size)
            .array()
        out.write(header)
        out.write(payload)
        out.flush()
    }

    private fun readPairingPacket(input: InputStream): PairingPacket {
        val hdr = readFully(input, HEADER_SIZE)
        val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
        val version = bb.get()
        val type = bb.get()
        val size = bb.int
        if (size < 0 || size > MAX_PAYLOAD_SIZE) {
            throw IllegalStateException("Invalid pairing payload size: $size")
        }
        val payload = readFully(input, size)
        return PairingPacket(version, type, payload)
    }

    private fun readFully(input: InputStream, size: Int): ByteArray {
        val buf = ByteArray(size)
        var off = 0
        while (off < size) {
            val r = input.read(buf, off, size - off)
            if (r < 0) throw EOFException("Pairing connection closed by target (check code/port)")
            off += r
        }
        return buf
    }

    private fun aesGcmEncrypt(key: ByteArray, sequenceNumber: Long, plaintext: ByteArray): ByteArray {
        val nonce = buildNonce(sequenceNumber)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        return cipher.doFinal(plaintext)
    }

    private fun aesGcmDecrypt(key: ByteArray, sequenceNumber: Long, ciphertext: ByteArray): ByteArray {
        val nonce = buildNonce(sequenceNumber)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        return cipher.doFinal(ciphertext)
    }

    private fun buildNonce(sequenceNumber: Long): ByteArray {
        val bb = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        bb.putLong(sequenceNumber)
        bb.putInt(0)
        return bb.array()
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
        val prk = hmacSha256(effectiveSalt, ikm)
        val macInput = ByteArray(info.size + 1)
        System.arraycopy(info, 0, macInput, 0, info.size)
        macInput[info.size] = 1
        val okm = hmacSha256(prk, macInput)
        return okm.copyOfRange(0, length)
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun parsePeerInfoName(peerInfo: ByteArray): String {
        if (peerInfo.size < 2) return ""
        var end = 1
        while (end < peerInfo.size && peerInfo[end] != 0.toByte()) end++
        return String(peerInfo, 1, end - 1, Charsets.UTF_8).trim()
    }

    companion object {
        private const val EXPORT_KEY_LABEL = "adb-label\u0000"
        private const val EXPORT_KEY_SIZE = 64
        // AOSP pairing_auth.cpp passes sizeof(kClientName) / sizeof(kServerName), which includes NUL
        private const val CLIENT_NAME = "adb pair client\u0000"
        private const val SERVER_NAME = "adb pair server\u0000"
        private const val HKDF_INFO = "adb pairing_auth aes-128-gcm key"

        private const val HEADER_SIZE = 6
        private const val CURRENT_KEY_HEADER_VERSION: Byte = 1
        private const val TYPE_SPAKE2_MSG: Byte = 0
        private const val TYPE_PEER_INFO: Byte = 1
        private const val PEER_INFO_TYPE_ADB_RSA_PUB_KEY: Byte = 0
        private const val PEER_INFO_SIZE = 8192
        private const val MAX_PAYLOAD_SIZE = 16384
    }
}
