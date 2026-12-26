package com.example.core.adb

import com.example.core.model.AdbConnectionState
import com.example.core.model.CurrentDisplayState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DisplayCommandSupport
import com.example.core.model.DisplayProperty
import com.example.core.model.DisplayPropertyOutcome
import com.example.core.model.RecoveryCodec
import com.example.core.model.TargetAppEntry
import com.example.core.model.TargetDeviceIdentity
import com.example.core.model.TargetDisplaySnapshot
import com.example.core.power.PowerBudgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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
import java.io.Closeable
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLSocket

/**
 * Pure-Kotlin Android Debug Bridge (ADB) TCP/IP & TLS 1.3 (`STLS`) client.
 * Supports BOTH:
 * - Android 11+ Wireless Debugging (`STLS` TLS 1.3 upgrade with paired client X.509 certificate)
 * - Classic `adb tcpip 5555` (plaintext RSA AUTH handshake)
 */
class AdbTcpClient(private val keyManager: AdbKeyManager) : AdbDisplayOperations {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val nextLocalId = AtomicInteger(1)

    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var output: BufferedOutputStream? = null
    private var readerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var maxPayload: Int = 256 * 1024
    @Volatile private var powerBudgetManager: PowerBudgetManager? = null
    @Volatile private var lastPacketAtMs: Long = 0L

    fun setPowerBudgetManager(manager: PowerBudgetManager) {
        powerBudgetManager = manager
    }

    private val streams = ConcurrentHashMap<Int, AdbStreamChannel>()

    private val _connectionState = MutableStateFlow(AdbConnectionState.DISCONNECTED)
    val connectionState: StateFlow<AdbConnectionState> = _connectionState.asStateFlow()

    private val _connectedEndpoint = MutableStateFlow<String?>(null)
    override val connectedEndpoint: StateFlow<String?> = _connectedEndpoint.asStateFlow()

    private val _deviceBanner = MutableStateFlow<String?>(null)
    val deviceBanner: StateFlow<String?> = _deviceBanner.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    internal class AdbStreamChannel(val localId: Int) {
        @Volatile var remoteId: Int = 0
        val openReady = Channel<Boolean>(1)
        val writeReady = Channel<Unit>(Channel.UNLIMITED)
        val dataChannel = Channel<ByteArray>(Channel.UNLIMITED)
        @Volatile var closed: Boolean = false
    }

    suspend fun connect(host: String, port: Int, timeoutMs: Int = 8000): Result<String> =
        withContext(Dispatchers.IO) {
            disconnect()
            _connectionState.value = AdbConnectionState.CONNECTING
            _lastError.value = null

            try {
                var activeSocket: Socket = Socket().apply {
                    tcpNoDelay = true
                    keepAlive = true
                    connect(InetSocketAddress(host.trim(), port), timeoutMs)
                    soTimeout = 15_000
                }

                var inStream = BufferedInputStream(activeSocket.getInputStream(), 65536)
                var outStream = BufferedOutputStream(activeSocket.getOutputStream(), 65536)

                socket = activeSocket
                input = inStream
                output = outStream

                // Send CNXN handshake (advertise delayed_ack/shell_v2 + TLS compatibility)
                val hostBanner = "host::features=shell_v2,cmd,stat_v2\u0000".toByteArray(Charsets.UTF_8)
                sendPacketRaw(outStream, A_CNXN, A_VERSION, MAX_DATA_REQUEST, hostBanner)

                var sentSignature = false
                var tlsUpgraded = false
                var banner = ""

                while (true) {
                    val pkt = readPacket(inStream)
                    when (pkt.command) {
                        A_CNXN -> {
                            maxPayload = pkt.arg1.coerceIn(4096, 1024 * 1024)
                            banner = pkt.payload.toString(Charsets.UTF_8).trimEnd('\u0000')
                            break
                        }
                        A_STLS -> {
                            if (tlsUpgraded) {
                                throw IllegalStateException("Duplicate STLS request from target")
                            }
                            // Acknowledge STLS upgrade and wrap existing TCP socket in TLS 1.3
                            sendPacketRaw(outStream, A_STLS, STLS_VERSION, 0, EMPTY_BYTES)
                            val sslContext = keyManager.createTls13SslContext()
                            val sslSock = (sslContext.socketFactory.createSocket(
                                activeSocket,
                                host.trim(),
                                port,
                                true
                            ) as SSLSocket).apply {
                                enabledProtocols = arrayOf("TLSv1.3")
                                soTimeout = 15_000
                                startHandshake()
                            }
                            activeSocket = sslSock
                            inStream = BufferedInputStream(sslSock.inputStream, 65536)
                            outStream = BufferedOutputStream(sslSock.outputStream, 65536)
                            socket = activeSocket
                            input = inStream
                            output = outStream
                            tlsUpgraded = true
                        }
                        A_AUTH -> {
                            if (pkt.arg0 == ADB_AUTH_TOKEN) {
                                if (!sentSignature) {
                                    val sig = keyManager.signToken(pkt.payload)
                                    sendPacketRaw(outStream, A_AUTH, ADB_AUTH_SIGNATURE, 0, sig)
                                    sentSignature = true
                                } else {
                                    _connectionState.value = AdbConnectionState.AWAITING_AUTHORIZATION
                                    activeSocket.soTimeout = 45_000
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

                activeSocket.soTimeout = 0
                _connectedEndpoint.value = "${host.trim()}:$port"
                _deviceBanner.value = if (tlsUpgraded) "TLS • $banner" else banner
                _connectionState.value = AdbConnectionState.CONNECTED
                startReaderLoop(inStream)
                startHeartbeatLoop()

                Result.success(_deviceBanner.value ?: banner)
            } catch (e: Exception) {
                val msg = when {
                    e.message?.contains("handshake", ignoreCase = true) == true ->
                        "Failed to connect (ADB) — pair first"
                    else -> "Failed to connect (ADB)"
                }
                disconnect()
                _lastError.value = msg
                _connectionState.value = AdbConnectionState.ERROR
                Result.failure(IllegalStateException(msg, e))
            }
        }

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        readerJob?.cancel()
        readerJob = null
        streams.values.forEach { ch ->
            ch.closed = true
            ch.openReady.trySend(false)
            ch.writeReady.close()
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

    override fun isConnected(): Boolean =
        _connectionState.value == AdbConnectionState.CONNECTED && socket?.isClosed == false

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

    /**
     * Bidirectional stream over the authenticated ADB TCP/TLS connection (e.g.
     * `localabstract:scrcpy`), allowing Scrcpy video/audio/control without an external
     * `adb forward` binary or extra open TCP ports on the target TV/phone.
     */
    inner class AdbBidirectionalStream internal constructor(
        private val localId: Int,
        private val stream: AdbStreamChannel
    ) : Closeable {
        @Volatile var isClosed: Boolean = false
            private set

        val inputStream: InputStream = object : InputStream() {
            private var current: ByteArray = EMPTY_BYTES
            private var pos: Int = 0

            override fun read(): Int {
                val single = ByteArray(1)
                val n = read(single, 0, 1)
                return if (n < 0) -1 else (single[0].toInt() and 0xFF)
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len <= 0) return 0
                if (isClosed) return -1
                while (pos >= current.size) {
                    val next = runBlocking { stream.dataChannel.receiveCatching().getOrNull() }
                        ?: return -1
                    current = next
                    pos = 0
                }
                val toCopy = minOf(len, current.size - pos)
                System.arraycopy(current, pos, b, off, toCopy)
                pos += toCopy
                return toCopy
            }

            override fun close() {
                this@AdbBidirectionalStream.close()
            }
        }

        val outputStream: OutputStream = object : OutputStream() {
            override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

            override fun write(b: ByteArray, off: Int, len: Int) {
                if (isClosed || stream.closed) throw EOFException("ADB stream closed")
                if (len <= 0) return
                var cursor = off
                val end = off + len
                val chunkMax = maxPayload.coerceIn(4096, 32 * 1024)
                while (cursor < end) {
                    val chunkLen = minOf(chunkMax, end - cursor)
                    val chunk = b.copyOfRange(cursor, cursor + chunkLen)
                    runBlocking {
                        sendPacket(A_WRTE, localId, stream.remoteId, chunk)
                        withTimeout(8_000L) { stream.writeReady.receive() }
                    }
                    cursor += chunkLen
                }
            }

            override fun flush() {
                // ADB packets are flushed immediately inside sendPacketRaw.
            }

            override fun close() {
                this@AdbBidirectionalStream.close()
            }
        }

        override fun close() {
            if (isClosed) return
            isClosed = true
            streams.remove(localId)
            stream.closed = true
            stream.openReady.trySend(false)
            stream.writeReady.close()
            stream.dataChannel.close()
            if (stream.remoteId != 0 && isConnected()) {
                scope.launch {
                    runCatching { sendPacket(A_CLSE, localId, stream.remoteId, EMPTY_BYTES) }
                }
            }
        }
    }

    suspend fun openBidirectionalStream(
        destination: String,
        timeoutMs: Long = 5_000L
    ): Result<AdbBidirectionalStream> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        val localId = nextLocalId.getAndIncrement()
        val stream = AdbStreamChannel(localId)
        streams[localId] = stream
        try {
            sendPacket(A_OPEN, localId, 0, "$destination\u0000".toByteArray(Charsets.UTF_8))
            val opened = withTimeout(timeoutMs) { stream.openReady.receive() }
            if (!opened || stream.remoteId == 0) {
                streams.remove(localId)
                return@withContext Result.failure(IllegalStateException("ADB refused stream '$destination'"))
            }
            Result.success(AdbBidirectionalStream(localId, stream))
        } catch (e: Exception) {
            streams.remove(localId)
            if (stream.remoteId != 0 && isConnected()) {
                runCatching { sendPacket(A_CLSE, localId, stream.remoteId, EMPTY_BYTES) }
            }
            Result.failure(e)
        }
    }

    /**
     * Pushes [bytes] directly to [remotePath] (e.g. `/data/local/tmp/docklink-scrcpy-server-5.2.jar`)
     * over the authenticated ADB `sync:` channel without requiring an external `adb` binary.
     */
    suspend fun pushFileBytes(
        remotePath: String,
        bytes: ByteArray,
        modeOctal: Int = AdbSyncProtocol.DEFAULT_FILE_MODE,
        timeoutMs: Long = 15_000L
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        val syncStream = openBidirectionalStream("sync:", timeoutMs = timeoutMs.coerceAtMost(5_000L))
            .getOrElse { return@withContext Result.failure(it) }
        try {
            withTimeout(timeoutMs) {
                when (val status = AdbSyncProtocol.pushBytes(
                    input = syncStream.inputStream,
                    output = syncStream.outputStream,
                    remotePath = remotePath,
                    bytes = bytes,
                    modeOctal = modeOctal
                )) {
                    is AdbSyncProtocol.SyncStatus.Okay -> Result.success(Unit)
                    is AdbSyncProtocol.SyncStatus.Fail -> Result.failure(IllegalStateException(status.message))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { syncStream.close() }
        }
    }

    /**
     * Streams a local [file] directly to [remotePath] over ADB `sync:` without buffering the full
     * file into heap memory.
     */
    suspend fun pushFile(
        remotePath: String,
        file: File,
        modeOctal: Int = AdbSyncProtocol.DEFAULT_FILE_MODE,
        timeoutMs: Long = 120_000L
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        if (!file.exists() || !file.isFile || !file.canRead()) {
            return@withContext Result.failure(IllegalStateException("File not readable: ${file.name}"))
        }
        val syncStream = openBidirectionalStream("sync:", timeoutMs = 8_000L)
            .getOrElse { return@withContext Result.failure(it) }
        try {
            withTimeout(timeoutMs) {
                FileInputStream(file).buffered().use { fis ->
                    when (val status = AdbSyncProtocol.pushStream(
                        input = syncStream.inputStream,
                        output = syncStream.outputStream,
                        remotePath = remotePath,
                        dataStream = fis,
                        modeOctal = modeOctal
                    )) {
                        is AdbSyncProtocol.SyncStatus.Okay -> Result.success(Unit)
                        is AdbSyncProtocol.SyncStatus.Fail -> Result.failure(IllegalStateException(status.message))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { syncStream.close() }
        }
    }

    /**
     * Pulls bytes from [remotePath] (e.g. `/sdcard/Pictures/DockLink_shot.png`) over ADB `sync:` RECV.
     */
    suspend fun pullFileBytes(
        remotePath: String,
        maxBytes: Int = 12 * 1024 * 1024,
        timeoutMs: Long = 15_000L
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        val syncStream = openBidirectionalStream("sync:", timeoutMs = timeoutMs.coerceAtMost(5_000L))
            .getOrElse { return@withContext Result.failure(it) }
        try {
            withTimeout(timeoutMs) {
                AdbSyncProtocol.pullBytes(
                    input = syncStream.inputStream,
                    output = syncStream.outputStream,
                    remotePath = remotePath,
                    maxBytes = maxBytes
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { syncStream.close() }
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
        val sanitized = rawText
            .take(120)
            .filter { it in ' '..'~' && it !in listOf(';', '&', '|', '`', '$', '"', '\'', '\\', '<', '>', '(', ')') }
            .replace(" ", "%s")
        if (sanitized.isEmpty()) return Result.success("")
        return shell("input text $sanitized", timeoutMs = 4_000L)
    }

    /**
     * Queries stable device identifiers (ADB serial, android_id, build fingerprint, model)
     * so recovery snapshots are tied to the physical device rather than transient wireless IPs/ports.
     */
    override suspend fun queryDeviceIdentity(
        endpoint: String,
        displayId: Int
    ): Result<TargetDeviceIdentity> {
        if (!isConnected()) return Result.failure(IllegalStateException("ADB not connected"))
        val (host, port) = RecoveryCodec.parseHostAndPort(endpoint)
        val serialPrimary = TargetDeviceIdentity.sanitizeStableId(
            shell("getprop ro.serialno", 2_500L).getOrNull()
        )
        val serialBoot = if (serialPrimary.isBlank()) {
            TargetDeviceIdentity.sanitizeStableId(
                shell("getprop ro.boot.serialno", 2_500L).getOrNull()
            )
        } else {
            ""
        }
        val androidId = TargetDeviceIdentity.sanitizeStableId(
            shell("settings get secure android_id", 2_500L).getOrNull()
        )
        val fingerprint = shell("getprop ro.build.fingerprint", 2_500L).getOrDefault("").trim()
            .takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .orEmpty()
        val model = shell("getprop ro.product.model", 2_500L).getOrDefault("").trim()
            .takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .orEmpty()

        return Result.success(
            TargetDeviceIdentity(
                adbSerial = serialPrimary.ifBlank { serialBoot },
                androidId = androidId,
                buildFingerprint = fingerprint,
                model = model,
                hostIp = host,
                port = port,
                displayId = displayId
            )
        )
    }

    /**
     * Reads back live display settings and detects which `wm`/`settings`/`power` commands are
     * supported on the target Android version and OEM skin.
     */
    override suspend fun queryCurrentDisplayState(
        endpoint: String,
        displayId: Int
    ): Result<CurrentDisplayState> {
        if (!isConnected()) return Result.failure(IllegalStateException("ADB not connected"))
        val safeDisplayId = displayId.coerceAtLeast(0)
        val unsupported = mutableListOf<String>()

        val sdkInt = shell("getprop ro.build.version.sdk", 2_500L)
            .getOrDefault("")
            .trim()
            .toIntOrNull() ?: 0

        val sizeCmd = if (safeDisplayId > 0) "wm size -d $safeDisplayId" else "wm size"
        val sizeRes = shell(sizeCmd, 3_000L)
        var sizeRaw = sizeRes.getOrNull()
        var sizeSupported = sizeRes.isSuccess && !isUnsupportedCommandOutput(sizeRaw)
        if (safeDisplayId > 0 && isUnsupportedDisplayFlag(sizeRaw)) {
            val fallback = shell("wm size", 3_000L)
            sizeRaw = fallback.getOrNull()
            sizeSupported = fallback.isSuccess && !isUnsupportedCommandOutput(sizeRaw)
            unsupported += "Per-display wm size flag (-d $safeDisplayId) unsupported; using primary"
        } else if (!sizeSupported) {
            unsupported += "wm size unsupported"
        }

        val densityCmd = if (safeDisplayId > 0) "wm density -d $safeDisplayId" else "wm density"
        val densityRes = shell(densityCmd, 3_000L)
        var densityRaw = densityRes.getOrNull()
        var densitySupported = densityRes.isSuccess && !isUnsupportedCommandOutput(densityRaw)
        if (safeDisplayId > 0 && isUnsupportedDisplayFlag(densityRaw)) {
            val fallback = shell("wm density", 3_000L)
            densityRaw = fallback.getOrNull()
            densitySupported = fallback.isSuccess && !isUnsupportedCommandOutput(densityRaw)
            unsupported += "Per-display wm density flag (-d $safeDisplayId) unsupported; using primary"
        } else if (!densitySupported) {
            unsupported += "wm density unsupported"
        }

        val overlayRes = shell("settings get global overlay_display_devices", 3_000L)
        val overlayRaw = overlayRes.getOrNull()?.trim()
        val overlaySupported = overlayRes.isSuccess && !isUnsupportedCommandOutput(overlayRaw)
        if (!overlaySupported) {
            unsupported += "overlay_display_devices setting unsupported"
        }

        val accelRes = shell("settings get system accelerometer_rotation", 2_500L)
        val userRotRes = shell("settings get system user_rotation", 2_500L)
        val accelRotRaw = accelRes.getOrNull()?.trim()
        val userRotRaw = userRotRes.getOrNull()?.trim()
        val rotationSupported = (accelRes.isSuccess && !isUnsupportedCommandOutput(accelRotRaw)) ||
            (userRotRes.isSuccess && !isUnsupportedCommandOutput(userRotRaw))
        if (!rotationSupported) {
            unsupported += "rotation settings unsupported"
        }

        val powerRes = shell("dumpsys power", 3_500L)
        val powerRaw = powerRes.getOrNull()
        val powerState = parseDisplayPowerState(powerRaw)
        val powerSupported = powerRes.isSuccess && !isUnsupportedCommandOutput(powerRaw) && powerState != null
        if (!powerSupported) {
            unsupported += "display power state unavailable"
        }

        val physicalSize = sizeRaw?.let { PHYSICAL_SIZE_REGEX.find(it)?.groupValues?.getOrNull(1) }
        val overrideSize = sizeRaw?.let { OVERRIDE_SIZE_REGEX.find(it)?.groupValues?.getOrNull(1) }
        val physicalDensity = densityRaw?.let { PHYSICAL_DENSITY_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
        val overrideDensity = densityRaw?.let { OVERRIDE_DENSITY_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
        val overlayValue = overlayRaw
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) && !it.equals("none", ignoreCase = true) }
            ?.takeIf { SAFE_OVERLAY_REGEX.matches(it) }

        return Result.success(
            CurrentDisplayState(
                endpoint = endpoint,
                displayId = safeDisplayId,
                physicalSize = physicalSize,
                overrideSize = overrideSize,
                physicalDensity = physicalDensity,
                overrideDensity = overrideDensity,
                overlayDisplayDevices = overlayValue,
                accelerometerRotation = accelRotRaw?.toIntOrNull()?.takeIf { it in 0..1 },
                userRotation = userRotRaw?.toIntOrNull()?.takeIf { it in 0..3 },
                displayPowerOn = powerState,
                commandSupport = DisplayCommandSupport(
                    sizeSupported = sizeSupported,
                    densitySupported = densitySupported,
                    overlaySupported = overlaySupported,
                    powerSupported = powerSupported,
                    rotationSupported = rotationSupported,
                    androidSdkInt = sdkInt,
                    unsupportedReasons = unsupported
                ),
                capturedAtMs = System.currentTimeMillis()
            )
        )
    }

    /**
     * Captures the target device's current screen & display settings (size, density,
     * overlay_display_devices, rotation, power state, device identity, and command support)
     * before DockLink applies any display modifications.
     */
    override suspend fun captureDisplaySnapshot(
        endpoint: String,
        displayId: Int,
        knownIdentity: TargetDeviceIdentity?
    ): Result<TargetDisplaySnapshot> {
        if (!isConnected()) return Result.failure(IllegalStateException("ADB not connected"))
        val identity = knownIdentity
            ?: queryDeviceIdentity(endpoint, displayId).getOrElse {
                TargetDeviceIdentity.fromEndpoint(endpoint, displayId)
            }
        val state = queryCurrentDisplayState(endpoint, displayId).getOrElse {
            return Result.failure(it)
        }

        return Result.success(
            TargetDisplaySnapshot(
                endpoint = endpoint,
                capturedAtMs = state.capturedAtMs,
                physicalSize = state.physicalSize,
                overrideSize = state.overrideSize,
                physicalDensity = state.physicalDensity,
                overrideDensity = state.overrideDensity,
                overlayDisplayDevices = state.overlayDisplayDevices,
                accelerometerRotation = state.accelerometerRotation,
                userRotation = state.userRotation,
                deviceIdentity = identity.copy(displayId = state.displayId),
                displayId = state.displayId,
                displayPowerOn = state.displayPowerOn,
                dirty = false,
                commandSupport = state.commandSupport
            )
        )
    }

    /**
     * Restores only the specified display [properties] independently so retries target only
     * failed properties and never clobber settings that already succeeded.
     */
    override suspend fun restoreDisplayProperties(
        snapshot: TargetDisplaySnapshot?,
        properties: Set<DisplayProperty>,
        restorePowerState: Boolean,
        displayId: Int
    ): Result<List<DisplayPropertyOutcome>> {
        if (!isConnected()) return Result.failure(IllegalStateException("ADB not connected"))
        val safeDisplayId = displayId.coerceAtLeast(0)
        val displayFlag = if (safeDisplayId > 0) " -d $safeDisplayId" else ""
        val support = snapshot?.commandSupport ?: DisplayCommandSupport()
        val outcomes = mutableListOf<DisplayPropertyOutcome>()

        if (DisplayProperty.OVERLAY in properties && support.overlaySupported) {
            val expectedOverlay = snapshot?.overlayDisplayDevices
                ?.takeIf { SAFE_OVERLAY_REGEX.matches(it) }
            val cmd = expectedOverlay
                ?.let { "settings put global overlay_display_devices $it" }
                ?: "settings put global overlay_display_devices none"
            val res = shell(cmd, 3_500L)
            val err = res.exceptionOrNull()?.message ?: errorIfUnsupported(res.getOrNull())
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.OVERLAY,
                success = res.isSuccess && err == null,
                attemptedValue = expectedOverlay ?: "none",
                error = err
            )
        }

        if (DisplayProperty.SIZE in properties && support.sizeSupported) {
            val expectedSize = snapshot?.overrideSize
                ?.takeIf { SAFE_SIZE_REGEX.matches(it) }
            val cmd = expectedSize?.let { "wm size$displayFlag $it" } ?: "wm size$displayFlag reset"
            var res = shell(cmd, 3_000L)
            if (safeDisplayId > 0 && isUnsupportedDisplayFlag(res.getOrNull())) {
                res = shell(expectedSize?.let { "wm size $it" } ?: "wm size reset", 3_000L)
            }
            val err = res.exceptionOrNull()?.message ?: errorIfUnsupported(res.getOrNull())
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.SIZE,
                success = res.isSuccess && err == null,
                attemptedValue = expectedSize ?: "reset",
                error = err
            )
        }

        if (DisplayProperty.DENSITY in properties && support.densitySupported) {
            val expectedDensity = snapshot?.overrideDensity
                ?.takeIf { it in 100..800 }
            val cmd = expectedDensity?.let { "wm density$displayFlag $it" } ?: "wm density$displayFlag reset"
            var res = shell(cmd, 3_000L)
            if (safeDisplayId > 0 && isUnsupportedDisplayFlag(res.getOrNull())) {
                res = shell(expectedDensity?.let { "wm density $it" } ?: "wm density reset", 3_000L)
            }
            val err = res.exceptionOrNull()?.message ?: errorIfUnsupported(res.getOrNull())
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.DENSITY,
                success = res.isSuccess && err == null,
                attemptedValue = expectedDensity?.toString() ?: "reset",
                error = err
            )
        }

        if (DisplayProperty.ROTATION in properties && support.rotationSupported) {
            var rotError: String? = null
            val accel = snapshot?.accelerometerRotation?.takeIf { it in 0..1 }
            val userRot = snapshot?.userRotation?.takeIf { it in 0..3 }
            if (accel != null) {
                val r = shell("settings put system accelerometer_rotation $accel", 2_500L)
                rotError = r.exceptionOrNull()?.message ?: errorIfUnsupported(r.getOrNull())
            }
            if (rotError == null && userRot != null) {
                val r = shell("settings put system user_rotation $userRot", 2_500L)
                rotError = r.exceptionOrNull()?.message ?: errorIfUnsupported(r.getOrNull())
            }
            if (accel != null || userRot != null) {
                outcomes += DisplayPropertyOutcome(
                    property = DisplayProperty.ROTATION,
                    success = rotError == null,
                    attemptedValue = "accel=${accel ?: "-"},user=${userRot ?: "-"}",
                    error = rotError
                )
            }
        }

        if (DisplayProperty.POWER in properties && restorePowerState && support.powerSupported) {
            val targetPower = snapshot?.displayPowerOn
            if (targetPower != null) {
                val keyCode = if (targetPower) 224 else 223 // WAKEUP / SLEEP
                val r = shell("input keyevent $keyCode", 2_500L)
                val err = r.exceptionOrNull()?.message ?: errorIfUnsupported(r.getOrNull())
                outcomes += DisplayPropertyOutcome(
                    property = DisplayProperty.POWER,
                    success = r.isSuccess && err == null,
                    attemptedValue = if (targetPower) "on" else "off",
                    error = err
                )
            }
        }

        return Result.success(outcomes)
    }

    /**
     * Explicit factory-default display reset (`overlay_display_devices none`, `wm size reset`,
     * `wm density reset`) plus waking the display.
     */
    override suspend fun resetToDeviceDefaults(displayId: Int): Result<List<DisplayPropertyOutcome>> {
        val props = setOf(DisplayProperty.OVERLAY, DisplayProperty.SIZE, DisplayProperty.DENSITY)
        val res = restoreDisplayProperties(
            snapshot = null,
            properties = props,
            restorePowerState = false,
            displayId = displayId
        )
        if (isConnected()) {
            shell("input keyevent 224", 2_500L) // KEYCODE_WAKEUP
        }
        return res
    }

    /**
     * Reads back live display properties and compares each requested property against [snapshot]
     * (or physical defaults when [snapshot] is null).
     */
    override suspend fun verifyDisplayProperties(
        snapshot: TargetDisplaySnapshot?,
        properties: Set<DisplayProperty>,
        verifyPowerState: Boolean,
        displayId: Int
    ): Result<List<DisplayPropertyOutcome>> {
        if (!isConnected()) return Result.failure(IllegalStateException("ADB not connected"))
        val endpoint = connectedEndpoint.value.orEmpty()
        val live = queryCurrentDisplayState(endpoint, displayId).getOrElse {
            return Result.failure(it)
        }
        val support = live.commandSupport
        val outcomes = mutableListOf<DisplayPropertyOutcome>()

        if (DisplayProperty.OVERLAY in properties && support.overlaySupported) {
            val expected = snapshot?.overlayDisplayDevices?.takeIf { SAFE_OVERLAY_REGEX.matches(it) }
            val actual = live.overlayDisplayDevices
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.OVERLAY,
                success = actual == expected,
                attemptedValue = expected ?: "none",
                actualValue = actual ?: "none",
                error = if (actual == expected) null else "Overlay mismatch (expected ${expected ?: "none"}, got ${actual ?: "none"})"
            )
        }

        if (DisplayProperty.SIZE in properties && support.sizeSupported) {
            val expected = snapshot?.overrideSize?.takeIf { SAFE_SIZE_REGEX.matches(it) }
            val actual = live.overrideSize
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.SIZE,
                success = actual == expected,
                attemptedValue = expected ?: "reset",
                actualValue = actual ?: "physical",
                error = if (actual == expected) null else "Size mismatch (expected ${expected ?: "physical"}, got ${actual ?: "physical"})"
            )
        }

        if (DisplayProperty.DENSITY in properties && support.densitySupported) {
            val expected = snapshot?.overrideDensity?.takeIf { it in 100..800 }
            val actual = live.overrideDensity
            outcomes += DisplayPropertyOutcome(
                property = DisplayProperty.DENSITY,
                success = actual == expected,
                attemptedValue = expected?.toString() ?: "reset",
                actualValue = actual?.toString() ?: "physical",
                error = if (actual == expected) null else "Density mismatch (expected ${expected ?: "physical"}, got ${actual ?: "physical"})"
            )
        }

        if (DisplayProperty.ROTATION in properties && support.rotationSupported) {
            val expectedAccel = snapshot?.accelerometerRotation?.takeIf { it in 0..1 }
            val expectedUser = snapshot?.userRotation?.takeIf { it in 0..3 }
            if (expectedAccel != null || expectedUser != null) {
                val accelOk = expectedAccel == null || live.accelerometerRotation == expectedAccel
                val userOk = expectedUser == null || live.userRotation == expectedUser
                outcomes += DisplayPropertyOutcome(
                    property = DisplayProperty.ROTATION,
                    success = accelOk && userOk,
                    attemptedValue = "accel=${expectedAccel ?: "-"},user=${expectedUser ?: "-"}",
                    actualValue = "accel=${live.accelerometerRotation ?: "-"},user=${live.userRotation ?: "-"}",
                    error = if (accelOk && userOk) null else "Rotation settings did not match snapshot"
                )
            }
        }

        if (DisplayProperty.POWER in properties && verifyPowerState && support.powerSupported) {
            val expectedPower = snapshot?.displayPowerOn
            if (expectedPower != null && live.displayPowerOn != null) {
                outcomes += DisplayPropertyOutcome(
                    property = DisplayProperty.POWER,
                    success = live.displayPowerOn == expectedPower,
                    attemptedValue = if (expectedPower) "on" else "off",
                    actualValue = if (live.displayPowerOn == true) "on" else "off",
                    error = if (live.displayPowerOn == expectedPower) null else "Power state mismatch"
                )
            }
        }

        return Result.success(outcomes)
    }

    /**
     * Restores the target device's display settings back to a captured pre-connection snapshot.
     * If no snapshot is available, restores stock defaults (`overlay_display_devices none`,
     * `wm size reset`, `wm density reset`) and wakes the screen.
     */
    suspend fun restoreDisplaySnapshot(snapshot: TargetDisplaySnapshot?): Result<String> {
        val props = buildSet {
            add(DisplayProperty.OVERLAY)
            add(DisplayProperty.SIZE)
            add(DisplayProperty.DENSITY)
            if (snapshot?.accelerometerRotation != null || snapshot?.userRotation != null) {
                add(DisplayProperty.ROTATION)
            }
        }
        val res = restoreDisplayProperties(snapshot, props, restorePowerState = false)
        if (isConnected()) {
            shell("input keyevent 224", 2_500L) // KEYCODE_WAKEUP
        }
        return res.fold(
            onSuccess = { outcomes ->
                val failed = outcomes.firstOrNull { !it.success }
                if (failed != null) {
                    Result.failure(IllegalStateException(failed.error ?: "Failed to restore ${failed.property.label}"))
                } else {
                    Result.success("Display restored")
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    /**
     * Reads back `wm size`, `wm density`, and `overlay_display_devices` to verify that
     * display restoration actually took effect on the target device.
     */
    suspend fun verifyDisplayMatchesSnapshot(snapshot: TargetDisplaySnapshot?): Boolean {
        val res = verifyDisplayProperties(
            snapshot = snapshot,
            properties = setOf(DisplayProperty.OVERLAY, DisplayProperty.SIZE, DisplayProperty.DENSITY),
            verifyPowerState = false,
            displayId = snapshot?.displayId ?: 0
        )
        return res.getOrNull()?.all { it.success } == true
    }

    /**
     * Dock Reset Mode: restores overlay displays, size/density overrides, and wakes screen.
     */
    suspend fun resetTargetDisplay(): Result<String> = restoreDisplaySnapshot(null)

    /**
     * Dock 0.2.0 Game Mode App Picker: queries installed 3rd-party packages on the connected ADB target
     * and categorizes them into Launchers/Emulators, Games, and Other apps.
     */
    suspend fun listTargetApps(): Result<List<TargetAppEntry>> {
        val res = shell("pm list packages -3", 6_000L)
        return res.map { raw ->
            raw.lineSequence()
                .map { it.removePrefix("package:").trim() }
                .filter { it.isNotBlank() && it.matches(PACKAGE_REGEX) }
                .distinct()
                .sorted()
                .map { pkg -> classifyPackage(pkg) }
                .toList()
        }
    }

    suspend fun launchTargetApp(packageName: String): Result<String> {
        if (!packageName.matches(PACKAGE_REGEX)) {
            return Result.failure(IllegalArgumentException("Invalid package name"))
        }
        return shell("monkey -p $packageName -c android.intent.category.LAUNCHER 1", 5_000L)
    }

    suspend fun launchActivity(packageName: String, activityClass: String): Result<String> {
        if (!packageName.matches(PACKAGE_REGEX) || !activityClass.matches(PACKAGE_REGEX)) {
            return Result.failure(IllegalArgumentException("Invalid component name"))
        }
        return shell("am start -n $packageName/$activityClass", 6_000L)
    }

    suspend fun getTargetAbi(): String {
        return shell("getprop ro.product.cpu.abi", 3_000L).getOrNull()?.trim().orEmpty()
    }

    suspend fun getTargetAbis(): List<String> {
        val listOut = shell("getprop ro.product.cpu.abilist", 3_000L).getOrNull()?.trim().orEmpty()
        if (listOut.isNotBlank()) {
            return listOut.split(',').map { it.trim() }.filter { it.isNotBlank() }
        }
        val single = getTargetAbi()
        return if (single.isNotBlank()) listOf(single) else emptyList()
    }

    /**
     * Reads the connected target device's current display/camera rotation (0, 90, 180, or 270°)
     * so DockLink's Camera Mode viewport can auto-rotate when the remote camera device turns.
     */
    suspend fun fetchDeviceRotationDegrees(): Int? {
        if (!isConnected()) return null
        val inputOut = shell("dumpsys input | grep -m1 SurfaceOrientation", 1_500L).getOrDefault("")
        com.example.core.camera.CameraRotationHelper.parseRemoteRotationDegrees(inputOut)?.let { return it }
        val winOut = shell("dumpsys window displays | grep -m1 -E 'mCurrentOrientation|mRotation'", 1_500L).getOrDefault("")
        return com.example.core.camera.CameraRotationHelper.parseRemoteRotationDegrees(winOut)
    }

    /**
     * Verifies a package exists on the target via `pm path`, then launches via `am start`
     * with automatic fallback to `monkey -c LAUNCHER` (important on Wear OS watches).
     */
    suspend fun verifyAndLaunchPackage(
        packageName: String,
        preferredActivity: String? = null
    ): Result<String> {
        if (!packageName.matches(PACKAGE_REGEX)) {
            return Result.failure(IllegalArgumentException("Invalid package name"))
        }
        val pathOut = shell("pm path $packageName", 5_000L).getOrNull().orEmpty()
        if (!pathOut.contains("package:", ignoreCase = true)) {
            return Result.failure(IllegalStateException("Package $packageName not found on target"))
        }
        if (!preferredActivity.isNullOrBlank() && preferredActivity.matches(PACKAGE_REGEX)) {
            val amRes = shell("am start -n $packageName/$preferredActivity", 6_000L)
            val amOut = amRes.getOrNull().orEmpty()
            if (amRes.isSuccess && !amOut.contains("Error", ignoreCase = true) && !amOut.contains("Exception", ignoreCase = true)) {
                return Result.success(amOut.ifBlank { "Launched $packageName/$preferredActivity" })
            }
        }
        return shell("monkey -p $packageName -c android.intent.category.LAUNCHER 1", 6_000L)
    }

    suspend fun isTargetWearWatch(): Boolean {
        if (!isConnected()) return false
        val probe = shell(
            "echo CHAR=$(getprop ro.build.characteristics); pm list features 2>/dev/null | grep -E 'type\\.watch|wear'",
            3_500L
        ).getOrDefault("")
        return isWatchProbeOutput(probe)
    }

    suspend fun grantDockLinkRuntimePermissions(packageName: String) {
        if (!isConnected() || !packageName.matches(PACKAGE_REGEX)) return
        shell(
            "pm enable $packageName 2>/dev/null || true; " +
                "pm grant $packageName android.permission.RECORD_AUDIO 2>/dev/null || true; " +
                "pm grant $packageName android.permission.POST_NOTIFICATIONS 2>/dev/null || true; " +
                "pm grant $packageName android.permission.BLUETOOTH_CONNECT 2>/dev/null || true; " +
                "appops set $packageName PROJECT_MEDIA allow 2>/dev/null || true",
            timeoutMs = 5_000L
        )
    }

    /**
     * Pushes a standalone APK to `/data/local/tmp/` via ADB `sync:` and installs it with
     * `pm install -t -r -g` + temp cleanup (matching `sndcpy`'s reliable install flow),
     * falling back to `pm install-create`/`install-write` (`installApks`) if direct `pm install`
     * rejects the temp path on an OEM ROM.
     */
    suspend fun pushAndInstallApkSndcpyStyle(
        apkFile: File,
        remoteTempPath: String = "/data/local/tmp/docklink-install.apk",
        installerPackage: String? = PLAY_STORE_INSTALLER_PACKAGE,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        if (!apkFile.exists() || !apkFile.isFile || !apkFile.canRead() || apkFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("No readable APK file found"))
        }

        val sizeKb = (apkFile.length() / 1024L).coerceAtLeast(1L)
        onProgress("Transferring ${apkFile.name} ($sizeKb KB) to $remoteTempPath...")
        val pushRes = pushFile(remoteTempPath, apkFile)
        if (pushRes.isSuccess) {
            val safeInstaller = installerPackage?.trim()?.takeIf { it.matches(PACKAGE_REGEX) }
            onProgress("Running pm install -t -r -g $remoteTempPath...")
            val installCmd = if (safeInstaller != null) {
                "out=$(pm install -t -r -g -i $safeInstaller $remoteTempPath 2>&1); " +
                    "echo \"\$out\" | grep -qi Success || out=$(pm install -t -r -g $remoteTempPath 2>&1); " +
                    "rm -f $remoteTempPath; echo \"\$out\""
            } else {
                "out=$(pm install -t -r -g $remoteTempPath 2>&1); rm -f $remoteTempPath; echo \"\$out\""
            }
            val pmOut = shell(installCmd, timeoutMs = 90_000L).getOrNull().orEmpty().trim()
            if (pmOut.contains("Success", ignoreCase = true)) {
                return@withContext Result.success(pmOut)
            }
            onProgress("pm install returned: ${pmOut.ifBlank { "no output" }} — falling back to install-write stream...")
        } else {
            onProgress("sync push unavailable (${pushRes.exceptionOrNull()?.message}) — using install-write stream...")
        }

        installApks(
            apkFiles = listOf(apkFile),
            installerPackage = installerPackage,
            onProgress = onProgress
        )
    }

    /**
     * Streams one or more local APK files directly onto the connected Wireless ADB target
     * (e.g., Wear OS smartwatch or Android TV) using Android's native `pm install-create`,
     * binary-clean `exec:pm install-write -S`, and `pm install-commit`.
     */
    suspend fun installApks(
        apkFiles: List<File>,
        installerPackage: String? = PLAY_STORE_INSTALLER_PACKAGE,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isConnected()) return@withContext Result.failure(IllegalStateException("ADB not connected"))
        val validFiles = apkFiles
            .distinctBy { it.absolutePath }
            .filter { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
        if (validFiles.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No readable APK files found on device"))
        }

        val totalSize = validFiles.sumOf { it.length() }
        val safeInstaller = installerPackage
            ?.trim()
            ?.takeIf { it.matches(PACKAGE_REGEX) }
        // Try Play Store installer tag (-i com.android.vending) first, then fall back to standard flags
        val createCommands = buildList {
            if (safeInstaller != null) {
                add("pm install-create -i $safeInstaller -r -g -S $totalSize")
                add("pm install-create -i $safeInstaller -r -S $totalSize")
                add("pm install-create -i $safeInstaller -r")
            }
            add("pm install-create -r -g -S $totalSize")
            add("pm install-create -r -S $totalSize")
            add("pm install-create -r")
        }
        var createOut = ""
        var sessionId: String? = null
        var usedCommand = ""
        for (cmd in createCommands) {
            val res = shell(cmd, 12_000L)
            createOut = res.getOrElse { it.message.orEmpty() }
            sessionId = Regex("\\[(\\d+)]").find(createOut)?.groupValues?.getOrNull(1)
            if (sessionId != null) {
                usedCommand = cmd
                break
            }
        }
        if (sessionId == null) {
            return@withContext Result.failure(IllegalStateException("pm install-create failed: $createOut"))
        }

        val installerNote = if (safeInstaller != null && usedCommand.contains("-i $safeInstaller")) {
            " · installer: $safeInstaller"
        } else {
            ""
        }
        onProgress("Created install session #$sessionId (${validFiles.size} APK file(s), ${totalSize / 1024} KB$installerNote)")

        try {
            val usedNames = HashSet<String>()
            validFiles.forEachIndexed { idx, file ->
                val size = file.length()
                val rawName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                var splitName = when {
                    idx == 0 && rawName.equals("base.apk", ignoreCase = true) -> "base.apk"
                    rawName.endsWith(".apk", ignoreCase = true) && rawName.length >= 5 -> rawName
                    idx == 0 -> "base.apk"
                    else -> "split_$idx.apk"
                }
                if (!usedNames.add(splitName)) {
                    splitName = "split_${idx}_${rawName.take(24)}"
                    if (!splitName.endsWith(".apk", ignoreCase = true)) splitName += ".apk"
                    usedNames.add(splitName)
                }
                onProgress("Streaming $splitName (${size / 1024} KB)...")
                val writeRes = execStreamInput(
                    command = "pm install-write -S $size $sessionId $splitName -",
                    file = file
                )
                val writeOut = writeRes.getOrElse { err ->
                    runCatching { shell("pm install-abandon $sessionId", 4_000L) }
                    return@withContext Result.failure(err)
                }
                if (writeOut.contains("Failure", ignoreCase = true) || writeOut.contains("Error", ignoreCase = true)) {
                    runCatching { shell("pm install-abandon $sessionId", 4_000L) }
                    return@withContext Result.failure(IllegalStateException(writeOut))
                }
            }

            onProgress("Committing install session #$sessionId...")
            val commitOut = shell("pm install-commit $sessionId", 60_000L)
                .getOrElse { return@withContext Result.failure(it) }
            if (commitOut.contains("Success", ignoreCase = true)) {
                Result.success(commitOut)
            } else {
                Result.failure(IllegalStateException(commitOut.ifBlank { "Install commit failed" }))
            }
        } catch (e: Exception) {
            runCatching { shell("pm install-abandon $sessionId", 4_000L) }
            Result.failure(e)
        }
    }

    private suspend fun execStreamInput(
        command: String,
        file: File,
        timeoutMs: Long = 120_000L
    ): Result<String> = withContext(Dispatchers.IO) {
        val localId = nextLocalId.getAndIncrement()
        val stream = AdbStreamChannel(localId)
        streams[localId] = stream

        try {
            sendPacket(A_OPEN, localId, 0, "exec:$command\u0000".toByteArray(Charsets.UTF_8))
            val opened = withTimeout(10_000L) { stream.openReady.receive() }
            if (!opened) return@withContext Result.failure(IllegalStateException("ADB exec stream rejected"))

            val chunkSize = maxPayload.coerceIn(4096, 32 * 1024)
            val buffer = ByteArray(chunkSize)
            FileInputStream(file).use { fis ->
                while (true) {
                    val read = fis.read(buffer)
                    if (read <= 0) break
                    val payload = if (read == buffer.size) buffer.copyOf() else buffer.copyOfRange(0, read)
                    sendPacket(A_WRTE, localId, stream.remoteId, payload)
                    withTimeout(20_000L) { stream.writeReady.receive() }
                }
            }

            val outBuf = ByteArrayOutputStream()
            withTimeout(timeoutMs) {
                for (chunk in stream.dataChannel) {
                    outBuf.write(chunk)
                }
            }
            val text = outBuf.toString(Charsets.UTF_8.name()).trim()
            if (text.contains("Failure", ignoreCase = true) || text.contains("Error", ignoreCase = true)) {
                Result.failure(IllegalStateException(text))
            } else {
                Result.success(text)
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            streams.remove(localId)
            if (stream.remoteId != 0 && isConnected()) {
                runCatching { sendPacket(A_CLSE, localId, stream.remoteId, EMPTY_BYTES) }
            }
        }
    }

    override suspend fun fetchDeviceTelemetry(): DeviceTelemetry {
        if (!isConnected()) return DeviceTelemetry()
        val manufacturer = shell("getprop ro.product.manufacturer", 2_500L).getOrDefault("").trim()
        val brand = shell("getprop ro.product.brand", 2_500L).getOrDefault("").trim()
        val deviceCode = shell("getprop ro.product.device", 2_500L).getOrDefault("").trim()
        val model = shell("getprop ro.product.model", 3_000L).getOrDefault("Android Device").ifBlank { "Android Device" }
        val rawSerial = shell("getprop ro.serialno", 2_000L).getOrDefault("").trim()
            .takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: shell("getprop ro.boot.serialno", 2_000L).getOrDefault("").trim()
                .takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: shell("settings get secure android_id", 2_000L).getOrDefault("").trim()
                .takeIf { it.isNotBlank() && it != "null" }
            ?: ""
        val ver = shell("getprop ro.build.version.release", 3_000L).getOrDefault("-")
        val sdkInt = shell("getprop ro.build.version.sdk", 2_000L).getOrDefault("").trim().toIntOrNull() ?: 0
        val probe = shell(
            "echo CHAR=$(getprop ro.build.characteristics); " +
                "pm list features 2>/dev/null | grep -E 'leanback|television|type\\.watch' | tr '\\n' ' '; echo; " +
                "for p in /data/local/tmp/scrcpy-server.jar /data/local/tmp/scrcpy-server; do [ -f \"\$p\" ] && echo \"SCRCPY=\$p\" && break; done",
            3_500L
        ).getOrDefault("")
        val characteristics = Regex("CHAR=([^\\r\\n]*)").find(probe)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val lowerProbe = "$characteristics $probe $model $deviceCode".lowercase()
        val isWatch = probe.contains("android.hardware.type.watch", ignoreCase = true) ||
            characteristics.contains("watch", ignoreCase = true)
        val isTv = !isWatch && (
            probe.contains("android.software.leanback", ignoreCase = true) ||
                probe.contains("android.hardware.type.television", ignoreCase = true) ||
                characteristics.contains("tv", ignoreCase = true) ||
                lowerProbe.contains("mibox") || lowerProbe.contains("mi box") ||
                lowerProbe.contains("bravia") || lowerProbe.contains("shield") ||
                lowerProbe.contains("chromecast") || lowerProbe.contains("android tv") ||
                lowerProbe.contains("google tv") || lowerProbe.contains("fire tv") ||
                Regex("\\baft[a-z0-9]{2,4}\\b").containsMatchIn(lowerProbe)
            )
        val isTablet = !isWatch && !isTv && characteristics.contains("tablet", ignoreCase = true)
        val scrcpyServerPath = Regex("SCRCPY=([^\\r\\n]*)").find(probe)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val detectedRoleLabel = when {
            isTv -> "TV"
            isWatch -> "Watch"
            isTablet -> "Tablet"
            else -> "Phone"
        }

        val wm = shell("wm size", 3_000L).getOrDefault("")
        val res = wm.substringAfter("Override size:", wm.substringAfter("Physical size:", "-")).trim()
        val battOut = shell("dumpsys battery", 3_000L).getOrDefault("")
        val batt = DeviceTelemetryParser.parseBattery(battOut)
        val memOut = shell("cat /proc/meminfo", 3_000L).getOrDefault("")
        val ram = DeviceTelemetryParser.parseMemInfo(memOut)
        val uptimeOut = shell("cat /proc/uptime", 2_500L).getOrDefault("")
        val uptimeLabel = DeviceTelemetryParser.parseUptimeLabel(uptimeOut)
        val cpuPct = run {
            val s1 = shell("head -n 1 /proc/stat", 2_000L).getOrDefault("")
            delay(180L)
            val s2 = shell("head -n 1 /proc/stat", 2_000L).getOrDefault("")
            DeviceTelemetryParser.parseCpuUsageFromStat(s1, s2)
                ?: DeviceTelemetryParser.parseCpuLineFromTop(
                    shell("top -n 1 -b | head -n 5", 3_000L).getOrDefault("")
                )
        }
        return DeviceTelemetry(
            model = model,
            manufacturer = manufacturer,
            brand = brand,
            deviceCode = deviceCode,
            hardwareId = rawSerial,
            androidVersion = "Android $ver",
            sdkInt = sdkInt,
            characteristics = characteristics,
            isTv = isTv,
            isWatch = isWatch,
            isTablet = isTablet,
            detectedRoleLabel = detectedRoleLabel,
            scrcpyServerPath = scrcpyServerPath,
            hasScrcpyServer = scrcpyServerPath.isNotBlank(),
            batteryLevel = if (isTv) -1 else batt.level,
            isCharging = if (isTv) false else batt.isCharging,
            resolution = res.ifBlank { "-" },
            tempC = if (isTv) null else batt.tempC,
            cpuUsagePct = cpuPct,
            ramUsedMb = ram?.usedMb,
            ramTotalMb = ram?.totalMb,
            uptimeLabel = uptimeLabel
        )
    }

    private fun classifyPackage(pkg: String): TargetAppEntry {
        val lower = pkg.lowercase()
        val displayName = pkg.substringAfterLast('.')
            .replace('_', ' ')
            .replaceFirstChar { it.uppercase() }
        val category = when {
            LAUNCHER_HINTS.any { lower.contains(it) } -> TargetAppEntry.Category.LAUNCHER
            GAME_HINTS.any { lower.contains(it) } -> TargetAppEntry.Category.GAME
            else -> TargetAppEntry.Category.OTHER
        }
        return TargetAppEntry(packageName = pkg, label = displayName, category = category)
    }

    private fun startReaderLoop(inStream: InputStream) {
        readerJob = scope.launch {
            try {
                while (isActive) {
                    val pkt = readPacket(inStream)
                    lastPacketAtMs = android.os.SystemClock.elapsedRealtime()
                    when (pkt.command) {
                        A_OKAY -> {
                            val stream = streams[pkt.arg1]
                            if (stream != null) {
                                if (stream.remoteId == 0) {
                                    stream.remoteId = pkt.arg0
                                    stream.openReady.trySend(true)
                                } else {
                                    stream.writeReady.trySend(Unit)
                                }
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
                                stream.writeReady.close()
                                stream.dataChannel.close()
                                if (pkt.arg0 != 0) {
                                    runCatching { sendPacket(A_CLSE, pkt.arg1, pkt.arg0, EMPTY_BYTES) }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                heartbeatJob?.cancel()
                heartbeatJob = null
                if (_connectionState.value == AdbConnectionState.CONNECTED) {
                    _connectionState.value = AdbConnectionState.DISCONNECTED
                    _connectedEndpoint.value = null
                }
                streams.values.forEach {
                    it.closed = true
                    it.openReady.trySend(false)
                    it.writeReady.close()
                    it.dataChannel.close()
                }
                streams.clear()
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            var consecutiveFailures = 0
            while (isActive && isConnected()) {
                val intervalMs = powerBudgetManager?.current()?.adbHeartbeatIntervalMs ?: 45_000L
                delay(intervalMs)
                if (!isConnected()) break
                // Skip ping if real ADB traffic arrived recently
                val sinceTraffic = android.os.SystemClock.elapsedRealtime() - lastPacketAtMs
                if (lastPacketAtMs > 0L && sinceTraffic in 0L until (intervalMs - 2_000L)) {
                    consecutiveFailures = 0
                    continue
                }
                val ping = shell("true", timeoutMs = 4_000L)
                if (ping.isSuccess) {
                    consecutiveFailures = 0
                } else {
                    consecutiveFailures++
                    if (consecutiveFailures >= 2) {
                        disconnect()
                        break
                    }
                }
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
        private const val A_STLS = 0x534c5453
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257

        private const val A_VERSION = 0x01000001
        private const val STLS_VERSION = 0x01000000
        private const val MAX_DATA_REQUEST = 256 * 1024

        private const val ADB_AUTH_TOKEN = 1
        private const val ADB_AUTH_SIGNATURE = 2
        private const val ADB_AUTH_RSAPUBLICKEY = 3

        const val PLAY_STORE_INSTALLER_PACKAGE = "com.android.vending"
        private val EMPTY_BYTES = ByteArray(0)
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val SAFE_SIZE_REGEX = Regex("^\\d{3,4}x\\d{3,4}$")
        private val SAFE_OVERLAY_REGEX = Regex("^[a-zA-Z0-9x/,.;_-]+$")
        private val PHYSICAL_SIZE_REGEX = Regex("Physical size:\\s*(\\d+x\\d+)")
        private val OVERRIDE_SIZE_REGEX = Regex("Override size:\\s*(\\d+x\\d+)")

        fun isWatchProbeOutput(probe: String): Boolean {
            if (probe.isBlank()) return false
            val charLine = Regex("CHAR=([^\\r\\n]*)").find(probe)?.groupValues?.getOrNull(1).orEmpty()
            return probe.contains("android.hardware.type.watch", ignoreCase = true) ||
                charLine.contains("watch", ignoreCase = true)
        }
        private val PHYSICAL_DENSITY_REGEX = Regex("Physical density:\\s*(\\d+)")
        private val OVERRIDE_DENSITY_REGEX = Regex("Override density:\\s*(\\d+)")
        private val UNSUPPORTED_HINTS = listOf(
            "not found",
            "unknown command",
            "inaccessible",
            "securityexception",
            "permission denial",
            "cannot find service",
            "not authorized",
            "device unauthorized"
        )
        private val DISPLAY_FLAG_UNSUPPORTED_HINTS = listOf(
            "unknown option",
            "unexpected argument",
            "illegal option",
            "usage: wm",
            "invalid display"
        )
        private val LAUNCHER_HINTS = listOf(
            "retroarch", "ppsspp", "dolphin", "aethersx", "nethersx", "yuzu", "suyu", "citra",
            "duckstation", "drastic", "daijisho", "esde", "pegasus", "launcher", "limelight", "moonlight"
        )
        private val GAME_HINTS = listOf(
            "game", "mihoyo", "hoyoverse", "supercell", "riotgames", "minecraft", "roblox",
            "activision", "pubg", "codm", "blizzard", "valvesoftware", "ea.", "ubisoft", "playrix",
            "epicgames", "mojang", "terraria", "stardew", "balatro", "deadcells", "genshin"
        )

        private fun isUnsupportedCommandOutput(raw: String?): Boolean {
            val lower = raw?.lowercase() ?: return true
            return UNSUPPORTED_HINTS.any { lower.contains(it) }
        }

        private fun isUnsupportedDisplayFlag(raw: String?): Boolean {
            val lower = raw?.lowercase() ?: return false
            return DISPLAY_FLAG_UNSUPPORTED_HINTS.any { lower.contains(it) }
        }

        private fun errorIfUnsupported(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val lower = raw.lowercase()
            return if (UNSUPPORTED_HINTS.any { lower.contains(it) }) {
                raw.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: "Command unsupported"
            } else {
                null
            }
        }

        private fun parseDisplayPowerState(raw: String?): Boolean? {
            if (raw.isNullOrBlank()) return null
            val lower = raw.lowercase()
            return when {
                lower.contains("mwakefulness=awake") || lower.contains("display power: state=on") -> true
                lower.contains("mwakefulness=asleep") ||
                    lower.contains("mwakefulness=dozing") ||
                    lower.contains("display power: state=off") -> false
                else -> null
            }
        }
    }
}
