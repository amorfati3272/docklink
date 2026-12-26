package com.example.core.steam

import android.view.Surface
import com.example.core.model.VideoCodecType
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.SteamAudioChannels
import com.example.core.remotedesktop.SteamStreamQuality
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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Saved Steam game shortcut (AppID + optional friendly name) shared between
 * DockLink's built-in Steam Link client and Moonlight's Steam AppID launcher.
 */
data class SteamGameShortcut(
    val appId: String,
    val title: String = ""
) {
    fun isExePath(): Boolean {
        val clean = appId.trim()
        return clean.contains('\\') || clean.contains('/') || clean.endsWith(".exe", ignoreCase = true)
    }

    fun displayLabel(): String {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotBlank()) return cleanTitle
        val clean = appId.trim().trim('"')
        return if (isExePath()) {
            clean.substringAfterLast('\\').substringAfterLast('/').ifBlank { clean }
        } else {
            "App $clean"
        }
    }

    fun steamRunUri(): String {
        val clean = appId.trim().trim('"')
        return if (isExePath()) clean else "steam://rungameid/$clean"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("appId", appId.trim())
        put("title", title.trim())
    }

    companion object {
        fun fromJson(obj: JSONObject?): SteamGameShortcut? {
            if (obj == null) return null
            val id = obj.optString("appId", "").trim().trim('"')
            if (id.isBlank()) return null
            return SteamGameShortcut(
                appId = id,
                title = obj.optString("title", "").trim()
            )
        }

        fun encodeList(list: List<SteamGameShortcut>): JSONArray = JSONArray().apply {
            list.forEach { put(it.toJson()) }
        }

        fun decodeList(arr: JSONArray?): List<SteamGameShortcut> {
            if (arr == null) return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    fromJson(arr.optJSONObject(i))?.let { add(it) }
                }
            }
        }
    }
}

data class SteamDiscoveredHost(
    val host: String,
    val port: Int = 27036,
    val hostname: String = "",
    val clientId: Long = 0L,
    val streamingEnabled: Boolean = true,
    val osHint: String = "",
    val rttMs: Long = 0L,
    val isPaired: Boolean = false,
    val lastSeenAtMs: Long = System.currentTimeMillis()
) {
    fun displayName(): String = hostname.ifBlank { host }
}

data class SteamLinkSessionState(
    val discoveredHosts: List<SteamDiscoveredHost> = emptyList(),
    val isDiscovering: Boolean = false,
    val isPairing: Boolean = false,
    val activePairPin: String? = null,
    val pairedHosts: Set<String> = emptySet(),
    val isConnected: Boolean = false,
    val isStreaming: Boolean = false,
    val activeHost: String = "",
    val activeHostName: String = "",
    val activePort: Int = 27036,
    val localVideoPort: Int = 0,
    val activeAppId: String = "",
    val activeLaunchUri: String = "",
    val quality: SteamStreamQuality = SteamStreamQuality.BALANCED,
    val audioChannels: SteamAudioChannels = SteamAudioChannels.STEREO,
    val activeCodec: String = "HEVC",
    val decoderName: String = "Standby",
    val rttMs: Float = 0f,
    val jitterMs: Float = 0f,
    val estimatedBitrateMbps: Float = 0f,
    val fps: Float = 0f,
    val decodedFrames: Long = 0L,
    val receivedVideoPackets: Long = 0L,
    val droppedVideoPackets: Int = 0,
    val packetsSent: Long = 0L,
    val packetsAcknowledged: Long = 0L,
    val packetsFailed: Long = 0L,
    val lastInputSummary: String = "",
    val statusMessage: String = "Ready to discover or connect to a Steam host",
    val error: String? = null
)

/**
 * Clean-room Steam Link / Steam Remote Play client implementing:
 * - Valve In-Home Streaming UDP :27036 discovery broadcast & unicast probe
 *   (`FFFFFFFF A05F4C21` signature + protobuf `CMsgRemoteClientBroadcastHeader` / `Discovery`)
 * - 4-digit Remote Play PIN authorization request (`CMsgRemoteDeviceAuthorizationRequest`)
 *   requiring verified `CMsgRemoteDeviceAuthorizationResponse` before recording paired status
 * - Native hardware MediaCodec RTP/UDP H.264/HEVC video decoding onto a bound Surface,
 *   plus honest live RTT/jitter/FPS/bitrate telemetry from real decoded frames.
 */
class SteamLinkClient {
    companion object {
        const val DEFAULT_DISCOVERY_PORT = 27036
        const val DEFAULT_STREAM_PORT = 27031
        private val VALVE_MAGIC = byteArrayOf(
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
            0xA0.toByte(), 0x5F, 0x4C, 0x21
        )
        private const val MSG_TYPE_DISCOVERY = 0
        private const val MSG_TYPE_STATUS = 1
        private const val MSG_TYPE_DEVICE_AUTH_REQ = 3
        private const val MSG_TYPE_DEVICE_AUTH_RESP = 4
        private const val MSG_TYPE_DEVICE_AUTH_CANCEL = 5
        private const val PAIRING_RESPONSE_TIMEOUT_MS = 45_000L
        private const val PAIRING_RESEND_INTERVAL_MS = 2_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionGen = AtomicLong(0L)
    private val localClientId: Long = abs(SecureRandom().nextLong()).coerceAtLeast(1000L)
    private var sessionJob: Job? = null
    private var pairingJob: Job? = null
    private val pairingGen = AtomicLong(0L)
    private val sentPacketCount = AtomicLong(0L)
    private val ackPacketCount = AtomicLong(0L)
    private val failedPacketCount = AtomicLong(0L)

    @Volatile
    private var attachedSurface: Surface? = null
    private var videoPipeline: SteamLinkRtpVideoPipeline? = null

    private val _state = MutableStateFlow(SteamLinkSessionState())
    val state: StateFlow<SteamLinkSessionState> = _state.asStateFlow()

    fun attachVideoSurface(surface: Surface?) {
        attachedSurface = surface
        videoPipeline?.attachSurface(surface)
    }

    fun discoverHosts(
        knownHosts: List<String> = emptyList(),
        port: Int = DEFAULT_DISCOVERY_PORT,
        onLog: (String) -> Unit = {}
    ) {
        scope.launch {
            _state.update {
                it.copy(
                    isDiscovering = true,
                    error = null,
                    statusMessage = "Scanning LAN & saved hosts for Steam Remote Play (:$port)…"
                )
            }
            val found = linkedMapOf<String, SteamDiscoveredHost>()
            val discoveryPacket = buildDiscoveryPacket()

            // 1. UDP Broadcast on LAN + unicast to all known hosts
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 380
                    val sendStart = System.currentTimeMillis()
                    runCatching {
                        val bcast = InetAddress.getByName("255.255.255.255")
                        sock.send(DatagramPacket(discoveryPacket, discoveryPacket.size, bcast, port))
                        sentPacketCount.incrementAndGet()
                    }.onFailure {
                        failedPacketCount.incrementAndGet()
                    }
                    knownHosts.map { sanitizeHost(it) }.filter { it.isNotBlank() }.distinct().forEach { h ->
                        runCatching {
                            val addr = InetAddress.getByName(h)
                            sock.send(DatagramPacket(discoveryPacket, discoveryPacket.size, addr, port))
                            sentPacketCount.incrementAndGet()
                        }.onFailure {
                            failedPacketCount.incrementAndGet()
                        }
                    }

                    val deadline = System.currentTimeMillis() + 1_350L
                    val buf = ByteArray(2048)
                    while (System.currentTimeMillis() < deadline) {
                        val rx = DatagramPacket(buf, buf.size)
                        val got = runCatching {
                            sock.receive(rx)
                            true
                        }.getOrDefault(false)
                        if (!got) continue
                        val hostIp = rx.address?.hostAddress?.trim().orEmpty()
                        if (hostIp.isBlank()) continue
                        val rtt = (System.currentTimeMillis() - sendStart).coerceAtLeast(1L)
                        val parsed = parseStatusPacket(buf, rx.length, hostIp, port, rtt)
                        if (parsed != null) {
                            ackPacketCount.incrementAndGet()
                            found[hostIp] = parsed.copy(isPaired = hostIp in _state.value.pairedHosts)
                        }
                    }
                }
            }.onFailure {
                failedPacketCount.incrementAndGet()
            }

            // 2. TCP fallback probe for known hosts (Tailscale / routed subnets where UDP broadcast won't traverse)
            knownHosts.map { sanitizeHost(it) }.filter { it.isNotBlank() && it !in found }.distinct().forEach { h ->
                val tcpRtt = probeTcpRtt(h, port) ?: probeTcpRtt(h, DEFAULT_STREAM_PORT)
                if (tcpRtt != null) {
                    found[h] = SteamDiscoveredHost(
                        host = h,
                        port = port,
                        hostname = h,
                        streamingEnabled = true,
                        osHint = "Steam Remote Play",
                        rttMs = tcpRtt,
                        isPaired = h in _state.value.pairedHosts
                    )
                }
            }

            val hostsList = found.values.sortedBy { it.rttMs }
            val msg = if (hostsList.isNotEmpty()) {
                "Found ${hostsList.size} Steam host${if (hostsList.size == 1) "" else "s"} (${hostsList.first().displayName()} · ${hostsList.first().rttMs}ms)"
            } else {
                "No Steam hosts replied on :$port — verify Steam Remote Play is enabled"
            }
            onLog("STEAM LINK: $msg")
            _state.update {
                it.copy(
                    isDiscovering = false,
                    discoveredHosts = hostsList,
                    packetsSent = sentPacketCount.get(),
                    packetsAcknowledged = ackPacketCount.get(),
                    packetsFailed = failedPacketCount.get(),
                    statusMessage = msg,
                    error = if (hostsList.isEmpty()) msg else null
                )
            }
        }
    }

    fun cancelPairing(onLog: (String) -> Unit = {}) {
        pairingGen.incrementAndGet()
        pairingJob?.cancel()
        pairingJob = null
        val activePin = _state.value.activePairPin
        val host = sanitizeHost(_state.value.activeHost).ifBlank {
            _state.value.discoveredHosts.firstOrNull()?.host.orEmpty()
        }
        val port = _state.value.activePort.takeIf { it in 1..65535 } ?: DEFAULT_DISCOVERY_PORT
        if (activePin != null && host.isNotBlank()) {
            scope.launch {
                runCatching {
                    val pkt = buildAuthCancelPacket()
                    DatagramSocket().use { sock ->
                        sock.send(DatagramPacket(pkt, pkt.size, InetAddress.getByName(host), port))
                    }
                }
            }
            onLog("STEAM LINK: Cancelled pairing PIN $activePin for $host")
        }
        _state.update {
            it.copy(
                isPairing = false,
                activePairPin = null,
                statusMessage = "Steam Link pairing cancelled"
            )
        }
    }

    fun requestPairing(
        rawHost: String,
        port: Int = DEFAULT_DISCOVERY_PORT,
        deviceName: String = "DockLink Android",
        responseTimeoutMs: Long = PAIRING_RESPONSE_TIMEOUT_MS,
        customPin: String? = null,
        onLog: (String) -> Unit = {}
    ) {
        val host = sanitizeHost(rawHost)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a Steam host IP first") }
            return
        }
        pairingJob?.cancel()
        val gen = pairingGen.incrementAndGet()
        pairingJob = scope.launch {
            val cleanedCustom = customPin?.filter(Char::isDigit)?.take(4).orEmpty()
            val pin = if (cleanedCustom.length == 4) cleanedCustom else "%04d".format(SecureRandom().nextInt(10_000))
            _state.update {
                it.copy(
                    isPairing = true,
                    activeHost = host,
                    activePort = port,
                    activePairPin = pin,
                    error = null,
                    statusMessage = "Enter PIN $pin in Steam -> Settings -> Remote Play on $host"
                )
            }
            onLog("STEAM LINK: Sending pairing PIN $pin to $host:$port")

            val authOutcome: AuthExchangeResult = runCatching {
                val authPkt = buildAuthRequestPacket(deviceName = deviceName, pin = pin)
                DatagramSocket().use { sock ->
                    val effectiveTimeout = responseTimeoutMs.coerceAtLeast(250L)
                    sock.soTimeout = effectiveTimeout.coerceIn(250L, 1_000L).toInt()
                    val addr = InetAddress.getByName(host)
                    sock.send(DatagramPacket(authPkt, authPkt.size, addr, port))
                    sentPacketCount.incrementAndGet()

                    val deadline = System.currentTimeMillis() + effectiveTimeout
                    var nextResendAt = System.currentTimeMillis() + PAIRING_RESEND_INTERVAL_MS
                    val buf = ByteArray(2048)
                    while (isActive && gen == pairingGen.get() && System.currentTimeMillis() < deadline) {
                        val rx = DatagramPacket(buf, buf.size)
                        val received = runCatching {
                            sock.receive(rx)
                            true
                        }.getOrDefault(false)
                        if (received) {
                            val parsed = parseAuthResponsePacket(buf, rx.length)
                            if (parsed != null) {
                                ackPacketCount.incrementAndGet()
                                return@use parsed
                            }
                        } else if (System.currentTimeMillis() >= nextResendAt && effectiveTimeout >= PAIRING_RESEND_INTERVAL_MS) {
                            runCatching {
                                sock.send(DatagramPacket(authPkt, authPkt.size, addr, port))
                                sentPacketCount.incrementAndGet()
                            }
                            nextResendAt = System.currentTimeMillis() + PAIRING_RESEND_INTERVAL_MS
                        }
                    }
                    AuthExchangeResult.NoResponse
                }
            }.getOrElse { err ->
                failedPacketCount.incrementAndGet()
                AuthExchangeResult.TransportError(err.message ?: "UDP send failed")
            }

            if (gen != pairingGen.get()) return@launch

            when (authOutcome) {
                is AuthExchangeResult.Approved -> {
                    val updatedPaired = _state.value.pairedHosts + host
                    onLog("STEAM LINK: Pairing approved by $host")
                    _state.update { cur ->
                        cur.copy(
                            isPairing = false,
                            activePairPin = null,
                            pairedHosts = updatedPaired,
                            discoveredHosts = cur.discoveredHosts.map {
                                if (it.host.equals(host, ignoreCase = true)) it.copy(isPaired = true) else it
                            },
                            packetsSent = sentPacketCount.get(),
                            packetsAcknowledged = ackPacketCount.get(),
                            packetsFailed = failedPacketCount.get(),
                            statusMessage = "Paired with Steam host $host",
                            error = null
                        )
                    }
                }
                is AuthExchangeResult.Rejected -> {
                    val msg = "Steam host $host rejected pairing (code ${authOutcome.resultCode})"
                    onLog("STEAM LINK: $msg")
                    _state.update { cur ->
                        cur.copy(
                            isPairing = false,
                            activePairPin = null,
                            pairedHosts = cur.pairedHosts - host,
                            discoveredHosts = cur.discoveredHosts.map {
                                if (it.host.equals(host, ignoreCase = true)) it.copy(isPaired = false) else it
                            },
                            packetsSent = sentPacketCount.get(),
                            packetsAcknowledged = ackPacketCount.get(),
                            packetsFailed = failedPacketCount.get(),
                            statusMessage = msg,
                            error = msg
                        )
                    }
                }
                is AuthExchangeResult.NoResponse -> {
                    val msg = "Pairing PIN $pin timed out waiting for $host:$port — confirm Steam Remote Play is enabled"
                    onLog("STEAM LINK: $msg")
                    _state.update { cur ->
                        cur.copy(
                            isPairing = false,
                            activePairPin = null,
                            pairedHosts = cur.pairedHosts - host,
                            discoveredHosts = cur.discoveredHosts.map {
                                if (it.host.equals(host, ignoreCase = true)) it.copy(isPaired = false) else it
                            },
                            packetsSent = sentPacketCount.get(),
                            packetsAcknowledged = ackPacketCount.get(),
                            packetsFailed = failedPacketCount.get(),
                            statusMessage = msg,
                            error = msg
                        )
                    }
                }
                is AuthExchangeResult.TransportError -> {
                    val msg = "Steam host $host:$port unreachable (${authOutcome.reason})"
                    onLog("STEAM LINK: $msg")
                    _state.update { cur ->
                        cur.copy(
                            isPairing = false,
                            activePairPin = null,
                            packetsSent = sentPacketCount.get(),
                            packetsAcknowledged = ackPacketCount.get(),
                            packetsFailed = failedPacketCount.get(),
                            statusMessage = msg,
                            error = msg
                        )
                    }
                }
            }
        }
    }

    private sealed interface AuthExchangeResult {
        data object Approved : AuthExchangeResult
        data class Rejected(val resultCode: Int) : AuthExchangeResult
        data object NoResponse : AuthExchangeResult
        data class TransportError(val reason: String) : AuthExchangeResult
    }

    fun startSession(
        rawHost: String,
        config: ExtraRemoteConfig,
        steamAppIdOverride: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val host = sanitizeHost(rawHost)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Configure a Steam PC host IP first") }
            return
        }
        val port = config.steamPort.coerceIn(1, 65535)
        val cleanAppId = steamAppIdOverride.ifBlank { config.steamAppId }.filter { it.isDigit() }
        val launchUri = if (cleanAppId.isNotBlank()) "steam://rungameid/$cleanAppId" else "steam://open/bigpicture"
        val codecType = if (config.steamHevc) VideoCodecType.HEVC else VideoCodecType.H264
        val codec = if (config.steamHevc) "HEVC" else "H.264"
        val (targetW, targetH) = when (config.steamQuality) {
            SteamStreamQuality.FAST -> 1280 to 720
            SteamStreamQuality.BALANCED -> 1920 to 1080
            SteamStreamQuality.BEAUTIFUL -> 2560 to 1440
        }
        val gen = sessionGen.incrementAndGet()
        sessionJob?.cancel()
        videoPipeline?.stop()
        videoPipeline = null

        val matchedHost = _state.value.discoveredHosts.firstOrNull { it.host.equals(host, ignoreCase = true) }
        _state.update {
            it.copy(
                isConnected = false,
                isStreaming = false,
                activeHost = host,
                activeHostName = matchedHost?.displayName()?.ifBlank { host } ?: host,
                activePort = port,
                localVideoPort = 0,
                activeAppId = cleanAppId,
                activeLaunchUri = launchUri,
                quality = config.steamQuality,
                audioChannels = config.steamAudioChannels,
                activeCodec = codec,
                decoderName = "Connecting…",
                estimatedBitrateMbps = 0f,
                fps = 0f,
                decodedFrames = 0L,
                receivedVideoPackets = 0L,
                error = null,
                statusMessage = "Probing Steam Remote Play host $host:$port…"
            )
        }

        sessionJob = scope.launch {
            val discoveryRes = probeSingleHostUdp(host, port)
            val tcpRtt = discoveryRes?.rttMs ?: probeTcpRtt(host, port) ?: probeTcpRtt(host, DEFAULT_STREAM_PORT)
            if (!isActive || gen != sessionGen.get()) return@launch

            if (tcpRtt == null) {
                val msg = "Steam host $host:$port unreachable (enable Remote Play in Steam Settings)"
                onLog("STEAM LINK: $msg")
                _state.update {
                    it.copy(
                        isConnected = false,
                        isStreaming = false,
                        fps = 0f,
                        estimatedBitrateMbps = 0f,
                        decoderName = "Standby",
                        error = msg,
                        statusMessage = msg
                    )
                }
                return@launch
            }

            val resolvedName = discoveryRes?.displayName()?.takeIf { it.isNotBlank() } ?: host
            val pipeline = SteamLinkRtpVideoPipeline(
                onMetrics = { m ->
                    if (gen != sessionGen.get()) return@SteamLinkRtpVideoPipeline
                    _state.update { cur ->
                        cur.copy(
                            isStreaming = m.isReceivingVideo && m.decodedFrames > 0L,
                            localVideoPort = m.localVideoPort,
                            decoderName = m.decoderName,
                            fps = if (m.isReceivingVideo) m.fps else 0f,
                            estimatedBitrateMbps = if (m.isReceivingVideo) m.bitrateMbps else 0f,
                            decodedFrames = m.decodedFrames,
                            receivedVideoPackets = m.receivedVideoPackets,
                            droppedVideoPackets = m.droppedPackets,
                            packetsSent = sentPacketCount.get(),
                            packetsAcknowledged = ackPacketCount.get(),
                            packetsFailed = failedPacketCount.get(),
                            statusMessage = if (m.isReceivingVideo && m.decodedFrames > 0L) {
                                "Streaming $resolvedName · ${"%.0f".format(m.fps)} fps · ${"%.1f".format(m.bitrateMbps)} Mbps (${m.decoderName})"
                            } else {
                                cur.statusMessage
                            }
                        )
                    }
                },
                onLog = onLog
            )
            videoPipeline = pipeline
            attachedSurface?.let { pipeline.attachSurface(it) }
            pipeline.start(
                host = host,
                streamPort = DEFAULT_STREAM_PORT,
                codec = codecType,
                width = targetW,
                height = targetH,
                lowLatency = true
            )

            val liveMsg = if (cleanAppId.isNotBlank()) {
                "Steam host $resolvedName connected (${tcpRtt}ms) · AppID $cleanAppId · RTP $codec listener ready"
            } else {
                "Steam host $resolvedName connected (${tcpRtt}ms) · RTP $codec listener ready on :$DEFAULT_STREAM_PORT"
            }
            onLog("STEAM LINK: $liveMsg [$launchUri]")
            _state.update { cur ->
                val updatedHosts = if (discoveryRes != null && cur.discoveredHosts.none { it.host == host }) {
                    cur.discoveredHosts + discoveryRes
                } else {
                    cur.discoveredHosts
                }
                cur.copy(
                    isConnected = true,
                    activeHostName = resolvedName,
                    discoveredHosts = updatedHosts,
                    rttMs = tcpRtt.toFloat(),
                    statusMessage = liveMsg,
                    error = null
                )
            }

            var prevRtt = tcpRtt.toFloat()
            var emptyFramePolls = 0
            while (isActive && gen == sessionGen.get()) {
                val rtt = (probeTcpRtt(host, port) ?: probeTcpRtt(host, DEFAULT_STREAM_PORT))?.toFloat()
                val jitter = if (rtt != null) abs(rtt - prevRtt) else 0f
                if (rtt != null) prevRtt = rtt
                if (_state.value.decodedFrames == 0L) emptyFramePolls++ else emptyFramePolls = 0
                _state.update {
                    val waitingHint = if (rtt != null && it.decodedFrames == 0L && emptyFramePolls >= 3) {
                        "Host $resolvedName online (${rtt.toInt()}ms) · Awaiting RTP video (use official Steam Link App if Valve encrypted streaming is required)"
                    } else {
                        it.statusMessage
                    }
                    it.copy(
                        isConnected = rtt != null,
                        rttMs = rtt ?: it.rttMs,
                        jitterMs = jitter,
                        statusMessage = waitingHint
                    )
                }
                delay(2_500L)
            }
        }
    }

    fun stopSession(onLog: (String) -> Unit = {}) {
        sessionGen.incrementAndGet()
        sessionJob?.cancel()
        sessionJob = null
        videoPipeline?.stop()
        videoPipeline = null
        val prevHost = _state.value.activeHost
        if (prevHost.isNotBlank()) {
            onLog("STEAM LINK: Disconnected from $prevHost")
        }
        _state.update {
            it.copy(
                isConnected = false,
                isStreaming = false,
                localVideoPort = 0,
                decoderName = "Standby",
                rttMs = 0f,
                jitterMs = 0f,
                fps = 0f,
                estimatedBitrateMbps = 0f,
                decodedFrames = 0L,
                receivedVideoPackets = 0L,
                statusMessage = "Steam Link disconnected"
            )
        }
    }

    /**
     * Valve Steam Remote Play does not expose an unencrypted third-party input socket.
     * Records the request honestly without transmitting invalid UDP frames.
     */
    fun dispatchInput(summary: String) {
        val failed = failedPacketCount.incrementAndGet()
        _state.update {
            it.copy(
                packetsFailed = failed,
                lastInputSummary = "Not sent (use Steam Link app or Moonlight for input): $summary"
            )
        }
    }

    private fun probeSingleHostUdp(host: String, port: Int): SteamDiscoveredHost? = runCatching {
        val pkt = buildDiscoveryPacket()
        val target = InetAddress.getByName(host)
        DatagramSocket().use { sock ->
            sock.soTimeout = 900
            val start = System.currentTimeMillis()
            runCatching {
                sock.send(DatagramPacket(pkt, pkt.size, target, port))
                sentPacketCount.incrementAndGet()
            }.onFailure {
                failedPacketCount.incrementAndGet()
                return null
            }
            val buf = ByteArray(2048)
            val rx = DatagramPacket(buf, buf.size)
            sock.receive(rx)
            val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            parseStatusPacket(buf, rx.length, host, port, rtt)?.also {
                ackPacketCount.incrementAndGet()
            }
        }
    }.getOrNull()

    private fun probeTcpRtt(host: String, port: Int): Long? = runCatching {
        val start = System.currentTimeMillis()
        Socket().use { s -> s.connect(InetSocketAddress(host, port), 1_400) }
        (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }.getOrNull()

    /**
     * Builds a clean-room Valve In-Home Streaming UDP discovery datagram:
     * `8-byte signature + uint32LE(headerLen) + headerProto + uint32LE(bodyLen) + bodyProto`
     */
    private fun buildDiscoveryPacket(): ByteArray {
        val header = ByteArrayOutputStream().apply {
            writeProtoVarintField(1, localClientId) // client_id
            writeProtoVarintField(2, MSG_TYPE_DISCOVERY.toLong()) // msg_type
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            writeProtoVarintField(1, 1L) // seq_num
        }.toByteArray()
        return wrapValveBroadcast(header, body)
    }

    private fun buildClientToken(): ByteArray {
        val token = ByteArray(16)
        var v = localClientId
        for (i in 0 until 8) {
            token[i] = ((v ushr (i * 8)) and 0xFF).toByte()
            token[i + 8] = (((v xor 0x5A3C96E1L) ushr (i * 8)) and 0xFF).toByte()
        }
        return token
    }

    private fun buildAuthRequestPacket(deviceName: String, pin: String): ByteArray {
        val token = buildClientToken()
        val header = ByteArrayOutputStream().apply {
            writeProtoVarintField(1, localClientId)
            writeProtoVarintField(2, MSG_TYPE_DEVICE_AUTH_REQ.toLong())
        }.toByteArray()
        val escrowTicket = ByteArrayOutputStream().apply {
            writeProtoBytesField(1, pin.toByteArray(Charsets.UTF_8)) // password
            writeProtoVarintField(2, localClientId) // identifier
            writeProtoBytesField(3, token) // payload
            writeProtoVarintField(4, System.currentTimeMillis() / 1000L) // timestamp
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            writeProtoBytesField(1, token) // device_token
            writeProtoStringField(2, deviceName) // device_name
            writeProtoBytesField(3, escrowTicket) // encrypted_request
        }.toByteArray()
        return wrapValveBroadcast(header, body)
    }

    private fun buildAuthCancelPacket(): ByteArray {
        val header = ByteArrayOutputStream().apply {
            writeProtoVarintField(1, localClientId)
            writeProtoVarintField(2, MSG_TYPE_DEVICE_AUTH_CANCEL.toLong())
        }.toByteArray()
        return wrapValveBroadcast(header, ByteArray(0))
    }

    private fun wrapValveBroadcast(header: ByteArray, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(8 + 4 + header.size + 4 + body.size)
        out.write(VALVE_MAGIC)
        out.writeIntLE(header.size)
        out.write(header)
        out.writeIntLE(body.size)
        out.write(body)
        return out.toByteArray()
    }

    private fun parseStatusPacket(
        raw: ByteArray,
        length: Int,
        hostIp: String,
        port: Int,
        rttMs: Long
    ): SteamDiscoveredHost? {
        if (length < 16) return null
        for (i in 0 until 8) {
            if (raw[i] != VALVE_MAGIC[i]) return null
        }
        val headerLen = readIntLE(raw, 8)
        if (headerLen < 0 || 12 + headerLen + 4 > length) return null
        val bodyLenOffset = 12 + headerLen
        val bodyLen = readIntLE(raw, bodyLenOffset)
        val bodyStart = bodyLenOffset + 4
        if (bodyLen < 0 || bodyStart + bodyLen > length) return null

        val strings = extractProtobufStrings(raw, bodyStart, bodyStart + bodyLen)
        val hostname = strings.firstOrNull { token ->
            token.length in 2..48 && token.all { it.code in 32..126 } && !token.contains("://")
        }.orEmpty()
        val osHint = strings.firstOrNull {
            it.contains("Windows", true) || it.contains("Linux", true) || it.contains("SteamOS", true) || it.contains("macOS", true)
        }.orEmpty()

        return SteamDiscoveredHost(
            host = hostIp,
            port = port,
            hostname = hostname.ifBlank { hostIp },
            streamingEnabled = true,
            osHint = osHint,
            rttMs = rttMs,
            lastSeenAtMs = System.currentTimeMillis()
        )
    }

    private fun parseAuthResponsePacket(raw: ByteArray, length: Int): AuthExchangeResult? {
        if (length < 16) return null
        for (i in 0 until 8) {
            if (raw[i] != VALVE_MAGIC[i]) return null
        }
        val headerLen = readIntLE(raw, 8)
        if (headerLen < 0 || 12 + headerLen + 4 > length) return null
        val headerEnd = 12 + headerLen
        val msgType = extractProtobufVarintField(raw, 12, headerEnd, fieldNumber = 2)?.toInt()
        if (msgType != MSG_TYPE_DEVICE_AUTH_RESP && msgType != 5) return null

        val bodyLen = readIntLE(raw, headerEnd)
        val bodyStart = headerEnd + 4
        if (bodyLen < 0 || bodyStart + bodyLen > length) return null
        val resultCode = extractProtobufVarintField(raw, bodyStart, bodyStart + bodyLen, fieldNumber = 1)?.toInt()
            ?: return null
        return if (resultCode == 0) {
            AuthExchangeResult.Approved
        } else {
            AuthExchangeResult.Rejected(resultCode)
        }
    }

    private fun extractProtobufVarintField(buf: ByteArray, start: Int, end: Int, fieldNumber: Int): Long? {
        var idx = start
        while (idx < end) {
            val (tag, nextIdx) = readVarint(buf, idx, end) ?: break
            idx = nextIdx
            val num = (tag ushr 3).toInt()
            val wireType = (tag and 0x7L).toInt()
            when (wireType) {
                0 -> {
                    val (value, after) = readVarint(buf, idx, end) ?: break
                    if (num == fieldNumber) return value
                    idx = after
                }
                1 -> idx += 8
                2 -> {
                    val (lenLong, afterLen) = readVarint(buf, idx, end) ?: break
                    val len = lenLong.toInt()
                    idx = afterLen
                    if (len < 0 || idx + len > end) break
                    idx += len
                }
                5 -> idx += 4
                else -> break
            }
        }
        return null
    }

    private fun extractProtobufStrings(buf: ByteArray, start: Int, end: Int): List<String> {
        val result = mutableListOf<String>()
        var idx = start
        while (idx < end) {
            val (tag, nextIdx) = readVarint(buf, idx, end) ?: break
            idx = nextIdx
            val wireType = (tag and 0x7L).toInt()
            when (wireType) {
                0 -> {
                    val (_, after) = readVarint(buf, idx, end) ?: break
                    idx = after
                }
                1 -> idx += 8
                2 -> {
                    val (lenLong, afterLen) = readVarint(buf, idx, end) ?: break
                    val len = lenLong.toInt()
                    idx = afterLen
                    if (len < 0 || idx + len > end) break
                    val candidate = String(buf, idx, len, Charsets.UTF_8)
                    if (candidate.isNotBlank() && candidate.all { it.code in 32..126 }) {
                        result.add(candidate.trim())
                    }
                    idx += len
                }
                5 -> idx += 4
                else -> break
            }
        }
        return result
    }

    private fun readVarint(buf: ByteArray, start: Int, end: Int): Pair<Long, Int>? {
        var value = 0L
        var shift = 0
        var idx = start
        while (idx < end && shift < 64) {
            val b = buf[idx++].toInt() and 0xFF
            value = value or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return value to idx
            shift += 7
        }
        return null
    }

    private fun ByteArrayOutputStream.writeIntLE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }

    private fun readIntLE(buf: ByteArray, offset: Int): Int =
        (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)

    private fun ByteArrayOutputStream.writeVarint(value: Long) {
        var v = value
        while (true) {
            if ((v and 0x7FL.inv()) == 0L) {
                write(v.toInt())
                return
            }
            write(((v.toInt() and 0x7F) or 0x80))
            v = v ushr 7
        }
    }

    private fun ByteArrayOutputStream.writeProtoVarintField(fieldNumber: Int, value: Long) {
        writeVarint(((fieldNumber shl 3) or 0).toLong())
        writeVarint(value)
    }

    private fun ByteArrayOutputStream.writeProtoStringField(fieldNumber: Int, text: String) {
        writeProtoBytesField(fieldNumber, text.toByteArray(Charsets.UTF_8))
    }

    private fun ByteArrayOutputStream.writeProtoBytesField(fieldNumber: Int, bytes: ByteArray) {
        writeVarint(((fieldNumber shl 3) or 2).toLong())
        writeVarint(bytes.size.toLong())
        write(bytes)
    }

    private fun sanitizeHost(raw: String): String =
        raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
}
