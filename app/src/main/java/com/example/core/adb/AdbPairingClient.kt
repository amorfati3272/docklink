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
        timeoutMs: Int = 12_000
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        val cleanCode = pairingCode.trim()
        if (cleanHost.isBlank()) return@withContext Result.failure(IllegalArgumentException("Host IP is required"))
        if (pairingPort !in 1..65535) return@withContext Result.failure(IllegalArgumentException("Invalid pairing port"))
        if (cleanCode.length < 6) return@withContext Result.failure(IllegalArgumentException("Enter the 6-digit pairing code"))

        var rawSocket: Socket? = null
        var sslSocket: SSLSocket? = null
        try {
            val sslContext = keyManager.createTls13SslContext()
            rawSocket = Socket().apply {
                tcpNoDelay = true
                connect(InetSocketAddress(cleanHost, pairingPort), timeoutMs)
                soTimeout = timeoutMs
            }

            sslSocket = (sslContext.socketFactory.createSocket(rawSocket, cleanHost, pairingPort, true) as SSLSocket).apply {
                enabledProtocols = arrayOf("TLSv1.3")
                soTimeout = timeoutMs
                startHandshake()
            }

            val exportedKeyMaterial = Conscrypt.exportKeyingMaterial(
                sslSocket,
                EXPORT_KEY_LABEL,
                null,
                EXPORT_KEY_SIZE
            ) ?: throw IllegalStateException("TLS keying material export failed")

            val codeBytes = cleanCode.toByteArray(Charsets.UTF_8)
            val password = ByteArray(codeBytes.size + exportedKeyMaterial.size)
            System.arraycopy(codeBytes, 0, password, 0, codeBytes.size)
            System.arraycopy(exportedKeyMaterial, 0, password, codeBytes.size, exportedKeyMaterial.size)

            val input = BufferedInputStream(sslSocket.inputStream, 16384)
            val output = BufferedOutputStream(sslSocket.outputStream, 16384)

            // 1. SPAKE2 Message Exchange (Client = Alice, Server = Bob)
            val spake = Spake25519(
                role = Spake25519.Role.ALICE,
                myName = CLIENT_NAME.toByteArray(Charsets.UTF_8),
                theirName = SERVER_NAME.toByteArray(Charsets.UTF_8)
            )
            val ourSpakeMsg = spake.generateMessage(password)
            writePairingPacket(output, TYPE_SPAKE2_MSG, ourSpakeMsg)

            val peerSpakePacket = readPairingPacket(input)
            if (peerSpakePacket.type != TYPE_SPAKE2_MSG) {
                throw IllegalStateException("Unexpected pairing packet type ${peerSpakePacket.type}")
            }
            val sharedSecret = spake.processMessage(peerSpakePacket.payload)

            // 2. Derive AES-128-GCM key via HKDF-SHA256
            val aesKey = hkdfSha256(
                ikm = sharedSecret,
                salt = ByteArray(0),
                info = HKDF_INFO.toByteArray(Charsets.UTF_8),
                length = 16
            )

            // 3. Exchange encrypted 8192-byte PeerInfo containing our ADB RSA public key
            val ourPeerInfo = ByteArray(PEER_INFO_SIZE)
            ourPeerInfo[0] = PEER_INFO_TYPE_ADB_RSA_PUB_KEY
            val pubKeyPayload = keyManager.getAdbPublicKeyPayload()
            val copyLen = minOf(pubKeyPayload.size, PEER_INFO_SIZE - 1)
            System.arraycopy(pubKeyPayload, 0, ourPeerInfo, 1, copyLen)

            val encryptedPeerInfo = aesGcmEncrypt(aesKey, sequenceNumber = 0L, plaintext = ourPeerInfo)
            writePairingPacket(output, TYPE_PEER_INFO, encryptedPeerInfo)

            val theirPeerPacket = readPairingPacket(input)
            if (theirPeerPacket.type != TYPE_PEER_INFO) {
                throw IllegalStateException("Expected PeerInfo packet, got type ${theirPeerPacket.type}")
            }
            val decryptedPeer = try {
                aesGcmDecrypt(aesKey, sequenceNumber = 0L, ciphertext = theirPeerPacket.payload)
            } catch (_: Exception) {
                throw IllegalStateException("Pairing code mismatch or rejected by target device")
            }

            val peerGuid = parsePeerInfoName(decryptedPeer)
            Result.success(peerGuid.ifBlank { "$cleanHost:$pairingPort" })
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket?.close() }
        }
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
