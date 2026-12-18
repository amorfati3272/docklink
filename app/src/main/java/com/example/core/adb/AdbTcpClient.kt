package com.example.core.adb

import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure-Kotlin Android Debug Bridge (ADB) TCP/IP wire protocol client.
 * Implements CNXN / AUTH (RSA PKCS#1 + RSAPUBLICKEY) / OPEN / OKAY / WRTE / CLSE packets
 * so DockLink can directly control remote Android devices over Wi-Fi or Tailscale.
 */
class AdbTcpClient(private val keyManager: AdbKeyManager) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val nextLocalId = AtomicInteger(1)

    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var output: BufferedOutputStream? = null
    private var readerJob: Job? = null
    private var maxPayload: Int = 256 * 1024

    private val streams = ConcurrentHashMap<Int, AdbStreamChannel>()

    private val _connectionState = MutableStateFlow(AdbConnectionState.DISCONNECTED)
    val connectionState: StateFlow<AdbConnectionState> = _connectionState.asStateFlow()

    private val _connectedEndpoint = MutableStateFlow<String?>(null)
    val connectedEndpoint: StateFlow<String?> = _connectedEndpoint.asStateFlow()

    private val _deviceBanner = MutableStateFlow<String?>(null)
    val deviceBanner: StateFlow<String?> = _deviceBanner.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private class AdbStreamChannel(val localId: Int) {
        @Volatile var remoteId: Int = 0
        val openReady = Channel<Boolean>(1)
        val dataChannel = Channel<ByteArray>(Channel.UNLIMITED)
        @Volatile var closed: Boolean = false
    }

    suspend fun connect(host: String, port: Int, timeoutMs: Int = 8000): Result<String> =
        withContext(Dispatchers.IO) {
            disconnect()
            _connectionState.value = AdbConnectionState.CONNECTING
            _lastError.value = null

            try {
                val sock = Socket()
                sock.tcpNoDelay = true
                sock.keepAlive = true
                sock.connect(InetSocketAddress(host, port), timeoutMs)
                sock.soTimeout = 15_000

                val inStream = BufferedInputStream(sock.getInputStream(), 65536)
                val outStream = BufferedOutputStream(sock.getOutputStream(), 65536)

                socket = sock
                input = inStream
                output = outStream

                // Send CNXN handshake
                val hostBanner = "host::features=shell_v2,cmd,stat_v2\u0000".toByteArray(Charsets.UTF_8)
                sendPacketRaw(outStream, A_CNXN, A_VERSION, MAX_DATA_REQUEST, hostBanner)

                var sentSignature = false
                var banner = ""

                while (true) {
                    val pkt = readPacket(inStream)
                    when (pkt.command) {
                        A_CNXN -> {
                            maxPayload = pkt.arg1.coerceIn(4096, 1024 * 1024)
                            banner = pkt.payload.toString(Charsets.UTF_8).trimEnd('\u0000')
                            break
                        }
                        A_AUTH -> {
                            if (pkt.arg0 == ADB_AUTH_TOKEN) {
                                if (!sentSignature) {
                                    val sig = keyManager.signToken(pkt.payload)
                                    sendPacketRaw(outStream, A_AUTH, ADB_AUTH_SIGNATURE, 0, sig)
                                    sentSignature = true
                                } else {
                                    // Target device does not recognize key yet -> prompt user on target device
                                    _connectionState.value = AdbConnectionState.AWAITING_AUTHORIZATION
                                    sock.soTimeout = 45_000
                                    val pubKey = keyManager.getAdbPublicKeyPayload()
                                    sendPacketRaw(outStream, A_AUTH, ADB_AUTH_RSAPUBLICKEY, 0, pubKey)
                                }
                            }
                        }
                        else -> {
                            throw IllegalStateException("Unexpected ADB handshake command: 0x${pkt.command.toString(16)}")
                        }
                    }
                }

                // Connected! Switch to non-timing-out reader loop
                sock.soTimeout = 0
                _connectedEndpoint.value = "$host:$port"
                _deviceBanner.value = banner
                _connectionState.value = AdbConnectionState.CONNECTED
                startReaderLoop(inStream)

                Result.success(banner)
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to connect to $host:$port"
                disconnect()
                _lastError.value = msg
                _connectionState.value = AdbConnectionState.ERROR
                Result.failure(e)
            }
        }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        streams.values.forEach { ch ->
            ch.closed = true
            ch.openReady.trySend(false)
            ch.dataChannel.close()
        }
        streams.clear()
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
        _connectedEndpoint.value = null
        _deviceBanner.value = null
        if (_connectionState.value != AdbConnectionState.ERROR) {
            _connectionState.value = AdbConnectionState.DISCONNECTED
        }
    }

    fun isConnected(): Boolean =
        _connectionState.value == AdbConnectionState.CONNECTED && socket?.isClosed == false

    /**
     * Executes an ADB shell command and collects stdout/stderr.
     */
    suspend fun shell(command: String, timeoutMs: Long = 10_000L): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
            val localId = nextLocalId.getAndIncrement()
            val stream = AdbStreamChannel(localId)
            streams[localId] = stream

            try {
                val dest = "shell:$command\u0000".toByteArray(Charsets.UTF_8)
                sendPacket(A_OPEN, localId, 0, dest)

                val opened = withTimeout(timeoutMs) { stream.openReady.receive() }
                if (!opened) {
                    return@withContext Result.failure(IllegalStateException("ADB shell stream rejected"))
                }

                val outBuf = ByteArrayOutputStream()
                withTimeout(timeoutMs) {
                    for (chunk in stream.dataChannel) {
                        outBuf.write(chunk)
                    }
                }
                Result.success(outBuf.toString(Charsets.UTF_8.name()).trim())
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                streams.remove(localId)
                if (stream.remoteId != 0 && isConnected()) {
                    runCatching { sendPacket(A_CLSE, localId, stream.remoteId, EMPTY_BYTES) }
                }
            }
        }

    /**
     * Opens a continuous raw byte stream (e.g. `shell:screenrecord --output-format=h264 -`)
     * and feeds incoming chunks to [onChunk] until cancelled or closed.
     */
    suspend fun openContinuousStream(
        destination: String,
        onChunk: suspend (ByteArray) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        val localId = nextLocalId.getAndIncrement()
        val stream = AdbStreamChannel(localId)
        streams[localId] = stream

        try {
            sendPacket(A_OPEN, localId, 0, "$destination\u0000".toByteArray(Charsets.UTF_8))
            val opened = withTimeout(8_000L) { stream.openReady.receive() }
            if (!opened) return@withContext Result.failure(IllegalStateException("Failed to open ADB stream"))

            for (chunk in stream.dataChannel) {
                onChunk(chunk)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            streams.remove(localId)
            if (stream.remoteId != 0 && isConnected()) {
                runCatching { sendPacket(A_CLSE, localId, stream.remoteId, EMPTY_BYTES) }
            }
        }
    }

    suspend fun injectTap(x: Int, y: Int): Result<String> {
        val safeX = x.coerceIn(0, 8192)
        val safeY = y.coerceIn(0, 8192)
        return shell("input tap $safeX $safeY", timeoutMs = 3_000L)
    }

    suspend fun injectSwipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int = 180): Result<String> {
        val sx1 = x1.coerceIn(0, 8192)
        val sy1 = y1.coerceIn(0, 8192)
        val sx2 = x2.coerceIn(0, 8192)
        val sy2 = y2.coerceIn(0, 8192)
        val dur = durationMs.coerceIn(30, 2000)
        return shell("input swipe $sx1 $sy1 $sx2 $sy2 $dur", timeoutMs = 3_000L)
    }

    suspend fun injectKeyEvent(keyCode: Int): Result<String> {
        val safeCode = keyCode.coerceIn(0, 350)
        return shell("input keyevent $safeCode", timeoutMs = 3_000L)
    }

    suspend fun injectSafeText(rawText: String): Result<String> {
        // Strictly sanitize text to printable ASCII safe characters to prevent shell injection
        val sanitized = rawText
            .take(120)
            .filter { it in ' '..'~' && it !in listOf(';', '&', '|', '`', '$', '"', '\'', '\\', '<', '>', '(', ')') }
            .replace(" ", "%s")
        if (sanitized.isEmpty()) return Result.success("")
        return shell("input text $sanitized", timeoutMs = 4_000L)
    }

    suspend fun configureVirtualDisplay(width: Int, height: Int, dpi: Int): Result<String> {
        val w = width.coerceIn(640, 3840)
        val h = height.coerceIn(480, 2160)
        val d = dpi.coerceIn(120, 640)
        return shell("settings put global overlay_display_devices ${w}x${h}/$d")
    }

    suspend fun clearVirtualDisplay(): Result<String> =
        shell("settings put global overlay_display_devices none")

    suspend fun fetchDeviceTelemetry(): DeviceTelemetry {
        if (!isConnected()) return DeviceTelemetry()
        val model = shell("getprop ro.product.model", 3_000L).getOrDefault("Android Device").ifBlank { "Android Device" }
        val ver = shell("getprop ro.build.version.release", 3_000L).getOrDefault("-")
        val wm = shell("wm size", 3_000L).getOrDefault("")
        val res = wm.substringAfter("Override size:", wm.substringAfter("Physical size:", "-")).trim()
        val battOut = shell("dumpsys battery", 3_000L).getOrDefault("")
        val level = Regex("level:\\s*(\\d+)").find(battOut)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        val charging = battOut.contains("AC powered: true") || battOut.contains("USB powered: true")
        return DeviceTelemetry(
            model = model,
            androidVersion = "Android $ver",
            batteryLevel = level,
            isCharging = charging,
            resolution = res.ifBlank { "-" }
        )
    }

    private fun startReaderLoop(inStream: InputStream) {
        readerJob = scope.launch {
            try {
                while (isActive) {
                    val pkt = readPacket(inStream)
                    when (pkt.command) {
                        A_OKAY -> {
                            val stream = streams[pkt.arg1]
                            if (stream != null && stream.remoteId == 0) {
                                stream.remoteId = pkt.arg0
                                stream.openReady.trySend(true)
                            }
                        }
                        A_WRTE -> {
                            val stream = streams[pkt.arg1]
                            if (stream != null && !stream.closed) {
                                stream.dataChannel.trySend(pkt.payload)
                                sendPacket(A_OKAY, pkt.arg1, pkt.arg0, EMPTY_BYTES)
                            }
                        }
                        A_CLSE -> {
                            val stream = streams.remove(pkt.arg1)
                            if (stream != null) {
                                stream.closed = true
                                stream.openReady.trySend(false)
                                stream.dataChannel.close()
                                if (pkt.arg0 != 0) {
                                    runCatching { sendPacket(A_CLSE, pkt.arg1, pkt.arg0, EMPTY_BYTES) }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                if (_connectionState.value == AdbConnectionState.CONNECTED) {
                    _connectionState.value = AdbConnectionState.DISCONNECTED
                    _connectedEndpoint.value = null
                }
                streams.values.forEach {
                    it.closed = true
                    it.openReady.trySend(false)
                    it.dataChannel.close()
                }
                streams.clear()
            }
        }
    }

    private suspend fun sendPacket(command: Int, arg0: Int, arg1: Int, payload: ByteArray) {
        writeMutex.withLock {
            val out = output ?: throw IllegalStateException("ADB output stream closed")
            sendPacketRaw(out, command, arg0, arg1, payload)
        }
    }

    private fun sendPacketRaw(
        out: BufferedOutputStream,
        command: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray
    ) {
        var checksum = 0
        for (b in payload) checksum += (b.toInt() and 0xFF)
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(command)
            .putInt(arg0)
            .putInt(arg1)
            .putInt(payload.size)
            .putInt(checksum)
            .putInt(command xor -0x1)
            .array()
        out.write(header)
        if (payload.isNotEmpty()) out.write(payload)
        out.flush()
    }

    private data class AdbPacket(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray
    )

    private fun readPacket(input: InputStream): AdbPacket {
        val headerBytes = readFully(input, 24)
        val bb = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val command = bb.int
        val arg0 = bb.int
        val arg1 = bb.int
        val dataLength = bb.int
        bb.int // checksum
        bb.int // magic
        val payload = if (dataLength > 0) readFully(input, dataLength) else EMPTY_BYTES
        return AdbPacket(command, arg0, arg1, payload)
    }

    private fun readFully(input: InputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buf, offset, length - offset)
            if (read < 0) throw EOFException("ADB socket closed")
            offset += read
        }
        return buf
    }

    companion object {
        private const val A_CNXN = 0x4e584e43
        private const val A_AUTH = 0x48545541
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257

        private const val A_VERSION = 0x01000001
        private const val MAX_DATA_REQUEST = 256 * 1024

        private const val ADB_AUTH_TOKEN = 1
        private const val ADB_AUTH_SIGNATURE = 2
        private const val ADB_AUTH_RSAPUBLICKEY = 3

        private val EMPTY_BYTES = ByteArray(0)
    }
}
