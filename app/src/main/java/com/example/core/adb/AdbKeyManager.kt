package com.example.core.adb

import android.content.Context
import android.util.Base64
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.conscrypt.Conscrypt
import java.io.ByteArrayInputStream
import java.io.File
import java.math.BigInteger
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Date
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * Manages DockLink's persistent 2048-bit RSA keypair and self-signed X.509 v3 certificate
 * for both classic ADB TCP RSA auth and Android 11+ Wireless Debugging TLS 1.3 (STLS + Pairing).
 */
class AdbKeyManager(context: Context) {

    private val privateKeyFile = File(context.filesDir, "docklink_adb_private.der")
    private val publicKeyFile = File(context.filesDir, "docklink_adb_public.der")
    private val certificateFile = File(context.filesDir, "docklink_adb_cert.der")

    @Volatile private var cachedKeyPair: KeyPair? = null
    @Volatile private var cachedCert: X509Certificate? = null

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
        // Regenerate matching certificate whenever keypair is recreated
        certificateFile.delete()
        cachedCert = null
        cachedKeyPair = newPair
        return newPair
    }

    @Synchronized
    fun getOrCreateCertificate(): X509Certificate {
        cachedCert?.let { return it }
        val keyPair = getOrCreateKeyPair()

        if (certificateFile.exists()) {
            runCatching {
                val cf = CertificateFactory.getInstance("X.509")
                val cert = cf.generateCertificate(ByteArrayInputStream(certificateFile.readBytes())) as X509Certificate
                cachedCert = cert
                return cert
            }
        }

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L) // -1 day for clock skew tolerance
        val notAfter = Date(now + 10L * 365L * 86_400_000L) // 10 years
        val serial = BigInteger(64, SecureRandom())
        val subject = X500Name("CN=DockLink, O=DockLink, C=US")

        val builder = JcaX509v3CertificateBuilder(
            subject,
            serial,
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val certHolder = builder.build(signer)
        val cert = JcaX509CertificateConverter().getCertificate(certHolder)
        certificateFile.writeBytes(cert.encoded)
        cachedCert = cert
        return cert
    }

    /**
     * Builds a Conscrypt-backed TLS 1.3 SSLContext presenting DockLink's persistent X.509
     * client certificate for Android 11+ Wireless Debugging pairing and STLS connections.
     */
    fun createTls13SslContext(): SSLContext {
        val kp = getOrCreateKeyPair()
        val cert = getOrCreateCertificate()
        val certChain = arrayOf(cert)

        val keyManager: KeyManager = object : X509ExtendedKeyManager() {
            private val alias = "docklink_adb"
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> = arrayOf(alias)
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String = alias
            override fun chooseEngineClientAlias(
                keyType: Array<out String>?,
                issuers: Array<out Principal>?,
                engine: javax.net.ssl.SSLEngine?
            ): String = alias
            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            override fun chooseEngineServerAlias(
                keyType: String?,
                issuers: Array<out Principal>?,
                engine: javax.net.ssl.SSLEngine?
            ): String? = null
            override fun getCertificateChain(alias: String?): Array<X509Certificate> = certChain
            override fun getPrivateKey(alias: String?): PrivateKey = kp.private
        }

        // ADB Wireless Debugging uses self-signed ephemeral certificates on the target device;
        // authenticity is verified cryptographically via SPAKE2 pairing / trusted host key.
        val trustManager: TrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val provider = Conscrypt.newProvider()
        val sslContext = SSLContext.getInstance("TLSv1.3", provider)
        sslContext.init(arrayOf(keyManager), arrayOf(trustManager), SecureRandom())
        return sslContext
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
     * Returns the ADB-formatted public key bytes (null-terminated) for AUTH_RSAPUBLICKEY & PeerInfo.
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
