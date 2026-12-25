package com.example.core.rdp

import android.view.KeyEvent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RdpProtocolCodecTest {

    @Test
    fun md4MatchesRfc1320Vectors() {
        val emptyExpected = "31d6cfe0d16ae931b73c59d7e0c089c0"
        val emptyActual = RdpNtlmCredSsp.md4(ByteArray(0)).joinToString("") { "%02x".format(it) }
        assertEquals(emptyExpected, emptyActual)

        val abcExpected = "a448017aaf21d8525fc10ae87aa6729d"
        val abcActual = RdpNtlmCredSsp.md4("abc".toByteArray(Charsets.US_ASCII))
            .joinToString("") { "%02x".format(it) }
        assertEquals(abcExpected, abcActual)
    }

    @Test
    fun credSspTsRequestRoundTripPreservesFields() {
        val neg = RdpNtlmCredSsp.buildNegotiateMessage()
        assertEquals('N'.code.toByte(), neg[0])
        val nonce = ByteArray(32) { (it + 1).toByte() }
        val der = RdpNtlmCredSsp.encodeTsRequest(
            version = 6,
            negoToken = neg,
            pubKeyAuth = byteArrayOf(1, 2, 3, 4),
            clientNonce = nonce
        )
        val decoded = RdpNtlmCredSsp.decodeTsRequest(der)
        assertEquals(6, decoded.version)
        assertEquals(1, decoded.negoTokens.size)
        assertArrayEquals(neg, decoded.negoTokens.first())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), decoded.pubKeyAuth)
        assertArrayEquals(nonce, decoded.clientNonce)
    }

    @Test
    fun x224NegConfirmAndFastPathInputEncodeCleanly() {
        val req = RdpWireCodec.buildX224ConnectionRequest(RdpWireCodec.PROTO_HYBRID)
        assertEquals(0x03.toByte(), req[0])
        assertEquals(0xE0.toByte(), req[5])

        val confirmPayload = byteArrayOf(
            0x0E, 0xD0.toByte(), 0x00, 0x00, 0x12, 0x34, 0x00,
            0x02, 0x00, 0x08, 0x00, 0x02, 0x00, 0x00, 0x00
        )
        val (ok, proto) = RdpWireCodec.parseX224ConnectionConfirm(confirmPayload)
        assertTrue(ok)
        assertEquals(RdpWireCodec.PROTO_HYBRID, proto)

        val mouse = RdpWireCodec.buildFastPathMouseInput(100, 200, 0x9000)
        assertEquals(mouse.size.toByte(), mouse[1])
        assertEquals(0x04.toByte(), mouse[0])

        val enter = RdpWireCodec.androidKeyToRdpScancode(KeyEvent.KEYCODE_ENTER)
        assertEquals(0x1C to false, enter)
    }

    @Test
    fun rdpFramebufferAppliesUncompressedAndCompressedRects() {
        val fb = RdpFramebuffer(4, 2)
        // Bottom-up 2x1 uncompressed 24bpp BGR (row 0 in payload = top row when h=1): Blue=0x11, Green=0x22, Red=0x33
        val bgr = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55, 0x66)
        fb.applyBitmapUpdateRect(
            destLeft = 0,
            destTop = 0,
            destRight = 1,
            destBottom = 0,
            bitmapWidth = 2,
            bitmapHeight = 1,
            bpp = 24,
            flags = 0,
            data = bgr,
            offset = 0,
            length = bgr.size
        )
        val px = fb.snapshot()
        assertEquals(0xFF332211.toInt(), px[0])
        assertEquals(0xFF665544.toInt(), px[1])

        // 16bpp RLE single color run (header 0x62 = code 3, count 2, pixel 0xF800 RGB565 red)
        val rle = byteArrayOf(0x62, 0x00, 0xF8.toByte())
        val decoded = RdpRleDecoder.decompress16(2, 1, rle, 0, rle.size, isRgb555 = false)
        assertNotNull(decoded)
        assertEquals(0xFFFF0000.toInt(), decoded!![0])
        assertEquals(0xFFFF0000.toInt(), decoded[1])
    }

    @Test
    fun rdpX224Probe_completesLocalTcpLoopbackHandshake() {
        val server = java.net.ServerSocket(0).apply { soTimeout = 4_000 }
        val port = server.localPort
        val reqReceived = java.util.concurrent.atomic.AtomicInteger(0)

        val t = kotlin.concurrent.thread(isDaemon = true) {
            server.accept().use { sock ->
                val inp = java.io.BufferedInputStream(sock.getInputStream())
                val pdu = RdpWireCodec.readNextPdu(inp) as RdpWireCodec.IncomingPdu.Tpkt
                reqReceived.set(pdu.payload[1].toInt() and 0xFF) // X.224 CR = 0xE0
                val confirm = byteArrayOf(
                    0x03, 0x00, 0x00, 0x13, // TPKT len 19
                    0x0E, 0xD0.toByte(), 0x00, 0x00, 0x12, 0x34, 0x00, // X.224 CC
                    0x02, 0x00, 0x08, 0x00, 0x02, 0x00, 0x00, 0x00 // TYPE_RDP_NEG_RSP -> PROTO_HYBRID
                )
                sock.getOutputStream().write(confirm)
                sock.getOutputStream().flush()
            }
        }

        try {
            val res = RdpX224Probe.probe("127.0.0.1", port, RdpSecurityMode.AUTO.requestedProtocols)
            assertTrue("X.224 probe failed: ${res.exceptionOrNull()?.message}", res.isSuccess)
            assertEquals(0xE0, reqReceived.get())
            val info = res.getOrThrow()
            assertEquals("NLA (CredSSP)", info.protocolLabel)
            assertTrue(info.latencyMs >= 1L)
        } finally {
            runCatching { server.close() }
            t.join(1_000)
        }
    }

    @Test
    fun ntlmCredSspSecurityContext_sealsAndVerifiesTokenRoundTrip() {
        val signKey = ByteArray(16) { (it + 1).toByte() }
        val sealKey = ByteArray(16) { (it + 33).toByte() }
        val sender = RdpNtlmCredSsp.NtlmSecurityContext(
            clientSigningKey = signKey,
            serverSigningKey = signKey,
            clientSealingKey = sealKey,
            serverSealingKey = sealKey
        )
        val verifier = RdpNtlmCredSsp.NtlmSecurityContext(
            clientSigningKey = signKey,
            serverSigningKey = signKey,
            clientSealingKey = sealKey,
            serverSealingKey = sealKey
        )

        val binding = ByteArray(32) { (it * 5).toByte() }
        val sealed = sender.seal(binding)
        assertEquals(binding.size + 16, sealed.size)
        val unsealed = verifier.unsealAndVerify(sealed)
        assertArrayEquals(binding, unsealed)
    }
}
