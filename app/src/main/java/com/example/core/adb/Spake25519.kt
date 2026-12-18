package com.example.core.adb

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin implementation of BoringSSL's SPAKE2 over Ed25519 (`spake25519.c`),
 * matching Android 11+ Wireless Debugging (`adb pair`) byte-for-byte.
 */
class Spake25519(
    private val role: Role,
    private val myName: ByteArray,
    private val theirName: ByteArray
) {
    enum class Role { ALICE, BOB }

    private var privateKey: BigInteger = BigInteger.ZERO
    private var passwordScalar: BigInteger = BigInteger.ZERO
    private var passwordScalarBytes: ByteArray = ByteArray(32)
    private var myMsg: ByteArray = ByteArray(32)
    private var generated = false

    fun generateMessage(password: ByteArray, random: SecureRandom = SecureRandom()): ByteArray {
        val pwHash = MessageDigest.getInstance("SHA-512").digest(password)
        passwordScalar = decodeLittleEndian(pwHash).mod(L)
        passwordScalarBytes = encodeLittleEndian32(passwordScalar)

        val privBytes = ByteArray(32)
        random.nextBytes(privBytes)
        // Clamp ephemeral scalar like BoringSSL (multiple of cofactor 8; do NOT reduce mod L)
        privBytes[0] = (privBytes[0].toInt() and 248).toByte()
        privBytes[31] = ((privBytes[31].toInt() and 63) or 64).toByte()
        privateKey = decodeLittleEndian(privBytes)

        val maskPoint = if (role == Role.ALICE) POINT_M else POINT_N
        val blinded = scalarMult(BASE_POINT, privateKey).add(scalarMult(maskPoint, passwordScalar))
        myMsg = encodePoint(blinded)
        generated = true
        return myMsg.copyOf()
    }

    fun processMessage(theirMsg: ByteArray): ByteArray {
        require(generated) { "Call generateMessage() before processMessage()" }
        require(theirMsg.size == 32) { "Expected 32-byte SPAKE2 peer message, got ${theirMsg.size}" }

        val theirPoint = decodePoint(theirMsg)
            ?: throw IllegalArgumentException("Invalid Ed25519 point from peer")

        val peerMaskPoint = if (role == Role.ALICE) POINT_N else POINT_M
        val unblinded = theirPoint.add(scalarMult(peerMaskPoint, passwordScalar).negate())
        val sharedPoint = scalarMult(unblinded, privateKey)
        val dhShared = encodePoint(sharedPoint)

        val sha512 = MessageDigest.getInstance("SHA-512")
        if (role == Role.ALICE) {
            updateLengthPrefixed(sha512, myName)
            updateLengthPrefixed(sha512, theirName)
            updateLengthPrefixed(sha512, myMsg)
            updateLengthPrefixed(sha512, theirMsg)
        } else {
            updateLengthPrefixed(sha512, theirName)
            updateLengthPrefixed(sha512, myName)
            updateLengthPrefixed(sha512, theirMsg)
            updateLengthPrefixed(sha512, myMsg)
        }
        updateLengthPrefixed(sha512, dhShared)
        updateLengthPrefixed(sha512, passwordScalarBytes)
        return sha512.digest()
    }

    private fun updateLengthPrefixed(md: MessageDigest, data: ByteArray) {
        val len = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putLong(data.size.toLong())
            .array()
        md.update(len)
        md.update(data)
    }

    private data class Point(val x: BigInteger, val y: BigInteger) {
        fun negate(): Point = Point(if (x == BigInteger.ZERO) BigInteger.ZERO else P.subtract(x), y)

        fun add(other: Point): Point {
            val x1y2 = x.multiply(other.y).mod(P)
            val y1x2 = y.multiply(other.x).mod(P)
            val y1y2 = y.multiply(other.y).mod(P)
            val x1x2 = x.multiply(other.x).mod(P)
            val dx1x2y1y2 = D.multiply(x1x2).mod(P).multiply(y1y2).mod(P)

            val xNum = x1y2.add(y1x2).mod(P)
            val xDen = BigInteger.ONE.add(dx1x2y1y2).mod(P).modInverse(P)
            val yNum = y1y2.add(x1x2).mod(P)
            val yDen = BigInteger.ONE.subtract(dx1x2y1y2).mod(P).modInverse(P)

            return Point(xNum.multiply(xDen).mod(P), yNum.multiply(yDen).mod(P))
        }
    }

    companion object {
        private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
        private val L: BigInteger = BigInteger.ONE.shiftLeft(252)
            .add(BigInteger("27742317777372353535851937790883648493"))
        private val D: BigInteger = BigInteger.valueOf(-121665)
            .multiply(BigInteger.valueOf(121666).modInverse(P))
            .mod(P)
        private val SQRT_M1: BigInteger = BigInteger.valueOf(2)
            .modPow(P.subtract(BigInteger.ONE).shiftRight(2), P)
        private val EXP_P5_8: BigInteger = P.subtract(BigInteger.valueOf(5)).shiftRight(3)
        private val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE)

        private val BASE_POINT: Point by lazy {
            val by = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
            val bx = recoverX(by, 0) ?: error("Failed to initialize Ed25519 base point")
            Point(bx, by)
        }

        // Exact BoringSSL crypto/curve25519/spake25519.c & RFC 9382 Ed25519 generator points
        // (derived from "edwards25519 point generation seed (M/N)" with prime-order L subgroup check).
        private const val BORINGSSL_M_HEX = "d048032c6ea0b6d697ddc2e86bda85a33adac920f1bf18e1b0c6d166a5cecdaf"
        private const val BORINGSSL_N_HEX = "d3bfb518f44f3430f29d0c92af503865a1ed3281dc69b35dd868ba85f886c4ab"

        private val POINT_M: Point by lazy {
            decodePoint(hexToBytes(BORINGSSL_M_HEX))
                ?: error("Failed to decode BoringSSL SPAKE2 point M")
        }

        private val POINT_N: Point by lazy {
            decodePoint(hexToBytes(BORINGSSL_N_HEX))
                ?: error("Failed to decode BoringSSL SPAKE2 point N")
        }

        internal fun encodedPointMHex(): String = encodePoint(POINT_M).joinToString("") { "%02x".format(it) }
        internal fun encodedPointNHex(): String = encodePoint(POINT_N).joinToString("") { "%02x".format(it) }
        internal fun isPointMInPrimeSubgroup(): Boolean = scalarMult(POINT_M, L) == IDENTITY
        internal fun isPointNInPrimeSubgroup(): Boolean = scalarMult(POINT_N, L) == IDENTITY

        internal fun deriveSubgroupPointHex(seed: String): String {
            val sha256 = MessageDigest.getInstance("SHA-256")
            var v = sha256.digest(seed.toByteArray(Charsets.UTF_8))
            while (true) {
                val pt = decodePoint(v)
                if (pt != null && pt != IDENTITY && scalarMult(pt, L) == IDENTITY) {
                    return encodePoint(pt).joinToString("") { "%02x".format(it) }
                }
                v = sha256.digest(v)
            }
        }

        private fun hexToBytes(hex: String): ByteArray {
            val out = ByteArray(hex.length / 2)
            for (i in out.indices) {
                out[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            return out
        }

        private fun scalarMult(point: Point, scalar: BigInteger): Point {
            var k = scalar
            var result = IDENTITY
            var addend = point
            while (k > BigInteger.ZERO) {
                if (k.testBit(0)) {
                    result = result.add(addend)
                }
                addend = addend.add(addend)
                k = k.shiftRight(1)
            }
            return result
        }

        private fun recoverX(y: BigInteger, signBit: Int): BigInteger? {
            if (y >= P) return null
            val y2 = y.multiply(y).mod(P)
            val u = y2.subtract(BigInteger.ONE).mod(P)
            val v = D.multiply(y2).add(BigInteger.ONE).mod(P)
            val v3 = v.multiply(v).mod(P).multiply(v).mod(P)
            val v7 = v3.multiply(v3).mod(P).multiply(v).mod(P)
            var x = u.multiply(v3).mod(P)
                .multiply(u.multiply(v7).mod(P).modPow(EXP_P5_8, P))
                .mod(P)

            val check = v.multiply(x).mod(P).multiply(x).mod(P)
            if (check != u) {
                if (check == P.subtract(u).mod(P)) {
                    x = x.multiply(SQRT_M1).mod(P)
                } else {
                    return null
                }
            }
            if (x == BigInteger.ZERO && signBit == 1) return null
            val xBit = if (x.testBit(0)) 1 else 0
            if (xBit != signBit) {
                x = P.subtract(x).mod(P)
            }
            return x
        }

        private fun decodePoint(bytes: ByteArray): Point? {
            if (bytes.size != 32) return null
            val copy = bytes.copyOf()
            val signBit = (copy[31].toInt() ushr 7) and 1
            copy[31] = (copy[31].toInt() and 0x7F).toByte()
            val y = decodeLittleEndian(copy)
            val x = recoverX(y, signBit) ?: return null
            return Point(x, y)
        }

        private fun encodePoint(point: Point): ByteArray {
            val out = encodeLittleEndian32(point.y)
            if (point.x.testBit(0)) {
                out[31] = (out[31].toInt() or 0x80).toByte()
            }
            return out
        }

        private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
            val reversed = ByteArray(bytes.size)
            for (i in bytes.indices) reversed[bytes.size - 1 - i] = bytes[i]
            return BigInteger(1, reversed)
        }

        private fun encodeLittleEndian32(value: BigInteger): ByteArray {
            val be = value.toByteArray()
            val out = ByteArray(32)
            var pos = 0
            for (i in be.size - 1 downTo 0) {
                if (pos >= 32) break
                out[pos++] = be[i]
            }
            return out
        }
    }
}
