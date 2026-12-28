package com.example.core.rdp

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.core.network.NetworkEndpointUtils
import com.freerdp.freerdpcore.services.LibFreeRDP
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Pure-Kotlin Windows RD (MS-RDPBCGR / NLA CredSSP / TLS / Fast-Path) session client
 * with live Bitmap framebuffer rendering and pointer/keyboard injection.
 * Also reports LibFreeRDP optional JNI availability separately via [isNativeAvailable].
 */
class FreeRdpSessionClient(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val knownHostsPrefs by lazy {
        context.getSharedPreferences(PREFS_RDP_KNOWN_HOSTS, Context.MODE_PRIVATE)
    }

    fun clearKnownHostFingerprint(rawHost: String, port: Int = 3389) {
        val (host, resolvedPort) = parseHostPort(rawHost, port)
        if (host.isBlank()) return
        knownHostsPrefs.edit().remove(hostKey(host, resolvedPort)).apply()
    }

    private fun hostKey(host: String, port: Int): String = "${host.trim().lowercase()}:$port"

    private val _state = MutableStateFlow(FreeRdpSessionState())
    val state: StateFlow<FreeRdpSessionState> = _state.asStateFlow()

    private val _framebuffer = MutableStateFlow<Bitmap?>(null)
    val framebuffer: StateFlow<Bitmap?> = _framebuffer.asStateFlow()

    data class Login(
        val host: String,
        val port: Int,
        val config: FreeRdpConfig,
        val fingerprint: String? = null
    )

    private val pending = MutableStateFlow<Login?>(null)
    val login = pending.asStateFlow()

    private val socketLock = Any()
    private val outputLock = Any()
    @Volatile private var activeSocket: Socket? = null
    @Volatile private var activeOut: OutputStream? = null
    @Volatile private var inputReady: Boolean = false
    @Volatile private var desktopWidth: Int = 1280
    @Volatile private var desktopHeight: Int = 720
    @Volatile private var cursorX: Int = 640
    @Volatile private var cursorY: Int = 360
    @Volatile private var leftMouseDown: Boolean = false

    private var connectJob: Job? = null
    private var probeJob: Job? = null
    private val connectGen = AtomicLong(0L)
    private val probeGen = AtomicLong(0L)

    fun isNativeAvailable(): Boolean = LibFreeRDP.isNativeAvailable()

    fun isBuiltInProtocolAvailable(): Boolean = true

    fun isInputReady(): Boolean = inputReady && state.value.isConnected && activeSocket?.isClosed == false

    fun probeHost(
        rawHost: String,
        config: FreeRdpConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        if (state.value.isConnected || state.value.isConnecting) return
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a Windows RD host IP or hostname") }
            return
        }
        probeJob?.cancel()
        val gen = probeGen.incrementAndGet()
        _state.update {
            it.copy(
                isProbing = true,
                endpoint = "$host:$port",
                routeLabel = routeLabel,
                error = null,
                statusDetail = "Probing RDP $host:$port…"
            )
        }
        probeJob = scope.launch {
            try {
                val res = performX224Handshake(host, port, config.securityMode.requestedProtocols)
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != probeGen.get()) return@launch
                res.onSuccess { info ->
                    _state.update {
                        it.copy(
                            isProbing = false,
                            negotiatedProtocol = info.protocolLabel,
                            latencyMs = info.latencyMs,
                            statusDetail = "RDP Ready · ${info.protocolLabel} · ${info.latencyMs}ms",
                            error = null
                        )
                    }
                    onLog("FreeRDP probe OK: $host:$port (${info.protocolLabel}, ${info.latencyMs}ms)")
                }.onFailure { err ->
                    _state.update {
                        it.copy(
                            isProbing = false,
                            latencyMs = null,
                            statusDetail = "Unreachable",
                            error = err.message ?: "Unable to reach Windows RD host"
                        )
                    }
                    onLog("FreeRDP probe failed: $host:$port (${err.message})")
                }
            } catch (ce: CancellationException) {
                if (gen == probeGen.get()) {
                    _state.update { it.copy(isProbing = false) }
                }
                throw ce
            }
        }
    }

    fun connect(
        rawHost: String,
        config: FreeRdpConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a Windows RD host IP or hostname") }
            return
        }
        probeGen.incrementAndGet()
        probeJob?.cancel()
        val endpoint = if (':' in host) "[$host]:$port" else "$host:$port"
        val user = config.username.trim()
        val pw = config.password
        val needsPrompt = user.isBlank() || (config.securityMode != RdpSecurityMode.TLS && pw.isEmpty())
        if (needsPrompt) {
            _state.value = FreeRdpSessionState(
                isConnecting = true,
                isNativeAvailable = isNativeAvailable(),
                endpoint = endpoint,
                routeLabel = routeLabel,
                needsCredentials = true,
                statusDetail = "Sign in to $endpoint"
            )
            pending.value = Login(host, port, config.copy(password = ""))
            onLog("RDP sign-in required for $endpoint")
            return
        }
        val savedFp = knownHostsPrefs.getString(hostKey(host, port), null)
        startPureKotlinRdpSession(
            host = host,
            port = port,
            endpoint = endpoint,
            config = config,
            username = user,
            domain = config.domain.trim(),
            password = pw,
            trustedFingerprint = if (config.ignoreCertErrors) "*" else savedFp,
            explicitUserTrust = false,
            routeLabel = routeLabel,
            onLog = onLog
        )
    }

    fun signIn(
        request: Login,
        username: String,
        domain: String,
        password: String,
        onLog: (String) -> Unit = {}
    ) {
        val cleanUser = username.trim()
        if (cleanUser.isBlank()) return
        pending.value = null
        val endpoint = if (':' in request.host) "[${request.host}]:${request.port}" else "${request.host}:${request.port}"
        val savedFp = knownHostsPrefs.getString(hostKey(request.host, request.port), null)
        val trustedFp = request.fingerprint ?: if (request.config.ignoreCertErrors) "*" else savedFp
        startPureKotlinRdpSession(
            host = request.host,
            port = request.port,
            endpoint = endpoint,
            config = request.config.copy(username = cleanUser, domain = domain.trim(), password = password),
            username = cleanUser,
            domain = domain.trim(),
            password = password,
            trustedFingerprint = trustedFp,
            explicitUserTrust = request.fingerprint != null,
            routeLabel = _state.value.routeLabel,
            onLog = onLog
        )
    }

    private fun startPureKotlinRdpSession(
        host: String,
        port: Int,
        endpoint: String,
        config: FreeRdpConfig,
        username: String,
        domain: String,
        password: String,
        trustedFingerprint: String?,
        explicitUserTrust: Boolean = false,
        routeLabel: String,
        onLog: (String) -> Unit
    ) {
        val gen = connectGen.incrementAndGet()
        connectJob?.cancel()
        val targetW = 1280
        val targetH = 720
        val bpp = config.colorDepth.bpp.let { if (it == 16 || it == 24 || it == 32) it else 16 }

        _state.value = FreeRdpSessionState(
            isConnecting = true,
            isConnected = false,
            isNativeAvailable = isNativeAvailable(),
            endpoint = endpoint,
            routeLabel = routeLabel,
            needsCredentials = false,
            statusDetail = "Connecting RDP $endpoint…",
            error = null
        )

        connectJob = scope.launch {
            val framebuffer = RdpFramebuffer(targetW, targetH)
            try {
                val startTime = System.currentTimeMillis()
                val tcpSocket = Socket()
                synchronized(socketLock) {
                    if (gen != connectGen.get()) {
                        runCatching { tcpSocket.close() }
                        return@launch
                    }
                    runCatching { activeSocket?.close() }
                    activeSocket = tcpSocket
                }
                tcpSocket.tcpNoDelay = true
                tcpSocket.soTimeout = 12_000
                tcpSocket.connect(InetSocketAddress(host, port), 5_000)

                val tcpIn = BufferedInputStream(tcpSocket.getInputStream())
                val tcpOut = tcpSocket.getOutputStream()

                // 1. X.224 Connection Request & Confirm
                val reqProtocols = when (config.securityMode) {
                    RdpSecurityMode.RDP -> RdpWireCodec.PROTO_SSL or RdpWireCodec.PROTO_HYBRID
                    else -> config.securityMode.requestedProtocols
                }
                tcpOut.write(RdpWireCodec.buildX224ConnectionRequest(reqProtocols))
                tcpOut.flush()

                val confirmPdu = RdpWireCodec.readNextPdu(tcpIn) as? RdpWireCodec.IncomingPdu.Tpkt
                    ?: throw IllegalStateException("Unexpected Fast-Path packet before X.224 confirm")
                val (_, selectedProto) = RdpWireCodec.parseX224ConnectionConfirm(confirmPdu.payload)
                val protoLabel = when {
                    (selectedProto and RdpWireCodec.PROTO_HYBRID) != 0 -> "NLA (CredSSP)"
                    (selectedProto and RdpWireCodec.PROTO_SSL) != 0 -> "TLS"
                    else -> "Standard RDP"
                }
                if (selectedProto == RdpWireCodec.PROTO_RDP) {
                    throw IllegalStateException("Host uses legacy RDP encryption; enable TLS or NLA on the Windows/xrdp host")
                }

                // 2. Upgrade socket to TLS and capture server leaf certificate
                val capturedCerts = arrayOfNulls<X509Certificate>(1)
                val sslCtx = SSLContext.getInstance("TLS")
                sslCtx.init(
                    null,
                    arrayOf<TrustManager>(object : X509TrustManager {
                        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
                        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {
                            if (!chain.isNullOrEmpty()) capturedCerts[0] = chain[0]
                        }
                        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                    }),
                    SecureRandom()
                )
                val sslSocket = sslCtx.socketFactory.createSocket(tcpSocket, host, port, true) as SSLSocket
                sslSocket.soTimeout = 12_000
                sslSocket.startHandshake()

                synchronized(socketLock) {
                    if (gen != connectGen.get()) {
                        runCatching { sslSocket.close() }
                        return@launch
                    }
                    activeSocket = sslSocket
                }

                val leafCert = capturedCerts[0]
                    ?: (sslSocket.session.peerCertificates.firstOrNull() as? X509Certificate)
                    ?: throw IllegalStateException("Server presented no X.509 certificate")
                val certFingerprint = computeSha256Fingerprint(leafCert.encoded)
                val key = hostKey(host, port)
                val savedFp = knownHostsPrefs.getString(key, null)
                if (!config.ignoreCertErrors) {
                    when {
                        explicitUserTrust && trustedFingerprint == certFingerprint -> {
                            knownHostsPrefs.edit().putString(key, certFingerprint).apply()
                            onLog("RDP TLS TOFU pinned for $endpoint ($certFingerprint)")
                        }
                        savedFp != null && savedFp == certFingerprint -> {
                            onLog("RDP TLS TOFU verified for $endpoint")
                        }
                        else -> {
                            val isMismatch = savedFp != null && savedFp != certFingerprint
                            closeActiveSocket()
                            if (gen == connectGen.get()) {
                                pending.value = Login(
                                    host = host,
                                    port = port,
                                    config = config.copy(username = username, domain = domain, password = ""),
                                    fingerprint = certFingerprint
                                )
                                _state.update {
                                    it.copy(
                                        isConnecting = true,
                                        isConnected = false,
                                        pendingFingerprint = certFingerprint,
                                        statusDetail = if (isMismatch) {
                                            "WARNING: Host certificate changed!"
                                        } else {
                                            "Verify new server certificate (TOFU)"
                                        },
                                        error = if (isMismatch) {
                                            "Certificate mismatch for $endpoint (pinned ${savedFp.take(17)}…, got ${certFingerprint.take(17)}…). Sign in again only if you trust this certificate."
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                            onLog(
                                if (isMismatch) "RDP TLS WARNING: certificate changed for $endpoint"
                                else "RDP TLS TOFU prompt for new host $endpoint"
                            )
                            return@launch
                        }
                    }
                }

                val inp = BufferedInputStream(sslSocket.getInputStream())
                val out = sslSocket.getOutputStream()
                synchronized(outputLock) { activeOut = out }

                // 3. If CredSSP / NLA negotiated, run MS-CSSP NTLMv2 authentication
                if ((selectedProto and RdpWireCodec.PROTO_HYBRID) != 0) {
                    _state.update { it.copy(statusDetail = "Authenticating (NLA / NTLMv2)…") }
                    val pubKeyBytes = RdpNtlmCredSsp.extractPublicKeyBitStringBytes(leafCert.publicKey)
                    performCredSspNla(
                        inp = inp,
                        out = out,
                        serverPubKeyBytes = pubKeyBytes,
                        username = username,
                        domain = domain,
                        password = password
                    )
                }

                val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                _state.update {
                    it.copy(
                        negotiatedProtocol = protoLabel,
                        latencyMs = latency,
                        statusDetail = "Negotiating RDP session…"
                    )
                }

                // 4. MCS Connect-Initial -> Connect-Response
                out.write(RdpWireCodec.buildMcsConnectInitial(targetW, targetH, bpp, selectedProto))
                out.flush()
                val mcsConnectResp = RdpWireCodec.readNextPdu(inp) as? RdpWireCodec.IncomingPdu.Tpkt
                    ?: throw IllegalStateException("Expected MCS Connect-Response")
                if (mcsConnectResp.payload.size < 6) {
                    throw IllegalStateException("Truncated MCS Connect-Response")
                }

                // 5. MCS Erect Domain + Attach User
                out.write(RdpWireCodec.buildMcsErectDomain())
                out.write(RdpWireCodec.buildMcsAttachUserRequest())
                out.flush()
                val attachConfirm = RdpWireCodec.readNextPdu(inp) as? RdpWireCodec.IncomingPdu.Tpkt
                    ?: throw IllegalStateException("Expected MCS AttachUserConfirm")
                val userId = RdpWireCodec.parseMcsAttachUserConfirm(attachConfirm.payload)

                // 6. Join user channel + global channel (1003)
                out.write(RdpWireCodec.buildMcsChannelJoinRequest(userId, userId))
                out.flush()
                RdpWireCodec.readNextPdu(inp) // ChannelJoinConfirm(userId)

                out.write(RdpWireCodec.buildMcsChannelJoinRequest(userId, RdpWireCodec.MCS_GLOBAL_CHANNEL))
                out.flush()
                RdpWireCodec.readNextPdu(inp) // ChannelJoinConfirm(1003)

                // 7. Send Client Info PDU (disable general MPPC compression so bitmaps use pure RLE)
                out.write(
                    RdpWireCodec.buildClientInfoPdu(
                        userId = userId,
                        domain = domain,
                        username = username,
                        password = password,
                        compress = false
                    )
                )
                out.flush()

                // 8. License phase & Capability Demand Active negotiation
                var shareId = 0
                var gotDemandActive = false
                var attempts = 0
                while (!gotDemandActive && attempts < 24 && gen == connectGen.get()) {
                    attempts++
                    val nextPdu = RdpWireCodec.readNextPdu(inp)
                    if (nextPdu is RdpWireCodec.IncomingPdu.Tpkt) {
                        val rdpPayload = RdpWireCodec.extractMcsSendDataPayload(nextPdu.payload)
                        if (rdpPayload != null) {
                            val header = RdpWireCodec.parseShareControlHeader(rdpPayload)
                            if (header != null && header.first == 0x01) { // PDUTYPE_DEMANDACTIVEPDU
                                shareId = header.second
                                gotDemandActive = true
                            }
                        }
                    }
                }
                if (!gotDemandActive) {
                    throw IllegalStateException("Timed out waiting for RDP Demand Active capabilities")
                }

                // 9. Confirm Active + Connection Finalization
                out.write(RdpWireCodec.buildConfirmActivePdu(userId, shareId, targetW, targetH, bpp))
                out.write(RdpWireCodec.buildSynchronizePdu(userId, shareId))
                out.write(RdpWireCodec.buildControlPdu(userId, shareId, action = 4)) // Cooperate
                out.write(RdpWireCodec.buildControlPdu(userId, shareId, action = 1)) // Request Control
                out.write(RdpWireCodec.buildFontListPdu(userId, shareId))
                out.flush()

                desktopWidth = targetW
                desktopHeight = targetH
                cursorX = targetW / 2
                cursorY = targetH / 2
                inputReady = true

                // Publish initial desktop surface immediately so viewport switches live
                _framebuffer.value = Bitmap.createBitmap(
                    framebuffer.snapshot(),
                    framebuffer.width,
                    framebuffer.height,
                    Bitmap.Config.ARGB_8888
                )

                _state.value = FreeRdpSessionState(
                    isConnecting = false,
                    isConnected = true,
                    isNativeAvailable = true,
                    endpoint = endpoint,
                    routeLabel = routeLabel,
                    negotiatedProtocol = protoLabel,
                    latencyMs = latency,
                    needsCredentials = false,
                    framebufferWidth = targetW,
                    framebufferHeight = targetH,
                    statusDetail = "Connected · $protoLabel · ${targetW}x${targetH} · ${bpp}bpp",
                    error = null
                )
                onLog("RDP connected to $endpoint ($protoLabel, ${latency}ms, ${targetW}x${targetH})")

                // 10. Active framebuffer update & PDU read loop
                sslSocket.soTimeout = 0
                var totalFrames = 0L
                var fpsWindowStart = System.currentTimeMillis()
                var framesInWindow = 0
                while (gen == connectGen.get() && !sslSocket.isClosed) {
                    val pdu = RdpWireCodec.readNextPdu(inp)
                    val rects = when (pdu) {
                        is RdpWireCodec.IncomingPdu.FastPath -> RdpWireCodec.parseFastPathBitmapUpdates(pdu.payload)
                        is RdpWireCodec.IncomingPdu.Tpkt -> {
                            val rdpPayload = RdpWireCodec.extractMcsSendDataPayload(pdu.payload)
                            if (rdpPayload != null) {
                                val hdr = RdpWireCodec.parseShareControlHeader(rdpPayload)
                                when (hdr?.first) {
                                    0x01 -> { // Re-negotiation Demand Active
                                        shareId = hdr.second
                                        synchronized(outputLock) {
                                            activeOut?.apply {
                                                write(RdpWireCodec.buildConfirmActivePdu(userId, shareId, desktopWidth, desktopHeight, bpp))
                                                write(RdpWireCodec.buildSynchronizePdu(userId, shareId))
                                                write(RdpWireCodec.buildControlPdu(userId, shareId, 4))
                                                write(RdpWireCodec.buildControlPdu(userId, shareId, 1))
                                                write(RdpWireCodec.buildFontListPdu(userId, shareId))
                                                flush()
                                            }
                                        }
                                        emptyList()
                                    }
                                    else -> RdpWireCodec.parseSlowPathBitmapUpdates(rdpPayload)
                                }
                            } else {
                                // MCS Disconnect Provider Ultimatum (0x20/0x22)
                                if (pdu.payload.size >= 4 && ((pdu.payload[3].toInt() and 0xFF) ushr 2) == 8) {
                                    break
                                }
                                emptyList()
                            }
                        }
                    }

                    if (rects.isNotEmpty()) {
                        rects.forEach { rect ->
                            framebuffer.applyBitmapUpdateRect(
                                destLeft = rect.destLeft,
                                destTop = rect.destTop,
                                destRight = rect.destRight,
                                destBottom = rect.destBottom,
                                bitmapWidth = rect.width,
                                bitmapHeight = rect.height,
                                bpp = rect.bpp,
                                flags = rect.flags,
                                data = rect.bitmapData,
                                offset = 0,
                                length = rect.bitmapData.size
                            )
                        }
                        _framebuffer.value = Bitmap.createBitmap(
                            framebuffer.snapshot(),
                            framebuffer.width,
                            framebuffer.height,
                            Bitmap.Config.ARGB_8888
                        )
                        totalFrames++
                        framesInWindow++
                        val now = System.currentTimeMillis()
                        val elapsed = now - fpsWindowStart
                        val fps = if (elapsed >= 1000L) {
                            val measured = (framesInWindow * 1000f) / elapsed.coerceAtLeast(1L)
                            framesInWindow = 0
                            fpsWindowStart = now
                            measured
                        } else {
                            _state.value.measuredFps
                        }
                        _state.update {
                            it.copy(
                                framebufferWidth = framebuffer.width,
                                framebufferHeight = framebuffer.height,
                                measuredFps = fps,
                                framesRendered = totalFrames
                            )
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Exception) {
                if (gen == connectGen.get()) {
                    val detail = err.message?.takeIf { it.isNotBlank() } ?: "RDP session closed"
                    val isAuthErr = detail.contains("Authentication", ignoreCase = true) ||
                        detail.contains("Logon", ignoreCase = true) ||
                        detail.contains("CredSSP", ignoreCase = true) ||
                        detail.contains("0xC000006D", ignoreCase = true)
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            needsCredentials = isAuthErr,
                            measuredFps = 0f,
                            statusDetail = detail,
                            error = detail
                        )
                    }
                    onLog("FreeRDP session error ($endpoint): $detail")
                }
            } finally {
                if (gen == connectGen.get()) {
                    closeActiveSocket()
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            measuredFps = 0f,
                            statusDetail = it.error ?: "Disconnected"
                        )
                    }
                }
            }
        }
    }

    private fun performCredSspNla(
        inp: BufferedInputStream,
        out: OutputStream,
        serverPubKeyBytes: ByteArray,
        username: String,
        domain: String,
        password: String
    ) {
        // 1. Send TSRequest(version=6, negoToken=NTLM_NEGOTIATE)
        val negMsg = RdpNtlmCredSsp.buildNegotiateMessage()
        out.write(RdpNtlmCredSsp.encodeTsRequest(version = 6, negoToken = negMsg))
        out.flush()

        // 2. Read TSRequest with NTLM CHALLENGE
        val chalTs = RdpNtlmCredSsp.decodeTsRequest(readBerDerPacket(inp))
        chalTs.errorCode?.let { code ->
            throw IllegalStateException("CredSSP challenge rejected (0x${code.toString(16)})")
        }
        val challengeToken = chalTs.negoTokens.firstOrNull()
            ?: throw IllegalStateException("Server did not return CredSSP NTLM challenge")
        val challenge = RdpNtlmCredSsp.parseChallengeMessage(challengeToken)

        // 3. Build NTLM AUTHENTICATE & seal public key binding
        val authRes = RdpNtlmCredSsp.buildAuthenticateMessage(
            username = username,
            domain = domain,
            password = password,
            challenge = challenge
        )
        val negotiatedVer = chalTs.version.coerceIn(2, 6)
        val nonce = if (negotiatedVer >= 5) RdpNtlmCredSsp.generateClientNonce() else null
        val clientBinding = if (nonce != null) {
            RdpNtlmCredSsp.computeClientPubKeyHash(nonce, serverPubKeyBytes)
        } else {
            serverPubKeyBytes
        }
        val sealedPubKey = authRes.securityContext.seal(clientBinding)

        out.write(
            RdpNtlmCredSsp.encodeTsRequest(
                version = negotiatedVer,
                negoToken = authRes.authenticateMessage,
                pubKeyAuth = sealedPubKey,
                clientNonce = nonce
            )
        )
        out.flush()

        // 4. Read server pubKeyAuth verification
        val verifyTs = try {
            RdpNtlmCredSsp.decodeTsRequest(readBerDerPacket(inp))
        } catch (e: Exception) {
            throw IllegalStateException("CredSSP authentication failed for $username (verify username/domain/password)", e)
        }
        verifyTs.errorCode?.let { code ->
            throw IllegalStateException("CredSSP logon failed (NTSTATUS 0x${code.toString(16)})")
        }
        val serverPubKeyAuth = verifyTs.pubKeyAuth
            ?: throw IllegalStateException("Server rejected CredSSP credentials")
        val decryptedServerPub = authRes.securityContext.unsealAndVerify(serverPubKeyAuth)
        if (nonce != null) {
            val expectedServerHash = RdpNtlmCredSsp.computeServerPubKeyHash(nonce, serverPubKeyBytes)
            if (!decryptedServerPub.contentEquals(expectedServerHash)) {
                throw IllegalStateException("CredSSP server binding hash mismatch")
            }
        }

        // 5. Send sealed TSCredentials
        val credsDer = RdpNtlmCredSsp.encodeTsPasswordCredentials(domain, username, password)
        val sealedCreds = authRes.securityContext.seal(credsDer)
        out.write(RdpNtlmCredSsp.encodeTsRequest(version = negotiatedVer, authInfo = sealedCreds))
        out.flush()
    }

    private fun readBerDerPacket(inp: BufferedInputStream): ByteArray {
        val t = inp.read()
        if (t < 0) throw IllegalStateException("CredSSP connection closed by server")
        val l0 = inp.read()
        if (l0 < 0) throw IllegalStateException("Truncated CredSSP ASN.1 length")
        val headerList = mutableListOf(t.toByte(), l0.toByte())
        val contentLen = if ((l0 and 0x80) == 0) {
            l0
        } else {
            val count = l0 and 0x7F
            var acc = 0
            repeat(count) {
                val b = inp.read()
                if (b < 0) throw IllegalStateException("Truncated CredSSP multi-byte length")
                headerList.add(b.toByte())
                acc = (acc shl 8) or b
            }
            acc
        }
        val body = ByteArray(contentLen)
        var read = 0
        while (read < contentLen) {
            val n = inp.read(body, read, contentLen - read)
            if (n <= 0) throw IllegalStateException("Truncated CredSSP payload")
            read += n
        }
        return headerList.toByteArray() + body
    }

    // --- Input Injection ---

    fun sendNormalizedTouch(action: Int, normX: Float, normY: Float): Boolean {
        if (!isInputReady()) return false
        val x = (normX.coerceIn(0f, 1f) * (desktopWidth - 1).coerceAtLeast(1)).toInt()
        val y = (normY.coerceIn(0f, 1f) * (desktopHeight - 1).coerceAtLeast(1)).toInt()
        cursorX = x
        cursorY = y
        val flags = when (action) {
            MotionEvent.ACTION_DOWN -> {
                leftMouseDown = true
                0x8000 or 0x1000 // PTRFLAGS_DOWN | PTRFLAGS_BUTTON1
            }
            MotionEvent.ACTION_MOVE -> {
                0x0800 // PTRFLAGS_MOVE
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDown = leftMouseDown
                leftMouseDown = false
                if (wasDown) 0x1000 else 0x0800 // PTRFLAGS_BUTTON1 up
            }
            else -> 0x0800
        }
        return sendRawFastPath(RdpWireCodec.buildFastPathMouseInput(x, y, flags))
    }

    fun setMouseButton(buttonBit: Int, pressed: Boolean): Boolean {
        if (!isInputReady()) return false
        val ptrBtn = when (buttonBit) {
            0x01 -> 0x1000
            0x02 -> 0x2000
            0x04 -> 0x4000
            else -> return false
        }
        if (buttonBit == 0x01) leftMouseDown = pressed
        val flags = if (pressed) (0x8000 or ptrBtn) else ptrBtn
        return sendRawFastPath(RdpWireCodec.buildFastPathMouseInput(cursorX, cursorY, flags))
    }

    fun sendRelativePointerDelta(dx: Int, dy: Int, wheelDelta: Int = 0): Boolean {
        if (!isInputReady()) return false
        cursorX = (cursorX + dx).coerceIn(0, (desktopWidth - 1).coerceAtLeast(1))
        cursorY = (cursorY + dy).coerceIn(0, (desktopHeight - 1).coerceAtLeast(1))
        var ok = sendRawFastPath(RdpWireCodec.buildFastPathMouseInput(cursorX, cursorY, 0x0800))
        if (wheelDelta != 0) {
            val steps = wheelDelta.coerceIn(-4, 4) * 120
            val neg = if (steps < 0) 0x0100 else 0
            val wheelFlags = 0x0200 or neg or (kotlin.math.abs(steps) and 0x00FF)
            ok = sendRawFastPath(RdpWireCodec.buildFastPathMouseInput(cursorX, cursorY, wheelFlags)) && ok
        }
        return ok
    }

    fun sendAdbKey(keyCode: Int): Boolean {
        if (!isInputReady()) return false
        val scan = RdpWireCodec.androidKeyToRdpScancode(keyCode)
        if (scan != null) {
            val (code, ext) = scan
            return sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(code, ext, release = false)) &&
                sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(code, ext, release = true))
        }
        val ch = KeyEvent(KeyEvent.ACTION_DOWN, keyCode).unicodeChar
        if (ch > 0) {
            return sendRawFastPath(RdpWireCodec.buildFastPathUnicodeKey(ch, release = false)) &&
                sendRawFastPath(RdpWireCodec.buildFastPathUnicodeKey(ch, release = true))
        }
        return false
    }

    fun sendText(text: String): Boolean {
        if (!isInputReady() || text.isEmpty()) return false
        var allOk = true
        for (ch in text) {
            if (ch == '\n') {
                allOk = sendAdbKey(KeyEvent.KEYCODE_ENTER) && allOk
            } else if (ch == '\t') {
                allOk = sendAdbKey(KeyEvent.KEYCODE_TAB) && allOk
            } else {
                val unit = ch.code
                val down = sendRawFastPath(RdpWireCodec.buildFastPathUnicodeKey(unit, release = false))
                val up = sendRawFastPath(RdpWireCodec.buildFastPathUnicodeKey(unit, release = true))
                allOk = down && up && allOk
            }
        }
        return allOk
    }

    fun sendSpecialAction(action: String): Boolean {
        if (!isInputReady()) return false
        return when (action.lowercase()) {
            "ctrl_alt_del" -> {
                val ok1 = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x53, extended = true, release = false))
                val ok2 = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x53, extended = true, release = true)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = true)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, extended = false, release = true))
                ok1 && ok2
            }
            "win" -> sendAdbKey(KeyEvent.KEYCODE_META_LEFT)
            "alt_tab" -> {
                sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x0F, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x0F, extended = false, release = true)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = true))
            }
            "alt_f4" -> {
                sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x3E, extended = false, release = false)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x3E, extended = false, release = true)) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, extended = false, release = true))
            }
            else -> false
        }
    }

    fun sendHidKey(hidUsage: Int, hidMods: Int = 0): Boolean {
        if (!isInputReady()) return false
        val scan = hidUsageToRdpScancode(hidUsage) ?: return false
        val ctrl = (hidMods and 0x01) != 0 || (hidMods and 0x10) != 0
        val shift = (hidMods and 0x02) != 0 || (hidMods and 0x20) != 0
        val alt = (hidMods and 0x04) != 0 || (hidMods and 0x40) != 0
        val meta = (hidMods and 0x08) != 0 || (hidMods and 0x80) != 0
        var ok = true
        if (ctrl) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, false, false)) && ok
        if (alt) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, false, false)) && ok
        if (meta) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x5B, true, false)) && ok
        if (shift) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x2A, false, false)) && ok
        ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(scan.first, scan.second, false)) && ok
        ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(scan.first, scan.second, true)) && ok
        if (shift) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x2A, false, true)) && ok
        if (meta) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x5B, true, true)) && ok
        if (alt) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x38, false, true)) && ok
        if (ctrl) ok = sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, false, true)) && ok
        return ok
    }

    fun sendMediaAction(name: String): Boolean {
        if (!isInputReady()) return false
        val scan = when (name.trim()) {
            "PrevTrack", "MEDIA_PREV", "PREV_TRACK" -> 0x10 to true
            "PlayPause", "PLAY_PAUSE" -> 0x22 to true
            "NextTrack", "MEDIA_NEXT", "NEXT_TRACK" -> 0x19 to true
            "VolDown", "VOL_DOWN", "VOLUME_DOWN" -> 0x2E to true
            "VolUp", "VOL_UP", "VOLUME_UP" -> 0x30 to true
            "Mute", "MUTE" -> 0x20 to true
            "Stop", "STOP" -> 0x24 to true
            "Back", "BACK" -> 0x01 to false
            "Home", "HOME" -> 0x5B to true
            "Power", "POWER" -> 0x5E to true
            "Input", "TV_INPUT" -> 0x65 to true
            else -> return false
        }
        return sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(scan.first, scan.second, false)) &&
            sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(scan.first, scan.second, true))
    }

    private fun hidUsageToRdpScancode(usage: Int): Pair<Int, Boolean>? = when (usage) {
        0x04 -> 0x1E to false; 0x05 -> 0x30 to false; 0x06 -> 0x2E to false; 0x07 -> 0x20 to false
        0x08 -> 0x12 to false; 0x09 -> 0x21 to false; 0x0A -> 0x22 to false; 0x0B -> 0x23 to false
        0x0C -> 0x17 to false; 0x0D -> 0x24 to false; 0x0E -> 0x25 to false; 0x0F -> 0x26 to false
        0x10 -> 0x32 to false; 0x11 -> 0x31 to false; 0x12 -> 0x18 to false; 0x13 -> 0x19 to false
        0x14 -> 0x10 to false; 0x15 -> 0x13 to false; 0x16 -> 0x1F to false; 0x17 -> 0x14 to false
        0x18 -> 0x16 to false; 0x19 -> 0x2F to false; 0x1A -> 0x11 to false; 0x1B -> 0x2D to false
        0x1C -> 0x15 to false; 0x1D -> 0x2C to false
        0x1E -> 0x02 to false; 0x1F -> 0x03 to false; 0x20 -> 0x04 to false; 0x21 -> 0x05 to false
        0x22 -> 0x06 to false; 0x23 -> 0x07 to false; 0x24 -> 0x08 to false; 0x25 -> 0x09 to false
        0x26 -> 0x0A to false; 0x27 -> 0x0B to false
        0x28 -> 0x1C to false; 0x29 -> 0x01 to false; 0x2A -> 0x0E to false; 0x2B -> 0x0F to false
        0x2C -> 0x39 to false; 0x2D -> 0x0C to false; 0x2E -> 0x0D to false; 0x2F -> 0x1A to false
        0x30 -> 0x1B to false; 0x31 -> 0x2B to false; 0x33 -> 0x27 to false; 0x34 -> 0x28 to false
        0x35 -> 0x29 to false; 0x36 -> 0x33 to false; 0x37 -> 0x34 to false; 0x38 -> 0x35 to false
        in 0x3A..0x43 -> (0x3B + (usage - 0x3A)) to false
        0x44 -> 0x57 to false; 0x45 -> 0x58 to false
        0x49 -> 0x52 to true; 0x4A -> 0x47 to true; 0x4B -> 0x49 to true; 0x4C -> 0x53 to true
        0x4D -> 0x4F to true; 0x4E -> 0x51 to true; 0x4F -> 0x4D to true; 0x50 -> 0x4B to true
        0x51 -> 0x50 to true; 0x52 -> 0x48 to true; 0x54 -> 0x35 to true; 0x55 -> 0x37 to false
        0x56 -> 0x4A to false; 0x57 -> 0x4E to false; 0x58 -> 0x1C to true
        0x59 -> 0x4F to false; 0x5A -> 0x50 to false; 0x5B -> 0x51 to false
        0x5C -> 0x4B to false; 0x5D -> 0x4C to false; 0x5E -> 0x4D to false
        0x5F -> 0x47 to false; 0x60 -> 0x48 to false; 0x61 -> 0x49 to false
        0x62 -> 0x52 to false; 0x63 -> 0x53 to false; 0x65 -> 0x5D to true
        else -> null
    }

    fun sendInputEvent(summary: String, onLog: (String) -> Unit = {}): Boolean {
        if (!isInputReady()) return false
        val handled = when {
            summary.startsWith("Text: ") -> sendText(summary.removePrefix("Text: "))
            summary == "Mouse left click" -> setMouseButton(0x01, true) && setMouseButton(0x01, false)
            summary == "Mouse right click" -> setMouseButton(0x02, true) && setMouseButton(0x02, false)
            summary == "Mouse middle click" -> setMouseButton(0x04, true) && setMouseButton(0x04, false)
            summary == "Mouse left down" -> setMouseButton(0x01, true)
            summary == "Mouse left up" -> setMouseButton(0x01, false)
            summary == "Mouse right down" -> setMouseButton(0x02, true)
            summary == "Mouse right up" -> setMouseButton(0x02, false)
            summary == "Mouse middle down" -> setMouseButton(0x04, true)
            summary == "Mouse middle up" -> setMouseButton(0x04, false)
            summary.startsWith("Mouse (") -> {
                val m = Regex("""Mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(summary)
                if (m != null) {
                    val dx = m.groupValues[1].toIntOrNull() ?: 0
                    val dy = m.groupValues[2].toIntOrNull() ?: 0
                    val wheel = m.groupValues[3].toIntOrNull() ?: 0
                    sendRelativePointerDelta(dx, dy, wheel)
                } else false
            }
            summary.startsWith("Mouse wheel ") -> {
                val w = summary.removePrefix("Mouse wheel ").trim().toIntOrNull() ?: 0
                sendRelativePointerDelta(0, 0, w)
            }
            summary.startsWith("Mouse zoom wheel=") -> {
                val w = summary.removePrefix("Mouse zoom wheel=").trim().toIntOrNull() ?: 0
                sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, false, false)) &&
                    sendRelativePointerDelta(0, 0, w) &&
                    sendRawFastPath(RdpWireCodec.buildFastPathKeyScancode(0x1D, false, true))
            }
            summary.startsWith("Key usage=") -> {
                val m = Regex("""Key usage=(\d+)\s+mod=(\d+)""").find(summary)
                if (m != null) {
                    val usage = m.groupValues[1].toIntOrNull() ?: 0
                    val mods = m.groupValues[2].toIntOrNull() ?: 0
                    sendHidKey(usage, mods)
                } else false
            }
            summary.startsWith("Key adb=") -> {
                val code = summary.removePrefix("Key adb=").trim().toIntOrNull()
                if (code != null) sendAdbKey(code) else false
            }
            summary.startsWith("Media ") -> sendMediaAction(summary.removePrefix("Media ").trim())
            summary.startsWith("Macro ") -> {
                val payload = Regex("""\(([^)]+)\)$""").find(summary)?.groupValues?.get(1)?.trim().orEmpty()
                if (payload.isNotEmpty() && sendMediaAction(payload)) {
                    true
                } else {
                    onLog("RDP macro unsupported: $summary")
                    false
                }
            }
            summary.startsWith("Special ") -> sendSpecialAction(summary.removePrefix("Special ").trim())
            summary.equals("enter", ignoreCase = true) -> sendAdbKey(KeyEvent.KEYCODE_ENTER)
            summary.equals("escape", ignoreCase = true) || summary.equals("esc", ignoreCase = true) ->
                sendAdbKey(KeyEvent.KEYCODE_ESCAPE)
            summary.equals("tab", ignoreCase = true) -> sendAdbKey(KeyEvent.KEYCODE_TAB)
            summary.equals("backspace", ignoreCase = true) -> sendAdbKey(KeyEvent.KEYCODE_DEL)
            else -> {
                onLog("Use keyboard or trackpad deck for RDP input")
                false
            }
        }
        return handled
    }

    private val inputChannel = kotlinx.coroutines.channels.Channel<ByteArray>(kotlinx.coroutines.channels.Channel.UNLIMITED)

    init {
        scope.launch {
            for (packet in inputChannel) {
                synchronized(outputLock) {
                    runCatching {
                        activeOut?.let {
                            it.write(packet)
                            it.flush()
                        }
                    }
                }
            }
        }
    }

    private fun sendRawFastPath(bytes: ByteArray): Boolean {
        if (activeOut == null) return false
        return inputChannel.trySend(bytes).isSuccess
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectGen.incrementAndGet()
        pending.value = null
        connectJob?.cancel()
        connectJob = null
        val wasActive = state.value.isConnected || state.value.isConnecting
        closeActiveSocket()
        _framebuffer.value = null
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                needsCredentials = false,
                pendingFingerprint = null,
                measuredFps = 0f,
                statusDetail = "Disconnected"
            )
        }
        if (wasActive) onLog("FreeRDP session disconnected")
    }

    fun release() {
        probeGen.incrementAndGet()
        probeJob?.cancel()
        probeJob = null
        disconnect()
        scope.cancel()
    }

    private fun closeActiveSocket() {
        inputReady = false
        leftMouseDown = false
        synchronized(outputLock) { activeOut = null }
        synchronized(socketLock) {
            runCatching { activeSocket?.close() }
            activeSocket = null
        }
    }

    private fun computeSha256Fingerprint(encodedCert: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(encodedCert)
        return digest.joinToString(":") { b -> "%02X".format(b.toInt() and 0xFF) }
    }

    private fun performX224Handshake(host: String, port: Int, requestedProtocols: Int): Result<RdpX224Probe.HandshakeResult> =
        RdpX224Probe.probe(host, port, requestedProtocols)

    private fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(rawHost, defaultPort)

    companion object {
        private const val PREFS_RDP_KNOWN_HOSTS = "docklink_rdp_known_hosts"
    }
}

internal object RdpX224Probe {
    data class HandshakeResult(val protocolLabel: String, val latencyMs: Long)

    fun probe(host: String, port: Int, requestedProtocols: Int): Result<HandshakeResult> =
        runCatching {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.soTimeout = 4_000
                socket.connect(InetSocketAddress(host, port), 4_000)
                socket.getOutputStream().write(RdpWireCodec.buildX224ConnectionRequest(requestedProtocols))
                socket.getOutputStream().flush()
                val pdu = RdpWireCodec.readNextPdu(BufferedInputStream(socket.getInputStream()))
                    as? RdpWireCodec.IncomingPdu.Tpkt
                    ?: throw IllegalStateException("Unexpected X.224 probe response")
                val (_, proto) = RdpWireCodec.parseX224ConnectionConfirm(pdu.payload)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val label = when {
                    (proto and RdpWireCodec.PROTO_HYBRID) != 0 -> "NLA (CredSSP)"
                    (proto and RdpWireCodec.PROTO_SSL) != 0 -> "TLS"
                    else -> "Standard RDP"
                }
                HandshakeResult(label, latency)
            }
        }
}
