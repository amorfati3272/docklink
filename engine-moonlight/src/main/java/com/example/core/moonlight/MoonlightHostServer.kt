package com.example.core.moonlight

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import androidx.core.content.ContextCompat
import com.example.core.adb.ShizukuBridge
import com.example.core.crypto.SelfSignedX509Generator
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.math.BigInteger
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.X509Certificate
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket

data class MoonlightHostConfig(
    val hostName: String = Build.MODEL.ifBlank { "DockLink-Android" },
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 60,
    val bitrateMbps: Int = 12,
    val httpPort: Int = 47989,
    val httpsPort: Int = 47984,
    val rtspPort: Int = 48010,
    val videoPort: Int = 47998,
    val audioPort: Int = 48000,
    val controlPort: Int = 47999
)

data class MoonlightPendingPairRequest(
    val uniqueId: String,
    val clientIp: String,
    val deviceName: String,
    val requestedAtMs: Long = System.currentTimeMillis()
)

data class MoonlightPairedClient(
    val uniqueId: String,
    val name: String,
    val clientIp: String = "",
    val pairedAtMs: Long = System.currentTimeMillis()
)

data class MoonlightHostState(
    val isRunning: Boolean = false,
    val isStreamingVideo: Boolean = false,
    val isStreamingAudio: Boolean = false,
    val config: MoonlightHostConfig = MoonlightHostConfig(),
    val lanIp: String = "0.0.0.0",
    val pinCode: String = "0000",
    val pendingPairRequest: MoonlightPendingPairRequest? = null,
    val armedPinCode: String? = null,
    val pairingFeedback: String? = null,
    val pairedClients: List<MoonlightPairedClient> = emptyList(),
    val pairedClientsCount: Int = 0,
    val activeClientIp: String? = null,
    val activeClientVideoPort: Int = 47998,
    val encodedFrames: Long = 0L,
    val rtpPacketsSent: Long = 0L,
    val rtpPacketsFailed: Long = 0L,
    val activeFps: Int = 0,
    val inputBackendLabel: String = "View-Only",
    val mdnsAdvertised: Boolean = false,
    val statusDetail: String = "Stopped",
    val lastError: String? = null
)

/**
 * Embedded Sunshine / GameStream-compatible Moonlight Host server for Android.
 *
 * - Advertises `_nvstream._tcp.` via Android NsdManager for Moonlight client auto-discovery.
 * - Serves GameStream HTTP (`47989`) & TLS HTTPS (`47984`) endpoints (`/serverinfo`, `/pair`,
 *   `/applist`, `/launch`, `/resume`, `/cancel`) using a generated self-signed X.509 certificate.
 * - Negotiates RTSP (`48010`) streams (`OPTIONS`, `DESCRIBE`, `SETUP`, `ANNOUNCE`, `PLAY`, `TEARDOWN`).
 * - Captures the Android screen via `MediaProjection` -> `VirtualDisplay` -> hardware H.264
 *   `MediaCodec` and streams RFC 6184 RTP/UDP video packets to the connected client.
 * - Dispatches remote input control datagrams (`47999`) through DockLink's local privileged
 *   bridge (`ShizukuBridge`: Embedded Local ADB or External Shizuku). If neither is active,
 *   runs honestly in View-Only mode without faking input success.
 */
class MoonlightHostServer(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()
    private val hostUniqueId: String = UUID.nameUUIDFromBytes(
        ("docklink-sunshine-host-${Build.FINGERPRINT}").toByteArray(Charsets.UTF_8)
    ).toString().uppercase(Locale.US)

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val hostMacAddress: String = run {
        val digest = sha256(hostUniqueId.toByteArray(Charsets.UTF_8))
        val b0 = (digest[0].toInt() and 0xFE) or 0x02 // locally administered unicast MAC
        "%02X:%02X:%02X:%02X:%02X:%02X".format(
            Locale.US,
            b0,
            digest[1].toInt() and 0xFF,
            digest[2].toInt() and 0xFF,
            digest[3].toInt() and 0xFF,
            digest[4].toInt() and 0xFF,
            digest[5].toInt() and 0xFF
        )
    }

    private data class PairPinSubmission(
        val pin: String,
        val clientName: String = "",
        val submittedAtMs: Long = System.currentTimeMillis()
    )

    private data class PendingPinWaiter(
        val request: MoonlightPendingPairRequest,
        val deferred: CompletableDeferred<PairPinSubmission?>
    )

    private data class PairSession(
        val aesKey: ByteArray,
        val clientIp: String,
        val clientName: String,
        val serverChallenge: ByteArray = ByteArray(16),
        val serverSecret: ByteArray = ByteArray(16)
    )

    private val pairedClients = ConcurrentHashMap<String, MoonlightPairedClient>()
    private val pendingPairSessions = ConcurrentHashMap<String, PairSession>()
    private val pendingPinWaiters = ConcurrentHashMap<String, PendingPinWaiter>()
    private val pairLock = Any()
    private val sslLock = Any()
    @Volatile private var armedPinSubmission: PairPinSubmission? = null

    private val _state = MutableStateFlow(
        MoonlightHostState(
            lanIp = detectLanIp(),
            pinCode = generateFourDigitPin(),
            inputBackendLabel = resolveInputBackendLabel()
        )
    )
    val state: StateFlow<MoonlightHostState> = _state.asStateFlow()

    @Volatile private var httpServerSocket: ServerSocket? = null
    @Volatile private var httpsServerSocket: SSLServerSocket? = null
    @Volatile private var rtspServerSocket: ServerSocket? = null
    @Volatile private var controlSocket: DatagramSocket? = null
    @Volatile private var videoUdpSocket: DatagramSocket? = null
    @Volatile private var audioUdpSocket: DatagramSocket? = null
    @Volatile private var audioRecord: AudioRecord? = null

    @Volatile private var mediaProjection: MediaProjection? = null
    @Volatile private var virtualDisplay: VirtualDisplay? = null
    @Volatile private var mediaCodec: MediaCodec? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var projectionHandlerThread: HandlerThread? = null

    @Volatile private var nsdRegistrationListener: NsdManager.RegistrationListener? = null
    @Volatile private var activeClientAddress: InetAddress? = null
    @Volatile private var activeClientVideoPort: Int = 47998
    @Volatile private var activeClientAudioPort: Int = 48000

    @Volatile private var cachedSslContext: SSLContext? = null
    @Volatile private var hostCert: X509Certificate? = null
    @Volatile private var hostPrivateKey: PrivateKey? = null
    @Volatile private var cachedHostCertHex: String? = null

    private var encoderJob: Job? = null
    private var audioCaptureJob: Job? = null
    private val rtpAudioSeq = AtomicInteger(1)
    private val encodedFrameCounter = AtomicLong(0L)
    private val rtpPacketsSentCounter = AtomicLong(0L)
    private val rtpPacketsFailedCounter = AtomicLong(0L)
    private val ssrc = secureRandom.nextInt()
    private val audioSsrc = secureRandom.nextInt()
    private val h264Packetizer = RtpH264Packetizer(ssrc = ssrc)

    init {
        loadPersistedState()
    }

    fun updateConfig(transform: (MoonlightHostConfig) -> MoonlightHostConfig) {
        var nextConfig: MoonlightHostConfig? = null
        _state.update { current ->
            val updated = transform(current.config).let { c ->
                c.copy(
                    hostName = c.hostName.trim().take(32).ifBlank { Build.MODEL.ifBlank { "DockLink-Android" } },
                    width = c.width.coerceIn(640, 2560),
                    height = c.height.coerceIn(360, 1440),
                    fps = c.fps.coerceIn(24, 120),
                    bitrateMbps = c.bitrateMbps.coerceIn(2, 60)
                )
            }
            nextConfig = updated
            current.copy(config = updated)
        }
        nextConfig?.let(::persistConfig)
    }

    fun rotatePin(): String {
        val nextPin = generateFourDigitPin()
        _state.update { it.copy(pinCode = nextPin) }
        return nextPin
    }

    /**
     * Submits the 4-digit PIN displayed on a remote Moonlight client.
     * - If a Moonlight client is currently waiting on `/pair?phrase=getservercert`, unlocks it immediately.
     * - Otherwise arms the PIN for 90 seconds so the next incoming pairing request completes immediately.
     */
    fun submitPairingPin(pin: String, clientName: String = ""): Boolean {
        val cleanPin = pin.filter(Char::isDigit)
        if (cleanPin.length != 4) {
            _state.update { it.copy(pairingFeedback = "Enter a 4-digit PIN from Moonlight") }
            return false
        }
        val cleanName = clientName.trim().take(40)
        val submission = PairPinSubmission(pin = cleanPin, clientName = cleanName)

        var resolvedWaiter: PendingPinWaiter? = null
        synchronized(pairLock) {
            val activeKey = _state.value.pendingPairRequest?.uniqueId
            resolvedWaiter = (activeKey?.let { pendingPinWaiters.remove(it) })
                ?: pendingPinWaiters.entries.firstOrNull()?.let { pendingPinWaiters.remove(it.key) }
            if (resolvedWaiter == null) {
                armedPinSubmission = submission
            } else {
                armedPinSubmission = null
            }
        }

        val waiter = resolvedWaiter
        return if (waiter != null) {
            waiter.deferred.complete(submission)
            _state.update {
                it.copy(
                    pendingPairRequest = pendingPinWaiters.values.firstOrNull()?.request,
                    armedPinCode = null,
                    pairingFeedback = "PIN submitted for ${waiter.request.deviceName.ifBlank { waiter.request.clientIp }}…"
                )
            }
            true
        } else {
            _state.update {
                it.copy(
                    armedPinCode = cleanPin,
                    pairingFeedback = "PIN $cleanPin armed — tap this host in Moonlight on the other device"
                )
            }
            true
        }
    }

    fun cancelPendingPairing() {
        val cancelled = mutableListOf<PendingPinWaiter>()
        synchronized(pairLock) {
            armedPinSubmission = null
            cancelled.addAll(pendingPinWaiters.values)
            pendingPinWaiters.clear()
        }
        cancelled.forEach { it.deferred.complete(null) }
        _state.update {
            it.copy(
                pendingPairRequest = null,
                armedPinCode = null,
                pairingFeedback = "Pairing cancelled"
            )
        }
    }

    fun unpairClient(uniqueId: String) {
        val removed = pairedClients.remove(uniqueId)
        persistPairedClients()
        val list = pairedClientsList()
        _state.update {
            it.copy(
                pairedClients = list,
                pairedClientsCount = list.size,
                pairingFeedback = if (removed != null) "Unpaired ${removed.name}" else it.pairingFeedback
            )
        }
    }

    fun unpairAllClients() {
        pairedClients.clear()
        pendingPairSessions.clear()
        persistPairedClients()
        _state.update {
            it.copy(
                pairedClients = emptyList(),
                pairedClientsCount = 0,
                pairingFeedback = "All paired clients cleared"
            )
        }
    }

    fun refreshInputBackend() {
        _state.update { it.copy(inputBackendLabel = resolveInputBackendLabel()) }
    }

    fun start(projection: MediaProjection, configOverride: MoonlightHostConfig? = null) {
        stop()

        val cfg = configOverride ?: _state.value.config
        val lanIp = detectLanIp()
        val pin = _state.value.pinCode.takeIf { it.length == 4 && it != "0000" } ?: generateFourDigitPin()
        val backend = resolveInputBackendLabel()

        mediaProjection = projection
        encodedFrameCounter.set(0L)
        rtpPacketsSentCounter.set(0L)
        rtpPacketsFailedCounter.set(0L)

        val callbackThread = HandlerThread("MoonlightHostProjection").apply { start() }
        projectionHandlerThread = callbackThread
        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                stop()
            }
        }
        projectionCallback = callback
        runCatching { projection.registerCallback(callback, Handler(callbackThread.looper)) }

        _state.update {
            it.copy(
                isRunning = true,
                isStreamingVideo = false,
                config = cfg,
                lanIp = lanIp,
                pinCode = pin,
                encodedFrames = 0L,
                rtpPacketsSent = 0L,
                rtpPacketsFailed = 0L,
                activeFps = 0,
                inputBackendLabel = backend,
                statusDetail = "Hosting on $lanIp:${cfg.httpPort} (RTSP :${cfg.rtspPort})",
                lastError = null
            )
        }

        val httpStarted = startHttpServer(cfg)
        startHttpsServer(cfg)
        startRtspServer(cfg)
        startControlInputServer(cfg)
        registerMdnsService(cfg)

        if (!httpStarted) {
            stop()
            return
        }

        startHardwareVideoPipeline(projection, cfg)
        startInternalAudioPipeline(projection, cfg)
    }

    fun stop() {
        val wasRunning = _state.value.isRunning
        encoderJob?.cancel()
        encoderJob = null
        audioCaptureJob?.cancel()
        audioCaptureJob = null
        scope.coroutineContext.cancelChildren()

        unregisterMdnsService()

        runCatching { httpServerSocket?.close() }
        httpServerSocket = null
        runCatching { httpsServerSocket?.close() }
        httpsServerSocket = null
        runCatching { rtspServerSocket?.close() }
        rtspServerSocket = null
        runCatching { controlSocket?.close() }
        controlSocket = null
        runCatching { videoUdpSocket?.close() }
        videoUdpSocket = null
        runCatching { audioUdpSocket?.close() }
        audioUdpSocket = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching {
            mediaCodec?.stop()
            mediaCodec?.release()
        }
        mediaCodec = null

        runCatching {
            projectionCallback?.let { cb -> mediaProjection?.unregisterCallback(cb) }
            mediaProjection?.stop()
        }
        projectionCallback = null
        mediaProjection = null

        runCatching { projectionHandlerThread?.quitSafely() }
        projectionHandlerThread = null

        val cancelled = mutableListOf<PendingPinWaiter>()
        synchronized(pairLock) {
            armedPinSubmission = null
            cancelled.addAll(pendingPinWaiters.values)
            pendingPinWaiters.clear()
        }
        cancelled.forEach { it.deferred.complete(null) }
        pendingPairSessions.clear()

        activeClientAddress = null

        _state.update {
            it.copy(
                isRunning = false,
                isStreamingVideo = false,
                isStreamingAudio = false,
                pendingPairRequest = null,
                armedPinCode = null,
                activeClientIp = null,
                rtpPacketsSent = rtpPacketsSentCounter.get(),
                rtpPacketsFailed = rtpPacketsFailedCounter.get(),
                activeFps = 0,
                mdnsAdvertised = false,
                inputBackendLabel = resolveInputBackendLabel(),
                statusDetail = if (wasRunning) "Stopped" else it.statusDetail
            )
        }
    }

    private fun startHttpServer(cfg: MoonlightHostConfig): Boolean {
        return try {
            val server = ServerSocket(cfg.httpPort).apply { reuseAddress = true }
            httpServerSocket = server
            scope.launch {
                while (isActive && !server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    launch { handleHttpClient(client, cfg) }
                }
            }
            true
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    statusDetail = "HTTP port ${cfg.httpPort} bind failed",
                    lastError = e.message ?: "Unable to bind HTTP port ${cfg.httpPort}"
                )
            }
            false
        }
    }

    private fun startHttpsServer(cfg: MoonlightHostConfig) {
        scope.launch {
            runCatching {
                val sslContext = getOrBuildHostSslContext(cfg.hostName)
                val server = (sslContext.serverSocketFactory.createServerSocket(cfg.httpsPort) as SSLServerSocket).apply {
                    reuseAddress = true
                }
                httpsServerSocket = server
                while (isActive && !server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    launch { handleHttpClient(client, cfg) }
                }
            }.onFailure { err ->
                _state.update { st ->
                    if (st.lastError == null) st.copy(lastError = "HTTPS :${cfg.httpsPort}: ${err.message}")
                    else st
                }
            }
        }
    }

    private suspend fun handleHttpClient(socket: Socket, cfg: MoonlightHostConfig) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val requestLine = reader.readLine() ?: return
                // Drain headers
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }

                val parts = requestLine.split(" ")
                val rawTarget = parts.getOrNull(1) ?: "/"
                val path = rawTarget.substringBefore("?")
                val query = parseQueryParams(rawTarget.substringAfter("?", ""))
                val clientIp = s.inetAddress?.hostAddress ?: "127.0.0.1"
                val uniqueId = query["uniqueid"]?.takeIf { it.isNotBlank() } ?: clientIp

                if (path == "/pair") {
                    // Real Moonlight clients keep /pair?phrase=getservercert open until user enters PIN on host
                    s.soTimeout = 120_000
                }

                val xmlBody = when (path) {
                    "/serverinfo" -> buildServerInfoXml(cfg, uniqueId, clientIp)
                    "/pair" -> handlePairRequest(query, uniqueId, clientIp)
                    "/applist" -> buildAppListXml()
                    "/launch", "/resume" -> {
                        activeClientAddress = s.inetAddress
                        _state.update {
                            it.copy(
                                activeClientIp = clientIp,
                                statusDetail = "Client $clientIp launching desktop session"
                            )
                        }
                        """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><gamesession>1</gamesession><sessionUrl0>rtsp://${_state.value.lanIp}:${cfg.rtspPort}</sessionUrl0></root>"""
                    }
                    "/cancel" -> {
                        activeClientAddress = null
                        _state.update {
                            it.copy(
                                activeClientIp = null,
                                isStreamingVideo = false,
                                statusDetail = "Hosting on ${it.lanIp}:${cfg.httpPort} (idle)"
                            )
                        }
                        """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><cancel>1</cancel></root>"""
                    }
                    "/unpair" -> {
                        pairedClients.remove(uniqueId)
                        persistPairedClients()
                        val list = pairedClientsList()
                        _state.update {
                            it.copy(
                                pairedClients = list,
                                pairedClientsCount = list.size
                            )
                        }
                        """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                    }
                    else -> """<?xml version="1.0" encoding="utf-8"?><root status_code="404" status_message="Not Found"/>"""
                }

                val bytes = xmlBody.toByteArray(Charsets.UTF_8)
                val response = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: application/xml; charset=utf-8\r\n")
                    append("Content-Length: ${bytes.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                val out = s.getOutputStream()
                out.write(response.toByteArray(Charsets.US_ASCII))
                out.write(bytes)
                out.flush()
            }
        }
    }

    private suspend fun handlePairRequest(
        query: Map<String, String>,
        uniqueId: String,
        clientIp: String
    ): String {
        val phrase = query["phrase"]
        val salt = query["salt"]
        val clientCert = query["clientcert"]
        val clientChallenge = query["clientchallenge"]
        val serverChallengeResp = query["serverchallengeresp"]
        val clientPairingSecret = query["clientpairingsecret"]
        val pinParam = query["pin"]
        val deviceNameParam = query["devicename"]?.takeIf { it.isNotBlank() && !it.equals("roth", ignoreCase = true) }

        // Simple direct PIN verification (DockLink client fast-path)
        if (!pinParam.isNullOrBlank()) {
            val matched = pinParam.trim() == _state.value.pinCode || pinParam.trim() == armedPinSubmission?.pin
            if (matched) {
                val clientRecord = MoonlightPairedClient(
                    uniqueId = uniqueId,
                    name = deviceNameParam ?: "Moonlight ($clientIp)",
                    clientIp = clientIp
                )
                pairedClients[uniqueId] = clientRecord
                persistPairedClients()
                val list = pairedClientsList()
                _state.update {
                    it.copy(
                        pairedClients = list,
                        pairedClientsCount = list.size,
                        pinCode = generateFourDigitPin(),
                        armedPinCode = null,
                        pairingFeedback = "Paired with ${clientRecord.name}",
                        statusDetail = "Paired client ${clientRecord.name}"
                    )
                }
            }
            return """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>${if (matched) 1 else 0}</paired></root>"""
        }

        // Full 5-stage GameStream / Sunshine AES-128-ECB + SHA-256 + RSA pairing protocol
        return when {
            phrase == "getservercert" && !salt.isNullOrBlank() -> {
                val certHex = getOrGenerateHostCertPemHex()
                val saltBytes = hexToBytes(salt)
                if (saltBytes.isEmpty()) {
                    return """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                }

                // Wait for user to enter the 4-digit PIN displayed on the remote Moonlight client
                // (or consume a recently armed PIN if entered right before tapping the host)
                val now = System.currentTimeMillis()
                val reqLabel = deviceNameParam ?: "Moonlight ($clientIp)"
                var immediatePin: PairPinSubmission? = null
                var waiter: PendingPinWaiter? = null

                synchronized(pairLock) {
                    val armed = armedPinSubmission
                    if (armed != null && (now - armed.submittedAtMs) <= PIN_ARM_WINDOW_MS) {
                        immediatePin = armed
                        armedPinSubmission = null
                    } else {
                        armedPinSubmission = null
                        pendingPinWaiters.remove(uniqueId)?.deferred?.complete(null)
                        val request = MoonlightPendingPairRequest(
                            uniqueId = uniqueId,
                            clientIp = clientIp,
                            deviceName = reqLabel,
                            requestedAtMs = now
                        )
                        val deferred = CompletableDeferred<PairPinSubmission?>()
                        val entry = PendingPinWaiter(request = request, deferred = deferred)
                        pendingPinWaiters[uniqueId] = entry
                        waiter = entry
                    }
                }

                val submission = immediatePin ?: run {
                    val activeWaiter = waiter!!
                    _state.update {
                        it.copy(
                            pendingPairRequest = activeWaiter.request,
                            armedPinCode = null,
                            pairingFeedback = "Enter the 4-digit PIN shown on ${activeWaiter.request.deviceName}"
                        )
                    }
                    val awaited = withTimeoutOrNull(PAIR_WAIT_TIMEOUT_MS) {
                        activeWaiter.deferred.await()
                    }
                    synchronized(pairLock) {
                        pendingPinWaiters.remove(uniqueId)
                    }
                    if (awaited == null) {
                        _state.update {
                            it.copy(
                                pendingPairRequest = pendingPinWaiters.values.firstOrNull()?.request,
                                pairingFeedback = "Pairing timed out or cancelled"
                            )
                        }
                        return """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                    }
                    awaited
                }

                val pinBytes = submission.pin.toByteArray(Charsets.UTF_8)
                val aesKey = sha256(saltBytes, pinBytes).copyOf(16)
                val serverChallenge = ByteArray(16).also { secureRandom.nextBytes(it) }
                val serverSecret = ByteArray(16).also { secureRandom.nextBytes(it) }
                val resolvedName = submission.clientName.ifBlank { reqLabel }
                pendingPairSessions[uniqueId] = PairSession(
                    aesKey = aesKey,
                    clientIp = clientIp,
                    clientName = resolvedName,
                    serverChallenge = serverChallenge,
                    serverSecret = serverSecret
                )
                """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>1</paired><plaincert>$certHex</plaincert></root>"""
            }
            !clientChallenge.isNullOrBlank() -> {
                val session = pendingPairSessions[uniqueId]
                    ?: return """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                val encChallenge = hexToBytes(clientChallenge)
                val decChallenge = aes128EcbNoPadding(Cipher.DECRYPT_MODE, session.aesKey, encChallenge)
                val certSig = hostCert?.signature ?: ByteArray(0)
                val challengeHash = sha256(decChallenge, certSig, session.serverSecret)
                val responsePlain = ByteArray(challengeHash.size + session.serverChallenge.size)
                System.arraycopy(challengeHash, 0, responsePlain, 0, challengeHash.size)
                System.arraycopy(session.serverChallenge, 0, responsePlain, challengeHash.size, session.serverChallenge.size)
                val encryptedResp = aes128EcbNoPadding(Cipher.ENCRYPT_MODE, session.aesKey, padTo16(responsePlain))
                val respHex = encryptedResp.joinToString("") { "%02X".format(it) }
                """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>1</paired><challengeresponse>$respHex</challengeresponse></root>"""
            }
            !serverChallengeResp.isNullOrBlank() -> {
                val session = pendingPairSessions[uniqueId]
                    ?: return """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                val privKey = hostPrivateKey
                val signatureBytes = if (privKey != null) {
                    runCatching {
                        Signature.getInstance("SHA256withRSA").apply {
                            initSign(privKey)
                            update(session.serverSecret)
                        }.sign()
                    }.getOrDefault(ByteArray(256))
                } else {
                    ByteArray(256)
                }
                val pairingSecret = ByteArray(session.serverSecret.size + signatureBytes.size)
                System.arraycopy(session.serverSecret, 0, pairingSecret, 0, session.serverSecret.size)
                System.arraycopy(signatureBytes, 0, pairingSecret, session.serverSecret.size, signatureBytes.size)
                val secretHex = pairingSecret.joinToString("") { "%02X".format(it) }
                """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>1</paired><pairingsecret>$secretHex</pairingsecret></root>"""
            }
            !clientPairingSecret.isNullOrBlank() || phrase == "pairchallenge" -> {
                val session = pendingPairSessions.remove(uniqueId)
                val existing = pairedClients[uniqueId]
                val finalName = session?.clientName
                    ?: existing?.name
                    ?: deviceNameParam
                    ?: "Moonlight ($clientIp)"
                if (session != null || existing != null || !clientPairingSecret.isNullOrBlank()) {
                    pairedClients[uniqueId] = MoonlightPairedClient(
                        uniqueId = uniqueId,
                        name = finalName,
                        clientIp = session?.clientIp ?: existing?.clientIp ?: clientIp
                    )
                    persistPairedClients()
                    val list = pairedClientsList()
                    _state.update {
                        it.copy(
                            pairedClients = list,
                            pairedClientsCount = list.size,
                            pendingPairRequest = pendingPinWaiters.values.firstOrNull()?.request,
                            armedPinCode = null,
                            pairingFeedback = "Paired with $finalName",
                            statusDetail = "Paired Moonlight client ($finalName)"
                        )
                    }
                    """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>1</paired></root>"""
                } else {
                    """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
                }
            }
            else -> """<?xml version="1.0" encoding="utf-8"?><root status_code="200"><paired>0</paired></root>"""
        }
    }

    private fun buildServerInfoXml(cfg: MoonlightHostConfig, uniqueId: String, clientIp: String): String {
        val isPaired = pairedClients.containsKey(uniqueId) ||
            pairedClients.values.any { it.clientIp == clientIp && clientIp != "127.0.0.1" }
        val paired = if (isPaired) 1 else 0
        val currentGame = if (activeClientAddress != null) 1 else 0
        val serverState = if (currentGame == 1) "SUNSHINE_SERVER_BUSY" else "SUNSHINE_SERVER_FREE"
        val ip = _state.value.lanIp
        return """<?xml version="1.0" encoding="utf-8"?>
<root status_code="200">
  <hostname>${xmlEscape(cfg.hostName)}</hostname>
  <appversion>7.1.431.-1</appversion>
  <GfeVersion>3.23.0.74</GfeVersion>
  <uniqueid>$hostUniqueId</uniqueid>
  <HttpsPort>${cfg.httpsPort}</HttpsPort>
  <ExternalPort>${cfg.httpPort}</ExternalPort>
  <MaxLumaPixelsHEVC>0</MaxLumaPixelsHEVC>
  <mac>$hostMacAddress</mac>
  <LocalIP>$ip</LocalIP>
  <ServerCodecModeSupport>257</ServerCodecModeSupport>
  <SupportedDisplayMode>
    <DisplayMode>
      <Width>${cfg.width}</Width>
      <Height>${cfg.height}</Height>
      <RefreshRate>${cfg.fps}</RefreshRate>
    </DisplayMode>
  </SupportedDisplayMode>
  <PairStatus>$paired</PairStatus>
  <currentgame>$currentGame</currentgame>
  <state>$serverState</state>
</root>"""
    }

    private fun buildAppListXml(): String = """<?xml version="1.0" encoding="utf-8"?>
<root status_code="200">
  <App>
    <IsHdrSupported>0</IsHdrSupported>
    <AppTitle>Android Desktop (DockLink Host)</AppTitle>
    <ID>1</ID>
  </App>
</root>"""

    private fun startRtspServer(cfg: MoonlightHostConfig) {
        scope.launch {
            runCatching {
                val server = ServerSocket(cfg.rtspPort).apply { reuseAddress = true }
                rtspServerSocket = server
                while (isActive && !server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    launch { handleRtspClient(client, cfg) }
                }
            }.onFailure { err ->
                _state.update { st ->
                    if (st.lastError == null) st.copy(lastError = "RTSP :${cfg.rtspPort}: ${err.message}")
                    else st
                }
            }
        }
    }

    private fun handleRtspClient(socket: Socket, cfg: MoonlightHostConfig) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 30_000
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream()))
                val sessionId = (10000000 + secureRandom.nextInt(89999999)).toString()
                val clientIp = s.inetAddress?.hostAddress ?: "127.0.0.1"

                while (true) {
                    val requestLine = reader.readLine() ?: break
                    if (requestLine.isBlank()) continue
                    val tokens = requestLine.split(" ")
                    val method = tokens.getOrNull(0)?.uppercase(Locale.US) ?: break
                    val headers = mutableMapOf<String, String>()
                    var contentLength = 0
                    while (true) {
                        val h = reader.readLine() ?: break
                        if (h.isEmpty()) break
                        val idx = h.indexOf(':')
                        if (idx > 0) {
                            val k = h.substring(0, idx).trim().lowercase(Locale.US)
                            val v = h.substring(idx + 1).trim()
                            headers[k] = v
                            if (k == "content-length") contentLength = v.toIntOrNull() ?: 0
                        }
                    }
                    if (contentLength > 0) {
                        val bodyBuf = CharArray(contentLength.coerceAtMost(16384))
                        reader.read(bodyBuf, 0, bodyBuf.size)
                    }
                    val cseq = headers["cseq"] ?: "1"

                    val targetUri = tokens.getOrNull(1).orEmpty()
                    when (method) {
                        "OPTIONS" -> {
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nPublic: OPTIONS, DESCRIBE, SETUP, ANNOUNCE, PLAY, TEARDOWN\r\n\r\n")
                        }
                        "DESCRIBE" -> {
                            val sdp = buildString {
                                append("v=0\r\n")
                                append("o=DockLink 0 0 IN IP4 ${_state.value.lanIp}\r\n")
                                append("s=DockLink Moonlight Host\r\n")
                                append("t=0 0\r\n")
                                append("m=video ${cfg.videoPort} RTP/AVP 96\r\n")
                                append("a=rtpmap:96 H264/90000\r\n")
                                append("a=x-nv-video[0].clientViewportWd:${cfg.width}\r\n")
                                append("a=x-nv-video[0].clientViewportHt:${cfg.height}\r\n")
                                append("a=x-nv-video[0].maxFPS:${cfg.fps}\r\n")
                                append("m=audio ${cfg.audioPort} RTP/AVP 97\r\n")
                                append("a=rtpmap:97 L16/48000/2\r\n")
                            }
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nContent-Type: application/sdp\r\nContent-Length: ${sdp.length}\r\n\r\n$sdp")
                        }
                        "SETUP" -> {
                            val transport = headers["transport"].orEmpty()
                            val portMatch = Regex("(?:client_port|X-GS-ClientPort)=(\\d+)", RegexOption.IGNORE_CASE).find(transport)
                            val isAudioSetup = targetUri.contains("audio", ignoreCase = true)
                            if (isAudioSetup) {
                                val clientAudioPort = portMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: cfg.audioPort
                                activeClientAudioPort = clientAudioPort
                                activeClientAddress = s.inetAddress
                                writer.write(
                                    "RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nSession: $sessionId;timeout=60\r\n" +
                                        "Transport: unicast;client_port=$clientAudioPort;server_port=${cfg.audioPort}\r\n\r\n"
                                )
                            } else {
                                val clientVideoPort = portMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: cfg.videoPort
                                activeClientVideoPort = clientVideoPort
                                activeClientAddress = s.inetAddress
                                _state.update {
                                    it.copy(
                                        activeClientIp = clientIp,
                                        activeClientVideoPort = clientVideoPort,
                                        statusDetail = "RTSP negotiated with $clientIp:$clientVideoPort"
                                    )
                                }
                                writer.write(
                                    "RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nSession: $sessionId;timeout=60\r\n" +
                                        "Transport: unicast;client_port=$clientVideoPort;server_port=${cfg.videoPort}\r\n\r\n"
                                )
                            }
                        }
                        "ANNOUNCE" -> {
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nSession: $sessionId\r\n\r\n")
                        }
                        "PLAY" -> {
                            activeClientAddress = s.inetAddress
                            _state.update {
                                it.copy(
                                    isStreamingVideo = true,
                                    activeClientIp = clientIp,
                                    statusDetail = "Streaming H.264 to $clientIp:$activeClientVideoPort"
                                )
                            }
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nSession: $sessionId\r\n\r\n")
                        }
                        "TEARDOWN" -> {
                            activeClientAddress = null
                            _state.update {
                                it.copy(
                                    isStreamingVideo = false,
                                    activeClientIp = null,
                                    statusDetail = "Hosting on ${it.lanIp}:${cfg.httpPort} (idle)"
                                )
                            }
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\n\r\n")
                            writer.flush()
                            break
                        }
                        else -> {
                            writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\n\r\n")
                        }
                    }
                    writer.flush()
                }
            }
        }
    }

    private fun startHardwareVideoPipeline(projection: MediaProjection, cfg: MoonlightHostConfig) {
        encoderJob = scope.launch {
            try {
                val width = (cfg.width / 16) * 16
                val height = (cfg.height / 16) * 16
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, cfg.bitrateMbps * 1_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, cfg.fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                    }
                }

                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = codec.createInputSurface()
                codec.start()
                mediaCodec = codec

                val densityDpi = context.resources.displayMetrics.densityDpi.coerceIn(160, 480)
                virtualDisplay = projection.createVirtualDisplay(
                    "DockLinkMoonlightHost",
                    width,
                    height,
                    densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    inputSurface,
                    null,
                    null
                )

                val udp = DatagramSocket().apply { sendBufferSize = 512 * 1024 }
                videoUdpSocket = udp

                val bufferInfo = MediaCodec.BufferInfo()
                var fpsWindowStart = System.currentTimeMillis()
                var fpsCounter = 0

                while (isActive) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 20_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val nalData = ByteArray(bufferInfo.size)
                            outBuf.get(nalData)

                            val targetAddr = activeClientAddress
                            if (targetAddr != null) {
                                sendRtpH264Payload(
                                    udp = udp,
                                    target = targetAddr,
                                    port = activeClientVideoPort,
                                    payload = nalData,
                                    ptsUs = bufferInfo.presentationTimeUs
                                )
                            }

                            val total = encodedFrameCounter.incrementAndGet()
                            fpsCounter++
                            val now = System.currentTimeMillis()
                            if (now - fpsWindowStart >= 1000L) {
                                val measuredFps = fpsCounter
                                fpsCounter = 0
                                fpsWindowStart = now
                                _state.update {
                                    it.copy(
                                        encodedFrames = total,
                                        rtpPacketsSent = rtpPacketsSentCounter.get(),
                                        rtpPacketsFailed = rtpPacketsFailedCounter.get(),
                                        activeFps = measuredFps,
                                        inputBackendLabel = resolveInputBackendLabel()
                                    )
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.update {
                        it.copy(
                            statusDetail = "Encoder error",
                            lastError = e.message ?: "H.264 hardware encoder failed"
                        )
                    }
                }
            }
        }
    }

    private fun sendRtpH264Payload(
        udp: DatagramSocket,
        target: InetAddress,
        port: Int,
        payload: ByteArray,
        ptsUs: Long
    ) {
        val packets = h264Packetizer.packetizeAnnexB(payload, ptsUs)
        for (packet in packets) {
            runCatching {
                udp.send(DatagramPacket(packet, packet.size, target, port))
            }.onSuccess {
                rtpPacketsSentCounter.incrementAndGet()
            }.onFailure {
                rtpPacketsFailedCounter.incrementAndGet()
            }
        }
    }

    /**
     * Captures Android internal media/game audio on API 29+ via [AudioPlaybackCaptureConfiguration]
     * (when RECORD_AUDIO is granted) and streams 48kHz stereo 16-bit PCM over RTP/UDP (PT 97).
     */
    @SuppressLint("MissingPermission")
    private fun startInternalAudioPipeline(projection: MediaProjection, cfg: MoonlightHostConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        audioCaptureJob = scope.launch {
            runCatching {
                val sampleRate = 48_000
                val captureCfg = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val audioFormat = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(3840)

                val recorder = AudioRecord.Builder()
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(minBuf * 2)
                    .setAudioPlaybackCaptureConfig(captureCfg)
                    .build()
                audioRecord = recorder

                val udp = DatagramSocket()
                audioUdpSocket = udp
                recorder.startRecording()
                _state.update { it.copy(isStreamingAudio = true) }

                // 5ms stereo 48kHz PCM frame = 240 samples * 4 bytes = 960 bytes (fits cleanly in 1 MTU)
                val pcmChunk = ByteArray(960)
                var sampleTimestamp = 0
                while (isActive) {
                    val read = recorder.read(pcmChunk, 0, pcmChunk.size)
                    if (read <= 0) continue
                    val target = activeClientAddress
                    if (target != null) {
                        val packet = ByteArray(12 + read)
                        val bb = ByteBuffer.wrap(packet)
                        bb.put(0x80.toByte())
                        bb.put(97.toByte()) // PT 97 = 48kHz stereo 16-bit PCM
                        bb.putShort((rtpAudioSeq.getAndIncrement() and 0xFFFF).toShort())
                        bb.putInt(sampleTimestamp)
                        bb.putInt(audioSsrc)
                        System.arraycopy(pcmChunk, 0, packet, 12, read)
                        runCatching {
                            udp.send(DatagramPacket(packet, packet.size, target, activeClientAudioPort))
                        }.onSuccess {
                            rtpPacketsSentCounter.incrementAndGet()
                        }.onFailure {
                            rtpPacketsFailedCounter.incrementAndGet()
                        }
                    }
                    sampleTimestamp += (read / 4)
                }
            }
        }
    }

    /**
     * Listens for remote input/control datagrams on `controlPort` (JSON or binary ENet/DockLink
     * control frames) and executes them through DockLink's local privileged bridge (`ShizukuBridge`).
     */
    private fun startControlInputServer(cfg: MoonlightHostConfig) {
        scope.launch {
            runCatching {
                val sock = DatagramSocket(cfg.controlPort).apply { reuseAddress = true }
                controlSocket = sock
                val buf = ByteArray(2048)
                while (isActive && !sock.isClosed) {
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val raw = String(pkt.data, pkt.offset, pkt.length, Charsets.UTF_8).trim()
                    if (raw.startsWith("{")) {
                        handleJsonInputCommand(raw)
                    } else if (pkt.length >= 6) {
                        handleBinaryInputDatagram(pkt.data, pkt.offset, pkt.length)
                    }
                }
            }
        }
    }

    private suspend fun handleBinaryInputDatagram(data: ByteArray, offset: Int, length: Int) {
        if (!shizukuBridge.refreshStatus().isReady) {
            refreshInputBackend()
            return
        }
        // Check for embedded UTF-8 command payload inside ENet reliable action packets ("Mouse ...", "Key ...", "Text: ...")
        val ascii = String(data, offset, length, Charsets.UTF_8)
        val idxKey = ascii.indexOf("keyevent ")
        if (idxKey >= 0) {
            val code = ascii.substring(idxKey + 9).trim().takeWhile(Char::isDigit).toIntOrNull()
            if (code != null) shizukuBridge.injectKeyEvent(code)
            return
        }
        val idxText = ascii.indexOf("Text: ")
        if (idxText >= 0) {
            val txt = ascii.substring(idxText + 6).trim().take(120)
            if (txt.isNotBlank()) shizukuBridge.injectText(txt)
        }
    }

    private suspend fun handleJsonInputCommand(rawJson: String) {
        if (!shizukuBridge.refreshStatus().isReady) {
            refreshInputBackend()
            return
        }
        runCatching {
            val obj = JSONObject(rawJson)
            when (obj.optString("type").lowercase(Locale.US)) {
                "tap" -> shizukuBridge.injectTap(obj.optInt("x"), obj.optInt("y"))
                "swipe" -> shizukuBridge.injectSwipe(
                    obj.optInt("x1"),
                    obj.optInt("y1"),
                    obj.optInt("x2"),
                    obj.optInt("y2"),
                    obj.optInt("durationMs", 80)
                )
                "motion" -> shizukuBridge.injectMotionEvent(
                    obj.optString("action", "DOWN"),
                    obj.optInt("x"),
                    obj.optInt("y")
                )
                "key" -> shizukuBridge.injectKeyEvent(obj.optInt("keyCode"))
                "text" -> {
                    val text = obj.optString("text")
                    if (text.isNotBlank()) shizukuBridge.injectText(text)
                }
            }
        }
    }

    private fun registerMdnsService(cfg: MoonlightHostConfig) {
        runCatching {
            val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            val info = NsdServiceInfo().apply {
                serviceName = cfg.hostName.take(32)
                serviceType = "_nvstream._tcp."
                port = cfg.httpPort
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                    _state.update { it.copy(mdnsAdvertised = true) }
                }
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    _state.update { it.copy(mdnsAdvertised = false) }
                }
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                    _state.update { it.copy(mdnsAdvertised = false) }
                }
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            nsdRegistrationListener = listener
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterMdnsService() {
        val listener = nsdRegistrationListener ?: return
        nsdRegistrationListener = null
        runCatching {
            val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            nsd?.unregisterService(listener)
        }
    }

    private fun getOrBuildHostSslContext(hostName: String): SSLContext = synchronized(sslLock) {
        cachedSslContext?.let { return it }
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val keyPair = kpg.generateKeyPair()
        val now = System.currentTimeMillis()
        val cert = SelfSignedX509Generator.generate(
            keyPair = keyPair,
            serialNumber = BigInteger(64, secureRandom),
            notBefore = Date(now - 86_400_000L),
            notAfter = Date(now + 3650L * 86_400_000L),
            rdns = listOf("CN" to hostName.ifBlank { "DockLink-Host" }, "O" to "DockLink")
        )
        hostCert = cert
        hostPrivateKey = keyPair.private
        val pem = buildString {
            append("-----BEGIN CERTIFICATE-----\n")
            val b64 = android.util.Base64.encodeToString(cert.encoded, android.util.Base64.NO_WRAP)
            b64.chunked(64).forEach { append(it).append('\n') }
            append("-----END CERTIFICATE-----\n")
        }
        cachedHostCertHex = pem.toByteArray(Charsets.US_ASCII).joinToString("") { "%02X".format(it) }

        val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setKeyEntry("host", keyPair.private, charArrayOf(), arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(ks, charArrayOf())
        }
        val ctx = SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, null, secureRandom)
        }
        cachedSslContext = ctx
        ctx
    }

    private fun getOrGenerateHostCertPemHex(): String = synchronized(sslLock) {
        cachedHostCertHex?.let { return it }
        getOrBuildHostSslContext(_state.value.config.hostName)
        return cachedHostCertHex.orEmpty()
    }

    private fun pairedClientsList(): List<MoonlightPairedClient> =
        pairedClients.values.sortedByDescending { it.pairedAtMs }

    private fun loadPersistedState() {
        runCatching {
            val savedName = prefs.getString(KEY_HOST_NAME, null)?.takeIf { it.isNotBlank() }
            val savedWidth = prefs.getInt(KEY_WIDTH, 1280).coerceIn(640, 2560)
            val savedHeight = prefs.getInt(KEY_HEIGHT, 720).coerceIn(360, 1440)
            val savedFps = prefs.getInt(KEY_FPS, 60).coerceIn(24, 120)
            val savedBitrate = prefs.getInt(KEY_BITRATE, 12).coerceIn(2, 60)

            val rawClients = prefs.getString(KEY_PAIRED_CLIENTS, null)
            if (!rawClients.isNullOrBlank()) {
                val arr = JSONArray(rawClients)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("uniqueId").takeIf { it.isNotBlank() } ?: continue
                    pairedClients[uid] = MoonlightPairedClient(
                        uniqueId = uid,
                        name = obj.optString("name", uid).ifBlank { uid },
                        clientIp = obj.optString("clientIp", ""),
                        pairedAtMs = obj.optLong("pairedAtMs", System.currentTimeMillis())
                    )
                }
            }
            val list = pairedClientsList()
            _state.update { current ->
                current.copy(
                    config = current.config.copy(
                        hostName = savedName ?: current.config.hostName,
                        width = savedWidth,
                        height = savedHeight,
                        fps = savedFps,
                        bitrateMbps = savedBitrate
                    ),
                    pairedClients = list,
                    pairedClientsCount = list.size
                )
            }
        }
    }

    private fun persistConfig(cfg: MoonlightHostConfig) {
        runCatching {
            prefs.edit()
                .putString(KEY_HOST_NAME, cfg.hostName)
                .putInt(KEY_WIDTH, cfg.width)
                .putInt(KEY_HEIGHT, cfg.height)
                .putInt(KEY_FPS, cfg.fps)
                .putInt(KEY_BITRATE, cfg.bitrateMbps)
                .apply()
        }
    }

    private fun persistPairedClients() {
        runCatching {
            val arr = JSONArray()
            pairedClientsList().forEach { client ->
                arr.put(
                    JSONObject()
                        .put("uniqueId", client.uniqueId)
                        .put("name", client.name)
                        .put("clientIp", client.clientIp)
                        .put("pairedAtMs", client.pairedAtMs)
                )
            }
            prefs.edit().putString(KEY_PAIRED_CLIENTS, arr.toString()).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "docklink_moonlight_host"
        private const val KEY_HOST_NAME = "host_name"
        private const val KEY_WIDTH = "width"
        private const val KEY_HEIGHT = "height"
        private const val KEY_FPS = "fps"
        private const val KEY_BITRATE = "bitrate"
        private const val KEY_PAIRED_CLIENTS = "paired_clients"
        private const val PAIR_WAIT_TIMEOUT_MS = 90_000L
        private const val PIN_ARM_WINDOW_MS = 90_000L
    }

    private fun sha256(vararg chunks: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        chunks.forEach { md.update(it) }
        return md.digest()
    }

    private fun padTo16(data: ByteArray): ByteArray {
        val rem = data.size % 16
        return if (rem == 0) data else data.copyOf(data.size + (16 - rem))
    }

    private fun aes128EcbNoPadding(mode: Int, key16: ByteArray, data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(mode, SecretKeySpec(key16, "AES"))
        return cipher.doFinal(data)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.filter { !it.isWhitespace() }
        if (clean.length % 2 != 0) return ByteArray(0)
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun resolveInputBackendLabel(): String {
        val st = shizukuBridge.status.value
        return when {
            st.isExternalShizukuReady -> "Input: External Shizuku"
            st.embeddedAdbConnected -> "Input: Embedded Local ADB"
            else -> "View-Only (Connect Embedded ADB/Shizuku for remote input)"
        }
    }

    private fun generateFourDigitPin(): String =
        String.format(Locale.US, "%04d", secureRandom.nextInt(10_000))

    private fun detectLanIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress
                        if (!ip.isNullOrBlank()) return ip
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        query.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
                val v = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
                map[k.lowercase(Locale.US)] = v
            }
        }
        return map
    }

    private fun xmlEscape(value: String): String =
        value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
