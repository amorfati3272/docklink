package com.example.core.adb

import android.content.Context
import android.util.Base64
import java.io.File
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Manages the dock's persistent 2048-bit RSA identity for authentic ADB TCP/IP handshakes.
 * Formats the public key into Android adbd's RSAPublicKey binary struct and signs AUTH tokens.
 */
class AdbKeyManager(context: Context) {

    private val privateKeyFile = File(context.filesDir, "docklink_adb_private.der")
    private val publicKeyFile = File(context.filesDir, "docklink_adb_public.der")

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    @Synchronized
    fun getOrCreateKeyPair(): KeyPair {
        cachedKeyPair?.let { return it }

        if (privateKeyFile.exists() && publicKeyFile.exists()) {
            runCatching {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privateKeyFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(publicKeyFile.readBytes()))
                val kp = KeyPair(pub, priv)
                cachedKeyPair = kp
                return kp
            }
        }

        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(KEY_SIZE_BITS)
        val newPair = generator.generateKeyPair()
        privateKeyFile.writeBytes(newPair.private.encoded)
        publicKeyFile.writeBytes(newPair.public.encoded)
        cachedKeyPair = newPair
        return newPair
    }

    /**
     * Signs a 20-byte ADB AUTH token using NONEwithRSA (PKCS#1 v1.5 with SHA-1 DigestInfo prefix),
     * matching Android adbd's exact signature verification expectations.
     */
    fun signToken(token: ByteArray): ByteArray {
        val kp = getOrCreateKeyPair()
        val digestInfoPrefix = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
        )
        val payload = ByteArray(digestInfoPrefix.size + token.size)
        System.arraycopy(digestInfoPrefix, 0, payload, 0, digestInfoPrefix.size)
        System.arraycopy(token, 0, payload, digestInfoPrefix.size, token.size)

        val signature = Signature.getInstance("NONEwithRSA")
        signature.initSign(kp.private)
        signature.update(payload)
        return signature.sign()
    }

    /**
     * Returns the ADB-formatted public key bytes (null-terminated) for AUTH_RSAPUBLICKEY.
     */
    fun getAdbPublicKeyPayload(userHost: String = "docklink@android"): ByteArray {
        val rsaPub = getOrCreateKeyPair().public as RSAPublicKey
        val androidStruct = encodeAndroidRsaPublicKey(rsaPub)
        val b64 = Base64.encodeToString(androidStruct, Base64.NO_WRAP)
        return "$b64 $userHost\u0000".toByteArray(Charsets.UTF_8)
    }

    fun getKeyFingerprintShort(): String {
        val pubBytes = getOrCreateKeyPair().public.encoded
        val md = java.security.MessageDigest.getInstance("SHA-256").digest(pubBytes)
        return md.take(8).joinToString(":") { "%02X".format(it) }
    }

    private fun encodeAndroidRsaPublicKey(publicKey: RSAPublicKey): ByteArray {
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n = publicKey.modulus
        val r = BigInteger.ONE.shiftLeft(KEY_SIZE_BITS)
        val rr = r.multiply(r).mod(n)
        val rem = n.remainder(r32)
        val n0inv = rem.modInverse(r32).negate().remainder(r32)

        val words = KEY_SIZE_BITS / 32 // 64
        val nWords = IntArray(words)
        val rrWords = IntArray(words)
        var tmpN = n
        var tmpRr = rr
        for (i in 0 until words) {
            nWords[i] = tmpN.remainder(r32).toInt()
            tmpN = tmpN.shiftRight(32)
            rrWords[i] = tmpRr.remainder(r32).toInt()
            tmpRr = tmpRr.shiftRight(32)
        }

        val buffer = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(words)
        buffer.putInt(n0inv.toInt())
        for (w in nWords) buffer.putInt(w)
        for (w in rrWords) buffer.putInt(w)
        buffer.putInt(publicKey.publicExponent.toInt())
        return buffer.array()
    }

    companion object {
        private const val KEY_SIZE_BITS = 2048
    }
}
