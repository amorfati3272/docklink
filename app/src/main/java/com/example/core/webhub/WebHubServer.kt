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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * Embedded pure-Kotlin HTTP/1.1 + SSE Web Hub server running directly on the Android dock.
 * Provides LAN & Tailscale browser clients with real-time monitoring telemetry and PIN-protected
 * remote input (touchpad tap/swipe, keyboard text, hardware keys, mode switcher, and shortcuts).
 */
class WebHubServer(
    private val statusProvider: () -> HubStatusSnapshot,
    private val actionHandler: HubActionHandler
) {
    data class HubStatusSnapshot(
        val network: NetworkSnapshot,
        val adbState: AdbConnectionState,
        val connectedEndpoint: String?,
        val deviceTelemetry: DeviceTelemetry,
        val streamTelemetry: StreamTelemetry,
        val activeMode: RemoteMode,
        val recentLogs: List<String>
    )

    interface HubActionHandler {
        fun onRemoteTap(normX: Float, normY: Float)
        fun onRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float)
        fun onRemoteMouse(dx: Int, dy: Int, wheel: Int, clickButton: Int)
        fun onRemoteKey(keyCode: Int)
        fun onRemoteText(text: String)
        fun onSelectMode(mode: RemoteMode)
        fun onLaunchShortcut(shortcutId: String)
        fun onWebClientEvent(message: String)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile private var accessToken: String = ""
    @Volatile private var boundPort: Int = 8765
    private val clientCounter = AtomicInteger(0)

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
    }

    fun start(port: Int, token: String): Result<Int> {
        stop()
        val safePort = port.coerceIn(1024, 65535)
        accessToken = token
        _lastError.value = null

        return runCatching {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress("0.0.0.0", safePort), 32)
            serverSocket = srv
            boundPort = safePort
            _activePort.value = safePort
            _isRunning.value = true

            acceptJob = scope.launch {
                while (isActive && !srv.isClosed) {
                    try {
                        val client = srv.accept()
                        launch { handleClient(client) }
                    } catch (_: Exception) {
                        if (srv.isClosed) break
                    }
                }
            }
            safePort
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
        _activeClientCount.value = 0
    }

    private suspend fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 12_000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1]
            val path = rawPath.substringBefore("?")
            val queryString = rawPath.substringAfter("?", "")

            val headers = mutableMapOf<String, String>()
            var headerLine = reader.readLine()
            var headerCount = 0
            while (!headerLine.isNullOrEmpty() && headerCount < 40) {
                val idx = headerLine.indexOf(':')
                if (idx > 0) {
                    val key = headerLine.substring(0, idx).trim().lowercase()
                    val value = headerLine.substring(idx + 1).trim()
                    headers[key] = value
                }
                headerCount++
                headerLine = reader.readLine()
            }

            val contentLength = (headers["content-length"]?.toIntOrNull() ?: 0).coerceIn(0, MAX_BODY_BYTES)
            val bodyChars = CharArray(contentLength)
            var totalRead = 0
            while (totalRead < contentLength) {
                val r = reader.read(bodyChars, totalRead, contentLength - totalRead)
                if (r < 0) break
                totalRead += r
            }
            val body = String(bodyChars, 0, totalRead)

            // Serve static Web Hub UI at root without requiring token (UI prompts for PIN in-memory)
            if (method == "GET" && (path == "/" || path == "/index.html")) {
                writeResponse(
                    socket = socket,
                    status = "200 OK",
                    contentType = "text/html; charset=utf-8",
                    body = WEB_HUB_HTML,
                    extraHeaders = mapOf(
                        "Content-Security-Policy" to "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self';"
                    )
                )
                return
            }

            // All API routes require matching PIN token via Authorization: Bearer <PIN>
            // (SSE EventSource uses header or ?token= because native EventSource does not support custom headers)
            val bearer = headers["authorization"]?.removePrefix("Bearer ")?.trim()
            val queryToken = parseQueryParam(queryString, "token")
            val providedToken = bearer ?: if (path == "/api/events") queryToken else null

            if (!isTokenValid(providedToken)) {
                writeJson(socket, "401 Unauthorized", JSONObject().put("error", "Invalid or missing Access PIN"))
                return
            }

            when {
                method == "GET" && path == "/api/status" -> {
                    writeJson(socket, "200 OK", buildStatusJson())
                }

                method == "GET" && path == "/api/events" -> {
                    handleSseStream(socket)
                }

                method == "POST" && path == "/api/input/tap" -> {
                    val json = JSONObject(body)
                    val x = json.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f)
                    val y = json.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f)
                    actionHandler.onRemoteTap(x, y)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/swipe" -> {
                    val json = JSONObject(body)
                    val x1 = json.optDouble("x1", 0.5).toFloat().coerceIn(0f, 1f)
                    val y1 = json.optDouble("y1", 0.7).toFloat().coerceIn(0f, 1f)
                    val x2 = json.optDouble("x2", 0.5).toFloat().coerceIn(0f, 1f)
                    val y2 = json.optDouble("y2", 0.3).toFloat().coerceIn(0f, 1f)
                    actionHandler.onRemoteSwipe(x1, y1, x2, y2)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/mouse" -> {
                    val json = JSONObject(body)
                    val dx = json.optInt("dx", 0).coerceIn(-127, 127)
                    val dy = json.optInt("dy", 0).coerceIn(-127, 127)
                    val wheel = json.optInt("wheel", 0).coerceIn(-127, 127)
                    val click = json.optInt("click", 0).coerceIn(0, 7)
                    actionHandler.onRemoteMouse(dx, dy, wheel, click)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/input/key" -> {
                    val json = JSONObject(body)
                    val keyCode = json.optInt("keyCode", -1)
                    if (keyCode !in ALLOWED_KEYCODES) {
                        writeJson(socket, "400 Bad Request", JSONObject().put("error", "Unsupported keyCode"))
                    } else {
                        actionHandler.onRemoteKey(keyCode)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                method == "POST" && path == "/api/input/text" -> {
                    val json = JSONObject(body)
                    val text = json.optString("text", "").take(120)
                    actionHandler.onRemoteText(text)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true))
                }

                method == "POST" && path == "/api/mode" -> {
                    val json = JSONObject(body)
                    val mode = RemoteMode.fromId(json.optString("mode", ""))
                    actionHandler.onSelectMode(mode)
                    writeJson(socket, "200 OK", JSONObject().put("ok", true).put("mode", mode.id))
                }

                method == "POST" && path == "/api/shortcut/launch" -> {
                    val json = JSONObject(body)
                    val shortcutId = json.optString("id", "").take(32)
                    if (shortcutId !in ALLOWED_SHORTCUTS) {
                        writeJson(socket, "400 Bad Request", JSONObject().put("error", "Unknown shortcut"))
                    } else {
                        actionHandler.onLaunchShortcut(shortcutId)
                        writeJson(socket, "200 OK", JSONObject().put("ok", true))
                    }
                }

                else -> {
                    writeJson(socket, "404 Not Found", JSONObject().put("error", "Route not found"))
                }
            }
        } catch (_: Exception) {
            runCatching {
                writeJson(socket, "400 Bad Request", JSONObject().put("error", "Malformed request"))
            }
        } finally {
            runCatching { socket.close() }
        }
    }

    private suspend fun handleSseStream(socket: Socket) {
        socket.soTimeout = 0
        val count = clientCounter.incrementAndGet()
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

            while (!socket.isClosed && _isRunning.value) {
                val payload = buildStatusJson().toString()
                writer.write("data: $payload\n\n")
                writer.flush()
                delay(1_000L)
            }
        } catch (_: Exception) {
            // Client closed stream
        } finally {
            val remaining = (clientCounter.decrementAndGet()).coerceAtLeast(0)
            _activeClientCount.value = remaining
        }
    }

    private fun buildStatusJson(): JSONObject {
        val snap = statusProvider()
        return JSONObject().apply {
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
                put("fps", String.format("%.1f", snap.streamTelemetry.fps))
                put("latencyMs", String.format("%.1f", snap.streamTelemetry.decodeLatencyMs))
                put("bitrateMbps", String.format("%.2f", snap.streamTelemetry.bitrateMbps))
                put("codec", snap.streamTelemetry.codecName)
                put("status", snap.streamTelemetry.statusDetail)
            })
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

    private fun parseQueryParam(query: String, key: String): String? {
        if (query.isBlank()) return null
        return query.split("&")
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) pair.substring(0, idx) to pair.substring(idx + 1) else null
            }
            .firstOrNull { it.first == key }
            ?.second
    }

    private fun writeJson(socket: Socket, status: String, json: JSONObject) {
        writeResponse(socket, status, "application/json; charset=utf-8", json.toString())
    }

    private fun writeResponse(
        socket: Socket,
        status: String,
        contentType: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val out = socket.getOutputStream()
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(status).append("\r\n")
        sb.append("Content-Type: ").append(contentType).append("\r\n")
        sb.append("Content-Length: ").append(bytes.size).append("\r\n")
        sb.append("Cache-Control: no-store\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\n")
        sb.append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    companion object {
        private const val MAX_BODY_BYTES = 8192
        private val ALLOWED_KEYCODES = setOf(3, 4, 24, 25, 26, 66, 67, 85, 87, 88, 187)
        private val ALLOWED_SHORTCUTS = setOf("moonlight", "sunshine", "tailscale")

        // Self-contained responsive dark Web Hub UI using strictly textContent (zero innerHTML) and in-memory token auth
        private val WEB_HUB_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>DockLink Web Hub</title>
<style>
  :root{--bg:#0B0E14;--card:#121722;--border:#263248;--cyan:#22D3EE;--emerald:#10B981;--amber:#F59E0B;--rose:#F43F5E;--text:#F1F5F9;--muted:#94A3B8;}
  *{box-sizing:border-box;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
  body{margin:0;background:var(--bg);color:var(--text);padding:16px;max-width:980px;margin-inline:auto}
  header{display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid var(--border);padding-bottom:12px;margin-bottom:16px}
  .brand{font-weight:700;font-size:1.25rem;letter-spacing:.04em;color:var(--cyan)}
  .badge{font-size:.75rem;padding:4px 10px;border-radius:99px;background:#1A2232;border:1px solid var(--border);color:var(--emerald)}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(290px,1fr));gap:14px}
  .card{background:var(--card);border:1px solid var(--border);border-radius:14px;padding:16px}
  h2{margin:0 0 12px;font-size:.92rem;text-transform:uppercase;letter-spacing:.08em;color:var(--muted)}
  .stat-row{display:flex;justify-content:space-between;padding:6px 0;border-bottom:1px solid #1E293B;font-size:.9rem}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;color:var(--cyan)}
  .btn-row{display:flex;flex-wrap:wrap;gap:8px;margin-top:10px}
  button{background:#1A2232;color:var(--text);border:1px solid var(--border);border-radius:10px;padding:10px 14px;font-weight:600;cursor:pointer;min-height:44px}
  button:hover{border-color:var(--cyan);color:var(--cyan)}
  button.primary{background:var(--cyan);color:#06121A;border-color:var(--cyan)}
  input{width:100%;padding:10px 12px;border-radius:10px;border:1px solid var(--border);background:#0D121B;color:var(--text);font-size:.95rem}
  #pad{width:100%;height:210px;border-radius:12px;background:radial-gradient(circle at center,#172033,#0D121B);border:1px dashed var(--cyan);display:flex;align-items:center;justify-content:center;color:var(--muted);touch-action:none;user-select:none;cursor:crosshair}
  #logs{font-family:ui-monospace,monospace;font-size:.78rem;background:#090C11;border:1px solid var(--border);border-radius:10px;padding:10px;height:150px;overflow:auto;white-space:pre-wrap;color:#CBD5E1}
  .hidden{display:none}
</style>
</head>
<body>
<header>
  <div class="brand">DOCKLINK // WEB HUB</div>
  <div id="connBadge" class="badge">Locked</div>
</header>

<section id="authCard" class="card" style="max-width:420px;margin:40px auto">
  <h2>Enter Dock Access PIN</h2>
  <p style="color:var(--muted);font-size:.88rem;margin-top:0">Check the Web Hub screen on your DockLink Android device for the active Access PIN.</p>
  <input id="pinInput" type="password" inputmode="numeric" placeholder="6-digit Access PIN"/>
  <div class="btn-row">
    <button class="primary" id="unlockBtn" style="width:100%">Unlock Remote Monitor &amp; Input</button>
  </div>
  <p id="authErr" style="color:var(--rose);font-size:.85rem;margin-bottom:0"></p>
</section>

<main id="hubMain" class="hidden">
  <div class="grid">
    <section class="card">
      <h2>Live Dock &amp; Stream Monitor</h2>
      <div class="stat-row"><span>ADB Target</span><span id="mTarget" class="mono">-</span></div>
      <div class="stat-row"><span>Target Device</span><span id="mModel" class="mono">-</span></div>
      <div class="stat-row"><span>Active Mode</span><span id="mMode" class="mono">-</span></div>
      <div class="stat-row"><span>Transport</span><span id="mTransport" class="mono">-</span></div>
      <div class="stat-row"><span>FPS / Decode</span><span id="mPerf" class="mono">-</span></div>
      <div class="stat-row"><span>Dock Battery</span><span id="mDockBatt" class="mono">-</span></div>
      <div class="stat-row"><span>Tailscale Mesh</span><span id="mTailscale" class="mono">-</span></div>
    </section>

    <section class="card">
      <h2>Remote Trackpad Input</h2>
      <div id="pad">Tap or Drag to Control Target</div>
      <div class="btn-row">
        <button data-key="4">Back</button>
        <button data-key="3">Home</button>
        <button data-key="187">Recents</button>
        <button data-key="26">Power</button>
        <button data-key="24">Vol +</button>
        <button data-key="25">Vol -</button>
      </div>
    </section>

    <section class="card">
      <h2>Remote Keyboard &amp; Modes</h2>
      <div style="display:flex;gap:8px">
        <input id="textInput" type="text" placeholder="Type text to inject..."/>
        <button class="primary" id="sendTextBtn">Send</button>
      </div>
      <div class="btn-row">
        <button data-mode="virtual_display">Dock Mode</button>
        <button data-mode="mirror">Mirror Mode</button>
        <button data-mode="game_mode">Game Mode</button>
        <button data-mode="input_mode">Input Mode</button>
        <button data-mode="mic_audio">Audio Mode</button>
        <button data-mode="remote_cam">Camera Mode</button>
      </div>
      <h2 style="margin-top:16px">Ecosystem Shortcuts</h2>
      <div class="btn-row">
        <button data-shortcut="moonlight">Launch Moonlight</button>
        <button data-shortcut="sunshine">Open Sunshine</button>
        <button data-shortcut="tailscale">Open Tailscale</button>
      </div>
    </section>

    <section class="card">
      <h2>Live Telemetry Feed</h2>
      <div id="logs">Waiting for events...</div>
    </section>
  </div>
</main>

<script>
(function(){
  let authToken = '';
  let sse = null;
  const authCard = document.getElementById('authCard');
  const hubMain = document.getElementById('hubMain');
  const badge = document.getElementById('connBadge');
  const authErr = document.getElementById('authErr');

  async function api(path, body) {
    const res = await fetch(path, {
      method: body ? 'POST' : 'GET',
      headers: {
        'Authorization': 'Bearer ' + authToken,
        'Content-Type': 'application/json'
      },
      body: body ? JSON.stringify(body) : undefined
    });
    if (!res.ok) throw new Error('HTTP ' + res.status);
    return res.json();
  }

  function renderStatus(d) {
    document.getElementById('mTarget').textContent = d.adb.state + ' (' + d.adb.endpoint + ')';
    document.getElementById('mModel').textContent = d.adb.model + ' • ' + d.adb.batteryPct + '%';
    document.getElementById('mMode').textContent = d.stream.modeTitle;
    document.getElementById('mTransport').textContent = d.stream.transport;
    document.getElementById('mPerf').textContent = d.stream.fps + ' fps / ' + d.stream.latencyMs + ' ms';
    document.getElementById('mDockBatt').textContent = d.dock.batteryPct + '% • ' + d.dock.tempC + '°C';
    document.getElementById('mTailscale').textContent = d.dock.tailscaleActive ? d.dock.tailscaleIp : 'Inactive';
    document.getElementById('logs').textContent = (d.logs || []).join('\n');
  }

  document.getElementById('unlockBtn').addEventListener('click', async () => {
    authErr.textContent = '';
    authToken = document.getElementById('pinInput').value.trim();
    try {
      const status = await api('/api/status');
      renderStatus(status);
      authCard.classList.add('hidden');
      hubMain.classList.remove('hidden');
      badge.textContent = 'Live Telemetry';
      if (sse) sse.close();
      sse = new EventSource('/api/events?token=' + encodeURIComponent(authToken));
      sse.onmessage = (e) => {
        try { renderStatus(JSON.parse(e.data)); } catch(_) {}
      };
      sse.onerror = () => { badge.textContent = 'Reconnecting...'; };
    } catch (_) {
      authErr.textContent = 'Invalid Access PIN. Check DockLink on your device.';
    }
  });

  document.querySelectorAll('[data-key]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/input/key', { keyCode: Number(btn.dataset.key) }));
  });
  document.querySelectorAll('[data-mode]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/mode', { mode: btn.dataset.mode }));
  });
  document.querySelectorAll('[data-shortcut]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/shortcut/launch', { id: btn.dataset.shortcut }));
  });
  document.getElementById('sendTextBtn').addEventListener('click', () => {
    const inp = document.getElementById('textInput');
    if (!inp.value.trim()) return;
    api('/api/input/text', { text: inp.value });
    inp.value = '';
  });

  const pad = document.getElementById('pad');
  let startPos = null;
  function norm(e) {
    const r = pad.getBoundingClientRect();
    return {
      x: Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)),
      y: Math.max(0, Math.min(1, (e.clientY - r.top) / r.height))
    };
  }
  pad.addEventListener('pointerdown', (e) => { startPos = norm(e); });
  pad.addEventListener('pointerup', (e) => {
    if (!startPos) return;
    const end = norm(e);
    const dist = Math.hypot(end.x - startPos.x, end.y - startPos.y);
    if (dist < 0.04) {
      api('/api/input/tap', end);
    } else {
      api('/api/input/swipe', { x1: startPos.x, y1: startPos.y, x2: end.x, y2: end.y });
    }
    startPos = null;
  });
})();
</script>
</body>
</html>
""".trimIndent()
    }
}
