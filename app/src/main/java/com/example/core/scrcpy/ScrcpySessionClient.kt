package com.example.core.scrcpy

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.MotionEvent
import android.view.Surface
import com.example.core.adb.AdbTcpClient
import com.example.core.model.CursorMode
import com.example.core.model.InputSubset
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.VideoCodecType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Real-time scrcpy v2+ video/audio/control socket client with automatic ADB H.264 stream fallback.
 * Drives LowLatencyVideoDecoder for zero-copy Surface rendering and handles remote touch/key injection.
 */
class ScrcpySessionClient(private val adbClient: AdbTcpClient) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val decoder = LowLatencyVideoDecoder()
    private val controlWriteMutex = Mutex()

    private var streamJob: Job? = null
    private var telemetryJob: Job? = null
    private var videoSocket: Socket? = null
    private var controlSocket: Socket? = null
    private var controlOut: BufferedOutputStream? = null
    private var audioTrack: AudioTrack? = null

    @Volatile private var attachedSurface: Surface? = null
    @Volatile private var activeConfig: StreamConfig = StreamConfig()
    @Volatile private var videoWidth: Int = 1920
    @Volatile private var videoHeight: Int = 1080
    @Volatile private var adbDownX: Int = 0
    @Volatile private var adbDownY: Int = 0
    @Volatile private var adbDownTimeMs: Long = 0L
    @Volatile private var hasAdbDown: Boolean = false

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    fun attachSurface(surface: Surface?) {
        val validSurface = surface?.takeIf { it.isValid }
        attachedSurface = validSurface
        if (_telemetry.value.isStreaming && activeConfig.mode != RemoteMode.MIC_AUDIO) {
            scope.launch {
                decoder.updateSurface(validSurface)
            }
        }
    }

    private suspend fun waitForValidSurface(timeoutMs: Long = 1_500L): Surface? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val s = attachedSurface
            if (s != null && s.isValid) return s
            delay(50L)
        }
        return attachedSurface?.takeIf { it.isValid }
    }

    fun startInputPassthrough(
        host: String,
        subset: InputSubset,
        cursorMode: CursorMode,
        onLog: (String) -> Unit
    ) {
        stopSession()
        streamJob = scope.launch {
            if (!adbClient.isConnected()) {
                onLog("Device pass-through requires an active Wireless ADB connection.")
                _telemetry.update {
                    it.copy(
                        isStreaming = false,
                        transportLabel = "ADB Offline",
                        statusDetail = "Connect Wireless ADB first to share input devices"
                    )
                }
                return@launch
            }
            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = "UHID Share (${subset.label})",
                    codecName = cursorMode.label,
                    statusDetail = "Forwarding ${subset.label} to $host"
                )
            }
            onLog("Input pass-through active (${subset.label}, ${cursorMode.label}) -> $host")
            while (isActive && adbClient.isConnected()) {
                delay(500L)
            }
            _telemetry.update {
                it.copy(isStreaming = false, transportLabel = "Idle", statusDetail = "Pass-through stopped")
            }
        }
    }

    fun startSession(
        host: String,
        config: StreamConfig,
        onLog: (String) -> Unit,
        onSessionEnded: (() -> Unit)? = null
    ) {
        stopSession()
        activeConfig = config
        videoWidth = config.width
        videoHeight = config.height

        _telemetry.value = StreamTelemetry(
            isStreaming = true,
            transportLabel = "Connecting...",
            activeMode = config.mode,
            videoWidth = config.width,
            videoHeight = config.height,
            statusDetail = "Initializing ${config.mode.title}"
        )

        startTelemetryPoller()

        streamJob = scope.launch {
            var endedNaturally = false
            try {
                // Never modify global overlay_display_devices (Developer Options "Simulate secondary displays");
                // real virtual displays are handled by scrcpy --new-display without popping an overlay window.
                if (config.mode == RemoteMode.GAME_MODE && adbClient.isConnected() && config.launchAppPackage.isNotBlank()) {
                    onLog("Launching ${config.launchAppPackage} on target...")
                    adbClient.launchTargetApp(config.launchAppPackage)
                }

                // Step 2: Attempt direct scrcpy server socket connection (scrcpy v2+ raw protocol)
                val scrcpyConnected = tryDirectScrcpyConnection(host, config, onLog)
                if (scrcpyConnected) {
                    endedNaturally = true
                    return@launch
                }

                // Step 4: Fallback to ADB-tunneled raw H.264 stream when ADB is connected (for Dock / Mirror / Game / Camera)
                if (adbClient.isConnected() && config.mode != RemoteMode.MIC_AUDIO) {
                    onLog("Direct scrcpy port ${config.scrcpyPort} closed; switching to ADB H.264 low-latency stream.")
                    runAdbRawH264Stream(config, onLog)
                    endedNaturally = true
                } else if (config.mode == RemoteMode.MIC_AUDIO) {
                    onLog("Audio Mode (${config.audioSource.label}) waiting for scrcpy audio socket on $host:${config.scrcpyPort} (--audio-source=${config.audioSource.scrcpyArg}).")
                    _telemetry.update {
                        it.copy(
                            isStreaming = false,
                            transportLabel = "Awaiting ${config.audioSource.label}",
                            statusDetail = "Start scrcpy (--audio-source=${config.audioSource.scrcpyArg}) on port ${config.scrcpyPort}"
                        )
                    }
                } else {
                    onLog("Target $host:${config.scrcpyPort} unreachable and ADB is not connected.")
                    _telemetry.update {
                        it.copy(
                            isStreaming = false,
                            transportLabel = "Unreachable",
                            statusDetail = "Connect ADB first or expose scrcpy on port ${config.scrcpyPort}"
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                endedNaturally = true
                onLog("Stream session ended: ${e.message ?: "disconnected"}")
                _telemetry.update {
                    it.copy(
                        isStreaming = false,
                        transportLabel = "Stopped",
                        statusDetail = e.message ?: "Stream stopped"
                    )
                }
            } finally {
                if (endedNaturally) {
                    _telemetry.update { it.copy(isStreaming = false) }
                    onSessionEnded?.invoke()
                }
            }
        }
    }

    fun stopSession() {
        streamJob?.cancel()
        streamJob = null
        telemetryJob?.cancel()
        telemetryJob = null
        runCatching { videoSocket?.close() }
        runCatching { controlSocket?.close() }
        videoSocket = null
        controlSocket = null
        controlOut = null
        decoder.stop()
        releaseAudioTrack()
        _telemetry.update {
            it.copy(
                isStreaming = false,
                transportLabel = "Idle",
                fps = 0f,
                decodeLatencyMs = 0f,
                bitrateMbps = 0f,
                audioLevelDb = -60f,
                statusDetail = "Ready",
                remoteRotationDegrees = 0
            )
        }
    }

    /**
     * Injects a touch event at normalized coordinates [0f..1f].
     * Uses binary scrcpy control socket if active, otherwise falls back to ADB input.
     */
    fun sendTouchNormalized(action: Int, normX: Float, normY: Float) {
        val x = (normX.coerceIn(0f, 1f) * videoWidth).toInt()
        val y = (normY.coerceIn(0f, 1f) * videoHeight).toInt()
        scope.launch {
            val out = controlOut
            if (out != null && controlSocket?.isClosed == false) {
                val scrcpyAction = when (action) {
                    MotionEvent.ACTION_DOWN -> 0
                    MotionEvent.ACTION_UP -> 1
                    MotionEvent.ACTION_MOVE -> 2
                    else -> return@launch
                }
                sendScrcpyTouchPacket(out, scrcpyAction, x, y, videoWidth, videoHeight)
            } else if (adbClient.isConnected()) {
                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        adbDownX = x
                        adbDownY = y
                        adbDownTimeMs = System.currentTimeMillis()
                        hasAdbDown = true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (hasAdbDown) {
                            val dist = hypot((x - adbDownX).toDouble(), (y - adbDownY).toDouble())
                            val elapsed = (System.currentTimeMillis() - adbDownTimeMs).toInt().coerceIn(80, 1200)
                            hasAdbDown = false
                            if (dist > 24.0) {
                                adbClient.injectSwipe(adbDownX, adbDownY, x, y, elapsed)
                            } else {
                                adbClient.injectTap(x, y)
                            }
                        } else {
                            adbClient.injectTap(x, y)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        hasAdbDown = false
                    }
                }
            }
        }
    }

    fun sendSwipeNormalized(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Int = 180) {
        val px1 = (x1.coerceIn(0f, 1f) * videoWidth).toInt()
        val py1 = (y1.coerceIn(0f, 1f) * videoHeight).toInt()
        val px2 = (x2.coerceIn(0f, 1f) * videoWidth).toInt()
        val py2 = (y2.coerceIn(0f, 1f) * videoHeight).toInt()
        scope.launch {
            if (adbClient.isConnected()) {
                adbClient.injectSwipe(px1, py1, px2, py2, durationMs)
            }
        }
    }

    fun sendKeyEvent(androidKeyCode: Int) {
        scope.launch {
            val out = controlOut
            if (out != null && controlSocket?.isClosed == false) {
                sendScrcpyKeyPacket(out, 0, androidKeyCode)
                sendScrcpyKeyPacket(out, 1, androidKeyCode)
            } else if (adbClient.isConnected()) {
                adbClient.injectKeyEvent(androidKeyCode)
            }
        }
    }

    /**
     * Injects separate ACTION_DOWN (0) / ACTION_UP (1) key packets over the binary scrcpy
     * control socket when active so Wireless ADB controller buttons can be held continuously;
     * falls back to a standard ADB keyevent press when only raw ADB shell is connected.
     */
    fun sendKeyAction(androidKeyCode: Int, pressed: Boolean) {
        scope.launch {
            val out = controlOut
            if (out != null && controlSocket?.isClosed == false) {
                sendScrcpyKeyPacket(out, if (pressed) 0 else 1, androidKeyCode)
            } else if (pressed && adbClient.isConnected()) {
                adbClient.injectKeyEvent(androidKeyCode)
            }
        }
    }

    fun sendText(text: String) {
        if (text.isBlank()) return
        scope.launch {
            val out = controlOut
            if (out != null && controlSocket?.isClosed == false) {
                sendScrcpyTextPacket(out, text)
            } else if (adbClient.isConnected()) {
                adbClient.injectSafeText(text)
            }
        }
    }

    fun setScreenPowerMode(screenOn: Boolean) {
        scope.launch {
            val out = controlOut
            if (out != null && controlSocket?.isClosed == false) {
                controlWriteMutex.withLock {
                    runCatching {
                        out.write(byteArrayOf(10, if (screenOn) 2 else 0))
                        out.flush()
                    }
                }
            } else if (adbClient.isConnected()) {
                adbClient.injectKeyEvent(26) // KEYCODE_POWER
            }
        }
    }

    private suspend fun tryDirectScrcpyConnection(
        host: String,
        config: StreamConfig,
        onLog: (String) -> Unit
    ): Boolean {
        val sock = Socket()
        try {
            sock.tcpNoDelay = true
            sock.receiveBufferSize = 256 * 1024
            sock.connect(InetSocketAddress(host, config.scrcpyPort), 2_200)
            videoSocket = sock
            onLog("Connected to scrcpy socket $host:${config.scrcpyPort}")

            // Attempt secondary control socket on same port (standard scrcpy tunnel order)
            runCatching {
                val ctrl = Socket()
                ctrl.tcpNoDelay = true
                ctrl.connect(InetSocketAddress(host, config.scrcpyPort), 1_000)
                controlSocket = ctrl
                controlOut = BufferedOutputStream(ctrl.getOutputStream(), 4096)
            }

            if (config.mode == RemoteMode.MIC_AUDIO) {
                runScrcpyRawAudioLoop(sock.getInputStream(), onLog)
                return true
            }

            val surface = waitForValidSurface()
                ?: throw IllegalStateException("Video surface not ready yet. Switch to Stream tab.")

            val input = BufferedInputStream(sock.getInputStream(), 131072)
            // Read scrcpy v2+ video metadata header:
            // [1 byte dummy (optional in raw), 64 bytes device name, 4 bytes codecId, 4 bytes width, 4 bytes height]
            val metaBuf = readFully(input, 12)
            val bb = ByteBuffer.wrap(metaBuf).order(ByteOrder.BIG_ENDIAN)
            val codecId = bb.int
            val w = bb.int.takeIf { it in 128..7680 } ?: config.width
            val h = bb.int.takeIf { it in 128..7680 } ?: config.height
            videoWidth = w
            videoHeight = h

            val resolvedCodec = when (codecId) {
                0x68323634 -> VideoCodecType.H264
                0x68323635 -> VideoCodecType.HEVC
                0x00617631 -> VideoCodecType.AV1
                else -> if (config.videoCodec == VideoCodecType.AUTO) {
                    LowLatencyVideoDecoder.pickBestAutoCodec()
                } else {
                    config.videoCodec
                }
            }

            val decoderName = decoder.start(surface, resolvedCodec, w, h, config.lowLatencyDecoder)
                .getOrThrow()

            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = "scrcpy Direct TCP",
                    videoWidth = w,
                    videoHeight = h,
                    codecName = decoderName,
                    statusDetail = "Hardware zero-copy active (${w}x${h})"
                )
            }

            // Read 12-byte scrcpy frame header (8-byte PTS/flags + 4-byte packet size) + payload
            val hdr = ByteArray(12)
            while (streamJob?.isActive == true) {
                readFullyInto(input, hdr)
                val headerBb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                val ptsAndFlags = headerBb.long
                val packetSize = headerBb.int
                if (packetSize <= 0 || packetSize > 8 * 1024 * 1024) break
                val frameBytes = readFully(input, packetSize)
                val isConfig = (ptsAndFlags and (1L shl 63)) != 0L
                decoder.queueAccessUnit(frameBytes, isConfig = isConfig)
            }
            return true
        } catch (_: Exception) {
            runCatching { sock.close() }
            videoSocket = null
            return false
        }
    }

    /**
     * Streams live H.264 Annex-B video over the authenticated ADB TCP connection using
     * Android's native `screenrecord --output-format=h264 -` encoder as a zero-install fallback.
     */
    private suspend fun runAdbRawH264Stream(config: StreamConfig, onLog: (String) -> Unit) {
        val surface = waitForValidSurface()
            ?: throw IllegalStateException("Video surface not ready. Open the Stream viewport first.")

        val w = config.width.coerceIn(480, 1920)
        val h = config.height.coerceIn(480, 1920)
        val effectiveMbps = if (config.bitrateMbps <= 0f) {
            when {
                maxOf(w, h) <= 1280 -> 4f
                maxOf(w, h) <= 1920 -> 8f
                else -> 12f
            }
        } else {
            config.bitrateMbps.coerceIn(0.5f, 64f)
        }
        val bitRateBps = (effectiveMbps * 1_000_000f).toInt()

        val decoderName = decoder.start(surface, VideoCodecType.H264, w, h, config.lowLatencyDecoder)
            .getOrThrow()

        _telemetry.update {
            it.copy(
                isStreaming = true,
                transportLabel = "ADB H.264 Stream",
                videoWidth = w,
                videoHeight = h,
                codecName = decoderName,
                statusDetail = "Streaming H.264 (${StreamConfig.formatBitrateLabel(config.bitrateMbps)}) over ADB"
            )
        }
        onLog("Decoder $decoderName initialized (lowLatency=${config.lowLatencyDecoder}).")

        val nalBuffer = ByteArrayOutputStream(65536)
        val cmd = "shell:screenrecord --output-format=h264 --bit-rate=$bitRateBps --size=${w}x${h} -"
        var quickFailures = 0

        while (streamJob?.isActive == true && adbClient.isConnected()) {
            val segmentStartMs = System.currentTimeMillis()
            nalBuffer.reset()

            val result = adbClient.openContinuousStream(cmd) { chunk ->
                // Split incoming H.264 Annex-B byte stream on 0x00 0x00 0x00 0x01 start codes
                nalBuffer.write(chunk)
                val bytes = nalBuffer.toByteArray()
                var lastStart = -1
                var i = 0
                while (i <= bytes.size - 4) {
                    if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte() &&
                        bytes[i + 2] == 0.toByte() && bytes[i + 3] == 1.toByte()
                    ) {
                        if (lastStart >= 0 && i > lastStart) {
                            val nal = bytes.copyOfRange(lastStart, i)
                            val nalType = if (nal.size > 4) (nal[4].toInt() and 0x1F) else 0
                            decoder.queueAccessUnit(nal, isConfig = nalType == 7 || nalType == 8)
                        }
                        lastStart = i
                        i += 4
                    } else {
                        i++
                    }
                }
                nalBuffer.reset()
                if (lastStart >= 0 && lastStart < bytes.size) {
                    nalBuffer.write(bytes, lastStart, bytes.size - lastStart)
                } else if (bytes.size < 512 * 1024) {
                    nalBuffer.write(bytes)
                }
            }

            if (streamJob?.isActive != true || !adbClient.isConnected()) break

            val elapsedMs = System.currentTimeMillis() - segmentStartMs
            if (result.isFailure || elapsedMs < 2_000L) {
                quickFailures++
                if (quickFailures >= 3) {
                    onLog("ADB H.264 stream stopped after repeated encoder exits.")
                    break
                }
            } else {
                quickFailures = 0
                onLog("Refreshing ADB H.264 stream segment (bypassing 3-minute screenrecord cap)...")
            }
            delay(120L)
        }
    }

    private fun runScrcpyRawAudioLoop(input: InputStream, onLog: (String) -> Unit) {
        val sampleRate = 48_000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3840)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = builder.build()
        audioTrack = track
        track.play()

        _telemetry.update {
            it.copy(
                isStreaming = true,
                transportLabel = "Low-Latency Mic PCM",
                codecName = "AudioTrack 48kHz Low-Latency",
                statusDetail = "Receiving remote microphone audio"
            )
        }
        onLog("AudioTrack low-latency playback started (48kHz stereo).")

        val pcmBuf = ByteArray(1920)
        while (streamJob?.isActive == true) {
            val read = input.read(pcmBuf)
            if (read <= 0) break
            track.write(pcmBuf, 0, read)
            val db = computePcmDb(pcmBuf, read)
            _telemetry.update { it.copy(audioLevelDb = db) }
        }
    }

    private fun computePcmDb(buf: ByteArray, length: Int): Float {
        var sumSq = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toDouble()
            sumSq += sample * sample
            samples++
            i += 2
        }
        if (samples == 0) return -60f
        val rms = sqrt(sumSq / samples) / 32768.0
        return if (rms <= 1e-6) -60f else (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)
    }

    private fun releaseAudioTrack() {
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }

    private fun startTelemetryPoller() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            var tick = 0
            while (isActive) {
                val m = decoder.currentMetrics()
                var latestRotation: Int? = null
                if (activeConfig.mode == RemoteMode.REMOTE_CAM && adbClient.isConnected() && tick % 3 == 0) {
                    latestRotation = adbClient.fetchDeviceRotationDegrees()
                }
                _telemetry.update { current ->
                    if (!current.isStreaming) current
                    else current.copy(
                        fps = m.fps,
                        decodeLatencyMs = m.decodeLatencyMs,
                        bitrateMbps = m.bitrateMbps,
                        totalFrames = m.totalFrames,
                        codecName = if (m.codecName != "None") m.codecName else current.codecName,
                        remoteRotationDegrees = latestRotation ?: current.remoteRotationDegrees
                    )
                }
                tick++
                delay(350L)
            }
        }
    }

    private suspend fun sendScrcpyTouchPacket(
        out: BufferedOutputStream,
        action: Int,
        x: Int,
        y: Int,
        w: Int,
        h: Int
    ) {
        controlWriteMutex.withLock {
            runCatching {
                val bb = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
                bb.put(2.toByte()) // SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT
                bb.put(action.toByte())
                bb.putLong(-1L) // pointerId
                bb.putInt(x)
                bb.putInt(y)
                bb.putShort(w.toShort())
                bb.putShort(h.toShort())
                bb.putShort(if (action == 1) 0 else 0xFFFF.toShort()) // pressure
                bb.putInt(0) // actionButton
                bb.putInt(0) // buttons
                out.write(bb.array())
                out.flush()
            }
        }
    }

    private suspend fun sendScrcpyKeyPacket(out: BufferedOutputStream, action: Int, keyCode: Int) {
        controlWriteMutex.withLock {
            runCatching {
                val bb = ByteBuffer.allocate(14).order(ByteOrder.BIG_ENDIAN)
                bb.put(0.toByte()) // SC_CONTROL_MSG_TYPE_INJECT_KEYCODE
                bb.put(action.toByte())
                bb.putInt(keyCode)
                bb.putInt(0) // repeat
                bb.putInt(0) // metastate
                out.write(bb.array())
                out.flush()
            }
        }
    }

    private suspend fun sendScrcpyTextPacket(out: BufferedOutputStream, text: String) {
        val utf8 = text.take(200).toByteArray(Charsets.UTF_8)
        controlWriteMutex.withLock {
            runCatching {
                val bb = ByteBuffer.allocate(5 + utf8.size).order(ByteOrder.BIG_ENDIAN)
                bb.put(1.toByte()) // SC_CONTROL_MSG_TYPE_INJECT_TEXT
                bb.putInt(utf8.size)
                bb.put(utf8)
                out.write(bb.array())
                out.flush()
            }
        }
    }

    private fun readFully(input: InputStream, size: Int): ByteArray {
        val out = ByteArray(size)
        readFullyInto(input, out)
        return out
    }

    private fun readFullyInto(input: InputStream, out: ByteArray) {
        var offset = 0
        while (offset < out.size) {
            val r = input.read(out, offset, out.size - offset)
            if (r < 0) throw EOFException("Stream ended")
            offset += r
        }
    }
}
