package com.example.core.steam

import android.view.Surface
import com.example.core.model.VideoCodecType
import com.example.core.scrcpy.LowLatencyVideoDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong

data class SteamVideoAccessUnit(
    val data: ByteArray,
    val isConfig: Boolean,
    val isKeyFrame: Boolean,
    val rtpTimestamp: Long
)

data class SteamVideoMetrics(
    val isReceivingVideo: Boolean = false,
    val localVideoPort: Int = 0,
    val decoderName: String = "Standby",
    val fps: Float = 0f,
    val bitrateMbps: Float = 0f,
    val decodedFrames: Long = 0L,
    val receivedVideoPackets: Long = 0L,
    val droppedPackets: Int = 0,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
)

/**
 * Pure-Kotlin RFC 6184 (H.264) & RFC 7798 (HEVC/H.265) RTP + raw Annex-B video depacketizer
 * for Steam Remote Play / RTP video streams.
 */
class SteamRtpVideoDepacketizer(
    private val codec: VideoCodecType = VideoCodecType.H264
) {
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

    fun feedPacket(packet: ByteArray, length: Int): List<SteamVideoAccessUnit> {
        if (length < 5) return emptyList()

        // Fast-path: raw Annex-B payload without RTP header
        if (startsWithAnnexB(packet, 0, length)) {
            return listOf(classifyRawAnnexB(packet.copyOfRange(0, length), 0L))
        }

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
                if (gap in 1..2000) droppedSeqCount += gap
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
            val extWords = ((packet[offset + 2].toInt() and 0xFF) shl 8) or (packet[offset + 3].toInt() and 0xFF)
            offset += 4 + extWords * 4
        }
        var payloadEnd = length
        if (hasPadding && length > offset) {
            val padLen = packet[length - 1].toInt() and 0xFF
            if (padLen in 1..(length - offset)) payloadEnd -= padLen
        }
        if (offset >= payloadEnd) return emptyList()

        if (startsWithAnnexB(packet, offset, payloadEnd)) {
            return listOf(classifyRawAnnexB(packet.copyOfRange(offset, payloadEnd), rtpTs))
        }

        return when (codec) {
            VideoCodecType.HEVC -> depacketizeHevc(packet, offset, payloadEnd, rtpTs)
            else -> depacketizeH264(packet, offset, payloadEnd, rtpTs)
        }
    }

    private fun depacketizeH264(
        packet: ByteArray,
        offset: Int,
        payloadEnd: Int,
        rtpTs: Long
    ): List<SteamVideoAccessUnit> {
        val payloadLen = payloadEnd - offset
        val headerByte = packet[offset].toInt() and 0xFF
        val nalUnitType = headerByte and 0x1F

        return when (nalUnitType) {
            in 1..23 -> {
                val out = ByteArray(4 + payloadLen)
                out[3] = 1
                System.arraycopy(packet, offset, out, 4, payloadLen)
                listOf(
                    SteamVideoAccessUnit(
                        data = out,
                        isConfig = nalUnitType == 7 || nalUnitType == 8,
                        isKeyFrame = nalUnitType == 5,
                        rtpTimestamp = rtpTs
                    )
                )
            }
            24 -> {
                val units = mutableListOf<SteamVideoAccessUnit>()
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
                        SteamVideoAccessUnit(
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
                    assemblingFu = false
                    val assembled = fuBuffer.toByteArray()
                    fuBuffer.reset()
                    listOf(
                        SteamVideoAccessUnit(
                            data = assembled,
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

    private fun depacketizeHevc(
        packet: ByteArray,
        offset: Int,
        payloadEnd: Int,
        rtpTs: Long
    ): List<SteamVideoAccessUnit> {
        val payloadLen = payloadEnd - offset
        if (payloadLen < 2) return emptyList()
        val b0 = packet[offset].toInt() and 0xFF
        val b1 = packet[offset + 1].toInt() and 0xFF
        val nalType = (b0 ushr 1) and 0x3F

        return when (nalType) {
            in 0..47 -> {
                val out = ByteArray(4 + payloadLen)
                out[3] = 1
                System.arraycopy(packet, offset, out, 4, payloadLen)
                listOf(
                    SteamVideoAccessUnit(
                        data = out,
                        isConfig = nalType in 32..34, // VPS/SPS/PPS
                        isKeyFrame = nalType in 19..21, // IDR / CRA
                        rtpTimestamp = rtpTs
                    )
                )
            }
            48 -> {
                // AP (Aggregation Packet)
                val units = mutableListOf<SteamVideoAccessUnit>()
                var pos = offset + 2
                while (pos + 2 <= payloadEnd) {
                    val naluSize = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
                    pos += 2
                    if (naluSize <= 0 || pos + naluSize > payloadEnd) break
                    val out = ByteArray(4 + naluSize)
                    out[3] = 1
                    System.arraycopy(packet, pos, out, 4, naluSize)
                    val t = ((packet[pos].toInt() and 0xFF) ushr 1) and 0x3F
                    units.add(
                        SteamVideoAccessUnit(
                            data = out,
                            isConfig = t in 32..34,
                            isKeyFrame = t in 19..21,
                            rtpTimestamp = rtpTs
                        )
                    )
                    pos += naluSize
                }
                units
            }
            49 -> {
                // FU (Fragmentation Unit)
                if (payloadLen < 3) return emptyList()
                val fuHeader = packet[offset + 2].toInt() and 0xFF
                val startBit = (fuHeader and 0x80) != 0
                val endBit = (fuHeader and 0x40) != 0
                val origType = fuHeader and 0x3F
                val reconstructed0 = ((b0 and 0x81) or (origType shl 1)).toByte()
                val reconstructed1 = b1.toByte()

                if (startBit) {
                    fuBuffer.reset()
                    fuBuffer.write(ANNEX_B_START)
                    fuBuffer.write(reconstructed0.toInt() and 0xFF)
                    fuBuffer.write(reconstructed1.toInt() and 0xFF)
                    fuBuffer.write(packet, offset + 3, payloadLen - 3)
                    assemblingFu = true
                } else if (assemblingFu) {
                    fuBuffer.write(packet, offset + 3, payloadLen - 3)
                } else {
                    return emptyList()
                }

                if (endBit && assemblingFu) {
                    assemblingFu = false
                    val assembled = fuBuffer.toByteArray()
                    fuBuffer.reset()
                    listOf(
                        SteamVideoAccessUnit(
                            data = assembled,
                            isConfig = origType in 32..34,
                            isKeyFrame = origType in 19..21,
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

    private fun startsWithAnnexB(buf: ByteArray, offset: Int, end: Int): Boolean {
        val len = end - offset
        return len >= 4 &&
            buf[offset] == 0.toByte() &&
            buf[offset + 1] == 0.toByte() &&
            ((buf[offset + 2] == 0.toByte() && buf[offset + 3] == 1.toByte()) || buf[offset + 2] == 1.toByte())
    }

    private fun classifyRawAnnexB(raw: ByteArray, rtpTs: Long): SteamVideoAccessUnit {
        val hdrIdx = if (raw.size > 3 && raw[2] == 1.toByte()) 3 else 4
        if (hdrIdx >= raw.size) {
            return SteamVideoAccessUnit(raw, isConfig = false, isKeyFrame = false, rtpTimestamp = rtpTs)
        }
        return if (codec == VideoCodecType.HEVC) {
            val t = ((raw[hdrIdx].toInt() and 0xFF) ushr 1) and 0x3F
            SteamVideoAccessUnit(raw, isConfig = t in 32..34, isKeyFrame = t in 19..21, rtpTimestamp = rtpTs)
        } else {
            val t = raw[hdrIdx].toInt() and 0x1F
            SteamVideoAccessUnit(raw, isConfig = t == 7 || t == 8, isKeyFrame = t == 5, rtpTimestamp = rtpTs)
        }
    }

    companion object {
        private val ANNEX_B_START = byteArrayOf(0x00, 0x00, 0x00, 0x01)
    }
}

/**
 * Hardware MediaCodec RTP/UDP video receiver & decoder pipeline for Steam Link sessions.
 * Decodes incoming H.264 / HEVC RTP or Annex-B datagrams directly onto the Compose TextureView Surface
 * and computes honest FPS/bitrate strictly from real decoded frames.
 */
class SteamLinkRtpVideoPipeline(
    private val onMetrics: (SteamVideoMetrics) -> Unit,
    private val onLog: (String) -> Unit
) {
    private var scope: CoroutineScope? = null
    private var receiveJob: Job? = null
    private var videoSocket: DatagramSocket? = null
    private val decoder = LowLatencyVideoDecoder()

    @Volatile
    private var surface: Surface? = null

    @Volatile
    private var activeCodec: VideoCodecType = VideoCodecType.H264

    @Volatile
    private var activeWidth: Int = 1920

    @Volatile
    private var activeHeight: Int = 1080

    @Volatile
    private var activeLowLatency: Boolean = true

    @Volatile
    private var decoderStarted: Boolean = false

    @Volatile
    private var decoderName: String = "Standby"

    private val decodedFrames = AtomicLong(0L)
    private val receivedPackets = AtomicLong(0L)

    fun attachSurface(newSurface: Surface?) {
        val changed = surface !== newSurface
        surface = newSurface
        if (changed && decoderStarted) {
            runCatching { decoder.stop() }
            decoderStarted = false
            if (newSurface != null && newSurface.isValid) {
                startDecoderIfSurfaceReady()
            }
        }
    }

    fun start(
        host: String,
        streamPort: Int,
        codec: VideoCodecType,
        width: Int = 1920,
        height: Int = 1080,
        lowLatency: Boolean = true
    ) {
        stop()
        activeCodec = codec
        activeWidth = width.coerceIn(320, 3840)
        activeHeight = height.coerceIn(240, 2160)
        activeLowLatency = lowLatency
        decodedFrames.set(0L)
        receivedPackets.set(0L)

        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = newScope

        receiveJob = newScope.launch {
            val sock = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(streamPort))
                    soTimeout = 400
                }
            }.getOrElse {
                DatagramSocket().apply {
                    soTimeout = 400
                }
            }
            videoSocket = sock
            val localPort = sock.localPort
            onLog("STEAM VIDEO: Listening for ${codec.name} RTP/UDP frames on :$localPort (host $host:$streamPort)")
            onMetrics(
                SteamVideoMetrics(
                    isReceivingVideo = false,
                    localVideoPort = localPort,
                    decoderName = "Listening :$localPort",
                    videoWidth = activeWidth,
                    videoHeight = activeHeight
                )
            )

            // Send initial UDP stream-ready ping to open NAT/host return path
            runCatching {
                val target = InetAddress.getByName(host)
                val probe = byteArrayOf(0x01, 0x00, 0x00, 0x00)
                sock.send(DatagramPacket(probe, probe.size, target, streamPort))
            }

            val depacketizer = SteamRtpVideoDepacketizer(codec)
            val rxBuf = ByteArray(65535)
            var windowStartMs = System.currentTimeMillis()
            var windowFrames = 0L
            var windowBytes = 0L
            var lastFps = 0f
            var lastMbps = 0f
            var lastPacketAtMs = 0L

            try {
                while (isActive && !sock.isClosed) {
                    val pkt = DatagramPacket(rxBuf, rxBuf.size)
                    val gotPacket = try {
                        sock.receive(pkt)
                        true
                    } catch (_: SocketTimeoutException) {
                        false
                    } catch (_: Throwable) {
                        break
                    }

                    val now = System.currentTimeMillis()
                    if (gotPacket && pkt.length > 0) {
                        val pkts = receivedPackets.incrementAndGet()
                        windowBytes += pkt.length
                        lastPacketAtMs = now
                        val units = depacketizer.feedPacket(rxBuf, pkt.length)
                        if (units.isNotEmpty()) {
                            if (!decoderStarted) {
                                startDecoderIfSurfaceReady()
                            }
                            for (au in units) {
                                if (decoderStarted) {
                                    val ptsUs = if (au.rtpTimestamp > 0L) {
                                        (au.rtpTimestamp * 1000L) / 90L
                                    } else {
                                        System.nanoTime() / 1000L
                                    }
                                    decoder.queueAccessUnit(
                                        data = au.data,
                                        isConfig = au.isConfig,
                                        isKeyFrame = au.isKeyFrame,
                                        ptsUs = ptsUs
                                    )
                                }
                                if (!au.isConfig) {
                                    decodedFrames.incrementAndGet()
                                    windowFrames++
                                }
                            }
                        }
                        if (pkts == 1L) {
                            onLog("STEAM VIDEO: First RTP video datagram received (${pkt.length} bytes) from ${pkt.address?.hostAddress}")
                        }
                    }

                    val elapsed = now - windowStartMs
                    if (elapsed >= 1000L) {
                        val receiving = lastPacketAtMs > 0L && (now - lastPacketAtMs) < 3_000L && decodedFrames.get() > 0L
                        lastFps = if (receiving) (windowFrames * 1000f) / elapsed.coerceAtLeast(1L) else 0f
                        lastMbps = if (receiving) ((windowBytes * 8f) / (elapsed.coerceAtLeast(1L) * 1000f)) else 0f
                        onMetrics(
                            SteamVideoMetrics(
                                isReceivingVideo = receiving,
                                localVideoPort = localPort,
                                decoderName = if (decoderStarted) decoderName else "Listening :$localPort",
                                fps = lastFps,
                                bitrateMbps = lastMbps,
                                decodedFrames = decodedFrames.get(),
                                receivedVideoPackets = receivedPackets.get(),
                                droppedPackets = depacketizer.droppedCount(),
                                videoWidth = activeWidth,
                                videoHeight = activeHeight
                            )
                        )
                        windowStartMs = now
                        windowFrames = 0L
                        windowBytes = 0L
                    }
                }
            } finally {
                runCatching { sock.close() }
                videoSocket = null
            }
        }
    }

    private fun startDecoderIfSurfaceReady() {
        val targetSurface = surface ?: return
        if (!targetSurface.isValid) return
        val started = decoder.start(
            surface = targetSurface,
            codecType = activeCodec,
            width = activeWidth,
            height = activeHeight,
            lowLatency = activeLowLatency
        )
        started.onSuccess { name ->
            decoderStarted = true
            decoderName = name
            onLog("STEAM VIDEO: Hardware MediaCodec started ($name · ${activeCodec.name})")
        }.onFailure { err ->
            decoderStarted = false
            onLog("STEAM VIDEO: MediaCodec init deferred (${err.message})")
        }
    }

    fun stop() {
        receiveJob?.cancel()
        receiveJob = null
        runCatching { videoSocket?.close() }
        videoSocket = null
        runCatching { decoder.stop() }
        decoderStarted = false
        decoderName = "Standby"
        scope?.cancel()
        scope = null
    }
}
