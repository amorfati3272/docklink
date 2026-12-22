package com.example.core.link.transports

import android.content.Context
import com.example.core.crypto.SelfSignedX509Generator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/**
 * Framed length-prefixed UTF-8 JSON-RPC over TLS-encrypted TCP used by Wi-Fi + mDNS
 * (covers LAN, Tailscale, and WireGuard IPs seamlessly without Google Play Services).
 *
 * Uses a locally generated self-signed X.509 RSA-2048 certificate ([SelfSignedX509Generator])
 * with Trust-On-First-Use (TOFU) SHA-256 fingerprint pinning via [LinkSecurityPolicy],
 * plus per-socket PIN/trusted-peer authentication and rate limiting.
 */
class LinkTcpChannel(
    private val agent: LocalDeviceLinkAgent,
    private val securityPolicy: LinkSecurityPolicy = agent.securityPolicy,
    private val context: Context? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    @Volatile
    var listeningPort: Int = LINK_TCP_PORT
        private set

    @Volatile
    var tlsEnabled: Boolean = false
        private set

    @Volatile
    private var cachedSslContext: SSLContext? = null

    @Volatile
    private var clientSocket: Socket? = null
    @Volatile
    private var clientOut: DataOutputStream? = null
    private var clientReadJob: Job? = null
    private val clientWriteLock = Any()
    private val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<LinkRpcResponse>>()

    @Volatile
    var connectedHostPort: String? = null
        private set

    fun isServerRunning(): Boolean = serverSocket?.isClosed == false

    fun isClientConnected(): Boolean = clientSocket?.isClosed == false && clientSocket?.isConnected == true

    @Synchronized
    private fun getOrCreateSslContext(pinPeerKey: String? = null): SSLContext? = runCatching {
        val base = cachedSslContext
        if (pinPeerKey == null && base != null) return base

        val ks = KeyStore.getInstance("PKCS12")
        val pass = "docklink_link_tls".toCharArray()
        val ksFile = context?.let { File(it.filesDir, "link/link_tls.p12").also { f -> f.parentFile?.mkdirs() } }

        val loaded = if (ksFile != null && ksFile.exists()) {
            runCatching {
                ksFile.inputStream().use { ks.load(it, pass) }
                ks.getCertificate("link_tls") as? X509Certificate != null
            }.getOrDefault(false)
        } else {
            false
        }

        if (!loaded) {
            val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
            val kp = kpg.generateKeyPair()
            val now = System.currentTimeMillis()
            val cert = SelfSignedX509Generator.generate(
                keyPair = kp,
                serialNumber = BigInteger.valueOf(now),
                notBefore = Date(now - 86_400_000L),
                notAfter = Date(now + 10L * 365 * 86_400_000L),
                rdns = listOf("CN" to "DockLink Link Peer", "O" to "DockLink")
            )
            ks.load(null, pass)
            ks.setKeyEntry("link_tls", kp.private, pass, arrayOf(cert))
            if (ksFile != null) {
                runCatching { ksFile.outputStream().use { ks.store(it, pass) } }
            }
        }

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(ks, pass)
        }
        val tofuTrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw SecurityException("Peer presented no TLS certificate")
                if (pinPeerKey != null) {
                    val fp = sha256Hex(leaf.encoded)
                    if (!securityPolicy.verifyOrPinTlsFingerprint(pinPeerKey, fp)) {
                        throw SecurityException(
                            "TLS certificate changed for $pinPeerKey. Reset Trusted Link Peers in Link Settings if this device was reinstalled."
                        )
                    }
                }
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, arrayOf(tofuTrustManager), SecureRandom())
        }.also {
            if (pinPeerKey == null) cachedSslContext = it
        }
    }.getOrNull()

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun startServer(preferredPort: Int = LINK_TCP_PORT): Int {
        if (isServerRunning()) return listeningPort
        val sslCtx = getOrCreateSslContext()
        val ss: ServerSocket = if (sslCtx != null) {
            runCatching {
                (sslCtx.serverSocketFactory.createServerSocket(preferredPort) as SSLServerSocket).apply {
                    enabledProtocols = supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                    needClientAuth = false
                }
            }.getOrElse {
                runCatching {
                    (sslCtx.serverSocketFactory.createServerSocket(0) as SSLServerSocket).apply {
                        enabledProtocols = supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                        needClientAuth = false
                    }
                }.getOrElse { ServerSocket(preferredPort) }
            }
        } else {
            runCatching { ServerSocket(preferredPort) }.getOrElse { ServerSocket(0) }
        }
        tlsEnabled = ss is SSLServerSocket
        serverSocket = ss
        listeningPort = ss.localPort
        serverJob?.cancel()
        serverJob = scope.launch {
            while (isActive && !ss.isClosed) {
                val peer = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleIncomingPeerSocket(peer) }
            }
        }
        return listeningPort
    }

    fun stopServer() {
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        tlsEnabled = false
    }

    suspend fun connectClient(
        host: String,
        port: Int,
        timeoutMs: Int = 5_000,
        authToken: String? = null
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                disconnectClient()
                val cleanHost = host.trim()
                val targetPort = port.coerceIn(1, 65535)
                val peerPinKey = "$cleanHost:$targetPort"
                val sslCtx = getOrCreateSslContext(pinPeerKey = peerPinKey)
                val sock: Socket = if (sslCtx != null) {
                    val plain = Socket()
                    plain.tcpNoDelay = true
                    plain.connect(InetSocketAddress(cleanHost, targetPort), timeoutMs)
                    val sslSock = (sslCtx.socketFactory.createSocket(plain, cleanHost, targetPort, true) as SSLSocket).apply {
                        enabledProtocols = supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                        soTimeout = timeoutMs
                        startHandshake()
                        soTimeout = 0
                    }
                    tlsEnabled = true
                    sslSock
                } else {
                    Socket().apply {
                        tcpNoDelay = true
                        soTimeout = 0
                        connect(InetSocketAddress(cleanHost, targetPort), timeoutMs)
                    }
                }
                val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
                clientSocket = sock
                clientOut = out
                connectedHostPort = "$cleanHost:$targetPort"

                clientReadJob = scope.launch {
                    try {
                        while (isActive && !sock.isClosed) {
                            val json = readFramedUtf8(input) ?: break
                            val resp = LinkRpcResponse.fromJsonString(json) ?: continue
                            pendingResponses.remove(resp.id)?.complete(resp)
                        }
                    } catch (_: Throwable) {
                    } finally {
                        failAllPending("Link TCP disconnected")
                    }
                }

                // Perform immediate authentication handshake using configured token or local peer ID
                val tokenToUse = authToken?.trim().orEmpty().ifBlank { securityPolicy.getOrCreateAuthToken() }
                val authRes = sendRequest(
                    op = "auth",
                    args = JSONObject()
                        .put("token", tokenToUse)
                        .put("peerId", agent.localPeerId),
                    timeoutMs = 5_000L
                )
                if (authRes.isFailure) {
                    disconnectClient()
                    throw authRes.exceptionOrNull()
                        ?: IllegalStateException("Authentication rejected by peer")
                }
            }
        }

    fun disconnectClient() {
        clientReadJob?.cancel()
        clientReadJob = null
        connectedHostPort = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientOut = null
        failAllPending("Disconnected")
    }

    suspend fun sendRequest(
        op: String,
        args: JSONObject = JSONObject(),
        timeoutMs: Long = 8_000L
    ): Result<LinkRpcResponse> {
        val out = clientOut ?: return Result.failure(IllegalStateException("TCP Link not connected"))
        if (!isClientConnected()) return Result.failure(IllegalStateException("TCP Link socket closed"))

        val id = UUID.randomUUID().toString()
        val req = LinkRpcRequest(id = id, op = op, args = args)
        val deferred = CompletableDeferred<LinkRpcResponse>()
        pendingResponses[id] = deferred

        return try {
            withContext(Dispatchers.IO) {
                val bytes = req.toJsonString().toByteArray(Charsets.UTF_8)
                synchronized(clientWriteLock) {
                    out.writeInt(bytes.size)
                    out.write(bytes)
                    out.flush()
                }
            }
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp) else Result.failure(IllegalStateException(resp.error.ifBlank { "RPC error" }))
        } catch (t: Throwable) {
            pendingResponses.remove(id)
            Result.failure(t)
        }
    }

    private suspend fun handleIncomingPeerSocket(sock: Socket) {
        sock.use { s ->
            runCatching { s.tcpNoDelay = true }
            val remoteKey = s.inetAddress?.hostAddress ?: "unknown"
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
            val writeLock = Any()
            var authenticated = false

            while (scope.isActive && !s.isClosed) {
                val json = runCatching { readFramedUtf8(input) }.getOrNull() ?: break
                val req = LinkRpcRequest.fromJsonString(json) ?: continue
                val resp = when {
                    req.op == "auth" -> {
                        val providedToken = req.args.optString("token", "")
                        val remotePeerId = req.args.optString("peerId", "").trim()
                        if (remotePeerId.isNotBlank() && securityPolicy.isTrustedPeer("tcp:$remotePeerId")) {
                            authenticated = true
                            LinkRpcResponse(
                                id = req.id,
                                ok = true,
                                data = JSONObject().put("authenticated", true).put("trusted", true)
                            )
                        } else {
                            when (val check = securityPolicy.verifyToken(providedToken, "tcp:$remoteKey")) {
                                LinkSecurityPolicy.AuthCheckResult.Allowed -> {
                                    authenticated = true
                                    if (remotePeerId.isNotBlank()) {
                                        securityPolicy.markPeerTrusted("tcp:$remotePeerId")
                                    }
                                    LinkRpcResponse(
                                        id = req.id,
                                        ok = true,
                                        data = JSONObject().put("authenticated", true)
                                    )
                                }
                                is LinkSecurityPolicy.AuthCheckResult.LockedOut -> {
                                    LinkRpcResponse(
                                        id = req.id,
                                        ok = false,
                                        error = "Too many failed PIN attempts. Try again in ${check.retryAfterSeconds}s."
                                    )
                                }
                                is LinkSecurityPolicy.AuthCheckResult.Rejected -> {
                                    LinkRpcResponse(
                                        id = req.id,
                                        ok = false,
                                        error = "Invalid Link PIN (${check.attemptsRemaining} attempts left)"
                                    )
                                }
                            }
                        }
                    }
                    req.op == "ping" -> {
                        val pingResp = agent.handleRequest(req)
                        if (pingResp.ok) {
                            pingResp.data.put("authRequired", true)
                        }
                        pingResp
                    }
                    !authenticated -> {
                        LinkRpcResponse(
                            id = req.id,
                            ok = false,
                            error = "Authentication required. Send 'auth' with target's 6-digit Access PIN."
                        )
                    }
                    else -> agent.handleRequest(req)
                }

                val bytes = resp.toJsonString().toByteArray(Charsets.UTF_8)
                runCatching {
                    synchronized(writeLock) {
                        out.writeInt(bytes.size)
                        out.write(bytes)
                        out.flush()
                    }
                }.onFailure { break }
            }
        }
    }

    private fun failAllPending(reason: String) {
        val keys = pendingResponses.keys.toList()
        keys.forEach { k ->
            pendingResponses.remove(k)?.complete(LinkRpcResponse(id = k, ok = false, error = reason))
        }
    }

    fun release() {
        stopServer()
        disconnectClient()
        scope.cancel()
    }

    companion object {
        private const val MAX_FRAME_BYTES = 2 * 1024 * 1024

        fun readFramedUtf8(input: DataInputStream): String? {
            val len = input.readInt()
            if (len <= 0 || len > MAX_FRAME_BYTES) return null
            val buf = ByteArray(len)
            input.readFully(buf)
            return String(buf, Charsets.UTF_8)
        }

        fun writeFramedUtf8(out: DataOutputStream, json: String) {
            val bytes = json.toByteArray(Charsets.UTF_8)
            out.writeInt(bytes.size)
            out.write(bytes)
            out.flush()
        }
    }
}
