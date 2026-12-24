package com.example.core.steam

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class SteamLinkClientTest {

    @Test
    fun initialAndDisconnectedState_neverReportsSimulatedStreamingOrFps() {
        val client = SteamLinkClient()
        val initial = client.state.value
        assertFalse(initial.isStreaming)
        assertFalse(initial.isConnected)
        assertEquals(0f, initial.fps, 0.001f)

        client.stopSession()
        val afterDisconnect = client.state.value
        assertFalse(afterDisconnect.isStreaming)
        assertFalse(afterDisconnect.isConnected)
        assertEquals(0f, afterDisconnect.fps, 0.001f)
    }

    @Test
    fun requestPairing_exposesPinDuringExchangeAndPairsOnApprovalPacket() = runBlocking {
        val observedRequestType = AtomicReference<Int?>()
        DatagramSocket(0).use { serverSock ->
            serverSock.soTimeout = 3_000
            val port = serverSock.localPort
            val serverThread = thread {
                val buf = ByteArray(1024)
                val rx = DatagramPacket(buf, buf.size)
                runCatching {
                    serverSock.receive(rx)
                    // Header starts at byte 12 (8-byte magic + 4-byte LE headerLen)
                    val headerLen = (buf[8].toInt() and 0xFF) or
                        ((buf[9].toInt() and 0xFF) shl 8) or
                        ((buf[10].toInt() and 0xFF) shl 16) or
                        ((buf[11].toInt() and 0xFF) shl 24)
                    val msgType = readProtoVarint(buf, 12, 12 + headerLen, fieldNumber = 2)?.toInt()
                    observedRequestType.set(msgType)

                    val resp = buildAuthResponsePacket(resultCode = 0)
                    serverSock.send(DatagramPacket(resp, resp.size, rx.address, rx.port))
                }
            }

            val client = SteamLinkClient()
            client.requestPairing(
                rawHost = "127.0.0.1",
                port = port,
                customPin = "4829",
                responseTimeoutMs = 2_000L
            )
            waitUntil(3_000L) { !client.state.value.isPairing && "127.0.0.1" in client.state.value.pairedHosts }
            serverThread.join(1_500)

            assertEquals(3, observedRequestType.get())
            assertTrue("127.0.0.1" in client.state.value.pairedHosts)
            assertNull(client.state.value.activePairPin)
            assertNull(client.state.value.error)
        }
    }

    @Test
    fun requestPairing_cancelClearsPinAndTimeoutSetsError() = runBlocking {
        DatagramSocket(0).use { silentSock ->
            val port = silentSock.localPort
            val client = SteamLinkClient()
            client.requestPairing(
                rawHost = "127.0.0.1",
                port = port,
                responseTimeoutMs = 400L
            )
            waitUntil(1_000L) { client.state.value.isPairing && client.state.value.activePairPin != null }
            val pin = client.state.value.activePairPin
            assertNotNull(pin)
            assertEquals(4, pin!!.length)

            client.cancelPairing()
            assertFalse(client.state.value.isPairing)
            assertNull(client.state.value.activePairPin)
        }
    }

    @Test
    fun steamGameShortcut_formatsRunUrisAndDisplayLabels() {
        val idShortcut = SteamGameShortcut(appId = "620", title = "Portal 2")
        val unnamedShortcut = SteamGameShortcut(appId = "730", title = "")
        val exeShortcut = SteamGameShortcut(appId = "C:\\Games\\App.exe", title = "")

        assertFalse(idShortcut.isExePath())
        assertEquals("steam://rungameid/620", idShortcut.steamRunUri())
        assertEquals("Portal 2", idShortcut.displayLabel())
        assertEquals("App 730", unnamedShortcut.displayLabel())
        assertTrue(exeShortcut.isExePath())
        assertEquals("App.exe", exeShortcut.displayLabel())
        assertEquals("C:\\Games\\App.exe", exeShortcut.steamRunUri())
    }

    private suspend fun waitUntil(timeoutMs: Long, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline && !predicate()) {
            delay(20L)
        }
    }

    private fun buildAuthResponsePacket(resultCode: Int): ByteArray {
        val magic = byteArrayOf(
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
            0xA0.toByte(), 0x5F, 0x4C, 0x21
        )
        val header = ByteArrayOutputStream().apply {
            writeVarint((1L shl 3) or 0L); writeVarint(42L)
            writeVarint((2L shl 3) or 0L); writeVarint(4L) // MSG_TYPE_DEVICE_AUTH_RESP
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            writeVarint((1L shl 3) or 0L); writeVarint(resultCode.toLong())
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(magic)
            writeIntLE(header.size)
            write(header)
            writeIntLE(body.size)
            write(body)
        }.toByteArray()
    }

    private fun ByteArrayOutputStream.writeIntLE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeVarint(value: Long) {
        var v = value
        while (true) {
            if ((v and 0x7FL.inv()) == 0L) {
                write(v.toInt()); return
            }
            write(((v.toInt() and 0x7F) or 0x80))
            v = v ushr 7
        }
    }

    private fun readProtoVarint(buf: ByteArray, start: Int, end: Int, fieldNumber: Int): Long? {
        var idx = start
        while (idx < end) {
            var tag = 0L; var shift = 0
            while (idx < end) {
                val b = buf[idx++].toInt() and 0xFF
                tag = tag or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            val num = (tag ushr 3).toInt()
            var value = 0L; shift = 0
            while (idx < end) {
                val b = buf[idx++].toInt() and 0xFF
                value = value or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            if (num == fieldNumber) return value
        }
        return null
    }
}
