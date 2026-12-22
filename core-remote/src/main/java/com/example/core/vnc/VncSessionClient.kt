package com.example.core.vnc

import android.graphics.Bitmap
import android.view.MotionEvent
import com.example.core.network.NetworkEndpointUtils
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
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin RFB (VNC 3.3 / 3.7 / 3.8) socket handshake & session client.
 * Performs real TCP connection, parses the server RFB protocol banner, and inspects advertised
 * security mechanisms (None, VNC Auth, VeNCrypt/TLS, Tight, Apple ARD, etc.).
 */
class VncSessionClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(VncSessionState())
    val state: StateFlow<VncSessionState> = _state.asStateFlow()

    private val _framebuffer = MutableStateFlow<Bitmap?>(null)
    val framebuffer: StateFlow<Bitmap?> = _framebuffer.asStateFlow()

    private val socketLock = Any()
    private val outputLock = Any()
    @Volatile
    private var activeSocket: Socket? = null
    @Volatile
    private var desktopWidth: Int = 1920
    @Volatile
    private var desktopHeight: Int = 1080
    @Volatile
    private var cursorX: Int = 960
    @Volatile
    private var cursorY: Int = 540
    @Volatile
    private var activeButtonMask: Int = 0
    @Volatile
    private var inputReady: Boolean = false
    private var connectJob: Job? = null
    private var probeJob: Job? = null
    private var drainJob: Job? = null
    private val connectGen = AtomicLong(0L)
    private val probeGen = AtomicLong(0L)

    fun isInputReady(): Boolean = inputReady && activeSocket?.isClosed == false

    fun probeHost(
        rawHost: String,
        defaultPort: Int = 5900,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val (host, port) = parseHostPort(rawHost, defaultPort)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a VNC host IP or hostname") }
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
                statusDetail = "Probing RFB $host:$port…"
            )
        }
        probeJob = scope.launch {
            try {
                val result = performRfbProbe(host, port)
                if (gen != probeGen.get()) return@launch
                result.onSuccess { info ->
                    val secLabel = if (info.securityTypes.isNotEmpty()) info.securityTypes.joinToString(", ") else "Unknown"
                    _state.update {
                        it.copy(
                            isProbing = false,
                            rfbVersion = info.rfbVersion,
                            securityTypes = info.securityTypes,
                            latencyMs = info.latencyMs,
                            statusDetail = "${info.rfbVersion} · ${info.latencyMs}ms · $secLabel",
                            error = null
                        )
                    }
                    onLog("VNC probe OK: $host:$port (${info.rfbVersion}, ${info.latencyMs}ms, $secLabel)")
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    _state.update {
                        it.copy(
                            isProbing = false,
                            latencyMs = null,
                            statusDetail = "Unreachable",
                            error = err.message ?: "Unable to reach VNC server"
                        )
                    }
                    onLog("VNC probe failed: $host:$port (${err.message})")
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
        config: VncConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a VNC host IP or hostname") }
            return
        }
        val gen = connectGen.incrementAndGet()
        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                endpoint = "$host:$port",
                routeLabel = routeLabel,
                error = null,
                statusDetail = "Connecting RFB $host:$port…"
            )
        }
        connectJob = scope.launch {
            val start = System.currentTimeMillis()
            try {
                val res = runCatching {
                    val socket = Socket()
                    synchronized(socketLock) {
                        if (gen != connectGen.get()) {
                            runCatching { socket.close() }
                            throw CancellationException("Superseded VNC connect")
                        }
                        runCatching { activeSocket?.close() }
                        activeSocket = socket
                    }
                    socket.tcpNoDelay = config.lowLatencyNoDelay
                    socket.soTimeout = 8_000
                    socket.connect(InetSocketAddress(host, port), 5_000)
                    val inp = BufferedInputStream(socket.getInputStream())
                    val bannerBytes = ByteArray(12)
                    val readCount = readExact(inp, bannerBytes)
                    if (readCount < 12) throw IllegalStateException("Server did not send RFB banner")
                    val banner = String(bannerBytes, Charsets.ISO_8859_1).trim()
                    if (!banner.startsWith("RFB ")) throw IllegalStateException("Unexpected banner: $banner")
                    val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val secTypes = readAdvertisedSecurityTypes(banner, inp, socket)
                    val negotiated = tryCompleteAuthHandshake(
                        banner = banner,
                        secTypes = secTypes,
                        password = config.password,
                        sharedSession = config.sharedSession,
                        inp = inp,
                        socket = socket
                    )
                    inputReady = negotiated
                    if (negotiated) {
                        configureFramebufferSession(config)
                        startFramebufferLoop(gen, socket, inp, config)
                    }
                    Triple(banner, latency, secTypes)
                }
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != connectGen.get()) return@launch
                res.onSuccess { (banner, latency, secTypes) ->
                    val secText = if (secTypes.isNotEmpty()) secTypes.joinToString("/") else "Negotiated"
                    val inputHint = when {
                        inputReady -> " · RFB Live (${desktopWidth}x${desktopHeight})"
                        secTypes.contains("VNC Auth") && config.password.isBlank() -> " · Enter VNC password for RFB framebuffer & input"
                        else -> " · Unsupported auth for direct RFB framebuffer"
                    }
                    _state.value = VncSessionState(
                        isConnecting = false,
                        isConnected = true,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        rfbVersion = banner,
                        securityTypes = secTypes,
                        latencyMs = latency,
                        inputReady = inputReady,
                        framebufferWidth = if (inputReady) desktopWidth else 0,
                        framebufferHeight = if (inputReady) desktopHeight else 0,
                        statusDetail = "Connected · $banner · ${config.encoding.label} · ${config.colorDepth.label} · $secText$inputHint",
                        error = null
                    )
                    onLog("VNC connected to $host:$port ($banner, ${latency}ms, ${config.encoding.label}$inputHint)")
                }.onFailure { err ->
                    closeActiveSocket()
                    _state.value = VncSessionState(
                        isConnecting = false,
                        isConnected = false,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        statusDetail = "Connection failed",
                        error = err.message ?: "Failed to connect to VNC server"
                    )
                    onLog("VNC connect failed: $host:$port (${err.message})")
                }
            } catch (ce: CancellationException) {
                closeActiveSocket()
                throw ce
            }
        }
    }

    /** Sends a real RFB PointerEvent (message type 5) over the active VNC TCP socket. */
    fun sendPointerEvent(normX: Float, normY: Float, buttonMask: Int = activeButtonMask): Boolean {
        val x = (normX.coerceIn(0f, 1f) * (desktopWidth - 1).coerceAtLeast(1)).toInt()
        val y = (normY.coerceIn(0f, 1f) * (desktopHeight - 1).coerceAtLeast(1)).toInt()
        cursorX = x
        cursorY = y
        activeButtonMask = buttonMask and 0xFF
        return writeRfbPointer(cursorX, cursorY, activeButtonMask)
    }

    /** Maps an Android viewport touch event directly to RFB pointer coordinates and left-click state. */
    fun sendNormalizedTouch(action: Int, normX: Float, normY: Float): Boolean {
        if (!isInputReady()) return false
        val mask = when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> activeButtonMask or 0x01
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> activeButtonMask and 0x01.inv()
            else -> activeButtonMask
        }
        return sendPointerEvent(normX, normY, mask)
    }

    fun sendRelativePointerDelta(dx: Int, dy: Int, wheel: Int = 0): Boolean {
        val w = (desktopWidth - 1).coerceAtLeast(1)
        val h = (desktopHeight - 1).coerceAtLeast(1)
        cursorX = (cursorX + dx * 2).coerceIn(0, w)
        cursorY = (cursorY + dy * 2).coerceIn(0, h)
        var ok = writeRfbPointer(cursorX, cursorY, activeButtonMask)
        if (wheel != 0) {
            val btn = if (wheel > 0) 0x08 else 0x10 // RFB buttons 4 (up) / 5 (down)
            repeat(kotlin.math.abs(wheel).coerceIn(1, 3)) {
                writeRfbPointer(cursorX, cursorY, activeButtonMask or btn)
                ok = writeRfbPointer(cursorX, cursorY, activeButtonMask) && ok
            }
        }
        return ok
    }

    fun setMouseButton(buttonBit: Int, pressed: Boolean): Boolean {
        val rfbBit = when (buttonBit) {
            0x01 -> 0x01 // Left
            0x04 -> 0x02 // Middle
            0x02 -> 0x04 // Right
            else -> buttonBit
        }
        activeButtonMask = if (pressed) activeButtonMask or rfbBit else activeButtonMask and rfbBit.inv()
        return writeRfbPointer(cursorX, cursorY, activeButtonMask)
    }

    /** Sends a real RFB KeyEvent (message type 4) using X11 keysym over the active VNC socket. */
    fun sendKeyEvent(keysym: Int, pressed: Boolean): Boolean {
        if (!isInputReady()) return false
        val frame = byteArrayOf(
            4,
            if (pressed) 1 else 0,
            0, 0,
            ((keysym ushr 24) and 0xFF).toByte(),
            ((keysym ushr 16) and 0xFF).toByte(),
            ((keysym ushr 8) and 0xFF).toByte(),
            (keysym and 0xFF).toByte()
        )
        return writeRfbFrame(frame)
    }

    fun sendKeyTap(keysym: Int): Boolean {
        val down = sendKeyEvent(keysym, true)
        val up = sendKeyEvent(keysym, false)
        return down && up
    }

    fun sendText(text: String): Boolean {
        if (!isInputReady() || text.isEmpty()) return false
        var allOk = true
        for (ch in text) {
            val keysym = when (ch) {
                '\n' -> 0xFF0D
                '\t' -> 0xFF09
                '\b' -> 0xFF08
                else -> if (ch.code in 0x20..0x7E) ch.code else continue
            }
            allOk = sendKeyTap(keysym) && allOk
        }
        if (allOk) {
            _state.update { it.copy(lastCommand = "RFB Text (${text.length} chars)") }
        }
        return allOk
    }

    /** Sends a USB HID keyboard usage + modifier bitmask as real RFB KeyEvent frames. */
    fun sendHidKey(hidUsage: Int, hidMods: Int = 0): Boolean {
        if (!isInputReady()) return false
        val keysym = hidUsageToX11Keysym(hidUsage, (hidMods and 0x02) != 0) ?: return false
        return sendWithModifiers(keysym, hidMods)
    }

    /** Sends an Android KeyEvent code as a real RFB KeyEvent frame. */
    fun sendAdbKey(adbKeyCode: Int): Boolean {
        if (!isInputReady()) return false
        val keysym = adbKeyToX11Keysym(adbKeyCode) ?: return false
        return sendKeyTap(keysym)
    }

    fun sendMediaAction(name: String): Boolean {
        if (!isInputReady()) return false
        val keysym = when (name) {
            "PrevTrack" -> 0x1008FF16
            "PlayPause" -> 0x1008FF14
            "NextTrack" -> 0x1008FF17
            "VolDown" -> 0x1008FF11
            "VolUp" -> 0x1008FF13
            "Mute" -> 0x1008FF12
            "Back" -> 0x1008FF26
            "Home" -> 0x1008FF18
            "Power" -> 0x1008FF2A
            else -> return false
        }
        val ok = sendKeyTap(keysym)
        if (ok) _state.update { it.copy(lastCommand = "RFB Media $name") }
        return ok
    }

    private fun sendWithModifiers(keysym: Int, hidMods: Int): Boolean {
        val ctrl = (hidMods and 0x01) != 0 || (hidMods and 0x10) != 0
        val shift = (hidMods and 0x02) != 0 || (hidMods and 0x20) != 0
        val alt = (hidMods and 0x04) != 0 || (hidMods and 0x40) != 0
        val meta = (hidMods and 0x08) != 0 || (hidMods and 0x80) != 0
        if (ctrl) sendKeyEvent(0xFFE3, true)
        if (alt) sendKeyEvent(0xFFE9, true)
        if (meta) sendKeyEvent(0xFFEB, true)
        if (shift) sendKeyEvent(0xFFE1, true)
        val ok = sendKeyTap(keysym)
        if (shift) sendKeyEvent(0xFFE1, false)
        if (meta) sendKeyEvent(0xFFEB, false)
        if (alt) sendKeyEvent(0xFFE9, false)
        if (ctrl) sendKeyEvent(0xFFE3, false)
        return ok
    }

    private fun hidUsageToX11Keysym(usage: Int, shifted: Boolean): Int? = when (usage) {
        in 0x04..0x1D -> {
            val base = (if (shifted) 'A' else 'a').code
            base + (usage - 0x04)
        }
        in 0x1E..0x26 -> {
            val unshifted = "123456789"
            val shiftChars = "!@#$%^&*("
            (if (shifted) shiftChars else unshifted)[usage - 0x1E].code
        }
        0x27 -> if (shifted) ')'.code else '0'.code
        0x28 -> 0xFF0D // Enter
        0x29 -> 0xFF1B // Escape
        0x2A -> 0xFF08 // Backspace
        0x2B -> 0xFF09 // Tab
        0x2C -> 0x0020 // Space
        0x2D -> if (shifted) '_'.code else '-'.code
        0x2E -> if (shifted) '+'.code else '='.code
        0x2F -> if (shifted) '{'.code else '['.code
        0x30 -> if (shifted) '}'.code else ']'.code
        0x31 -> if (shifted) '|'.code else '\\'.code
        0x33 -> if (shifted) ':'.code else ';'.code
        0x34 -> if (shifted) '"'.code else '\''.code
        0x35 -> if (shifted) '~'.code else '`'.code
        0x36 -> if (shifted) '<'.code else ','.code
        0x37 -> if (shifted) '>'.code else '.'.code
        0x38 -> if (shifted) '?'.code else '/'.code
        in 0x3A..0x45 -> 0xFFBE + (usage - 0x3A) // F1..F12
        0x49 -> 0xFF63 // Insert
        0x4A -> 0xFF50 // Home
        0x4B -> 0xFF55 // Page Up
        0x4C -> 0xFFFF // Delete
        0x4D -> 0xFF57 // End
        0x4E -> 0xFF56 // Page Down
        0x4F -> 0xFF53 // Right
        0x50 -> 0xFF51 // Left
        0x51 -> 0xFF54 // Down
        0x52 -> 0xFF52 // Up
        else -> null
    }

    private fun adbKeyToX11Keysym(code: Int): Int? = when (code) {
        3 -> 0x1008FF18 // Home
        4 -> 0x1008FF26 // Back
        19 -> 0xFF52 // Up
        20 -> 0xFF54 // Down
        21 -> 0xFF51 // Left
        22 -> 0xFF53 // Right
        23, 66 -> 0xFF0D // DPAD_CENTER / Enter
        24 -> 0x1008FF13 // VolUp
        25 -> 0x1008FF11 // VolDown
        61 -> 0xFF09 // Tab
        62 -> 0x0020 // Space
        67 -> 0xFF08 // Backspace
        85 -> 0x1008FF14 // Play/Pause
        87 -> 0x1008FF17 // Next
        88 -> 0x1008FF16 // Prev
        111 -> 0xFF1B // Escape
        112 -> 0xFFFF // Forward Delete
        122 -> 0xFF50 // Move Home
        123 -> 0xFF57 // Move End
        164 -> 0x1008FF12 // Mute
        else -> null
    }

    fun sendSpecialAction(action: String, onLog: (String) -> Unit = {}) {
        _state.update { it.copy(lastCommand = action) }
        if (isInputReady()) {
            scope.launch {
                when (action) {
                    "Ctrl+Alt+Del" -> {
                        sendKeyEvent(0xFFE3, true)
                        sendKeyEvent(0xFFE9, true)
                        sendKeyEvent(0xFFFF, true)
                        sendKeyEvent(0xFFFF, false)
                        sendKeyEvent(0xFFE9, false)
                        sendKeyEvent(0xFFE3, false)
                    }
                    "Alt+Tab" -> {
                        sendKeyEvent(0xFFE9, true)
                        sendKeyTap(0xFF09)
                        sendKeyEvent(0xFFE9, false)
                    }
                    "Esc" -> sendKeyTap(0xFF1B)
                    "Enter" -> sendKeyTap(0xFF0D)
                    "Tab" -> sendKeyTap(0xFF09)
                    "Win", "Super" -> sendKeyTap(0xFFEB)
                }
            }
            onLog("VNC RFB action sent: $action")
        } else {
            onLog("VNC action skipped (connect with None or VNC Auth password, or use BT HID): $action")
        }
    }

    private fun writeRfbPointer(x: Int, y: Int, mask: Int): Boolean {
        if (!isInputReady()) return false
        val frame = byteArrayOf(
            5,
            (mask and 0xFF).toByte(),
            ((x ushr 8) and 0xFF).toByte(),
            (x and 0xFF).toByte(),
            ((y ushr 8) and 0xFF).toByte(),
            (y and 0xFF).toByte()
        )
        return writeRfbFrame(frame)
    }

    private fun writeRfbFrame(bytes: ByteArray): Boolean {
        val sock = activeSocket ?: return false
        if (sock.isClosed) return false
        return synchronized(outputLock) {
            runCatching {
                val out = sock.getOutputStream()
                out.write(bytes)
                out.flush()
                true
            }.getOrDefault(false)
        }
    }

    private fun tryCompleteAuthHandshake(
        banner: String,
        secTypes: List<String>,
        password: String,
        sharedSession: Boolean,
        inp: BufferedInputStream,
        socket: Socket
    ): Boolean = runCatching {
        val out = socket.getOutputStream()
        val isRfb33 = banner.contains("003.003")
        val isRfb38 = banner.contains("003.008")
        val useNone = secTypes.any { it == "None" }
        val useVncAuth = !useNone && secTypes.any { it == "VNC Auth" } && password.isNotEmpty()
        if (!useNone && !useVncAuth) return@runCatching false

        if (!isRfb33) {
            out.write(byteArrayOf(if (useNone) 1 else 2))
            out.flush()
        }

        if (useVncAuth) {
            val challenge = ByteArray(16)
            if (readExact(inp, challenge) < 16) return@runCatching false
            val response = encryptVncChallenge(challenge, password)
            out.write(response)
            out.flush()
            val status = readUInt32Be(inp) ?: return@runCatching false
            if (status != 0) return@runCatching false
        } else if (isRfb38) {
            val status = readUInt32Be(inp) ?: return@runCatching false
            if (status != 0) return@runCatching false
        }

        // ClientInit (shared flag)
        out.write(byteArrayOf(if (sharedSession) 1 else 0))
        out.flush()
        // ServerInit header is 24 bytes + desktop name length
        val serverInit = ByteArray(24)
        if (readExact(inp, serverInit) < 24) return@runCatching false
        val w = ((serverInit[0].toInt() and 0xFF) shl 8) or (serverInit[1].toInt() and 0xFF)
        val h = ((serverInit[2].toInt() and 0xFF) shl 8) or (serverInit[3].toInt() and 0xFF)
        if (w in 160..4096 && h in 120..4096) {
            desktopWidth = w
            desktopHeight = h
            cursorX = w / 2
            cursorY = h / 2
        }
        val nameLen = ((serverInit[20].toInt() and 0xFF) shl 24) or
            ((serverInit[21].toInt() and 0xFF) shl 16) or
            ((serverInit[22].toInt() and 0xFF) shl 8) or
            (serverInit[23].toInt() and 0xFF)
        if (nameLen in 1..256) {
            readExact(inp, ByteArray(nameLen))
        }
        true
    }.getOrDefault(false)

    private fun configureFramebufferSession(config: VncConfig) {
        writeRfbFrame(VncRfbFramebufferDecoder.buildSetPixelFormat32Bpp())
        val encodings = when (config.encoding) {
            VncEncoding.RAW -> intArrayOf(
                VncRfbFramebufferDecoder.ENCODING_RAW,
                VncRfbFramebufferDecoder.ENCODING_COPYRECT,
                VncRfbFramebufferDecoder.ENCODING_DESKTOP_SIZE
            )
            VncEncoding.HEXTILE -> intArrayOf(
                VncRfbFramebufferDecoder.ENCODING_HEXTILE,
                VncRfbFramebufferDecoder.ENCODING_COPYRECT,
                VncRfbFramebufferDecoder.ENCODING_ZLIB,
                VncRfbFramebufferDecoder.ENCODING_RRE,
                VncRfbFramebufferDecoder.ENCODING_RAW,
                VncRfbFramebufferDecoder.ENCODING_DESKTOP_SIZE
            )
            else -> intArrayOf(
                VncRfbFramebufferDecoder.ENCODING_ZLIB,
                VncRfbFramebufferDecoder.ENCODING_HEXTILE,
                VncRfbFramebufferDecoder.ENCODING_COPYRECT,
                VncRfbFramebufferDecoder.ENCODING_RRE,
                VncRfbFramebufferDecoder.ENCODING_RAW,
                VncRfbFramebufferDecoder.ENCODING_DESKTOP_SIZE
            )
        }
        writeRfbFrame(VncRfbFramebufferDecoder.buildSetEncodings(encodings))
        // Request initial full non-incremental framebuffer
        writeRfbFrame(
            VncRfbFramebufferDecoder.buildFramebufferUpdateRequest(
                incremental = false,
                x = 0,
                y = 0,
                width = desktopWidth,
                height = desktopHeight
            )
        )
    }

    private fun startFramebufferLoop(
        gen: Long,
        socket: Socket,
        inp: BufferedInputStream,
        config: VncConfig
    ) {
        drainJob?.cancel()
        drainJob = scope.launch {
            runCatching { socket.soTimeout = 10_000 }
            val data = DataInputStream(inp)
            val decoder = VncRfbFramebufferDecoder(desktopWidth, desktopHeight)
            var fpsWindowStart = System.currentTimeMillis()
            var framesInWindow = 0
            var totalFrames = 0L
            try {
                while (gen == connectGen.get() && !socket.isClosed) {
                    val msgType = try {
                        inp.read()
                    } catch (_: SocketTimeoutException) {
                        // Re-request incremental update to keep idle desktops responsive.
                        writeRfbFrame(
                            VncRfbFramebufferDecoder.buildFramebufferUpdateRequest(
                                incremental = true,
                                x = 0,
                                y = 0,
                                width = decoder.width,
                                height = decoder.height
                            )
                        )
                        continue
                    }
                    if (msgType < 0) break

                    when (msgType) {
                        0 -> { // FramebufferUpdate
                            val rectCount = decoder.decodeFramebufferUpdate(data)
                            desktopWidth = decoder.width
                            desktopHeight = decoder.height
                            if (rectCount > 0) {
                                val pixels = decoder.snapshotPixels()
                                val bmp = Bitmap.createBitmap(
                                    pixels,
                                    decoder.width,
                                    decoder.height,
                                    Bitmap.Config.ARGB_8888
                                )
                                _framebuffer.value = bmp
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
                                        framebufferWidth = decoder.width,
                                        framebufferHeight = decoder.height,
                                        framesRendered = totalFrames,
                                        measuredFps = fps
                                    )
                                }
                            }
                            writeRfbFrame(
                                VncRfbFramebufferDecoder.buildFramebufferUpdateRequest(
                                    incremental = true,
                                    x = 0,
                                    y = 0,
                                    width = decoder.width,
                                    height = decoder.height
                                )
                            )
                        }
                        1 -> { // SetColourMapEntries
                            data.readUnsignedByte() // pad
                            data.readUnsignedShort() // first-colour
                            val count = data.readUnsignedShort()
                            if (count > 0) {
                                data.skipBytes(count * 6)
                            }
                        }
                        2 -> { // Bell
                            if (!config.ignoreBell) {
                                _state.update { it.copy(lastCommand = "Server Bell") }
                            }
                        }
                        3 -> { // ServerCutText
                            data.skipBytes(3)
                            val len = data.readInt().coerceIn(0, 65_536)
                            if (len > 0) {
                                val bytes = ByteArray(len)
                                data.readFully(bytes)
                                if (config.clipboardSync) {
                                    val text = String(bytes, Charsets.ISO_8859_1)
                                    _state.update { it.copy(remoteClipboard = text) }
                                }
                            }
                        }
                        else -> break
                    }
                }
            } catch (_: Exception) {
                // Socket closed or protocol desync; update state below
            } finally {
                decoder.release()
                if (gen == connectGen.get()) {
                    closeActiveSocket()
                    _state.update {
                        it.copy(
                            isConnected = false,
                            inputReady = false,
                            measuredFps = 0f,
                            statusDetail = "Disconnected"
                        )
                    }
                }
            }
        }
    }

    /** RFC 6143 §7.2.2 DES challenge-response with per-byte bit reversal. */
    private fun encryptVncChallenge(challenge: ByteArray, password: String): ByteArray {
        val rawKey = ByteArray(8)
        val pwBytes = password.toByteArray(Charsets.ISO_8859_1)
        val copyLen = minOf(pwBytes.size, 8)
        for (i in 0 until copyLen) {
            rawKey[i] = reverseBits(pwBytes[i])
        }
        val cipher = Cipher.getInstance("DES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(rawKey, "DES"))
        return cipher.doFinal(challenge)
    }

    private fun reverseBits(b: Byte): Byte {
        var v = b.toInt() and 0xFF
        var r = 0
        repeat(8) {
            r = (r shl 1) or (v and 1)
            v = v ushr 1
        }
        return r.toByte()
    }

    private fun readUInt32Be(inp: BufferedInputStream): Int? {
        val buf = ByteArray(4)
        if (readExact(inp, buf) < 4) return null
        return ((buf[0].toInt() and 0xFF) shl 24) or
            ((buf[1].toInt() and 0xFF) shl 16) or
            ((buf[2].toInt() and 0xFF) shl 8) or
            (buf[3].toInt() and 0xFF)
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectGen.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        drainJob?.cancel()
        drainJob = null
        val wasConnected = _state.value.isConnected || _state.value.isConnecting
        closeActiveSocket()
        _framebuffer.value = null
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                inputReady = false,
                measuredFps = 0f,
                statusDetail = "Disconnected"
            )
        }
        if (wasConnected) onLog("VNC session disconnected")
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
        activeButtonMask = 0
        synchronized(socketLock) {
            runCatching { activeSocket?.close() }
            activeSocket = null
        }
    }

    private data class RfbProbeInfo(
        val rfbVersion: String,
        val latencyMs: Long,
        val securityTypes: List<String>
    )

    private fun performRfbProbe(host: String, port: Int): Result<RfbProbeInfo> = runCatching {
        val start = System.currentTimeMillis()
        Socket().use { socket ->
            socket.tcpNoDelay = true
            socket.soTimeout = 4_000
            socket.connect(InetSocketAddress(host, port), 4_000)
            val inp = BufferedInputStream(socket.getInputStream())
            val bannerBytes = ByteArray(12)
            val readCount = readExact(inp, bannerBytes)
            if (readCount < 12) throw IllegalStateException("No RFB version banner received")
            val banner = String(bannerBytes, Charsets.ISO_8859_1).trim()
            if (!banner.startsWith("RFB ")) throw IllegalStateException("Not an RFB server: $banner")
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val secTypes = readAdvertisedSecurityTypes(banner, inp, socket)
            RfbProbeInfo(banner, latency, secTypes)
        }
    }

    private fun readAdvertisedSecurityTypes(
        banner: String,
        inp: BufferedInputStream,
        socket: Socket
    ): List<String> = runCatching {
        val out = socket.getOutputStream()
        val replyVer = when {
            banner.contains("003.008") -> "RFB 003.008\n"
            banner.contains("003.007") -> "RFB 003.007\n"
            else -> "RFB 003.003\n"
        }
        out.write(replyVer.toByteArray(Charsets.ISO_8859_1))
        out.flush()

        if (replyVer.contains("003.003")) {
            val buf = ByteArray(4)
            if (readExact(inp, buf) == 4) {
                val sec = ((buf[0].toInt() and 0xFF) shl 24) or
                    ((buf[1].toInt() and 0xFF) shl 16) or
                    ((buf[2].toInt() and 0xFF) shl 8) or
                    (buf[3].toInt() and 0xFF)
                return@runCatching listOf(securityName(sec))
            }
            return@runCatching emptyList()
        }

        val count = inp.read()
        if (count <= 0) return@runCatching emptyList()
        val types = ByteArray(count)
        readExact(inp, types)
        types.map { securityName(it.toInt() and 0xFF) }.distinct()
    }.getOrDefault(emptyList())

    private fun securityName(code: Int): String = when (code) {
        0 -> "Invalid"
        1 -> "None"
        2 -> "VNC Auth"
        5 -> "RA2"
        16 -> "Tight"
        17 -> "Ultra"
        18 -> "TLS"
        19 -> "VeNCrypt"
        22 -> "XVP"
        30 -> "Apple ARD"
        else -> "Type #$code"
    }

    private fun readExact(inp: BufferedInputStream, target: ByteArray): Int {
        var offset = 0
        while (offset < target.size) {
            val n = inp.read(target, offset, target.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(rawHost, defaultPort)
}
