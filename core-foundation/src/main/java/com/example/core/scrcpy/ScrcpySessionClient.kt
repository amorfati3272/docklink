package com.example.core.scrcpy

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.MotionEvent
import android.view.Surface
import com.example.core.adb.AdbTcpClient
import com.example.core.model.AudioSourceType
import com.example.core.model.CursorMode
import com.example.core.model.InputSubset
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.VideoCodecType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Real-time scrcpy v2+ video/audio/control socket client with:
 * - Complete scrcpy v2+ video & audio handshake (dummy byte + 64B device meta + codec meta,
 *   or raw codec header fallback) and 12-byte packet framing with config/keyframe/PTS flags.
 * - Complete scrcpy v2+ control protocol (touch, swipe, scroll, key down/up, text, back/screen-on,
 *   notification/settings panels, display power v2, rotate) plus device-to-client control reader.
 * - ADB-managed remote `scrcpy-server` discovery, launch, PID tracking, and clean teardown when
 *   installed on the target device (`/data/local/tmp/scrcpy-server*`), with seamless fallback
 *   to zero-install ADB H.264 `screenrecord`.
 * - Safe socket, AudioTrack, MediaCodec, and coroutine resource cleanup via [stopSession] & [close].
 */
class ScrcpySessionClient(
    private val adbClient: AdbTcpClient,
    private val appContext: Context? = null
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val decoder = LowLatencyVideoDecoder()
    private val controlWriteMutex = Mutex()
    private val audioLock = Any()

    private var streamJob: Job? = null
    private var telemetryJob: Job? = null
    private var controlReadJob: Job? = null
    private var audioReadJob: Job? = null
    private var remoteServerJob: Job? = null

    @Volatile private var videoSocket: Socket? = null
    @Volatile private var audioSocket: Socket? = null
    @Volatile private var controlSocket: Socket? = null
    @Volatile private var adbVideoStream: AdbTcpClient.AdbBidirectionalStream? = null
    @Volatile private var adbAudioStream: AdbTcpClient.AdbBidirectionalStream? = null
    @Volatile private var adbControlStream: AdbTcpClient.AdbBidirectionalStream? = null
    @Volatile private var controlOut: BufferedOutputStream? = null
    @Volatile private var audioTrack: AudioTrack? = null
    @Volatile private var managedRemoteServerPid: String? = null
    @Volatile private var managedRemoteServerStarted: Boolean = false
    @Volatile private var pushedTempScrcpyServerPath: String? = null
    @Volatile private var sndcpyStarted: Boolean = false
    @Volatile private var activeEmbeddedSndcpyPackage: String? = null
    @Volatile private var lastManagedServerError: String? = null

    @Volatile private var attachedSurface: Surface? = null
    @Volatile private var activeConfig: StreamConfig = StreamConfig()
    @Volatile private var videoWidth: Int = 1920
    @Volatile private var videoHeight: Int = 1080
    @Volatile private var adbDownX: Int = 0
    @Volatile private var adbDownY: Int = 0
    @Volatile private var adbDownTimeMs: Long = 0L
    @Volatile private var hasAdbDown: Boolean = false
    @Volatile private var virtualCursorX: Float = 0.5f
    @Volatile private var virtualCursorY: Float = 0.5f
    @Volatile private var virtualLeftDown: Boolean = false
    @Volatile private var virtualMouseButtonsMask: Int = 0
    @Volatile private var activeUhidSubset: InputSubset? = null
    @Volatile private var activeUhidCursorMode: CursorMode = CursorMode.ANDROID_UHID
    @Volatile private var createdUhidIds: Set<Int> = emptySet()
    @Volatile private var uhidEventsForwarded: Long = 0L
    @Volatile private var managedOverlayDisplayCreated: Boolean = false
    @Volatile private var activeVirtualDisplayId: Int? = null
    private val pressedHidUsages = LinkedHashSet<Int>()
    @Volatile private var closed: Boolean = false

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    /** Optional callback for remote clipboard text pushed by scrcpy-server over the control socket. */
    @Volatile var onRemoteClipboardChanged: ((String) -> Unit)? = null

    init {
        decoder.onVideoSizeChanged = { newW, newH ->
            videoWidth = newW
            videoHeight = newH
            _telemetry.update { current ->
                if (!current.isStreaming) current
                else current.copy(videoWidth = newW, videoHeight = newH)
            }
        }
    }

    fun attachSurface(surface: Surface?) {
        val validSurface = surface?.takeIf { it.isValid }
        attachedSurface = validSurface
        if (!closed && _telemetry.value.isStreaming && activeConfig.mode != RemoteMode.MIC_AUDIO) {
            scope.launch {
                decoder.updateSurface(validSurface)
            }
        }
    }

    private suspend fun waitForValidSurface(timeoutMs: Long = 1_500L): Surface? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val s = attachedSurface
            if (s != null && s.isValid) return s
            delay(50L)
        }
        return attachedSurface?.takeIf { it.isValid }
    }

    fun isInputPassthroughActive(): Boolean = activeUhidSubset != null

    fun activeInputPassthroughSubset(): InputSubset? = activeUhidSubset

    fun startInputPassthrough(
        host: String,
        subset: InputSubset,
        cursorMode: CursorMode,
        onLog: (String) -> Unit
    ) {
        if (closed) return
        stopSession()
        activeUhidSubset = subset
        activeUhidCursorMode = cursorMode
        uhidEventsForwarded = 0L
        synchronized(pressedHidUsages) { pressedHidUsages.clear() }

        streamJob = scope.launch {
            val cleanHost = host.trim()
            if (!adbClient.isConnected() && cleanHost.isBlank()) {
                activeUhidSubset = null
                onLog("UHID Share requires Wireless ADB or a reachable scrcpy control endpoint.")
                _telemetry.update {
                    it.copy(
                        isStreaming = false,
                        transportLabel = "ADB Offline",
                        statusDetail = "Connect Wireless ADB first to share input devices"
                    )
                }
                return@launch
            }

            // Try to establish a real scrcpy v2.4+ control socket so we can create kernel UHID devices
            var uhidChannelReady = false
            if (cleanHost.isNotBlank()) {
                val ctrlPort = activeConfig.scrcpyPort
                uhidChannelReady = tryConnectControlOnlySocket(cleanHost, ctrlPort)
                if (!uhidChannelReady && adbClient.isConnected()) {
                    val launched = tryStartManagedRemoteScrcpyServer(
                        config = activeConfig.copy(mode = RemoteMode.MIRROR),
                        controlOnly = true,
                        onLog = onLog
                    )
                    if (launched) {
                        repeat(5) { attempt ->
                            if (!isActive || uhidChannelReady) return@repeat
                            delay(if (attempt == 0) 260L else 240L)
                            uhidChannelReady = tryConnectControlOnlySocket(cleanHost, ctrlPort)
                        }
                    }
                }
            }

            if (uhidChannelReady && cursorMode == CursorMode.ANDROID_UHID) {
                registerUhidDevicesForSubset(subset)
            }

            val backendLabel = when {
                uhidChannelReady && createdUhidIds.isNotEmpty() -> "UHID Kernel HID (${subset.label})"
                uhidChannelReady -> "scrcpy Control (${subset.label})"
                adbClient.isConnected() -> "ADB Input Bridge (${subset.label})"
                else -> "Unavailable"
            }

            if (!uhidChannelReady && !adbClient.isConnected()) {
                activeUhidSubset = null
                _telemetry.update {
                    it.copy(
                        isStreaming = false,
                        transportLabel = "Offline",
                        statusDetail = "No scrcpy control socket or ADB connection available"
                    )
                }
                onLog("UHID Share could not connect to $cleanHost.")
                return@launch
            }

            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = backendLabel,
                    codecName = cursorMode.label,
                    statusDetail = "Forwarding ${subset.label} -> $cleanHost (0 events)"
                )
            }
            onLog("UHID Share active [$backendLabel] -> $cleanHost")

            while (isActive && (isControlSocketConnected() || adbClient.isConnected())) {
                delay(500L)
            }

            destroyCreatedUhidDevices()
            activeUhidSubset = null
            _telemetry.update {
                it.copy(isStreaming = false, transportLabel = "Idle", statusDetail = "UHID Share stopped")
            }
        }
    }

    private fun tryConnectControlOnlySocket(host: String, port: Int): Boolean = runCatching {
        val ctrl = Socket()
        ctrl.tcpNoDelay = true
        ctrl.connect(InetSocketAddress(host, port), 1_200)
        controlSocket = ctrl
        controlOut = BufferedOutputStream(ctrl.getOutputStream(), 4096)
        startControlSocketReader(ctrl)
        true
    }.getOrDefault(false)

    private suspend fun registerUhidDevicesForSubset(subset: InputSubset) {
        val out = controlOut ?: return
        val ids = LinkedHashSet<Int>()
        if (subset == InputSubset.ALL || subset == InputSubset.KEYBOARD) {
            sendRawControlPacket(
                out,
                ScrcpyUhidCodec.buildUhidCreatePacket(
                    id = ScrcpyUhidCodec.UHID_ID_KEYBOARD,
                    name = "DockLink UHID Keyboard",
                    reportDesc = ScrcpyUhidCodec.KEYBOARD_REPORT_DESC
                )
            )
            ids += ScrcpyUhidCodec.UHID_ID_KEYBOARD
        }
        if (subset == InputSubset.ALL || subset == InputSubset.MOUSE) {
            sendRawControlPacket(
                out,
                ScrcpyUhidCodec.buildUhidCreatePacket(
                    id = ScrcpyUhidCodec.UHID_ID_MOUSE,
                    name = "DockLink UHID Mouse",
                    reportDesc = ScrcpyUhidCodec.MOUSE_REPORT_DESC
                )
            )
            ids += ScrcpyUhidCodec.UHID_ID_MOUSE
        }
        if (subset == InputSubset.ALL || subset == InputSubset.CONTROLLER) {
            sendRawControlPacket(
                out,
                ScrcpyUhidCodec.buildUhidCreatePacket(
                    id = ScrcpyUhidCodec.UHID_ID_GAMEPAD,
                    name = "DockLink UHID Gamepad",
                    reportDesc = ScrcpyUhidCodec.GAMEPAD_REPORT_DESC
                )
            )
            ids += ScrcpyUhidCodec.UHID_ID_GAMEPAD
        }
        createdUhidIds = ids
    }

    private suspend fun destroyCreatedUhidDevices() {
        val out = controlOut
        val ids = createdUhidIds
        createdUhidIds = emptySet()
        synchronized(pressedHidUsages) { pressedHidUsages.clear() }
        if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
            ids.forEach { id ->
                sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidDestroyPacket(id))
            }
        }
    }

    private suspend fun sendRawControlPacket(out: BufferedOutputStream, bytes: ByteArray) {
        controlWriteMutex.withLock {
            runCatching {
                out.write(bytes)
                out.flush()
            }
        }
    }

    private fun recordUhidEvent(kind: String) {
        val count = ++uhidEventsForwarded
        if (activeUhidSubset != null && (count <= 5L || count % 10L == 0L)) {
            _telemetry.update {
                if (!it.isStreaming) it
                else it.copy(statusDetail = "Forwarded $count events (last: $kind)")
            }
        }
    }

    /**
     * Forwards a physical USB/Bluetooth keyboard event over UHID (or scrcpy key / ADB fallback).
     * Returns true if UHID Share accepted the event.
     */
    fun forwardHardwareKeyEvent(keyCode: Int, pressed: Boolean, metaState: Int = 0): Boolean {
        val subset = activeUhidSubset ?: return false
        if (subset != InputSubset.ALL && subset != InputSubset.KEYBOARD) return false
        if (closed) return false

        val usage = ScrcpyUhidCodec.androidKeyCodeToHidUsage(keyCode)
        val out = controlOut
        if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false) &&
            ScrcpyUhidCodec.UHID_ID_KEYBOARD in createdUhidIds &&
            usage != 0
        ) {
            val report = synchronized(pressedHidUsages) {
                if (pressed) pressedHidUsages.add(usage) else pressedHidUsages.remove(usage)
                ScrcpyUhidCodec.buildKeyboardReport(
                    modifierMask = ScrcpyUhidCodec.androidMetaToHidModifierMask(metaState),
                    pressedUsages = pressedHidUsages
                )
            }
            scope.launch {
                sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_KEYBOARD, report))
            }
            recordUhidEvent("key#$keyCode")
            return true
        }
        sendKeyAction(keyCode, pressed)
        recordUhidEvent("key#$keyCode")
        return true
    }

    /**
     * Forwards a relative mouse delta / scroll / button mask over UHID (or scrcpy/ADB fallback).
     */
    fun forwardHardwareMouseDelta(dx: Int, dy: Int, wheel: Int = 0, buttonsMask: Int = 0): Boolean {
        val subset = activeUhidSubset ?: return false
        if (subset != InputSubset.ALL && subset != InputSubset.MOUSE) return false
        if (closed) return false

        val out = controlOut
        if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false) && ScrcpyUhidCodec.UHID_ID_MOUSE in createdUhidIds) {
            val report = ScrcpyUhidCodec.buildMouseReport(buttonsMask, dx, dy, wheel)
            scope.launch {
                sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_MOUSE, report))
            }
            recordUhidEvent("mouse($dx,$dy)")
            return true
        }
        sendRelativeMouseDelta(dx, dy, wheel)
        recordUhidEvent("mouse($dx,$dy)")
        return true
    }

    /**
     * Forwards a full gamepad report over UHID (active in UHID Share OR scrcpy Game Mode).
     */
    fun forwardHardwareGamepadReport(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ): Boolean {
        val subset = activeUhidSubset
        val gameModeActive = activeConfig.mode == RemoteMode.GAME_MODE && _telemetry.value.isStreaming
        val allowed = gameModeActive || subset == InputSubset.ALL || subset == InputSubset.CONTROLLER
        if (!allowed || closed) return false

        val out = controlOut
        if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false) && ScrcpyUhidCodec.UHID_ID_GAMEPAD in createdUhidIds) {
            val report = ScrcpyUhidCodec.buildGamepadReport(
                buttonsMask = buttonsMask,
                hat = hat,
                leftX = leftX,
                leftY = leftY,
                rightX = rightX,
                rightY = rightY,
                leftTrigger = leftTrigger,
                rightTrigger = rightTrigger
            )
            scope.launch {
                sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_GAMEPAD, report))
            }
            recordUhidEvent("gamepad")
            return true
        }
        return false
    }

    fun gamepadReady(): Boolean {
        val subset = activeUhidSubset
        val gameModeActive = activeConfig.mode == RemoteMode.GAME_MODE && _telemetry.value.isStreaming
        val allowed = gameModeActive || subset == InputSubset.ALL || subset == InputSubset.CONTROLLER
        return allowed && !closed && controlOut != null && controlSocket?.isClosed == false &&
            ScrcpyUhidCodec.UHID_ID_GAMEPAD in createdUhidIds
    }

    fun isControlSocketConnected(): Boolean =
        controlOut != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)

    /**
     * Connects a lightweight scrcpy v2+ control-only socket (zero video/audio decoding overhead)
     * when a scrcpy server is listening on [host]:[port], or falls back cleanly to ADB input bridge.
     */
    fun startControlOnlySession(
        host: String,
        port: Int,
        onLog: (String) -> Unit
    ) {
        if (closed) return
        if (isControlSocketConnected()) {
            onLog("scrcpy control socket already active.")
            return
        }
        scope.launch {
            val cleanHost = host.trim()
            if (cleanHost.isNotBlank()) {
                val connected = tryConnectControlOnlySocket(cleanHost, port)
                if (connected) {
                    if (activeConfig.cursorMode == CursorMode.ANDROID_UHID) {
                        registerUhidDevicesForSubset(InputSubset.MOUSE)
                    }
                    _telemetry.update {
                        it.copy(
                            transportLabel = "scrcpy Control TCP",
                            statusDetail = "Control socket ready ($cleanHost:$port)"
                        )
                    }
                    onLog("scrcpy control socket connected -> $cleanHost:$port")
                    return@launch
                }
            }
            if (adbClient.isConnected()) {
                val launched = tryStartManagedRemoteScrcpyServer(
                    config = activeConfig.copy(mode = RemoteMode.MIRROR),
                    controlOnly = true,
                    onLog = onLog
                )
                if (launched) {
                    var ctrlStream: AdbTcpClient.AdbBidirectionalStream? = null
                    repeat(6) { attempt ->
                        if (!isActive || ctrlStream != null) return@repeat
                        delay(if (attempt == 0) 300L else 250L)
                        ctrlStream = adbClient.openBidirectionalStream("localabstract:scrcpy", timeoutMs = 1_500L).getOrNull()
                    }
                    if (ctrlStream != null) {
                        adbControlStream = ctrlStream
                        controlOut = BufferedOutputStream(ctrlStream.outputStream, 4096)
                        startControlStreamReader(ctrlStream.inputStream) { !ctrlStream.isClosed }
                        if (activeConfig.cursorMode == CursorMode.ANDROID_UHID) {
                            registerUhidDevicesForSubset(InputSubset.MOUSE)
                        }
                        _telemetry.update {
                            it.copy(
                                transportLabel = "scrcpy Control (ADB)",
                                statusDetail = "scrcpy control socket active over ADB"
                            )
                        }
                        onLog("scrcpy control socket active over ADB (localabstract:scrcpy)")
                        return@launch
                    }
                }
                _telemetry.update {
                    it.copy(
                        transportLabel = "scrcpy / ADB Input",
                        statusDetail = "Direct ADB injection ready (no video overhead)"
                    )
                }
                onLog("scrcpy port $port closed — using direct ADB input bridge.")
            } else {
                onLog("Connect Wireless ADB or expose scrcpy control on $cleanHost:$port.")
            }
        }
    }

    /**
     * Translates relative trackpad/air-mouse deltas into real scrcpy mouse events:
     * 1) Kernel UHID relative mouse reports when UHID mouse is registered (true OS cursor),
     * 2) scrcpy INJECT_TOUCH_EVENT with POINTER_ID_MOUSE (-1L), ACTION_HOVER_MOVE (7) / ACTION_MOVE (2),
     *    and proper button masks when a control socket is open,
     * 3) Tracked normalized cursor coordinates for ADB fallback taps.
     */
    fun sendRelativeMouseDelta(dx: Int, dy: Int, wheel: Int = 0) {
        if (closed) return
        val nx = (virtualCursorX + dx * 0.0022f).coerceIn(0.01f, 0.99f)
        val ny = (virtualCursorY + dy * 0.0022f).coerceIn(0.01f, 0.99f)
        virtualCursorX = nx
        virtualCursorY = ny
        val out = controlOut
        val socketOpen = out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)
        if (socketOpen && out != null && ScrcpyUhidCodec.UHID_ID_MOUSE in createdUhidIds) {
            var rx = dx
            var ry = dy
            var rw = wheel
            scope.launch {
                do {
                    val stepX = rx.coerceIn(-127, 127)
                    val stepY = ry.coerceIn(-127, 127)
                    val stepW = rw.coerceIn(-127, 127)
                    val report = ScrcpyUhidCodec.buildMouseReport(virtualMouseButtonsMask, stepX, stepY, stepW)
                    sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_MOUSE, report))
                    rx -= stepX
                    ry -= stepY
                    rw -= stepW
                } while (rx != 0 || ry != 0 || rw != 0)
            }
            return
        }
        if (wheel != 0) {
            sendScrollNormalized(nx, ny, 0f, (wheel * 0.16f).coerceIn(-1f, 1f))
        }
        if (socketOpen && out != null && (dx != 0 || dy != 0)) {
            val px = (nx * videoWidth).toInt()
            val py = (ny * videoHeight).toInt()
            val isDragging = virtualLeftDown || (virtualMouseButtonsMask and 0x01) != 0
            val action = if (isDragging) MotionEvent.ACTION_MOVE else MotionEvent.ACTION_HOVER_MOVE
            val buttons = androidButtonsFromMask(virtualMouseButtonsMask)
            scope.launch {
                sendScrcpyTouchPacket(
                    out = out,
                    action = action,
                    x = px,
                    y = py,
                    w = videoWidth,
                    h = videoHeight,
                    pointerId = POINTER_ID_MOUSE,
                    actionButton = 0,
                    buttons = buttons
                )
            }
        }
    }

    fun setVirtualMouseButton(buttonBit: Int, pressed: Boolean) {
        if (closed) return
        val newMask = if (pressed) {
            virtualMouseButtonsMask or buttonBit
        } else {
            virtualMouseButtonsMask and buttonBit.inv()
        }
        virtualMouseButtonsMask = newMask
        if (buttonBit == 0x01) {
            virtualLeftDown = pressed
        }
        val out = controlOut
        val socketOpen = out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)
        if (socketOpen && out != null && ScrcpyUhidCodec.UHID_ID_MOUSE in createdUhidIds) {
            val report = ScrcpyUhidCodec.buildMouseReport(newMask, 0, 0, 0)
            scope.launch {
                sendRawControlPacket(out, ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_MOUSE, report))
            }
            return
        }
        if (socketOpen && out != null) {
            val px = (virtualCursorX * videoWidth).toInt()
            val py = (virtualCursorY * videoHeight).toInt()
            val action = if (pressed) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP
            val actionButton = androidButtonsFromMask(buttonBit)
            val buttons = androidButtonsFromMask(newMask)
            scope.launch {
                sendScrcpyTouchPacket(
                    out = out,
                    action = action,
                    x = px,
                    y = py,
                    w = videoWidth,
                    h = videoHeight,
                    pointerId = POINTER_ID_MOUSE,
                    actionButton = actionButton,
                    buttons = buttons
                )
            }
            return
        }
        when (buttonBit) {
            0x01 -> sendTouchNormalized(
                if (pressed) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP,
                virtualCursorX,
                virtualCursorY
            )
            0x02 -> if (pressed) sendKeyEvent(4) // Android KEYCODE_BACK fallback over raw ADB
            0x04 -> if (pressed) sendKeyEvent(3) // Android KEYCODE_HOME fallback over raw ADB
        }
    }

    fun sendVirtualMouseClick(buttonBit: Int) {
        if (closed) return
        scope.launch {
            val out = controlOut
            val socketOpen = out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)
            if (socketOpen && out != null && ScrcpyUhidCodec.UHID_ID_MOUSE in createdUhidIds) {
                val downMask = virtualMouseButtonsMask or buttonBit
                val upMask = virtualMouseButtonsMask and buttonBit.inv()
                sendRawControlPacket(
                    out,
                    ScrcpyUhidCodec.buildUhidInputPacket(
                        ScrcpyUhidCodec.UHID_ID_MOUSE,
                        ScrcpyUhidCodec.buildMouseReport(downMask, 0, 0, 0)
                    )
                )
                delay(28L)
                sendRawControlPacket(
                    out,
                    ScrcpyUhidCodec.buildUhidInputPacket(
                        ScrcpyUhidCodec.UHID_ID_MOUSE,
                        ScrcpyUhidCodec.buildMouseReport(upMask, 0, 0, 0)
                    )
                )
                return@launch
            }
            if (socketOpen && out != null) {
                val px = (virtualCursorX * videoWidth).toInt()
                val py = (virtualCursorY * videoHeight).toInt()
                val btn = androidButtonsFromMask(buttonBit)
                sendScrcpyTouchPacket(out, MotionEvent.ACTION_DOWN, px, py, videoWidth, videoHeight, POINTER_ID_MOUSE, btn, btn)
                delay(32L)
                sendScrcpyTouchPacket(out, MotionEvent.ACTION_UP, px, py, videoWidth, videoHeight, POINTER_ID_MOUSE, btn, 0)
                return@launch
            }
            when (buttonBit) {
                0x01 -> {
                    sendTouchNormalized(MotionEvent.ACTION_DOWN, virtualCursorX, virtualCursorY)
                    delay(40L)
                    sendTouchNormalized(MotionEvent.ACTION_UP, virtualCursorX, virtualCursorY)
                }
                0x02 -> sendKeyEvent(4) // BACK fallback over raw ADB
                0x04 -> sendKeyEvent(3) // HOME fallback over raw ADB
            }
        }
    }

    private fun androidButtonsFromMask(buttonMask: Int): Int {
        var buttons = 0
        if ((buttonMask and 0x01) != 0) buttons = buttons or MotionEvent.BUTTON_PRIMARY
        if ((buttonMask and 0x02) != 0) buttons = buttons or MotionEvent.BUTTON_SECONDARY
        if ((buttonMask and 0x04) != 0) buttons = buttons or MotionEvent.BUTTON_TERTIARY
        return buttons
    }

    fun startSession(
        host: String,
        config: StreamConfig,
        onLog: (String) -> Unit,
        onSessionEnded: (() -> Unit)? = null
    ) {
        if (closed) return
        stopSession()
        activeConfig = config
        videoWidth = config.width
        videoHeight = config.height

        _telemetry.value = StreamTelemetry(
            isStreaming = true,
            transportLabel = "Connecting...",
            activeMode = config.mode,
            videoWidth = config.width,
            videoHeight = config.height,
            statusDetail = "Initializing ${config.mode.title}"
        )

        startTelemetryPoller()

        streamJob = scope.launch {
            var endedNaturally = false
            try {
                if (config.mode == RemoteMode.GAME_MODE && adbClient.isConnected()) {
                    if (config.launchAppPackage.isNotBlank()) {
                        onLog("Game Mode: launching ${config.launchAppPackage} on target...")
                        adbClient.launchTargetApp(config.launchAppPackage)
                    }
                    // Best-effort game performance mode & keep-awake on target
                    adbClient.shell(
                        "svc power stayon true 2>/dev/null; cmd power set-fixed-performance-mode-enabled true 2>/dev/null || true",
                        timeoutMs = 2_000L
                    )
                }

                // Step 1: Attempt direct TCP connection to an already-running scrcpy server socket
                if (tryDirectScrcpyConnection(host, config, onLog)) {
                    endedNaturally = true
                    return@launch
                }

                // Step 2: If Wireless ADB is connected, run bundled scrcpy-server 3.3.4 (or sndcpy on
                // Android 10 for internal output audio) directly over ADB `localabstract:*` tunnels.
                if (adbClient.isConnected()) {
                    if (config.mode == RemoteMode.MIC_AUDIO && config.audioSource == AudioSourceType.OUTPUT) {
                        val remoteSdk = probeRemoteSdkInt()
                        if (remoteSdk == 29) {
                            onLog("Detected Android 10 (API 29) target — using bundled sndcpy for internal audio...")
                            if (tryStartAndStreamSndcpy(config, onLog)) {
                                endedNaturally = true
                                return@launch
                            }
                        }
                    }

                    val launchedManaged = tryStartManagedRemoteScrcpyServer(config = config, onLog = onLog)
                    if (launchedManaged) {
                        var connected = false
                        repeat(8) { attempt ->
                            if (!isActive) return@launch
                            delay(if (attempt == 0) 350L else 280L)
                            if (tryAdbLocalAbstractScrcpyConnection(config, onLog)) {
                                connected = true
                                return@repeat
                            }
                            if (lastManagedServerError != null && attempt >= 2) {
                                return@repeat
                            }
                        }
                        if (connected) {
                            endedNaturally = true
                            return@launch
                        } else {
                            val reason = lastManagedServerError?.takeIf { it.isNotBlank() }
                                ?: "did not open localabstract:scrcpy"
                            onLog("Managed scrcpy-server failed ($reason); stopping remote process.")
                            stopManagedRemoteScrcpyServer()
                        }
                    }

                    // If scrcpy audio failed on Android 10+ (e.g. older TV firmware), try bundled sndcpy
                    if (config.mode == RemoteMode.MIC_AUDIO && config.audioSource == AudioSourceType.OUTPUT) {
                        val remoteSdk = probeRemoteSdkInt()
                        if (remoteSdk >= 29) {
                            onLog("Trying bundled sndcpy fallback for internal audio (API $remoteSdk)...")
                            if (tryStartAndStreamSndcpy(config, onLog)) {
                                endedNaturally = true
                                return@launch
                            }
                        }
                    }
                }

                // Step 3: Zero-install fallback to ADB-tunneled raw H.264 stream (for Dock / Mirror / Game / Camera)
                if (adbClient.isConnected() && config.mode != RemoteMode.MIC_AUDIO) {
                    onLog("Switching to ADB H.264 low-latency screenrecord fallback.")
                    runAdbRawH264Stream(config, onLog)
                    endedNaturally = true
                } else if (config.mode == RemoteMode.MIC_AUDIO) {
                    val msg = if (!adbClient.isConnected()) {
                        "ADB is not connected — connect Wireless ADB or use Link → Wi-Fi Audio Mode"
                    } else if (lastManagedServerError != null) {
                        "scrcpy audio error: ${lastManagedServerError}"
                    } else {
                        "Remote audio unavailable — ensure target is Android 10+ or use Link → Wi-Fi Audio Mode"
                    }
                    onLog("Audio Mode (${config.audioSource.label}): $msg")
                    _telemetry.update {
                        it.copy(
                            isStreaming = false,
                            transportLabel = if (!adbClient.isConnected()) "ADB Offline" else "Audio Unavailable",
                            statusDetail = msg
                        )
                    }
                } else {
                    onLog("Target $host:${config.scrcpyPort} unreachable and ADB is not connected.")
                    _telemetry.update {
                        it.copy(
                            isStreaming = false,
                            transportLabel = "Unreachable",
                            statusDetail = "ADB is disconnected on $host — connect Wireless ADB in Dock/Link first"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                endedNaturally = true
                onLog("Stream session ended: ${e.message ?: "disconnected"}")
                _telemetry.update {
                    it.copy(
                        isStreaming = false,
                        transportLabel = "Stopped",
                        statusDetail = e.message ?: "Stream stopped"
                    )
                }
            } finally {
                closeActiveSockets()
                releaseAudioTrack()
                if (managedRemoteServerStarted) {
                    stopManagedRemoteScrcpyServer()
                }
                if (endedNaturally) {
                    _telemetry.update { it.copy(isStreaming = false) }
                    onSessionEnded?.invoke()
                }
            }
        }
    }

    fun stopSession() {
        activeUhidSubset = null
        createdUhidIds = emptySet()
        synchronized(pressedHidUsages) { pressedHidUsages.clear() }
        streamJob?.cancel()
        streamJob = null
        telemetryJob?.cancel()
        telemetryJob = null
        closeActiveSockets()
        decoder.stop()
        releaseAudioTrack()
        if ((managedRemoteServerStarted || managedOverlayDisplayCreated) && !closed) {
            scope.launch {
                stopManagedRemoteScrcpyServer()
                cleanupManagedOverlayDisplay()
            }
        }
        _telemetry.update {
            it.copy(
                isStreaming = false,
                transportLabel = "Idle",
                fps = 0f,
                decodeLatencyMs = 0f,
                bitrateMbps = 0f,
                audioLevelDb = -60f,
                statusDetail = "Ready",
                remoteRotationDegrees = 0
            )
        }
    }

    /**
     * Permanently tears down the session client, hardware decoder, AudioTrack, sockets,
     * remote server process, and coroutine scope (called from ViewModel.onCleared).
     */
    fun close() {
        if (closed) return
        closed = true
        onRemoteClipboardChanged = null
        streamJob?.cancel()
        telemetryJob?.cancel()
        controlReadJob?.cancel()
        remoteServerJob?.cancel()
        closeActiveSockets()
        decoder.release()
        releaseAudioTrack()
        scope.cancel()
    }

    private fun closeActiveSockets() {
        controlReadJob?.cancel()
        controlReadJob = null
        audioReadJob?.cancel()
        audioReadJob = null
        runCatching { videoSocket?.close() }
        runCatching { audioSocket?.close() }
        runCatching { controlSocket?.close() }
        runCatching { adbVideoStream?.close() }
        runCatching { adbAudioStream?.close() }
        runCatching { adbControlStream?.close() }
        videoSocket = null
        audioSocket = null
        controlSocket = null
        adbVideoStream = null
        adbAudioStream = null
        adbControlStream = null
        controlOut = null
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ADB-MANAGED SCRCPY-SERVER LIFECYCLE
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun probeRemoteSdkInt(): Int {
        return adbClient.shell("getprop ro.build.version.sdk", timeoutMs = 2_000L)
            .getOrNull()?.trim()?.toIntOrNull() ?: 0
    }

    private fun readBundledAssetBytes(assetName: String): ByteArray? {
        val ctx = appContext ?: return null
        return runCatching {
            ctx.assets.open(assetName).use { it.readBytes() }
        }.getOrNull()
    }

    private suspend fun findEmbeddedSndcpyPackageOnTarget(): String? {
        for (pkg in EMBEDDED_SNDCPY_PACKAGES) {
            val out = adbClient.shell("pm path $pkg 2>/dev/null || true", timeoutMs = 2_000L)
                .getOrNull().orEmpty()
            if (out.contains("package:")) return pkg
        }
        return null
    }

    private suspend fun tryStartAndStreamSndcpy(
        config: StreamConfig,
        onLog: (String) -> Unit
    ): Boolean {
        val embeddedPkg = findEmbeddedSndcpyPackageOnTarget()
        val targetPkg: String
        val launchComponent: String
        if (embeddedPkg != null) {
            targetPkg = embeddedPkg
            launchComponent = "$embeddedPkg/com.example.core.scrcpy.SndcpyCaptureActivity"
            activeEmbeddedSndcpyPackage = embeddedPkg
            onLog("Using embedded sndcpy host inside $embeddedPkg on target (no external APK needed)...")
        } else {
            activeEmbeddedSndcpyPackage = null
            targetPkg = SNDCPY_PACKAGE
            launchComponent = "$SNDCPY_PACKAGE/.MainActivity"
            val pkgCheck = adbClient.shell("pm path $SNDCPY_PACKAGE 2>/dev/null || true", timeoutMs = 2_500L)
                .getOrNull().orEmpty()
            if (!pkgCheck.contains("package:")) {
                val apkBytes = readBundledAssetBytes(BUNDLED_SNDCPY_ASSET)
                if (apkBytes == null || apkBytes.isEmpty()) {
                    onLog("DockLink not found on target and legacy sndcpy.apk asset unavailable.")
                    return false
                }
                onLog("Transferring bundled sndcpy.apk (${apkBytes.size / 1024} KB) to $TEMP_REMOTE_SNDCPY_PATH...")
                val pushRes = adbClient.pushFileBytes(TEMP_REMOTE_SNDCPY_PATH, apkBytes)
                if (pushRes.isFailure) {
                    lastManagedServerError = "sndcpy push failed: ${pushRes.exceptionOrNull()?.message}"
                    onLog(lastManagedServerError.orEmpty())
                    return false
                }
                onLog("Installing sndcpy helper on Android 10+ target...")
                val installOut = adbClient.shell(
                    "pm install -t -r -g $TEMP_REMOTE_SNDCPY_PATH 2>&1; rm -f $TEMP_REMOTE_SNDCPY_PATH",
                    timeoutMs = 15_000L
                ).getOrNull().orEmpty()
                if (!installOut.contains("Success", ignoreCase = true)) {
                    lastManagedServerError = "sndcpy install failed: ${installOut.lineSequence().firstOrNull()?.take(120).orEmpty()}"
                    onLog(lastManagedServerError.orEmpty())
                    return false
                }
            }
        }

        // Pre-grant PROJECT_MEDIA + RECORD_AUDIO so Android 10 can capture immediately where allowed
        adbClient.shell(
            "pm grant $targetPkg android.permission.RECORD_AUDIO 2>/dev/null || true; " +
                "appops set $targetPkg PROJECT_MEDIA allow 2>/dev/null || true; " +
                "am start -n $launchComponent >/dev/null 2>&1 || true",
            timeoutMs = 5_000L
        )
        sndcpyStarted = true
        onLog("Waiting for sndcpy audio socket (approve capture prompt on target if shown)...")

        var stream: AdbTcpClient.AdbBidirectionalStream? = null
        for (attempt in 0 until 15) {
            if (streamJob?.isActive != true) break
            delay(if (attempt == 0) 450L else 400L)
            stream = adbClient.openBidirectionalStream("localabstract:sndcpy", timeoutMs = 1_500L).getOrNull()
            if (stream != null) break
        }
        if (stream == null) {
            lastManagedServerError = "sndcpy did not open localabstract:sndcpy (approve prompt on target)"
            onLog(lastManagedServerError.orEmpty())
            stopManagedRemoteScrcpyServer()
            return false
        }

        adbAudioStream = stream
        return try {
            val delayMs = config.audioBufferMs.coerceIn(
                StreamConfig.MIN_AUDIO_BUFFER_MS,
                StreamConfig.MAX_AUDIO_BUFFER_MS
            )
            onLog("Connected to sndcpy audio stream (48 kHz stereo PCM, ${delayMs}ms buffer)")
            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = "sndcpy (Android 10+)",
                    codecName = "AudioTrack 48kHz (${delayMs}ms buf)",
                    statusDetail = "Receiving Android 10 system audio via sndcpy (${delayMs}ms)"
                )
            }
            runRawPcmAudioLoop(BufferedInputStream(stream.inputStream, 32768), delayMs)
            true
        } catch (e: Exception) {
            onLog("sndcpy stream ended: ${e.message ?: e::class.simpleName}")
            false
        } finally {
            runCatching { stream.close() }
            if (adbAudioStream === stream) adbAudioStream = null
            stopManagedRemoteScrcpyServer()
        }
    }

    private fun runRawPcmAudioLoop(input: BufferedInputStream, delayMs: Int) {
        val sampleRate = 48_000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3840)
        val targetBuf = (sampleRate.toLong() * 4L * delayMs / 1000L).toInt().coerceAtLeast(minBuf)
        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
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
            .setBufferSizeInBytes(targetBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && delayMs <= 60) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        val track = builder.build()
        synchronized(audioLock) { audioTrack = track }
        try {
            track.play()
            val pcmBuf = ByteArray(1920)
            while (streamJob?.isActive == true) {
                val read = input.read(pcmBuf)
                if (read <= 0) break
                val aligned = read - (read % 2)
                if (aligned <= 0) continue
                track.write(pcmBuf, 0, aligned)
                val db = computePcmDb(pcmBuf, aligned)
                _telemetry.update { it.copy(audioLevelDb = db) }
            }
        } finally {
            releaseAudioTrack()
        }
    }

    private suspend fun tryStartManagedRemoteScrcpyServer(
        config: StreamConfig,
        controlOnly: Boolean = false,
        onLog: (String) -> Unit
    ): Boolean {
        // Clean any stale scrcpy-server we previously spawned before probing/pushing
        stopManagedRemoteScrcpyServer()
        lastManagedServerError = null

        var probe = adbClient.shell(
            "for p in /data/local/tmp/scrcpy-server.jar /data/local/tmp/scrcpy-server; do [ -f \"\$p\" ] && echo \"\$p\" && break; done",
            timeoutMs = 2_500L
        ).getOrNull()?.trim().orEmpty()
        var pushedTemporarily = false
        if (probe.isBlank() || !probe.startsWith("/data/local/tmp/scrcpy-server")) {
            val bundledBytes = readBundledAssetBytes(BUNDLED_SCRCPY_SERVER_ASSET)
                ?: return false
            onLog("Transferring bundled scrcpy-server $SCRCPY_SERVER_VERSION (${bundledBytes.size / 1024} KB) to $TEMP_REMOTE_SCRCPY_SERVER_PATH...")
            val pushRes = adbClient.pushFileBytes(TEMP_REMOTE_SCRCPY_SERVER_PATH, bundledBytes)
            if (pushRes.isFailure) {
                onLog("scrcpy-server transfer failed: ${pushRes.exceptionOrNull()?.message ?: "sync error"}")
                return false
            }
            probe = TEMP_REMOTE_SCRCPY_SERVER_PATH
            pushedTemporarily = true
            pushedTempScrcpyServerPath = TEMP_REMOTE_SCRCPY_SERVER_PATH
        }

        val serverVersion = if (pushedTemporarily) SCRCPY_SERVER_VERSION else detectScrcpyServerVersion(probe)
        val enableAudio = !controlOnly && (config.mode == RemoteMode.MIC_AUDIO || config.enableAudioWithVideo)
        val args = buildManagedServerArgs(
            config = config,
            controlOnly = controlOnly,
            serverVersion = serverVersion,
            enableAudio = enableAudio
        ).joinToString(" ")

        onLog(
            if (pushedTemporarily) {
                "Launched bundled scrcpy-server v$serverVersion from temp storage (${if (controlOnly) "UHID control-only" else config.mode.title})..."
            } else {
                "Found $probe (v$serverVersion) on target — launching managed scrcpy-server (${if (controlOnly) "UHID control-only" else config.mode.title})..."
            }
        )
        managedRemoteServerStarted = true
        remoteServerJob?.cancel()
        remoteServerJob = scope.launch {
            val launchCmd = "CLASSPATH=$probe app_process / com.genymobile.scrcpy.Server $args"
            adbClient.openContinuousStream("shell:$launchCmd") { chunk ->
                val text = String(chunk, Charsets.UTF_8)
                text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
                    if (line.contains("ERROR", ignoreCase = true) ||
                        line.contains("Exception", ignoreCase = true) ||
                        line.contains("Failed", ignoreCase = true) ||
                        line.contains("Unsupported", ignoreCase = true)
                    ) {
                        lastManagedServerError = line.take(160)
                        onLog("scrcpy-server: ${line.take(160)}")
                    } else if (line.contains("INFO", ignoreCase = true)) {
                        onLog("scrcpy-server: ${line.take(120)}")
                    }
                }
            }
        }
        delay(240L)
        managedRemoteServerPid = adbClient.shell(
            "pgrep -f com.genymobile.scrcpy.Server 2>/dev/null || ps -A -o PID,ARGS 2>/dev/null | grep com.genymobile.scrcpy.Server | grep -v grep | awk '{print \$1}'",
            timeoutMs = 2_000L
        ).getOrNull()?.trim()?.split(Regex("\\s+"))?.lastOrNull()?.takeIf { it.all(Char::isDigit) }
        return true
    }

    private suspend fun ensureAdbVirtualDisplayIfNeeded(config: StreamConfig, onLog: (String) -> Unit): Int? {
        if (config.mode != RemoteMode.VIRTUAL_DISPLAY || !adbClient.isConnected()) return null
        val w = config.width.coerceIn(640, 1920)
        val h = config.height.coerceIn(480, 1920)
        val dpi = config.dpi.coerceIn(120, 480)
        onLog("Creating Android overlay virtual display (${w}x${h}/${dpi}dpi) via ADB...")
        adbClient.shell("settings put global overlay_display_devices \"${w}x${h}/$dpi\"", timeoutMs = 3_000L)
        managedOverlayDisplayCreated = true
        delay(450L)
        val dump = adbClient.shell(
            "dumpsys display 2>/dev/null | grep -E 'mDisplayId=|uniqueId=\"overlay:' | head -n 20",
            timeoutMs = 3_000L
        ).getOrNull().orEmpty()
        val displayId = Regex("mDisplayId=(\\d+)").findAll(dump)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .firstOrNull { it > 0 }
        activeVirtualDisplayId = displayId
        if (displayId != null) {
            onLog("Virtual display #$displayId ready (${w}x${h}/${dpi}dpi).")
            if (config.launchAppPackage.isNotBlank()) {
                adbClient.shell(
                    "am start --display $displayId -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ${config.launchAppPackage} 2>/dev/null || true",
                    timeoutMs = 3_000L
                )
            }
        } else {
            onLog("Overlay display ID not reported by dumpsys; streaming primary display at ${w}x${h}.")
        }
        return displayId
    }

    private suspend fun cleanupManagedOverlayDisplay() {
        val hadOverlay = managedOverlayDisplayCreated
        managedOverlayDisplayCreated = false
        activeVirtualDisplayId = null
        if (hadOverlay && adbClient.isConnected()) {
            adbClient.shell("settings put global overlay_display_devices null 2>/dev/null || settings delete global overlay_display_devices 2>/dev/null || true", timeoutMs = 2_500L)
        }
    }

    private suspend fun stopManagedRemoteScrcpyServer() {
        val hadServer = managedRemoteServerStarted
        val hadSndcpy = sndcpyStarted
        val embeddedPkg = activeEmbeddedSndcpyPackage
        val tempJarPath = pushedTempScrcpyServerPath
        val pid = managedRemoteServerPid
        managedRemoteServerStarted = false
        sndcpyStarted = false
        activeEmbeddedSndcpyPackage = null
        pushedTempScrcpyServerPath = null
        managedRemoteServerPid = null
        remoteServerJob?.cancel()
        remoteServerJob = null
        if (!adbClient.isConnected()) return
        if (hadServer) {
            if (!pid.isNullOrBlank() && pid.all(Char::isDigit)) {
                adbClient.shell("kill -TERM $pid 2>/dev/null || true", timeoutMs = 2_000L)
            } else {
                adbClient.shell("pkill -f com.genymobile.scrcpy.Server 2>/dev/null || true", timeoutMs = 2_000L)
            }
        }
        if (!tempJarPath.isNullOrBlank()) {
            adbClient.shell("rm -f $tempJarPath 2>/dev/null || true", timeoutMs = 2_000L)
        }
        if (hadSndcpy) {
            if (!embeddedPkg.isNullOrBlank()) {
                adbClient.shell(
                    "am startservice -a ${SndcpyHostService.ACTION_STOP} -n $embeddedPkg/com.example.core.scrcpy.SndcpyHostService 2>/dev/null || true",
                    timeoutMs = 2_000L
                )
            } else {
                adbClient.shell("am force-stop $SNDCPY_PACKAGE 2>/dev/null || true", timeoutMs = 2_000L)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // COMPLETE SCRCPY V2+ CONTROL PROTOCOL (CLIENT -> DEVICE & DEVICE -> CLIENT)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Injects a touch event at normalized coordinates [0f..1f].
     * Uses binary scrcpy control socket if active, otherwise falls back to ADB input.
     */
    fun sendTouchNormalized(action: Int, normX: Float, normY: Float) {
        if (closed) return
        val x = (normX.coerceIn(0f, 1f) * videoWidth).toInt()
        val y = (normY.coerceIn(0f, 1f) * videoHeight).toInt()
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                val scrcpyAction = when (action) {
                    MotionEvent.ACTION_DOWN -> 0
                    MotionEvent.ACTION_UP -> 1
                    MotionEvent.ACTION_MOVE -> 2
                    MotionEvent.ACTION_HOVER_MOVE -> 7
                    else -> return@launch
                }
                sendScrcpyTouchPacket(
                    out = out,
                    action = scrcpyAction,
                    x = x,
                    y = y,
                    w = videoWidth,
                    h = videoHeight,
                    pointerId = POINTER_ID_GENERIC_FINGER,
                    actionButton = 0,
                    buttons = 0
                )
            } else if (adbClient.isConnected()) {
                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        adbDownX = x
                        adbDownY = y
                        adbDownTimeMs = System.currentTimeMillis()
                        hasAdbDown = true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (hasAdbDown) {
                            val dist = hypot((x - adbDownX).toDouble(), (y - adbDownY).toDouble())
                            val elapsed = (System.currentTimeMillis() - adbDownTimeMs).toInt().coerceIn(80, 1200)
                            hasAdbDown = false
                            if (dist > 24.0) {
                                adbClient.injectSwipe(adbDownX, adbDownY, x, y, elapsed)
                            } else {
                                adbClient.injectTap(x, y)
                            }
                        } else {
                            adbClient.injectTap(x, y)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        hasAdbDown = false
                    }
                }
            }
        }
    }

    fun sendSwipeNormalized(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Int = 180) {
        if (closed) return
        val px1 = (x1.coerceIn(0f, 1f) * videoWidth).toInt()
        val py1 = (y1.coerceIn(0f, 1f) * videoHeight).toInt()
        val px2 = (x2.coerceIn(0f, 1f) * videoWidth).toInt()
        val py2 = (y2.coerceIn(0f, 1f) * videoHeight).toInt()
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                val steps = (durationMs / 16).coerceIn(4, 24)
                val stepDelayMs = (durationMs / steps).toLong().coerceAtLeast(8L)
                sendScrcpyTouchPacket(out, 0, px1, py1, videoWidth, videoHeight)
                for (i in 1..steps) {
                    delay(stepDelayMs)
                    val t = i.toFloat() / steps
                    val cx = (px1 + (px2 - px1) * t).roundToInt()
                    val cy = (py1 + (py2 - py1) * t).roundToInt()
                    sendScrcpyTouchPacket(out, 2, cx, cy, videoWidth, videoHeight)
                }
                sendScrcpyTouchPacket(out, 1, px2, py2, videoWidth, videoHeight)
            } else if (adbClient.isConnected()) {
                adbClient.injectSwipe(px1, py1, px2, py2, durationMs)
            }
        }
    }

    /** Sends scrcpy v2+ SC_CONTROL_MSG_TYPE_INJECT_SCROLL_EVENT (type 3). */
    fun sendScrollNormalized(normX: Float, normY: Float, hScroll: Float, vScroll: Float) {
        if (closed) return
        val x = (normX.coerceIn(0f, 1f) * videoWidth).toInt()
        val y = (normY.coerceIn(0f, 1f) * videoHeight).toInt()
        val hsFixed = (hScroll.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
        val vsFixed = (vScroll.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                controlWriteMutex.withLock {
                    runCatching {
                        val bb = ByteBuffer.allocate(21).order(ByteOrder.BIG_ENDIAN)
                        bb.put(SC_CONTROL_MSG_TYPE_INJECT_SCROLL_EVENT)
                        bb.putInt(x)
                        bb.putInt(y)
                        bb.putShort(videoWidth.toShort())
                        bb.putShort(videoHeight.toShort())
                        bb.putShort(hsFixed)
                        bb.putShort(vsFixed)
                        bb.putInt(0) // buttons
                        out.write(bb.array())
                        out.flush()
                    }
                }
            }
        }
    }

    fun sendKeyEvent(androidKeyCode: Int) {
        if (closed) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                sendScrcpyKeyPacket(out, 0, androidKeyCode)
                sendScrcpyKeyPacket(out, 1, androidKeyCode)
            } else if (adbClient.isConnected()) {
                adbClient.injectKeyEvent(androidKeyCode)
            }
        }
    }

    /**
     * Injects separate ACTION_DOWN (0) / ACTION_UP (1) key packets over the binary scrcpy
     * control socket when active so Wireless ADB controller buttons can be held continuously;
     * falls back to a standard ADB keyevent press when only raw ADB shell is connected.
     */
    fun sendKeyAction(androidKeyCode: Int, pressed: Boolean) {
        if (closed) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                sendScrcpyKeyPacket(out, if (pressed) 0 else 1, androidKeyCode)
            } else if (pressed && adbClient.isConnected()) {
                adbClient.injectKeyEvent(androidKeyCode)
            }
        }
    }

    fun sendText(text: String) {
        if (closed || text.isBlank()) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                sendScrcpyTextPacket(out, text)
            } else if (adbClient.isConnected()) {
                adbClient.injectSafeText(text)
            }
        }
    }

    /** Sends scrcpy v2+ SC_CONTROL_MSG_TYPE_SET_DISPLAY_POWER (type 10, 1=on / 0=off). */
    fun setScreenPowerMode(screenOn: Boolean) {
        if (closed) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                controlWriteMutex.withLock {
                    runCatching {
                        out.write(byteArrayOf(SC_CONTROL_MSG_TYPE_SET_DISPLAY_POWER, if (screenOn) 1 else 0))
                        out.flush()
                    }
                }
            } else if (adbClient.isConnected()) {
                adbClient.injectKeyEvent(if (screenOn) 224 else 26)
            }
        }
    }

    fun sendBackOrScreenOn(pressed: Boolean) {
        if (closed) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                controlWriteMutex.withLock {
                    runCatching {
                        out.write(byteArrayOf(SC_CONTROL_MSG_TYPE_BACK_OR_SCREEN_ON, if (pressed) 0 else 1))
                        out.flush()
                    }
                }
            } else if (pressed && adbClient.isConnected()) {
                adbClient.injectKeyEvent(4) // KEYCODE_BACK
            }
        }
    }

    fun expandNotificationPanel() = sendSingleByteControlMsg(SC_CONTROL_MSG_TYPE_EXPAND_NOTIFICATION_PANEL)

    fun collapsePanels() = sendSingleByteControlMsg(SC_CONTROL_MSG_TYPE_COLLAPSE_PANELS)

    fun rotateDevice() = sendSingleByteControlMsg(SC_CONTROL_MSG_TYPE_ROTATE_DEVICE)

    private fun sendSingleByteControlMsg(type: Byte) {
        if (closed) return
        scope.launch {
            val out = controlOut
            if (out != null && (controlSocket?.isClosed == false || adbControlStream?.isClosed == false)) {
                controlWriteMutex.withLock {
                    runCatching {
                        out.write(byteArrayOf(type))
                        out.flush()
                    }
                }
            }
        }
    }

    private fun startControlSocketReader(ctrl: Socket) {
        startControlStreamReader(ctrl.getInputStream()) { !ctrl.isClosed }
    }

    private fun startControlStreamReader(rawIn: InputStream, isOpen: () -> Boolean) {
        controlReadJob?.cancel()
        controlReadJob = scope.launch {
            val input = BufferedInputStream(rawIn, 4096)
            try {
                while (isActive && isOpen()) {
                    val msgType = input.read()
                    if (msgType < 0) break
                    when (msgType) {
                        SC_DEVICE_MSG_TYPE_CLIPBOARD -> {
                            val lenBytes = readFully(input, 4)
                            val len = ByteBuffer.wrap(lenBytes).order(ByteOrder.BIG_ENDIAN).int
                            if (len in 0..(256 * 1024)) {
                                val textBytes = if (len > 0) readFully(input, len) else ByteArray(0)
                                val clip = String(textBytes, Charsets.UTF_8)
                                onRemoteClipboardChanged?.invoke(clip)
                            } else {
                                break
                            }
                        }
                        SC_DEVICE_MSG_TYPE_ACK_CLIPBOARD -> {
                            // 8-byte sequence acknowledgement
                            readFully(input, 8)
                        }
                        SC_DEVICE_MSG_TYPE_UHID_OUTPUT -> {
                            // 2-byte id + 2-byte size + data
                            val hdr = readFully(input, 4)
                            val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                            bb.short // id
                            val size = bb.short.toInt() and 0xFFFF
                            if (size in 0..4096) {
                                if (size > 0) readFully(input, size)
                            } else {
                                break
                            }
                        }
                        else -> break
                    }
                }
            } catch (_: Exception) {
                // Control socket closed
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SCRCPY V2+ VIDEO & AUDIO TRANSPORT
    // ─────────────────────────────────────────────────────────────────────────

    private data class ScrcpyVideoHandshake(
        val deviceName: String,
        val codecId: Int,
        val width: Int,
        val height: Int
    )

    private fun readScrcpyVideoHandshake(input: InputStream, config: StreamConfig): ScrcpyVideoHandshake {
        val first12 = readFully(input, 12)
        val firstBb = ByteBuffer.wrap(first12).order(ByteOrder.BIG_ENDIAN)
        val maybeCodecId = firstBb.int
        val maybeW = firstBb.int
        val maybeH = firstBb.int

        // Raw 12-byte codec meta without dummy byte or device name
        if (isKnownVideoCodecId(maybeCodecId) && maybeW in 128..7680 && maybeH in 128..7680) {
            return ScrcpyVideoHandshake("", maybeCodecId, maybeW, maybeH)
        }

        val nameBytes = ByteArray(64)
        if (first12[0] == 0.toByte()) {
            // Standard scrcpy v2+ tunnel_forward=true: 1B dummy 0x00 + 64B device name + 12B codec meta
            System.arraycopy(first12, 1, nameBytes, 0, 11)
            readFullyInto(input, nameBytes, offset = 11, length = 64 - 11)
        } else {
            // Device name without dummy byte: 64B device name + 12B codec meta
            System.arraycopy(first12, 0, nameBytes, 0, 12)
            readFullyInto(input, nameBytes, offset = 12, length = 64 - 12)
        }

        val deviceName = String(nameBytes, Charsets.UTF_8).substringBefore('\u0000').trim()
        val codecMeta = readFully(input, 12)
        val metaBb = ByteBuffer.wrap(codecMeta).order(ByteOrder.BIG_ENDIAN)
        val codecId = metaBb.int
        val w = metaBb.int.takeIf { it in 128..7680 } ?: config.width
        val h = metaBb.int.takeIf { it in 128..7680 } ?: config.height
        return ScrcpyVideoHandshake(deviceName, codecId, w, h)
    }

    private fun isKnownVideoCodecId(codecId: Int): Boolean =
        codecId == CODEC_ID_H264 || codecId == CODEC_ID_H265 || codecId == CODEC_ID_AV1

    /**
     * Connects to a managed `scrcpy-server` directly via ADB's `localabstract:scrcpy` stream
     * (no external `adb forward` binary or extra TCP ports required).
     */
    private suspend fun tryAdbLocalAbstractScrcpyConnection(
        config: StreamConfig,
        onLog: (String) -> Unit
    ): Boolean {
        val primary = adbClient.openBidirectionalStream("localabstract:scrcpy", timeoutMs = 1_800L)
            .getOrNull() ?: return false
        var secondaryCtrl: AdbTcpClient.AdbBidirectionalStream? = null
        try {
            if (config.mode == RemoteMode.MIC_AUDIO) {
                adbAudioStream = primary
                onLog("Connected to scrcpy audio stream (localabstract:scrcpy)")
                runScrcpyAudioLoop(BufferedInputStream(primary.inputStream, 32768), onLog, isPrimarySocket = true)
                return true
            }

            adbVideoStream = primary
            onLog("Connected to scrcpy video stream (localabstract:scrcpy)")
            val surface = waitForValidSurface()
                ?: throw IllegalStateException("Video surface not ready yet. Stay on the Stream tab.")

            // Open secondary sockets in strict scrcpy tunnel_forward order: video -> audio -> control
            if (config.enableAudioWithVideo) {
                runCatching {
                    val audio = adbClient.openBidirectionalStream("localabstract:scrcpy", timeoutMs = 1_500L)
                        .getOrNull()
                    if (audio != null) {
                        adbAudioStream = audio
                        audioReadJob?.cancel()
                        audioReadJob = scope.launch {
                            runScrcpyAudioLoop(
                                input = BufferedInputStream(audio.inputStream, 32768),
                                onLog = onLog,
                                isPrimarySocket = false,
                                updateTransportLabel = false
                            )
                        }
                        onLog("Simultaneous scrcpy audio stream attached.")
                    }
                }
            }

            runCatching {
                val ctrl = adbClient.openBidirectionalStream("localabstract:scrcpy", timeoutMs = 1_500L)
                    .getOrNull()
                if (ctrl != null) {
                    secondaryCtrl = ctrl
                    adbControlStream = ctrl
                    controlOut = BufferedOutputStream(ctrl.outputStream, 4096)
                    startControlStreamReader(ctrl.inputStream) { !ctrl.isClosed }
                    if (config.mode == RemoteMode.GAME_MODE) {
                        registerUhidDevicesForSubset(InputSubset.ALL)
                    } else if (config.cursorMode == CursorMode.ANDROID_UHID) {
                        registerUhidDevicesForSubset(InputSubset.MOUSE)
                    }
                }
            }

            val input = BufferedInputStream(primary.inputStream, 131072)
            val handshake = readScrcpyVideoHandshake(input, config)
            val w = handshake.width
            val h = handshake.height
            videoWidth = w
            videoHeight = h

            val resolvedCodec = when (handshake.codecId) {
                CODEC_ID_H264 -> VideoCodecType.H264
                CODEC_ID_H265 -> VideoCodecType.HEVC
                CODEC_ID_AV1 -> VideoCodecType.AV1
                else -> if (config.videoCodec == VideoCodecType.AUTO) {
                    LowLatencyVideoDecoder.pickBestAutoCodec()
                } else {
                    config.videoCodec
                }
            }
            val decoderName = decoder.start(surface, resolvedCodec, w, h, config.lowLatencyDecoder)
                .getOrThrow()

            val deviceLabel = handshake.deviceName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = "scrcpy (ADB Tunnel)",
                    videoWidth = w,
                    videoHeight = h,
                    codecName = decoderName,
                    statusDetail = "Zero-copy ${w}x${h}$deviceLabel"
                )
            }
            onLog("scrcpy tunnel OK: ${handshake.deviceName.ifBlank { "target" }} (${w}x${h}, ${resolvedCodec.label})")

            val hdr = ByteArray(12)
            while (streamJob?.isActive == true && !primary.isClosed) {
                readFullyInto(input, hdr, 0, 12)
                val headerBb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                val ptsAndFlags = headerBb.long
                val packetSize = headerBb.int
                if (packetSize <= 0 || packetSize > 8 * 1024 * 1024) break
                val frameBytes = readFully(input, packetSize)
                val isConfig = (ptsAndFlags and SC_PACKET_FLAG_CONFIG) != 0L
                val isKeyFrame = (ptsAndFlags and SC_PACKET_FLAG_KEY_FRAME) != 0L
                val ptsUs = (ptsAndFlags and SC_PACKET_PTS_MASK).takeIf { !isConfig && it > 0L }
                decoder.queueAccessUnit(
                    data = frameBytes,
                    isConfig = isConfig,
                    isKeyFrame = isKeyFrame,
                    ptsUs = ptsUs
                )
            }
            return true
        } catch (e: Exception) {
            onLog("scrcpy ADB tunnel ended: ${e.message ?: e::class.simpleName}")
            runCatching { primary.close() }
            runCatching { secondaryCtrl?.close() }
            if (adbVideoStream === primary) adbVideoStream = null
            if (adbAudioStream === primary) adbAudioStream = null
            if (adbControlStream === secondaryCtrl) {
                adbControlStream = null
                controlOut = null
            }
            return false
        }
    }

    private suspend fun tryDirectScrcpyConnection(
        host: String,
        config: StreamConfig,
        onLog: (String) -> Unit
    ): Boolean {
        val sock = Socket()
        var ctrlSock: Socket? = null
        try {
            sock.tcpNoDelay = true
            sock.receiveBufferSize = 256 * 1024
            sock.soTimeout = 8_000
            sock.connect(InetSocketAddress(host, config.scrcpyPort), 1_000)
            videoSocket = sock
            onLog("Connected to scrcpy socket $host:${config.scrcpyPort}")

            if (config.mode != RemoteMode.MIC_AUDIO) {
                // Open secondary sockets in strict scrcpy tunnel_forward order: video -> audio -> control
                if (config.enableAudioWithVideo) {
                    runCatching {
                        val aSock = Socket()
                        aSock.tcpNoDelay = true
                        aSock.connect(InetSocketAddress(host, config.scrcpyPort), 900)
                        audioSocket = aSock
                        audioReadJob?.cancel()
                        audioReadJob = scope.launch {
                            runScrcpyAudioLoop(
                                input = BufferedInputStream(aSock.getInputStream(), 32768),
                                onLog = onLog,
                                isPrimarySocket = false,
                                updateTransportLabel = false
                            )
                        }
                        onLog("Simultaneous scrcpy TCP audio stream attached.")
                    }
                }
                runCatching {
                    val ctrl = Socket()
                    ctrl.tcpNoDelay = true
                    ctrl.connect(InetSocketAddress(host, config.scrcpyPort), 900)
                    ctrlSock = ctrl
                    controlSocket = ctrl
                    controlOut = BufferedOutputStream(ctrl.getOutputStream(), 4096)
                    startControlSocketReader(ctrl)
                    if (config.mode == RemoteMode.GAME_MODE) {
                        registerUhidDevicesForSubset(InputSubset.ALL)
                    } else if (config.cursorMode == CursorMode.ANDROID_UHID) {
                        registerUhidDevicesForSubset(InputSubset.MOUSE)
                    }
                }
            }

            if (config.mode == RemoteMode.MIC_AUDIO) {
                sock.soTimeout = 0
                runScrcpyAudioLoop(BufferedInputStream(sock.getInputStream(), 32768), onLog, isPrimarySocket = true)
                return true
            }

            val surface = waitForValidSurface()
                ?: throw IllegalStateException("Video surface not ready yet. Switch to Stream tab.")

            val input = BufferedInputStream(sock.getInputStream(), 131072)
            val handshake = readScrcpyVideoHandshake(input, config)
            sock.soTimeout = 0

            val w = handshake.width
            val h = handshake.height
            videoWidth = w
            videoHeight = h

            val resolvedCodec = when (handshake.codecId) {
                CODEC_ID_H264 -> VideoCodecType.H264
                CODEC_ID_H265 -> VideoCodecType.HEVC
                CODEC_ID_AV1 -> VideoCodecType.AV1
                else -> if (config.videoCodec == VideoCodecType.AUTO) {
                    LowLatencyVideoDecoder.pickBestAutoCodec()
                } else {
                    config.videoCodec
                }
            }

            val decoderName = decoder.start(surface, resolvedCodec, w, h, config.lowLatencyDecoder)
                .getOrThrow()

            val deviceLabel = handshake.deviceName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            _telemetry.update {
                it.copy(
                    isStreaming = true,
                    transportLabel = "scrcpy v2 TCP",
                    videoWidth = w,
                    videoHeight = h,
                    codecName = decoderName,
                    statusDetail = "Zero-copy ${w}x${h}$deviceLabel"
                )
            }
            if (handshake.deviceName.isNotBlank()) {
                onLog("scrcpy v2+ handshake OK: ${handshake.deviceName} (${w}x${h}, ${resolvedCodec.label})")
            }

            // Read 12-byte scrcpy v2+ frame header (8-byte PTS/flags + 4-byte packet size) + payload
            val hdr = ByteArray(12)
            while (streamJob?.isActive == true) {
                readFullyInto(input, hdr, 0, 12)
                val headerBb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                val ptsAndFlags = headerBb.long
                val packetSize = headerBb.int
                if (packetSize <= 0 || packetSize > 8 * 1024 * 1024) break
                val frameBytes = readFully(input, packetSize)
                val isConfig = (ptsAndFlags and SC_PACKET_FLAG_CONFIG) != 0L
                val isKeyFrame = (ptsAndFlags and SC_PACKET_FLAG_KEY_FRAME) != 0L
                val ptsUs = (ptsAndFlags and SC_PACKET_PTS_MASK).takeIf { !isConfig && it > 0L }
                decoder.queueAccessUnit(
                    data = frameBytes,
                    isConfig = isConfig,
                    isKeyFrame = isKeyFrame,
                    ptsUs = ptsUs
                )
            }
            return true
        } catch (e: Exception) {
            if (videoSocket === sock) {
                onLog("scrcpy TCP socket error: ${e.message ?: e::class.simpleName}")
            }
            controlReadJob?.cancel()
            controlReadJob = null
            runCatching { sock.close() }
            runCatching { ctrlSock?.close() }
            if (videoSocket === sock) videoSocket = null
            if (controlSocket === ctrlSock) {
                controlSocket = null
                controlOut = null
            }
            return false
        }
    }

    /**
     * Streams live H.264 Annex-B video over the authenticated ADB TCP connection using
     * Android's native `screenrecord --output-format=h264 -` encoder as a zero-install fallback.
     */
    private suspend fun runAdbRawH264Stream(config: StreamConfig, onLog: (String) -> Unit) {
        val surface = waitForValidSurface()
            ?: throw IllegalStateException("Video surface not ready. Open the Stream viewport first.")

        val wmSizeOut = adbClient.shell("wm size", timeoutMs = 2_000L).getOrDefault("")
        val physicalSize = parseScreenSizePx(wmSizeOut)
        val virtualDisplayId = ensureAdbVirtualDisplayIfNeeded(config, onLog)
        if (config.mode == RemoteMode.REMOTE_CAM && adbClient.isConnected()) {
            val frontExtra = if (config.cameraFacing == com.example.core.model.CameraFacing.FRONT) {
                "--ei android.intent.extras.CAMERA_FACING 1 --ez android.intent.extra.USE_FRONT_CAMERA true"
            } else {
                "--ei android.intent.extras.CAMERA_FACING 0"
            }
            onLog("Opening target ${config.cameraFacing.label} viewfinder (install scrcpy-server $SCRCPY_SERVER_VERSION for raw sensor stream)...")
            adbClient.shell("am start -a android.media.action.VIDEO_CAMERA $frontExtra 2>/dev/null || am start -a android.media.action.STILL_IMAGE_CAMERA $frontExtra 2>/dev/null || true", timeoutMs = 3_000L)
        }

        val candidates = buildAdbScreenRecordCandidates(
            requestedWidth = config.width,
            requestedHeight = config.height,
            requestedBitrateMbps = config.bitrateMbps,
            physicalSize = physicalSize,
            displayId = virtualDisplayId
        )
        var candidateIdx = 0
        var activeProfile = candidates[candidateIdx]
        var w = activeProfile.width
        var h = activeProfile.height
        videoWidth = w
        videoHeight = h

        val decoderName = decoder.start(surface, VideoCodecType.H264, w, h, config.lowLatencyDecoder)
            .getOrThrow()

        val transportTag = when {
            config.mode == RemoteMode.VIRTUAL_DISPLAY && virtualDisplayId != null -> "Virtual Display #$virtualDisplayId"
            config.mode == RemoteMode.REMOTE_CAM -> "Camera Viewfinder (${config.cameraFacing.label})"
            config.mode == RemoteMode.GAME_MODE -> "ADB Game Stream"
            else -> "ADB H.264 Stream"
        }
        val detailTag = when {
            config.mode == RemoteMode.VIRTUAL_DISPLAY && virtualDisplayId != null ->
                "Overlay virtual display #$virtualDisplayId (${w}x${h}@${config.dpi}dpi)"
            config.mode == RemoteMode.REMOTE_CAM ->
                "Camera viewfinder mirror (${config.cameraFacing.label}) — push scrcpy-server for raw sensor"
            config.mode == RemoteMode.GAME_MODE ->
                "Game Mode H.264 (${StreamConfig.formatBitrateLabel(config.bitrateMbps)})"
            else ->
                "Streaming H.264 (${activeProfile.label}) over ADB"
        }

        _telemetry.update {
            it.copy(
                isStreaming = true,
                transportLabel = transportTag,
                videoWidth = w,
                videoHeight = h,
                codecName = decoderName,
                statusDetail = detailTag
            )
        }
        onLog("Decoder $decoderName initialized ($transportTag, ${activeProfile.label}, lowLatency=${config.lowLatencyDecoder}).")

        val nalBuffer = ByteArrayOutputStream(65536)
        var lastErrorText: String? = null
        var quickFailures = 0

        while (streamJob?.isActive == true && adbClient.isConnected()) {
            val segmentStartMs = System.currentTimeMillis()
            nalBuffer.reset()
            var sawBinaryVideo = false
            val textSample = StringBuilder()

            val result = adbClient.openContinuousStream("shell:${activeProfile.command}") { chunk ->
                if (!sawBinaryVideo && textSample.length < 300) {
                    val hasStartCode = findAnnexBStartCode(chunk, 0) >= 0
                    if (hasStartCode) {
                        sawBinaryVideo = true
                    } else if (chunk.all { b -> val c = b.toInt() and 0xFF; c == 9 || c == 10 || c == 13 || c in 32..126 }) {
                        textSample.append(String(chunk, Charsets.UTF_8))
                        return@openContinuousStream
                    } else {
                        sawBinaryVideo = true
                    }
                }
                nalBuffer.write(chunk)
                val bytes = nalBuffer.toByteArray()
                var lastStart = -1
                var lastStartCodeLen = 4
                var searchFrom = 0
                while (searchFrom < bytes.size) {
                    val pos = findAnnexBStartCode(bytes, searchFrom)
                    if (pos < 0) break
                    val scLen = if (pos + 3 < bytes.size && bytes[pos + 2] == 0.toByte()) 4 else 3
                    if (lastStart >= 0 && pos > lastStart) {
                        val nal = bytes.copyOfRange(lastStart, pos)
                        val nalHeaderIdx = lastStartCodeLen
                        val nalType = if (nal.size > nalHeaderIdx) (nal[nalHeaderIdx].toInt() and 0x1F) else 0
                        decoder.queueAccessUnit(
                            data = nal,
                            isConfig = nalType == 7 || nalType == 8,
                            isKeyFrame = nalType == 5
                        )
                    }
                    lastStart = pos
                    lastStartCodeLen = scLen
                    searchFrom = pos + scLen
                }
                nalBuffer.reset()
                if (lastStart >= 0 && lastStart < bytes.size) {
                    nalBuffer.write(bytes, lastStart, bytes.size - lastStart)
                } else if (bytes.size < 512 * 1024) {
                    nalBuffer.write(bytes)
                }
            }

            if (streamJob?.isActive != true || !adbClient.isConnected()) break

            val rawErr = textSample.toString().trim().replace(Regex("\\s+"), " ")
            if (rawErr.isNotBlank() && !sawBinaryVideo) {
                lastErrorText = rawErr.take(160)
                onLog("screenrecord (${activeProfile.label}): $lastErrorText")
            }

            val elapsedMs = System.currentTimeMillis() - segmentStartMs
            if (result.isFailure || !sawBinaryVideo || elapsedMs < 2_000L) {
                quickFailures++
                if (candidateIdx + 1 < candidates.size) {
                    candidateIdx++
                    activeProfile = candidates[candidateIdx]
                    w = activeProfile.width
                    h = activeProfile.height
                    videoWidth = w
                    videoHeight = h
                    onLog("Retrying ADB H.264 stream with TV-safe profile: ${activeProfile.label}...")
                    decoder.start(surface, VideoCodecType.H264, w, h, config.lowLatencyDecoder)
                    _telemetry.update {
                        it.copy(videoWidth = w, videoHeight = h, statusDetail = "Retrying (${activeProfile.label})...")
                    }
                } else if (quickFailures >= candidates.size + 1) {
                    val reason = lastErrorText ?: "screenrecord exited repeatedly"
                    onLog("ADB H.264 stream stopped: $reason")
                    _telemetry.update {
                        it.copy(
                            isStreaming = false,
                            transportLabel = "Encoder Error",
                            statusDetail = reason
                        )
                    }
                    break
                }
            } else {
                quickFailures = 0
                onLog("Refreshing ADB H.264 stream segment (bypassing 3-minute screenrecord cap)...")
            }
            delay(150L)
        }
    }

    /**
     * Handles both scrcpy v2+ framed RAW PCM audio (optional dummy/device-meta + 4B codec ID + 12B packet headers)
     * and raw unframed 48kHz stereo 16-bit PCM streams, always releasing AudioTrack in `finally`.
     */
    private fun runScrcpyAudioLoop(
        input: BufferedInputStream,
        onLog: (String) -> Unit,
        isPrimarySocket: Boolean = true,
        updateTransportLabel: Boolean = true
    ) {
        val sampleRate = 48_000
        val delayMs = activeConfig.audioBufferMs.coerceIn(
            StreamConfig.MIN_AUDIO_BUFFER_MS,
            StreamConfig.MAX_AUDIO_BUFFER_MS
        )
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3840)
        // 48kHz stereo 16-bit PCM = 4 bytes per frame
        val targetBuf = (sampleRate.toLong() * 4L * delayMs / 1000L).toInt().coerceAtLeast(minBuf)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(targetBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && delayMs <= 60) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = builder.build()
        synchronized(audioLock) {
            audioTrack = track
        }

        try {
            track.play()

            // Probe for scrcpy v2+ audio header (1B dummy + 64B device meta + 4B codecId OR direct 4B codecId)
            input.mark(128)
            val probe4 = readFully(input, 4)
            var codecId = ByteBuffer.wrap(probe4).order(ByteOrder.BIG_ENDIAN).int
            var framedScrcpyRaw = false

            if (codecId == AUDIO_CODEC_ID_RAW) {
                framedScrcpyRaw = true
            } else if (codecId == 0 || codecId == 1) {
                if (!isPrimarySocket) {
                    val reason = if (codecId == 0) "disabled by target" else "capture error (Android 11+ needed for output audio)"
                    onLog("Remote scrcpy audio $reason (code=$codecId).")
                    _telemetry.update { it.copy(statusDetail = "scrcpy audio $reason") }
                    return
                }
                // Primary socket starts with dummy 0x00 byte followed by 64B device name + 4B codec ID
                readFully(input, 61)
                val codecBytes = readFully(input, 4)
                val afterMetaCodec = ByteBuffer.wrap(codecBytes).order(ByteOrder.BIG_ENDIAN).int
                if (afterMetaCodec == AUDIO_CODEC_ID_RAW) {
                    framedScrcpyRaw = true
                    codecId = afterMetaCodec
                } else if (afterMetaCodec == 0 || afterMetaCodec == 1) {
                    val reason = if (afterMetaCodec == 0) "disabled by target" else "capture error (Android 11+ needed for output audio)"
                    onLog("Remote scrcpy audio $reason (code=$afterMetaCodec).")
                    _telemetry.update { it.copy(statusDetail = "scrcpy audio $reason") }
                    return
                } else {
                    onLog("Unsupported scrcpy audio codec 0x${afterMetaCodec.toString(16)}; expected raw PCM.")
                    return
                }
            } else if (probe4[0] == 0.toByte() && isPrimarySocket) {
                // Skip remaining 61 bytes of [1B dummy + 64B deviceName], then read 4B audio codec ID
                readFully(input, 61)
                val codecBytes = readFully(input, 4)
                val afterMetaCodec = ByteBuffer.wrap(codecBytes).order(ByteOrder.BIG_ENDIAN).int
                if (afterMetaCodec == AUDIO_CODEC_ID_RAW) {
                    framedScrcpyRaw = true
                    codecId = afterMetaCodec
                } else if (afterMetaCodec == 0 || afterMetaCodec == 1) {
                    onLog("Remote scrcpy audio disabled or errored by target (code=$afterMetaCodec).")
                    return
                } else {
                    input.reset()
                }
            } else {
                input.reset()
            }

            if (updateTransportLabel) {
                _telemetry.update {
                    it.copy(
                        isStreaming = true,
                        transportLabel = if (framedScrcpyRaw) "scrcpy v2 Raw PCM" else "Low-Latency Mic PCM",
                        codecName = "AudioTrack 48kHz (${delayMs}ms buf)",
                        statusDetail = "Receiving remote audio (${activeConfig.audioSource.label} · ${delayMs}ms)"
                    )
                }
            }
            onLog("AudioTrack playback started (48kHz stereo, framed=$framedScrcpyRaw, delay=${delayMs}ms).")

            if (framedScrcpyRaw) {
                val hdr = ByteArray(12)
                while (streamJob?.isActive == true) {
                    readFullyInto(input, hdr, 0, 12)
                    val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                    val ptsAndFlags = bb.long
                    val packetSize = bb.int
                    if (packetSize <= 0 || packetSize > 1024 * 1024) break
                    val payload = readFully(input, packetSize)
                    val isConfig = (ptsAndFlags and SC_PACKET_FLAG_CONFIG) != 0L
                    if (!isConfig) {
                        track.write(payload, 0, payload.size)
                        val db = computePcmDb(payload, payload.size)
                        _telemetry.update { it.copy(audioLevelDb = db) }
                    }
                }
            } else {
                val pcmBuf = ByteArray(1920)
                while (streamJob?.isActive == true) {
                    val read = input.read(pcmBuf)
                    if (read <= 0) break
                    track.write(pcmBuf, 0, read)
                    val db = computePcmDb(pcmBuf, read)
                    _telemetry.update { it.copy(audioLevelDb = db) }
                }
            }
        } finally {
            releaseAudioTrack()
        }
    }

    private fun computePcmDb(buf: ByteArray, length: Int): Float {
        var sumSq = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toDouble()
            sumSq += sample * sample
            samples++
            i += 2
        }
        if (samples == 0) return -60f
        val rms = sqrt(sumSq / samples) / 32768.0
        return if (rms <= 1e-6) -60f else (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)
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

    private fun startTelemetryPoller() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            var tick = 0
            while (isActive) {
                val m = decoder.currentMetrics()
                var latestRotation: Int? = null
                if (activeConfig.mode == RemoteMode.REMOTE_CAM && adbClient.isConnected() && tick % 3 == 0) {
                    latestRotation = adbClient.fetchDeviceRotationDegrees()
                }
                _telemetry.update { current ->
                    if (!current.isStreaming) current
                    else current.copy(
                        fps = m.fps,
                        decodeLatencyMs = m.decodeLatencyMs,
                        bitrateMbps = m.bitrateMbps,
                        totalFrames = m.totalFrames,
                        codecName = if (m.codecName != "None") m.codecName else current.codecName,
                        remoteRotationDegrees = latestRotation ?: current.remoteRotationDegrees
                    )
                }
                tick++
                delay(350L)
            }
        }
    }

    private suspend fun sendScrcpyTouchPacket(
        out: BufferedOutputStream,
        action: Int,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        pointerId: Long = POINTER_ID_GENERIC_FINGER,
        actionButton: Int = 0,
        buttons: Int = 0
    ) {
        controlWriteMutex.withLock {
            runCatching {
                out.write(buildScrcpyTouchPacket(action, x, y, w, h, pointerId, actionButton, buttons))
                out.flush()
            }
        }
    }

    private suspend fun sendScrcpyKeyPacket(out: BufferedOutputStream, action: Int, keyCode: Int) {
        controlWriteMutex.withLock {
            runCatching {
                val bb = ByteBuffer.allocate(14).order(ByteOrder.BIG_ENDIAN)
                bb.put(SC_CONTROL_MSG_TYPE_INJECT_KEYCODE)
                bb.put(action.toByte())
                bb.putInt(keyCode)
                bb.putInt(0) // repeat
                bb.putInt(0) // metastate
                out.write(bb.array())
                out.flush()
            }
        }
    }

    private suspend fun sendScrcpyTextPacket(out: BufferedOutputStream, text: String) {
        val utf8 = text.take(200).toByteArray(Charsets.UTF_8)
        controlWriteMutex.withLock {
            runCatching {
                val bb = ByteBuffer.allocate(5 + utf8.size).order(ByteOrder.BIG_ENDIAN)
                bb.put(SC_CONTROL_MSG_TYPE_INJECT_TEXT)
                bb.putInt(utf8.size)
                bb.put(utf8)
                out.write(bb.array())
                out.flush()
            }
        }
    }

    private fun readFully(input: InputStream, size: Int): ByteArray {
        val out = ByteArray(size)
        readFullyInto(input, out, 0, size)
        return out
    }

    private fun readFullyInto(input: InputStream, out: ByteArray, offset: Int, length: Int) {
        var pos = 0
        while (pos < length) {
            val r = input.read(out, offset + pos, length - pos)
            if (r < 0) throw EOFException("Stream ended")
            pos += r
        }
    }

    private suspend fun detectScrcpyServerVersion(serverPath: String): String {
        val fromFileName = Regex("""(\d+\.\d+(?:\.\d+)?)""").find(serverPath.substringAfterLast('/'))?.groupValues?.getOrNull(1)
        if (!fromFileName.isNullOrBlank()) return fromFileName
        val detected = adbClient.shell(
            "unzip -p \"$serverPath\" META-INF/MANIFEST.MF 2>/dev/null | grep -i -E 'Implementation-Version|Scrcpy-Version' | head -n 1 || true",
            timeoutMs = 1_500L
        ).getOrNull().orEmpty()
        val fromManifest = Regex("""(\d+\.\d+(?:\.\d+)?)""").find(detected)?.groupValues?.getOrNull(1)
        return fromManifest?.takeIf { it.isNotBlank() } ?: SCRCPY_SERVER_VERSION
    }

    companion object {
        const val SCRCPY_SERVER_VERSION = "3.3.4"
        const val BUNDLED_SCRCPY_SERVER_ASSET = "scrcpy-server-v3.3.4.jar"
        const val TEMP_REMOTE_SCRCPY_SERVER_PATH = "/data/local/tmp/docklink-scrcpy-server-3.3.4.jar"
        const val BUNDLED_SNDCPY_ASSET = "sndcpy.apk"
        const val TEMP_REMOTE_SNDCPY_PATH = "/data/local/tmp/docklink-sndcpy.apk"
        const val SNDCPY_PACKAGE = "com.rom1v.sndcpy"
        val EMBEDDED_SNDCPY_PACKAGES = listOf(
            "com.aistudio.docklink.v7k2mx",
            "com.dock.link",
            "com.dock.scrcpy",
            "com.dock.control"
        )

        /**
         * Builds the CLI argument vector for `com.genymobile.scrcpy.Server` targeting scrcpy 3.x (3.3.4).
         * Supports scrcpy 3.0+ virtual display (`new_display=WxH/DPI`, `vd_destroy_content=true`,
         * `display_ime_policy=local`), camera sensor capture, UHID control-only, and raw audio streaming.
         */
        fun buildManagedServerArgs(
            config: StreamConfig,
            controlOnly: Boolean,
            serverVersion: String = SCRCPY_SERVER_VERSION,
            enableAudio: Boolean = (!controlOnly && config.mode == RemoteMode.MIC_AUDIO)
        ): List<String> {
            val maxSize = maxOf(config.width, config.height).coerceIn(480, 3840)
            val effectiveMbps = if (config.bitrateMbps <= 0f) 8f else config.bitrateMbps.coerceIn(1f, 60f)
            val bitRateBps = (effectiveMbps * 1_000_000f).toInt()
            val codecArg = when (config.videoCodec) {
                VideoCodecType.HEVC -> "h265"
                VideoCodecType.AV1 -> "av1"
                else -> "h264"
            }
            val isAudioOnly = !controlOnly && config.mode == RemoteMode.MIC_AUDIO
            val enableVideo = !controlOnly && !isAudioOnly
            return buildList {
                add(serverVersion.trim().ifBlank { SCRCPY_SERVER_VERSION })
                add("log_level=info")
                add("tunnel_forward=true")
                add("send_dummy_byte=${!controlOnly}")
                add("send_device_meta=${!controlOnly}")
                add("send_codec_meta=${!controlOnly}")
                add("send_frame_meta=${!controlOnly}")
                add("control=${!isAudioOnly}")
                add("video=$enableVideo")
                add("audio=$enableAudio")
                if (enableVideo) {
                    add("max_size=$maxSize")
                    if (config.maxFps > 0) {
                        add("max_fps=${config.maxFps.coerceIn(15, 144)}")
                    }
                    add("video_bit_rate=$bitRateBps")
                    add("video_codec=$codecArg")
                    when (config.mode) {
                        RemoteMode.REMOTE_CAM -> {
                            add("video_source=camera")
                            add("camera_facing=${config.cameraFacing.id}")
                            add("camera_size=${config.width}x${config.height}")
                            add("camera_fps=${config.maxFps.coerceIn(15, 60)}")
                        }
                        RemoteMode.VIRTUAL_DISPLAY -> {
                            val dpi = config.dpi.coerceIn(120, 480)
                            add("new_display=${config.width}x${config.height}/$dpi")
                            add("vd_destroy_content=true")
                            add("display_ime_policy=local")
                        }
                        RemoteMode.GAME_MODE -> {
                            add("stay_awake=true")
                            add("power_off_on_close=false")
                        }
                        else -> Unit
                    }
                }
                if (enableAudio) {
                    add("audio_codec=raw")
                    add("audio_source=${config.audioSource.scrcpyArg}")
                    add(
                        "audio_buffer=${
                            config.audioBufferMs.coerceIn(
                                StreamConfig.MIN_AUDIO_BUFFER_MS,
                                StreamConfig.MAX_AUDIO_BUFFER_MS
                            )
                        }"
                    )
                }
                add("cleanup=true")
            }
        }

        data class ScreenRecordCandidate(
            val width: Int,
            val height: Int,
            val bitrateBps: Int,
            val label: String,
            val command: String
        )

        /** Parses `Override size: WxH` or `Physical size: WxH` from `adb shell wm size`. */
        fun parseScreenSizePx(wmSizeOutput: String): Pair<Int, Int>? {
            val match = Regex("(?:Override|Physical) size:\\s*(\\d{3,4})x(\\d{3,4})")
                .findAll(wmSizeOutput)
                .lastOrNull() ?: return null
            val w = match.groupValues[1].toIntOrNull() ?: return null
            val h = match.groupValues[2].toIntOrNull() ?: return null
            return if (w in 240..7680 && h in 240..7680) w to h else null
        }

        /** Finds the next Annex-B 3-byte (`00 00 01`) or 4-byte (`00 00 00 01`) start code offset. */
        fun findAnnexBStartCode(bytes: ByteArray, fromIndex: Int): Int {
            var i = fromIndex.coerceAtLeast(0)
            val limit = bytes.size - 3
            while (i <= limit) {
                if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) {
                    if (bytes[i + 2] == 1.toByte()) return i
                    if (i + 3 < bytes.size && bytes[i + 2] == 0.toByte() && bytes[i + 3] == 1.toByte()) return i
                }
                i++
            }
            return -1
        }

        /**
         * Builds a TV-safe `screenrecord` fallback ladder:
         * 1. Requested size aligned to multiples of 16 (matching physical landscape/portrait orientation).
         * 2. 1280x720 (or 720x1280) @ 4 Mbps (widely supported on Android TV Amlogic/MediaTek SoCs).
         * 3. 848x480 (or 480x848) @ 2.5 Mbps.
         * 4. Bare `screenrecord --output-format=h264 -` letting the TV pick its native encoder defaults.
         */
        fun buildAdbScreenRecordCandidates(
            requestedWidth: Int,
            requestedHeight: Int,
            requestedBitrateMbps: Float,
            physicalSize: Pair<Int, Int>?,
            displayId: Int? = null
        ): List<ScreenRecordCandidate> {
            val isTargetLandscape = physicalSize?.let { it.first >= it.second }
                ?: (requestedWidth >= requestedHeight)
            fun align16(v: Int): Int = ((v.coerceIn(480, 1920)) / 16) * 16
            var reqW = align16(requestedWidth)
            var reqH = align16(requestedHeight)
            if (isTargetLandscape && reqW < reqH) {
                val tmp = reqW; reqW = reqH; reqH = tmp
            } else if (!isTargetLandscape && reqW > reqH) {
                val tmp = reqW; reqW = reqH; reqH = tmp
            }
            val effectiveMbps = if (requestedBitrateMbps <= 0f) {
                if (maxOf(reqW, reqH) <= 1280) 4f else 6f
            } else {
                requestedBitrateMbps.coerceIn(1f, 32f)
            }
            val reqBps = (effectiveMbps * 1_000_000f).toInt()
            val dispFlag = displayId?.let { "--display-id=$it " }.orEmpty()

            val out = mutableListOf<ScreenRecordCandidate>()
            out += ScreenRecordCandidate(
                width = reqW,
                height = reqH,
                bitrateBps = reqBps,
                label = "${reqW}x${reqH} · ${(reqBps / 1_000_000f)} Mbps",
                command = "screenrecord ${dispFlag}--output-format=h264 --bit-rate=$reqBps --size=${reqW}x${reqH} -"
            )
            val hdW = if (isTargetLandscape) 1280 else 720
            val hdH = if (isTargetLandscape) 720 else 1280
            if (hdW != reqW || hdH != reqH) {
                out += ScreenRecordCandidate(
                    width = hdW,
                    height = hdH,
                    bitrateBps = 4_000_000,
                    label = "${hdW}x${hdH} · 4 Mbps",
                    command = "screenrecord --output-format=h264 --bit-rate=4000000 --size=${hdW}x${hdH} -"
                )
            }
            val sdW = if (isTargetLandscape) 848 else 480
            val sdH = if (isTargetLandscape) 480 else 848
            out += ScreenRecordCandidate(
                width = sdW,
                height = sdH,
                bitrateBps = 2_500_000,
                label = "${sdW}x${sdH} · 2.5 Mbps",
                command = "screenrecord --output-format=h264 --bit-rate=2500000 --size=${sdW}x${sdH} -"
            )
            val natW = physicalSize?.first?.let { align16(it) } ?: hdW
            val natH = physicalSize?.second?.let { align16(it) } ?: hdH
            out += ScreenRecordCandidate(
                width = natW,
                height = natH,
                bitrateBps = 3_000_000,
                label = "Native default",
                command = "screenrecord --output-format=h264 -"
            )
            return out
        }

        private const val CODEC_ID_H264 = 0x68323634 // "h264"
        private const val CODEC_ID_H265 = 0x68323635 // "h265"
        private const val CODEC_ID_AV1 = 0x00617631  // "\0av1"
        private const val AUDIO_CODEC_ID_RAW = 0x00726177 // "\0raw"

        private const val SC_PACKET_FLAG_CONFIG = 1L shl 63
        private const val SC_PACKET_FLAG_KEY_FRAME = 1L shl 62
        private const val SC_PACKET_PTS_MASK = 0x3FFF_FFFF_FFFF_FFFFL

        private const val SC_CONTROL_MSG_TYPE_INJECT_KEYCODE: Byte = 0
        private const val SC_CONTROL_MSG_TYPE_INJECT_TEXT: Byte = 1
        private const val SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT: Byte = 2
        private const val SC_CONTROL_MSG_TYPE_INJECT_SCROLL_EVENT: Byte = 3
        private const val SC_CONTROL_MSG_TYPE_BACK_OR_SCREEN_ON: Byte = 4
        private const val SC_CONTROL_MSG_TYPE_EXPAND_NOTIFICATION_PANEL: Byte = 5
        private const val SC_CONTROL_MSG_TYPE_EXPAND_SETTINGS_PANEL: Byte = 6
        private const val SC_CONTROL_MSG_TYPE_COLLAPSE_PANELS: Byte = 7
        private const val SC_CONTROL_MSG_TYPE_SET_DISPLAY_POWER: Byte = 10
        private const val SC_CONTROL_MSG_TYPE_ROTATE_DEVICE: Byte = 11

        private const val SC_DEVICE_MSG_TYPE_CLIPBOARD = 0
        private const val SC_DEVICE_MSG_TYPE_ACK_CLIPBOARD = 1
        private const val SC_DEVICE_MSG_TYPE_UHID_OUTPUT = 2

        const val POINTER_ID_MOUSE: Long = -1L
        const val POINTER_ID_GENERIC_FINGER: Long = -2L

        /**
         * Encodes a 32-byte scrcpy v2/v3 `SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT` packet.
         * Uses zero pressure on ACTION_UP (1) and ACTION_HOVER_MOVE (7), and full pressure on press/move.
         */
        fun buildScrcpyTouchPacket(
            action: Int,
            x: Int,
            y: Int,
            w: Int,
            h: Int,
            pointerId: Long = POINTER_ID_GENERIC_FINGER,
            actionButton: Int = 0,
            buttons: Int = 0
        ): ByteArray {
            val bb = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
            bb.put(SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT)
            bb.put(action.toByte())
            bb.putLong(pointerId)
            bb.putInt(x.coerceAtLeast(0))
            bb.putInt(y.coerceAtLeast(0))
            bb.putShort(w.coerceIn(1, 0xFFFF).toShort())
            bb.putShort(h.coerceIn(1, 0xFFFF).toShort())
            val pressure = if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_HOVER_MOVE) 0 else 0xFFFF
            bb.putShort(pressure.toShort())
            bb.putInt(actionButton)
            bb.putInt(buttons)
            return bb.array()
        }
    }
}
