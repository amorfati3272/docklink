package com.example.core.webhub

import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.NetworkSnapshot
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Embedded pure-Kotlin HTTP/1.1 + SSE Web Hub server running directly on the Android dock.
 * Provides LAN & Tailscale browser clients with live themed UI/PWA support, real-time monitoring
 * telemetry, PIN-protected remote input, file transfer streaming, and window preview streaming.
 * Kept strictly free of Compose UI / Activity references.
 */
class WebHubServer(
    private val statusProvider: () -> HubStatusSnapshot,
    private val actionHandler: HubActionHandler,
    private val allowRemoteAdbShellProvider: () -> Boolean = { false },
    private val shareTelemetryProvider: () -> Boolean = { true },
    private val isTelemetryRequesterAllowed: (requesterId: String, clientIp: String) -> Boolean = { _, _ -> true },
    private val localTelemetryProvider: () -> JSONObject? = { null },
    private val shareCoordinator: WebHubShareCoordinator? = null
) {
    data class HomeAppSummary(
        val title: String,
        val headline: String,
        val detail: String,
        val isOk: Boolean
    )

    data class HomePeerSummary(
        val name: String,
        val os: String,
        val ip: String,
        val online: Boolean?,
        val path: String
    )

    data class HomePcSnapshot(
        val configuredUrl: String = "",
        val resolvedHost: String = "",
        val macConfigured: Boolean = false,
        val isRefreshing: Boolean = false,
        val deviceName: String = "",
        val tailscaleState: String = "",
        val tailscaleIp: String = "",
        val uptimeSeconds: Long? = null,
        val lastUpdatedMs: Long = 0L,
        val error: String? = null,
        val cpuPercent: Double? = null,
        val gpuPercent: Double? = null,
        val gpuTempC: Double? = null,
        val ramPercent: Double? = null,
        val ramUsedGiB: Double? = null,
        val ramTotalGiB: Double? = null,
        val vramUsedMiB: Double? = null,
        val vramTotalMiB: Double? = null,
        val rxMbps: Double? = null,
        val txMbps: Double? = null,
        val readMBps: Double? = null,
        val writeMBps: Double? = null,
        val qbitPort: Int? = null,
        val ports: Map<Int, String> = emptyMap(),
        val apps: List<HomeAppSummary> = emptyList(),
        val peers: List<HomePeerSummary> = emptyList()
    )

    data class HubStatusSnapshot(
        val network: NetworkSnapshot,
        val adbState: AdbConnectionState,
        val connectedEndpoint: String?,
        val deviceTelemetry: DeviceTelemetry,
        val streamTelemetry: StreamTelemetry,
        val activeMode: RemoteMode,
        val recentLogs: List<String>,
        val themeModeId: String = "dark",
        val accentPresetId: String = "duckling",
        val homePcMacConfigured: Boolean = false,
        val customShortcuts: List<ShortcutSummary> = emptyList(),
        val homePc: HomePcSnapshot = HomePcSnapshot()
    )

    data class ShortcutSummary(
        val slug: String,
        val title: String,
        val category: String
    )

    interface HubActionHandler {
        fun onRemoteTap(normX: Float, normY: Float)
        fun onRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float)
        fun onRemoteMouse(dx: Int, dy: Int, wheel: Int, clickButton: Int)
        fun onRemoteKey(keyCode: Int)
        fun onRemoteMedia(consumerCode: Int, adbKeyCode: Int)
        fun onRemoteText(text: String)
        fun onSelectMode(mode: RemoteMode)
        fun onToggleStream()
        fun onResetDisplay()
        suspend fun onRunAdbShell(command: String): String
        fun onLaunchShortcut(shortcutId: String)
        fun onWebClientEvent(message: String)
        fun getClipboardText(): String = ""
        fun onSetClipboardText(text: String) {}
        fun onPingDevice() {}
        fun onRefreshHomePc() {}
        fun onWakeHomePc() {}
        fun onPingHomePeer(peerIp: String, peerName: String) {}
    }

    private class HttpRequestException(
        val status: String,
        override val message: String,
        val extraHeaders: Map<String, String> = emptyMap()
    ) : Exception(message)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val activeSockets = ConcurrentHashMap.newKeySet<Socket>()

    private data class AuthThrottle(
        val failures: Int = 0,
        val lockedUntilMs: Long = 0L
    )

    private val authThrottles = ConcurrentHashMap<String, AuthThrottle>()
    private val sseSessions = ConcurrentHashMap<String, Long>()
    private val secureRandom = SecureRandom()

    @Volatile private var accessToken: String = ""
    @Volatile private var boundPort: Int = 8765
    private val sseClientCounter = AtomicInteger(0)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _activePort = MutableStateFlow(8765)
    val activePort: StateFlow<Int> = _activePort.asStateFlow()

    private val _activeClientCount = MutableStateFlow(0)
    val activeClientCount: StateFlow<Int> = _activeClientCount.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun updateAccessToken(token: String) {
        accessToken = token
        shareCoordinator?.clearSharing()
        sseSessions.clear()
        authThrottles.clear()
    }

    fun start(port: Int, token: String): Result<Int> {
        stop()
        val safePort = port.coerceIn(1024, 65535)
        accessToken = token
        _lastError.value = null

        return runCatching {
            val maxPort = (safePort + 5).coerceAtMost(65535)
            var boundSocket: ServerSocket? = null
            var chosenPort = safePort
            var lastBindError: Exception? = null

            for (candidate in safePort..maxPort) {
                try {
                    val srv = ServerSocket()
                    srv.reuseAddress = true
                    srv.bind(InetSocketAddress("0.0.0.0", candidate), 32)
                    boundSocket = srv
                    chosenPort = candidate
                    break
                } catch (e: java.net.BindException) {
                    lastBindError = e
                }
            }

            val srv = boundSocket ?: throw (lastBindError ?: IllegalStateException("Ports $safePort..$maxPort unavailable"))
            serverSocket = srv
            boundPort = chosenPort
            _activePort.value = chosenPort
            _isRunning.value = true

            acceptJob = scope.launch {
                while (isActive && !srv.isClosed) {
                    try {
                        val client = srv.accept()
                        if (activeSockets.size >= MAX_CONCURRENT_CLIENTS) {
                            launch {
                                try {
                                    client.soTimeout = 2_000
                                    writeJson(
                                        client,
                                        "503 Service Unavailable",
                                        JSONObject().put("error", "Too many concurrent Web Hub connections")
                                    )
                                } catch (_: Exception) {
                                } finally {
                                    runCatching { client.close() }
                                }
                            }
                        } else {
                            activeSockets.add(client)
                            launch { handleClient(client) }
                        }
                    } catch (_: Exception) {
                        if (srv.isClosed) break
                    }
                }
            }
            chosenPort
        }.onFailure { err ->
            _isRunning.value = false
            _lastError.value = err.message ?: "Failed to bind port $safePort"
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _isRunning.value = false
        val snapshot = activeSockets.toList()
        activeSockets.clear()
        snapshot.forEach { socket -> runCatching { socket.close() } }
        shareCoordinator?.clearSharing()
        sseSessions.clear()
        authThrottles.clear()
        sseClientCounter.set(0)
        _activeClientCount.value = 0
    }

    fun shutdown() {
        stop()
        scope.cancel()
    }

    private suspend fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 12_000
            val input = BufferedInputStream(socket.getInputStream(), 8192)
            val requestLine = readAsciiLine(input, MAX_HEADER_LINE_BYTES) ?: return
            if (requestLine.isEmpty()) return

            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                throw HttpRequestException("400 Bad Request", "Invalid HTTP request line")
            }
            val method = parts[0].uppercase()
            val rawPath = parts[1]
            val path = rawPath.substringBefore("?")
            val queryString = rawPath.substringAfter("?", "")

            val headers = mutableMapOf<String, String>()
            var headerCount = 0
            var totalHeaderBytes = requestLine.length + 2
            while (true) {
                val headerLine = readAsciiLine(input, MAX_HEADER_LINE_BYTES) ?: break
                if (headerLine.isEmpty()) break
                headerCount++
                totalHeaderBytes += headerLine.length + 2
                if (headerCount > MAX_HEADER_COUNT || totalHeaderBytes > MAX_TOTAL_HEADER_BYTES) {
                    throw HttpRequestException("431 Request Header Fields Too Large", "Too many or oversized headers")
                }
                val idx = headerLine.indexOf(':')
                if (idx > 0) {
                    val key = headerLine.substring(0, idx).trim().lowercase()
                    val value = headerLine.substring(idx + 1).trim()
                    headers[key] = value
                }
            }

            // Reject unsupported Transfer-Encoding (e.g. chunked)
            val transferEncoding = headers["transfer-encoding"]?.lowercase().orEmpty()
            if (transferEncoding.isNotBlank() && transferEncoding != "identity") {
                throw HttpRequestException("501 Not Implemented", "Transfer-Encoding '$transferEncoding' is not supported")
            }

            // Handle CORS / method discovery preflight before reading body or auth
            if (method == "OPTIONS") {
                val allowHeader = ROUTE_METHODS[path]?.joinToString(", ") ?: "GET, POST, OPTIONS"
                writeResponse(
                    socket = socket,
                    status = "204 No Content",
                    contentType = "text/plain; charset=utf-8",
                    body = "",
                    extraHeaders = mapOf("Allow" to "$allowHeader, OPTIONS")
                )
                return
            }

            val isUploadRoute = method == "POST" && path == "/api/files/upload"
            val bodyLimit = if (isUploadRoute) WebHubTemplates.FILE_LIMIT else MAX_BODY_BYTES

            // Parse byte-accurate Content-Length
            val rawLengthHeader = headers["content-length"]
            val contentLength = when {
                rawLengthHeader == null -> 0
                else -> {
                    val parsed = rawLengthHeader.toIntOrNull()
                        ?: throw HttpRequestException("400 Bad Request", "Invalid Content-Length header")
                    if (parsed < 0) {
                        throw HttpRequestException("400 Bad Request", "Negative Content-Length header")
                    }
                    if (parsed > bodyLimit) {
                        throw HttpRequestException("413 Payload Too Large", "Request body exceeds $bodyLimit byte limit")
                    }
                    parsed
                }
            }

            // Never buffer raw 4 MiB uploads into memory; non-upload routes stay capped at 16 KiB
            val body = if (!isUploadRoute && contentLength > 0) {
                val bodyBytes = ByteArray(contentLength)
                var totalRead = 0
                while (totalRead < contentLength) {
                    val r = input.read(bodyBytes, totalRead, contentLength - totalRead)
                    if (r < 0) {
                        throw HttpRequestException("400 Bad Request", "Incomplete request body")
                    }
                    totalRead += r
                }
                String(bodyBytes, Charsets.UTF_8)
            } else {
                ""
            }

            // Serve unauthenticated static PWA manifest, service worker, and lazily cached icons
            if (path in PUBLIC_ASSET_PATHS) {
                if (method != "GET") {
                    writeJson(
                        socket,
                        "405 Method Not Allowed",
                        JSONObject().put("error", "Method $method not allowed for $path"),
                        extraHeaders = mapOf("Allow" to "GET, OPTIONS")
                    )
                    return
                }
                when (path) {
                    "/manifest.webmanifest" ->
                        writeResponse(socket, "200 OK", "application/manifest+json; charset=utf-8", WebHubTemplates.MANIFEST)
                    "/hub-worker.js" ->
                        writeResponse(socket, "200 OK", "text/javascript; charset=utf-8", WebHubTemplates.WORKER)
                    "/hub-192.png" ->
                        writeBytes(socket, "200 OK", "image/png", WebHubTemplates.getHubIconPng(192))
                    "/hub-512.png" ->
                        writeBytes(socket, "200 OK", "image/png", WebHubTemplates.getHubIconPng(512))
                }
                return
            }

            // Serve themed Web Hub UI at root and ultra-compact Wear OS browser UI at /watch
            if (path == "/" || path == "/index.html" || path == "/watch") {
                if (method != "GET") {
                    writeJson(
                        socket,
                        "405 Method Not Allowed",
                        JSONObject().put("error", "Method $method not allowed for $path"),
                        extraHeaders = mapOf("Allow" to "GET, OPTIONS")
                    )
                    return
                }
                val isWatch = path == "/watch"
                val csp = if (isWatch) {
                    "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none';"
                } else {
                    "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self' http: https:; worker-src 'self'; img-src 'self' blob:; frame-ancestors 'none'; base-uri 'none';"
                }
                writeResponse(
                    socket = socket,
                    status = "200 OK",
                    contentType = "text/html; charset=utf-8",
                    body = WebHubTemplates.themedPage(watch = isWatch, themeCss = activeThemeCss),
                    extraHeaders = mapOf("Content-Security-Policy" to csp)
                )
                return
            }

            val clientIp = socket.inetAddress?.hostAddress ?: "unknown"
            val lockoutSec = remainingLockoutSeconds(clientIp)
            if (lockoutSec > 0L) {
                writeJson(
                    socket,
                    "429 Too Many Requests",
                    JSONObject().put("error", "Too many failed PIN attempts. Try again in ${lockoutSec}s."),
                    extraHeaders = mapOf("Retry-After" to lockoutSec.toString())
                )
                return
            }

            // Authenticate all /api/* routes before executing any action or reading upload streams.
            // /api/events accepts HttpOnly session cookie (issued by POST /api/auth/session) or Authorization Bearer;
            // PINs are never accepted in URL query parameters.
            val bearer = headers["authorization"]?.let { auth ->
                if (auth.startsWith("Bearer ", ignoreCase = true)) auth.substring(7).trim() else null
            }
            val cookieSessionId = if (path == "/api/events") parseCookieValue(headers["cookie"], SESSION_COOKIE_NAME) else null
            val authenticated = isTokenValid(bearer) || (path == "/api/events" && isSseSessionValid(cookieSessionId))

            if (!authenticated) {
                val lockedFor = recordAuthFailure(clientIp)
                if (lockedFor > 0L) {
                    writeJson(
                        socket,
                        "429 Too Many Requests",
                        JSONObject().put("error", "Too many failed PIN attempts. Locked for ${lockedFor}s."),
                        extraHeaders = mapOf("Retry-After" to lockedFor.toString())
                    )
                } else {
                    writeJson(socket, "401 Unauthorized", JSONObject().put("error", "Invalid or missing Access PIN"))
                }
                return
            }
            authThrottles.remove(clientIp)

            // Return 405 Method Not Allowed if the route exists but the HTTP verb is wrong
            val allowedMethods = ROUTE_METHODS[path]
            if (allowedMethods != null && method !in allowedMethods) {
                writeJson(
                    socket,
                    "405 Method Not Allowed",
                    JSONObject().put("error", "Method $method not allowed for $path"),
                    extraHeaders = mapOf("Allow" to (allowedMethods + "OPTIONS").joinToString(", "))
                )
                return
            }

            when {
                isUploadRoute -> {
                    val coordinator = shareCoordinator
                        ?: throw HttpRequestException("409 Conflict", "File sharing unavailable")
                    if (contentLength <= 0) {
                        throw HttpRequestException("400 Bad Request", "Empty upload body")
                    }
                    try {
                        val meta = coordinator.acceptIncomingUpload(input, contentLength, headers["x-file-name"])
                        actionHandler.onWebClientEvent("Web Hub upload received: ${meta.name} (${meta.sizeBytes} B)")
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    } catch (e: WebHubShareCoordinator.ConflictException) {
                        throw HttpRequestException("409 Conflict", e.message ?: "Enable receiving on Android")
                    } catch (e: WebHubShareCoordinator.IncompleteUploadException) {
                        throw HttpRequestException("400 Bad Request", e.message ?: "Incomplete upload body")
                    }
                }

                method == "GET" && path == "/api/files/download" -> {
                    val coordinator = shareCoordinator
                        ?: throw HttpRequestException("404 Not Found", "No shared file")
                    val meta = coordinator.snapshotOutgoing()
                        ?: throw HttpRequestException("404 Not Found", "No shared file")
                    writeStreamedFile(
                        socket = socket,
                        status = "200 OK",
                        contentType = "application/octet-stream",
                        file = meta.file,
                        coordinator = coordinator,
                        extraHeaders = mapOf(
                            "Content-Disposition" to "attachment; filename=\"${meta.name.replace("\"", "_")}\""
                        )
                    )
                }

                method == "GET" && path == "/api/preview" -> {
                    val image = shareCoordinator?.getPreviewFrame()
                        ?: throw HttpRequestException("404 Not Found", "Preview inactive")
                    writeBytes(socket, "200 OK", "image/jpeg", image)
                }

                method == "POST" && path == "/api/auth/session" -> {
                    val sessionId = issueSseSession()
                    writeJson(
                        socket,
                        "200 OK",
                        JSONObject().put("ok", true),
                        extraHeaders = mapOf(
                            "Set-Cookie" to "$SESSION_COOKIE_NAME=$sessionId; HttpOnly; SameSite=Strict; Path=/api/events; Max-Age=${SSE_SESSION_TTL_MS / 1000L}"
                        )
                    )
                }

                method == "GET" && path == "/api/status" -> {
                    writeJson(socket, "200 OK", buildStatusJson())
                }

                method == "GET" && path == "/api/telemetry" -> {
                    val requesterId = queryString.split('&')
                        .firstOrNull { it.startsWith("requesterId=") }
                        ?.substringAfter("requesterId=", "")
                        ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                        ?.trim()
                        .orEmpty()
                    if (!shareTelemetryProvider()) {
                        writeJson(
                            socket,
                            "403 Forbidden",
                            JSONObject().put("error", "Telemetry sharing is disabled in DockLink Settings.")
                        )
                    } else if (!isTelemetryRequesterAllowed(requesterId, clientIp)) {
                        writeJson(
                            socket,
                            "403 Forbidden",
                            JSONObject().put("error", "Telemetry permission revoked for this device.")
                        )
                    } else {
                        val payload = localTelemetryProvider()
                            ?: JSONObject().put("error", "Local telemetry unavailable")
                        writeJson(socket, "200 OK", payload)
                    }
                }

                method == "GET" && path == "/api/events" -> {
                    handleSseStream(socket)
                }

                method == "POST" && path == "/api/input/tap" -> {
                    val json = parseJsonBody(body)
                    val x = json.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f)
                    val y = json.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f)
                    actionHandler.onRemoteTap(x, y)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/swipe" -> {
                    val json = parseJsonBody(body)
                    val x1 = json.optDouble("x1", 0.5).toFloat().coerceIn(0f, 1f)
                    val y1 = json.optDouble("y1", 0.7).toFloat().coerceIn(0f, 1f)
                    val x2 = json.optDouble("x2", 0.5).toFloat().coerceIn(0f, 1f)
                    val y2 = json.optDouble("y2", 0.3).toFloat().coerceIn(0f, 1f)
                    actionHandler.onRemoteSwipe(x1, y1, x2, y2)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/mouse" -> {
                    val json = parseJsonBody(body)
                    val dx = json.optInt("dx", 0).coerceIn(-127, 127)
                    val dy = json.optInt("dy", 0).coerceIn(-127, 127)
                    val wheel = json.optInt("wheel", 0).coerceIn(-127, 127)
                    val click = json.optInt("click", 0).coerceIn(0, 7)
                    actionHandler.onRemoteMouse(dx, dy, wheel, click)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/key" -> {
                    val json = parseJsonBody(body)
                    val keyCode = json.optInt("keyCode", -1)
                    if (keyCode !in ALLOWED_KEYCODES) {
                        writeJson(socket, "400 Bad Request", JSONObject().put("error", "Unsupported keyCode"))
                    } else {
                        actionHandler.onRemoteKey(keyCode)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                method == "POST" && path == "/api/input/media" -> {
                    val json = parseJsonBody(body)
                    val consumer = json.optInt("consumer", 0)
                    val adbKey = json.optInt("adbKey", -1)
                    if (adbKey !in ALLOWED_KEYCODES) {
                        writeJson(socket, "400 Bad Request", JSONObject().put("error", "Unsupported media key"))
                    } else {
                        actionHandler.onRemoteMedia(consumer, adbKey)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                method == "POST" && path == "/api/input/text" -> {
                    val json = parseJsonBody(body)
                    val text = json.optString("text", "").take(240)
                    actionHandler.onRemoteText(text)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/mode" -> {
                    val json = parseJsonBody(body)
                    val mode = RemoteMode.fromId(json.optString("mode", ""))
                    actionHandler.onSelectMode(mode)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true).put("mode", mode.id))
                }

                method == "POST" && path == "/api/stream/toggle" -> {
                    actionHandler.onToggleStream()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/display/reset" -> {
                    actionHandler.onResetDisplay()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/adb/shell" -> {
                    if (!allowRemoteAdbShellProvider()) {
                        writeJson(
                            socket,
                            "403 Forbidden",
                            JSONObject().put("error", "Remote ADB Shell is disabled. Enable it in DockLink Settings > Security.")
                        )
                    } else {
                        val json = parseJsonBody(body)
                        val cmd = json.optString("command", "").trim().take(200)
                        if (cmd.isBlank()) {
                            writeJson(socket, "400 Bad Request", JSONObject().put("error", "Empty command"))
                        } else {
                            val out = actionHandler.onRunAdbShell(cmd)
                            writeJson(socket, "200 OK", JSONObject().put("ok", true).put("output", out))
                        }
                    }
                }

                method == "GET" && path == "/api/clipboard" -> {
                    val clip = actionHandler.getClipboardText()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true).put("text", clip))
                }

                method == "POST" && path == "/api/clipboard" -> {
                    val json = parseJsonBody(body)
                    val text = json.optString("text", "").take(4000)
                    actionHandler.onSetClipboardText(text)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "GET" && path == "/api/watch/sync" -> {
                    val snap = statusProvider()
                    val shortcutsArr = JSONArray()
                    snap.customShortcuts.forEach { s ->
                        shortcutsArr.put(
                            JSONObject()
                                .put("slug", s.slug)
                                .put("title", s.title)
                                .put("category", s.category)
                        )
                    }
                    writeJson(
                        socket,
                        "200 OK",
                        JSONObject()
                            .put("themeMode", snap.themeModeId)
                            .put("accentPreset", snap.accentPresetId)
                            .put("homePcMacConfigured", snap.homePcMacConfigured)
                            .put("shortcuts", shortcutsArr)
                    )
                }

                method == "POST" && path == "/api/watch/ping" -> {
                    actionHandler.onPingDevice()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/shortcut/launch" -> {
                    val json = parseJsonBody(body)
                    val shortcutId = json.optString("id", "").take(32)
                    if (shortcutId !in ALLOWED_SHORTCUTS) {
                        val isCustom = statusProvider().customShortcuts.any { it.slug == shortcutId }
                        if (!isCustom) {
                            writeJson(socket, "400 Bad Request", JSONObject().put("error", "Unknown shortcut"))
                        } else {
                            actionHandler.onLaunchShortcut(shortcutId)
                            writeJson(socket, "200 OK", JSONObject().put("ok", true))
                        }
                    } else {
                        actionHandler.onLaunchShortcut(shortcutId)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                method == "POST" && path == "/api/home/refresh" -> {
                    actionHandler.onRefreshHomePc()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/home/wake" -> {
                    actionHandler.onWakeHomePc()
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/home/ping" -> {
                    val json = parseJsonBody(body)
                    val peerIp = json.optString("ip", "").trim().take(64)
                    val peerName = json.optString("name", peerIp).trim().take(64)
                    if (peerIp.isBlank() || !peerIp.all { it.isLetterOrDigit() || it == '.' || it == ':' || it == '-' }) {
                        writeJson(socket, "400 Bad Request", JSONObject().put("error", "Invalid peer IP"))
                    } else {
                        actionHandler.onPingHomePeer(peerIp, peerName)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                else -> {
                    writeJson(socket, "404 Not Found", JSONObject().put("error", "Route not found"))
                }
            }
        } catch (e: HttpRequestException) {
            runCatching {
                writeJson(socket, e.status, JSONObject().put("error", e.message), e.extraHeaders)
            }
        } catch (e: JSONException) {
            runCatching {
                writeJson(socket, "400 Bad Request", JSONObject().put("error", "Malformed JSON payload"))
            }
        } catch (_: SocketTimeoutException) {
            runCatching {
                writeJson(socket, "408 Request Timeout", JSONObject().put("error", "Request timed out"))
            }
        } catch (e: Exception) {
            if (!socket.isClosed) {
                runCatching {
                    writeJson(
                        socket,
                        "500 Internal Server Error",
                        JSONObject().put("error", e.message ?: "Internal server error")
                    )
                }
            }
        } finally {
            activeSockets.remove(socket)
            runCatching { socket.close() }
        }
    }

    /**
     * Reads a single CRLF/LF-terminated ASCII header line directly from the byte stream so that
     * subsequent body reads are 100% byte-aligned (fixing multi-byte UTF-8 Content-Length hangs).
     */
    private fun readAsciiLine(input: BufferedInputStream, maxBytes: Int): String? {
        val baos = ByteArrayOutputStream(128)
        var readAny = false
        while (true) {
            val b = input.read()
            if (b < 0) {
                return if (readAny) baos.toString(Charsets.ISO_8859_1.name()) else null
            }
            readAny = true
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val end = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) bytes.size - 1 else bytes.size
                return String(bytes, 0, end, Charsets.ISO_8859_1)
            }
            if (baos.size() >= maxBytes) {
                throw HttpRequestException("431 Request Header Fields Too Large", "Header line exceeded $maxBytes bytes")
            }
            baos.write(b)
        }
    }

    private fun parseJsonBody(body: String): JSONObject {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) {
            throw JSONException("Empty JSON body")
        }
        return JSONObject(trimmed)
    }

    private suspend fun handleSseStream(socket: Socket) {
        socket.soTimeout = 0
        val count = sseClientCounter.incrementAndGet()
        _activeClientCount.value = count
        actionHandler.onWebClientEvent("Web Hub monitor connected (${socket.inetAddress.hostAddress})")
        try {
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            writer.write(
                "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: text/event-stream; charset=utf-8\r\n" +
                    "Cache-Control: no-cache\r\n" +
                    "Connection: keep-alive\r\n" +
                    "X-Content-Type-Options: nosniff\r\n\r\n"
            )
            writer.flush()

            while (currentCoroutineContext().isActive && !socket.isClosed && _isRunning.value) {
                val payload = buildStatusJson().toString()
                writer.write("data: $payload\n\n")
                writer.flush()
                delay(1_000L)
            }
        } catch (_: Exception) {
            // Client closed stream or server stopped
        } finally {
            val remaining = sseClientCounter.decrementAndGet().coerceAtLeast(0)
            _activeClientCount.value = remaining
        }
    }

    private fun buildStatusJson(): JSONObject {
        val snap = statusProvider()
        val pc = snap.homePc
        return JSONObject().apply {
            put("shellAllowed", allowRemoteAdbShellProvider())
            put("previewReady", shareCoordinator?.isPreviewReady() == true)
            put("uploadReady", shareCoordinator?.acceptingUpload?.value == true)
            put("downloadName", shareCoordinator?.outgoingFile?.value?.name.orEmpty())
            put("themeCss", activeThemeCss)
            put("dock", JSONObject().apply {
                put("lanIp", snap.network.lanIp ?: "Unavailable")
                put("tailscaleIp", snap.network.tailscaleIp ?: "Inactive")
                put("tailscaleActive", snap.network.isTailscaleActive)
                put("batteryPct", snap.network.dockBatteryPct)
                put("charging", snap.network.dockIsCharging)
                put("tempC", snap.network.dockTempC)
                put("port", boundPort)
                put("clients", _activeClientCount.value)
            })
            put("adb", JSONObject().apply {
                put("state", snap.adbState.name)
                put("endpoint", snap.connectedEndpoint ?: "None")
                put("model", snap.deviceTelemetry.model)
                put("androidVersion", snap.deviceTelemetry.androidVersion)
                put("batteryPct", snap.deviceTelemetry.batteryLevel)
                put("resolution", snap.deviceTelemetry.resolution)
            })
            put("stream", JSONObject().apply {
                put("active", snap.streamTelemetry.isStreaming)
                put("mode", snap.activeMode.id)
                put("modeTitle", snap.activeMode.title)
                put("transport", snap.streamTelemetry.transportLabel)
                put("fps", String.format(Locale.US, "%.1f", snap.streamTelemetry.fps))
                put("latencyMs", String.format(Locale.US, "%.1f", snap.streamTelemetry.decodeLatencyMs))
                put("bitrateMbps", String.format(Locale.US, "%.2f", snap.streamTelemetry.bitrateMbps))
                put("codec", snap.streamTelemetry.codecName)
                put("status", snap.streamTelemetry.statusDetail)
            })
            put("homePc", JSONObject().apply {
                put("configuredUrl", pc.configuredUrl)
                put("resolvedHost", pc.resolvedHost)
                put("macConfigured", pc.macConfigured || snap.homePcMacConfigured)
                put("isRefreshing", pc.isRefreshing)
                put("deviceName", pc.deviceName)
                put("tailscaleState", pc.tailscaleState)
                put("tailscaleIp", pc.tailscaleIp)
                put("uptimeSeconds", pc.uptimeSeconds ?: JSONObject.NULL)
                put("lastUpdatedMs", pc.lastUpdatedMs)
                put("error", pc.error ?: "")
                put("cpuPercent", pc.cpuPercent ?: JSONObject.NULL)
                put("gpuPercent", pc.gpuPercent ?: JSONObject.NULL)
                put("gpuTempC", pc.gpuTempC ?: JSONObject.NULL)
                put("ramPercent", pc.ramPercent ?: JSONObject.NULL)
                put("ramUsedGiB", pc.ramUsedGiB ?: JSONObject.NULL)
                put("ramTotalGiB", pc.ramTotalGiB ?: JSONObject.NULL)
                put("vramUsedMiB", pc.vramUsedMiB ?: JSONObject.NULL)
                put("vramTotalMiB", pc.vramTotalMiB ?: JSONObject.NULL)
                put("rxMbps", pc.rxMbps ?: JSONObject.NULL)
                put("txMbps", pc.txMbps ?: JSONObject.NULL)
                put("readMBps", pc.readMBps ?: JSONObject.NULL)
                put("writeMBps", pc.writeMBps ?: JSONObject.NULL)
                put("qbitPort", pc.qbitPort ?: JSONObject.NULL)
                val portsJson = JSONObject()
                pc.ports.forEach { (port, state) -> portsJson.put(port.toString(), state) }
                put("ports", portsJson)
                val appsArr = JSONArray()
                pc.apps.forEach { a ->
                    appsArr.put(
                        JSONObject()
                            .put("title", a.title)
                            .put("headline", a.headline)
                            .put("detail", a.detail)
                            .put("ok", a.isOk)
                    )
                }
                put("apps", appsArr)
                val peersArr = JSONArray()
                pc.peers.forEach { p ->
                    peersArr.put(
                        JSONObject()
                            .put("name", p.name)
                            .put("os", p.os)
                            .put("ip", p.ip)
                            .put("online", p.online ?: JSONObject.NULL)
                            .put("path", p.path)
                    )
                }
                put("peers", peersArr)
            })
            val shortcutsArr = JSONArray()
            snap.customShortcuts.forEach { s ->
                shortcutsArr.put(
                    JSONObject()
                        .put("slug", s.slug)
                        .put("title", s.title)
                        .put("category", s.category)
                )
            }
            put("shortcuts", shortcutsArr)
            put("logs", JSONArray(snap.recentLogs.takeLast(12)))
        }
    }

    private fun isTokenValid(candidate: String?): Boolean {
        val expected = accessToken
        if (expected.isBlank() || candidate.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8)
        )
    }

    private fun remainingLockoutSeconds(clientIp: String, nowMs: Long = System.currentTimeMillis()): Long {
        val rec = authThrottles[clientIp] ?: return 0L
        val rem = rec.lockedUntilMs - nowMs
        return if (rem > 0L) (rem + 999L) / 1000L else 0L
    }

    private fun recordAuthFailure(clientIp: String, nowMs: Long = System.currentTimeMillis()): Long {
        val prev = authThrottles[clientIp] ?: AuthThrottle()
        val failures = prev.failures + 1
        return if (failures >= MAX_PIN_FAILURES) {
            authThrottles[clientIp] = AuthThrottle(failures = 0, lockedUntilMs = nowMs + PIN_LOCKOUT_MS)
            PIN_LOCKOUT_MS / 1000L
        } else {
            authThrottles[clientIp] = AuthThrottle(failures = failures, lockedUntilMs = 0L)
            0L
        }
    }

    private fun issueSseSession(nowMs: Long = System.currentTimeMillis()): String {
        sseSessions.entries.removeIf { it.value < nowMs }
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        sseSessions[token] = nowMs + SSE_SESSION_TTL_MS
        return token
    }

    private fun isSseSessionValid(candidate: String?, nowMs: Long = System.currentTimeMillis()): Boolean {
        val clean = candidate?.trim().orEmpty()
        if (clean.isBlank()) return false
        val expiry = sseSessions[clean] ?: return false
        if (expiry < nowMs) {
            sseSessions.remove(clean)
            return false
        }
        return true
    }

    private fun parseCookieValue(cookieHeader: String?, name: String): String? {
        if (cookieHeader.isNullOrBlank()) return null
        return cookieHeader.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.trim()
    }

    private fun writeJson(
        socket: Socket,
        status: String,
        json: JSONObject,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        writeResponse(socket, status, "application/json; charset=utf-8", json.toString(), extraHeaders)
    }

    private fun writeResponse(
        socket: Socket,
        status: String,
        contentType: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        writeBytes(socket, status, contentType, body.toByteArray(Charsets.UTF_8), extraHeaders)
    }

    private fun writeBytes(
        socket: Socket,
        status: String,
        contentType: String,
        bytes: ByteArray,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val out = socket.getOutputStream()
        writeHeaders(out, status, contentType, bytes.size.toLong(), extraHeaders)
        if (bytes.isNotEmpty()) {
            out.write(bytes)
        }
        out.flush()
    }

    private fun writeStreamedFile(
        socket: Socket,
        status: String,
        contentType: String,
        file: File,
        coordinator: WebHubShareCoordinator,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val out = socket.getOutputStream()
        writeHeaders(out, status, contentType, file.length(), extraHeaders)
        coordinator.streamFileTo(file, out)
    }

    private fun writeHeaders(
        out: java.io.OutputStream,
        status: String,
        contentType: String,
        contentLength: Long,
        extraHeaders: Map<String, String>
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(status).append("\r\n")
        sb.append("Content-Type: ").append(contentType).append("\r\n")
        sb.append("Content-Length: ").append(contentLength).append("\r\n")
        sb.append("Cache-Control: no-store\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\n")
        sb.append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    companion object {
        private const val MAX_BODY_BYTES = 16_384
        private const val MAX_HEADER_COUNT = 40
        private const val MAX_HEADER_LINE_BYTES = 4_096
        private const val MAX_TOTAL_HEADER_BYTES = 16_384
        private const val MAX_CONCURRENT_CLIENTS = 24
        private const val MAX_PIN_FAILURES = 5
        private const val PIN_LOCKOUT_MS = 60_000L
        private const val SSE_SESSION_TTL_MS = 15 * 60_000L
        private const val SESSION_COOKIE_NAME = "docklink_sid"
        private val ALLOWED_KEYCODES = setOf(3, 4, 24, 25, 26, 66, 67, 85, 87, 88, 164, 187)
        private val ALLOWED_SHORTCUTS = setOf("moonlight", "sunshine", "tailscale", "web_hub", "wake_pc")
        private val PUBLIC_ASSET_PATHS = setOf(
            "/manifest.webmanifest",
            "/hub-worker.js",
            "/hub-192.png",
            "/hub-512.png"
        )

        @Volatile
        private var activeThemeCss: String = WebHubTemplates.DEFAULT_THEME_CSS

        /**
         * Updates the active CSS custom properties served on `/`, `/watch`, and `/api/status` + SSE.
         * Receives an immutable pre-formatted CSS string from the UI theme layer.
         */
        fun updateThemeCss(css: String) {
            if (css.isNotBlank()) {
                activeThemeCss = css
            }
        }

        fun currentThemeCss(): String = activeThemeCss

        private val ROUTE_METHODS: Map<String, Set<String>> = mapOf(
            "/" to setOf("GET"),
            "/index.html" to setOf("GET"),
            "/watch" to setOf("GET"),
            "/manifest.webmanifest" to setOf("GET"),
            "/hub-worker.js" to setOf("GET"),
            "/hub-192.png" to setOf("GET"),
            "/hub-512.png" to setOf("GET"),
            "/api/files/upload" to setOf("POST"),
            "/api/files/download" to setOf("GET"),
            "/api/preview" to setOf("GET"),
            "/api/auth/session" to setOf("POST"),
            "/api/status" to setOf("GET"),
            "/api/telemetry" to setOf("GET"),
            "/api/events" to setOf("GET"),
            "/api/clipboard" to setOf("GET", "POST"),
            "/api/watch/sync" to setOf("GET"),
            "/api/watch/ping" to setOf("POST"),
            "/api/input/tap" to setOf("POST"),
            "/api/input/swipe" to setOf("POST"),
            "/api/input/mouse" to setOf("POST"),
            "/api/input/key" to setOf("POST"),
            "/api/input/media" to setOf("POST"),
            "/api/input/text" to setOf("POST"),
            "/api/mode" to setOf("POST"),
            "/api/stream/toggle" to setOf("POST"),
            "/api/display/reset" to setOf("POST"),
            "/api/adb/shell" to setOf("POST"),
            "/api/shortcut/launch" to setOf("POST"),
            "/api/home/refresh" to setOf("POST"),
            "/api/home/wake" to setOf("POST"),
            "/api/home/ping" to setOf("POST")
        )
    }
}
