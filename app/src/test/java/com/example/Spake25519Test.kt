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
        // Exact compressed Ed25519 constants from BoringSSL crypto/curve25519/spake25519.c & RFC 9382
        val expectedM = "d048032c6ea0b6d697ddc2e86bda85a33adac920f1bf18e1b0c6d166a5cecdaf"
        val expectedN = "d3bfb518f44f3430f29d0c92af503865a1ed3281dc69b35dd868ba85f886c4ab"

        assertEquals(expectedM, Spake25519.encodedPointMHex())
        assertEquals(expectedN, Spake25519.encodedPointNHex())
        assertTrue(Spake25519.isPointMInPrimeSubgroup())
        assertTrue(Spake25519.isPointNInPrimeSubgroup())
        assertEquals(expectedM, Spake25519.deriveSubgroupPointHex("edwards25519 point generation seed (M)"))
        assertEquals(expectedN, Spake25519.deriveSubgroupPointHex("edwards25519 point generation seed (N)"))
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
}
