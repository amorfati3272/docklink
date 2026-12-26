package com.example.core.adb

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AdbSyncProtocolTest {

    @Test
    fun pushBytes_chunksPayloadsOver64KbAndReturnsOkay() {
        val payload = ByteArray(AdbSyncProtocol.MAX_DATA_CHUNK_BYTES + 1234) { (it % 251).toByte() }
        val okayResponse = ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("OKAY".toByteArray(Charsets.US_ASCII))
            .putInt(0)
            .array()
        val out = ByteArrayOutputStream()
        val status = AdbSyncProtocol.pushBytes(
            input = ByteArrayInputStream(okayResponse),
            output = out,
            remotePath = "/data/local/tmp/docklink-scrcpy-server-3.3.4.jar",
            bytes = payload,
            mtimeSeconds = 1700000000
        )

        assertEquals(AdbSyncProtocol.SyncStatus.Okay, status)

        val wire = out.toByteArray()
        assertEquals("SEND", String(wire, 0, 4, Charsets.US_ASCII))
        val specLen = ByteBuffer.wrap(wire, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val spec = String(wire, 8, specLen, Charsets.UTF_8)
        assertTrue(spec.startsWith("/data/local/tmp/docklink-scrcpy-server-3.3.4.jar,"))

        var pos = 8 + specLen
        val reconstructed = ByteArrayOutputStream()
        var dataFrames = 0
        while (pos + 8 <= wire.size) {
            val tag = String(wire, pos, 4, Charsets.US_ASCII)
            val arg = ByteBuffer.wrap(wire, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            pos += 8
            if (tag == "DATA") {
                dataFrames++
                reconstructed.write(wire, pos, arg)
                pos += arg
            } else if (tag == "DONE") {
                assertEquals(1700000000, arg)
                break
            }
        }
        assertEquals(2, dataFrames)
        assertArrayEquals(payload, reconstructed.toByteArray())
        assertEquals("QUIT", String(wire, pos, 4, Charsets.US_ASCII))
    }

    @Test
    fun readStatus_parsesFailMessage() {
        val msg = "permission denied".toByteArray(Charsets.UTF_8)
        val failFrame = ByteBuffer.allocate(8 + msg.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("FAIL".toByteArray(Charsets.US_ASCII))
            .putInt(msg.size)
            .put(msg)
            .array()
        val status = AdbSyncProtocol.readStatus(ByteArrayInputStream(failFrame))
        assertEquals(AdbSyncProtocol.SyncStatus.Fail("permission denied"), status)
    }
}
