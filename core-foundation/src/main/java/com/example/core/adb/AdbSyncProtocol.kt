package com.example.core.adb

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin implementation of the ADB `sync:` wire protocol (`SEND`, `DATA`, `DONE`, `QUIT`,
 * `OKAY`, `FAIL`) used to temporarily push bundled binaries (`scrcpy-server-v3.3.4.jar`,
 * `sndcpy.apk`) to `/data/local/tmp/` without an external `adb` executable.
 */
object AdbSyncProtocol {
    const val MAX_DATA_CHUNK_BYTES: Int = 64 * 1024
    const val DEFAULT_FILE_MODE: Int = 0b110_100_100 // 0644
    private const val S_IFREG: Int = 0x8000 // regular file bit

    private val ID_SEND = byteArrayOf('S'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), 'D'.code.toByte())
    private val ID_DATA = byteArrayOf('D'.code.toByte(), 'A'.code.toByte(), 'T'.code.toByte(), 'A'.code.toByte())
    private val ID_DONE = byteArrayOf('D'.code.toByte(), 'O'.code.toByte(), 'N'.code.toByte(), 'E'.code.toByte())
    private val ID_QUIT = byteArrayOf('Q'.code.toByte(), 'U'.code.toByte(), 'I'.code.toByte(), 'T'.code.toByte())

    fun buildSendHeader(remotePath: String, modeOctal: Int = DEFAULT_FILE_MODE): ByteArray {
        val spec = "$remotePath,${S_IFREG or (modeOctal and 0x0FFF)}".toByteArray(Charsets.UTF_8)
        return ByteBuffer.allocate(8 + spec.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(ID_SEND)
            .putInt(spec.size)
            .put(spec)
            .array()
    }

    fun buildDataHeader(chunkLength: Int): ByteArray =
        ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(ID_DATA)
            .putInt(chunkLength)
            .array()

    fun buildDonePacket(mtimeSeconds: Int): ByteArray =
        ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(ID_DONE)
            .putInt(mtimeSeconds)
            .array()

    fun buildQuitPacket(): ByteArray =
        ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put(ID_QUIT)
            .putInt(0)
            .array()

    sealed class SyncStatus {
        data object Okay : SyncStatus()
        data class Fail(val message: String) : SyncStatus()
    }

    /** Sends [bytes] to [remotePath] over an open ADB `sync:` stream and returns `OKAY`/`FAIL`. */
    fun pushBytes(
        input: InputStream,
        output: OutputStream,
        remotePath: String,
        bytes: ByteArray,
        modeOctal: Int = DEFAULT_FILE_MODE,
        mtimeSeconds: Int = (System.currentTimeMillis() / 1000L).toInt()
    ): SyncStatus {
        require(remotePath.startsWith("/")) { "Remote path must be absolute: $remotePath" }
        output.write(buildSendHeader(remotePath, modeOctal))
        var offset = 0
        while (offset < bytes.size) {
            val len = minOf(MAX_DATA_CHUNK_BYTES, bytes.size - offset)
            output.write(buildDataHeader(len))
            output.write(bytes, offset, len)
            offset += len
        }
        output.write(buildDonePacket(mtimeSeconds))
        output.flush()

        val status = readStatus(input)
        runCatching {
            output.write(buildQuitPacket())
            output.flush()
        }
        return status
    }

    fun readStatus(input: InputStream): SyncStatus {
        val header = readFully(input, 8)
        val id = String(header, 0, 4, Charsets.US_ASCII)
        val arg = ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        return when (id) {
            "OKAY" -> SyncStatus.Okay
            "FAIL" -> {
                val msgLen = arg.coerceIn(0, 4096)
                val msg = if (msgLen > 0) String(readFully(input, msgLen), Charsets.UTF_8) else "sync failed"
                SyncStatus.Fail(msg)
            }
            else -> SyncStatus.Fail("Unexpected ADB sync response: $id")
        }
    }

    private fun readFully(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var pos = 0
        while (pos < count) {
            val r = input.read(out, pos, count - pos)
            if (r < 0) throw EOFException("ADB sync stream closed prematurely")
            pos += r
        }
        return out
    }
}
