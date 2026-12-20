package com.example.core.link.transports

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Framed length-prefixed UTF-8 JSON-RPC over TCP used by both Wi-Fi + mDNS (Play-Services-free LAN)
 * and Tailscale Mesh (long-distance 100.64.0.0/10 VPN) transports.
 */
class LinkTcpChannel(
    private val agent: LocalDeviceLinkAgent
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    @Volatile
    var listeningPort: Int = LINK_TCP_PORT
        private set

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

    fun startServer(preferredPort: Int = LINK_TCP_PORT): Int {
        if (isServerRunning()) return listeningPort
        val ss = runCatching { ServerSocket(preferredPort) }
            .getOrElse { ServerSocket(0) }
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
    }

    suspend fun connectClient(host: String, port: Int, timeoutMs: Int = 5_000): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                disconnectClient()
                val sock = Socket()
                sock.tcpNoDelay = true
                sock.soTimeout = 0
                sock.connect(InetSocketAddress(host.trim(), port.coerceIn(1, 65535)), timeoutMs)
                val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
                clientSocket = sock
                clientOut = out
                connectedHostPort = "${host.trim()}:$port"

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

    suspend fun sendRequest(op: String, args: org.json.JSONObject = org.json.JSONObject(), timeoutMs: Long = 8_000L): Result<LinkRpcResponse> {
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
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
            val writeLock = Any()
            while (scope.isActive && !s.isClosed) {
                val json = runCatching { readFramedUtf8(input) }.getOrNull() ?: break
                val req = LinkRpcRequest.fromJsonString(json) ?: continue
                val resp = agent.handleRequest(req)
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
