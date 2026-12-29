package com.example.core.scrcpy

import android.view.MotionEvent
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ScrcpyVideoHandshake(
    val deviceName: String,
    val codecId: Int,
    val width: Int,
    val height: Int,
    val isV5Protocol: Boolean = false
)

data class ScreenRecordCandidate(
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val label: String,
    val command: String
)

/**
 * Stateless protocol codec and CLI argument builders for scrcpy 5.2 (with 3.x backward compatibility)
 * and ADB `screenrecord` fallback streams.
 */
object ScrcpyProtocolCodec {

    const val CODEC_ID_H264 = 0x68323634 // "h264"
    const val CODEC_ID_H265 = 0x68323635 // "h265"
    const val CODEC_ID_AV1 = 0x00617631  // "\0av1"
    const val CODEC_ID_VP8 = 0x00767038  // "\0vp8"
    const val CODEC_ID_VP9 = 0x00767039  // "\0vp9"

    const val SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT: Byte = 2
    const val SC_CONTROL_MSG_TYPE_START_APP: Byte = 16
    const val POINTER_ID_MOUSE: Long = -1L
    const val POINTER_ID_GENERIC_FINGER: Long = -2L

    /**
     * Reads the initial scrcpy video socket handshake, auto-detecting both:
     * - scrcpy 5.x (`[1B dummy] + 64B deviceName + 4B codecId + 12B sessionMeta(flags, w, h)`)
     * - legacy scrcpy 2.x/3.x (`[1B dummy] + 64B deviceName + 12B codecMeta(codecId, w, h)`)
     */
    fun readScrcpyVideoHandshake(
        input: InputStream,
        fallbackWidth: Int,
        fallbackHeight: Int
    ): ScrcpyVideoHandshake {
        fun readBytes(size: Int): ByteArray {
            val out = ByteArray(size)
            var pos = 0
            while (pos < size) {
                val r = input.read(out, pos, size - pos)
                if (r < 0) throw EOFException("Stream ended")
                pos += r
            }
            return out
        }

        val first12 = readBytes(12)
        val firstBb = ByteBuffer.wrap(first12).order(ByteOrder.BIG_ENDIAN)
        val maybeCodecId = firstBb.int
        val maybeWord1 = firstBb.int
        val maybeWord2 = firstBb.int

        if (isKnownVideoCodecId(maybeCodecId) && isV5SessionFlags(maybeWord1) && maybeWord2 in 128..7680) {
            val h = ByteBuffer.wrap(readBytes(4)).order(ByteOrder.BIG_ENDIAN).int
                .takeIf { it in 128..7680 } ?: fallbackHeight
            return ScrcpyVideoHandshake("", maybeCodecId, maybeWord2, h, isV5Protocol = true)
        }

        if (isKnownVideoCodecId(maybeCodecId) && maybeWord1 in 128..7680 && maybeWord2 in 128..7680) {
            return ScrcpyVideoHandshake("", maybeCodecId, maybeWord1, maybeWord2, isV5Protocol = false)
        }

        val nameBytes = ByteArray(64)
        if (first12[0] == 0.toByte()) {
            System.arraycopy(first12, 1, nameBytes, 0, 11)
            val rest = readBytes(64 - 11)
            System.arraycopy(rest, 0, nameBytes, 11, rest.size)
        } else {
            System.arraycopy(first12, 0, nameBytes, 0, 12)
            val rest = readBytes(64 - 12)
            System.arraycopy(rest, 0, nameBytes, 12, rest.size)
        }

        val deviceName = String(nameBytes, Charsets.UTF_8).substringBefore('\u0000').trim()
        val codecId = ByteBuffer.wrap(readBytes(4)).order(ByteOrder.BIG_ENDIAN).int
        if (codecId == 0 || codecId == 1) {
            throw IOException("scrcpy video stream disabled/errored by target (code=$codecId)")
        }

        val nextWord = ByteBuffer.wrap(readBytes(4)).order(ByteOrder.BIG_ENDIAN).int
        return if (isV5SessionFlags(nextWord)) {
            val dimsBb = ByteBuffer.wrap(readBytes(8)).order(ByteOrder.BIG_ENDIAN)
            val w = dimsBb.int.takeIf { it in 128..7680 } ?: fallbackWidth
            val h = dimsBb.int.takeIf { it in 128..7680 } ?: fallbackHeight
            ScrcpyVideoHandshake(deviceName, codecId, w, h, isV5Protocol = true)
        } else {
            val w = nextWord.takeIf { it in 128..7680 } ?: fallbackWidth
            val h = ByteBuffer.wrap(readBytes(4)).order(ByteOrder.BIG_ENDIAN).int
                .takeIf { it in 128..7680 } ?: fallbackHeight
            ScrcpyVideoHandshake(deviceName, codecId, w, h, isV5Protocol = false)
        }
    }

    private fun isKnownVideoCodecId(codecId: Int): Boolean =
        codecId == CODEC_ID_H264 ||
            codecId == CODEC_ID_H265 ||
            codecId == CODEC_ID_AV1 ||
            codecId == CODEC_ID_VP8 ||
            codecId == CODEC_ID_VP9

    private fun isV5SessionFlags(word: Int): Boolean =
        (word and Int.MIN_VALUE) != 0 && (word and 0x7FFF_FFFE) == 0

    fun isServerVersionAtLeast(version: String, minMajor: Int, minMinor: Int): Boolean {
        val parts = version.trim().split('.')
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return false
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return major > minMajor || (major == minMajor && minor >= minMinor)
    }

    fun buildManagedServerArgs(
        config: StreamConfig,
        controlOnly: Boolean,
        serverVersion: String,
        enableAudio: Boolean
    ): List<String> {
        val resolvedVersion = serverVersion.trim().ifBlank { ScrcpySessionClient.SCRCPY_SERVER_VERSION }
        val isV5OrNewer = isServerVersionAtLeast(resolvedVersion, 5, 0)
        val maxSize = maxOf(config.width, config.height).coerceIn(480, 3840)
        val effectiveMbps = if (config.bitrateMbps <= 0f) 8f else config.bitrateMbps.coerceIn(1f, 60f)
        val bitRateBps = (effectiveMbps * 1_000_000f).toInt()
        val codecArg = when (config.videoCodec) {
            VideoCodecType.HEVC -> "h265"
            VideoCodecType.AV1 -> "av1"
            else -> "h264"
        }
        val isAudioOnly = !controlOnly && config.mode == RemoteMode.MIC_AUDIO
        val enableVideo = !controlOnly && !isAudioOnly
        return buildList {
            add(resolvedVersion)
            add("log_level=info")
            add("tunnel_forward=true")
            add("send_dummy_byte=${!controlOnly}")
            add("send_device_meta=${!controlOnly}")
            if (isV5OrNewer) {
                add("send_stream_meta=${!controlOnly}")
            } else {
                add("send_codec_meta=${!controlOnly}")
            }
            add("send_frame_meta=${!controlOnly}")
            add("control=${!isAudioOnly}")
            add("video=$enableVideo")
            add("audio=$enableAudio")
            if (config.showTouches) {
                add("show_touches=true")
            }
            if (enableVideo) {
                add("max_size=$maxSize")
                if (config.maxFps > 0) {
                    add("max_fps=${config.maxFps.coerceIn(15, 144)}")
                }
                add("video_bit_rate=$bitRateBps")
                add("video_codec=$codecArg")
                if (config.captureOrientationLock && config.mode != RemoteMode.REMOTE_CAM) {
                    add("capture_orientation=@0")
                }
                when (config.mode) {
                    RemoteMode.REMOTE_CAM -> {
                        add("video_source=camera")
                        add("camera_facing=${config.cameraFacing.id}")
                        add("camera_size=${config.width}x${config.height}")
                        add("camera_fps=${config.maxFps.coerceIn(15, 60)}")
                    }
                    RemoteMode.VIRTUAL_DISPLAY -> {
                        val displaySpec = if (config.dpi > 0) {
                            "${config.width}x${config.height}/${config.dpi.coerceIn(120, 480)}"
                        } else {
                            "${config.width}x${config.height}"
                        }
                        add("new_display=$displaySpec")
                        add("vd_destroy_content=true")
                        add("display_ime_policy=local")
                        if (isServerVersionAtLeast(resolvedVersion, 5, 1)) {
                            add("vd_name=DockLink")
                        }
                        if (config.vdSingleAppMode) {
                            if (isServerVersionAtLeast(resolvedVersion, 3, 0)) {
                                add("vd_system_decorations=false")
                            }
                        } else if (config.vdDesktopMode && isServerVersionAtLeast(resolvedVersion, 5, 2)) {
                            add("vd_desktop_mode=true")
                        }
                    }
                    RemoteMode.GAME_MODE -> {
                        add("stay_awake=true")
                        add("power_off_on_close=false")
                        if (config.vdDesktopMode && isServerVersionAtLeast(resolvedVersion, 5, 2)) {
                            add("vd_desktop_mode=true")
                        }
                    }
                    else -> {
                        if (config.stayAwake) add("stay_awake=true")
                    }
                }
            }
            if (enableAudio) {
                add("audio_codec=raw")
                add("audio_source=${config.audioSource.scrcpyArg}")
                if (config.audioDup) {
                    add("audio_dup=true")
                }
                add(
                    "audio_buffer=${
                        config.audioBufferMs.coerceIn(
                            StreamConfig.MIN_AUDIO_BUFFER_MS,
                            StreamConfig.MAX_AUDIO_BUFFER_MS
                        )
                    }"
                )
            }
            add("cleanup=true")
        }
    }

    fun parseScreenSizePx(wmSizeOutput: String): Pair<Int, Int>? {
        val match = Regex("(?:Override|Physical) size:\\s*(\\d{3,4})x(\\d{3,4})")
            .findAll(wmSizeOutput)
            .lastOrNull() ?: return null
        val w = match.groupValues[1].toIntOrNull() ?: return null
        val h = match.groupValues[2].toIntOrNull() ?: return null
        return if (w in 240..7680 && h in 240..7680) w to h else null
    }

    fun findAnnexBStartCode(bytes: ByteArray, fromIndex: Int): Int {
        var i = fromIndex.coerceAtLeast(0)
        val limit = bytes.size - 3
        while (i <= limit) {
            if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) {
                if (bytes[i + 2] == 1.toByte()) return i
                if (i + 3 < bytes.size && bytes[i + 2] == 0.toByte() && bytes[i + 3] == 1.toByte()) return i
            }
            i++
        }
        return -1
    }

    fun buildAdbScreenRecordCandidates(
        requestedWidth: Int,
        requestedHeight: Int,
        requestedBitrateMbps: Float,
        physicalSize: Pair<Int, Int>?,
        displayId: Int? = null
    ): List<ScreenRecordCandidate> {
        val isTargetLandscape = physicalSize?.let { it.first >= it.second }
            ?: (requestedWidth >= requestedHeight)
        fun align16(v: Int): Int = ((v.coerceIn(480, 1920)) / 16) * 16
        var reqW = align16(requestedWidth)
        var reqH = align16(requestedHeight)
        if (isTargetLandscape && reqW < reqH) {
            val tmp = reqW; reqW = reqH; reqH = tmp
        } else if (!isTargetLandscape && reqW > reqH) {
            val tmp = reqW; reqW = reqH; reqH = tmp
        }
        val effectiveMbps = if (requestedBitrateMbps <= 0f) {
            if (maxOf(reqW, reqH) <= 1280) 4f else 6f
        } else {
            requestedBitrateMbps.coerceIn(1f, 32f)
        }
        val reqBps = (effectiveMbps * 1_000_000f).toInt()
        val dispFlag = displayId?.let { "--display-id=$it " }.orEmpty()

        val out = mutableListOf<ScreenRecordCandidate>()
        out += ScreenRecordCandidate(
            width = reqW,
            height = reqH,
            bitrateBps = reqBps,
            label = "${reqW}x${reqH} · ${(reqBps / 1_000_000f)} Mbps",
            command = "screenrecord ${dispFlag}--output-format=h264 --bit-rate=$reqBps --size=${reqW}x${reqH} -"
        )
        val hdW = if (isTargetLandscape) 1280 else 720
        val hdH = if (isTargetLandscape) 720 else 1280
        if (hdW != reqW || hdH != reqH) {
            out += ScreenRecordCandidate(
                width = hdW,
                height = hdH,
                bitrateBps = 4_000_000,
                label = "${hdW}x${hdH} · 4 Mbps",
                command = "screenrecord --output-format=h264 --bit-rate=4000000 --size=${hdW}x${hdH} -"
            )
        }
        val sdW = if (isTargetLandscape) 848 else 480
        val sdH = if (isTargetLandscape) 480 else 848
        out += ScreenRecordCandidate(
            width = sdW,
            height = sdH,
            bitrateBps = 2_500_000,
            label = "${sdW}x${sdH} · 2.5 Mbps",
            command = "screenrecord --output-format=h264 --bit-rate=2500000 --size=${sdW}x${sdH} -"
        )
        val natW = physicalSize?.first?.let { align16(it) } ?: hdW
        val natH = physicalSize?.second?.let { align16(it) } ?: hdH
        out += ScreenRecordCandidate(
            width = natW,
            height = natH,
            bitrateBps = 3_000_000,
            label = "Native default",
            command = "screenrecord --output-format=h264 -"
        )
        return out
    }

    fun buildScrcpyTouchPacket(
        action: Int,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        pointerId: Long = POINTER_ID_GENERIC_FINGER,
        actionButton: Int = 0,
        buttons: Int = 0
    ): ByteArray {
        val bb = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
        bb.put(SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT)
        bb.put(action.toByte())
        bb.putLong(pointerId)
        bb.putInt(x.coerceAtLeast(0))
        bb.putInt(y.coerceAtLeast(0))
        bb.putShort(w.coerceIn(1, 0xFFFF).toShort())
        bb.putShort(h.coerceIn(1, 0xFFFF).toShort())
        val pressure = if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_HOVER_MOVE) 0 else 0xFFFF
        bb.putShort(pressure.toShort())
        bb.putInt(actionButton)
        bb.putInt(buttons)
        return bb.array()
    }

    /**
     * Builds a scrcpy 3.0+ START_APP control message (`[1B type=16][1B len][UTF-8 packageName]`)
     * to launch an app directly onto the active virtual display.
     */
    fun buildStartAppPacket(packageName: String): ByteArray? {
        val clean = packageName.trim()
        if (clean.isEmpty() || !clean.matches(Regex("^[a-zA-Z0-9._]+$"))) return null
        val nameBytes = clean.toByteArray(Charsets.UTF_8)
        if (nameBytes.size > 255) return null
        val bb = ByteBuffer.allocate(2 + nameBytes.size).order(ByteOrder.BIG_ENDIAN)
        bb.put(SC_CONTROL_MSG_TYPE_START_APP)
        bb.put(nameBytes.size.toByte())
        bb.put(nameBytes)
        return bb.array()
    }
}
