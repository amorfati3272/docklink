package com.example.core.rdp

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.PublicKey
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin NTLMv2 + MS-CSSP (CredSSP) ASN.1 DER authentication engine for RDP NLA.
 * Requires zero external native (.so) libraries or extra Gradle dependencies.
 */
internal object RdpNtlmCredSsp {
    private val NTLM_SIGNATURE = byteArrayOf(
        'N'.code.toByte(), 'T'.code.toByte(), 'L'.code.toByte(), 'M'.code.toByte(),
        'S'.code.toByte(), 'S'.code.toByte(), 'P'.code.toByte(), 0x00
    )

    private val CLIENT_BINDING_PREFIX = "CredSSP Client-To-Server Binding Hash\u0000".toByteArray(Charsets.US_ASCII)
    private val SERVER_BINDING_PREFIX = "CredSSP Server-To-Client Binding Hash\u0000".toByteArray(Charsets.US_ASCII)
    private val CLIENT_SIGN_MAGIC = "session key to client-to-server signing key magic constant\u0000".toByteArray(Charsets.US_ASCII)
    private val SERVER_SIGN_MAGIC = "session key to server-to-client signing key magic constant\u0000".toByteArray(Charsets.US_ASCII)
    private val CLIENT_SEAL_MAGIC = "session key to client-to-server sealing key magic constant\u0000".toByteArray(Charsets.US_ASCII)
    private val SERVER_SEAL_MAGIC = "session key to server-to-client sealing key magic constant\u0000".toByteArray(Charsets.US_ASCII)

    private const val NTLMSSP_NEGOTIATE_UNICODE = 0x00000001
    private const val NTLMSSP_REQUEST_TARGET = 0x00000004
    private const val NTLMSSP_NEGOTIATE_SIGN = 0x00000010
    private const val NTLMSSP_NEGOTIATE_SEAL = 0x00000020
    private const val NTLMSSP_NEGOTIATE_ALWAYS_SIGN = 0x00008000
    private const val NTLMSSP_NEGOTIATE_NTLM = 0x00000200
    private const val NTLMSSP_NEGOTIATE_EXTENDED_SESSIONSECURITY = 0x00080000
    private const val NTLMSSP_NEGOTIATE_128 = 0x20000000
    private const val NTLMSSP_NEGOTIATE_KEY_EXCH = 0x40000000
    private const val NTLMSSP_NEGOTIATE_56 = Int.MIN_VALUE // 0x80000000

    private const val DEFAULT_FLAGS =
        NTLMSSP_NEGOTIATE_UNICODE or
            NTLMSSP_REQUEST_TARGET or
            NTLMSSP_NEGOTIATE_SIGN or
            NTLMSSP_NEGOTIATE_SEAL or
            NTLMSSP_NEGOTIATE_ALWAYS_SIGN or
            NTLMSSP_NEGOTIATE_NTLM or
            NTLMSSP_NEGOTIATE_EXTENDED_SESSIONSECURITY or
            NTLMSSP_NEGOTIATE_128 or
            NTLMSSP_NEGOTIATE_KEY_EXCH or
            NTLMSSP_NEGOTIATE_56

    private val random = SecureRandom()

    class Rc4State(key: ByteArray) {
        private val s = IntArray(256) { it }
        private var i = 0
        private var j = 0

        init {
            var k = 0
            for (idx in 0 until 256) {
                k = (k + s[idx] + (key[idx % key.size].toInt() and 0xFF)) and 0xFF
                val tmp = s[idx]
                s[idx] = s[k]
                s[k] = tmp
            }
        }

        fun crypt(input: ByteArray): ByteArray {
            val out = ByteArray(input.size)
            for (n in input.indices) {
                i = (i + 1) and 0xFF
                j = (j + s[i]) and 0xFF
                val tmp = s[i]
                s[i] = s[j]
                s[j] = tmp
                val k = s[(s[i] + s[j]) and 0xFF]
                out[n] = ((input[n].toInt() and 0xFF) xor k).toByte()
            }
            return out
        }
    }

    class NtlmSecurityContext(
        private val clientSigningKey: ByteArray,
        private val serverSigningKey: ByteArray,
        clientSealingKey: ByteArray,
        serverSealingKey: ByteArray
    ) {
        private val clientSeal = Rc4State(clientSealingKey)
        private val serverSeal = Rc4State(serverSealingKey)
        private var clientSeq = 0
        private var serverSeq = 0

        fun seal(plaintext: ByteArray): ByteArray {
            val seq = clientSeq++
            val seqBytes = intToLeBytes(seq)
            val encrypted = clientSeal.crypt(plaintext)
            val macInput = seqBytes + plaintext
            val digest = hmacMd5(clientSigningKey, macInput)
            val checksum = clientSeal.crypt(digest.copyOf(8))
            val sig = ByteArray(16)
            sig[0] = 0x01 // Version = 1
            System.arraycopy(checksum, 0, sig, 4, 8)
            System.arraycopy(seqBytes, 0, sig, 12, 4)
            return sig + encrypted
        }

        fun unsealAndVerify(token: ByteArray): ByteArray {
            if (token.size < 16) throw IllegalStateException("Truncated CredSSP NTLM token (${token.size} bytes)")
            val seq = serverSeq++
            val seqBytes = intToLeBytes(seq)
            val sig = token.copyOfRange(0, 16)
            val encrypted = token.copyOfRange(16, token.size)
            val plaintext = serverSeal.crypt(encrypted)
            val expectedMac = hmacMd5(serverSigningKey, seqBytes + plaintext).copyOf(8)
            val expectedChecksum = serverSeal.crypt(expectedMac)
            val actualChecksum = sig.copyOfRange(4, 12)
            if (!expectedChecksum.contentEquals(actualChecksum)) {
                throw IllegalStateException("CredSSP NTLM server signature verification failed")
            }
            return plaintext
        }
    }

    data class NtlmChallenge(
        val serverChallenge: ByteArray,
        val flags: Int,
        val targetInfo: ByteArray
    )

    data class AuthResult(
        val authenticateMessage: ByteArray,
        val securityContext: NtlmSecurityContext
    )

    data class TsRequestPacket(
        val version: Int,
        val negoTokens: List<ByteArray>,
        val authInfo: ByteArray?,
        val pubKeyAuth: ByteArray?,
        val errorCode: Int?,
        val clientNonce: ByteArray?
    )

    fun buildNegotiateMessage(): ByteArray {
        val bb = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
        bb.put(NTLM_SIGNATURE)
        bb.putInt(1) // MessageType = 1
        bb.putInt(DEFAULT_FLAGS)
        // DomainNameFields (8 bytes zeros)
        bb.putShort(0); bb.putShort(0); bb.putInt(0)
        // WorkstationFields (8 bytes zeros)
        bb.putShort(0); bb.putShort(0); bb.putInt(0)
        // Version (Windows 10 / NTLMv2 compat)
        bb.put(0x0A); bb.put(0x00); bb.putShort(19041); bb.put(0x00); bb.put(0x00); bb.put(0x00); bb.put(0x0F)
        return bb.array()
    }

    fun parseChallengeMessage(msg: ByteArray): NtlmChallenge {
        if (msg.size < 32) throw IllegalStateException("NTLM CHALLENGE too short (${msg.size})")
        for (idx in NTLM_SIGNATURE.indices) {
            if (msg[idx] != NTLM_SIGNATURE[idx]) {
                throw IllegalStateException("Invalid NTLMSSP header in CHALLENGE")
            }
        }
        val bb = ByteBuffer.wrap(msg).order(ByteOrder.LITTLE_ENDIAN)
        val msgType = bb.getInt(8)
        if (msgType != 2) throw IllegalStateException("Expected NTLM Type 2 challenge, got $msgType")
        val flags = bb.getInt(20)
        val serverChallenge = msg.copyOfRange(24, 32)
        val targetInfo = if (msg.size >= 48) {
            val tiLen = bb.getShort(40).toInt() and 0xFFFF
            val tiOffset = bb.getInt(44)
            if (tiLen > 0 && tiOffset >= 48 && tiOffset + tiLen <= msg.size) {
                msg.copyOfRange(tiOffset, tiOffset + tiLen)
            } else {
                ByteArray(0)
            }
        } else {
            ByteArray(0)
        }
        return NtlmChallenge(serverChallenge, flags, targetInfo)
    }

    fun buildAuthenticateMessage(
        username: String,
        domain: String,
        password: String,
        workstation: String = "DOCKLINK",
        challenge: NtlmChallenge
    ): AuthResult {
        val cleanDomain = domain.trim()
        val domainBytes = cleanDomain.toByteArray(Charsets.UTF_16LE)
        val userBytes = username.toByteArray(Charsets.UTF_16LE)
        val wsBytes = workstation.toByteArray(Charsets.UTF_16LE)

        val ntowfV2 = computeNtowfV2(password, username, cleanDomain)
        val clientChallenge = ByteArray(8).also { random.nextBytes(it) }
        val winTimestamp = (System.currentTimeMillis() + 11_644_473_600_000L) * 10_000L

        val temp = ByteBuffer.allocate(28 + challenge.targetInfo.size + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(0x01) // RespType
            put(0x01) // HiRespType
            putShort(0) // Reserved1
            putInt(0) // Reserved2
            putLong(winTimestamp)
            put(clientChallenge)
            putInt(0) // Reserved3
            put(challenge.targetInfo)
            putInt(0) // Reserved4
        }.array()

        val ntProofStr = hmacMd5(ntowfV2, challenge.serverChallenge + temp)
        val ntResponse = ntProofStr + temp

        // LMv2 response (HMAC-MD5(ntowfV2, serverChallenge + clientChallenge) + clientChallenge)
        val lmResponse = hmacMd5(ntowfV2, challenge.serverChallenge + clientChallenge) + clientChallenge

        val sessionBaseKey = hmacMd5(ntowfV2, ntProofStr)
        val negFlags = (challenge.flags and DEFAULT_FLAGS) or
            NTLMSSP_NEGOTIATE_UNICODE or
            NTLMSSP_NEGOTIATE_NTLM or
            NTLMSSP_NEGOTIATE_EXTENDED_SESSIONSECURITY or
            NTLMSSP_NEGOTIATE_SEAL or
            NTLMSSP_NEGOTIATE_SIGN or
            NTLMSSP_NEGOTIATE_KEY_EXCH

        val exportedSessionKey: ByteArray
        val encryptedRandomSessionKey: ByteArray
        if ((negFlags and NTLMSSP_NEGOTIATE_KEY_EXCH) != 0) {
            exportedSessionKey = ByteArray(16).also { random.nextBytes(it) }
            encryptedRandomSessionKey = Rc4State(sessionBaseKey).crypt(exportedSessionKey)
        } else {
            exportedSessionKey = sessionBaseKey
            encryptedRandomSessionKey = ByteArray(0)
        }

        val clientSigningKey = md5(exportedSessionKey + CLIENT_SIGN_MAGIC)
        val serverSigningKey = md5(exportedSessionKey + SERVER_SIGN_MAGIC)
        val clientSealingKey = md5(exportedSessionKey + CLIENT_SEAL_MAGIC)
        val serverSealingKey = md5(exportedSessionKey + SERVER_SEAL_MAGIC)

        val payloadStart = 88 // Fixed Type 3 header with 8-byte Version
        var offset = payloadStart
        val lmOffset = offset; offset += lmResponse.size
        val ntOffset = offset; offset += ntResponse.size
        val domainOffset = offset; offset += domainBytes.size
        val userOffset = offset; offset += userBytes.size
        val wsOffset = offset; offset += wsBytes.size
        val encKeyOffset = offset; offset += encryptedRandomSessionKey.size

        val totalLen = offset
        val bb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put(NTLM_SIGNATURE)
        bb.putInt(3) // MessageType = 3
        putSecBuffer(bb, lmResponse.size, lmOffset)
        putSecBuffer(bb, ntResponse.size, ntOffset)
        putSecBuffer(bb, domainBytes.size, domainOffset)
        putSecBuffer(bb, userBytes.size, userOffset)
        putSecBuffer(bb, wsBytes.size, wsOffset)
        putSecBuffer(bb, encryptedRandomSessionKey.size, encKeyOffset)
        bb.putInt(negFlags)
        // Version (8 bytes)
        bb.put(0x0A); bb.put(0x00); bb.putShort(19041); bb.put(0x00); bb.put(0x00); bb.put(0x00); bb.put(0x0F)
        // MIC placeholder (16 bytes zero; CredSSP does not require Type 3 MIC when TargetInfo has no MsvAvFlags=2)
        bb.put(ByteArray(16))

        bb.put(lmResponse)
        bb.put(ntResponse)
        bb.put(domainBytes)
        bb.put(userBytes)
        bb.put(wsBytes)
        bb.put(encryptedRandomSessionKey)

        return AuthResult(
            authenticateMessage = bb.array(),
            securityContext = NtlmSecurityContext(
                clientSigningKey = clientSigningKey,
                serverSigningKey = serverSigningKey,
                clientSealingKey = clientSealingKey,
                serverSealingKey = serverSealingKey
            )
        )
    }

    /**
     * Extracts raw public key BIT STRING payload bytes from X.509 SubjectPublicKeyInfo
     * per MS-CSSP §3.1.5 ("subjectPublicKey" BIT STRING value without unused-bits byte).
     */
    fun extractPublicKeyBitStringBytes(publicKey: PublicKey): ByteArray {
        val spki = publicKey.encoded
        var pos = 0
        val outer = readDerElement(spki, pos)
        val inner = outer.value
        pos = 0
        // AlgorithmIdentifier SEQUENCE
        val alg = readDerElement(inner, pos)
        pos += alg.totalLength
        // SubjectPublicKey BIT STRING (tag 0x03)
        val bitString = readDerElement(inner, pos)
        if (bitString.tag != 0x03 || bitString.value.isEmpty()) {
            return spki
        }
        return bitString.value.copyOfRange(1, bitString.value.size)
    }

    fun computeClientPubKeyHash(nonce: ByteArray, subjectPublicKeyBytes: ByteArray): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        sha.update(CLIENT_BINDING_PREFIX)
        sha.update(nonce)
        sha.update(subjectPublicKeyBytes)
        return sha.digest()
    }

    fun computeServerPubKeyHash(nonce: ByteArray, subjectPublicKeyBytes: ByteArray): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        sha.update(SERVER_BINDING_PREFIX)
        sha.update(nonce)
        sha.update(subjectPublicKeyBytes)
        return sha.digest()
    }

    fun generateClientNonce(): ByteArray = ByteArray(32).also { random.nextBytes(it) }

    fun encodeTsRequest(
        version: Int = 6,
        negoToken: ByteArray? = null,
        authInfo: ByteArray? = null,
        pubKeyAuth: ByteArray? = null,
        clientNonce: ByteArray? = null
    ): ByteArray {
        val body = ByteArrayOutputStream()
        // [0] version INTEGER
        body.write(derContext(0, derInteger(version)))
        // [1] negoTokens SEQUENCE OF NegoData SEQUENCE { [0] negoToken OCTET STRING }
        if (negoToken != null) {
            val negoData = derSequence(derContext(0, derOctetString(negoToken)))
            val negoTokens = derSequence(negoData)
            body.write(derContext(1, negoTokens))
        }
        // [2] authInfo OCTET STRING
        if (authInfo != null) {
            body.write(derContext(2, derOctetString(authInfo)))
        }
        // [3] pubKeyAuth OCTET STRING
        if (pubKeyAuth != null) {
            body.write(derContext(3, derOctetString(pubKeyAuth)))
        }
        // [5] clientNonce OCTET STRING
        if (clientNonce != null && version >= 5) {
            body.write(derContext(5, derOctetString(clientNonce)))
        }
        return derSequence(body.toByteArray())
    }

    fun encodeTsPasswordCredentials(domain: String, username: String, password: String): ByteArray {
        val passCreds = ByteArrayOutputStream().apply {
            write(derContext(0, derOctetString(domain.toByteArray(Charsets.UTF_16LE))))
            write(derContext(1, derOctetString(username.toByteArray(Charsets.UTF_16LE))))
            write(derContext(2, derOctetString(password.toByteArray(Charsets.UTF_16LE))))
        }.toByteArray()
        val tsPassCredsSeq = derSequence(passCreds)
        val tsCreds = ByteArrayOutputStream().apply {
            write(derContext(0, derInteger(1))) // credType = 1 (password)
            write(derContext(1, derOctetString(tsPassCredsSeq)))
        }.toByteArray()
        return derSequence(tsCreds)
    }

    fun decodeTsRequest(bytes: ByteArray): TsRequestPacket {
        val outer = readDerElement(bytes, 0)
        var pos = 0
        var version = 2
        val negoTokens = mutableListOf<ByteArray>()
        var authInfo: ByteArray? = null
        var pubKeyAuth: ByteArray? = null
        var errorCode: Int? = null
        var clientNonce: ByteArray? = null

        val seqBytes = outer.value
        while (pos < seqBytes.size) {
            val field = readDerElement(seqBytes, pos)
            pos += field.totalLength
            when (field.tag) {
                0xA0 -> { // [0] version
                    val intEl = readDerElement(field.value, 0)
                    version = intEl.value.fold(0) { acc, b -> (acc shl 8) or (b.toInt() and 0xFF) }
                }
                0xA1 -> { // [1] negoTokens
                    val seqOf = readDerElement(field.value, 0)
                    var nPos = 0
                    while (nPos < seqOf.value.size) {
                        val negoData = readDerElement(seqOf.value, nPos)
                        nPos += negoData.totalLength
                        val tokenCtx = readDerElement(negoData.value, 0)
                        val oct = readDerElement(tokenCtx.value, 0)
                        negoTokens.add(oct.value)
                    }
                }
                0xA2 -> {
                    authInfo = readDerElement(field.value, 0).value
                }
                0xA3 -> {
                    pubKeyAuth = readDerElement(field.value, 0).value
                }
                0xA4 -> {
                    val errEl = readDerElement(field.value, 0)
                    errorCode = errEl.value.fold(0) { acc, b -> (acc shl 8) or (b.toInt() and 0xFF) }
                }
                0xA5 -> {
                    clientNonce = readDerElement(field.value, 0).value
                }
            }
        }
        return TsRequestPacket(version, negoTokens, authInfo, pubKeyAuth, errorCode, clientNonce)
    }

    internal fun computeNtowfV2(password: String, username: String, domain: String): ByteArray {
        val md4Hash = md4(password.toByteArray(Charsets.UTF_16LE))
        val identity = (username.uppercase() + domain).toByteArray(Charsets.UTF_16LE)
        return hmacMd5(md4Hash, identity)
    }

    internal fun hmacMd5(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacMD5")
        mac.init(SecretKeySpec(key, "HmacMD5"))
        return mac.doFinal(data)
    }

    internal fun md5(data: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(data)

    /** Pure-Kotlin RFC 1320 MD4 digest (Android JCA omits MD4). */
    internal fun md4(input: ByteArray): ByteArray {
        val bitLen = input.size.toLong() * 8L
        val padLen = ((56 - (input.size + 1) % 64) + 64) % 64
        val padded = ByteArray(input.size + 1 + padLen + 8)
        System.arraycopy(input, 0, padded, 0, input.size)
        padded[input.size] = 0x80.toByte()
        for (k in 0 until 8) {
            padded[padded.size - 8 + k] = ((bitLen ushr (k * 8)) and 0xFF).toByte()
        }

        var a = 0x67452301
        var b = 0xefcdab89.toInt()
        var c = 0x98badcfe.toInt()
        var d = 0x10325476

        val x = IntArray(16)
        var offset = 0
        while (offset < padded.size) {
            for (j in 0 until 16) {
                val p = offset + j * 4
                x[j] = (padded[p].toInt() and 0xFF) or
                    ((padded[p + 1].toInt() and 0xFF) shl 8) or
                    ((padded[p + 2].toInt() and 0xFF) shl 16) or
                    ((padded[p + 3].toInt() and 0xFF) shl 24)
            }
            val aa = a; val bb = b; val cc = c; val dd = d

            // Round 1
            for (j in 0 until 16 step 4) {
                a = rotLeft(a + ((b and c) or (b.inv() and d)) + x[j], 3)
                d = rotLeft(d + ((a and b) or (a.inv() and c)) + x[j + 1], 7)
                c = rotLeft(c + ((d and a) or (d.inv() and b)) + x[j + 2], 11)
                b = rotLeft(b + ((c and d) or (c.inv() and a)) + x[j + 3], 19)
            }
            // Round 2
            for (j in 0 until 4) {
                val c2 = 0x5a827999
                a = rotLeft(a + ((b and c) or (b and d) or (c and d)) + x[j] + c2, 3)
                d = rotLeft(d + ((a and b) or (a and c) or (b and c)) + x[j + 4] + c2, 5)
                c = rotLeft(c + ((d and a) or (d and b) or (a and b)) + x[j + 8] + c2, 9)
                b = rotLeft(b + ((c and d) or (c and a) or (d and a)) + x[j + 12] + c2, 13)
            }
            // Round 3
            val order3 = intArrayOf(0, 2, 1, 3)
            for (j in order3) {
                val c3 = 0x6ed9eba1
                a = rotLeft(a + (b xor c xor d) + x[j] + c3, 3)
                d = rotLeft(d + (a xor b xor c) + x[j + 8] + c3, 9)
                c = rotLeft(c + (d xor a xor b) + x[j + 4] + c3, 11)
                b = rotLeft(b + (c xor d xor a) + x[j + 12] + c3, 15)
            }

            a += aa; b += bb; c += cc; d += dd
            offset += 64
        }

        return ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(a).putInt(b).putInt(c).putInt(d).array()
    }

    private fun rotLeft(v: Int, s: Int): Int = (v shl s) or (v ushr (32 - s))

    private fun intToLeBytes(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte()
    )

    private fun putSecBuffer(bb: ByteBuffer, len: Int, offset: Int) {
        bb.putShort(len.toShort())
        bb.putShort(len.toShort())
        bb.putInt(if (len == 0) 0 else offset)
    }

    private data class DerElement(val tag: Int, val value: ByteArray, val totalLength: Int)

    private fun readDerElement(bytes: ByteArray, offset: Int): DerElement {
        if (offset >= bytes.size) throw IllegalStateException("Unexpected end of DER stream at $offset")
        val tag = bytes[offset].toInt() and 0xFF
        var pos = offset + 1
        val firstLen = bytes[pos++].toInt() and 0xFF
        val len = if ((firstLen and 0x80) == 0) {
            firstLen
        } else {
            val numBytes = firstLen and 0x7F
            var acc = 0
            repeat(numBytes) {
                acc = (acc shl 8) or (bytes[pos++].toInt() and 0xFF)
            }
            acc
        }
        if (pos + len > bytes.size) {
            throw IllegalStateException("Truncated DER element tag=0x${tag.toString(16)} len=$len")
        }
        return DerElement(tag, bytes.copyOfRange(pos, pos + len), (pos + len) - offset)
    }

    private fun derLength(len: Int): ByteArray = when {
        len < 0x80 -> byteArrayOf(len.toByte())
        len <= 0xFF -> byteArrayOf(0x81.toByte(), len.toByte())
        len <= 0xFFFF -> byteArrayOf(0x82.toByte(), (len shr 8).toByte(), len.toByte())
        else -> byteArrayOf(0x83.toByte(), (len shr 16).toByte(), (len shr 8).toByte(), len.toByte())
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray =
        byteArrayOf(tag.toByte()) + derLength(content.size) + content

    private fun derSequence(content: ByteArray): ByteArray = derTag(0x30, content)
    private fun derContext(index: Int, content: ByteArray): ByteArray = derTag(0xA0 or (index and 0x1F), content)
    private fun derOctetString(content: ByteArray): ByteArray = derTag(0x04, content)
    private fun derInteger(value: Int): ByteArray {
        val raw = when {
            value < 0x80 -> byteArrayOf(value.toByte())
            value <= 0x7FFF -> byteArrayOf((value shr 8).toByte(), value.toByte())
            else -> byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte())
        }
        return derTag(0x02, raw)
    }
}
