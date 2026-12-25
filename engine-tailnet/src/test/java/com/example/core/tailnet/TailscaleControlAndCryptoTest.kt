package com.example.core.tailnet

import com.example.core.vpn.CidrExclusionUtils
import com.example.core.vpn.WireGuardKeyUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TailscaleControlAndCryptoTest {

    @Test
    fun blake2s256_matchesStandardTestVectors() {
        val emptyHash = TailscaleCryptoPrimitives.blake2s256(ByteArray(0))
        assertEquals(
            "69217a3079908094e11121d042354a7c1f55b6482ca1a51e1b250dfd1ed0eef9",
            emptyHash.joinToString("") { "%02x".format(it) }
        )

        val abcHash = TailscaleCryptoPrimitives.blake2s256("abc".toByteArray(Charsets.US_ASCII))
        assertEquals(
            "508c5e8c327c14e2e1a72ba34eeb452f37458b209ed63a294d999b4c86675982",
            abcHash.joinToString("") { "%02x".format(it) }
        )
    }

    @Test
    fun x25519_sharedSecretIsSymmetricAndMatchesKeyUtils() {
        val alicePriv = ByteArray(32) { (it + 1).toByte() }
        val bobPriv = ByteArray(32) { (it + 33).toByte() }

        val alicePub = TailscaleCryptoPrimitives.x25519PublicBase(alicePriv)
        val bobPub = TailscaleCryptoPrimitives.x25519PublicBase(bobPriv)

        val sharedA = TailscaleCryptoPrimitives.x25519(alicePriv, bobPub)
        val sharedB = TailscaleCryptoPrimitives.x25519(bobPriv, alicePub)
        assertArrayEquals(sharedA, sharedB)

        val (wgPriv, wgPub) = WireGuardKeyUtils.generateKeyPair()
        assertEquals(wgPub, WireGuardKeyUtils.derivePublicKey(wgPriv))
        val hex = WireGuardKeyUtils.base64ToHexKey(wgPub)
        assertNotNull(hex)
        assertEquals(64, hex!!.length)
        assertEquals(wgPub, WireGuardKeyUtils.hexToBase64Key("nodekey:$hex"))
    }

    @Test
    fun chacha20Poly1305_roundtripAndAadTamperRejection() {
        val key = ByteArray(32) { it.toByte() }
        val nonce = TailscaleCryptoPrimitives.chachaNonce(7L)
        val aad = "ts2021-header".toByteArray(Charsets.UTF_8)
        val plain = "Headscale noise payload check".toByteArray(Charsets.UTF_8)

        val ct = TailscaleCryptoPrimitives.chacha20Poly1305Encrypt(key, nonce, plain, aad)
        assertEquals(plain.size + 16, ct.size)

        val decrypted = TailscaleCryptoPrimitives.chacha20Poly1305Decrypt(key, nonce, ct, aad)
        assertArrayEquals(plain, decrypted)

        var failed = false
        try {
            TailscaleCryptoPrimitives.chacha20Poly1305Decrypt(key, nonce, ct, "wrong-aad".toByteArray())
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun cidrExclusion_bypassLocalLanRemovesRfc1918SubnetsFromDefaultRoute() {
        val routes = CidrExclusionUtils.computeEffectiveAllowedIps("0.0.0.0/0", bypassLocalLan = true)
        assertTrue(routes.isNotEmpty())
        assertFalse(routes.contains("0.0.0.0/0"))
        assertFalse(routes.contains("10.0.0.0/8"))
        assertFalse(routes.contains("192.168.0.0/16"))
        assertFalse(routes.contains("172.16.0.0/12"))
        // Public Tailscale / internet ranges remain routable (e.g. 100.64.0.0/10 inside 96.0.0.0/4 or 64.0.0.0/3)
        assertTrue(routes.any { it.startsWith("64.") || it.startsWith("96.") || it.startsWith("100.") })

        val unsplit = CidrExclusionUtils.computeEffectiveAllowedIps("0.0.0.0/0", bypassLocalLan = false)
        assertEquals(listOf("0.0.0.0/0"), unsplit)
    }

    @Test
    fun headscaleDetectionAndKeyNormalizationWorkCorrectly() {
        assertFalse(EmbeddedTailnetConfig().isHeadscale)
        assertTrue(EmbeddedTailnetConfig(controlUrl = "https://hs.mydomain.tld").isHeadscale)
        assertTrue(EmbeddedTailnetConfig(controlUrl = "http://192.168.1.50:8080/").isHeadscale)

        val rawHex = "a".repeat(64)
        assertEquals(rawHex, TailnetControlProtocol.normalizeKeyHex("nodekey:$rawHex"))
        assertEquals(rawHex, TailnetControlProtocol.parseControlPublicKeyHex("mkey:${rawHex.uppercase()}\n"))
    }
}
