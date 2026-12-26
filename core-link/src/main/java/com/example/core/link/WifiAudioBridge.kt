package com.example.core.link

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.core.network.NetworkEndpointUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WifiAudioRole(val id: String) {
    RECEIVE("receive"),
    SEND("send")
}

enum class WifiAudioSource(val id: String) {
    SYSTEM_AUDIO("system"),
    MICROPHONE("mic")
}

enum class WifiAudioCodec(val id: String, val label: String) {
    PCM("pcm", "PCM"),
    AAC("aac", "AAC")
}

data class WifiAudioConfig(
    val role: WifiAudioRole = WifiAudioRole.RECEIVE,
    val source: WifiAudioSource = WifiAudioSource.SYSTEM_AUDIO,
    val targetHost: String = "",
    val port: Int = WifiAudioPacketCodec.DEFAULT_PORT,
    val sampleRateHz: Int = 48_000,
    val stereo: Boolean = true,
    val gainPct: Int = 100,
    val muted: Boolean = false,
    val lowLatency: Boolean = true,
    val delayMs: Int = WifiAudioPacketCodec.DEFAULT_DELAY_MS,
    val codec: WifiAudioCodec = WifiAudioCodec.PCM
)

data class WifiAudioState(
    val isActive: Boolean = false,
    val isStarting: Boolean = false,
    val role: WifiAudioRole = WifiAudioRole.RECEIVE,
    val source: WifiAudioSource = WifiAudioSource.SYSTEM_AUDIO,
    val targetHost: String = "",
    val port: Int = WifiAudioPacketCodec.DEFAULT_PORT,
    val localIp: String = "",
    val sampleRateHz: Int = 48_000,
    val stereo: Boolean = true,
    val gainPct: Int = 100,
    val isMuted: Boolean = false,
    val lowLatency: Boolean = true,
    val delayMs: Int = WifiAudioPacketCodec.DEFAULT_DELAY_MS,
    val codec: WifiAudioCodec = WifiAudioCodec.PCM,
    val levelFraction: Float = 0f,
    val packetsSent: Long = 0L,
    val packetsReceived: Long = 0L,
    val packetsDropped: Long = 0L,
    val kbps: Int = 0,
    val remotePeerIp: String = "",
    val latencyEstimateMs: Int = 5,
    val supportsSystemAudioCapture: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
    val statusDetail: String = "Standby",
    val error: String? = null
)

/**
 * Pure-Kotlin UDP audio framing & PCM utility for DockLink's Android-to-Android Wi-Fi Audio mode.
 *
 * Frame layout (16-byte header + 16-bit LE PCM payload):
 * - [0..3]  ASCII magic `"DAUD"`
 * - [4]     protocol version (`1`)
 * - [5]     flags (`0x01` stereo, `0x02` system audio, `0x04` low latency)
 * - [6..7]  channel count (uint16 BE)
 * - [8..11] packet sequence number (int32 BE)
 * - [12..13] sampleRateHz / 10 (uint16 BE, e.g. `4800` for 48 kHz)
 * - [14..15] PCM payload length in bytes (uint16 BE)
 */
object WifiAudioPacketCodec {
    const val DEFAULT_PORT = 48220
    const val DEFAULT_DELAY_MS = 20
    const val MIN_DELAY_MS = 5
    const val MAX_DELAY_MS = 500
    val DELAY_PRESETS_MS: List<Int> = listOf(5, 20, 60, 120, 250)

    fun clampDelayMs(delayMs: Int): Int = delayMs.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)

    const val HEADER_SIZE = 16
    const val VERSION: Byte = 1
    const val FLAG_STEREO = 0x01
    const val FLAG_SYSTEM_AUDIO = 0x02
    const val FLAG_LOW_LATENCY = 0x04
    const val FLAG_AAC = 0x08
    private val MAGIC = byteArrayOf('D'.code.toByte(), 'A'.code.toByte(), 'U'.code.toByte(), 'D'.code.toByte())

    data class DecodedPacket(
        val sequence: Int,
        val sampleRateHz: Int,
        val channels: Int,
        val isSystemAudio: Boolean,
        val isLowLatency: Boolean,
        val pcmBytes: ByteArray,
        val codec: WifiAudioCodec = WifiAudioCodec.PCM
    )

    fun frameBytesFor5Ms(sampleRateHz: Int, stereo: Boolean): Int {
        val channels = if (stereo) 2 else 1
        val samplesPerChannel = (sampleRateHz / 200).coerceAtLeast(80)
        // Each 16-bit PCM sample is 2 bytes; keep below safe Wi-Fi MTU payload (~1400B)
        return (samplesPerChannel * channels * 2).coerceAtMost(1360)
    }

    fun encode(
        sequence: Int,
        sampleRateHz: Int,
        stereo: Boolean,
        isSystemAudio: Boolean,
        lowLatency: Boolean,
        pcmData: ByteArray,
        pcmOffset: Int = 0,
        pcmLength: Int = pcmData.size - pcmOffset,
        codec: WifiAudioCodec = WifiAudioCodec.PCM
    ): ByteArray {
        val safeLen = pcmLength.coerceIn(0, 1400)
        val out = ByteArray(HEADER_SIZE + safeLen)
        System.arraycopy(MAGIC, 0, out, 0, 4)
        out[4] = VERSION
        var flags = 0
        if (stereo) flags = flags or FLAG_STEREO
        if (isSystemAudio) flags = flags or FLAG_SYSTEM_AUDIO
        if (lowLatency) flags = flags or FLAG_LOW_LATENCY
        if (codec == WifiAudioCodec.AAC) flags = flags or FLAG_AAC
        out[5] = flags.toByte()

        val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        bb.putShort(6, (if (stereo) 2 else 1).toShort())
        bb.putInt(8, sequence)
        bb.putShort(12, (sampleRateHz / 10).coerceIn(800, 19_200).toShort())
        bb.putShort(14, safeLen.toShort())
        if (safeLen > 0) {
            System.arraycopy(pcmData, pcmOffset, out, HEADER_SIZE, safeLen)
        }
        return out
    }

    fun decode(packet: ByteArray, length: Int = packet.size): DecodedPacket? {
        if (length < HEADER_SIZE || length > packet.size) return null
        if (packet[0] != MAGIC[0] || packet[1] != MAGIC[1] || packet[2] != MAGIC[2] || packet[3] != MAGIC[3]) {
            return null
        }
        if (packet[4] != VERSION) return null
        val flags = packet[5].toInt() and 0xFF
        val bb = ByteBuffer.wrap(packet, 0, length).order(ByteOrder.BIG_ENDIAN)
        val channels = (bb.getShort(6).toInt() and 0xFFFF).coerceIn(1, 2)
        val seq = bb.getInt(8)
        val sampleRateHz = (bb.getShort(12).toInt() and 0xFFFF) * 10
        val payloadLen = bb.getShort(14).toInt() and 0xFFFF
        if (sampleRateHz < 8_000 || payloadLen <= 0 || HEADER_SIZE + payloadLen > length) {
            return null
        }
        val payload = packet.copyOfRange(HEADER_SIZE, HEADER_SIZE + payloadLen)
        val codec = if ((flags and FLAG_AAC) != 0) WifiAudioCodec.AAC else WifiAudioCodec.PCM
        return DecodedPacket(
            sequence = seq,
            sampleRateHz = sampleRateHz,
            channels = channels,
            isSystemAudio = (flags and FLAG_SYSTEM_AUDIO) != 0,
            isLowLatency = (flags and FLAG_LOW_LATENCY) != 0,
            pcmBytes = payload,
            codec = codec
        )
    }

    /** Computes normalized RMS amplitude `[0f..1f]` for 16-bit signed little-endian PCM. */
    fun computeRmsLevel(pcm: ByteArray, length: Int = pcm.size): Float {
        val sampleCount = (length.coerceAtMost(pcm.size)) / 2
        if (sampleCount <= 0) return 0f
        var sumSq = 0.0
        var i = 0
        while (i + 1 < sampleCount * 2) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toDouble() / 32768.0
            sumSq += sample * sample
            i += 2
        }
        val rms = sqrt(sumSq / sampleCount)
        return (rms * 2.8).toFloat().coerceIn(0f, 1f)
    }

    /** Applies gain percentage `[0..200]` or mute in-place on 16-bit signed LE PCM. */
    fun applyGainPcm16(pcm: ByteArray, length: Int, gainPct: Int, muted: Boolean) {
        val safeLen = length.coerceAtMost(pcm.size)
        if (muted || gainPct <= 0) {
            pcm.fill(0, 0, safeLen)
            return
        }
        if (gainPct == 100) return
        val factor = gainPct.coerceIn(0, 200) / 100f
        var i = 0
        while (i + 1 < safeLen) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = (hi shl 8) or lo
            val scaled = (sample * factor).roundToInt().coerceIn(-32768, 32767)
            pcm[i] = (scaled and 0xFF).toByte()
            pcm[i + 1] = ((scaled shr 8) and 0xFF).toByte()
            i += 2
        }
    }

    fun resolveLocalLanIp(): String {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching ""
            val candidates = mutableListOf<String>()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isNotBlank()) candidates.add(ip)
                    }
                }
            }
            candidates.firstOrNull { it.startsWith("192.168.") || it.startsWith("10.") }
                ?: candidates.firstOrNull { it.startsWith("172.") }
                ?: candidates.firstOrNull()
                .orEmpty()
        }.getOrDefault("")
    }
}

/**
 * Low-latency Android-to-Android Wi-Fi Audio streamer & receiver over UDP.
 *
 * - **Receive mode (Speaker)**: Zero extra permissions required; listens on UDP `port`
 *   (default `48220`) and plays incoming 16-bit PCM frames via `AudioTrack` (`MODE_STREAM`).
 * - **Send mode (Microphone)**: Uses `AudioRecord(MIC)` on Android 7+ (API 24+) while active.
 * - **Send mode (System Audio)**: Uses `AudioPlaybackCaptureConfiguration` on Android 10+ (API 29+)
 *   backed by a `MediaProjection` token owned by `WifiAudioForegroundService`.
 */
class WifiAudioBridge(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(
        WifiAudioState(localIp = WifiAudioPacketCodec.resolveLocalLanIp())
    )
    val state: StateFlow<WifiAudioState> = _state.asStateFlow()

    @Volatile private var activeSocket: DatagramSocket? = null
    @Volatile private var activeRecord: AudioRecord? = null
    @Volatile private var activeTrack: AudioTrack? = null
    @Volatile private var activeProjection: MediaProjection? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var liveGainPct: Int = 100
    @Volatile private var liveMuted: Boolean = false
    @Volatile private var liveDelayMs: Int = WifiAudioPacketCodec.DEFAULT_DELAY_MS
    @Volatile private var currentJob: Job? = null
    private val seqGen = AtomicInteger(0)

    fun refreshLocalIp() {
        val ip = WifiAudioPacketCodec.resolveLocalLanIp()
        _state.update { it.copy(localIp = ip) }
    }

    fun updateSettings(transform: (WifiAudioState) -> WifiAudioState) {
        _state.update { prev ->
            val next = transform(prev)
            liveGainPct = next.gainPct.coerceIn(0, 200)
            liveMuted = next.isMuted
            liveDelayMs = WifiAudioPacketCodec.clampDelayMs(next.delayMs)
            next
        }
    }

    fun setMuted(muted: Boolean) {
        liveMuted = muted
        _state.update { it.copy(isMuted = muted) }
    }

    fun setGainPct(gainPct: Int) {
        val clamped = gainPct.coerceIn(0, 200)
        liveGainPct = clamped
        _state.update { it.copy(gainPct = clamped) }
    }

    fun setDelayMs(delayMs: Int) {
        val clamped = WifiAudioPacketCodec.clampDelayMs(delayMs)
        liveDelayMs = clamped
        _state.update { it.copy(delayMs = clamped, latencyEstimateMs = clamped) }
    }

    fun startReceiver(config: WifiAudioConfig) {
        stop()
        val bindPort = config.port.coerceIn(1024, 65535)
        liveGainPct = config.gainPct.coerceIn(0, 200)
        liveMuted = config.muted
        liveDelayMs = WifiAudioPacketCodec.clampDelayMs(config.delayMs)
        val localIp = WifiAudioPacketCodec.resolveLocalLanIp()
        _state.value = WifiAudioState(
            isActive = false,
            isStarting = true,
            role = WifiAudioRole.RECEIVE,
            source = config.source,
            targetHost = config.targetHost,
            port = bindPort,
            localIp = localIp,
            sampleRateHz = config.sampleRateHz,
            stereo = config.stereo,
            gainPct = liveGainPct,
            isMuted = liveMuted,
            lowLatency = config.lowLatency,
            delayMs = liveDelayMs,
            latencyEstimateMs = liveDelayMs,
            statusDetail = "Listening on UDP :$bindPort…",
            error = null
        )

        currentJob = scope.launch {
            var track: AudioTrack? = null
            var trackRate = 0
            var trackChannels = 0
            var lastSeq: Int? = null
            var rxPackets = 0L
            var dropped = 0L
            var bytesInWindow = 0L
            var windowStartMs = System.currentTimeMillis()
            var smoothedLevel = 0f

            try {
                val sock = DatagramSocket(bindPort).apply {
                    receiveBufferSize = 128 * 1024
                    soTimeout = 1_000
                }
                activeSocket = sock
                _state.update {
                    it.copy(
                        isActive = true,
                        isStarting = false,
                        statusDetail = if (localIp.isNotBlank()) "Listening on $localIp:$bindPort" else "Listening on UDP :$bindPort"
                    )
                }

                val rxBuf = ByteArray(1600)
                val datagram = DatagramPacket(rxBuf, rxBuf.size)
                val preBuffer = ArrayDeque<ByteArray>()
                var preBufferBytes = 0
                var lastAppliedDelayMs = liveDelayMs
                var priming = true

                while (isActive && !sock.isClosed) {
                    val got = runCatching {
                        sock.receive(datagram)
                        true
                    }.getOrDefault(false)
                    if (!got) {
                        smoothedLevel *= 0.6f
                        // Stream gap: re-prime jitter buffer cleanly on next burst
                        preBuffer.clear()
                        preBufferBytes = 0
                        priming = true
                        _state.update { it.copy(levelFraction = if (smoothedLevel < 0.01f) 0f else smoothedLevel, kbps = 0) }
                        continue
                    }

                    val decoded = WifiAudioPacketCodec.decode(datagram.data, datagram.length) ?: continue
                    val prevSeq = lastSeq
                    if (prevSeq != null && decoded.sequence > prevSeq + 1) {
                        dropped += (decoded.sequence - prevSeq - 1).coerceAtMost(200)
                    }
                    lastSeq = decoded.sequence

                    val currentDelayMs = WifiAudioPacketCodec.clampDelayMs(liveDelayMs)
                    if (currentDelayMs != lastAppliedDelayMs) {
                        lastAppliedDelayMs = currentDelayMs
                        preBuffer.clear()
                        preBufferBytes = 0
                        priming = true
                    }

                    if (track == null || trackRate != decoded.sampleRateHz || trackChannels != decoded.channels) {
                        runCatching {
                            track?.stop()
                            track?.release()
                        }
                        track = createAudioTrack(
                            sampleRateHz = decoded.sampleRateHz,
                            stereo = decoded.channels >= 2,
                            lowLatency = decoded.isLowLatency || config.lowLatency,
                            delayMs = currentDelayMs
                        )
                        activeTrack = track
                        trackRate = decoded.sampleRateHz
                        trackChannels = decoded.channels
                        preBuffer.clear()
                        preBufferBytes = 0
                        priming = true
                        track.play()
                    }

                    val pcm = if (decoded.codec == WifiAudioCodec.AAC) {
                        decodeAacFrame(
                            aacData = decoded.pcmBytes,
                            sampleRateHz = decoded.sampleRateHz,
                            channels = decoded.channels
                        ) ?: continue
                    } else {
                        decoded.pcmBytes
                    }
                    WifiAudioPacketCodec.applyGainPcm16(pcm, pcm.size, liveGainPct, liveMuted)
                    val level = if (liveMuted) 0f else WifiAudioPacketCodec.computeRmsLevel(pcm, pcm.size)
                    smoothedLevel = maxOf(level, smoothedLevel * 0.72f)

                    val bytesPerMs = ((decoded.sampleRateHz * decoded.channels * 2) / 1000).coerceAtLeast(16)
                    val targetPreBufferBytes = (bytesPerMs * currentDelayMs).coerceAtLeast(pcm.size)
                    if (currentDelayMs <= 10) {
                        while (preBuffer.isNotEmpty()) {
                            val queued = preBuffer.removeFirst()
                            track.write(queued, 0, queued.size)
                        }
                        preBufferBytes = 0
                        priming = false
                        track.write(pcm, 0, pcm.size)
                    } else {
                        preBuffer.addLast(pcm)
                        preBufferBytes += pcm.size
                        // Cap runaway backlog to ~2x target delay + 4 frames
                        val maxBacklog = targetPreBufferBytes * 2 + pcm.size * 4
                        while (preBufferBytes > maxBacklog && preBuffer.isNotEmpty()) {
                            val stale = preBuffer.removeFirst()
                            preBufferBytes -= stale.size
                            dropped++
                        }
                        if (priming && preBufferBytes >= targetPreBufferBytes) {
                            priming = false
                        }
                        if (!priming && preBuffer.isNotEmpty()) {
                            val next = preBuffer.removeFirst()
                            preBufferBytes = (preBufferBytes - next.size).coerceAtLeast(0)
                            track.write(next, 0, next.size)
                        }
                    }

                    rxPackets++
                    bytesInWindow += datagram.length
                    val now = System.currentTimeMillis()
                    if (now - windowStartMs >= 350L) {
                        val elapsedMs = (now - windowStartMs).coerceAtLeast(1L)
                        val kbps = ((bytesInWindow * 8.0) / elapsedMs).roundToInt()
                        bytesInWindow = 0L
                        windowStartMs = now
                        val peerIp = datagram.address?.hostAddress.orEmpty()
                        val estLatency = currentDelayMs + (if (decoded.isLowLatency) 4 else 10)
                        _state.update {
                            it.copy(
                                sampleRateHz = decoded.sampleRateHz,
                                stereo = decoded.channels >= 2,
                                delayMs = currentDelayMs,
                                codec = decoded.codec,
                                levelFraction = smoothedLevel,
                                packetsReceived = rxPackets,
                                packetsDropped = dropped,
                                kbps = kbps,
                                remotePeerIp = peerIp,
                                latencyEstimateMs = estLatency,
                                statusDetail = "Receiving from ${peerIp.ifBlank { "peer" }} · ${decoded.codec.label} · ${decoded.sampleRateHz / 1000} kHz · ${currentDelayMs} ms buf"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.update {
                        it.copy(
                            isActive = false,
                            isStarting = false,
                            levelFraction = 0f,
                            kbps = 0,
                            statusDetail = "Stopped",
                            error = e.message ?: "Unable to listen on UDP :$bindPort"
                        )
                    }
                }
            } finally {
                releaseHardware()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicSender(config: WifiAudioConfig) {
        stop()
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = "Microphone permission is required to send audio"
                )
            }
            return
        }
        val (host, port) = NetworkEndpointUtils.parseHostPort(config.targetHost, config.port.coerceIn(1024, 65535))
        if (host.isBlank()) {
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = "Enter the receiving Android device IP address"
                )
            }
            return
        }

        val sampleRate = config.sampleRateHz.coerceIn(16_000, 48_000)
        val channelMask = if (config.stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(WifiAudioPacketCodec.frameBytesFor5Ms(sampleRate, config.stereo) * 2)
        val recorder = runCatching {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setBufferSizeInBytes(if (config.lowLatency) minBuf else minBuf * 2)
                .build()
        }.getOrElse { err ->
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = err.message ?: "Unable to open microphone"
                )
            }
            return
        }

        launchSenderLoop(
            recorder = recorder,
            config = config.copy(source = WifiAudioSource.MICROPHONE, targetHost = host, port = port, sampleRateHz = sampleRate),
            projection = null
        )
    }

    @SuppressLint("MissingPermission")
    fun startSystemAudioSender(projection: MediaProjection, config: WifiAudioConfig) {
        stop()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            runCatching { projection.stop() }
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = "System audio capture requires Android 10+; switch source to Microphone"
                )
            }
            return
        }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            runCatching { projection.stop() }
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = "Audio capture permission is required to stream system audio"
                )
            }
            return
        }
        val (host, port) = NetworkEndpointUtils.parseHostPort(config.targetHost, config.port.coerceIn(1024, 65535))
        if (host.isBlank()) {
            runCatching { projection.stop() }
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = "Enter the receiving Android device IP address"
                )
            }
            return
        }

        val sampleRate = config.sampleRateHz.coerceIn(16_000, 48_000)
        val channelMask = if (config.stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(WifiAudioPacketCodec.frameBytesFor5Ms(sampleRate, config.stereo) * 2)

        val captureCfg = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val recorder = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setBufferSizeInBytes(if (config.lowLatency) minBuf else minBuf * 2)
                .setAudioPlaybackCaptureConfig(captureCfg)
                .build()
        }.getOrElse { err ->
            runCatching { projection.stop() }
            _state.update {
                it.copy(
                    isActive = false,
                    isStarting = false,
                    error = err.message ?: "Unable to capture system audio"
                )
            }
            return
        }

        val cb = object : MediaProjection.Callback() {
            override fun onStop() {
                stop()
            }
        }
        projectionCallback = cb
        projection.registerCallback(cb, Handler(Looper.getMainLooper()))
        activeProjection = projection

        launchSenderLoop(
            recorder = recorder,
            config = config.copy(source = WifiAudioSource.SYSTEM_AUDIO, targetHost = host, port = port, sampleRateHz = sampleRate),
            projection = projection
        )
    }

    private fun launchSenderLoop(
        recorder: AudioRecord,
        config: WifiAudioConfig,
        projection: MediaProjection?
    ) {
        activeRecord = recorder
        activeProjection = projection
        liveGainPct = config.gainPct.coerceIn(0, 200)
        liveMuted = config.muted
        liveDelayMs = WifiAudioPacketCodec.clampDelayMs(config.delayMs)
        seqGen.set(0)
        val localIp = WifiAudioPacketCodec.resolveLocalLanIp()

        _state.value = WifiAudioState(
            isActive = false,
            isStarting = true,
            role = WifiAudioRole.SEND,
            source = config.source,
            targetHost = config.targetHost,
            port = config.port,
            localIp = localIp,
            sampleRateHz = config.sampleRateHz,
            stereo = config.stereo,
            gainPct = liveGainPct,
            isMuted = liveMuted,
            lowLatency = config.lowLatency,
            delayMs = liveDelayMs,
            latencyEstimateMs = liveDelayMs,
            statusDetail = "Connecting to ${config.targetHost}:${config.port}…",
            error = null
        )

        currentJob = scope.launch {
            var txPackets = 0L
            var txDropped = 0L
            var bytesInWindow = 0L
            var windowStartMs = System.currentTimeMillis()
            var smoothedLevel = 0f

            try {
                val targetAddr = InetAddress.getByName(config.targetHost)
                val targetEndpoint = InetSocketAddress(targetAddr, config.port)
                val sock = DatagramSocket()
                activeSocket = sock

                recorder.startRecording()
                val sourceLabel = if (config.source == WifiAudioSource.SYSTEM_AUDIO) "System Audio" else "Microphone"
                _state.update {
                    it.copy(
                        isActive = true,
                        isStarting = false,
                        statusDetail = "Streaming $sourceLabel → ${config.targetHost}:${config.port}"
                    )
                }

                val useAacRequested = config.codec == WifiAudioCodec.AAC
                val aacEncoder = if (useAacRequested) {
                    createAacEncoder(config.sampleRateHz, if (config.stereo) 2 else 1)
                } else null
                val effectiveCodec = if (aacEncoder != null) WifiAudioCodec.AAC else WifiAudioCodec.PCM
                if (useAacRequested && aacEncoder == null) {
                    _state.update { it.copy(codec = WifiAudioCodec.PCM, statusDetail = "AAC unavailable — streaming PCM") }
                } else {
                    _state.update { it.copy(codec = effectiveCodec) }
                }
                val chunkBytes = WifiAudioPacketCodec.frameBytesFor5Ms(config.sampleRateHz, config.stereo)
                val pcmBuf = ByteArray(chunkBytes)
                val outInfo = MediaCodec.BufferInfo()

                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = recorder.read(pcmBuf, 0, pcmBuf.size)
                    if (read <= 0) continue
                    val alignedRead = read - (read % 2)
                    if (alignedRead <= 0) continue

                    WifiAudioPacketCodec.applyGainPcm16(pcmBuf, alignedRead, liveGainPct, liveMuted)
                    val level = if (liveMuted) 0f else WifiAudioPacketCodec.computeRmsLevel(pcmBuf, alignedRead)
                    smoothedLevel = maxOf(level, smoothedLevel * 0.72f)

                    if (aacEncoder != null) {
                        val frames = encodeAacFrames(aacEncoder, outInfo, pcmBuf, alignedRead)
                        for (encodedAac in frames) {
                            if (encodedAac.size > 1400) continue
                            val frame = WifiAudioPacketCodec.encode(
                                sequence = seqGen.getAndIncrement(),
                                sampleRateHz = config.sampleRateHz,
                                stereo = config.stereo,
                                isSystemAudio = config.source == WifiAudioSource.SYSTEM_AUDIO,
                                lowLatency = config.lowLatency,
                                pcmData = encodedAac,
                                pcmOffset = 0,
                                pcmLength = encodedAac.size,
                                codec = WifiAudioCodec.AAC
                            )
                            runCatching {
                                sock.send(DatagramPacket(frame, frame.size, targetEndpoint))
                            }.onSuccess {
                                txPackets++
                                bytesInWindow += frame.size
                            }.onFailure {
                                txDropped++
                            }
                        }
                    } else {
                        val frame = WifiAudioPacketCodec.encode(
                            sequence = seqGen.getAndIncrement(),
                            sampleRateHz = config.sampleRateHz,
                            stereo = config.stereo,
                            isSystemAudio = config.source == WifiAudioSource.SYSTEM_AUDIO,
                            lowLatency = config.lowLatency,
                            pcmData = pcmBuf,
                            pcmOffset = 0,
                            pcmLength = alignedRead,
                            codec = WifiAudioCodec.PCM
                        )
                        runCatching {
                            sock.send(DatagramPacket(frame, frame.size, targetEndpoint))
                        }.onSuccess {
                            txPackets++
                            bytesInWindow += frame.size
                        }.onFailure {
                            txDropped++
                        }
                    }

                    val now = System.currentTimeMillis()
                    if (now - windowStartMs >= 350L) {
                        val elapsedMs = (now - windowStartMs).coerceAtLeast(1L)
                        val kbps = ((bytesInWindow * 8.0) / elapsedMs).roundToInt()
                        bytesInWindow = 0L
                        windowStartMs = now
                        _state.update {
                            it.copy(
                                levelFraction = smoothedLevel,
                                packetsSent = txPackets,
                                packetsDropped = txDropped,
                                kbps = kbps
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.update {
                        it.copy(
                            isActive = false,
                            isStarting = false,
                            levelFraction = 0f,
                            kbps = 0,
                            statusDetail = "Stopped",
                            error = e.message ?: "Wi-Fi audio stream failed"
                        )
                    }
                }
            } finally {
                releaseHardware()
            }
        }
    }

    fun stop() {
        currentJob?.cancel()
        currentJob = null
        releaseHardware()
        _state.update {
            it.copy(
                isActive = false,
                isStarting = false,
                levelFraction = 0f,
                kbps = 0,
                statusDetail = "Standby"
            )
        }
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun releaseHardware() {
        runCatching { activeSocket?.close() }
        activeSocket = null

        runCatching {
            activeRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) rec.stop()
                rec.release()
            }
        }
        activeRecord = null

        runCatching {
            activeTrack?.let { trk ->
                if (trk.playState == AudioTrack.PLAYSTATE_PLAYING) trk.stop()
                trk.release()
            }
        }
        activeTrack = null

        val proj = activeProjection
        val cb = projectionCallback
        activeProjection = null
        projectionCallback = null
        if (proj != null) {
            if (cb != null) runCatching { proj.unregisterCallback(cb) }
            runCatching { proj.stop() }
        }
        releaseAacCodecs()
    }

    @Volatile private var activeAacEncoder: MediaCodec? = null
    @Volatile private var activeAacDecoder: MediaCodec? = null
    @Volatile private var aacDecoderRate: Int = 0
    @Volatile private var aacDecoderChannels: Int = 0

    private fun releaseAacCodecs() {
        runCatching {
            activeAacEncoder?.stop()
            activeAacEncoder?.release()
        }
        activeAacEncoder = null
        runCatching {
            activeAacDecoder?.stop()
            activeAacDecoder?.release()
        }
        activeAacDecoder = null
        aacDecoderRate = 0
        aacDecoderChannels = 0
    }

    private fun createAacEncoder(sampleRateHz: Int, channels: Int): MediaCodec? = runCatching {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRateHz, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (channels >= 2) 96_000 else 64_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192)
        }
        MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
            activeAacEncoder = this
        }
    }.getOrNull()

    private fun encodeAacFrames(
        encoder: MediaCodec,
        outInfo: MediaCodec.BufferInfo,
        pcmData: ByteArray,
        pcmLength: Int
    ): List<ByteArray> = runCatching {
        val inIdx = encoder.dequeueInputBuffer(4_000L)
        if (inIdx >= 0) {
            val inBuf = encoder.getInputBuffer(inIdx)
            inBuf?.clear()
            inBuf?.put(pcmData, 0, pcmLength)
            encoder.queueInputBuffer(inIdx, 0, pcmLength, System.nanoTime() / 1_000L, 0)
        }
        val frames = mutableListOf<ByteArray>()
        while (true) {
            val outIdx = encoder.dequeueOutputBuffer(outInfo, 0L)
            if (outIdx < 0) break
            val outBuf = encoder.getOutputBuffer(outIdx)
            if (outBuf != null && outInfo.size > 0 && (outInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                val frame = ByteArray(outInfo.size)
                outBuf.position(outInfo.offset)
                outBuf.limit(outInfo.offset + outInfo.size)
                outBuf.get(frame)
                frames.add(frame)
            }
            encoder.releaseOutputBuffer(outIdx, false)
        }
        frames
    }.getOrDefault(emptyList())

    private fun decodeAacFrame(aacData: ByteArray, sampleRateHz: Int, channels: Int): ByteArray? = runCatching {
        var dec = activeAacDecoder
        if (dec == null || aacDecoderRate != sampleRateHz || aacDecoderChannels != channels) {
            runCatching {
                dec?.stop()
                dec?.release()
            }
            val asc = buildAacAudioSpecificConfig(sampleRateHz, channels)
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRateHz, channels).apply {
                setInteger(MediaFormat.KEY_IS_ADTS, 0)
                setByteBuffer("csd-0", ByteBuffer.wrap(asc))
            }
            dec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(format, null, null, 0)
                start()
            }
            activeAacDecoder = dec
            aacDecoderRate = sampleRateHz
            aacDecoderChannels = channels
        }
        val inIdx = dec.dequeueInputBuffer(4_000L)
        if (inIdx >= 0) {
            val inBuf = dec.getInputBuffer(inIdx)
            inBuf?.clear()
            inBuf?.put(aacData)
            dec.queueInputBuffer(inIdx, 0, aacData.size, System.nanoTime() / 1_000L, 0)
        }
        val info = MediaCodec.BufferInfo()
        val outIdx = dec.dequeueOutputBuffer(info, 4_000L)
        if (outIdx >= 0) {
            val outBuf = dec.getOutputBuffer(outIdx)
            val pcm = if (outBuf != null && info.size > 0) {
                ByteArray(info.size).also { dst ->
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    outBuf.get(dst)
                }
            } else null
            dec.releaseOutputBuffer(outIdx, false)
            pcm
        } else null
    }.getOrNull()

    private fun buildAacAudioSpecificConfig(sampleRateHz: Int, channels: Int): ByteArray {
        val srIdx = when (sampleRateHz) {
            96_000 -> 0; 88_200 -> 1; 64_000 -> 2; 48_000 -> 3; 44_100 -> 4
            32_000 -> 5; 24_000 -> 6; 22_050 -> 7; 16_000 -> 8; else -> 3
        }
        // AAC-LC object type = 2
        val b0 = ((2 shl 3) or (srIdx shr 1)).toByte()
        val b1 = (((srIdx and 1) shl 7) or (channels.coerceIn(1, 2) shl 3)).toByte()
        return byteArrayOf(b0, b1)
    }

    private fun createAudioTrack(
        sampleRateHz: Int,
        stereo: Boolean,
        lowLatency: Boolean,
        delayMs: Int = WifiAudioPacketCodec.DEFAULT_DELAY_MS
    ): AudioTrack {
        val outMask = if (stereo) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val channels = if (stereo) 2 else 1
        val minBuf = AudioTrack.getMinBufferSize(sampleRateHz, outMask, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(WifiAudioPacketCodec.frameBytesFor5Ms(sampleRateHz, stereo) * 4)
        val targetBuf = ((sampleRateHz.toLong() * channels * 2L * WifiAudioPacketCodec.clampDelayMs(delayMs)) / 1000L).toInt()
        val chosenBuf = maxOf(if (lowLatency) minBuf else minBuf * 2, targetBuf)
        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRateHz)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(outMask)
                    .build()
            )
            .setBufferSizeInBytes(chosenBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && lowLatency && delayMs <= 40) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return builder.build()
    }
}
