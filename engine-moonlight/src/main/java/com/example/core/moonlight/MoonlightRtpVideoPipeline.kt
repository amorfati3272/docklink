package com.example.core.moonlight

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
 * RTSP + RTP/UDP H.264 hardware decoder & low-latency PCM audio receiver for Moonlight sessions.
 * Decodes live RTP H.264/HEVC frames directly onto the attached [Surface] via [LowLatencyVideoDecoder]
 * and reports real measured FPS, decode latency, and bitrate (never simulated).
 */
class MoonlightMediaReceiver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val decoder = LowLatencyVideoDecoder()
    private val depacketizer = RtpH264Depacketizer()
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
        onControlNegotiated: (controlPort: Int, connectData: Int, pingPayloadHex: String?) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {}
    ) {
        if (closed) return
        stop()
        depacketizer.reset()
        videoPacketCount.set(0L)
        audioPacketCount.set(0L)
        rtspNegotiated = false
        activeRtspHost = host
        activeRtspPort = rtspPort
        statusDetail = "Negotiating RTSP $host:$rtspPort…"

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
                val effectiveCodec = if (codec == VideoCodecType.AUTO) VideoCodecType.H264 else codec
                if (surface != null) {
                    val startRes = decoder.start(surface, effectiveCodec, width, height, lowLatency)
                    activeCodecName = startRes.getOrElse { "MediaCodec error: ${it.message}" }
                    onLog("MOONLIGHT: Hardware decoder ready ($activeCodecName) on UDP :$localVideoPort")
                } else {
                    activeCodecName = "Awaiting surface"
                    onLog("MOONLIGHT: RTP receiver bound on UDP :$localVideoPort (waiting for Stream surface)")
                }

                if (aSock != null) {
                    startAudioReceiveLoop(aSock)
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

            val sdp = buildString {
                append("v=0\r\no=android 0 14 IN IPv4 0.0.0.0\r\ns=NVIDIA Streaming Client\r\n")
                append("a=x-nv-general.featureFlags:167\r\n")
                append("a=x-nv-video[0].clientViewportWd:$width\r\n")
                append("a=x-nv-video[0].clientViewportHt:$height\r\n")
                append("a=x-nv-video[0].maxFPS:$fps\r\n")
                append("a=x-nv-video[0].packetSize:1392\r\n")
                append("a=x-nv-vqos[0].bw.maximumBitrateKbps:$bitrateKbps\r\n")
            }
            sendReq("ANNOUNCE", "streamid=control/13/0", mapOf("Content-Type" to "application/sdp"), body = sdp)
            val (playCode, _) = sendReq("PLAY", "/")
            rtspSessionId = session
            onLog(
                "MOONLIGHT: RTSP handshake complete (video=$setupVideoCode->$videoServerPort, " +
                    "ctrl=$setupCtrlCode->$controlServerPort, play=$playCode, session=${session ?: "none"})"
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

    private fun startAudioReceiveLoop(aSock: DatagramSocket) {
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

            synchronized(audioLock) { audioTrack = track }
            try {
                val buf = ByteArray(8192)
                val pkt = DatagramPacket(buf, buf.size)
                while (isActive && !aSock.isClosed) {
                    val ok = runCatching { aSock.receive(pkt); true }.getOrDefault(false)
                    if (!ok || pkt.length <= 12) continue
                    val pt = pkt.data[1].toInt() and 0x7F
                    if (pt == 97 || pt == 10 || pt == 11) {
                        audioPacketCount.incrementAndGet()
                        track.write(pkt.data, 12, pkt.length - 12)
                    }
                }
            } finally {
                releaseAudioTrack()
            }
        }
    }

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
