package com.example.core.moonlight

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Build
import android.view.Surface
import com.example.core.model.VideoCodecType
import com.example.core.scrcpy.LowLatencyVideoDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class DecodedRtpAccessUnit(
    val data: ByteArray,
    val isConfig: Boolean,
    val isKeyFrame: Boolean,
    val rtpTimestamp: Long
)

data class MoonlightPipelineMetrics(
    val isRtspNegotiated: Boolean = false,
    val isReceivingVideo: Boolean = false,
    val isReceivingAudio: Boolean = false,
    val decoderName: String = "Standby",
    val fps: Float = 0f,
    val decodeMs: Float = 0f,
    val bitrateMbps: Float = 0f,
    val receivedVideoPackets: Long = 0L,
    val receivedAudioPackets: Long = 0L,
    val decodedFrames: Long = 0L,
    val droppedPackets: Int = 0,
    val statusDetail: String = "Standby"
)

/**
 * Pure-Kotlin RFC 6184 H.264 / Annex-B RTP depacketizer.
 * Handles Single NAL (1..23), STAP-A (24), FU-A (28), and raw Annex-B RTP payloads.
 */
class RtpH264Depacketizer {
    private val fuBuffer = ByteArrayOutputStream(65536)
    private var assemblingFu = false
    private var lastSeq = -1
    private var droppedSeqCount = 0

    fun droppedCount(): Int = droppedSeqCount

    fun reset() {
        fuBuffer.reset()
        assemblingFu = false
        lastSeq = -1
        droppedSeqCount = 0
    }

    /**
     * Parses one raw UDP RTP packet (header + payload) and returns zero or more Annex-B access units.
     */
    fun feedRtpPacket(packet: ByteArray, length: Int): List<DecodedRtpAccessUnit> {
        if (length < 13) return emptyList()
        val vpxcc = packet[0].toInt() and 0xFF
        val version = (vpxcc ushr 6) and 0x03
        if (version != 2) return emptyList()

        val csrcCount = vpxcc and 0x0F
        val hasExtension = (vpxcc and 0x10) != 0
        val hasPadding = (vpxcc and 0x20) != 0

        val seq = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val rtpTs = (
            ((packet[4].toLong() and 0xFFL) shl 24) or
                ((packet[5].toLong() and 0xFFL) shl 16) or
                ((packet[6].toLong() and 0xFFL) shl 8) or
                (packet[7].toLong() and 0xFFL)
            )

        if (lastSeq >= 0) {
            val expected = (lastSeq + 1) and 0xFFFF
            if (seq != expected) {
                val gap = (seq - expected) and 0xFFFF
                if (gap in 1..2000) {
                    droppedSeqCount += gap
                }
                if (assemblingFu) {
                    fuBuffer.reset()
                    assemblingFu = false
                }
            }
        }
        lastSeq = seq

        var offset = 12 + csrcCount * 4
        if (hasExtension) {
            if (offset + 4 > length) return emptyList()
            val extLenWords = ((packet[offset + 2].toInt() and 0xFF) shl 8) or (packet[offset + 3].toInt() and 0xFF)
            offset += 4 + extLenWords * 4
        }
        var payloadEnd = length
        if (hasPadding && length > offset) {
            val padLen = packet[length - 1].toInt() and 0xFF
            if (padLen in 1..(length - offset)) {
                payloadEnd -= padLen
            }
        }
        if (offset >= payloadEnd) return emptyList()

        val payloadLen = payloadEnd - offset

        // Compatibility fast-path: raw Annex-B start code directly in RTP payload
        if (payloadLen >= 4 &&
            packet[offset] == 0.toByte() &&
            packet[offset + 1] == 0.toByte() &&
            ((packet[offset + 2] == 0.toByte() && packet[offset + 3] == 1.toByte()) || packet[offset + 2] == 1.toByte())
        ) {
            val raw = packet.copyOfRange(offset, payloadEnd)
            val nalHdrIdx = if (raw[2] == 1.toByte()) 3 else 4
            val nalType = if (nalHdrIdx < raw.size) (raw[nalHdrIdx].toInt() and 0x1F) else 0
            return listOf(
                DecodedRtpAccessUnit(
                    data = raw,
                    isConfig = nalType == 7 || nalType == 8,
                    isKeyFrame = nalType == 5,
                    rtpTimestamp = rtpTs
                )
            )
        }

        val headerByte = packet[offset].toInt() and 0xFF
        val nalUnitType = headerByte and 0x1F

        return when (nalUnitType) {
            in 1..23 -> {
                val out = ByteArray(4 + payloadLen)
                out[3] = 1
                System.arraycopy(packet, offset, out, 4, payloadLen)
                listOf(
                    DecodedRtpAccessUnit(
                        data = out,
                        isConfig = nalUnitType == 7 || nalUnitType == 8,
                        isKeyFrame = nalUnitType == 5,
                        rtpTimestamp = rtpTs
                    )
                )
            }
            24 -> {
                // STAP-A: multiple NAL units prefixed by 2-byte big-endian length
                val units = mutableListOf<DecodedRtpAccessUnit>()
                var pos = offset + 1
                while (pos + 2 <= payloadEnd) {
                    val naluSize = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
                    pos += 2
                    if (naluSize <= 0 || pos + naluSize > payloadEnd) break
                    val out = ByteArray(4 + naluSize)
                    out[3] = 1
                    System.arraycopy(packet, pos, out, 4, naluSize)
                    val t = packet[pos].toInt() and 0x1F
                    units.add(
                        DecodedRtpAccessUnit(
                            data = out,
                            isConfig = t == 7 || t == 8,
                            isKeyFrame = t == 5,
                            rtpTimestamp = rtpTs
                        )
                    )
                    pos += naluSize
                }
                units
            }
            28 -> {
                // FU-A fragmented NAL unit
                if (payloadLen < 2) return emptyList()
                val fuHeader = packet[offset + 1].toInt() and 0xFF
                val startBit = (fuHeader and 0x80) != 0
                val endBit = (fuHeader and 0x40) != 0
                val origType = fuHeader and 0x1F
                val reconstructedHeader = ((headerByte and 0xE0) or origType).toByte()

                if (startBit) {
                    fuBuffer.reset()
                    fuBuffer.write(ANNEX_B_START)
                    fuBuffer.write(reconstructedHeader.toInt() and 0xFF)
                    fuBuffer.write(packet, offset + 2, payloadLen - 2)
                    assemblingFu = true
                } else if (assemblingFu) {
                    fuBuffer.write(packet, offset + 2, payloadLen - 2)
                } else {
                    return emptyList()
                }

                if (endBit && assemblingFu) {
                    val complete = fuBuffer.toByteArray()
                    fuBuffer.reset()
                    assemblingFu = false
                    listOf(
                        DecodedRtpAccessUnit(
                            data = complete,
                            isConfig = origType == 7 || origType == 8,
                            isKeyFrame = origType == 5,
                            rtpTimestamp = rtpTs
                        )
                    )
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
    }

    companion object {
        private val ANNEX_B_START = byteArrayOf(0x00, 0x00, 0x00, 0x01)
    }
}

/**
 * Pure-Kotlin RFC 6184 H.264 RTP packetizer used by [MoonlightHostServer].
 * Splits Annex-B encoder output into individual NAL units, caches SPS/PPS for instant
 * client join on keyframes, and fragments large NALUs into compliant FU-A packets.
 */
class RtpH264Packetizer(
    private val ssrc: Int,
    private val payloadType: Int = 96,
    private val maxPayloadSize: Int = 1180
) {
    private val seq = AtomicInteger(1)
    @Volatile private var cachedSps: ByteArray? = null
    @Volatile private var cachedPps: ByteArray? = null

    fun packetizeAnnexB(annexB: ByteArray, ptsUs: Long): List<ByteArray> {
        val nalus = splitAnnexBNalus(annexB)
        if (nalus.isEmpty()) return emptyList()

        val rtpTs = ((ptsUs * 90L) / 1000L).toInt()
        val orderedNalus = mutableListOf<ByteArray>()
        for (nalu in nalus) {
            if (nalu.isEmpty()) continue
            val nalType = nalu[0].toInt() and 0x1F
            when (nalType) {
                7 -> cachedSps = nalu
                8 -> cachedPps = nalu
                5 -> {
                    // Prepend cached SPS/PPS before IDR keyframe so newly attached clients decode immediately
                    cachedSps?.let { orderedNalus.add(it) }
                    cachedPps?.let { orderedNalus.add(it) }
                }
            }
            orderedNalus.add(nalu)
        }

        val packets = mutableListOf<ByteArray>()
        orderedNalus.forEachIndexed { idx, nalu ->
            val isLastNalu = idx == orderedNalus.lastIndex
            if (nalu.size <= maxPayloadSize) {
                packets.add(buildRtpPacket(nalu, 0, nalu.size, rtpTs, marker = isLastNalu))
            } else {
                val nalHdr = nalu[0].toInt() and 0xFF
                val fuIndicator = ((nalHdr and 0xE0) or 28).toByte()
                val nalType = nalHdr and 0x1F
                val fragBodyMax = (maxPayloadSize - 2).coerceAtLeast(64)
                var offset = 1
                var first = true
                while (offset < nalu.size) {
                    val chunk = (nalu.size - offset).coerceAtMost(fragBodyMax)
                    val last = (offset + chunk) >= nalu.size
                    val fuHdr = (
                        (if (first) 0x80 else 0) or
                            (if (last) 0x40 else 0) or
                            nalType
                        ).toByte()
                    val payload = ByteArray(2 + chunk)
                    payload[0] = fuIndicator
                    payload[1] = fuHdr
                    System.arraycopy(nalu, offset, payload, 2, chunk)
                    packets.add(buildRtpPacket(payload, 0, payload.size, rtpTs, marker = last && isLastNalu))
                    offset += chunk
                    first = false
                }
            }
        }
        return packets
    }

    private fun buildRtpPacket(
        payload: ByteArray,
        offset: Int,
        length: Int,
        rtpTimestamp: Int,
        marker: Boolean
    ): ByteArray {
        val packet = ByteArray(12 + length)
        val bb = ByteBuffer.wrap(packet)
        bb.put(0x80.toByte())
        bb.put(((if (marker) 0x80 else 0) or (payloadType and 0x7F)).toByte())
        bb.putShort((seq.getAndIncrement() and 0xFFFF).toShort())
        bb.putInt(rtpTimestamp)
        bb.putInt(ssrc)
        System.arraycopy(payload, offset, packet, 12, length)
        return packet
    }

    companion object {
        fun splitAnnexBNalus(data: ByteArray): List<ByteArray> {
            val starts = mutableListOf<Pair<Int, Int>>() // (startCodePos, naluStartPos)
            var i = 0
            while (i <= data.size - 3) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) {
                    if (i + 3 < data.size && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()) {
                        starts.add(i to (i + 4))
                        i += 4
                        continue
                    } else if (data[i + 2] == 1.toByte()) {
                        starts.add(i to (i + 3))
                        i += 3
                        continue
                    }
                }
                i++
            }
            if (starts.isEmpty()) {
                return if (data.isNotEmpty()) listOf(data) else emptyList()
            }
            val result = mutableListOf<ByteArray>()
            for (idx in starts.indices) {
                val naluStart = starts[idx].second
                val naluEnd = if (idx + 1 < starts.size) starts[idx + 1].first else data.size
                if (naluEnd > naluStart) {
                    result.add(data.copyOfRange(naluStart, naluEnd))
                }
            }
            return result
        }
    }
}

/**
 * Combined Sunshine/Apollo `NV_VIDEO_PACKET` (+ Reed-Solomon FEC parity filter) and
 * RFC 6184 H.264 / Annex-B RTP depacketizer supporting H.264, HEVC, and AV1 access units.
 */
class MoonlightVideoDepacketizer(
    @Volatile var codec: VideoCodecType = VideoCodecType.H264
) {
    private val rfcH264 = RtpH264Depacketizer()
    private val frameBuffer = ByteArrayOutputStream(131072)
    private var activeFrameIndex: Long = -1L
    private var assemblingNvFrame = false
    private var droppedFrames = 0

    fun droppedCount(): Int = rfcH264.droppedCount() + droppedFrames

    fun reset() {
        rfcH264.reset()
        frameBuffer.reset()
        activeFrameIndex = -1L
        assemblingNvFrame = false
        droppedFrames = 0
    }

    fun feedRtpPacket(packet: ByteArray, length: Int): List<DecodedRtpAccessUnit> {
        if (length < 13) return emptyList()
        val vpxcc = packet[0].toInt() and 0xFF
        val version = (vpxcc ushr 6) and 0x03
        if (version != 2) return emptyList()

        val pt = packet[1].toInt() and 0x7F
        val csrcCount = vpxcc and 0x0F
        val hasExtension = (vpxcc and 0x10) != 0
        val hasPadding = (vpxcc and 0x20) != 0

        var rtpHeaderEnd = 12 + csrcCount * 4
        if (hasExtension) {
            if (rtpHeaderEnd + 4 > length) return emptyList()
            val extLenWords = ((packet[rtpHeaderEnd + 2].toInt() and 0xFF) shl 8) or
                (packet[rtpHeaderEnd + 3].toInt() and 0xFF)
            rtpHeaderEnd += 4 + extLenWords * 4
        }
        var payloadEnd = length
        if (hasPadding && length > rtpHeaderEnd) {
            val padLen = packet[length - 1].toInt() and 0xFF
            if (padLen in 1..(length - rtpHeaderEnd)) {
                payloadEnd -= padLen
            }
        }
        if (rtpHeaderEnd >= payloadEnd) return emptyList()

        // RFC 6184 H.264 / raw Annex-B (e.g., self-hosted MoonlightHostServer PT 96)
        if (pt != 0) {
            return rfcH264.feedRtpPacket(packet, length)
        }

        // Sunshine / Apollo NV_VIDEO_PACKET framing (16-byte LE header after RTP header)
        if (payloadEnd - rtpHeaderEnd < 16) {
            return rfcH264.feedRtpPacket(packet, length)
        }

        val frameIndex = readLeUInt32(packet, rtpHeaderEnd + 4)
        val flags = readLeUInt32(packet, rtpHeaderEnd + 8).toInt()
        val fecInfo = readLeUInt32(packet, rtpHeaderEnd + 12).toInt()

        // Skip Reed-Solomon FEC parity shards (fecShardIndex >= fecDataShards when FEC is active)
        val fecShardIndex = (fecInfo ushr 12) and 0x3FF
        val fecDataShards = (fecInfo ushr 22) and 0x3FF
        if (fecDataShards > 0 && fecShardIndex >= fecDataShards) {
            return emptyList()
        }

        val containsPicData = (flags and FLAG_CONTAINS_PIC_DATA) != 0
        if (!containsPicData) return emptyList()

        val isSof = (flags and FLAG_SOF) != 0
        val isEof = (flags and FLAG_EOF) != 0
        var dataOffset = rtpHeaderEnd + 16
        val rtpTs = readBeUInt32(packet, 4)

        // Legacy GameStream hosts may prepend an 8-byte NV_FRAME_HEADER before Annex-B start code on SOF
        if (isSof && payloadEnd - dataOffset > 8 &&
            !startsWithAnnexB(packet, dataOffset, payloadEnd) &&
            startsWithAnnexB(packet, dataOffset + 8, payloadEnd)
        ) {
            dataOffset += 8
        }
        val dataLen = payloadEnd - dataOffset
        if (dataLen <= 0) return emptyList()

        if (isSof) {
            if (assemblingNvFrame && frameIndex != activeFrameIndex) {
                droppedFrames++
            }
            frameBuffer.reset()
            activeFrameIndex = frameIndex
            assemblingNvFrame = true
        } else if (!assemblingNvFrame || frameIndex != activeFrameIndex) {
            if (assemblingNvFrame && frameIndex != activeFrameIndex) {
                droppedFrames++
                frameBuffer.reset()
                assemblingNvFrame = false
            }
            // Wait for next SOF unless this single packet is marked EOF for a small frame
            if (!isEof) return emptyList()
            activeFrameIndex = frameIndex
            assemblingNvFrame = true
        }

        frameBuffer.write(packet, dataOffset, dataLen)

        if (!isEof) return emptyList()

        val assembled = frameBuffer.toByteArray()
        frameBuffer.reset()
        assemblingNvFrame = false
        if (assembled.isEmpty()) return emptyList()

        val (isConfig, isKeyFrame) = classifyAccessUnit(assembled, codec)
        return listOf(
            DecodedRtpAccessUnit(
                data = assembled,
                isConfig = isConfig,
                isKeyFrame = isKeyFrame,
                rtpTimestamp = rtpTs
            )
        )
    }

    companion object {
        private const val FLAG_CONTAINS_PIC_DATA = 0x01
        private const val FLAG_EOF = 0x02
        private const val FLAG_SOF = 0x04

        private fun readLeUInt32(buf: ByteArray, off: Int): Long =
            (buf[off].toLong() and 0xFFL) or
                ((buf[off + 1].toLong() and 0xFFL) shl 8) or
                ((buf[off + 2].toLong() and 0xFFL) shl 16) or
                ((buf[off + 3].toLong() and 0xFFL) shl 24)

        private fun readBeUInt32(buf: ByteArray, off: Int): Long =
            ((buf[off].toLong() and 0xFFL) shl 24) or
                ((buf[off + 1].toLong() and 0xFFL) shl 16) or
                ((buf[off + 2].toLong() and 0xFFL) shl 8) or
                (buf[off + 3].toLong() and 0xFFL)

        private fun startsWithAnnexB(buf: ByteArray, off: Int, end: Int): Boolean {
            if (off + 3 >= end) return false
            if (buf[off] != 0.toByte() || buf[off + 1] != 0.toByte()) return false
            return buf[off + 2] == 1.toByte() ||
                (off + 4 <= end && buf[off + 2] == 0.toByte() && buf[off + 3] == 1.toByte())
        }

        internal fun classifyAccessUnit(data: ByteArray, codec: VideoCodecType): Pair<Boolean, Boolean> {
            if (codec == VideoCodecType.AV1) {
                var pos = 0
                var hasSeq = false
                var hasKey = false
                while (pos < data.size) {
                    val hdr = data[pos].toInt() and 0xFF
                    val obuType = (hdr ushr 3) and 0x0F
                    if (obuType == 1) hasSeq = true
                    if (obuType == 6 || obuType == 3) hasKey = true
                    val hasExtension = (hdr and 0x04) != 0
                    val hasSizeField = (hdr and 0x02) != 0
                    pos += if (hasExtension) 2 else 1
                    if (!hasSizeField || pos >= data.size) break
                    var obuSize = 0L
                    var shift = 0
                    while (pos < data.size && shift < 56) {
                        val b = data[pos++].toInt() and 0xFF
                        obuSize = obuSize or ((b and 0x7F).toLong() shl shift)
                        if ((b and 0x80) == 0) break
                        shift += 7
                    }
                    if (obuSize <= 0 || obuSize > data.size - pos) break
                    pos += obuSize.toInt()
                }
                return hasSeq to hasKey
            }

            val nalus = RtpH264Packetizer.splitAnnexBNalus(data)
            var isConfigOnly = false
            var hasSlice = false
            var hasKey = false
            for (nalu in nalus) {
                if (nalu.isEmpty()) continue
                if (codec == VideoCodecType.HEVC) {
                    val t = (nalu[0].toInt() ushr 1) and 0x3F
                    when (t) {
                        32, 33, 34 -> isConfigOnly = true
                        19, 20, 21 -> {
                            hasKey = true
                            hasSlice = true
                        }
                        in 0..9 -> hasSlice = true
                    }
                } else {
                    val t = nalu[0].toInt() and 0x1F
                    when (t) {
                        7, 8 -> isConfigOnly = true
                        5 -> {
                            hasKey = true
                            hasSlice = true
                        }
                        1, 2, 3, 4 -> hasSlice = true
                    }
                }
            }
            return (isConfigOnly && !hasSlice) to hasKey
        }
    }
}

/**
 * Sunshine/GameStream audio encryption/decryption helpers (AES-128-CBC with per-sequence IV).
 */
object MoonlightAudioCrypto {
    fun buildAudioIv(rikeyId: Int, rtpSeq: Int): ByteArray {
        val iv = ByteArray(16)
        val combined = rikeyId + rtpSeq
        iv[0] = ((combined ushr 24) and 0xFF).toByte()
        iv[1] = ((combined ushr 16) and 0xFF).toByte()
        iv[2] = ((combined ushr 8) and 0xFF).toByte()
        iv[3] = (combined and 0xFF).toByte()
        return iv
    }

    fun encryptSunshineAudioPayload(
        plain: ByteArray,
        rikey: ByteArray,
        rikeyId: Int,
        rtpSeq: Int
    ): ByteArray {
        if (rikey.size != 16) return plain
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(rikey, "AES"), IvParameterSpec(buildAudioIv(rikeyId, rtpSeq)))
        return cipher.doFinal(plain)
    }

    fun decryptSunshineAudioPayload(
        data: ByteArray,
        offset: Int,
        length: Int,
        rikey: ByteArray?,
        rikeyId: Int,
        rtpSeq: Int
    ): ByteArray {
        if (length <= 0) return ByteArray(0)
        val slice = data.copyOfRange(offset, offset + length)
        if (rikey == null || rikey.size != 16 || length % 16 != 0) {
            return slice
        }
        return runCatching {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(rikey, "AES"), IvParameterSpec(buildAudioIv(rikeyId, rtpSeq)))
            cipher.doFinal(slice)
        }.getOrElse { slice }
    }

    fun parseHexKey16(hex: String): ByteArray? {
        val clean = hex.trim().filter { !it.isWhitespace() }
        if (clean.length != 32) return null
        return runCatching {
            ByteArray(16) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }.getOrNull()
    }
}

/**
 * RTSP + RTP/UDP H.264 / HEVC / AV1 hardware decoder & low-latency Opus/PCM audio receiver for
 * Moonlight sessions (supporting both Sunshine/Apollo `NV_VIDEO_PACKET` + encrypted Opus and
 * self-hosted RFC 6184 H.264 + PCM).
 */
class MoonlightMediaReceiver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val decoder = LowLatencyVideoDecoder()
    private val depacketizer = MoonlightVideoDepacketizer()
    private val audioLock = Any()

    @Volatile private var attachedSurface: Surface? = null
    @Volatile private var videoUdpSocket: DatagramSocket? = null
    @Volatile private var audioUdpSocket: DatagramSocket? = null
    @Volatile private var rtspSocket: Socket? = null
    @Volatile private var audioTrack: AudioTrack? = null
    @Volatile private var rtspSessionId: String? = null
    @Volatile private var activeRtspHost: String? = null
    @Volatile private var activeRtspPort: Int = 48010

    private var videoJob: Job? = null
    private var audioJob: Job? = null

    private val videoPacketCount = AtomicLong(0L)
    private val audioPacketCount = AtomicLong(0L)
    @Volatile private var rtspNegotiated = false
    @Volatile private var statusDetail = "Standby"
    @Volatile private var activeCodecName = "Standby"
    @Volatile private var closed = false

    fun attachSurface(surface: Surface?) {
        val valid = surface?.takeIf { it.isValid }
        attachedSurface = valid
        if (!closed && videoJob?.isActive == true) {
            scope.launch {
                decoder.updateSurface(valid)
            }
        }
    }

    fun start(
        host: String,
        rtspPort: Int = 48010,
        width: Int = 1920,
        height: Int = 1080,
        fps: Int = 60,
        bitrateKbps: Int = 15_000,
        codec: VideoCodecType = VideoCodecType.H264,
        lowLatency: Boolean = true,
        receiveAudio: Boolean = true,
        rikeyHex: String = "",
        rikeyId: Int = 0,
        onControlNegotiated: (controlPort: Int, connectData: Int, pingPayloadHex: String?) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {}
    ) {
        if (closed) return
        stop()
        val effectiveCodec = if (codec == VideoCodecType.AUTO) VideoCodecType.H264 else codec
        depacketizer.codec = effectiveCodec
        depacketizer.reset()
        videoPacketCount.set(0L)
        audioPacketCount.set(0L)
        rtspNegotiated = false
        activeRtspHost = host
        activeRtspPort = rtspPort
        statusDetail = "Negotiating RTSP $host:$rtspPort…"
        val rikeyBytes = MoonlightAudioCrypto.parseHexKey16(rikeyHex)

        videoJob = scope.launch {
            try {
                // Bind local UDP receivers first so we advertise the exact client_port to the host in RTSP SETUP
                val vSock = DatagramSocket(0).apply {
                    receiveBufferSize = 1024 * 1024
                    soTimeout = 1_500
                }
                videoUdpSocket = vSock
                val localVideoPort = vSock.localPort

                val aSock = if (receiveAudio) {
                    runCatching {
                        DatagramSocket(0).apply {
                            receiveBufferSize = 256 * 1024
                            soTimeout = 1_500
                        }
                    }.getOrNull()
                } else null
                audioUdpSocket = aSock
                val localAudioPort = aSock?.localPort ?: 0

                val rtspResult = performRtspHandshake(
                    host = host,
                    rtspPort = rtspPort,
                    clientVideoPort = localVideoPort,
                    clientAudioPort = localAudioPort,
                    width = width,
                    height = height,
                    fps = fps,
                    bitrateKbps = bitrateKbps,
                    codec = effectiveCodec,
                    onLog = onLog
                )
                val rtspOk = rtspResult.success
                rtspNegotiated = rtspOk

                // Send UDP NAT-punch / SS_PING packets from our bound sockets so Sunshine opens video/audio RTP delivery
                if (rtspResult.videoServerPort > 0) {
                    sendUdpPingBurst(vSock, host, rtspResult.videoServerPort, rtspResult.videoPingPayload)
                }
                if (aSock != null && rtspResult.audioServerPort > 0) {
                    sendUdpPingBurst(aSock, host, rtspResult.audioServerPort, rtspResult.audioPingPayload)
                }
                onControlNegotiated(
                    rtspResult.controlServerPort.takeIf { it in 1..65535 } ?: EnetUdpInputClient.DEFAULT_CONTROL_PORT,
                    rtspResult.controlConnectData,
                    rtspResult.controlPingPayload
                )

                // Wait briefly for Compose TextureView surface to become available
                val surface = waitForValidSurface(timeoutMs = 2_000L)
                if (surface != null) {
                    val startRes = decoder.start(surface, effectiveCodec, width, height, lowLatency)
                    activeCodecName = startRes.getOrElse { "MediaCodec error: ${it.message}" }
                    onLog("MOONLIGHT: Hardware decoder ready ($activeCodecName) on UDP :$localVideoPort")
                } else {
                    activeCodecName = "Awaiting surface"
                    onLog("MOONLIGHT: RTP receiver bound on UDP :$localVideoPort (waiting for Stream surface)")
                }

                if (aSock != null) {
                    startAudioReceiveLoop(aSock, rikeyBytes, rikeyId)
                }

                statusDetail = if (rtspOk) {
                    "RTSP PLAY OK — awaiting RTP on :$localVideoPort"
                } else {
                    "RTSP unavailable on :$rtspPort — listening RTP :$localVideoPort"
                }

                val rxBuf = ByteArray(65535)
                val pkt = DatagramPacket(rxBuf, rxBuf.size)
                var decoderBound = surface != null

                while (isActive && !vSock.isClosed) {
                    val received = runCatching {
                        vSock.receive(pkt)
                        true
                    }.getOrDefault(false)
                    if (!received) {
                        if (!decoderBound) {
                            val lateSurface = attachedSurface?.takeIf { it.isValid }
                            if (lateSurface != null) {
                                val res = decoder.start(lateSurface, effectiveCodec, width, height, lowLatency)
                                if (res.isSuccess) {
                                    activeCodecName = res.getOrThrow()
                                    decoderBound = true
                                }
                            }
                        }
                        continue
                    }

                    val count = videoPacketCount.incrementAndGet()
                    if (count == 1L) {
                        statusDetail = "Decoding live RTP video ($activeCodecName)"
                        onLog("MOONLIGHT: First RTP video packet received (${pkt.length}B from ${pkt.address?.hostAddress})")
                    }

                    val units = depacketizer.feedRtpPacket(pkt.data, pkt.length)
                    for (au in units) {
                        if (!decoderBound) {
                            val lateSurface = attachedSurface?.takeIf { it.isValid }
                            if (lateSurface != null) {
                                val res = decoder.start(lateSurface, effectiveCodec, width, height, lowLatency)
                                if (res.isSuccess) {
                                    activeCodecName = res.getOrThrow()
                                    decoderBound = true
                                }
                            }
                        }
                        if (decoderBound) {
                            val ptsUs = (au.rtpTimestamp * 1000L) / 90L
                            decoder.queueAccessUnit(
                                data = au.data,
                                isConfig = au.isConfig,
                                isKeyFrame = au.isKeyFrame,
                                ptsUs = ptsUs
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    statusDetail = "Video receiver stopped: ${e.message ?: "error"}"
                    onLog("MOONLIGHT: Video pipeline error: ${e.message}")
                }
            }
        }
    }

    private suspend fun waitForValidSurface(timeoutMs: Long): Surface? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val s = attachedSurface
            if (s != null && s.isValid) return s
            delay(50L)
        }
        return attachedSurface?.takeIf { it.isValid }
    }

    private data class RtspHandshakeResult(
        val success: Boolean = false,
        val videoServerPort: Int = 47998,
        val audioServerPort: Int = 48000,
        val controlServerPort: Int = 47999,
        val controlConnectData: Int = 0,
        val videoPingPayload: String? = null,
        val audioPingPayload: String? = null,
        val controlPingPayload: String? = null
    )

    private fun sendUdpPingBurst(
        sock: DatagramSocket,
        host: String,
        port: Int,
        pingPayloadHex: String?
    ) {
        val hex = pingPayloadHex?.trim()?.filter { it.isLetterOrDigit() }.orEmpty()
        val payload = if (hex.length == 32) {
            ByteArray(16) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } else {
            ByteArray(16)
        }
        val target = InetSocketAddress(host, port)
        repeat(2) { seq ->
            val pktBytes = ByteBuffer.allocate(20).apply {
                put(payload)
                order(ByteOrder.BIG_ENDIAN)
                putInt(seq)
            }.array()
            runCatching { sock.send(DatagramPacket(pktBytes, pktBytes.size, target)) }
        }
    }

    private fun parseServerPortHeader(headers: Map<String, String>, fallback: Int): Int {
        val transport = headers["transport"].orEmpty()
        return Regex("server_port=(\\d+)", RegexOption.IGNORE_CASE)
            .find(transport)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: fallback
    }

    private fun performRtspHandshake(
        host: String,
        rtspPort: Int,
        clientVideoPort: Int,
        clientAudioPort: Int,
        width: Int,
        height: Int,
        fps: Int,
        bitrateKbps: Int,
        codec: VideoCodecType,
        onLog: (String) -> Unit
    ): RtspHandshakeResult {
        return runCatching {
            val sock = Socket()
            sock.tcpNoDelay = true
            sock.soTimeout = 5_000
            sock.connect(InetSocketAddress(host, rtspPort), 3_000)
            rtspSocket = sock

            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
            val url = "rtsp://$host:$rtspPort"
            var cseq = 1
            var session: String? = null

            fun sendReq(
                method: String,
                target: String,
                extraHeaders: Map<String, String> = emptyMap(),
                body: String = ""
            ): Pair<Int, Map<String, String>> {
                val sb = StringBuilder()
                sb.append("$method $target RTSP/1.0\r\n")
                sb.append("CSeq: ${cseq++}\r\n")
                sb.append("X-GS-ClientVersion: 14\r\n")
                session?.let { sb.append("Session: $it\r\n") }
                extraHeaders.forEach { (k, v) -> sb.append("$k: $v\r\n") }
                if (body.isNotEmpty()) {
                    sb.append("Content-Length: ${body.toByteArray(Charsets.UTF_8).size}\r\n")
                }
                sb.append("\r\n")
                if (body.isNotEmpty()) sb.append(body)
                writer.write(sb.toString())
                writer.flush()

                val statusLine = reader.readLine() ?: return 0 to emptyMap()
                val code = statusLine.split(" ").getOrNull(1)?.toIntOrNull() ?: 0
                val headers = mutableMapOf<String, String>()
                var contentLen = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val k = line.substring(0, idx).trim().lowercase(Locale.US)
                        val v = line.substring(idx + 1).trim()
                        headers[k] = v
                        if (k == "content-length") contentLen = v.toIntOrNull() ?: 0
                        if (k == "session") session = v.substringBefore(";").trim()
                    }
                }
                if (contentLen > 0) {
                    val skipBuf = CharArray(contentLen.coerceAtMost(16384))
                    var rem = skipBuf.size
                    var pos = 0
                    while (rem > 0) {
                        val r = reader.read(skipBuf, pos, rem)
                        if (r <= 0) break
                        pos += r
                        rem -= r
                    }
                }
                return code to headers
            }

            val (optCode, _) = sendReq("OPTIONS", url)
            if (optCode !in 200..299) {
                return@runCatching RtspHandshakeResult(success = false)
            }

            sendReq("DESCRIBE", url, mapOf("Accept" to "application/sdp", "If-Modified-Since" to "Thu, 01 Jan 1970 00:00:00 GMT"))

            var audioServerPort = 48000
            var audioPing: String? = null
            if (clientAudioPort > 0) {
                val (_, audioHeaders) = sendReq(
                    "SETUP",
                    "streamid=audio/0/0",
                    mapOf("Transport" to "unicast;X-GS-ClientPort=$clientAudioPort;client_port=$clientAudioPort")
                )
                audioServerPort = parseServerPortHeader(audioHeaders, 48000)
                audioPing = audioHeaders["x-ss-ping-payload"]
            }

            val (setupVideoCode, videoHeaders) = sendReq(
                "SETUP",
                "streamid=video/0/0",
                mapOf("Transport" to "unicast;X-GS-ClientPort=$clientVideoPort;client_port=$clientVideoPort")
            )
            val videoServerPort = parseServerPortHeader(videoHeaders, 47998)
            val videoPing = videoHeaders["x-ss-ping-payload"]

            // Required by Sunshine/Apollo to allocate control_server_t session + X-SS-Connect-Data!
            val (setupCtrlCode, ctrlHeaders) = sendReq(
                "SETUP",
                "streamid=control/13/0",
                mapOf("Transport" to "unicast;X-GS-ClientPort=0;client_port=0")
            )
            val controlServerPort = parseServerPortHeader(ctrlHeaders, 47999)
            val connectData = ctrlHeaders["x-ss-connect-data"]?.trim()?.toLongOrNull()?.toInt() ?: 0
            val controlPing = ctrlHeaders["x-ss-ping-payload"]

            val bitStreamFormat = when (codec) {
                VideoCodecType.HEVC -> 1
                VideoCodecType.AV1 -> 2
                else -> 0
            }
            val sdp = buildString {
                append("v=0\r\no=android 0 14 IN IPv4 0.0.0.0\r\ns=NVIDIA Streaming Client\r\n")
                append("a=x-nv-general.featureFlags:167\r\n")
                append("a=x-nv-video[0].clientViewportWd:$width\r\n")
                append("a=x-nv-video[0].clientViewportHt:$height\r\n")
                append("a=x-nv-video[0].maxFPS:$fps\r\n")
                append("a=x-nv-video[0].packetSize:1392\r\n")
                append("a=x-nv-video[0].videoEncoderSlicesPerFrame:1\r\n")
                append("a=x-nv-clientSupportHevc:${if (bitStreamFormat >= 1) 1 else 0}\r\n")
                append("a=x-nv-vqos[0].bitStreamFormat:$bitStreamFormat\r\n")
                append("a=x-nv-vqos[0].bw.maximumBitrateKbps:$bitrateKbps\r\n")
                append("a=x-nv-audio.surround.numChannels:2\r\n")
                append("a=x-nv-audio.surround.channelMask:3\r\n")
                append("a=x-nv-audio.surround.AudioQuality:1\r\n")
            }
            sendReq("ANNOUNCE", "streamid=control/13/0", mapOf("Content-Type" to "application/sdp"), body = sdp)
            val (playCode, _) = sendReq("PLAY", "/")
            rtspSessionId = session
            onLog(
                "MOONLIGHT: RTSP handshake complete (video=$setupVideoCode->$videoServerPort, " +
                    "ctrl=$setupCtrlCode->$controlServerPort, play=$playCode, codec=${codec.label}, session=${session ?: "none"})"
            )
            RtspHandshakeResult(
                success = playCode in 200..299,
                videoServerPort = videoServerPort,
                audioServerPort = audioServerPort,
                controlServerPort = controlServerPort,
                controlConnectData = connectData,
                videoPingPayload = videoPing,
                audioPingPayload = audioPing,
                controlPingPayload = controlPing
            )
        }.getOrElse { err ->
            onLog("MOONLIGHT: RTSP handshake skipped/failed (${err.message ?: "unreachable"})")
            RtspHandshakeResult(success = false)
        }
    }

    private fun startAudioReceiveLoop(aSock: DatagramSocket, rikeyBytes: ByteArray?, rikeyId: Int) {
        audioJob?.cancel()
        audioJob = scope.launch {
            val sampleRate = 48_000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3840)
            val track = runCatching {
                val builder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                builder.build().also { it.play() }
            }.getOrNull() ?: return@launch

            var opusDecoder: MediaCodec? = createOpusMediaCodecDecoder(sampleRate, 2)
            val opusOutInfo = MediaCodec.BufferInfo()
            var audioPtsUs = 0L

            synchronized(audioLock) { audioTrack = track }
            try {
                val buf = ByteArray(8192)
                val pkt = DatagramPacket(buf, buf.size)
                while (isActive && !aSock.isClosed) {
                    val ok = runCatching { aSock.receive(pkt); true }.getOrDefault(false)
                    if (!ok || pkt.length <= 12) continue
                    val pt = pkt.data[1].toInt() and 0x7F
                    val seq = ((pkt.data[2].toInt() and 0xFF) shl 8) or (pkt.data[3].toInt() and 0xFF)
                    when (pt) {
                        10, 11 -> {
                            // Uncompressed 16-bit PCM (self-hosted MoonlightHostServer fallback)
                            audioPacketCount.incrementAndGet()
                            track.write(pkt.data, 12, pkt.length - 12)
                        }
                        97 -> {
                            // Sunshine / Apollo AES-128-CBC encrypted Opus audio
                            audioPacketCount.incrementAndGet()
                            val opusPayload = MoonlightAudioCrypto.decryptSunshineAudioPayload(
                                data = pkt.data,
                                offset = 12,
                                length = pkt.length - 12,
                                rikey = rikeyBytes,
                                rikeyId = rikeyId,
                                rtpSeq = seq
                            )
                            val dec = opusDecoder
                            if (dec != null && opusPayload.isNotEmpty()) {
                                val inIdx = runCatching { dec.dequeueInputBuffer(2_000L) }.getOrDefault(-1)
                                if (inIdx >= 0) {
                                    dec.getInputBuffer(inIdx)?.apply {
                                        clear()
                                        put(opusPayload, 0, opusPayload.size.coerceAtMost(remaining()))
                                    }
                                    runCatching {
                                        dec.queueInputBuffer(inIdx, 0, opusPayload.size, audioPtsUs, 0)
                                    }
                                    audioPtsUs += 5_000L
                                }
                                while (true) {
                                    val outIdx = runCatching { dec.dequeueOutputBuffer(opusOutInfo, 0L) }.getOrDefault(-1)
                                    if (outIdx < 0) break
                                    val outBuf = dec.getOutputBuffer(outIdx)
                                    if (outBuf != null && opusOutInfo.size > 0) {
                                        val pcm = ByteArray(opusOutInfo.size)
                                        outBuf.position(opusOutInfo.offset)
                                        outBuf.get(pcm)
                                        track.write(pcm, 0, pcm.size)
                                    }
                                    runCatching { dec.releaseOutputBuffer(outIdx, false) }
                                }
                            }
                        }
                    }
                }
            } finally {
                runCatching {
                    opusDecoder?.stop()
                    opusDecoder?.release()
                }
                opusDecoder = null
                releaseAudioTrack()
            }
        }
    }

    private fun createOpusMediaCodecDecoder(sampleRate: Int, channels: Int): MediaCodec? = runCatching {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, sampleRate, channels)
        val opusHead = ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("OpusHead".toByteArray(Charsets.US_ASCII))
            put(1.toByte()) // version
            put(channels.toByte())
            putShort(0) // pre-skip
            putInt(sampleRate)
            putShort(0) // output gain
            put(0.toByte()) // channel mapping family 0 (mono/stereo)
        }.array()
        val preSkipNs = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(6_500_000L).array()
        val seekPreRollNs = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(80_000_000L).array()
        format.setByteBuffer("csd-0", ByteBuffer.wrap(opusHead))
        format.setByteBuffer("csd-1", ByteBuffer.wrap(preSkipNs))
        format.setByteBuffer("csd-2", ByteBuffer.wrap(seekPreRollNs))
        MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS).apply {
            configure(format, null, null, 0)
            start()
        }
    }.getOrNull()

    private fun releaseAudioTrack() {
        synchronized(audioLock) {
            runCatching {
                audioTrack?.stop()
                audioTrack?.flush()
                audioTrack?.release()
            }
            audioTrack = null
        }
    }

    fun currentMetrics(): MoonlightPipelineMetrics {
        val dec = decoder.currentMetrics()
        val vPkts = videoPacketCount.get()
        val aPkts = audioPacketCount.get()
        return MoonlightPipelineMetrics(
            isRtspNegotiated = rtspNegotiated,
            isReceivingVideo = vPkts > 0L,
            isReceivingAudio = aPkts > 0L,
            decoderName = if (dec.codecName != "None") dec.codecName else activeCodecName,
            fps = if (vPkts > 0L) dec.fps else 0f,
            decodeMs = if (vPkts > 0L) dec.decodeLatencyMs else 0f,
            bitrateMbps = if (vPkts > 0L) dec.bitrateMbps else 0f,
            receivedVideoPackets = vPkts,
            receivedAudioPackets = aPkts,
            decodedFrames = dec.totalFrames,
            droppedPackets = depacketizer.droppedCount(),
            statusDetail = statusDetail
        )
    }

    fun stop() {
        videoJob?.cancel()
        videoJob = null
        audioJob?.cancel()
        audioJob = null

        val sock = rtspSocket
        val sid = rtspSessionId
        rtspSocket = null
        rtspSessionId = null
        if (sock != null && !sock.isClosed) {
            runCatching {
                val out = sock.getOutputStream()
                val req = buildString {
                    append("TEARDOWN / RTSP/1.0\r\nCSeq: 99\r\n")
                    if (!sid.isNullOrBlank()) append("Session: $sid\r\n")
                    append("\r\n")
                }
                out.write(req.toByteArray(Charsets.US_ASCII))
                out.flush()
            }
            runCatching { sock.close() }
        }

        runCatching { videoUdpSocket?.close() }
        videoUdpSocket = null
        runCatching { audioUdpSocket?.close() }
        audioUdpSocket = null
        decoder.stop()
        releaseAudioTrack()
        rtspNegotiated = false
        statusDetail = "Standby"
    }

    fun release() {
        if (closed) return
        closed = true
        stop()
        decoder.release()
        scope.cancel()
    }
}
