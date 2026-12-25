package com.example.core.tailnet

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocketFactory

/**
 * Pure-Kotlin cryptographic primitives & TS2021 control-plane protocol client
 * compatible with **Tailscale Cloud** (`controlplane.tailscale.com`) and **Headscale** (v0.22–v0.25+).
 *
 * Implements:
 * - RFC 7693 **BLAKE2s-256**
 * - RFC 7748 **X25519** scalar multiplication
 * - RFC 7539 / RFC 8439 **ChaCha20-Poly1305** AEAD (with pure-Kotlin Poly1305/ChaCha20 + JCA)
 * - **Noise_IK_25519_ChaChaPoly_BLAKE2s** (`controlbase` framing) over HTTP Upgrade (`/ts2021`)
 * - Minimal RFC 7540 **HTTP/2** client for `/machine/register` and `/machine/map`
 */
object TailscaleCryptoPrimitives {
    private val BLAKE2S_IV = intArrayOf(
        0x6A09E667, 0xBB67AE85.toInt(), 0x3C6EF372, 0xA54FF53A.toInt(),
        0x510E527F, 0x9B05688C.toInt(), 0x1F83D9AB, 0x5BE0CD19
    )

    private val BLAKE2S_SIGMA = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
        intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3),
        intArrayOf(11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4),
        intArrayOf(7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8),
        intArrayOf(9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13),
        intArrayOf(2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9),
        intArrayOf(12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11),
        intArrayOf(13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10),
        intArrayOf(6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5),
        intArrayOf(10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0)
    )

    fun blake2s256(data: ByteArray, key: ByteArray = ByteArray(0)): ByteArray {
        require(key.size <= 32)
        val h = BLAKE2S_IV.clone()
        h[0] = h[0] xor (0x01010000 or (key.size shl 8) or 32)

        val blocks = mutableListOf<ByteArray>()
        if (key.isNotEmpty()) {
            blocks.add(ByteArray(64).also { System.arraycopy(key, 0, it, 0, key.size) })
        }
        if (data.isEmpty() && key.isEmpty()) {
            blocks.add(ByteArray(64))
        } else if (data.isNotEmpty()) {
            var pos = 0
            while (pos < data.size) {
                val blk = ByteArray(64)
                val len = minOf(64, data.size - pos)
                System.arraycopy(data, pos, blk, 0, len)
                blocks.add(blk)
                pos += len
            }
        }

        val totalDataBytes = (if (key.isNotEmpty()) 64 else 0) + data.size
        var t = 0L
        for (idx in blocks.indices) {
            val isLast = idx == blocks.lastIndex
            t = if (isLast) totalDataBytes.toLong() else ((idx + 1) * 64L)
            blake2sCompress(h, blocks[idx], t, isLast)
        }

        val out = ByteArray(32)
        for (i in 0 until 8) {
            val w = h[i]
            out[i * 4] = (w and 0xFF).toByte()
            out[i * 4 + 1] = ((w ushr 8) and 0xFF).toByte()
            out[i * 4 + 2] = ((w ushr 16) and 0xFF).toByte()
            out[i * 4 + 3] = ((w ushr 24) and 0xFF).toByte()
        }
        return out
    }

    private fun blake2sCompress(h: IntArray, block: ByteArray, t: Long, isLast: Boolean) {
        val m = IntArray(16) { i ->
            val o = i * 4
            (block[o].toInt() and 0xFF) or
                ((block[o + 1].toInt() and 0xFF) shl 8) or
                ((block[o + 2].toInt() and 0xFF) shl 16) or
                ((block[o + 3].toInt() and 0xFF) shl 24)
        }
        val v = IntArray(16)
        System.arraycopy(h, 0, v, 0, 8)
        System.arraycopy(BLAKE2S_IV, 0, v, 8, 8)
        v[12] = v[12] xor (t and 0xFFFFFFFFL).toInt()
        v[13] = v[13] xor ((t ushr 32) and 0xFFFFFFFFL).toInt()
        if (isLast) v[14] = v[14].inv()

        fun g(a: Int, b: Int, c: Int, d: Int, x: Int, y: Int) {
            v[a] = v[a] + v[b] + x
            v[d] = Integer.rotateRight(v[d] xor v[a], 16)
            v[c] = v[c] + v[d]
            v[b] = Integer.rotateRight(v[b] xor v[c], 12)
            v[a] = v[a] + v[b] + y
            v[d] = Integer.rotateRight(v[d] xor v[a], 8)
            v[c] = v[c] + v[d]
            v[b] = Integer.rotateRight(v[b] xor v[c], 7)
        }

        for (round in 0 until 10) {
            val s = BLAKE2S_SIGMA[round]
            g(0, 4, 8, 12, m[s[0]], m[s[1]])
            g(1, 5, 9, 13, m[s[2]], m[s[3]])
            g(2, 6, 10, 14, m[s[4]], m[s[5]])
            g(3, 7, 11, 15, m[s[6]], m[s[7]])
            g(0, 5, 10, 15, m[s[8]], m[s[9]])
            g(1, 6, 11, 12, m[s[10]], m[s[11]])
            g(2, 7, 8, 13, m[s[12]], m[s[13]])
            g(3, 4, 9, 14, m[s[14]], m[s[15]])
        }
        for (i in 0 until 8) {
            h[i] = h[i] xor v[i] xor v[i + 8]
        }
    }

    fun hmacBlake2s(key: ByteArray, data: ByteArray): ByteArray {
        val kPad = ByteArray(64)
        val kNorm = if (key.size > 64) blake2s256(key) else key
        System.arraycopy(kNorm, 0, kPad, 0, kNorm.size)
        val ipad = ByteArray(64) { i -> (kPad[i].toInt() xor 0x36).toByte() }
        val opad = ByteArray(64) { i -> (kPad[i].toInt() xor 0x5C).toByte() }
        val inner = blake2s256(ipad + data)
        return blake2s256(opad + inner)
    }

    fun hkdfBlake2s2(chainingKey: ByteArray, ikm: ByteArray): Pair<ByteArray, ByteArray> {
        val tempKey = hmacBlake2s(chainingKey, ikm)
        val out1 = hmacBlake2s(tempKey, byteArrayOf(0x01))
        val out2 = hmacBlake2s(tempKey, out1 + byteArrayOf(0x02))
        return out1 to out2
    }

    fun hkdfBlake2s3(chainingKey: ByteArray, ikm: ByteArray): Triple<ByteArray, ByteArray, ByteArray> {
        val tempKey = hmacBlake2s(chainingKey, ikm)
        val out1 = hmacBlake2s(tempKey, byteArrayOf(0x01))
        val out2 = hmacBlake2s(tempKey, out1 + byteArrayOf(0x02))
        val out3 = hmacBlake2s(tempKey, out2 + byteArrayOf(0x03))
        return Triple(out1, out2, out3)
    }

    // --- RFC 7748 X25519 ---
    private val P_25519 = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24 = BigInteger.valueOf(121665)

    fun x25519PublicBase(privateKey32: ByteArray): ByteArray {
        val base = ByteArray(32).apply { this[0] = 9 }
        return x25519(privateKey32, base)
    }

    fun x25519(scalar32: ByteArray, uBytes32: ByteArray): ByteArray {
        require(scalar32.size == 32 && uBytes32.size == 32)
        val kBytes = scalar32.clone().apply {
            this[0] = (this[0].toInt() and 248).toByte()
            this[31] = (this[31].toInt() and 127).toByte()
            this[31] = (this[31].toInt() or 64).toByte()
        }
        val uClean = uBytes32.clone().apply { this[31] = (this[31].toInt() and 127).toByte() }
        val x1 = decodeLittleEndian(uClean).mod(P_25519)

        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = x1
        var z3 = BigInteger.ONE
        var swap = 0

        for (t in 254 downTo 0) {
            val kt = ((kBytes[t ushr 3].toInt() ushr (t and 7)) and 1)
            swap = swap xor kt
            if (swap != 0) {
                val tx = x2; x2 = x3; x3 = tx
                val tz = z2; z2 = z3; z3 = tz
            }
            swap = kt

            val a = x2.add(z2).mod(P_25519)
            val aa = a.multiply(a).mod(P_25519)
            val b = x2.subtract(z2).mod(P_25519)
            val bb = b.multiply(b).mod(P_25519)
            val e = aa.subtract(bb).mod(P_25519)
            val c = x3.add(z3).mod(P_25519)
            val d = x3.subtract(z3).mod(P_25519)
            val da = d.multiply(a).mod(P_25519)
            val cb = c.multiply(b).mod(P_25519)
            val x3Sum = da.add(cb).mod(P_25519)
            x3 = x3Sum.multiply(x3Sum).mod(P_25519)
            val z3Diff = da.subtract(cb).mod(P_25519)
            z3 = x1.multiply(z3Diff.multiply(z3Diff).mod(P_25519)).mod(P_25519)
            x2 = aa.multiply(bb).mod(P_25519)
            z2 = e.multiply(aa.add(A24.multiply(e)).mod(P_25519)).mod(P_25519)
        }
        if (swap != 0) {
            val tx = x2; x2 = x3; x3 = tx
            val tz = z2; z2 = z3; z3 = tz
        }
        val res = x2.multiply(z2.modInverse(P_25519)).mod(P_25519)
        return encodeLittleEndian32(res)
    }

    private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
        val be = ByteArray(bytes.size + 1)
        for (i in bytes.indices) {
            be[bytes.size - i] = bytes[i]
        }
        return BigInteger(1, be)
    }

    private fun encodeLittleEndian32(v: BigInteger): ByteArray {
        val raw = v.toByteArray()
        val out = ByteArray(32)
        for (i in 0 until minOf(32, raw.size)) {
            out[i] = raw[raw.size - 1 - i]
        }
        return out
    }

    // --- RFC 8439 ChaCha20-Poly1305 AEAD ---
    fun chachaNonce(counter: Long): ByteArray = ByteArray(12).apply {
        ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).putLong(4, counter)
    }

    fun chacha20Poly1305Encrypt(
        key32: ByteArray,
        nonce12: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray
    ): ByteArray {
        return runCatching {
            val cipher = Cipher.getInstance("ChaCha20-Poly1305")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key32, "ChaCha20"), IvParameterSpec(nonce12))
            if (aad.isNotEmpty()) cipher.updateAAD(aad)
            cipher.doFinal(plaintext)
        }.getOrElse {
            pureChacha20Poly1305Encrypt(key32, nonce12, plaintext, aad)
        }
    }

    fun chacha20Poly1305Decrypt(
        key32: ByteArray,
        nonce12: ByteArray,
        ciphertextWithTag: ByteArray,
        aad: ByteArray
    ): ByteArray {
        require(ciphertextWithTag.size >= 16) { "AEAD ciphertext too short" }
        return runCatching {
            val cipher = Cipher.getInstance("ChaCha20-Poly1305")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key32, "ChaCha20"), IvParameterSpec(nonce12))
            if (aad.isNotEmpty()) cipher.updateAAD(aad)
            cipher.doFinal(ciphertextWithTag)
        }.getOrElse {
            pureChacha20Poly1305Decrypt(key32, nonce12, ciphertextWithTag, aad)
        }
    }

    private fun chacha20Block(key32: ByteArray, counter: Int, nonce12: ByteArray): ByteArray {
        val st = IntArray(16)
        st[0] = 0x61707865
        st[1] = 0x3320646E
        st[2] = 0x79622D32
        st[3] = 0x6B206574
        for (i in 0 until 8) st[4 + i] = leInt(key32, i * 4)
        st[12] = counter
        st[13] = leInt(nonce12, 0)
        st[14] = leInt(nonce12, 4)
        st[15] = leInt(nonce12, 8)
        val x = st.clone()
        fun qr(a: Int, b: Int, c: Int, d: Int) {
            x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] xor x[a], 16)
            x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] xor x[c], 12)
            x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] xor x[a], 8)
            x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] xor x[c], 7)
        }
        repeat(10) {
            qr(0, 4, 8, 12); qr(1, 5, 9, 13); qr(2, 6, 10, 14); qr(3, 7, 11, 15)
            qr(0, 5, 10, 15); qr(1, 6, 11, 12); qr(2, 7, 8, 13); qr(3, 4, 9, 14)
        }
        val out = ByteArray(64)
        for (i in 0 until 16) {
            val v = x[i] + st[i]
            out[i * 4] = (v and 0xFF).toByte()
            out[i * 4 + 1] = ((v ushr 8) and 0xFF).toByte()
            out[i * 4 + 2] = ((v ushr 16) and 0xFF).toByte()
            out[i * 4 + 3] = ((v ushr 24) and 0xFF).toByte()
        }
        return out
    }

    private fun chacha20Xor(key32: ByteArray, startCounter: Int, nonce12: ByteArray, input: ByteArray): ByteArray {
        val out = ByteArray(input.size)
        var counter = startCounter
        var pos = 0
        while (pos < input.size) {
            val ks = chacha20Block(key32, counter++, nonce12)
            val len = minOf(64, input.size - pos)
            for (i in 0 until len) out[pos + i] = (input[pos + i].toInt() xor ks[i].toInt()).toByte()
            pos += len
        }
        return out
    }

    private val POLY_P = BigInteger.ONE.shiftLeft(130).subtract(BigInteger.valueOf(5))

    private fun poly1305Tag(otk32: ByteArray, aad: ByteArray, ciphertext: ByteArray): ByteArray {
        val rBytes = otk32.copyOfRange(0, 16)
        rBytes[3] = (rBytes[3].toInt() and 15).toByte()
        rBytes[7] = (rBytes[7].toInt() and 15).toByte()
        rBytes[11] = (rBytes[11].toInt() and 15).toByte()
        rBytes[15] = (rBytes[15].toInt() and 15).toByte()
        rBytes[4] = (rBytes[4].toInt() and 252).toByte()
        rBytes[8] = (rBytes[8].toInt() and 252).toByte()
        rBytes[12] = (rBytes[12].toInt() and 252).toByte()
        val r = decodeLittleEndian(rBytes)
        val s = decodeLittleEndian(otk32.copyOfRange(16, 32))

        val macData = ByteArrayOutputStream().apply {
            write(aad)
            val aadPad = (16 - (aad.size % 16)) % 16
            repeat(aadPad) { write(0) }
            write(ciphertext)
            val ctPad = (16 - (ciphertext.size % 16)) % 16
            repeat(ctPad) { write(0) }
            val lens = ByteArray(16)
            ByteBuffer.wrap(lens).order(ByteOrder.LITTLE_ENDIAN)
                .putLong(0, aad.size.toLong())
                .putLong(8, ciphertext.size.toLong())
            write(lens)
        }.toByteArray()

        var acc = BigInteger.ZERO
        var pos = 0
        while (pos < macData.size) {
            val end = minOf(pos + 16, macData.size)
            val block = macData.copyOfRange(pos, end) + byteArrayOf(0x01)
            acc = acc.add(decodeLittleEndian(block)).multiply(r).mod(POLY_P)
            pos = end
        }
        acc = acc.add(s)
        val out = ByteArray(16)
        val raw = acc.toByteArray()
        for (i in 0 until minOf(16, raw.size)) {
            out[i] = raw[raw.size - 1 - i]
        }
        return out
    }

    private fun pureChacha20Poly1305Encrypt(
        key32: ByteArray,
        nonce12: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray
    ): ByteArray {
        val otk = chacha20Block(key32, 0, nonce12).copyOfRange(0, 32)
        val ct = chacha20Xor(key32, 1, nonce12, plaintext)
        val tag = poly1305Tag(otk, aad, ct)
        return ct + tag
    }

    private fun pureChacha20Poly1305Decrypt(
        key32: ByteArray,
        nonce12: ByteArray,
        ctWithTag: ByteArray,
        aad: ByteArray
    ): ByteArray {
        val ct = ctWithTag.copyOfRange(0, ctWithTag.size - 16)
        val tag = ctWithTag.copyOfRange(ctWithTag.size - 16, ctWithTag.size)
        val otk = chacha20Block(key32, 0, nonce12).copyOfRange(0, 32)
        val expectedTag = poly1305Tag(otk, aad, ct)
        var diff = 0
        for (i in 0 until 16) diff = diff or (tag[i].toInt() xor expectedTag[i].toInt())
        if (diff != 0) throw SecurityException("ChaCha20-Poly1305 authentication failed")
        return chacha20Xor(key32, 1, nonce12, ct)
    }

    private fun leInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
}

/**
 * Symmetric + Handshake Noise_IK_25519_ChaChaPoly_BLAKE2s session for Tailscale / Headscale TS2021.
 */
class TailscaleNoiseSession(
    private val localStaticPriv32: ByteArray,
    private val remoteStaticPub32: ByteArray,
    private val protocolVersion: Int = 109
) {
    private val localStaticPub32 = TailscaleCryptoPrimitives.x25519PublicBase(localStaticPriv32)
    private val rng = SecureRandom()

    private var txKey: ByteArray? = null
    private var rxKey: ByteArray? = null
    private var txNonce = 0L
    private var rxNonce = 0L

    fun handshake(input: InputStream, output: OutputStream) {
        val protoBytes = "Noise_IK_25519_ChaChaPoly_BLAKE2s".toByteArray(Charsets.US_ASCII)
        var h = TailscaleCryptoPrimitives.blake2s256(protoBytes)
        var ck = h.clone()

        fun mixHash(data: ByteArray) {
            h = TailscaleCryptoPrimitives.blake2s256(h + data)
        }

        var cipherKey: ByteArray? = null
        var cipherNonce = 0L

        fun mixKey(ikm: ByteArray) {
            val (nextCk, k) = TailscaleCryptoPrimitives.hkdfBlake2s2(ck, ikm)
            ck = nextCk
            cipherKey = k
            cipherNonce = 0L
        }

        fun encryptAndHash(plain: ByteArray): ByteArray {
            val k = cipherKey ?: return plain.also { mixHash(it) }
            val ct = TailscaleCryptoPrimitives.chacha20Poly1305Encrypt(
                key32 = k,
                nonce12 = TailscaleCryptoPrimitives.chachaNonce(cipherNonce++),
                plaintext = plain,
                aad = h
            )
            mixHash(ct)
            return ct
        }

        fun decryptAndHash(ct: ByteArray): ByteArray {
            val k = cipherKey ?: return ct.also { mixHash(it) }
            val plain = TailscaleCryptoPrimitives.chacha20Poly1305Decrypt(
                key32 = k,
                nonce12 = TailscaleCryptoPrimitives.chachaNonce(cipherNonce++),
                ciphertextWithTag = ct,
                aad = h
            )
            mixHash(ct)
            return plain
        }

        val prologue = "Tailscale Control Protocol v".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(((protocolVersion ushr 8) and 0xFF).toByte(), (protocolVersion and 0xFF).toByte())
        mixHash(prologue)
        mixHash(remoteStaticPub32) // <- s

        // Initiator e, es, s, ss
        val ephemPriv = ByteArray(32).also { rng.nextBytes(it) }
        val ephemPub = TailscaleCryptoPrimitives.x25519PublicBase(ephemPriv)
        mixHash(ephemPub)
        mixKey(TailscaleCryptoPrimitives.x25519(ephemPriv, remoteStaticPub32)) // es
        val encStatic = encryptAndHash(localStaticPub32) // s
        mixKey(TailscaleCryptoPrimitives.x25519(localStaticPriv32, remoteStaticPub32)) // ss
        val encPayload = encryptAndHash(ByteArray(0))

        val bodyLen = 2 + ephemPub.size + encStatic.size + encPayload.size
        val initMsg = ByteArrayOutputStream(3 + bodyLen).apply {
            write(0x01) // msgTypeInitiation
            write((bodyLen ushr 8) and 0xFF)
            write(bodyLen and 0xFF)
            write((protocolVersion ushr 8) and 0xFF)
            write(protocolVersion and 0xFF)
            write(ephemPub)
            write(encStatic)
            write(encPayload)
        }.toByteArray()
        output.write(initMsg)
        output.flush()

        // Responder <- e, ee, se
        val msgType = input.read()
        if (msgType != 0x02) throw IllegalStateException("Unexpected Noise handshake response type: $msgType")
        val lenHi = input.read()
        val lenLo = input.read()
        val respLen = ((lenHi and 0xFF) shl 8) or (lenLo and 0xFF)
        if (respLen < 48) throw IllegalStateException("Noise response too short: $respLen")
        val respBody = input.readExact(respLen)
        val rePub = respBody.copyOfRange(0, 32)
        val remPayload = respBody.copyOfRange(32, respBody.size)
        mixHash(rePub)
        mixKey(TailscaleCryptoPrimitives.x25519(ephemPriv, rePub)) // ee
        mixKey(TailscaleCryptoPrimitives.x25519(localStaticPriv32, rePub)) // se
        decryptAndHash(remPayload)

        val (k1, k2) = TailscaleCryptoPrimitives.hkdfBlake2s2(ck, ByteArray(0))
        txKey = k1
        rxKey = k2
        txNonce = 0L
        rxNonce = 0L
    }

    @Synchronized
    fun writeRecord(output: OutputStream, plain: ByteArray) {
        val k = txKey ?: error("Noise transport not established")
        val maxChunk = 4096
        var pos = 0
        while (pos < plain.size) {
            val len = minOf(maxChunk, plain.size - pos)
            val chunk = plain.copyOfRange(pos, pos + len)
            val ct = TailscaleCryptoPrimitives.chacha20Poly1305Encrypt(
                key32 = k,
                nonce12 = TailscaleCryptoPrimitives.chachaNonce(txNonce++),
                plaintext = chunk,
                aad = ByteArray(0)
            )
            output.write(0x04) // msgTypeRecord
            output.write((ct.size ushr 8) and 0xFF)
            output.write(ct.size and 0xFF)
            output.write(ct)
            pos += len
        }
        output.flush()
    }

    fun readRecord(input: InputStream): ByteArray {
        val k = rxKey ?: error("Noise transport not established")
        val hdr = input.readExact(3)
        val msgType = hdr[0].toInt() and 0xFF
        val len = ((hdr[1].toInt() and 0xFF) shl 8) or (hdr[2].toInt() and 0xFF)
        if (msgType != 0x04) throw IllegalStateException("Unexpected Noise record type: $msgType")
        val ct = input.readExact(len)
        return TailscaleCryptoPrimitives.chacha20Poly1305Decrypt(
            key32 = k,
            nonce12 = TailscaleCryptoPrimitives.chachaNonce(rxNonce++),
            ciphertextWithTag = ct,
            aad = ByteArray(0)
        )
    }

    private fun InputStream.readExact(count: Int): ByteArray {
        val buf = ByteArray(count)
        var pos = 0
        while (pos < count) {
            val n = read(buf, pos, count - pos)
            if (n < 0) throw EOFException("Unexpected EOF reading Noise stream")
            pos += n
        }
        return buf
    }
}

/**
 * Tailscale & Headscale control-plane HTTP/2 + Noise TS2021 client.
 */
object TailnetControlProtocol {
    fun buildRegisterRequestJson(
        nodeKeyHex: String,
        hostname: String,
        authKey: String
    ): JSONObject = JSONObject().apply {
        put("Version", 109)
        put("NodeKey", "nodekey:$nodeKeyHex")
        put("Hostinfo", JSONObject().apply {
            put("Hostname", hostname.ifBlank { "docklink-android" })
            put("OS", "android")
            put("OSVersion", android.os.Build.VERSION.RELEASE ?: "14")
            put("DeviceModel", android.os.Build.MODEL ?: "Android")
        })
        if (authKey.isNotBlank()) {
            put("Auth", JSONObject().apply {
                put("AuthKey", authKey.trim())
            })
        }
        put("Followup", "")
    }

    fun buildMapRequestJson(
        nodeKeyHex: String,
        discoKeyHex: String,
        config: EmbeddedTailnetConfig,
        stream: Boolean = true
    ): JSONObject = JSONObject().apply {
        put("Version", 109)
        put("Compress", "")
        put("KeepAlive", true)
        put("NodeKey", "nodekey:$nodeKeyHex")
        put("DiscoKey", "discokey:$discoKeyHex")
        put("Stream", stream)
        put("Hostinfo", JSONObject().apply {
            put("Hostname", config.hostname.ifBlank { "docklink-android" })
            put("OS", "android")
            val routes = config.advertiseRoutes.split(",", ";", " ")
                .map { it.trim() }
                .filter { it.contains("/") }
            if (routes.isNotEmpty()) {
                put("RoutableIPs", JSONArray(routes))
            }
        })
        put("OmitPeers", false)
    }

    fun parseControlPublicKeyHex(rawBody: String): String? {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
            val candidate = obj.optString("publicKey", "")
                .ifBlank { obj.optString("PublicKey", "") }
                .ifBlank { obj.optString("legacyPublicKey", "") }
            return normalizeKeyHex(candidate)
        }
        return normalizeKeyHex(trimmed)
    }

    fun normalizeKeyHex(raw: String): String? {
        val hex = raw.trim()
            .removePrefix("mkey:")
            .removePrefix("nodekey:")
            .removePrefix("discokey:")
            .trim()
            .lowercase()
        return if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) hex else null
    }

    fun parseRegisterResponse(jsonText: String): TailnetControlRegistrationResult {
        val obj = JSONObject(jsonText)
        val authorized = obj.optBoolean("MachineAuthorized", false) ||
            obj.optBoolean("NodeKeyExpired", false).not() &&
            obj.optString("AuthURL", "").isBlank() &&
            obj.has("User")
        val loginObj = obj.optJSONObject("User") ?: obj.optJSONObject("Login")
        val loginName = loginObj?.optString("LoginName", "").orEmpty()
            .ifBlank { loginObj?.optString("DisplayName", "").orEmpty() }
        return TailnetControlRegistrationResult(
            machineAuthorized = authorized,
            authUrl = obj.optString("AuthURL", ""),
            error = obj.optString("Error", ""),
            userLogin = loginName
        )
    }

    fun parseMapResponse(jsonText: String): TailnetControlMapSnapshot {
        val obj = JSONObject(jsonText)
        val node = obj.optJSONObject("Node")
        val addresses = mutableListOf<String>()
        node?.optJSONArray("Addresses")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { addresses.add(it) }
            }
        }
        val ipv4 = addresses.firstOrNull { !it.contains(":") }?.substringBefore("/") ?: ""
        val ipv6 = addresses.firstOrNull { it.contains(":") }?.substringBefore("/") ?: ""
        val magicName = node?.optString("Name", "").orEmpty().trimEnd('.')

        val dnsConfig = obj.optJSONObject("DNSConfig")
        val domains = dnsConfig?.optJSONArray("Domains")
        val dnsSuffix = if (domains != null && domains.length() > 0) {
            domains.optString(0, "").trimEnd('.')
        } else {
            magicName.substringAfter('.', "")
        }
        val dnsServers = mutableListOf<String>()
        dnsConfig?.optJSONArray("Resolvers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i)?.optString("Addr", "").orEmpty().substringBefore(":")
                if (r.isNotBlank()) dnsServers.add(r)
            }
        }
        if (dnsServers.isEmpty()) {
            dnsServers.add("100.100.100.100")
        }

        val peers = mutableListOf<TailnetPeerInfo>()
        obj.optJSONArray("Peers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val pAddrs = mutableListOf<String>()
                p.optJSONArray("Addresses")?.let { pa ->
                    for (j in 0 until pa.length()) {
                        pa.optString(j).takeIf { it.isNotBlank() }?.let { pAddrs.add(it) }
                    }
                }
                val pAllowed = mutableListOf<String>()
                p.optJSONArray("AllowedIPs")?.let { pa ->
                    for (j in 0 until pa.length()) {
                        pa.optString(j).takeIf { it.isNotBlank() }?.let { pAllowed.add(it) }
                    }
                }
                if (pAllowed.isEmpty()) pAllowed.addAll(pAddrs)

                val pEndpoints = mutableListOf<String>()
                p.optJSONArray("Endpoints")?.let { ea ->
                    for (j in 0 until ea.length()) {
                        ea.optString(j).takeIf { it.isNotBlank() }?.let { pEndpoints.add(it) }
                    }
                }
                val dns = p.optString("Name", "").trimEnd('.')
                val hi = p.optJSONObject("Hostinfo")
                val host = hi?.optString("Hostname", "").orEmpty()
                    .ifBlank { dns.substringBefore('.') }
                    .ifBlank { pAddrs.firstOrNull()?.substringBefore("/") ?: "peer-${i + 1}" }
                val derpId = p.optInt("HomeDERP", 0)
                val derpStr = p.optString("DERP", "").ifBlank { if (derpId > 0) "derp-$derpId" else "" }
                val online = if (p.has("Online")) p.optBoolean("Online", false) else pEndpoints.isNotEmpty()
                val exitOpt = pAllowed.any { it == "0.0.0.0/0" || it == "::/0" }

                peers.add(
                    TailnetPeerInfo(
                        id = p.optLong("ID", (i + 1).toLong()),
                        hostname = host,
                        dnsName = dns,
                        tailnetIp = pAddrs.firstOrNull { !it.contains(":") }?.substringBefore("/").orEmpty(),
                        nodeKeyHex = normalizeKeyHex(p.optString("Key", "")).orEmpty(),
                        allowedIps = pAllowed,
                        endpoints = pEndpoints,
                        derpRegion = derpStr,
                        isOnline = online,
                        isExitNodeOption = exitOpt
                    )
                )
            }
        }

        val derpMap = mutableMapOf<Int, String>()
        obj.optJSONObject("DERPMap")?.optJSONObject("Regions")?.let { regions ->
            val keys = regions.keys()
            while (keys.hasNext()) {
                val idStr = keys.next()
                val reg = regions.optJSONObject(idStr) ?: continue
                val id = reg.optInt("RegionID", idStr.toIntOrNull() ?: 0)
                val code = reg.optString("RegionCode", reg.optString("RegionName", "derp-$id"))
                if (id > 0) derpMap[id] = code
            }
        }

        return TailnetControlMapSnapshot(
            nodeIpV4 = ipv4,
            nodeIpV6 = ipv6,
            assignedAddresses = addresses,
            magicDnsName = magicName,
            magicDnsSuffix = dnsSuffix,
            dnsServers = dnsServers,
            peers = peers,
            derpRegions = derpMap
        )
    }

    /**
     * Opens a `/ts2021` Noise-upgraded HTTP/2 transport to either Tailscale Cloud or Headscale,
     * falling back gracefully when HTTP/2 / TS2021 upgrade succeeds or returning the failure reason.
     */
    class Ts2021ControlConnection(
        private val rawSocket: Socket,
        private val noise: TailscaleNoiseSession,
        private val hostHeader: String,
        private val scheme: String
    ) : AutoCloseable {
        private val rxBuffer = ByteArrayOutputStream()
        private var nextStreamId = 1

        fun startHttp2() {
            val preface = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".toByteArray(Charsets.US_ASCII)
            val emptySettings = buildH2Frame(type = 0x04, flags = 0, streamId = 0, payload = ByteArray(0))
            noise.writeRecord(rawSocket.getOutputStream(), preface + emptySettings)
        }

        fun postJson(path: String, jsonBody: JSONObject, timeoutMs: Int = 20_000): JSONObject {
            rawSocket.soTimeout = timeoutMs
            val streamId = nextStreamId
            nextStreamId += 2
            val bodyBytes = jsonBody.toString().toByteArray(Charsets.UTF_8)

            val hpack = ByteArrayOutputStream().apply {
                writeLiteralHeader(":method", "POST")
                writeLiteralHeader(":path", path)
                writeLiteralHeader(":scheme", scheme)
                writeLiteralHeader(":authority", hostHeader)
                writeLiteralHeader("content-type", "application/json")
                writeLiteralHeader("content-length", bodyBytes.size.toString())
            }.toByteArray()

            val hdrFrame = buildH2Frame(type = 0x01, flags = 0x04, streamId = streamId, payload = hpack)
            val dataFrame = buildH2Frame(type = 0x00, flags = 0x01, streamId = streamId, payload = bodyBytes)
            noise.writeRecord(rawSocket.getOutputStream(), hdrFrame + dataFrame)

            val responseBody = ByteArrayOutputStream()
            while (true) {
                val (type, flags, sid, payload) = readNextH2Frame()
                when (type) {
                    0x04 -> {
                        // SETTINGS
                        if ((flags and 0x01) == 0) {
                            val ack = buildH2Frame(type = 0x04, flags = 0x01, streamId = 0, payload = ByteArray(0))
                            noise.writeRecord(rawSocket.getOutputStream(), ack)
                        }
                    }
                    0x06 -> {
                        // PING
                        if ((flags and 0x01) == 0 && payload.size == 8) {
                            val pong = buildH2Frame(type = 0x06, flags = 0x01, streamId = 0, payload = payload)
                            noise.writeRecord(rawSocket.getOutputStream(), pong)
                        }
                    }
                    0x00 -> {
                        // DATA
                        if (sid == streamId) {
                            responseBody.write(payload)
                            if ((flags and 0x01) != 0) break
                        }
                    }
                    0x01 -> {
                        // HEADERS
                        if (sid == streamId && (flags and 0x01) != 0) {
                            break
                        }
                    }
                    0x03 -> {
                        // RST_STREAM
                        if (sid == streamId) throw IllegalStateException("Control stream $streamId reset")
                    }
                    0x07 -> {
                        // GOAWAY
                        if (responseBody.size() > 0) break
                        throw IllegalStateException("Control plane closed HTTP/2 session (GOAWAY)")
                    }
                }
            }
            val text = String(responseBody.toByteArray(), Charsets.UTF_8).trim()
            if (text.isBlank()) throw IllegalStateException("Empty JSON response on $path")
            return JSONObject(text)
        }

        private data class H2Frame(val type: Int, val flags: Int, val streamId: Int, val payload: ByteArray)

        private fun readNextH2Frame(): H2Frame {
            val inp = rawSocket.getInputStream()
            while (rxBuffer.size() < 9) {
                rxBuffer.write(noise.readRecord(inp))
            }
            var all = rxBuffer.toByteArray()
            val len = ((all[0].toInt() and 0xFF) shl 16) or ((all[1].toInt() and 0xFF) shl 8) or (all[2].toInt() and 0xFF)
            val type = all[3].toInt() and 0xFF
            val flags = all[4].toInt() and 0xFF
            val streamId = ((all[5].toInt() and 0x7F) shl 24) or
                ((all[6].toInt() and 0xFF) shl 16) or
                ((all[7].toInt() and 0xFF) shl 8) or
                (all[8].toInt() and 0xFF)
            while (rxBuffer.size() < 9 + len) {
                rxBuffer.write(noise.readRecord(inp))
            }
            all = rxBuffer.toByteArray()
            val payload = all.copyOfRange(9, 9 + len)
            rxBuffer.reset()
            if (all.size > 9 + len) {
                rxBuffer.write(all, 9 + len, all.size - (9 + len))
            }
            return H2Frame(type, flags, streamId, payload)
        }

        private fun buildH2Frame(type: Int, flags: Int, streamId: Int, payload: ByteArray): ByteArray {
            val len = payload.size
            return ByteArray(9 + len).apply {
                this[0] = ((len ushr 16) and 0xFF).toByte()
                this[1] = ((len ushr 8) and 0xFF).toByte()
                this[2] = (len and 0xFF).toByte()
                this[3] = type.toByte()
                this[4] = flags.toByte()
                this[5] = ((streamId ushr 24) and 0x7F).toByte()
                this[6] = ((streamId ushr 16) and 0xFF).toByte()
                this[7] = ((streamId ushr 8) and 0xFF).toByte()
                this[8] = (streamId and 0xFF).toByte()
                System.arraycopy(payload, 0, this, 9, len)
            }
        }

        private fun ByteArrayOutputStream.writeLiteralHeader(name: String, value: String) {
            write(0x00) // literal header field without indexing, new name
            writeHpackString(name.toByteArray(Charsets.US_ASCII))
            writeHpackString(value.toByteArray(Charsets.UTF_8))
        }

        private fun ByteArrayOutputStream.writeHpackString(bytes: ByteArray) {
            if (bytes.size < 127) {
                write(bytes.size)
            } else {
                write(0x7F)
                var rem = bytes.size - 127
                while (rem >= 128) {
                    write((rem and 0x7F) or 0x80)
                    rem = rem ushr 7
                }
                write(rem)
            }
            write(bytes)
        }

        override fun close() {
            runCatching { rawSocket.close() }
        }
    }

    fun openTs2021Session(
        controlUrl: String,
        machinePrivKey32: ByteArray,
        serverPubKeyHex: String
    ): Result<Ts2021ControlConnection> = runCatching {
        val uri = URI(controlUrl.trim().trimEnd('/'))
        val scheme = (uri.scheme ?: "https").lowercase()
        val host = uri.host ?: error("Invalid Control URL host")
        val port = if (uri.port > 0) uri.port else if (scheme == "https") 443 else 80
        val serverPub32 = hexToBytes32(serverPubKeyHex)

        val baseSocket = if (scheme == "https") {
            SSLSocketFactory.getDefault().createSocket(host, port)
        } else {
            Socket().apply { connect(InetSocketAddress(host, port), 8_000) }
        }
        baseSocket.soTimeout = 15_000

        val basePath = (uri.rawPath?.trimEnd('/') ?: "")
        val upgradePath = "$basePath/ts2021".ifBlank { "/ts2021" }
        val hostHdr = if ((scheme == "https" && port == 443) || (scheme == "http" && port == 80)) {
            host
        } else {
            "$host:$port"
        }

        val req = buildString {
            append("POST $upgradePath HTTP/1.1\r\n")
            append("Host: $hostHdr\r\n")
            append("Connection: Upgrade\r\n")
            append("Upgrade: tailscale-control-protocol\r\n")
            append("User-Agent: DockLink-Tailnet/1.0\r\n")
            append("Content-Length: 0\r\n\r\n")
        }
        val out = baseSocket.getOutputStream()
        out.write(req.toByteArray(Charsets.US_ASCII))
        out.flush()

        val inp = baseSocket.getInputStream()
        val statusAndHeaders = readHttp1Headers(inp)
        val firstLine = statusAndHeaders.lineSequence().firstOrNull().orEmpty()
        if (!firstLine.contains("101")) {
            baseSocket.close()
            throw IllegalStateException("TS2021 upgrade rejected: $firstLine")
        }

        val noise = TailscaleNoiseSession(
            localStaticPriv32 = machinePrivKey32,
            remoteStaticPub32 = serverPub32,
            protocolVersion = 109
        )
        noise.handshake(inp, out)
        Ts2021ControlConnection(
            rawSocket = baseSocket,
            noise = noise,
            hostHeader = hostHdr,
            scheme = scheme
        ).apply {
            startHttp2()
        }
    }

    private fun readHttp1Headers(inp: InputStream): String {
        val out = ByteArrayOutputStream()
        var state = 0
        while (out.size() < 16_384) {
            val b = inp.read()
            if (b < 0) break
            out.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return String(out.toByteArray(), Charsets.ISO_8859_1)
                else -> 0
            }
        }
        return String(out.toByteArray(), Charsets.ISO_8859_1)
    }

    private fun hexToBytes32(hex: String): ByteArray {
        val clean = normalizeKeyHex(hex) ?: error("Invalid control server key")
        return ByteArray(32) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }
}
