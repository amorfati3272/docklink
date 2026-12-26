package com.example.core.cast

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Multi-protocol local Cast Receiver engine supporting:
 * - AirPlay 1 video/photo HTTP (:7000) & RAOP L16 audio RTSP (:5000) + `_airplay._tcp.` / `_raop._tcp.` NSD
 * - Chromecast DIAL (:8008) + `_googlecast._tcp.` NSD + SSDP + built-in LAN Web Caster page
 * - DLNA / UPnP MediaRenderer (:49152) + SSDP AVTransport/RenderingControl SOAP
 */
class CastReceiverEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(CastReceiverState())
    val state: StateFlow<CastReceiverState> = _state.asStateFlow()

    private val openServerSockets = CopyOnWriteArrayList<ServerSocket>()
    private val nsdListeners = CopyOnWriteArrayList<NsdManager.RegistrationListener>()
    private var ssdpSocket: MulticastSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private val runningJobs = CopyOnWriteArrayList<Job>()
    private var raopRtpSocket: DatagramSocket? = null
    private var raopControlSocket: DatagramSocket? = null
    private var raopTimingSocket: DatagramSocket? = null
    private var raopRtpJob: Job? = null
    private var raopAudioTrack: AudioTrack? = null

    private val udn: String = UUID.nameUUIDFromBytes(
        "docklink-cast-${Build.MODEL}-${Build.DEVICE}".toByteArray()
    ).toString()

    private val pseudoMac: String = run {
        val bytes = udn.replace("-", "").take(12).uppercase(Locale.US)
        bytes.chunked(2).joinToString(":")
    }

    @Synchronized
    fun start(overrideConfig: CastReceiverConfig? = null) {
        if (overrideConfig != null) {
            _state.update { it.copy(config = overrideConfig) }
        }
        if (_state.value.running) {
            stop()
        }

        val cfg = _state.value.config
        val lanIp = resolveLanIpv4Address().orEmpty()
        val statuses = LinkedHashMap<CastProtocol, CastProtocolStatus>()
        CastProtocol.entries.forEach { p ->
            statuses[p] = CastProtocolStatus(
                protocol = p,
                enabled = cfg.isEnabled(p),
                active = false,
                boundPort = p.defaultPort,
                detail = if (cfg.isEnabled(p)) "Starting..." else "Disabled"
            )
        }

        _state.update {
            it.copy(
                running = true,
                lanIp = lanIp,
                protocolStatuses = statuses.values.toList(),
                statusSummary = "Starting cast listeners..."
            )
        }

        var boundAirPlayPort: Int? = null
        var boundRaopPort: Int? = null
        var boundDialPort: Int? = null
        var boundDlnaPort: Int? = null

        if (cfg.enableAirPlay) {
            val airPlaySocket = bindServerSocket(cfg.airPlayPort, fallbackPorts = listOf(7100, 7200, 0))
            val raopSocket = bindServerSocket(cfg.raopPort, fallbackPorts = listOf(5001, 5002, 0))
            if (airPlaySocket != null) {
                boundAirPlayPort = airPlaySocket.localPort
                openServerSockets.add(airPlaySocket)
                startAcceptLoop(airPlaySocket) { socket -> handleAirPlayClient(socket) }
                if (raopSocket != null) {
                    boundRaopPort = raopSocket.localPort
                    openServerSockets.add(raopSocket)
                    startAcceptLoop(raopSocket) { socket -> handleRaopClient(socket) }
                }
                val nsdOk = registerNsdService(
                    serviceName = cfg.deviceName,
                    serviceType = "_airplay._tcp.",
                    port = boundAirPlayPort,
                    attributes = mapOf(
                        "deviceid" to pseudoMac,
                        "features" to "0x77",
                        "model" to "AppleTV3,2",
                        "srcvers" to "220.68"
                    )
                )
                if (boundRaopPort != null) {
                    registerNsdService(
                        serviceName = "${pseudoMac.replace(":", "")}@${cfg.deviceName}",
                        serviceType = "_raop._tcp.",
                        port = boundRaopPort,
                        attributes = mapOf(
                            "tp" to "UDP",
                            "cn" to "0",
                            "et" to "0",
                            "ss" to "16",
                            "sr" to "44100",
                            "ch" to "2"
                        )
                    )
                }
                statuses[CastProtocol.AIRPLAY] = CastProtocolStatus(
                    protocol = CastProtocol.AIRPLAY,
                    enabled = true,
                    active = true,
                    boundPort = boundAirPlayPort,
                    discoveryActive = nsdOk,
                    detail = "HTTP :$boundAirPlayPort" + (boundRaopPort?.let { " · RAOP :$it" }.orEmpty())
                )
                logEvent(CastProtocol.AIRPLAY, "AirPlay 1 & RAOP listening on :$boundAirPlayPort")
            } else {
                statuses[CastProtocol.AIRPLAY] = statuses.getValue(CastProtocol.AIRPLAY)
                    .copy(detail = "Failed to bind port ${cfg.airPlayPort}")
            }
        }

        if (cfg.enableGoogleCast) {
            val dialSocket = bindServerSocket(cfg.dialCastPort, fallbackPorts = listOf(8009, 8089, 0))
            if (dialSocket != null) {
                boundDialPort = dialSocket.localPort
                openServerSockets.add(dialSocket)
                startAcceptLoop(dialSocket) { socket -> handleDialAndWebCastClient(socket, boundDialPort) }
                val nsdOk = registerNsdService(
                    serviceName = cfg.deviceName,
                    serviceType = "_googlecast._tcp.",
                    port = boundDialPort,
                    attributes = mapOf(
                        "id" to udn.replace("-", ""),
                        "fn" to cfg.deviceName,
                        "md" to "DockLink Receiver",
                        "ve" to "05",
                        "ca" to "5"
                    )
                )
                statuses[CastProtocol.GOOGLE_CAST] = CastProtocolStatus(
                    protocol = CastProtocol.GOOGLE_CAST,
                    enabled = true,
                    active = true,
                    boundPort = boundDialPort,
                    discoveryActive = nsdOk,
                    detail = "DIAL + Web Caster :$boundDialPort"
                )
                logEvent(CastProtocol.GOOGLE_CAST, "DIAL & Web Caster ready on :$boundDialPort")
            } else {
                statuses[CastProtocol.GOOGLE_CAST] = statuses.getValue(CastProtocol.GOOGLE_CAST)
                    .copy(detail = "Failed to bind port ${cfg.dialCastPort}")
            }
        }

        if (cfg.enableDlna) {
            val dlnaSocket = bindServerSocket(cfg.dlnaPort, fallbackPorts = listOf(49153, 49154, 0))
            if (dlnaSocket != null) {
                boundDlnaPort = dlnaSocket.localPort
                openServerSockets.add(dlnaSocket)
                startAcceptLoop(dlnaSocket) { socket -> handleDlnaClient(socket) }
                statuses[CastProtocol.DLNA] = CastProtocolStatus(
                    protocol = CastProtocol.DLNA,
                    enabled = true,
                    active = true,
                    boundPort = boundDlnaPort,
                    discoveryActive = true,
                    detail = "UPnP MediaRenderer :$boundDlnaPort"
                )
                logEvent(CastProtocol.DLNA, "DLNA MediaRenderer listening on :$boundDlnaPort")
            } else {
                statuses[CastProtocol.DLNA] = statuses.getValue(CastProtocol.DLNA)
                    .copy(detail = "Failed to bind port ${cfg.dlnaPort}")
            }
        }

        if ((boundDialPort != null || boundDlnaPort != null) && lanIp.isNotBlank()) {
            startSsdpResponder(lanIp = lanIp, dialPort = boundDialPort, dlnaPort = boundDlnaPort)
        }

        val activeCount = statuses.values.count { it.active }
        _state.update {
            it.copy(
                running = activeCount > 0,
                lanIp = lanIp,
                protocolStatuses = statuses.values.toList(),
                statusSummary = if (activeCount > 0) {
                    val hostLabel = lanIp.ifBlank { "LAN" }
                    "$activeCount cast receivers active on $hostLabel"
                } else {
                    "No cast protocols could bind"
                }
            )
        }
    }

    @Synchronized
    fun stop() {
        stopRaopAudioSession(clearMedia = false)
        runningJobs.forEach { it.cancel() }
        runningJobs.clear()
        scope.coroutineContext.cancelChildren()

        openServerSockets.forEach { runCatching { it.close() } }
        openServerSockets.clear()

        runCatching { ssdpSocket?.close() }
        ssdpSocket = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null

        val nsdManager = runCatching {
            context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull()
        nsdListeners.forEach { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        nsdListeners.clear()

        val cfg = _state.value.config
        _state.update {
            it.copy(
                running = false,
                protocolStatuses = CastProtocol.entries.map { p ->
                    CastProtocolStatus(
                        protocol = p,
                        enabled = cfg.isEnabled(p),
                        active = false,
                        boundPort = p.defaultPort,
                        discoveryActive = false,
                        detail = if (cfg.isEnabled(p)) "Stopped" else "Disabled"
                    )
                },
                statusSummary = "Cast Receiver stopped"
            )
        }
    }

    fun updateConfig(transform: (CastReceiverConfig) -> CastReceiverConfig) {
        val wasRunning = _state.value.running
        val next = transform(_state.value.config)
        _state.update { state ->
            state.copy(
                config = next,
                protocolStatuses = if (!wasRunning) {
                    CastProtocol.entries.map { p ->
                        CastProtocolStatus(
                            protocol = p,
                            enabled = next.isEnabled(p),
                            boundPort = p.defaultPort,
                            detail = if (next.isEnabled(p)) "Stopped" else "Disabled"
                        )
                    }
                } else {
                    state.protocolStatuses
                }
            )
        }
        if (wasRunning) {
            start(next)
        }
    }

    fun castManualUrl(
        url: String,
        title: String? = null,
        protocol: CastProtocol = CastProtocol.GOOGLE_CAST,
        mimeType: String? = null,
        referer: String? = null
    ) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        val mediaType = CastReceiverProtocolHandlers.inferMediaType(trimmed, mimeType)
        val displayTitle = title?.takeIf { it.isNotBlank() } ?: deriveTitleFromUrl(trimmed)
        setIncomingMedia(
            IncomingCastMedia(
                protocol = protocol,
                type = mediaType,
                title = displayTitle,
                url = trimmed,
                mimeType = mimeType,
                referer = referer?.trim()?.takeIf { it.isNotBlank() },
                senderAddress = "Local"
            )
        )
    }

    fun togglePlayPause() {
        _state.update { st ->
            val current = st.activeMedia ?: return@update st
            val nextPlaying = !current.isPlaying
            val cmd = if (current.type == CastMediaType.WEB_APP) {
                if (nextPlaying) "play" else "pause"
            } else null
            val nonce = if (cmd != null) current.webControlNonce + 1 else current.webControlNonce
            if (current.protocol == CastProtocol.AIRPLAY && current.type == CastMediaType.AUDIO && current.url == null) {
                runCatching {
                    if (nextPlaying) raopAudioTrack?.play() else raopAudioTrack?.pause()
                }
            }
            st.copy(
                activeMedia = current.copy(
                    isPlaying = nextPlaying,
                    webControlCommand = cmd ?: current.webControlCommand,
                    webControlNonce = nonce
                )
            )
        }
    }

    fun setPlaying(playing: Boolean) {
        _state.update { st ->
            val current = st.activeMedia ?: return@update st
            val cmd = if (current.type == CastMediaType.WEB_APP) {
                if (playing) "play" else "pause"
            } else null
            val nonce = if (cmd != null) current.webControlNonce + 1 else current.webControlNonce
            if (current.protocol == CastProtocol.AIRPLAY && current.type == CastMediaType.AUDIO && current.url == null) {
                runCatching {
                    if (playing) raopAudioTrack?.play() else raopAudioTrack?.pause()
                }
            }
            st.copy(
                activeMedia = current.copy(
                    isPlaying = playing,
                    webControlCommand = cmd ?: current.webControlCommand,
                    webControlNonce = nonce
                )
            )
        }
    }

    fun seekTo(positionSeconds: Float) {
        _state.update { st ->
            val current = st.activeMedia ?: return@update st
            st.copy(activeMedia = current.copy(positionSeconds = positionSeconds.coerceAtLeast(0f)))
        }
    }

    fun updatePlaybackTelemetry(positionSeconds: Float, durationSeconds: Float) {
        _state.update { st ->
            val current = st.activeMedia ?: return@update st
            st.copy(
                activeMedia = current.copy(
                    positionSeconds = positionSeconds.coerceAtLeast(0f),
                    durationSeconds = durationSeconds.coerceAtLeast(0f)
                )
            )
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        runCatching { raopAudioTrack?.setVolume(clamped) }
        _state.update { st ->
            val current = st.activeMedia ?: return@update st
            st.copy(activeMedia = current.copy(volume = clamped))
        }
    }

    fun stopActiveMedia() {
        stopRaopAudioSession(clearMedia = false)
        _state.update { it.copy(activeMedia = null) }
    }

    fun clearHistory() {
        _state.update { it.copy(recentEvents = emptyList()) }
    }

    private fun setIncomingMedia(media: IncomingCastMedia) {
        _state.update { st ->
            st.copy(activeMedia = media)
        }
        logEvent(media.protocol, "Receiving ${media.type.name.lowercase()}: ${media.title}")
    }

    private fun logEvent(protocol: CastProtocol, message: String) {
        _state.update { st ->
            val next = (listOf(CastReceiverEvent(protocol = protocol, message = message)) + st.recentEvents)
                .take(24)
            st.copy(recentEvents = next)
        }
    }

    private fun startAcceptLoop(server: ServerSocket, handler: (Socket) -> Unit) {
        val job = scope.launch {
            while (isActive && !server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                launch {
                    runCatching {
                        client.soTimeout = 10_000
                        client.use(handler)
                    }
                }
            }
        }
        runningJobs.add(job)
    }

    // --- AirPlay 1 Handler (:7000) ---

    private fun handleAirPlayClient(socket: Socket) {
        val req = readHttpRequest(socket.getInputStream(), maxBodyBytes = 8 * 1024 * 1024) ?: return
        val out = socket.getOutputStream()
        val sender = socket.inetAddress?.hostAddress
        when {
            req.path == "/server-info" -> {
                val plist = CastReceiverProtocolHandlers.buildAirPlayServerInfoPlist(pseudoMac)
                writeHttpResponse(out, 200, "OK", "text/x-apple-plist+xml", plist.toByteArray())
            }
            req.path == "/playback-info" -> {
                val plist = CastReceiverProtocolHandlers.buildAirPlayPlaybackInfoPlist(_state.value.activeMedia)
                writeHttpResponse(out, 200, "OK", "text/x-apple-plist+xml", plist.toByteArray())
            }
            req.path == "/play" && req.method == "POST" -> {
                val bodyText = req.body.toString(Charsets.UTF_8)
                val parsed = CastReceiverProtocolHandlers.parseAirPlayPlayBody(bodyText)
                if (parsed != null) {
                    val mediaType = CastReceiverProtocolHandlers.inferMediaType(parsed.url)
                    setIncomingMedia(
                        IncomingCastMedia(
                            protocol = CastProtocol.AIRPLAY,
                            type = if (mediaType == CastMediaType.WEB_APP) CastMediaType.VIDEO else mediaType,
                            title = deriveTitleFromUrl(parsed.url),
                            url = parsed.url,
                            senderAddress = sender
                        )
                    )
                    writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
                } else {
                    writeHttpResponse(out, 400, "Bad Request", "text/plain", "Missing Content-Location".toByteArray())
                }
            }
            req.path == "/photo" && (req.method == "PUT" || req.method == "POST") -> {
                if (req.body.isNotEmpty()) {
                    setIncomingMedia(
                        IncomingCastMedia(
                            protocol = CastProtocol.AIRPLAY,
                            type = CastMediaType.PHOTO,
                            title = "AirPlay Photo",
                            photoBytes = req.body,
                            mimeType = req.headers["content-type"] ?: "image/jpeg",
                            senderAddress = sender
                        )
                    )
                }
                writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
            }
            req.path == "/rate" -> {
                val value = CastReceiverProtocolHandlers.parseQueryParams(req.query)["value"]?.toFloatOrNull() ?: 1f
                setPlaying(value > 0f)
                writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
            }
            req.path == "/scrub" -> {
                if (req.method == "POST") {
                    val pos = CastReceiverProtocolHandlers.parseQueryParams(req.query)["position"]?.toFloatOrNull()
                    if (pos != null) seekTo(pos)
                    writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
                } else {
                    val media = _state.value.activeMedia
                    val text = "duration: ${media?.durationSeconds ?: 0f}\nposition: ${media?.positionSeconds ?: 0f}\n"
                    writeHttpResponse(out, 200, "OK", "text/parameters", text.toByteArray())
                }
            }
            req.path == "/stop" -> {
                stopActiveMedia()
                writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
            }
            req.path == "/reverse" -> {
                val upgrade = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: PTTH/1.0\r\nConnection: Upgrade\r\n\r\n"
                out.write(upgrade.toByteArray())
                out.flush()
            }
            req.path == "/fp-setup" -> {
                logEvent(CastProtocol.AIRPLAY, "AirPlay 2 FairPlay DRM handshake rejected (use AirPlay video/photo or Web Caster)")
                writeHttpResponse(out, 501, "Not Implemented", "text/plain", "FairPlay DRM mirroring unsupported".toByteArray())
            }
            else -> {
                writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
            }
        }
    }

    // --- RAOP Audio RTSP (:5000) ---

    private fun handleRaopClient(socket: Socket) {
        socket.soTimeout = 30_000
        val input = socket.getInputStream()
        val output = socket.getOutputStream()
        val sender = socket.inetAddress?.hostAddress
        var streamParams = RaopStreamParams()

        while (!socket.isClosed) {
            val req = readHttpRequest(input, maxBodyBytes = 64 * 1024) ?: break
            val cseq = req.headers["cseq"] ?: "1"
            val bodyText = req.body.toString(Charsets.UTF_8)

            when (req.method) {
                "OPTIONS" -> {
                    writeRtspResponse(
                        out = output,
                        code = 200,
                        reason = "OK",
                        cseq = cseq,
                        extraHeaders = mapOf(
                            "Public" to "ANNOUNCE, SETUP, RECORD, PAUSE, FLUSH, TEARDOWN, OPTIONS, GET_PARAMETER, SET_PARAMETER"
                        )
                    )
                }
                "ANNOUNCE" -> {
                    streamParams = CastReceiverProtocolHandlers.parseRaopAnnounceSdp(bodyText)
                    if (streamParams.encryptionType != 0) {
                        logEvent(CastProtocol.AIRPLAY, "RAOP encrypted audio (et=${streamParams.encryptionType}) unsupported; use unencrypted L16 PCM")
                        writeRtspResponse(output, 501, "Not Implemented", cseq)
                        break
                    }
                    if (streamParams.codecType != 0 && !streamParams.codecName.contains("L16")) {
                        logEvent(CastProtocol.AIRPLAY, "RAOP codec ${streamParams.codecName} received; L16 PCM recommended")
                    } else {
                        logEvent(CastProtocol.AIRPLAY, "RAOP L16 PCM stream announced (${streamParams.sampleRate}Hz ${streamParams.channels}ch) from ${sender ?: "peer"}")
                    }
                    writeRtspResponse(output, 200, "OK", cseq)
                }
                "SETUP" -> {
                    val setupTransport = startRaopAudioSession(streamParams)
                    if (setupTransport == null) {
                        writeRtspResponse(output, 500, "Internal Server Error", cseq)
                        break
                    }
                    writeRtspResponse(
                        out = output,
                        code = 200,
                        reason = "OK",
                        cseq = cseq,
                        extraHeaders = mapOf(
                            "Session" to "DOCKLINKRAOP1",
                            "Transport" to setupTransport
                        )
                    )
                }
                "RECORD" -> {
                    runCatching { raopAudioTrack?.play() }
                    setIncomingMedia(
                        IncomingCastMedia(
                            protocol = CastProtocol.AIRPLAY,
                            type = CastMediaType.AUDIO,
                            title = "AirPlay Audio (${streamParams.sampleRate / 1000}kHz ${streamParams.codecName})",
                            mimeType = "audio/L16",
                            senderAddress = sender,
                            isPlaying = true
                        )
                    )
                    writeRtspResponse(
                        out = output,
                        code = 200,
                        reason = "OK",
                        cseq = cseq,
                        extraHeaders = mapOf(
                            "Session" to "DOCKLINKRAOP1",
                            "Audio-Latency" to "2205"
                        )
                    )
                }
                "PAUSE" -> {
                    runCatching {
                        raopAudioTrack?.pause()
                        raopAudioTrack?.flush()
                    }
                    setPlaying(false)
                    writeRtspResponse(output, 200, "OK", cseq, mapOf("Session" to "DOCKLINKRAOP1"))
                }
                "FLUSH" -> {
                    runCatching { raopAudioTrack?.flush() }
                    writeRtspResponse(output, 200, "OK", cseq, mapOf("Session" to "DOCKLINKRAOP1"))
                }
                "SET_PARAMETER" -> {
                    val volumeDb = Regex("volume:\\s*([-0-9.]+)", RegexOption.IGNORE_CASE)
                        .find(bodyText)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                    if (volumeDb != null) {
                        // AirPlay dB scale: -30.0 (mute/low) .. 0.0 (full), -144.0 (muted)
                        val linear = if (volumeDb <= -140f) 0f else ((volumeDb + 30f) / 30f).coerceIn(0f, 1f)
                        setVolume(linear)
                    }
                    writeRtspResponse(output, 200, "OK", cseq, mapOf("Session" to "DOCKLINKRAOP1"))
                }
                "TEARDOWN" -> {
                    writeRtspResponse(output, 200, "OK", cseq, mapOf("Session" to "DOCKLINKRAOP1", "Connection" to "close"))
                    stopRaopAudioSession(clearMedia = true)
                    break
                }
                else -> {
                    writeRtspResponse(output, 200, "OK", cseq)
                }
            }
        }
    }

    @Synchronized
    private fun startRaopAudioSession(params: RaopStreamParams): String? {
        stopRaopAudioSession(clearMedia = false)
        val rtpSocket = runCatching { DatagramSocket(0).apply { soTimeout = 1000 } }.getOrNull() ?: return null
        val ctrlSocket = runCatching { DatagramSocket(0) }.getOrNull() ?: run {
            runCatching { rtpSocket.close() }
            return null
        }
        val timingSocket = runCatching { DatagramSocket(0) }.getOrNull() ?: run {
            runCatching { rtpSocket.close() }
            runCatching { ctrlSocket.close() }
            return null
        }

        val channelMask = if (params.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val minBuf = AudioTrack.getMinBufferSize(params.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096)
        val audioTrack = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(params.sampleRate)
                        .setChannelMask(channelMask)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 4)
                .build()
        }.getOrNull()

        raopRtpSocket = rtpSocket
        raopControlSocket = ctrlSocket
        raopTimingSocket = timingSocket
        raopAudioTrack = audioTrack

        raopRtpJob = scope.launch {
            val buf = ByteArray(4096)
            val pcmScratch = ByteArray(4096)
            val pkt = DatagramPacket(buf, buf.size)
            while (isActive && !rtpSocket.isClosed) {
                try {
                    rtpSocket.receive(pkt)
                    val len = pkt.length
                    if (len <= 12) continue
                    val payloadType = buf[1].toInt() and 0x7F
                    // AirPlay L16 RTP audio uses payload type 96 (unencrypted PCM big-endian)
                    if (payloadType != params.payloadType && payloadType != 96) continue
                    val pcmLen = (len - 12) and -2
                    if (pcmLen <= 0) continue
                    // Swap RTP network big-endian L16 samples -> little-endian PCM_16BIT
                    var i = 0
                    while (i < pcmLen) {
                        pcmScratch[i] = buf[12 + i + 1]
                        pcmScratch[i + 1] = buf[12 + i]
                        i += 2
                    }
                    audioTrack?.write(pcmScratch, 0, pcmLen)
                } catch (_: java.net.SocketTimeoutException) {
                    // keep polling
                } catch (_: Exception) {
                    break
                }
            }
        }

        return CastReceiverProtocolHandlers.buildRaopSetupTransportHeader(
            serverPort = rtpSocket.localPort,
            controlPort = ctrlSocket.localPort,
            timingPort = timingSocket.localPort
        )
    }

    @Synchronized
    private fun stopRaopAudioSession(clearMedia: Boolean) {
        raopRtpJob?.cancel()
        raopRtpJob = null
        runCatching { raopRtpSocket?.close() }
        raopRtpSocket = null
        runCatching { raopControlSocket?.close() }
        raopControlSocket = null
        runCatching { raopTimingSocket?.close() }
        raopTimingSocket = null
        runCatching {
            raopAudioTrack?.pause()
            raopAudioTrack?.flush()
            raopAudioTrack?.release()
        }
        raopAudioTrack = null
        if (clearMedia) {
            _state.update { st ->
                val active = st.activeMedia
                if (active != null && active.protocol == CastProtocol.AIRPLAY && active.type == CastMediaType.AUDIO && active.url == null) {
                    st.copy(activeMedia = null)
                } else st
            }
        }
    }

    private fun writeRtspResponse(
        out: OutputStream,
        code: Int,
        reason: String,
        cseq: String,
        extraHeaders: Map<String, String> = emptyMap(),
        body: ByteArray = ByteArray(0)
    ) {
        val header = buildString {
            append("RTSP/1.0 $code $reason\r\n")
            append("CSeq: $cseq\r\n")
            extraHeaders.forEach { (k, v) -> append("$k: $v\r\n") }
            append("Content-Length: ${body.size}\r\n")
            append("\r\n")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    // --- DIAL + Cast Discovery + LAN Web Caster (:8008) ---

    private fun handleDialAndWebCastClient(socket: Socket, boundPort: Int) {
        val req = readHttpRequest(socket.getInputStream(), maxBodyBytes = 10 * 1024 * 1024) ?: return
        val out = socket.getOutputStream()
        val cfg = _state.value.config
        val lanIp = _state.value.lanIp.ifBlank { "127.0.0.1" }
        val sender = socket.inetAddress?.hostAddress

        when {
            req.path == "/" || req.path == "/index.html" -> {
                val html = CastReceiverProtocolHandlers.buildWebCasterHtml(cfg.deviceName, _state.value.activeMedia)
                writeHttpResponse(out, 200, "OK", "text/html; charset=utf-8", html.toByteArray())
            }
            req.path == "/ssdp/device-desc.xml" -> {
                val xml = CastReceiverProtocolHandlers.buildDialDeviceDescriptionXml(
                    deviceName = cfg.deviceName,
                    udn = udn,
                    dialBaseUrl = "http://$lanIp:$boundPort/"
                )
                writeHttpResponse(
                    out,
                    200,
                    "OK",
                    "application/xml; charset=utf-8",
                    xml.toByteArray(),
                    extraHeaders = mapOf("Application-URL" to "http://$lanIp:$boundPort/apps/")
                )
            }
            req.path == "/setup/eureka_info" -> {
                val json = CastReceiverProtocolHandlers.buildEurekaInfoJson(cfg.deviceName, lanIp, udn)
                writeHttpResponse(out, 200, "OK", "application/json", json.toByteArray())
            }
            req.path.startsWith("/apps/") -> {
                val appName = req.path.removePrefix("/apps/").substringBefore('/').ifBlank { "YouTube" }
                when (req.method) {
                    "GET" -> {
                        val running = _state.value.activeMedia?.protocol == CastProtocol.GOOGLE_CAST
                        val xml = CastReceiverProtocolHandlers.buildDialAppStatusXml(appName, running)
                        writeHttpResponse(out, 200, "OK", "application/xml; charset=utf-8", xml.toByteArray())
                    }
                    "POST" -> {
                        val bodyText = req.body.toString(Charsets.UTF_8)
                        val targetUrl = CastReceiverProtocolHandlers.parseDialYouTubePayload(bodyText)
                            ?: "https://www.youtube.com/tv"
                        setIncomingMedia(
                            IncomingCastMedia(
                                protocol = CastProtocol.GOOGLE_CAST,
                                type = CastMediaType.WEB_APP,
                                title = "$appName Cast",
                                url = targetUrl,
                                senderAddress = sender
                            )
                        )
                        writeHttpResponse(
                            out,
                            201,
                            "Created",
                            "text/plain",
                            ByteArray(0),
                            extraHeaders = mapOf("LOCATION" to "http://$lanIp:$boundPort/apps/$appName/run")
                        )
                    }
                    "DELETE" -> {
                        stopActiveMedia()
                        writeHttpResponse(out, 200, "OK", "text/plain", ByteArray(0))
                    }
                    else -> writeHttpResponse(out, 405, "Method Not Allowed", "text/plain", ByteArray(0))
                }
            }
            req.path == "/api/cast" && req.method == "POST" -> {
                val params = CastReceiverProtocolHandlers.parseQueryParams(req.body.toString(Charsets.UTF_8))
                val url = params["url"]?.trim().orEmpty()
                val title = params["title"]?.trim().orEmpty()
                val referer = params["referer"]?.trim()?.takeIf { it.isNotBlank() }
                if (url.isNotBlank()) {
                    val mediaType = CastReceiverProtocolHandlers.inferMediaType(url)
                    setIncomingMedia(
                        IncomingCastMedia(
                            protocol = CastProtocol.GOOGLE_CAST,
                            type = mediaType,
                            title = title.ifBlank { deriveTitleFromUrl(url) },
                            url = url,
                            referer = referer,
                            senderAddress = sender
                        )
                    )
                    writeHttpResponse(out, 200, "OK", "application/json", """{"ok":true}""".toByteArray())
                } else {
                    writeHttpResponse(out, 400, "Bad Request", "application/json", """{"ok":false}""".toByteArray())
                }
            }
            req.path == "/api/photo" && req.method == "POST" -> {
                val title = CastReceiverProtocolHandlers.parseQueryParams(req.query)["title"]
                    ?.takeIf { it.isNotBlank() } ?: "Cast Photo"
                if (req.body.isNotEmpty()) {
                    setIncomingMedia(
                        IncomingCastMedia(
                            protocol = CastProtocol.GOOGLE_CAST,
                            type = CastMediaType.PHOTO,
                            title = title,
                            photoBytes = req.body,
                            mimeType = req.headers["content-type"] ?: "image/jpeg",
                            senderAddress = sender
                        )
                    )
                    writeHttpResponse(out, 200, "OK", "application/json", """{"ok":true}""".toByteArray())
                } else {
                    writeHttpResponse(out, 400, "Bad Request", "application/json", """{"ok":false}""".toByteArray())
                }
            }
            req.path == "/api/control" && req.method == "POST" -> {
                val action = CastReceiverProtocolHandlers.parseQueryParams(req.query)["action"].orEmpty()
                when (action) {
                    "toggle" -> togglePlayPause()
                    "play" -> setPlaying(true)
                    "pause" -> setPlaying(false)
                    "stop" -> stopActiveMedia()
                }
                writeHttpResponse(out, 200, "OK", "application/json", """{"ok":true}""".toByteArray())
            }
            else -> writeHttpResponse(out, 404, "Not Found", "text/plain", "Not Found".toByteArray())
        }
    }

    // --- DLNA / UPnP MediaRenderer (:49152) ---

    private fun handleDlnaClient(socket: Socket) {
        val req = readHttpRequest(socket.getInputStream(), maxBodyBytes = 512 * 1024) ?: return
        val out = socket.getOutputStream()
        val cfg = _state.value.config
        val sender = socket.inetAddress?.hostAddress

        when (req.path) {
            "/dlna/device.xml" -> {
                val xml = CastReceiverProtocolHandlers.buildDlnaDeviceDescriptionXml(cfg.deviceName, udn)
                writeHttpResponse(out, 200, "OK", "text/xml; charset=utf-8", xml.toByteArray())
            }
            "/dlna/avtransport.xml" -> {
                val xml = CastReceiverProtocolHandlers.buildDlnaAvTransportScpdXml()
                writeHttpResponse(out, 200, "OK", "text/xml; charset=utf-8", xml.toByteArray())
            }
            "/dlna/renderingcontrol.xml" -> {
                val xml = CastReceiverProtocolHandlers.buildDlnaRenderingControlScpdXml()
                writeHttpResponse(out, 200, "OK", "text/xml; charset=utf-8", xml.toByteArray())
            }
            "/dlna/avtransport/control" -> {
                val body = req.body.toString(Charsets.UTF_8)
                val cmd = CastReceiverProtocolHandlers.parseDlnaSoapCommand(req.headers["soapaction"], body)
                val urn = "urn:schemas-upnp-org:service:AVTransport:1"
                val innerXml = when (cmd?.action) {
                    "SetAVTransportURI" -> {
                        val uri = cmd.mediaUri.orEmpty()
                        if (uri.isNotBlank()) {
                            val type = CastReceiverProtocolHandlers.inferMediaType(uri, cmd.mimeType)
                            setIncomingMedia(
                                IncomingCastMedia(
                                    protocol = CastProtocol.DLNA,
                                    type = type,
                                    title = cmd.title?.takeIf { it.isNotBlank() } ?: deriveTitleFromUrl(uri),
                                    url = uri,
                                    mimeType = cmd.mimeType,
                                    senderAddress = sender,
                                    isPlaying = true
                                )
                            )
                        }
                        ""
                    }
                    "Play" -> {
                        setPlaying(true)
                        ""
                    }
                    "Pause" -> {
                        setPlaying(false)
                        ""
                    }
                    "Stop" -> {
                        stopActiveMedia()
                        ""
                    }
                    "Seek" -> {
                        cmd.seekTarget?.let { seekTo(CastReceiverProtocolHandlers.parseDlnaTimeToSeconds(it)) }
                        ""
                    }
                    "GetTransportInfo" -> {
                        val media = _state.value.activeMedia
                        val stateStr = when {
                            media == null -> "STOPPED"
                            media.isPlaying -> "PLAYING"
                            else -> "PAUSED_PLAYBACK"
                        }
                        "<CurrentTransportState>$stateStr</CurrentTransportState><CurrentTransportStatus>OK</CurrentTransportStatus><CurrentSpeed>1</CurrentSpeed>"
                    }
                    "GetPositionInfo" -> {
                        val media = _state.value.activeMedia
                        val dur = CastReceiverProtocolHandlers.formatSecondsToDlnaTime(media?.durationSeconds ?: 0f)
                        val pos = CastReceiverProtocolHandlers.formatSecondsToDlnaTime(media?.positionSeconds ?: 0f)
                        val uri = CastReceiverProtocolHandlers.escapeXml(media?.url.orEmpty())
                        "<Track>1</Track><TrackDuration>$dur</TrackDuration><TrackMetaData></TrackMetaData><TrackURI>$uri</TrackURI><RelTime>$pos</RelTime><AbsTime>$pos</AbsTime><RelCount>0</RelCount><AbsCount>0</AbsCount>"
                    }
                    else -> ""
                }
                val soap = CastReceiverProtocolHandlers.buildDlnaSoapResponse(urn, cmd?.action ?: "Action", innerXml)
                writeHttpResponse(out, 200, "OK", "text/xml; charset=utf-8", soap.toByteArray())
            }
            "/dlna/renderingcontrol/control" -> {
                val body = req.body.toString(Charsets.UTF_8)
                val cmd = CastReceiverProtocolHandlers.parseDlnaSoapCommand(req.headers["soapaction"], body)
                val urn = "urn:schemas-upnp-org:service:RenderingControl:1"
                val innerXml = when (cmd?.action) {
                    "SetVolume" -> {
                        cmd.volumePercent?.let { setVolume(it / 100f) }
                        ""
                    }
                    "GetVolume" -> {
                        val pct = ((_state.value.activeMedia?.volume ?: 1f) * 100f).toInt().coerceIn(0, 100)
                        "<CurrentVolume>$pct</CurrentVolume>"
                    }
                    "GetMute" -> "<CurrentMute>0</CurrentMute>"
                    else -> ""
                }
                val soap = CastReceiverProtocolHandlers.buildDlnaSoapResponse(urn, cmd?.action ?: "Action", innerXml)
                writeHttpResponse(out, 200, "OK", "text/xml; charset=utf-8", soap.toByteArray())
            }
            else -> writeHttpResponse(out, 404, "Not Found", "text/plain", "Not Found".toByteArray())
        }
    }

    // --- UDP SSDP Responder (239.255.255.250:1900) ---

    private fun startSsdpResponder(lanIp: String, dialPort: Int?, dlnaPort: Int?) {
        val job = scope.launch {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = runCatching {
                wifiManager?.createMulticastLock("docklink_cast_ssdp")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
            multicastLock = lock

            val socket = runCatching {
                MulticastSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(1900))
                    val group = InetAddress.getByName("239.255.255.250")
                    joinGroup(group)
                }
            }.getOrNull() ?: return@launch
            ssdpSocket = socket

            val buf = ByteArray(2048)
            val replySocket = runCatching { DatagramSocket() }.getOrNull()
            try {
                while (isActive && !socket.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    runCatching { socket.receive(packet) }.onFailure { break }
                    val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    if (!msg.startsWith("M-SEARCH", ignoreCase = true)) continue
                    val stLine = msg.lines()
                        .firstOrNull { it.trim().startsWith("ST:", ignoreCase = true) }
                        ?.substringAfter(':')?.trim().orEmpty()
                    val senderAddr = packet.address ?: continue
                    val senderPort = packet.port

                    if (dialPort != null && (stLine.contains("dial", ignoreCase = true) || stLine == "ssdp:all" || stLine == "upnp:rootdevice")) {
                        val st = "urn:dial-multiscreen-org:service:dial:1"
                        val resp = CastReceiverProtocolHandlers.buildSsdpResponse(
                            st = st,
                            usn = "uuid:$udn::$st",
                            locationUrl = "http://$lanIp:$dialPort/ssdp/device-desc.xml"
                        ).toByteArray()
                        runCatching {
                            replySocket?.send(DatagramPacket(resp, resp.size, senderAddr, senderPort))
                        }
                    }

                    if (dlnaPort != null && (stLine.contains("MediaRenderer", ignoreCase = true) ||
                            stLine.contains("AVTransport", ignoreCase = true) ||
                            stLine == "ssdp:all" || stLine == "upnp:rootdevice")
                    ) {
                        val st = "urn:schemas-upnp-org:device:MediaRenderer:1"
                        val resp = CastReceiverProtocolHandlers.buildSsdpResponse(
                            st = st,
                            usn = "uuid:$udn::$st",
                            locationUrl = "http://$lanIp:$dlnaPort/dlna/device.xml"
                        ).toByteArray()
                        runCatching {
                            replySocket?.send(DatagramPacket(resp, resp.size, senderAddr, senderPort))
                        }
                    }
                }
            } finally {
                runCatching { replySocket?.close() }
                runCatching { socket.close() }
            }
        }
        runningJobs.add(job)
    }

    // --- NSD (mDNS) Registration ---

    private fun registerNsdService(
        serviceName: String,
        serviceType: String,
        port: Int,
        attributes: Map<String, String>
    ): Boolean {
        val nsdManager = runCatching {
            context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull() ?: return false
        return runCatching {
            val info = NsdServiceInfo().apply {
                this.serviceName = serviceName
                this.serviceType = serviceType
                this.port = port
                attributes.forEach { (k, v) -> setAttribute(k, v) }
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            nsdListeners.add(listener)
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            true
        }.getOrDefault(false)
    }

    private fun bindServerSocket(preferredPort: Int, fallbackPorts: List<Int>): ServerSocket? {
        for (port in listOf(preferredPort) + fallbackPorts) {
            val s = runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
            }.getOrNull()
            if (s != null) return s
        }
        return null
    }

    private fun readHttpRequest(input: InputStream, maxBodyBytes: Int): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        var prev1 = 0
        var prev2 = 0
        var prev3 = 0
        var b: Int
        while (headerBuf.size() < 32 * 1024) {
            b = input.read()
            if (b < 0) break
            headerBuf.write(b)
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        if (headerBuf.size() == 0) return null
        val headText = headerBuf.toString(Charsets.UTF_8.name())
        val parsed = CastReceiverProtocolHandlers.parseRequestHead(headText) ?: return null
        val contentLength = parsed.headers["content-length"]?.toIntOrNull()?.coerceIn(0, maxBodyBytes) ?: 0
        if (contentLength <= 0) return parsed

        val body = ByteArray(contentLength)
        var read = 0
        while (read < contentLength) {
            val n = input.read(body, read, contentLength - read)
            if (n <= 0) break
            read += n
        }
        return parsed.copy(body = if (read == contentLength) body else body.copyOf(read))
    }

    private fun writeHttpResponse(
        out: OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n")
            extraHeaders.forEach { (k, v) -> append("$k: $v\r\n") }
            append("\r\n")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    private fun resolveLanIpv4Address(): String? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = mutableListOf<String>()
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val ip = addr.hostAddress.orEmpty()
                    if (ip.isNotBlank()) candidates.add(ip)
                }
            }
        }
        candidates.firstOrNull { it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.") }
            ?: candidates.firstOrNull()
    }.getOrNull()

    private fun deriveTitleFromUrl(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val segment = clean.substringAfterLast('/').takeIf { it.isNotBlank() && it.length <= 64 }
        return segment?.let { CastReceiverProtocolHandlers.decodeUrl(it) }
            ?: clean.removePrefix("https://").removePrefix("http://").take(48)
    }
}
