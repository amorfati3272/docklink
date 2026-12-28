package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import androidx.core.content.ContextCompat
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioSource
import com.example.core.model.RemoteMode
import com.example.data.AppThemeMode
import com.example.ui.DockViewModel
import com.example.ui.components.LocalIsAndroidTv
import com.example.ui.components.StartupGuideDeckBanner
import com.example.ui.components.rememberIsAndroidTv
import com.example.ui.components.rememberIsWearOs
import com.example.ui.theme.DockLinkTheme
import com.example.ui.theme.LightBg
import com.example.ui.theme.ObsidianBg

class MainActivity : ComponentActivity() {
    private var volumeMouseHandler: ((keyCode: Int, isDown: Boolean) -> Boolean)? = null
    private val suppressedVolumeKeyCodes = mutableSetOf<Int>()
    private val pendingShortcutSurface = mutableStateOf<String?>(null)
    private val shortcutRequestNonce = mutableStateOf(0)
    private var physicalPads: PhysicalPads? = null

    private fun releaseSuppressedVolumeKeys() {
        if (suppressedVolumeKeyCodes.isEmpty()) return
        val handler = volumeMouseHandler
        val activeCodes = suppressedVolumeKeyCodes.toList()
        suppressedVolumeKeyCodes.clear()
        activeCodes.forEach { keyCode ->
            handler?.invoke(keyCode, false)
        }
    }

    private var uhidGamepadButtonsMask: Int = 0
    private var lastUhidMouseX: Float = Float.NaN
    private var lastUhidMouseY: Float = Float.NaN

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount > 0 && code in suppressedVolumeKeyCodes) {
                    return true
                }
                if (event.repeatCount == 0) {
                    val handled = volumeMouseHandler?.invoke(code, true) == true
                    if (handled) {
                        suppressedVolumeKeyCodes.add(code)
                        return true
                    }
                }
            } else if (event.action == KeyEvent.ACTION_UP && suppressedVolumeKeyCodes.remove(code)) {
                volumeMouseHandler?.invoke(code, false)
                return true
            }
        }

        if (physicalPads?.dispatchKeyEvent(event) == true) {
            return true
        }

        val scrcpy = (application as? DockLinkApplication)?.scrcpyClient
        if (scrcpy != null && scrcpy.isInputPassthroughActive()) {
            val pressed = event.action == KeyEvent.ACTION_DOWN
            val isAction = event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP
            val isGamepadSource = (event.source and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
            if (isAction && isGamepadSource) {
                val bit = mapGamepadKeyCodeToBit(code)
                if (bit != 0) {
                    uhidGamepadButtonsMask = if (pressed) {
                        uhidGamepadButtonsMask or bit
                    } else {
                        uhidGamepadButtonsMask and bit.inv()
                    }
                    if (scrcpy.forwardHardwareGamepadReport(uhidGamepadButtonsMask, 8, 0, 0, 0, 0, 0, 0)) {
                        return true
                    }
                }
            } else if (isAction && code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_HOME && code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (scrcpy.forwardHardwareKeyEvent(code, pressed, event.metaState)) {
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        if (physicalPads?.dispatchGenericMotionEvent(ev) == true) {
            return true
        }
        val scrcpy = (application as? DockLinkApplication)?.scrcpyClient
        if (scrcpy != null && scrcpy.isInputPassthroughActive()) {
            val isJoystick = (ev.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
            val isMouse = (ev.source and android.view.InputDevice.SOURCE_MOUSE) == android.view.InputDevice.SOURCE_MOUSE
            if (isJoystick && ev.action == android.view.MotionEvent.ACTION_MOVE) {
                val lx = (ev.getAxisValue(android.view.MotionEvent.AXIS_X) * 127f).toInt().coerceIn(-127, 127)
                val ly = (ev.getAxisValue(android.view.MotionEvent.AXIS_Y) * 127f).toInt().coerceIn(-127, 127)
                val rx = (ev.getAxisValue(android.view.MotionEvent.AXIS_Z) * 127f).toInt().coerceIn(-127, 127)
                val ry = (ev.getAxisValue(android.view.MotionEvent.AXIS_RZ) * 127f).toInt().coerceIn(-127, 127)
                val lt = (ev.getAxisValue(android.view.MotionEvent.AXIS_LTRIGGER) * 255f).toInt().coerceIn(0, 255)
                val rt = (ev.getAxisValue(android.view.MotionEvent.AXIS_RTRIGGER) * 255f).toInt().coerceIn(0, 255)
                val hatX = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val hatY = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                val hat = when {
                    hatY < -0.5f && hatX < -0.5f -> 7
                    hatY < -0.5f && hatX > 0.5f -> 1
                    hatY < -0.5f -> 0
                    hatY > 0.5f && hatX > 0.5f -> 3
                    hatY > 0.5f && hatX < -0.5f -> 5
                    hatY > 0.5f -> 4
                    hatX > 0.5f -> 2
                    hatX < -0.5f -> 6
                    else -> 8
                }
                if (scrcpy.forwardHardwareGamepadReport(uhidGamepadButtonsMask, hat, lx, ly, rx, ry, lt, rt)) {
                    return true
                }
            } else if (isMouse) {
                val wheel = (ev.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL) * 3f).toInt().coerceIn(-127, 127)
                val dx = if (lastUhidMouseX.isNaN()) 0 else (ev.x - lastUhidMouseX).toInt().coerceIn(-127, 127)
                val dy = if (lastUhidMouseY.isNaN()) 0 else (ev.y - lastUhidMouseY).toInt().coerceIn(-127, 127)
                lastUhidMouseX = ev.x
                lastUhidMouseY = ev.y
                var btnMask = 0
                if ((ev.buttonState and android.view.MotionEvent.BUTTON_PRIMARY) != 0) btnMask = btnMask or 0x01
                if ((ev.buttonState and android.view.MotionEvent.BUTTON_SECONDARY) != 0) btnMask = btnMask or 0x02
                if ((ev.buttonState and android.view.MotionEvent.BUTTON_TERTIARY) != 0) btnMask = btnMask or 0x04
                if (dx != 0 || dy != 0 || wheel != 0 || btnMask != 0) {
                    if (scrcpy.forwardHardwareMouseDelta(dx, dy, wheel, btnMask)) {
                        return true
                    }
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun mapGamepadKeyCodeToBit(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> 1 shl 0
        KeyEvent.KEYCODE_BUTTON_B -> 1 shl 1
        KeyEvent.KEYCODE_BUTTON_X -> 1 shl 2
        KeyEvent.KEYCODE_BUTTON_Y -> 1 shl 3
        KeyEvent.KEYCODE_BUTTON_L1 -> 1 shl 4
        KeyEvent.KEYCODE_BUTTON_R1 -> 1 shl 5
        KeyEvent.KEYCODE_BUTTON_SELECT -> 1 shl 6
        KeyEvent.KEYCODE_BUTTON_START -> 1 shl 7
        KeyEvent.KEYCODE_BUTTON_THUMBL -> 1 shl 8
        KeyEvent.KEYCODE_BUTTON_THUMBR -> 1 shl 9
        KeyEvent.KEYCODE_BUTTON_MODE -> 1 shl 10
        else -> 0
    }

    override fun onPause() {
        releaseSuppressedVolumeKeys()
        physicalPads?.releaseNeutral()
        super.onPause()
    }

    override fun onDestroy() {
        physicalPads?.close()
        physicalPads = null
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) {
            releaseSuppressedVolumeKeys()
            physicalPads?.releaseNeutral()
        }
        super.onWindowFocusChanged(hasFocus)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        physicalPads = PhysicalPads(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        pendingShortcutSurface.value = intent?.getStringExtra("wear_surface")
        if (pendingShortcutSurface.value != null) {
            shortcutRequestNonce.value += 1
        }
        setContent {
            NativeDesktop((application as DockLinkApplication).freeRdpSessionClient)
            val activeShortcutSurface by pendingShortcutSurface
            val activeShortcutNonce by shortcutRequestNonce
            DockLinkApp(
                physicalPads = physicalPads,
                initialWearSurface = activeShortcutSurface,
                shortcutNonce = activeShortcutNonce,
                onConsumedShortcut = {
                    pendingShortcutSurface.value = null
                    intent?.removeExtra("wear_surface")
                },
                onSystemBarThemeChanged = { darkTheme, _ ->
                    val style = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                },
                onKeepScreenOnChanged = { keepOn ->
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                },
                onFullScreenLandscapeChanged = { fullScreen, landscape ->
                    requestedOrientation = if (fullScreen && landscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    if (fullScreen) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                },
                onVolumeMouseHandlerChanged = { handler ->
                    if (handler == null) {
                        releaseSuppressedVolumeKeys()
                    }
                    volumeMouseHandler = handler
                },
                onEnterPipMode = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            enterPictureInPictureMode(params)
                        }.isSuccess
                    } else {
                        false
                    }
                },
                onClientBrightnessOverride = { level ->
                    val lp = window.attributes
                    lp.screenBrightness = if (level != null) {
                        level.coerceIn(0.01f, 1.0f)
                    } else {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    window.attributes = lp
                }
            )
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val surface = intent.getStringExtra("wear_surface")
        if (!surface.isNullOrBlank()) {
            pendingShortcutSurface.value = surface
            shortcutRequestNonce.value += 1
        }
    }
}

@Composable
private fun DockLinkApp(
    physicalPads: PhysicalPads? = null,
    onSystemBarThemeChanged: (darkTheme: Boolean, amoled: Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onFullScreenLandscapeChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit,
    onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit,
    onEnterPipMode: () -> Boolean = { false },
    onClientBrightnessOverride: (Float?) -> Unit = {},
    initialWearSurface: String? = null,
    shortcutNonce: Int = 0,
    onConsumedShortcut: () -> Unit = {},
    viewModel: DockViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DockDestination.DOCK.route

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedDevices by viewModel.savedDevices.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appearance by viewModel.appearanceSettings.collectAsStateWithLifecycle()
    val pendingNearbyConnection by viewModel.pendingNearbyConnection.collectAsStateWithLifecycle()
    val adbState by viewModel.adbConnectionState.collectAsStateWithLifecycle()
    val connectedEndpoint by viewModel.connectedEndpoint.collectAsStateWithLifecycle()
    val adbLastError by viewModel.adbLastError.collectAsStateWithLifecycle()
    val streamTelemetry by viewModel.streamTelemetry.collectAsStateWithLifecycle()
    val isMdnsScanning by viewModel.isMdnsScanning.collectAsStateWithLifecycle()
    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
    val isWebHubRunning by viewModel.isWebHubRunning.collectAsStateWithLifecycle()
    val webHubActivePort by viewModel.webHubActivePort.collectAsStateWithLifecycle()
    val webHubClientCount by viewModel.webHubClientCount.collectAsStateWithLifecycle()
    val webHubLastError by viewModel.webHubLastError.collectAsStateWithLifecycle()
    val hidState by viewModel.hidState.collectAsStateWithLifecycle()
    val homeServerState by viewModel.homeServerState.collectAsStateWithLifecycle()
    val deviceLinkState by viewModel.deviceLinkState.collectAsStateWithLifecycle()
    val linkTransportState by viewModel.linkTransportState.collectAsStateWithLifecycle()
    val embeddedTailnetState by viewModel.embeddedTailnetState.collectAsStateWithLifecycle()
    val embeddedWireGuardState by viewModel.embeddedWireGuardState.collectAsStateWithLifecycle()
    val builtInBrowserSession by viewModel.builtInBrowserSession.collectAsStateWithLifecycle()
    val castReceiverState by viewModel.castReceiverState.collectAsStateWithLifecycle()
    val showCastStageOverlay by viewModel.showCastStageOverlay.collectAsStateWithLifecycle()
    val powerBudgetState by viewModel.powerBudgetState.collectAsStateWithLifecycle()
    val remoteSndcpyAudioState by viewModel.remoteSndcpyAudioState.collectAsStateWithLifecycle()
    val moonlightSessionState by viewModel.moonlightSessionState.collectAsStateWithLifecycle()
    val vncSessionState by viewModel.vncSessionState.collectAsStateWithLifecycle()
    val freeRdpSessionState by viewModel.freeRdpSessionState.collectAsStateWithLifecycle()
    val sndcpyRemoteStatus by viewModel.sndcpyRemoteStatus.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val stepAdb = stringResource(R.string.progress_step_adb)
    val stepServer = stringResource(R.string.progress_step_server)
    val stepTunnel = stringResource(R.string.progress_step_tunnel)
    val stepLive = stringResource(R.string.progress_step_live)
    val stepConnect = stringResource(R.string.progress_step_connect)
    val stepAuth = stringResource(R.string.progress_step_auth)
    val stepReady = stringResource(R.string.progress_step_ready)
    val stepCapture = stringResource(R.string.progress_step_capture)
    val stepAudio = stringResource(R.string.progress_step_audio)
    val stepPrepare = stringResource(R.string.progress_step_prepare)
    val stepPush = stringResource(R.string.progress_step_push)
    val stepInstall = stringResource(R.string.progress_step_install)
    val stepDone = stringResource(R.string.progress_step_done)
    val stepStream = stringResource(R.string.progress_step_stream)

    val activeOperationProgress = remember(
        streamTelemetry,
        adbState,
        remoteSndcpyAudioState,
        moonlightSessionState,
        vncSessionState,
        freeRdpSessionState,
        uiState.isPairing,
        uiState.pairingStatusMessage,
        uiState.isInstallingSelf,
        uiState.wearInstallStatus,
        sndcpyRemoteStatus,
        uiState.streamConfig.mode
    ) {
        val scrcpyConnecting = streamTelemetry.isStreaming && (
            streamTelemetry.transportLabel.contains("Connecting", ignoreCase = true) ||
                streamTelemetry.statusDetail.contains("Initializing", ignoreCase = true) ||
                streamTelemetry.statusDetail.contains("scrcpy-server", ignoreCase = true) ||
                streamTelemetry.statusDetail.contains("tunnel", ignoreCase = true) ||
                streamTelemetry.statusDetail.contains("Retrying", ignoreCase = true)
            )
        when {
            scrcpyConnecting -> {
                val detailLower = streamTelemetry.statusDetail.lowercase()
                val idx = when {
                    detailLower.contains("zero-copy") || detailLower.contains("receiving") -> 3
                    detailLower.contains("tunnel") || detailLower.contains("socket") || detailLower.contains("retrying") -> 2
                    detailLower.contains("scrcpy-server") || detailLower.contains("starting") -> 1
                    else -> 0
                }
                com.example.ui.components.common.AppOperationProgress(
                    id = "scrcpy_connect",
                    title = "scrcpy · ${uiState.streamConfig.mode.shortLabel}",
                    steps = listOf(stepAdb, stepServer, stepTunnel, stepLive),
                    activeStepIndex = idx,
                    detail = streamTelemetry.statusDetail
                )
            }
            remoteSndcpyAudioState.isStarting -> {
                val detailLower = remoteSndcpyAudioState.statusDetail.lowercase()
                val idx = when {
                    detailLower.contains("connect") || detailLower.contains("audio") || detailLower.contains("stream") -> 3
                    detailLower.contains("launch") || detailLower.contains("capture") || detailLower.contains("permission") -> 2
                    detailLower.contains("sndcpy") || detailLower.contains("install") || detailLower.contains("download") -> 1
                    else -> 0
                }
                com.example.ui.components.common.AppOperationProgress(
                    id = "sndcpy_audio",
                    title = "Wi-Fi Sound (sndcpy)",
                    steps = listOf(stepAdb, "sndcpy", stepCapture, stepAudio),
                    activeStepIndex = idx,
                    detail = remoteSndcpyAudioState.statusDetail
                )
            }
            moonlightSessionState.isConnecting || vncSessionState.isConnecting || freeRdpSessionState.isConnecting -> {
                val (title, detail) = when {
                    moonlightSessionState.isConnecting -> "Moonlight" to moonlightSessionState.statusMessage
                    vncSessionState.isConnecting -> "VNC" to vncSessionState.statusDetail
                    else -> "RDP" to freeRdpSessionState.statusDetail
                }
                val lower = detail.lowercase()
                val idx = when {
                    lower.contains("frame") || lower.contains("stream") || lower.contains("video") || lower.contains("desktop") -> 2
                    lower.contains("auth") || lower.contains("pair") || lower.contains("handshak") || lower.contains("negotiat") -> 1
                    else -> 0
                }
                com.example.ui.components.common.AppOperationProgress(
                    id = "remote_desktop_connect",
                    title = title,
                    steps = listOf(stepConnect, stepAuth, stepStream),
                    activeStepIndex = idx,
                    detail = detail
                )
            }
            adbState == com.example.core.model.AdbConnectionState.CONNECTING ||
                adbState == com.example.core.model.AdbConnectionState.AWAITING_AUTHORIZATION ||
                uiState.isPairing -> {
                val idx = when {
                    adbState == com.example.core.model.AdbConnectionState.AWAITING_AUTHORIZATION -> 1
                    uiState.isPairing -> 1
                    else -> 0
                }
                val detail = when {
                    uiState.isPairing -> uiState.pairingStatusMessage.orEmpty().ifBlank { "Pairing Wireless ADB…" }
                    adbState == com.example.core.model.AdbConnectionState.AWAITING_AUTHORIZATION ->
                        "Tap Allow on target device RSA authorization prompt"
                    else -> "Connecting Wireless ADB…"
                }
                com.example.ui.components.common.AppOperationProgress(
                    id = "adb_connect",
                    title = "Wireless ADB",
                    steps = listOf(stepConnect, stepAuth, stepReady),
                    activeStepIndex = idx,
                    detail = detail
                )
            }
            uiState.isInstallingSelf || sndcpyRemoteStatus.isBusy -> {
                val detail = if (sndcpyRemoteStatus.isBusy) {
                    sndcpyRemoteStatus.statusMessage
                } else {
                    uiState.wearInstallStatus.orEmpty()
                }
                val lower = detail.lowercase()
                val idx = when {
                    lower.contains("done") || lower.contains("installed") || lower.contains("launch") -> 3
                    lower.contains("install") || lower.contains("grant") || lower.contains("pm ") -> 2
                    lower.contains("push") || lower.contains("upload") || lower.contains("download") || lower.contains("extract") -> 1
                    else -> 0
                }
                com.example.ui.components.common.AppOperationProgress(
                    id = "remote_install",
                    title = if (sndcpyRemoteStatus.isBusy) "sndcpy Setup" else "APK Install",
                    steps = listOf(stepPrepare, stepPush, stepInstall, stepDone),
                    activeStepIndex = idx,
                    detail = detail
                )
            }
            else -> null
        }
    }

    DisposableEffect(physicalPads, viewModel) {
        viewModel.attachPhysicalPads(physicalPads)
        onDispose {
            viewModel.detachPhysicalPads(physicalPads)
        }
    }

    // Coordinate foreground/background battery budget & unstick any held Bluetooth HID inputs
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.releaseAllHidInputs()
                Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Runtime notification permission request for Android 13+ Foreground Service notification
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.toggleWebHub()
    }

    // Zero-permission system file picker to push any standalone Wear OS .APK over Wireless ADB
    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.installCustomApkUriOnTarget(uri)
        }
    }

    // Zero-permission file picker for local Shizuku .APK install tagged with com.android.vending
    val shizukuApkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.installLocalApkUriViaShizuku(uri)
        }
    }

    // Standard Android MediaProjection consent launcher for the embedded Moonlight Host server
    val moonlightHostProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            viewModel.startMoonlightHost(result.resultCode, data)
        } else {
            viewModel.showBanner("Screen capture permission cancelled — Moonlight Host not started")
        }
    }

    // Android-to-Android Wi-Fi Audio runtime RECORD_AUDIO & MediaProjection launchers
    var pendingWifiAudioConfig by remember { mutableStateOf<WifiAudioConfig?>(null) }
    val wifiAudioProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val cfg = pendingWifiAudioConfig
        pendingWifiAudioConfig = null
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null && cfg != null) {
            viewModel.startWifiAudioSystemSender(result.resultCode, data, cfg)
        } else {
            viewModel.showBanner("Audio capture permission cancelled — Wi-Fi Audio not started")
        }
    }
    val launchWifiAudioCapture: (WifiAudioConfig) -> Unit = { cfg ->
        if (cfg.source == WifiAudioSource.SYSTEM_AUDIO && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            if (mpm != null) {
                pendingWifiAudioConfig = cfg
                wifiAudioProjectionLauncher.launch(mpm.createScreenCaptureIntent())
            } else {
                viewModel.showBanner("MediaProjection unavailable on this device")
            }
        } else {
            viewModel.startWifiAudioMicSender(cfg)
        }
    }
    val wifiAudioMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val cfg = pendingWifiAudioConfig
        pendingWifiAudioConfig = null
        if (granted && cfg != null) {
            launchWifiAudioCapture(cfg)
        } else if (!granted) {
            viewModel.showBanner("Microphone permission required to stream Wi-Fi Audio")
        }
    }
    val requestStartWifiAudioSend: (WifiAudioConfig) -> Unit = { cfg ->
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPerm) {
            launchWifiAudioCapture(cfg)
        } else {
            pendingWifiAudioConfig = cfg
            wifiAudioMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Runtime Bluetooth permissions (Android 12+ zero-location BLUETOOTH_CONNECT & BLUETOOTH_ADVERTISE)
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.enableBluetoothHid()
    }

    val linkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.deviceLink.onTransportPermissionsUpdated()
        val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
        viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onVpnConsentResult(result.resultCode == android.app.Activity.RESULT_OK)
    }
    DisposableEffect(vpnConsentLauncher) {
        viewModel.setVpnConsentRequester { intent ->
            vpnConsentLauncher.launch(intent)
        }
        onDispose {
            viewModel.setVpnConsentRequester(null)
        }
    }

    fun requestEnableBluetoothHid() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            )
        } else {
            viewModel.enableBluetoothHid()
        }
    }

    fun requestBluetoothDiscoverable() {
        runCatching {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
            }
            context.startActivity(intent)
        }
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (appearance.themeMode) {
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    LaunchedEffect(effectiveDark, appearance.themeMode) {
        onSystemBarThemeChanged(effectiveDark, appearance.themeMode == AppThemeMode.AMOLED)
    }

    LaunchedEffect(appearance.keepScreenOn) {
        onKeepScreenOnChanged(appearance.keepScreenOn)
    }

    LaunchedEffect(
        isWebHubRunning,
        webHubActivePort,
        streamTelemetry.isStreaming,
        hidState.connectedHostAddress,
        uiState.streamConfig.mode
    ) {
        viewModel.syncWidgetRuntimeStatus()
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            val lower = msg.lowercase()
            val isErrorOrWarning = lower.contains("blocks") ||
                lower.contains("requires") ||
                lower.contains("grant") ||
                lower.contains("failed") ||
                lower.contains("error") ||
                lower.contains("unable") ||
                lower.contains("cannot") ||
                lower.contains("can't") ||
                lower.contains("could not") ||
                lower.contains("revoked") ||
                lower.contains("denied") ||
                lower.contains("restrict")
            val isIntermediateProgressChime = lower.contains("connecting") ||
                lower.contains("starting") ||
                lower.contains("auto-connecting") ||
                lower.contains("searching") ||
                lower.contains("scanning")
            // Suppress redundant intermediate toast spam while the live ●───●───◉───○ HUD is active
            if (appearance.beautifulLoadingBars && activeOperationProgress != null && isIntermediateProgressChime && !isErrorOrWarning) {
                viewModel.clearBanner()
                return@LaunchedEffect
            }
            val isLong = isErrorOrWarning ||
                lower.contains("opening") ||
                lower.contains("opened")
            // Dismiss any currently showing snackbar immediately so rapid notices never pile up in a queue
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = msg,
                duration = if (isLong) androidx.compose.material3.SnackbarDuration.Long else androidx.compose.material3.SnackbarDuration.Short
            )
            viewModel.clearBanner()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isTv = rememberIsAndroidTv()
    val isWearOs = rememberIsWearOs()
    val appContext = LocalContext.current
    val onboardingPrefs = remember(appContext) {
        appContext.getSharedPreferences("docklink_onboarding_prefs", Context.MODE_PRIVATE)
    }
    var showStartupGuide by remember {
        mutableStateOf(!isWearOs && !onboardingPrefs.getBoolean("completed_v1", false))
    }
    var showWearPreview by remember { mutableStateOf(false) }
    var isControlFullScreen by remember { mutableStateOf(false) }
    var isStreamFullScreen by remember { mutableStateOf(false) }
    var pendingAutoStartStream by remember { mutableStateOf(false) }
    var pendingControlMode by remember { mutableStateOf<String?>(null) }
    var openDockTerminalNonce by remember { mutableStateOf(0) }
    var pendingDockTerminalCommand by remember { mutableStateOf<String?>(null) }
    var dockScrollToTopNonce by remember { mutableStateOf(0) }
    val hideChrome = isControlFullScreen || isStreamFullScreen || currentRoute == ROUTE_SETTINGS

    fun handleTabClick(dest: DockDestination) {
        if (dest == DockDestination.DOCK && currentRoute == DockDestination.DOCK.route) {
            dockScrollToTopNonce += 1
        } else {
            navigateTo(dest.route)
        }
    }
    LaunchedEffect(initialWearSurface, shortcutNonce, isWearOs) {
        if (!isWearOs && !initialWearSurface.isNullOrBlank()) {
            when (initialWearSurface.lowercase()) {
                "touchpad" -> {
                    viewModel.setLastControlInputMode("trackpad")
                    pendingControlMode = "trackpad"
                    navigateTo(DockDestination.CONTROL.route)
                }
                "air_mouse" -> {
                    viewModel.setLastControlInputMode("air_mouse")
                    pendingControlMode = "air_mouse"
                    navigateTo(DockDestination.CONTROL.route)
                }
                "dock" -> {
                    viewModel.selectRemoteMode(RemoteMode.VIRTUAL_DISPLAY)
                    navigateTo(DockDestination.DOCK.route)
                }
                "mirror" -> {
                    viewModel.selectRemoteMode(RemoteMode.MIRROR)
                    navigateTo(DockDestination.STREAM.route)
                }
                "web_hub" -> {
                    navigateTo(DockDestination.WEB_HUB.route)
                }
            }
            onConsumedShortcut()
        }
    }

    DockLinkTheme(
        themeMode = appearance.themeMode,
        accentPreset = appearance.accentPreset,
        useDynamicColor = appearance.useDynamicColor
    ) {
        PendingNearbyConnectionDialog(
            pendingNearbyConnection = pendingNearbyConnection,
            onAccept = viewModel::acceptIncomingNearbyConnection,
            onReject = viewModel::rejectIncomingNearbyConnection
        )

        if (isWearOs) {
            Box(modifier = Modifier.fillMaxSize()) {
                WearRemoteHost(
                    viewModel = viewModel,
                    uiState = uiState,
                    settings = settings,
                    adbState = adbState,
                    streamTelemetry = streamTelemetry,
                    hidState = hidState,
                    deviceLinkState = deviceLinkState,
                    linkTransportState = linkTransportState,
                    homeServerState = homeServerState,
                    savedDevices = savedDevices,
                    powerBudgetState = powerBudgetState,
                    isPreviewMode = false,
                    initialMouseSurface = initialWearSurface,
                    onEnableHid = ::requestEnableBluetoothHid,
                    onMakeDiscoverable = ::requestBluetoothDiscoverable
                )
            }
            return@DockLinkTheme
        }

        val ambientDestination = if (!hideChrome) {
            DockDestination.entries.firstOrNull { it.route == currentRoute }
        } else {
            null
        }
        val dockColorScheme = MaterialTheme.colorScheme
        val (ambientTop, ambientMid, ambientLeft, ambientRight) = when (ambientDestination) {
            DockDestination.DOCK -> listOf(
                dockColorScheme.primaryContainer.copy(alpha = 0.58f),
                dockColorScheme.secondaryContainer.copy(alpha = 0.24f),
                dockColorScheme.primary.copy(alpha = 0.14f),
                dockColorScheme.tertiary.copy(alpha = 0.10f)
            )
            DockDestination.STREAM -> listOf(
                dockColorScheme.primaryContainer.copy(alpha = 0.44f),
                dockColorScheme.tertiaryContainer.copy(alpha = 0.18f),
                dockColorScheme.primary.copy(alpha = 0.12f),
                dockColorScheme.secondary.copy(alpha = 0.08f)
            )
            DockDestination.CONTROL -> listOf(
                dockColorScheme.secondaryContainer.copy(alpha = 0.46f),
                dockColorScheme.primaryContainer.copy(alpha = 0.20f),
                dockColorScheme.secondary.copy(alpha = 0.12f),
                dockColorScheme.primary.copy(alpha = 0.08f)
            )
            DockDestination.LINK -> listOf(
                dockColorScheme.primaryContainer.copy(alpha = 0.44f),
                dockColorScheme.secondaryContainer.copy(alpha = 0.22f),
                dockColorScheme.secondary.copy(alpha = 0.11f),
                dockColorScheme.primary.copy(alpha = 0.10f)
            )
            DockDestination.WEB_HUB -> listOf(
                dockColorScheme.tertiaryContainer.copy(alpha = 0.44f),
                dockColorScheme.primaryContainer.copy(alpha = 0.18f),
                dockColorScheme.tertiary.copy(alpha = 0.12f),
                dockColorScheme.primary.copy(alpha = 0.08f)
            )
            null -> listOf(
                Color.Transparent,
                Color.Transparent,
                Color.Transparent,
                Color.Transparent
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (ambientDestination != null) {
                        Modifier
                            .background(dockColorScheme.background)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to ambientTop,
                                        0.26f to ambientMid,
                                        0.64f to dockColorScheme.surfaceContainerLowest.copy(alpha = 0.30f),
                                        1.0f to dockColorScheme.background
                                    )
                                )
                            )
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ambientLeft,
                                        Color.Transparent,
                                        ambientRight
                                    )
                                )
                            )
                    } else {
                        Modifier
                    }
                )
        ) {
            val isPhoneLandscape = !isTv && maxWidth > maxHeight && maxHeight < 520.dp
            val useNavRail = isTv || maxWidth >= 600.dp || isPhoneLandscape
            val showRailLabels = !(isPhoneLandscape && maxHeight < 420.dp)

            CompositionLocalProvider(
                LocalIsAndroidTv provides isTv,
                com.example.ui.components.common.LocalBeautifulProgressBars provides appearance.beautifulLoadingBars
            ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = if (ambientDestination != null) Color.Transparent else MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isControlFullScreen || isStreamFullScreen) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                snackbarHost = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = activeOperationProgress != null && appearance.beautifulLoadingBars,
                            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 },
                            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 3 }
                        ) {
                            activeOperationProgress?.let { op ->
                                com.example.ui.components.common.DockFloatingOperationProgressCard(
                                    operation = op
                                )
                            }
                        }
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            val message = data.visuals.message
                            val isWarningOrError = remember(message) {
                                val lower = message.lowercase()
                                lower.contains("blocks") ||
                                    lower.contains("requires") ||
                                    lower.contains("grant") ||
                                    lower.contains("failed") ||
                                    lower.contains("error") ||
                                    lower.contains("unable") ||
                                    lower.contains("cannot") ||
                                    lower.contains("can't") ||
                                    lower.contains("could not") ||
                                    lower.contains("revoked") ||
                                    lower.contains("denied") ||
                                    lower.contains("restrict")
                            }
                            com.example.ui.components.common.DockSwipeableSnackbarCard(
                                message = message,
                                isWarningOrError = isWarningOrError,
                                isLongDuration = data.visuals.duration == androidx.compose.material3.SnackbarDuration.Long,
                                onDismiss = { data.dismiss() }
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavRail && !hideChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            DockDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                    val label = dest.labelText()
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { handleTabClick(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = null
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail && !hideChrome) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            ) {
                                DockDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val label = dest.labelText()
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { handleTabClick(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = if (showRailLabels) null else label
                                            )
                                        },
                                        label = if (showRailLabels) {
                                            {
                                                Text(
                                                    text = label,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        ),
                                        modifier = Modifier.testTag("nav_rail_${dest.route}")
                                    )
                                }
                            }
                        }
                    }

                    PendingTelemetryPermissionDialog(
                        prompt = uiState.pendingTelemetryPermissionPrompt,
                        onResolve = viewModel::resolveTelemetryPermissionPrompt
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(
                                horizontal = if (isTv) 24.dp else 0.dp,
                                vertical = if (isTv) 12.dp else 0.dp
                            )
                    ) {
                        val adaptiveGuideHeight = (maxHeight * 0.34f).coerceIn(130.dp, 260.dp)
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = showStartupGuide && !hideChrome,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                StartupGuideDeckBanner(
                                    heroBannerStyle = settings.deckHeroBannerStyle,
                                    customHeroBannerPath = settings.heroBannerPathForDeck(2),
                                    initialSelectedDevices = settings.startupGuideDevices,
                                    initialSelectedServices = settings.startupGuideServices,
                                    onApplySetup = viewModel::applyStartupGuideAutomation,
                                    maxExpandedContentHeight = adaptiveGuideHeight,
                                    onDismiss = {
                                        onboardingPrefs.edit().putBoolean("completed_v1", true).apply()
                                        showStartupGuide = false
                                    },
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                DockLinkNavHost(
                                navController = navController,
                                viewModel = viewModel,
                                physicalPads = physicalPads,
                                uiState = uiState,
                                settings = settings,
                                savedDevices = savedDevices,
                                shortcuts = shortcuts,
                                sessionLogs = sessionLogs,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                adbLastError = adbLastError,
                                streamTelemetry = streamTelemetry,
                                isMdnsScanning = isMdnsScanning,
                                discoveredServices = discoveredServices,
                                isWebHubRunning = isWebHubRunning,
                                webHubActivePort = webHubActivePort,
                                webHubClientCount = webHubClientCount,
                                webHubLastError = webHubLastError,
                                hidState = hidState,
                                homeServerState = homeServerState,
                                deviceLinkState = deviceLinkState,
                                linkTransportState = linkTransportState,
                                embeddedTailnetState = embeddedTailnetState,
                                embeddedWireGuardState = embeddedWireGuardState,
                                powerBudgetState = powerBudgetState,
                                isTv = isTv,
                                pendingControlMode = pendingControlMode,
                                onConsumePendingControlMode = { pendingControlMode = null },
                                onSetPendingControlMode = { pendingControlMode = it },
                                pendingAutoStartStream = pendingAutoStartStream,
                                onConsumePendingAutoStartStream = { pendingAutoStartStream = false },
                                onSetPendingAutoStartStream = { pendingAutoStartStream = it },
                                openDockTerminalNonce = openDockTerminalNonce,
                                pendingDockTerminalCommand = pendingDockTerminalCommand,
                                onConsumePendingDockTerminalCommand = { pendingDockTerminalCommand = null },
                                onOpenTerminalInDock = { cmd ->
                                    pendingDockTerminalCommand = cmd
                                    openDockTerminalNonce += 1
                                },
                                dockScrollToTopNonce = dockScrollToTopNonce,
                                onConsumeDockScrollToTop = { dockScrollToTopNonce = 0 },
                                isControlFullScreen = isControlFullScreen,
                                onControlFullScreenChanged = { isControlFullScreen = it },
                                isStreamFullScreen = isStreamFullScreen,
                                onStreamFullScreenChanged = { isStreamFullScreen = it },
                                onFullScreenLandscapeChanged = onFullScreenLandscapeChanged,
                                onVolumeMouseHandlerChanged = onVolumeMouseHandlerChanged,
                                onEnterPipMode = onEnterPipMode,
                                onClientBrightnessOverride = onClientBrightnessOverride,
                                apkPickerLauncher = apkPickerLauncher,
                                shizukuApkPickerLauncher = shizukuApkPickerLauncher,
                                notifPermissionLauncher = notifPermissionLauncher,
                                linkPermissionLauncher = linkPermissionLauncher,
                                moonlightHostProjectionLauncher = moonlightHostProjectionLauncher,
                                onRequestStartWifiAudioSend = requestStartWifiAudioSend,
                                onRequestEnableBluetoothHid = ::requestEnableBluetoothHid,
                                onRequestBluetoothDiscoverable = ::requestBluetoothDiscoverable,
                                onNavigateTo = ::navigateTo,
                                onOpenWearPreview = { showWearPreview = true },
                                onOpenStartupGuide = { showStartupGuide = true }
                            )
                        }
                    }
                    }
                }
            }

            if (showWearPreview) {
                WearRemoteHost(
                    viewModel = viewModel,
                    uiState = uiState,
                    settings = settings,
                    adbState = adbState,
                    streamTelemetry = streamTelemetry,
                    hidState = hidState,
                    deviceLinkState = deviceLinkState,
                    linkTransportState = linkTransportState,
                    homeServerState = homeServerState,
                    savedDevices = savedDevices,
                    powerBudgetState = powerBudgetState,
                    isPreviewMode = true,
                    onEnableHid = ::requestEnableBluetoothHid,
                    onMakeDiscoverable = ::requestBluetoothDiscoverable,
                    onExitPreview = { showWearPreview = false }
                )
            }

            BuiltInBrowserOverlayHost(
                session = builtInBrowserSession,
                settings = settings,
                isWebHubRunning = isWebHubRunning,
                webHubActivePort = webHubActivePort,
                lanIp = uiState.networkSnapshot.lanIp,
                systemTailscaleActive = uiState.networkSnapshot.isTailscaleActive,
                systemWireGuardActive = uiState.networkSnapshot.isWireGuardVpnActive,
                embeddedTailnetState = embeddedTailnetState,
                embeddedWireGuardState = embeddedWireGuardState,
                adbDeviceConnected = adbState == com.example.core.model.AdbConnectionState.CONNECTED,
                adbDeviceLabel = connectedEndpoint,
                onCastToLocalStage = { url, title, mime, referer ->
                    viewModel.closeBuiltInBrowser()
                    viewModel.castReceiverDelegate.castManualUrl(
                        url = url,
                        title = title,
                        mimeType = mime,
                        referer = referer,
                        openStage = true
                    )
                },
                onCastToAdbDevice = viewModel::castUrlToLinkedAdbDevice,
                onNotify = viewModel::showBanner,
                onSetToolbarAtTop = viewModel::setBrowserToolbarAtTop,
                onSaveCustomBookmarksRaw = viewModel::setBrowserCustomBookmarksRaw,
                resolveHomeServerHost = viewModel::resolveHomeServerHost,
                onClose = viewModel::closeBuiltInBrowser
            )

            if (showCastStageOverlay) {
                com.example.ui.components.CastReceiverStageDialog(
                    state = castReceiverState,
                    onStartReceiver = { viewModel.castReceiverDelegate.start() },
                    onTogglePlayPause = viewModel.castReceiverDelegate::togglePlayPause,
                    onSeekTo = viewModel.castReceiverDelegate::seekTo,
                    onUpdatePlaybackTelemetry = viewModel.castReceiverDelegate::updatePlaybackTelemetry,
                    onSetVolume = viewModel.castReceiverDelegate::setVolume,
                    onStopMedia = viewModel.castReceiverDelegate::stopActiveMedia,
                    onClose = viewModel.castReceiverDelegate::closeStage
                )
            }
            }
        }
    }
}

