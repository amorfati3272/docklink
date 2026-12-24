package com.example.core.vnc

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

class VncSessionClientTest {

    @Test
    fun vncConfig_parseHostPort_mapsTightVncDisplayNumbersAndExplicitPorts() {
        assertEquals("192.168.1.50" to 5900, VncConfig.parseHostPort("192.168.1.50", 5900))
        assertEquals("192.168.1.50" to 5900, VncConfig.parseHostPort("192.168.1.50:0", 5900))
        assertEquals("192.168.1.50" to 5901, VncConfig.parseHostPort("192.168.1.50:1", 5900))
        assertEquals("192.168.1.50" to 5999, VncConfig.parseHostPort("192.168.1.50:99", 5900))
        assertEquals("192.168.1.50" to 5905, VncConfig.parseHostPort("192.168.1.50:5905", 5900))
        assertEquals("::1" to 5902, VncConfig.parseHostPort("[::1]:2", 5900))
    }

    @Test
    fun connect_tightVncTunnelingNone_reachesConnectedAndParsesServerInit() = runBlocking {
        ServerSocket(0).use { server ->
            val port = server.localPort
            val serverThread = thread {
                server.accept().use { sock ->
                    val inp = BufferedInputStream(sock.getInputStream())
                    val out = DataOutputStream(sock.getOutputStream())
                    out.write("RFB 003.008\n".toByteArray(Charsets.ISO_8859_1))
                    out.flush()

                    // Client RFB version
                    inp.readNBytesCompat(12)
                    // Advertise Tight (16) only
                    out.writeByte(1)
                    out.writeByte(16)
                    out.flush()

                    val chosen = inp.read()
                    assertEquals(16, chosen)

                    // Tight capabilities: 0 tunnels, 1 auth (1 = None)
                    out.writeInt(0)
                    out.writeInt(1)
                    out.writeInt(1)
                    out.write(ByteArray(12)) // 16-byte capability vendor+sig padding
                    out.flush()

                    // Client selects auth 1 (None)
                    inp.readNBytesCompat(4)

                    // SecurityResult = 0 (OK)
                    out.writeInt(0)
                    out.flush()

                    // ClientInit (shared flag)
                    inp.read()

                    // ServerInit: 1280x720 + 16-byte pixel format + desktop name "TightBox"
                    val nameBytes = "TightBox".toByteArray(Charsets.UTF_8)
                    out.writeShort(1280)
                    out.writeShort(720)
                    out.write(ByteArray(16))
                    out.writeInt(nameBytes.size)
                    out.write(nameBytes)
                    out.flush()

                    Thread.sleep(250)
                }
            }

            val client = VncSessionClient()
            try {
                client.connect("127.0.0.1", VncConfig(port = port))
                waitUntil(3_000L) {
                    client.state.value.isConnected || client.state.value.error != null
                }
                val st = client.state.value
                assertTrue("Expected connected state, got error=${st.error}", st.isConnected)
                assertTrue(client.isInputReady())
                assertEquals("TightBox", st.desktopName)
                assertEquals(1280, st.framebufferWidth)
                assertEquals(720, st.framebufferHeight)
            } finally {
                client.release()
                serverThread.join(1_000)
            }
        }
    }

    @Test
    fun connect_tightVncAuthWithoutPassword_flagsNeedsPassword() = runBlocking {
        ServerSocket(0).use { server ->
            val port = server.localPort
            val serverThread = thread {
                server.accept().use { sock ->
                    val inp = BufferedInputStream(sock.getInputStream())
                    val out = DataOutputStream(sock.getOutputStream())
                    out.write("RFB 003.008\n".toByteArray(Charsets.ISO_8859_1))
                    out.flush()

                    inp.readNBytesCompat(12)
                    out.writeByte(1)
                    out.writeByte(16)
                    out.flush()

                    inp.read() // Tight (16)
                    out.writeInt(0) // 0 tunnels
                    out.writeInt(1) // 1 auth capability: VNC Auth (2)
                    out.writeInt(2)
                    out.write(ByteArray(12))
                    out.flush()

                    Thread.sleep(200)
                }
            }

            val client = VncSessionClient()
            try {
                client.connect("127.0.0.1", VncConfig(port = port, password = ""))
                waitUntil(3_000L) {
                    !client.state.value.isConnecting && client.state.value.error != null
                }
                val st = client.state.value
                assertFalse(st.isConnected)
                assertTrue(st.needsPassword)
            } finally {
                client.release()
                serverThread.join(1_000)
            }
        }
    }

    @Test
    fun connect_tightVncDesAuthWithPassword_verifiesChallengeAndConnects() = runBlocking {
        val secret = "tightpw"
        ServerSocket(0).use { server ->
            val port = server.localPort
            val serverThread = thread {
                server.accept().use { sock ->
                    val inp = BufferedInputStream(sock.getInputStream())
                    val out = DataOutputStream(sock.getOutputStream())
                    out.write("RFB 003.008\n".toByteArray(Charsets.ISO_8859_1))
                    out.flush()

                    inp.readNBytesCompat(12)
                    out.writeByte(1)
                    out.writeByte(16)
                    out.flush()

                    inp.read() // Tight (16)
                    out.writeInt(0) // 0 tunnels
                    out.writeInt(1) // 1 auth: VNC Auth (2)
                    out.writeInt(2)
                    out.write(ByteArray(12))
                    out.flush()

                    val authChoice = ByteBuffer.wrap(inp.readNBytesCompat(4)).int
                    assertEquals(2, authChoice)

                    val challenge = ByteArray(16) { (it + 7).toByte() }
                    out.write(challenge)
                    out.flush()

                    val clientResp = inp.readNBytesCompat(16)
                    val expected = encryptDesChallenge(challenge, secret)
                    out.writeInt(if (clientResp.contentEquals(expected)) 0 else 1)
                    out.flush()

                    inp.read() // ClientInit
                    val nameBytes = "SecureTight".toByteArray(Charsets.UTF_8)
                    out.writeShort(800)
                    out.writeShort(600)
                    out.write(ByteArray(16))
                    out.writeInt(nameBytes.size)
                    out.write(nameBytes)
                    out.flush()

                    Thread.sleep(250)
                }
            }

            val client = VncSessionClient()
            try {
                client.connect("127.0.0.1", VncConfig(port = port, password = secret))
                waitUntil(3_000L) {
                    client.state.value.isConnected || client.state.value.error != null
                }
                val st = client.state.value
                assertTrue("Expected DES-authenticated TightVNC session, got ${st.error}", st.isConnected)
                assertEquals("SecureTight", st.desktopName)
            } finally {
                client.release()
                serverThread.join(1_000)
            }
        }
    }

    private suspend fun waitUntil(timeoutMs: Long, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline && !predicate()) {
            delay(20L)
        }
    }

    private fun BufferedInputStream.readNBytesCompat(count: Int): ByteArray {
        val out = ByteArrayOutputStream(count)
        var remaining = count
        while (remaining > 0) {
            val b = read()
            if (b < 0) break
            out.write(b)
            remaining--
        }
        return out.toByteArray()
    }

    private fun encryptDesChallenge(challenge: ByteArray, password: String): ByteArray {
        val rawKey = ByteArray(8)
        val pw = password.toByteArray(Charsets.ISO_8859_1)
        for (i in 0 until minOf(pw.size, 8)) {
            var v = pw[i].toInt() and 0xFF
            var r = 0
            repeat(8) {
                r = (r shl 1) or (v and 1)
                v = v ushr 1
            }
            rawKey[i] = r.toByte()
        }
        val cipher = Cipher.getInstance("DES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(rawKey, "DES"))
        return cipher.doFinal(challenge)
    }
}
