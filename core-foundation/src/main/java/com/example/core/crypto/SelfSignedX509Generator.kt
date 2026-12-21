package com.example.core.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPair
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight, dependency-free DER encoder for self-signed X.509 v3 RSA certificates.
 * Replaces BouncyCastle (`bcprov` + `bcpkix`) so release builds and R8 stay fast and small.
 */
object SelfSignedX509Generator {

    // sha256WithRSAEncryption: 1.2.840.113549.1.1.11
    private val OID_SHA256_WITH_RSA = intArrayOf(1, 2, 840, 113549, 1, 1, 11)

    // X.520 attribute type OIDs
    private val OID_COMMON_NAME = intArrayOf(2, 5, 4, 3)
    private val OID_COUNTRY = intArrayOf(2, 5, 4, 6)
    private val OID_ORGANIZATION = intArrayOf(2, 5, 4, 10)
    private val OID_ORGANIZATIONAL_UNIT = intArrayOf(2, 5, 4, 11)

    /**
     * Generates and self-signs an X.509 v3 certificate using `SHA256withRSA`.
     *
     * @param rdns Distinguished Name components in order, e.g. `listOf("CN" to "DockLink", "O" to "DockLink", "C" to "US")`.
     */
    fun generate(
        keyPair: KeyPair,
        serialNumber: BigInteger,
        notBefore: Date,
        notAfter: Date,
        rdns: List<Pair<String, String>>
    ): X509Certificate {
        val positiveSerial = serialNumber.abs().let { if (it == BigInteger.ZERO) BigInteger.ONE else it }
        val sigAlgId = derSequence(
            derOid(OID_SHA256_WITH_RSA),
            derNull()
        )
        val name = encodeName(rdns)
        val validity = derSequence(
            encodeTime(notBefore),
            encodeTime(notAfter)
        )
        val spki = keyPair.public.encoded

        val tbs = derSequence(
            derContextExplicit(0, derInteger(BigInteger.valueOf(2))), // v3
            derInteger(positiveSerial),
            sigAlgId,
            name,     // issuer
            validity,
            name,     // subject
            spki
        )

        val signatureBytes = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(tbs)
            sign()
        }

        val certDer = derSequence(
            tbs,
            sigAlgId,
            derBitString(signatureBytes)
        )

        val factory = CertificateFactory.getInstance("X.509")
        return factory.generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
    }

    private fun encodeName(rdns: List<Pair<String, String>>): ByteArray {
        val encodedRdns = rdns.map { (key, value) ->
            val oid = when (key.uppercase(Locale.US)) {
                "CN" -> OID_COMMON_NAME
                "C" -> OID_COUNTRY
                "O" -> OID_ORGANIZATION
                "OU" -> OID_ORGANIZATIONAL_UNIT
                else -> error("Unsupported X.500 RDN attribute: $key")
            }
            val valueDer = if (key.equals("C", ignoreCase = true)) {
                derPrintableString(value)
            } else {
                derUtf8String(value)
            }
            derSet(derSequence(derOid(oid), valueDer))
        }
        return derSequence(*encodedRdns.toTypedArray())
    }

    private fun encodeTime(date: Date): ByteArray {
        val utc = TimeZone.getTimeZone("UTC")
        val yearFmt = SimpleDateFormat("yyyy", Locale.US).apply { timeZone = utc }
        val year = yearFmt.format(date).toInt()
        return if (year in 1950..2049) {
            val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }
            derTlv(0x17, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
        } else {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }
            derTlv(0x18, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
        }
    }

    private fun derSequence(vararg elements: ByteArray): ByteArray = derTlv(0x30, concat(*elements))

    private fun derSet(vararg elements: ByteArray): ByteArray = derTlv(0x31, concat(*elements))

    private fun derContextExplicit(tagNumber: Int, content: ByteArray): ByteArray =
        derTlv(0xA0 or tagNumber, content)

    private fun derInteger(value: BigInteger): ByteArray = derTlv(0x02, value.toByteArray())

    private fun derBitString(bytes: ByteArray): ByteArray {
        val content = ByteArray(bytes.size + 1)
        content[0] = 0x00 // 0 unused bits
        System.arraycopy(bytes, 0, content, 1, bytes.size)
        return derTlv(0x03, content)
    }

    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)

    private fun derUtf8String(value: String): ByteArray =
        derTlv(0x0C, value.toByteArray(StandardCharsets.UTF_8))

    private fun derPrintableString(value: String): ByteArray =
        derTlv(0x13, value.toByteArray(StandardCharsets.US_ASCII))

    private fun derOid(arcs: IntArray): ByteArray {
        require(arcs.size >= 2) { "OID must have at least 2 arcs" }
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            writeBase128(out, arcs[i])
        }
        return derTlv(0x06, out.toByteArray())
    }

    private fun writeBase128(out: ByteArrayOutputStream, value: Int) {
        if (value == 0) {
            out.write(0)
            return
        }
        val buf = ByteArray(5)
        var pos = 0
        var v = value
        while (v > 0) {
            buf[pos++] = (v and 0x7F).toByte()
            v = v ushr 7
        }
        for (i in pos - 1 downTo 0) {
            val b = buf[i].toInt() and 0x7F
            out.write(if (i > 0) b or 0x80 else b)
        }
    }

    private fun derTlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        writeLength(out, content.size)
        out.write(content)
        return out.toByteArray()
    }

    private fun writeLength(out: ByteArrayOutputStream, length: Int) {
        if (length < 0x80) {
            out.write(length)
        } else {
            val bytes = mutableListOf<Int>()
            var l = length
            while (l > 0) {
                bytes.add(l and 0xFF)
                l = l ushr 8
            }
            out.write(0x80 or bytes.size)
            for (i in bytes.size - 1 downTo 0) {
                out.write(bytes[i])
            }
        }
    }

    private fun concat(vararg arrays: ByteArray): ByteArray {
        val total = arrays.sumOf { it.size }
        val out = ByteArray(total)
        var offset = 0
        for (arr in arrays) {
            System.arraycopy(arr, 0, out, offset, arr.size)
            offset += arr.size
        }
        return out
    }
}
