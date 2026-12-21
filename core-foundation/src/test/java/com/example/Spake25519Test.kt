package com.example

import com.example.core.adb.Spake25519
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class Spake25519Test {

    @Test
    fun generatorPointsMatchBoringSslConstants() {
        // Exact compressed Ed25519 constants from BoringSSL crypto/curve25519/spake25519.cc
        val expectedM = "5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e"
        val expectedN = "10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778"

        assertEquals(expectedM, Spake25519.encodedPointMHex())
        assertEquals(expectedN, Spake25519.encodedPointNHex())
        assertTrue(Spake25519.isPointMValidCurvePoint())
        assertTrue(Spake25519.isPointNValidCurvePoint())

        for (r in 0..7) {
            val w = java.math.BigInteger.valueOf(r.toLong() + 123456789L)
            val adjusted = Spake25519.makeMultipleOfEightModL(w)
            assertEquals(java.math.BigInteger.ZERO, adjusted.and(java.math.BigInteger.valueOf(7)))
        }
    }

    @Test
    fun aliceAndBobAgreeOnIdenticalSharedSecret() {
        val clientName = "adb pair client\u0000".toByteArray(Charsets.UTF_8)
        val serverName = "adb pair server\u0000".toByteArray(Charsets.UTF_8)
        val password = ("482910" + "0123456789abcdef0123456789abcdef").toByteArray(Charsets.UTF_8)

        val alice = Spake25519(Spake25519.Role.ALICE, clientName, serverName)
        val bob = Spake25519(Spake25519.Role.BOB, serverName, clientName)

        val aliceMsg = alice.generateMessage(password, SecureRandom())
        val bobMsg = bob.generateMessage(password, SecureRandom())

        val aliceSecret = alice.processMessage(bobMsg)
        val bobSecret = bob.processMessage(aliceMsg)

        assertEquals(64, aliceSecret.size)
        assertArrayEquals(aliceSecret, bobSecret)
    }

    @Test
    fun mismatchedPairingCodeProducesDifferentSecrets() {
        val clientName = "adb pair client\u0000".toByteArray(Charsets.UTF_8)
        val serverName = "adb pair server\u0000".toByteArray(Charsets.UTF_8)

        val alice = Spake25519(Spake25519.Role.ALICE, clientName, serverName)
        val bob = Spake25519(Spake25519.Role.BOB, serverName, clientName)

        val aliceMsg = alice.generateMessage("123456".toByteArray(Charsets.UTF_8))
        val bobMsg = bob.generateMessage("654321".toByteArray(Charsets.UTF_8))

        val aliceSecret = alice.processMessage(bobMsg)
        val bobSecret = bob.processMessage(aliceMsg)

        assertFalse(aliceSecret.contentEquals(bobSecret))
    }

    @Test
    fun allPasswordScalarModesAgreeAndLeftShift3IsDefault() {
        val clientName = "adb pair client\u0000".toByteArray(Charsets.UTF_8)
        val serverName = "adb pair server\u0000".toByteArray(Charsets.UTF_8)
        val password = ("918273" + "fedcba9876543210fedcba9876543210").toByteArray(Charsets.UTF_8)
        val pwHash = java.security.MessageDigest.getInstance("SHA-512").digest(password)

        val leftShiftScalar = Spake25519.derivePasswordScalar(pwHash, Spake25519.PasswordScalarMode.LEFT_SHIFT_3)
        val modLMult8Scalar = Spake25519.derivePasswordScalar(pwHash, Spake25519.PasswordScalarMode.MOD_L_MULTIPLE_OF_8)
        assertEquals(java.math.BigInteger.ZERO, leftShiftScalar.and(java.math.BigInteger.valueOf(7)))
        assertEquals(java.math.BigInteger.ZERO, modLMult8Scalar.and(java.math.BigInteger.valueOf(7)))
        assertFalse(leftShiftScalar == modLMult8Scalar)

        for (mode in Spake25519.PasswordScalarMode.entries) {
            val alice = Spake25519(Spake25519.Role.ALICE, clientName, serverName, mode)
            val bob = Spake25519(Spake25519.Role.BOB, serverName, clientName, mode)

            val aliceMsg = alice.generateMessage(password, SecureRandom())
            val bobMsg = bob.generateMessage(password, SecureRandom())

            val aliceSecret = alice.processMessage(bobMsg)
            val bobSecret = bob.processMessage(aliceMsg)
            assertArrayEquals(aliceSecret, bobSecret)
        }
    }
}
