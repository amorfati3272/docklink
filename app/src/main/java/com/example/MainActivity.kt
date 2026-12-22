package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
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
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.outlined.Dashboard
import com.example.ui.icons.outlined.Hub
import com.example.ui.icons.outlined.Link
import com.example.ui.icons.outlined.LiveTv
import com.example.ui.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.RemoteMode
import com.example.core.modules.DynamicModuleIds
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.terminal.DockTerminalContext
import com.example.data.AppThemeMode
import com.example.ui.DockViewModel
import com.example.ui.components.BrowserBookmark
import com.example.ui.components.BuiltInWebBrowserOverlay
import com.example.ui.components.DockMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.example.ui.components.StartupGuideDeckBanner
import com.example.ui.components.rememberIsAndroidTv
import com.example.ui.components.rememberIsWearOs
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DockScreen
import com.example.ui.screens.HubScreen
import com.example.ui.components.REMOTE_DESKTOP_SOLUTIONS
import com.example.ui.components.isRemoteDesktopModeEnabled
import com.example.ui.screens.LinkScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamScreen
import com.example.ui.theme.DockLinkTheme
import com.example.ui.theme.LightBg
import com.example.ui.theme.ObsidianBg
import com.example.ui.wear.WearRemoteScreen

private const val ROUTE_SETTINGS = "settings"

private enum class DockDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DOCK("dock", R.string.nav_dock, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    LINK("link", R.string.nav_link, Icons.Filled.Link, Icons.Outlined.Link),
    CONTROL("control", R.string.nav_control, Icons.Filled.TouchApp, Icons.Outlined.TouchApp),
    STREAM("stream", R.string.nav_stream, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    WEB_HUB("web_hub", R.string.nav_web_hub, Icons.Filled.Hub, Icons.Outlined.Hub)
}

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
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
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
                onSystemBarThemeChanged = { darkTheme, amoled ->
                    val barColor = when {
                        amoled -> Color.Black.toArgb()
                        darkTheme -> ObsidianBg.toArgb()
                        else -> LightBg.toArgb()
                    }
                    val style = if (darkTheme) {
                        SystemBarStyle.dark(barColor)
                    } else {
                        SystemBarStyle.light(barColor, barColor)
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
    val dockApp = androidx.compose.ui.platform.LocalContext.current.applicationContext as? DockLinkApplication
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DockDestination.DOCK.route

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val displayRecoveryState by viewModel.displayRecoveryState.collectAsStateWithLifecycle()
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
    val dsuServerStatus by viewModel.dsuServerStatus.collectAsStateWithLifecycle()
    val homeServerState by viewModel.homeServerState.collectAsStateWithLifecycle()
    val deviceLinkState by viewModel.deviceLinkState.collectAsStateWithLifecycle()
    val linkTransportState by viewModel.linkTransportState.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val activeAdbProfileId by viewModel.activeAdbProfileId.collectAsStateWithLifecycle()
    val activeHidProfileId by viewModel.activeHidProfileId.collectAsStateWithLifecycle()
    val activeLinkProfileId by viewModel.activeLinkProfileId.collectAsStateWithLifecycle()
    val featureModulesState by viewModel.featureModulesState.collectAsStateWithLifecycle()
    val embeddedTailnetState by viewModel.embeddedTailnetState.collectAsStateWithLifecycle()
    val embeddedWireGuardState by viewModel.embeddedWireGuardState.collectAsStateWithLifecycle()
    val moonlightSessionState by viewModel.moonlightSessionState.collectAsStateWithLifecycle()
    val hostVolumeState by viewModel.hostVolumeState.collectAsStateWithLifecycle()
    val vncSessionState by viewModel.vncSessionState.collectAsStateWithLifecycle()
    val vncFramebuffer by viewModel.vncFramebuffer.collectAsStateWithLifecycle()
    val freeRdpSessionState by viewModel.freeRdpSessionState.collectAsStateWithLifecycle()
    val syncthingState by viewModel.syncthingState.collectAsStateWithLifecycle()
    val remoteToolsState by viewModel.remoteToolsState.collectAsStateWithLifecycle()
    val automationRunState by viewModel.automationRunState.collectAsStateWithLifecycle()
    val extraRemoteState by viewModel.extraRemoteState.collectAsStateWithLifecycle()
    val steamLinkState by viewModel.steamLinkState.collectAsStateWithLifecycle()
    val discoveredRemoteHosts by viewModel.discoveredRemoteHosts.collectAsStateWithLifecycle()
    val scanningRemoteServices by viewModel.scanningRemoteServices.collectAsStateWithLifecycle()
    val embeddedStreamWebSession by viewModel.embeddedStreamWebSession.collectAsStateWithLifecycle()
    val builtInBrowserSession by viewModel.builtInBrowserSession.collectAsStateWithLifecycle()
    val powerBudgetState by viewModel.powerBudgetState.collectAsStateWithLifecycle()

    val effectiveStreamTelemetry = remember(
        uiState.streamConfig.mode,
        streamTelemetry,
        moonlightSessionState,
        vncSessionState,
        freeRdpSessionState,
        extraRemoteState,
        steamLinkState,
        embeddedStreamWebSession,
        settings.sunshineHost,
        settings.moonlightVPlusConfig,
        settings.vncConfig,
        settings.freeRdpConfig,
        settings.extraRemoteConfig,
        settings.wireguardConfig.peerIp,
        settings.selfHostedAltIps.wireguardIp
    ) {
        when (uiState.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> streamTelemetry.copy(
                isStreaming = moonlightSessionState.isStreaming,
                activeMode = RemoteMode.MOONLIGHT,
                transportLabel = if (moonlightSessionState.isBackgroundPlayActive) {
                    "Moonlight • BG"
                } else {
                    moonlightSessionState.hostInfo?.host?.takeIf { it.isNotBlank() }?.let { "Moonlight • $it" }
                        ?: "Moonlight"
                },
                fps = moonlightSessionState.fps,
                decodeLatencyMs = moonlightSessionState.decodeMs,
                bitrateMbps = moonlightSessionState.effectiveBitrateMbps,
                statusDetail = moonlightSessionState.statusMessage.ifBlank { "Ready to stream from Sunshine / Apollo" }
            )
            RemoteMode.RDP -> {
                val activeHost = settings.freeRdpConfig.resolveEndpoint(
                    fallbackLan = settings.sunshineHost,
                    fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                    fallbackWg = settings.wireguardConfig.peerIp
                ).trim()
                val rdpErr = freeRdpSessionState.error
                streamTelemetry.copy(
                    isStreaming = freeRdpSessionState.isConnected,
                    activeMode = RemoteMode.RDP,
                    transportLabel = if (freeRdpSessionState.isConnected) "Windows RD • FreeRDP" else "Windows RD",
                    decodeLatencyMs = freeRdpSessionState.latencyMs?.toFloat() ?: streamTelemetry.decodeLatencyMs,
                    statusDetail = when {
                        !rdpErr.isNullOrBlank() -> rdpErr
                        freeRdpSessionState.isConnected -> freeRdpSessionState.statusDetail
                        activeHost.isNotBlank() -> "Ready for FreeRDP / Windows App ($activeHost)"
                        else -> "Set a LAN, Tailnet, or WireGuard host below"
                    }
                )
            }
            RemoteMode.VNC -> {
                val activeHost = settings.vncConfig.resolveEndpoint(
                    fallbackLan = settings.sunshineHost,
                    fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                    fallbackWg = settings.wireguardConfig.peerIp
                ).trim()
                val vncErr = vncSessionState.error
                streamTelemetry.copy(
                    isStreaming = vncSessionState.isConnected,
                    activeMode = RemoteMode.VNC,
                    transportLabel = if (vncSessionState.isConnected) "VNC • ${vncSessionState.rfbVersion}" else "VNC",
                    fps = vncSessionState.measuredFps,
                    videoWidth = vncSessionState.framebufferWidth,
                    videoHeight = vncSessionState.framebufferHeight,
                    decodeLatencyMs = vncSessionState.latencyMs?.toFloat() ?: streamTelemetry.decodeLatencyMs,
                    statusDetail = when {
                        !vncErr.isNullOrBlank() -> vncErr
                        vncSessionState.isConnected -> vncSessionState.statusDetail
                        activeHost.isNotBlank() -> "Ready for RFB / VNC App ($activeHost:${settings.vncConfig.port})"
                        else -> "Set a LAN, Tailnet, or WireGuard host below"
                    }
                )
            }
            RemoteMode.CHROME_REMOTE -> {
                val chromeDisabled = RemoteMode.CHROME_REMOTE.id in settings.extraRemoteConfig.disabledProtocols
                streamTelemetry.copy(
                    isStreaming = false,
                    activeMode = RemoteMode.CHROME_REMOTE,
                    transportLabel = if (chromeDisabled) "Chrome RD · Off" else "Chrome RD",
                    statusDetail = if (chromeDisabled) {
                        "Chrome Remote Desktop is disabled"
                    } else {
                        "Launch Chrome Remote Desktop app or open in browser"
                    }
                )
            }
            RemoteMode.STEAM_REMOTE -> {
                val isDisabled = settings.extraRemoteConfig.isProtocolDisabled(ExtraRemoteProtocol.STEAM_REMOTE)
                val live = !isDisabled && (steamLinkState.isStreaming || steamLinkState.isConnected)
                val wgIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }
                val endpoint = settings.extraRemoteConfig.buildEndpointSummary(
                    protocolOverride = ExtraRemoteProtocol.STEAM_REMOTE,
                    fallbackLan = settings.sunshineHost,
                    fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                    fallbackWg = wgIp
                )
                streamTelemetry.copy(
                    isStreaming = live,
                    activeMode = RemoteMode.STEAM_REMOTE,
                    transportLabel = when {
                        isDisabled -> "Steam Link · Off"
                        live -> "Steam Link • ${steamLinkState.activeHostName.ifBlank { steamLinkState.activeHost }}"
                        steamLinkState.activePairPin != null -> "Steam Link • PIN ${steamLinkState.activePairPin}"
                        else -> "Steam Link"
                    },
                    fps = if (live) steamLinkState.fps else streamTelemetry.fps,
                    decodeLatencyMs = if (live) steamLinkState.rttMs.toFloat() else streamTelemetry.decodeLatencyMs,
                    bitrateMbps = if (live) steamLinkState.estimatedBitrateMbps else streamTelemetry.bitrateMbps,
                    statusDetail = when {
                        isDisabled -> "Steam Link is disabled"
                        !steamLinkState.error.isNullOrBlank() -> steamLinkState.error.orEmpty()
                        live -> steamLinkState.statusMessage.ifBlank { endpoint }
                        steamLinkState.statusMessage.isNotBlank() -> steamLinkState.statusMessage
                        else -> endpoint
                    }
                )
            }
            else -> {
                val extraProto = uiState.streamConfig.mode.toExtraRemoteProtocolOrNull()
                if (extraProto != null) {
                    val isDisabled = settings.extraRemoteConfig.isProtocolDisabled(extraProto)
                    val webLive = !isDisabled && embeddedStreamWebSession?.mode == uiState.streamConfig.mode
                    val kvmLive = !isDisabled && extraProto == ExtraRemoteProtocol.DESKFLOW && extraRemoteState.isKvmConnected
                    val wgIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }
                    val endpoint = settings.extraRemoteConfig.buildEndpointSummary(
                        protocolOverride = extraProto,
                        fallbackLan = settings.sunshineHost,
                        fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                        fallbackWg = wgIp
                    )
                    val matchesState = extraRemoteState.activeProtocol == extraProto
                    val measuredLatency = extraRemoteState.latencyMs
                    streamTelemetry.copy(
                        isStreaming = webLive || kvmLive,
                        activeMode = uiState.streamConfig.mode,
                        transportLabel = when {
                            isDisabled -> "${extraProto.label} · Off"
                            webLive -> "${extraProto.label} • Web"
                            kvmLive -> "Deskflow • KVM"
                            else -> extraProto.label
                        },
                        decodeLatencyMs = if (matchesState && measuredLatency != null) {
                            measuredLatency.toFloat()
                        } else {
                            streamTelemetry.decodeLatencyMs
                        },
                        statusDetail = when {
                            isDisabled -> "${extraProto.label} is disabled"
                            webLive -> "Inline WebView streaming ($endpoint)"
                            kvmLive -> extraRemoteState.statusDetail
                            matchesState && !extraRemoteState.error.isNullOrBlank() -> extraRemoteState.error.orEmpty()
                            matchesState && extraRemoteState.statusDetail.isNotBlank() && extraRemoteState.statusDetail != "Ready" ->
                                extraRemoteState.statusDetail
                            else -> endpoint
                        }
                    )
                } else {
                    streamTelemetry
                }
            }
        }
    }

    val activeProfileIds = remember(activeAdbProfileId, activeHidProfileId, activeLinkProfileId) {
        setOfNotNull(activeAdbProfileId, activeHidProfileId, activeLinkProfileId)
    }

    val activeDeviceKey = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" }
    val matchedActiveAdbProfile = remember(activeDeviceKey, activeAdbProfileId, settings.savedDeviceProfiles) {
        if (!activeAdbProfileId.isNullOrBlank()) {
            settings.savedDeviceProfiles.firstOrNull { it.profileId == activeAdbProfileId }
        } else if (activeDeviceKey != null) {
            val host = activeDeviceKey.substringBefore(":")
            val port = activeDeviceKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            DeviceProfileMatcher.findForAdb(settings.savedDeviceProfiles, host = host, port = port)
        } else {
            null
        }
    }
    val activeDeviceName = remember(activeDeviceKey, matchedActiveAdbProfile, savedDevices, uiState.selectedDevice) {
        if (activeDeviceKey != null) {
            val host = activeDeviceKey.substringBefore(":")
            val port = activeDeviceKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            matchedActiveAdbProfile?.displayName
                ?: savedDevices.firstOrNull { it.host == host && it.adbPort == port }?.name
                ?: uiState.selectedDevice?.name
                ?: host
        } else {
            null
        }
    }
    val hasSavedDeviceProfile = (activeDeviceKey != null && activeDeviceKey in settings.deviceStreamProfiles) ||
        (matchedActiveAdbProfile?.streamProfile != null) ||
        (matchedActiveAdbProfile?.hiddenModeIds?.isNotEmpty() == true)
    val enabledRemoteDesktopModes = remember(featureModulesState, settings.extraRemoteConfig.disabledProtocols) {
        REMOTE_DESKTOP_SOLUTIONS.filter {
            isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig)
        }
    }
    val disabledRemoteModeIds = remember(featureModulesState, settings.extraRemoteConfig.disabledProtocols) {
        REMOTE_DESKTOP_SOLUTIONS
            .filterNot { isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig) }
            .map { it.id }
            .toSet()
    }
    val effectiveHiddenModeIds = remember(settings.globallyHiddenModeIds, matchedActiveAdbProfile, disabledRemoteModeIds) {
        settings.globallyHiddenModeIds + (matchedActiveAdbProfile?.hiddenModeIds ?: emptySet()) + disabledRemoteModeIds
    }
    val pinnedPackagesForActiveDevice = remember(settings.pinnedRemoteApps, activeDeviceKey) {
        if (activeDeviceKey == null) emptySet()
        else settings.pinnedRemoteApps
            .filter { "${it.deviceHost}:${it.adbPort}" == activeDeviceKey }
            .map { it.packageName }
            .toSet()
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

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

    // Standard Android MediaProjection consent launcher for the embedded Moonlight Host server
    val moonlightHostState by viewModel.moonlightHostState.collectAsStateWithLifecycle()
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

    fun requestEnableBluetoothHid() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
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
            snackbarHostState.showSnackbar(msg)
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
    val hideChrome = isControlFullScreen || isStreamFullScreen || currentRoute == ROUTE_SETTINGS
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
                    viewModel.selectRemoteMode(com.example.core.model.RemoteMode.VIRTUAL_DISPLAY)
                    navigateTo(DockDestination.DOCK.route)
                }
                "mirror" -> {
                    viewModel.selectRemoteMode(com.example.core.model.RemoteMode.MIRROR)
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
    pendingNearbyConnection?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::rejectIncomingNearbyConnection,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.link_incoming_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.link_incoming_body,
                        pending.endpointName,
                        pending.authDigits
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::acceptIncomingNearbyConnection,
                    modifier = Modifier.testTag("nearby_accept_button")
                ) {
                    Text(stringResource(R.string.link_incoming_accept))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::rejectIncomingNearbyConnection,
                    modifier = Modifier.testTag("nearby_reject_button")
                ) {
                    Text(stringResource(R.string.link_incoming_reject))
                }
            }
        )
    }

    if (isWearOs) {
        WearRemoteScreen(
            uiState = uiState,
            settings = settings,
            adbState = adbState,
            streamTelemetry = streamTelemetry,
            hidState = hidState,
            isPreviewMode = false,
            onEnableHid = ::requestEnableBluetoothHid,
            onMakeDiscoverable = ::requestBluetoothDiscoverable,
            onConnectHidHost = viewModel::connectBluetoothHost,
            onDisconnectHid = viewModel::disconnectBluetoothHost,
            onHidMouseMove = viewModel::sendHidMouseMove,
            onSetHidMouseButton = viewModel::setHidMouseButton,
            onHidMouseClick = viewModel::sendHidMouseClick,
            onHidConsumerKey = viewModel::sendHidConsumerKey,
            onHidKeyTap = viewModel::sendHidKeyTap,
            initialMouseSurface = initialWearSurface,
            onSelectLocalMode = viewModel::selectRemoteMode,
            onStartLocalStream = viewModel::startStreamSession,
            onStopLocalStream = viewModel::stopStreamSession,
            onSendLocalKey = viewModel::sendRemoteKey,
            onSendLocalTap = { x, y ->
                viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_DOWN, x, y)
                viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_UP, x, y)
            },
            onLaunchLocalShortcut = viewModel::launchShortcutBySlug,
            onSaveWatchHubEndpoint = viewModel::saveWatchHubEndpoint,
            onApplyWatchSync = viewModel::applyWatchSync,
            deviceLinkState = deviceLinkState,
            linkTransportState = linkTransportState,
            onAutoConnectLink = {
                val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                viewModel.deviceLink.triggerAutoConnectIfIdle(savedDevices, tsPeers)
            },
            onConnectLinkPeer = viewModel.deviceLink::connectPeer,
            onRefreshAllLink = viewModel.deviceLink::refreshAll,
            onSetLinkVolume = viewModel.deviceLink::setVolume,
            onSetLinkRingerMode = viewModel.deviceLink::setRingerMode,
            onSetLinkDndMode = viewModel.deviceLink::setDndMode,
            onLinkMediaAction = viewModel.deviceLink::sendMediaAction,
            onToggleLinkFindDevice = viewModel.deviceLink::toggleFindDeviceRinging,
            onSetLinkBrightness = viewModel.deviceLink::setBrightness,
            onSetLinkAutoBrightness = viewModel.deviceLink::setAutoBrightness,
            onSetLinkDarkMode = viewModel.deviceLink::setDarkMode,
            onSetLinkNightLight = viewModel.deviceLink::setNightLight,
            onSetLinkAutoRotation = viewModel.deviceLink::setAutoRotation,
            onSetLinkExtraDim = { enabled -> viewModel.deviceLink.setExtraDim(enabled, null) },
            onSetLinkKeepScreenAwake = viewModel.deviceLink::setKeepScreenAwake,
            onSetLinkScreenAwake = viewModel.deviceLink::setScreenAwake,
            onSetLinkAod = viewModel.deviceLink::setAlwaysOnDisplay,
            onSetLinkBatterySaver = viewModel.deviceLink::setBatterySaver,
            onSetAutoConnectLink = viewModel.deviceLink::setAutoConnectEnabled,
            onToggleLinkHostServer = viewModel.deviceLink::setHostServerEnabled,
            onSelectLinkTransport = { type ->
                val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                viewModel.deviceLink.selectTransport(type)
                viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
            },
            onScanLinkPeers = {
                val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
            },
            onStopScanLinkPeers = viewModel.deviceLink::stopScan,
            onDisconnectLinkPeer = viewModel.deviceLink::disconnectDirectPeer,
            onSetWearShowClockHeader = viewModel::setWearShowClockHeader,
            onSetAutoReconnectHid = viewModel::setAutoReconnectHidOnResume,
            onSetKeepScreenOn = viewModel::setKeepScreenOn,
            onSetThemeMode = viewModel::setThemeMode,
            onRefreshWatchQuickStatus = viewModel.deviceLink::refreshWatchQuickStatus,
            onToggleQuickSetting = viewModel.deviceLink::toggleQuickSetting,
            onSetWatchQuickCardCount = viewModel::setWatchQuickCardCount,
            onSetWatchQuickShortcutSlot = viewModel::setWatchQuickShortcutSlot,
            onResetWatchQuickShortcuts = viewModel::resetWatchQuickShortcuts,
            powerBudgetState = powerBudgetState,
            onSetBatteryPowerMode = viewModel::setBatteryPowerMode
        )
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
        val useNavRail = isTv || maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (ambientDestination != null) Color.Transparent else MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isControlFullScreen || isStreamFullScreen) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !hideChrome) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        DockDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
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
                        DockDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                uiState.pendingTelemetryPermissionPrompt?.let { prompt ->
                    AlertDialog(
                        onDismissRequest = { viewModel.resolveTelemetryPermissionPrompt(false) },
                        title = { Text("Share Telemetry with ${prompt.displayName}?") },
                        text = {
                            Text(
                                "Allow DockLink to collect and share small status telemetry " +
                                    "(battery, Wi-Fi, temperature, and RAM) for ${prompt.displayName}. " +
                                    "You can change this anytime in Saved Devices."
                            )
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { viewModel.resolveTelemetryPermissionPrompt(false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("telemetry_prompt_deny")
                            ) {
                                Text("Don't allow")
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.resolveTelemetryPermissionPrompt(true) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("telemetry_prompt_allow")
                            ) {
                                Text("Allow")
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isTv) 24.dp else 0.dp,
                            vertical = if (isTv) 12.dp else 0.dp
                        )
                ) {
                    AnimatedVisibility(
                        visible = showStartupGuide && !hideChrome,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        StartupGuideDeckBanner(
                            heroBannerStyle = settings.deckHeroBannerStyle,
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
                    NavHost(
                        navController = navController,
                        startDestination = DockDestination.DOCK.route,
                        enterTransition = { DockMotion.navEnter },
                        exitTransition = { DockMotion.navExit },
                        popEnterTransition = { DockMotion.navPopEnter },
                        popExitTransition = { DockMotion.navPopExit }
                    ) {
                        composable(DockDestination.DOCK.route) {
                            DockScreen(
                                uiState = uiState,
                                savedDevices = savedDevices,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                adbLastError = adbLastError,
                                streamTelemetry = streamTelemetry,
                                isMdnsScanning = isMdnsScanning,
                                discoveredServices = discoveredServices,
                                isTv = isTv,
                                dirtyDisplaySession = settings.dirtyDisplaySession,
                                pinnedRemoteApps = settings.pinnedRemoteApps,
                                savedProfileKeys = settings.deviceStreamProfiles.keys,
                                savedDeviceProfiles = settings.savedDeviceProfiles,
                                activeProfileIds = activeProfileIds,
                                activeControlInputMode = settings.lastControlInputMode,
                                customDockModes = settings.customDockModes.filterNot { it.id in effectiveHiddenModeIds },
                                onApplyCustomDockMode = viewModel::applyCustomDockMode,
                                onSaveCustomDockMode = viewModel::saveCustomDockMode,
                                onDeleteCustomDockMode = viewModel::deleteCustomDockMode,
                                onApplyDeviceProfile = viewModel::applySavedDeviceProfileNow,
                                onConnectDeviceProfile = viewModel::connectSavedDeviceProfile,
                                onSaveCurrentToProfile = viewModel::saveCurrentSettingsToDeviceProfile,
                                onRenameDeviceProfile = viewModel::renameDeviceProfile,
                                onSetDeviceProfileRole = viewModel::setDeviceProfileRole,
                                onResetSavedDeviceProfile = viewModel::clearSavedDeviceProfileSettings,
                                onDeleteSavedDeviceProfile = viewModel::deleteSavedDeviceProfile,
                                onMergeDeviceProfiles = viewModel::mergeSavedDeviceProfiles,
                                onSelectControlInputMode = viewModel::setLastControlInputMode,
                                onSelectMode = viewModel::selectRemoteMode,
                                onOpenStream = { navigateTo(DockDestination.STREAM.route) },
                                onOpenAndStartStream = {
                                    pendingAutoStartStream = true
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onOpenControlMode = { mode ->
                                    viewModel.setLastControlInputMode(mode)
                                    pendingControlMode = mode
                                    navigateTo(DockDestination.CONTROL.route)
                                },
                                onToggleMdnsScan = viewModel::toggleMdnsDiscovery,
                                onAddDevice = viewModel::addOrUpdateDevice,
                                onPairDevice = viewModel::pairWirelessDevice,
                                onClearPairingFeedback = viewModel::clearPairingFeedback,
                                onImportDiscovered = viewModel::importDiscoveredService,
                                onRenameDevice = viewModel::renameDevice,
                                onConnectDevice = viewModel::connectAdb,
                                onDisconnectAdb = viewModel::disconnectAdb,
                                onDeleteDevice = viewModel::deleteDevice,
                                onResetDeviceProfile = viewModel::resetDeviceStreamProfile,
                                onLaunchPinnedApp = viewModel::launchPinnedRemoteApp,
                                onStreamPinnedApp = { app ->
                                    viewModel.streamPinnedRemoteApp(app)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onRenamePinnedApp = viewModel::renamePinnedRemoteApp,
                                onUnpinRemoteApp = viewModel::unpinRemoteApp,
                                onResetTargetDisplay = viewModel::resetTargetDisplay,
                                displayRecoveryState = displayRecoveryState,
                                autoRestoreOnReconnect = settings.autoRestoreOnReconnect,
                                restoreOnIntentionalDisconnect = settings.restoreOnIntentionalDisconnect,
                                restoreOriginalPowerState = settings.restoreOriginalPowerState,
                                onSetAutoRestoreOnReconnect = viewModel::setAutoRestoreOnReconnect,
                                onSetRestoreOnIntentionalDisconnect = viewModel::setRestoreOnIntentionalDisconnect,
                                onSetRestoreOriginalPowerState = viewModel::setRestoreOriginalPowerState,
                                onForceRestoreTargetDisplay = viewModel::forceRestoreTargetDisplay,
                                onResetToDeviceDefaults = viewModel::resetTargetDisplayToDefaults,
                                onRefreshRecoveryStatus = viewModel::refreshDisplayRecoveryStatus,
                                onClearSnapshotForKey = viewModel::clearSavedDisplaySnapshotForKey,
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                hiddenModeIds = effectiveHiddenModeIds,
                                openTerminalNonce = openDockTerminalNonce,
                                pendingTerminalCommand = pendingDockTerminalCommand,
                                onConsumePendingTerminalCommand = { pendingDockTerminalCommand = null },
                                onRunTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.DOCK, cmd) },
                                onRunTerminalCommandForContext = viewModel::runTerminalCommand,
                                onPickApkForAdb = {
                                    apkPickerLauncher.launch(
                                        arrayOf("application/vnd.android.package-archive", "application/octet-stream")
                                    )
                                },
                                onOpenTermux = viewModel::openExternalTermux,
                                onOpenTermuxPackage = viewModel::openExternalTermuxPackage,
                                streamDeckModeScope = settings.streamDeckModeScope,
                                onSelectStreamDeckModeScope = viewModel::setStreamDeckModeScope,
                                controlDeckTransportScope = settings.controlDeckTransportScope,
                                onSelectControlDeckTransportScope = viewModel::setControlDeckTransportScope,
                                termuxDeckModeScope = settings.termuxDeckModeScope,
                                onSelectTermuxDeckModeScope = viewModel::setTermuxDeckModeScope,
                                selectedTerminalModeId = settings.selectedTerminalModeId,
                                onSelectTerminalMode = viewModel::setSelectedTerminalModeId,
                                linkTransportState = linkTransportState,
                                linkDeviceState = deviceLinkState,
                                bondedBtHosts = hidState.bondedHosts,
                                onCycleLinkTransport = {
                                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                                    viewModel.deviceLink.cycleTransport()
                                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                },
                                onSelectLinkTransport = { mode ->
                                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                                    viewModel.deviceLink.selectTransport(mode)
                                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                },
                                onConnectLinkPeer = viewModel.deviceLink::connectPeer,
                                onScanLinkPeers = {
                                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                },
                                onOpenLink = { navigateTo(DockDestination.LINK.route) },
                                showStreamDeck = settings.showStreamDeck,
                                showControlDeck = settings.showControlDeck,
                                showLinkDeck = settings.showLinkDeck,
                                showTerminalDeck = settings.showTerminalDeck,
                                onSetShowStreamDeck = viewModel::setShowStreamDeck,
                                onSetShowControlDeck = viewModel::setShowControlDeck,
                                onSetShowLinkDeck = viewModel::setShowLinkDeck,
                                onSetShowTerminalDeck = viewModel::setShowTerminalDeck,
                                deckOrder = settings.dockDeckOrder,
                                onMoveDeckOrder = viewModel::moveDockDeck,
                                heroBannerStyle = settings.deckHeroBannerStyle,
                                pinnedHeaderDeviceKey = settings.pinnedHeaderDeviceKey,
                                onPinHeaderDevice = viewModel::setPinnedHeaderDeviceKey,
                                onRefreshFleetTelemetry = { viewModel.refreshAllPeerTelemetry(silent = false) },
                                onTogglePeerTelemetryPermission = viewModel::setPeerTelemetryPermission
                            )
                        }

                        composable(DockDestination.LINK.route) {
                            val tsPeers = remember(homeServerState.homeSnapshot) {
                                homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                            }
                            LaunchedEffect(savedDevices, tsPeers) {
                                viewModel.deviceLink.updateCachedTargets(savedDevices, tsPeers)
                            }
                            val linkOpenAdbHosts = remember(discoveredServices, savedDevices, settings.savedDeviceProfiles) {
                                val savedHosts = buildSet {
                                    savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                                    settings.savedDeviceProfiles.forEach {
                                        if (it.adbHost.isNotBlank()) add(it.adbHost.lowercase())
                                        if (it.tailscaleHost.isNotBlank()) add(it.tailscaleHost.lowercase())
                                    }
                                }
                                discoveredServices
                                    .filter { !it.isPairingService && it.host.lowercase() in savedHosts }
                                    .map { it.host.lowercase() }
                                    .toSet()
                            }
                            LinkScreen(
                                state = deviceLinkState,
                                transportState = linkTransportState,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                activeDeviceName = activeDeviceName,
                                savedDevices = savedDevices,
                                savedDeviceProfiles = settings.savedDeviceProfiles,
                                openAdbHosts = linkOpenAdbHosts,
                                onAutoConnect = { viewModel.deviceLink.triggerAutoConnectIfIdle(savedDevices, tsPeers) },
                                onCycleTransport = {
                                    viewModel.deviceLink.cycleTransport()
                                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                },
                                onSelectTransport = { mode ->
                                    viewModel.deviceLink.selectTransport(mode)
                                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                },
                                onScanPeers = { viewModel.deviceLink.scanPeers(savedDevices, tsPeers) },
                                onStopScan = viewModel.deviceLink::stopScan,
                                onConnectPeer = viewModel.deviceLink::connectPeer,
                                onConnectDevice = viewModel::connectAdb,
                                onDisconnectLink = {
                                    if (linkTransportState.isDirectPeerConnected) {
                                        viewModel.deviceLink.disconnectDirectPeer()
                                    } else {
                                        viewModel.disconnectAdb()
                                    }
                                },
                                onSwitchToWatch = viewModel.deviceLink::switchActiveLinkToWatch,
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                autoConnectLinkEnabled = settings.autoConnectLinkPeer,
                                onSetAutoConnectLink = viewModel.deviceLink::setAutoConnectEnabled,
                                onToggleLinkHostServer = viewModel.deviceLink::setHostServerEnabled,
                                onRequestLinkPermissions = {
                                    val perms = (viewModel.deviceLink.transportRouter.requiredNearbyPermissions() +
                                        viewModel.deviceLink.transportRouter.requiredBluetoothPermissions()).distinct()
                                    if (perms.isNotEmpty()) {
                                        linkPermissionLauncher.launch(perms.toTypedArray())
                                    } else {
                                        viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                                    }
                                },
                                onConnectManualTailscale = viewModel.deviceLink::connectManualTailscale,
                                onOpenWearPreview = { showWearPreview = true },
                                allowDestructiveLinkOps = settings.allowDestructiveLinkOps,
                                onSetAllowDestructiveLinkOps = viewModel::setAllowDestructiveLinkOps,
                                onClearTrustedLinkPeers = viewModel::clearTrustedLinkPeers,
                                configuredWireGuardIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp },
                                onRefreshCategory = viewModel.deviceLink::refreshCategory,
                                onSetVolume = viewModel.deviceLink::setVolume,
                                onSetRingerMode = viewModel.deviceLink::setRingerMode,
                                onSetDndMode = viewModel.deviceLink::setDndMode,
                                onMediaAction = viewModel.deviceLink::sendMediaAction,
                                onSeekMedia = viewModel.deviceLink::seekMediaTo,
                                onToggleShuffle = viewModel.deviceLink::toggleShuffle,
                                onCycleRepeat = viewModel.deviceLink::cycleRepeat,
                                onSelectMediaApp = viewModel.deviceLink::selectMediaApp,
                                onSelectAudioOutput = viewModel.deviceLink::selectAudioOutput,
                                onOpenAudioOutputSwitcher = viewModel.deviceLink::openAudioOutputSwitcher,
                                onToggleFindDevice = viewModel.deviceLink::toggleFindDeviceRinging,
                                onSetBrightness = viewModel.deviceLink::setBrightness,
                                onSetAutoBrightness = viewModel.deviceLink::setAutoBrightness,
                                onSetScreenTimeout = viewModel.deviceLink::setScreenTimeout,
                                onSetAutoRotation = viewModel.deviceLink::setAutoRotation,
                                onSetForcedOrientation = viewModel.deviceLink::setForcedOrientation,
                                onSetDarkMode = viewModel.deviceLink::setDarkMode,
                                onSetNightLight = viewModel.deviceLink::setNightLight,
                                onSetResolution = viewModel.deviceLink::setResolution,
                                onSetDensity = viewModel.deviceLink::setDensity,
                                onSetRefreshRate = viewModel.deviceLink::setRefreshRate,
                                onSetScreenAwake = viewModel.deviceLink::setScreenAwake,
                                onSetKeepScreenAwake = viewModel.deviceLink::setKeepScreenAwake,
                                onSetExtraDim = viewModel.deviceLink::setExtraDim,
                                onSetAlwaysOnDisplay = viewModel.deviceLink::setAlwaysOnDisplay,
                                onSetBatterySaver = viewModel.deviceLink::setBatterySaver,
                                onReboot = viewModel.deviceLink::rebootDevice,
                                onShutdown = viewModel.deviceLink::shutdownDevice,
                                onLoadManagedApps = viewModel.deviceLink::loadManagedApps,
                                onLaunchApp = viewModel.deviceLink::launchApp,
                                onForceStopApp = viewModel.deviceLink::forceStopApp,
                                onClearAppData = viewModel.deviceLink::clearAppData,
                                onToggleAppEnabled = viewModel.deviceLink::toggleAppEnabled,
                                onUninstallApp = viewModel.deviceLink::uninstallApp,
                                onLoadRunningServices = viewModel.deviceLink::loadRunningServices,
                                isInstallingSelf = uiState.isInstallingSelf,
                                wearInstallStatus = uiState.wearInstallStatus,
                                adbShellOutput = uiState.terminalOutputByContext[DockTerminalContext.LINK] ?: uiState.adbShellOutput,
                                onInstallSelfToTarget = viewModel::installSelfOnConnectedTarget,
                                onDownloadAndInstallWearApk = viewModel::downloadAndInstallLatestWearApk,
                                onOpenWatchPlayStore = viewModel::openWatchPlayStore,
                                onOpenGitHubReleases = viewModel::openGitHubReleases,
                                onLaunchSelfOnTarget = viewModel::launchSelfOnConnectedTarget,
                                onPickCustomApkForTarget = {
                                    apkPickerLauncher.launch(
                                        arrayOf("application/vnd.android.package-archive", "application/octet-stream")
                                    )
                                },
                                onRunShellCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.LINK, cmd) },
                                termuxInstalled = uiState.installedStatus.termuxInstalled,
                                onOpenTermux = viewModel::openExternalTermux,
                                localDeviceTelemetry = uiState.localDeviceTelemetry,
                                peerTelemetryList = uiState.peerTelemetryMap.values.toList(),
                                shareTelemetryEnabled = settings.shareTelemetryWithPeers,
                                backgroundTelemetryEnabled = settings.backgroundTelemetryEnabled,
                                isRefreshingFleetTelemetry = uiState.isRefreshingPeerTelemetry,
                                onRefreshFleetTelemetry = { viewModel.refreshAllPeerTelemetry(silent = false) },
                                onSetShareTelemetryEnabled = viewModel::setShareTelemetryWithPeers,
                                onSetBackgroundTelemetryEnabled = viewModel::setBackgroundTelemetryEnabled,
                                onTogglePeerTelemetryPermission = viewModel::setPeerTelemetryPermission,
                                onSavePeerAsProfile = viewModel::saveDockLinkPeerAsProfile
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                settings = settings,
                                adbState = adbState,
                                logCount = sessionLogs.size,
                                sessionLogs = sessionLogs,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAccentPreset = viewModel::setAccentPreset,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onSetKeepScreenOn = viewModel::setKeepScreenOn,
                                onSetAutoRestoreDisplayOnEnd = viewModel::setAutoRestoreDisplayOnEnd,
                                onSetAutoReconnectAdb = viewModel::setAutoReconnectAdbOnLaunch,
                                onSetAutoReconnectHid = viewModel::setAutoReconnectHidOnResume,
                                onSetLowLatencyDecoder = viewModel::setLowLatencyDecoder,
                                onSetDefaultResolutionTier = viewModel::setDefaultResolutionTier,
                                onSetResolutionLabelStyle = viewModel::setResolutionLabelStyle,
                                onSetDefaultMaxFps = viewModel::setDefaultMaxFps,
                                onUpdateWebHubPort = viewModel::updateWebHubPort,
                                onUpdateDefaultScrcpyPort = viewModel::setDefaultScrcpyPort,
                                onRotateWebHubPin = viewModel::rotateWebHubPin,
                                onSetAllowRemoteAdbShell = viewModel::setAllowRemoteAdbShell,
                                onSetAllowDestructiveLinkOps = viewModel::setAllowDestructiveLinkOps,
                                onClearTrustedLinkPeers = viewModel::clearTrustedLinkPeers,
                                onResetTargetDisplay = viewModel::resetTargetDisplay,
                                onClearDisplaySnapshot = viewModel::clearSavedDisplaySnapshot,
                                onClearLogs = viewModel::clearLogs,
                                onResetAllSettings = viewModel::resetAllSettingsToDefaults,
                                onSetShowKeyboardModifiers = viewModel::setShowKeyboardModifiers,
                                onSetVolumeKeyClickMode = viewModel::setVolumeKeyClickMode,
                                onSetTrackpadAccelCurve = viewModel::setTrackpadAccelCurve,
                                onSetWearShowClockHeader = viewModel::setWearShowClockHeader,
                                powerBudgetState = powerBudgetState,
                                onSetBatteryPowerMode = viewModel::setBatteryPowerMode,
                                onSetPausePollingInBackground = viewModel::setPausePollingInBackground,
                                onSetStreamDeckModeScope = viewModel::setStreamDeckModeScope,
                                onSetControlDeckTransportScope = viewModel::setControlDeckTransportScope,
                                onSetTermuxDeckModeScope = viewModel::setTermuxDeckModeScope,
                                onSetShowStreamDeck = viewModel::setShowStreamDeck,
                                onSetShowControlDeck = viewModel::setShowControlDeck,
                                onSetShowLinkDeck = viewModel::setShowLinkDeck,
                                onSetShowTerminalDeck = viewModel::setShowTerminalDeck,
                                onMoveDeckOrder = viewModel::moveDockDeck,
                                onSetDeckHeroBannerStyle = viewModel::setDeckHeroBannerStyle,
                                onSetShareTelemetryWithPeers = viewModel::setShareTelemetryWithPeers,
                                onSetBackgroundTelemetryEnabled = viewModel::setBackgroundTelemetryEnabled,
                                onOpenExternalUrl = viewModel::openInBuiltInBrowser,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(DockDestination.CONTROL.route) {
                            DisposableEffect(Unit) {
                                viewModel.onControlTabVisibilityChanged(true)
                                onDispose {
                                    viewModel.onControlTabVisibilityChanged(false)
                                }
                            }
                            ControlScreen(
                                physicalPads = physicalPads,
                                settings = settings,
                                hidState = hidState,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                streamConfig = uiState.streamConfig,
                                streamTelemetry = streamTelemetry,
                                onUpdateStreamConfig = viewModel::updateStreamConfig,
                                onStartInputPassthrough = viewModel::startInputPassthrough,
                                onStopInputPassthrough = viewModel::stopStreamSession,
                                onEnableHid = ::requestEnableBluetoothHid,
                                onMakeDiscoverable = ::requestBluetoothDiscoverable,
                                onRefreshHosts = viewModel::refreshBluetoothHosts,
                                onConnectHost = viewModel::connectBluetoothHost,
                                onDisconnectHost = viewModel::disconnectBluetoothHost,
                                onReleaseAllHidInputs = viewModel::releaseAllHidInputs,
                                onSetTrackpadSensitivity = viewModel::setTrackpadSensitivity,
                                onSetAirMouseSensitivity = viewModel::setAirMouseSensitivity,
                                onSetNaturalScroll = viewModel::setNaturalScroll,
                                onSetShowTrackpadButtons = viewModel::setShowTrackpadButtons,
                                onSetAmoledFullScreen = viewModel::setAmoledFullScreen,
                                onSetPinchCalibration = viewModel::setPinchCalibration,
                                onHidMouseMove = viewModel::sendHidMouseMove,
                                onSetHidMouseButton = viewModel::setHidMouseButton,
                                onHidMouseClick = viewModel::sendHidMouseClick,
                                onHidZoomWheel = viewModel::sendHidZoomWheel,
                                onHidKeyTap = viewModel::sendHidKeyTap,
                                onHidText = viewModel::sendHidText,
                                onHidConsumerKey = viewModel::sendHidConsumerKey,
                                onHidGamepadReport = viewModel::sendHidGamepadReport,
                                onHidGamepadReport16 = viewModel::sendHidGamepadReport16,
                                onHidWheelReport = viewModel::sendHidRacingWheelReport,
                                onHidFlightReport = viewModel::sendHidFlightStickReport,
                                onHidMotionReport = viewModel::sendHidMotionControllerReport,
                                onHidButtonBoxReport = viewModel::sendHidButtonBoxReport,
                                onHidAdvancedExtras = viewModel::updateHidAdvancedExtras,
                                onHidAdvancedGyroAxes = viewModel::updateHidAdvancedAxesOnly,
                                onUpdateDsuGamepadState = viewModel::updateDsuGamepadState,
                                dsuServerStatus = dsuServerStatus,
                                onResetHidGamepad = viewModel::resetHidGamepad,
                                onAdbTap = { x, y ->
                                    viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_DOWN, x, y)
                                    viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_UP, x, y)
                                },
                                onAdbSwipe = viewModel::sendRemoteSwipe,
                                onAdbKey = viewModel::sendRemoteKey,
                                onAdbKeyAction = viewModel::sendRemoteKeyAction,
                                onAdbText = viewModel::sendRemoteText,
                                onSetGamepadAppearance = viewModel::setGamepadAppearance,
                                onSetGamepadVibrationIntensity = viewModel::setGamepadVibrationIntensity,
                                onTestGamepadVibration = viewModel::testGamepadVibration,
                                onSetGamepadStyle = viewModel::setGamepadStyle,
                                onSetGamepadGyro = viewModel::setGamepadGyro,
                                onSetGamepadGyroTarget = viewModel::setGamepadGyroTarget,
                                onSetGamepadAnalogTriggers = viewModel::setGamepadAnalogTriggers,
                                onSetGamepadDigitalTriggerButtons = viewModel::setGamepadDigitalTriggerButtons,
                                onSetGamepadReportIntervalMs = viewModel::setGamepadReportIntervalMs,
                                onSetGamepadFreeSticks = viewModel::setGamepadFreeSticks,
                                onSetGamepadAbxyHoldLock = viewModel::setGamepadAbxyHoldLock,
                                onSetGamepadStickClickL3R3 = viewModel::setGamepadStickClickL3R3,
                                onSetGamepadDsuServerEnabled = viewModel::setGamepadDsuServerEnabled,
                                onSetGamepadHidProfile = viewModel::setGamepadHidProfile,
                                onSetGamepadButtonBoxCount = viewModel::setGamepadButtonBoxCount,
                                onSetGamepadButtonBoxLabel = viewModel::setGamepadButtonBoxLabel,
                                onSetGamepadShowReadouts = viewModel::setGamepadShowReadouts,
                                onSetGamepadControlOffsets = viewModel::setGamepadControlOffsets,
                                onApplyGamepadGenrePreset = viewModel::applyGamepadGenrePreset,
                                onSetGamepadLayoutConfig = viewModel::setGamepadLayoutConfig,
                                onAddGamepadMacro = viewModel::addGamepadMacro,
                                onRenameGamepadMacro = viewModel::renameGamepadMacro,
                                onToggleGamepadMacroTurbo = viewModel::toggleGamepadMacroTurbo,
                                onDeleteGamepadMacro = viewModel::deleteGamepadMacro,
                                moonlightSessionState = moonlightSessionState,
                                moonlightVPlusConfig = settings.moonlightVPlusConfig,
                                vncSessionState = vncSessionState,
                                sunshineHost = settings.sunshineHost,
                                onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                                onDispatchGameStreamInput = viewModel::dispatchGameStreamInput,
                                enabledRemoteDesktopModes = enabledRemoteDesktopModes,
                                onDispatchRemoteDesktopInput = viewModel::dispatchRemoteDesktopInput,
                                onOpenRemoteDesktopTab = { navigateTo(DockDestination.WEB_HUB.route) },
                                onResetGamepadCustomization = viewModel::resetGamepadCustomization,
                                onConnectScrcpyControl = viewModel::startScrcpyControlOnly,
                                onScrcpyMouseMove = viewModel::sendScrcpyRelativeMouse,
                                onSetScrcpyMouseButton = viewModel::setScrcpyMouseButton,
                                onScrcpyMouseClick = viewModel::sendScrcpyMouseClick,
                                onScrcpyExpandNotifs = viewModel::scrcpyExpandNotifications,
                                onScrcpyRotate = viewModel::scrcpyRotateDevice,
                                onScrcpyBackOrWake = viewModel::scrcpyBackOrWake,
                                onAutoReconnectHid = viewModel::autoReconnectHidIfIdle,
                                onOpenBluetoothSettings = { viewModel.launchExternalAppFromTerminal("bt") },
                                onExecuteMediaMacro = viewModel::executeMediaMacro,
                                onAddMediaMacro = viewModel::addMediaMacro,
                                onUpdateMediaMacro = viewModel::updateMediaMacro,
                                onDeleteMediaMacro = viewModel::deleteMediaMacro,
                                onResetMediaMacros = viewModel::resetMediaMacros,
                                onSetShowKeyboardModifiers = viewModel::setShowKeyboardModifiers,
                                openSharePaneInitially = false,
                                onConsumedInitialPane = {},
                                initialControlMode = pendingControlMode,
                                onConsumedInitialControlMode = { pendingControlMode = null },
                                onVolumeMouseHandlerChanged = onVolumeMouseHandlerChanged,
                                isFullScreen = isControlFullScreen,
                                onFullScreenChanged = { fullScreen, landscape ->
                                    isControlFullScreen = fullScreen
                                    onFullScreenLandscapeChanged(fullScreen, landscape)
                                },
                                terminalLines = uiState.terminalOutputByContext[DockTerminalContext.CONTROL].orEmpty(),
                                termuxInstalled = uiState.installedStatus.termuxInstalled,
                                onRunTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.CONTROL, cmd) },
                                onOpenTermux = viewModel::openExternalTermux
                            )
                        }

                        composable(DockDestination.STREAM.route) {
                            StreamScreen(
                                onMoonlightPad = { pad ->
                                    dockApp?.moonlightSessionClient?.sendPad(pad)
                                },
                                uiState = uiState,
                                streamTelemetry = effectiveStreamTelemetry,
                                vncFramebuffer = vncFramebuffer,
                                connectedEndpoint = connectedEndpoint,
                                resolutionLabelStyle = settings.resolutionLabelStyle,
                                activeDeviceName = activeDeviceName,
                                hasSavedDeviceProfile = hasSavedDeviceProfile,
                                lastCustomWidth = settings.lastCustomWidth,
                                lastCustomHeight = settings.lastCustomHeight,
                                lastCustomRatioW = settings.lastCustomRatioW,
                                lastCustomRatioH = settings.lastCustomRatioH,
                                pinnedPackages = pinnedPackagesForActiveDevice,
                                onAttachSurface = viewModel::attachVideoSurface,
                                onStartStream = viewModel::startStreamSession,
                                onStopStream = viewModel::stopStreamSession,
                                onReconnectStream = viewModel::reconnectStream,
                                onSelectMode = viewModel::selectRemoteMode,
                                customDockModes = settings.customDockModes,
                                hiddenModeIds = effectiveHiddenModeIds,
                                onApplyCustomDockMode = viewModel::applyCustomDockMode,
                                onSaveCustomDockMode = viewModel::saveCustomDockMode,
                                onDeleteCustomDockMode = viewModel::deleteCustomDockMode,
                                onRemoveMode = viewModel::removeStreamMode,
                                onRestoreHiddenModes = viewModel::restoreHiddenStreamModes,
                                onUpdateConfig = viewModel::updateStreamConfig,
                                onApplyLiveConfigChange = viewModel::applyLiveStreamConfigChange,
                                onResetDeviceProfile = viewModel::resetActiveDeviceStreamProfile,
                                onLoadTargetApps = viewModel::loadTargetApps,
                                onLaunchGameApp = viewModel::launchGameApp,
                                onTogglePinApp = viewModel::togglePinTargetApp,
                                onSendTouch = viewModel::sendRemoteTouch,
                                onSendSwipe = viewModel::sendRemoteSwipe,
                                onSendKey = viewModel::sendRemoteKey,
                                onSendKeyAction = viewModel::sendRemoteKeyAction,
                                onSendText = viewModel::sendRemoteText,
                                onTogglePower = viewModel::toggleTargetScreenPower,
                                showKeyboardModifiers = settings.showKeyboardModifiers,
                                onSetShowKeyboardModifiers = viewModel::setShowKeyboardModifiers,
                                trackpadSensitivity = settings.trackpadSensitivity,
                                gamepadScale = settings.gamepadScale,
                                gamepadOpacity = settings.gamepadOpacity,
                                gamepadHapticsEnabled = settings.gamepadHapticsEnabled,
                                gamepadVibrationIntensity = settings.gamepadVibrationIntensity,
                                gamepadStyle = settings.gamepadStyle,
                                gamepadLayoutMode = settings.gamepadLayoutMode,
                                gamepadTouchpadVisibility = settings.gamepadTouchpadVisibility,
                                gamepadShowL3R3 = settings.gamepadShowL3R3,
                                gamepadGyroEnabled = settings.gamepadGyroEnabled,
                                gamepadGyroSensitivity = settings.gamepadGyroSensitivity,
                                gamepadGyroTarget = settings.gamepadGyroTarget,
                                gamepadAnalogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                                gamepadDigitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
                                gamepadReportIntervalMs = settings.gamepadReportIntervalMs,
                                gamepadFreeSticksEnabled = settings.gamepadFreeSticksEnabled,
                                gamepadAbxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                                gamepadStickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                                gamepadDsuServerEnabled = settings.gamepadDsuServerEnabled,
                                gamepadHidProfile = settings.gamepadHidProfile,
                                gamepadButtonBoxCount = settings.gamepadButtonBoxCount,
                                gamepadButtonBoxLabels = settings.gamepadButtonBoxLabels,
                                dsuServerStatus = dsuServerStatus,
                                onUpdateDsuGamepadState = viewModel::updateDsuGamepadState,
                                gamepadShowReadouts = settings.gamepadShowReadouts,
                                gamepadControlOffsets = settings.gamepadControlOffsets,
                                gamepadMacros = settings.gamepadMacros,
                                onSetGamepadAppearance = viewModel::setGamepadAppearance,
                                onSetGamepadVibrationIntensity = viewModel::setGamepadVibrationIntensity,
                                onTestGamepadVibration = viewModel::testGamepadVibration,
                                onSetGamepadStyle = viewModel::setGamepadStyle,
                                onSetGamepadLayoutConfig = viewModel::setGamepadLayoutConfig,
                                onSetGamepadGyro = viewModel::setGamepadGyro,
                                onSetGamepadGyroTarget = viewModel::setGamepadGyroTarget,
                                onSetGamepadAnalogTriggers = viewModel::setGamepadAnalogTriggers,
                                onSetGamepadDigitalTriggerButtons = viewModel::setGamepadDigitalTriggerButtons,
                                onSetGamepadReportIntervalMs = viewModel::setGamepadReportIntervalMs,
                                onSetGamepadFreeSticks = viewModel::setGamepadFreeSticks,
                                onSetGamepadAbxyHoldLock = viewModel::setGamepadAbxyHoldLock,
                                onSetGamepadStickClickL3R3 = viewModel::setGamepadStickClickL3R3,
                                onSetGamepadDsuServerEnabled = viewModel::setGamepadDsuServerEnabled,
                                onSetGamepadHidProfile = viewModel::setGamepadHidProfile,
                                onSetGamepadButtonBoxCount = viewModel::setGamepadButtonBoxCount,
                                onSetGamepadButtonBoxLabel = viewModel::setGamepadButtonBoxLabel,
                                onSetGamepadShowReadouts = viewModel::setGamepadShowReadouts,
                                onSetGamepadControlOffsets = viewModel::setGamepadControlOffsets,
                                onApplyGamepadGenrePreset = viewModel::applyGamepadGenrePreset,
                                onAddGamepadMacro = viewModel::addGamepadMacro,
                                onRenameGamepadMacro = viewModel::renameGamepadMacro,
                                onToggleGamepadMacroTurbo = viewModel::toggleGamepadMacroTurbo,
                                onDeleteGamepadMacro = viewModel::deleteGamepadMacro,
                                onResetGamepadCustomization = viewModel::resetGamepadCustomization,
                                isFullScreen = isStreamFullScreen,
                                onFullScreenChanged = { fullScreen, landscape ->
                                    isStreamFullScreen = fullScreen
                                    onFullScreenLandscapeChanged(fullScreen, landscape)
                                },
                                autoStartOnOpen = pendingAutoStartStream,
                                onConsumedAutoStart = { pendingAutoStartStream = false },
                                sunshineHost = settings.sunshineHost,
                                sunshinePort = settings.sunshinePort,
                                moonlightRoutingPreference = settings.moonlightRoutingPreference,
                                moonlightModuleState = featureModulesState.moonlight,
                                moonlightVPlusConfig = settings.moonlightVPlusConfig,
                                moonlightSessionState = moonlightSessionState,
                                onSetMoonlightRoutingPreference = viewModel::setMoonlightRoutingPreference,
                                onInstallMoonlightModule = { viewModel.installFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                                onLaunchInstalledMoonlightApp = viewModel::launchInstalledMoonlightApp,
                                onUpdateSunshineHost = { h -> viewModel.updateSunshineEndpoint(h, settings.sunshinePort) },
                                onProbeMoonlightHost = viewModel::probeMoonlightHost,
                                onPairMoonlightHost = viewModel::pairMoonlightHost,
                                onOpenSunshineWebUi = {
                                    val h = settings.sunshineHost.ifBlank { viewModel.resolveHomeServerHost() }
                                    viewModel.openInBuiltInBrowser("https://$h:${settings.sunshinePort}", "Sunshine Web UI")
                                },
                                onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                                onStartMoonlightEmbeddedStream = viewModel::startMoonlightEmbeddedStream,
                                onStopMoonlightEmbeddedStream = viewModel::stopMoonlightEmbeddedStream,
                                onEnterPipMode = {
                                    val ok = onEnterPipMode()
                                    if (!ok) viewModel.showBanner("Picture-in-Picture unavailable on this device")
                                },
                                onSetSyncedBrightness = viewModel::setMoonlightSyncedBrightness,
                                hostVolumeState = hostVolumeState,
                                onSetRemoteHostVolume = viewModel::setRemoteHostVolume,
                                onToggleRemoteHostMute = viewModel::toggleRemoteHostMute,
                                onRefreshRemoteHostVolume = viewModel::refreshRemoteHostVolume,
                                onLaunchRdpClient = viewModel::launchRdpClient,
                                onOpenRdpStore = viewModel::openRdpStore,
                                onLaunchChromeRemote = viewModel::launchChromeRemoteAppOrBrowser,
                                onOpenChromeRemoteInBrowser = viewModel::openChromeRemoteInBrowser,
                                onOpenChromeRemoteStore = viewModel::openChromeRemoteStore,
                                onApplyTargetResolution = viewModel::applyTargetDisplayResolution,
                                onWakeMoonlightHost = viewModel::wakeMoonlightHost,
                                vncRoutingPreference = settings.vncRoutingPreference,
                                vncModuleState = featureModulesState.vnc,
                                vncConfig = settings.vncConfig,
                                vncSessionState = vncSessionState,
                                onSetVncRoutingPreference = viewModel::setVncRoutingPreference,
                                onUpdateVncConfig = viewModel::updateVncConfig,
                                onSelectVncApp = viewModel::selectVncAppPackage,
                                onEnableVncModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true) },
                                onProbeVncHost = viewModel::probeVncHost,
                                onConnectVncEmbedded = viewModel::startVncSession,
                                onDisconnectVncEmbedded = viewModel::stopVncSession,
                                onOpenVncApp = viewModel::launchVncApp,
                                onVncSpecialAction = viewModel::sendVncSpecialAction,
                                freeRdpRoutingPreference = settings.freeRdpRoutingPreference,
                                freeRdpModuleState = featureModulesState.freerdp,
                                freeRdpConfig = settings.freeRdpConfig,
                                freeRdpSessionState = freeRdpSessionState,
                                onSetFreeRdpRoutingPreference = viewModel::setFreeRdpRoutingPreference,
                                onUpdateFreeRdpConfig = viewModel::updateFreeRdpConfig,
                                onEnableFreeRdpModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true) },
                                onProbeFreeRdpHost = viewModel::probeFreeRdpHost,
                                onConnectFreeRdpEmbedded = viewModel::startFreeRdpSession,
                                onDisconnectFreeRdpEmbedded = viewModel::stopFreeRdpSession,
                                extraRemoteModuleState = featureModulesState.extraRemote,
                                extraRemoteConfig = settings.extraRemoteConfig,
                                extraRemoteState = extraRemoteState,
                                embeddedStreamWebUrl = embeddedStreamWebSession?.takeIf { it.mode == uiState.streamConfig.mode }?.url,
                                embeddedStreamWebLabel = embeddedStreamWebSession?.takeIf { it.mode == uiState.streamConfig.mode }?.label.orEmpty(),
                                tailnetState = embeddedTailnetState,
                                wireguardState = embeddedWireGuardState,
                                onEnableExtraRemoteModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_EXTRA_REMOTE, true) },
                                onUpdateExtraRemoteConfig = viewModel::updateExtraRemoteConfig,
                                onProbeOrConnectExtraRemote = viewModel::probeOrConnectExtraRemote,
                                onDisconnectDeskflow = viewModel::disconnectDeskflowKvm,
                                onEmbedExtraWebClient = viewModel::startExtraRemoteEmbeddedWeb,
                                onStopEmbeddedWeb = viewModel::stopExtraRemoteEmbeddedWeb,
                                onOpenExtraFullBrowser = viewModel::openExtraRemoteWebClient,
                                onOpenExtraExternalApp = viewModel::openExtraRemoteExternalApp,
                                onEmbedSteamBigPicture = viewModel::launchSteamBigPictureEmbedded,
                                onToggleRemoteAppDisabled = viewModel::toggleRemoteAppDisabled,
                                steamLinkState = steamLinkState,
                                onDiscoverSteamHosts = viewModel::discoverSteamLinkHosts,
                                onPairSteamHost = viewModel::pairSteamLinkHost,
                                onConnectSteamClient = viewModel::connectSteamLinkClient,
                                onDisconnectSteamClient = viewModel::disconnectSteamLinkClient,
                                onLaunchMoonlightSteam = { appId -> viewModel.launchMoonlightSteam(steamAppId = appId) },
                                onSaveSteamGame = viewModel::saveSteamGameShortcut,
                                onDeleteSteamGame = viewModel::deleteSteamGameShortcut,
                                fallbackWireGuardIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp },
                                discoveredRemoteHosts = discoveredRemoteHosts,
                                scanningRemoteServices = scanningRemoteServices,
                                onScanRemoteHosts = { svc -> viewModel.scanRemoteHosts(svc, autoSelectIfSingle = false) },
                                onSelectDiscoveredRemoteHost = viewModel::selectDiscoveredRemoteHost,
                                adbState = adbState,
                                streamTerminalLines = uiState.terminalOutputByContext[DockTerminalContext.STREAM].orEmpty(),
                                onRunStreamTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.STREAM, cmd) },
                                onOpenTerminalInDock = { cmd ->
                                    pendingDockTerminalCommand = cmd
                                    openDockTerminalNonce += 1
                                    navigateTo(DockDestination.DOCK.route)
                                },
                                onOpenTermux = viewModel::openExternalTermux,
                                onNotify = viewModel::showBanner
                            )
                            val activeBrightMode = settings.moonlightVPlusConfig.brightnessSyncMode
                            val syncedPct = moonlightSessionState.hostBrightnessPct
                                ?: settings.moonlightVPlusConfig.syncedBrightnessPct
                            DisposableEffect(activeBrightMode, syncedPct) {
                                if (activeBrightMode != MoonlightBrightnessSyncMode.OFF) {
                                    onClientBrightnessOverride((syncedPct / 100f).coerceIn(0.02f, 1f))
                                } else {
                                    onClientBrightnessOverride(null)
                                }
                                onDispose {
                                    onClientBrightnessOverride(null)
                                }
                            }
                        }

                        composable(DockDestination.WEB_HUB.route) {
                            HubScreen(
                                uiState = uiState,
                                settings = settings,
                                homeServerState = homeServerState,
                                resolvedHomeHost = remember(settings.homeServerUrl, homeServerState.homeSnapshot, settings.sunshineHost) {
                                    viewModel.resolveHomeServerHost()
                                },
                                isRunning = isWebHubRunning,
                                activePort = webHubActivePort,
                                clientCount = webHubClientCount,
                                lastError = webHubLastError,
                                sessionLogs = sessionLogs,
                                shortcuts = shortcuts,
                                onToggleHub = {
                                    if (!isWebHubRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.toggleWebHub()
                                    }
                                },
                                onRotatePin = viewModel::rotateWebHubPin,
                                onClearLogs = viewModel::clearLogs,
                                onLaunchShortcut = viewModel::launchShortcut,
                                onProbeHost = viewModel::probeShortcutHost,
                                onUpdateSunshineEndpoint = viewModel::updateSunshineEndpoint,
                                onSelectMoonlightFork = viewModel::selectMoonlightFork,
                                onAddCustomShortcut = viewModel::addCustomShortcut,
                                onUpdateCustomShortcut = viewModel::updateCustomShortcut,
                                onDeleteCustomShortcut = viewModel::deleteCustomShortcut,
                                onRefreshEnvironment = viewModel::refreshEnvironment,
                                onUpdateHomeServerConfig = viewModel::updateHomeServerConfig,
                                onWakeHomePc = viewModel::wakeHomePc,
                                onRefreshHomeServer = { viewModel.refreshHomeServerHome() },
                                onOpenExternalUrl = viewModel::openUrlSmart,
                                onToggleHomeFavorite = viewModel::toggleHomeServerFavorite,
                                onSetHomeHideInactive = viewModel::setHomeServerHideInactive,
                                onSetHomePerfExpanded = viewModel::setHomeServerPerformanceExpanded,
                                onToggleHomePerfPause = viewModel::toggleHomeServerPerformancePause,
                                onPingHomePeer = viewModel::pingHomeServerPeer,
                                onRefreshHomeNetwork = viewModel::refreshHomeServerNetwork,
                                onOpenWearPreview = { showWearPreview = true },
                                featureModulesState = featureModulesState,
                                embeddedTailnetState = embeddedTailnetState,
                                moonlightSessionState = moonlightSessionState,
                                onInstallFeatureModule = viewModel::installFeatureModule,
                                onSetFeatureModuleEnabled = viewModel::setFeatureModuleEnabled,
                                onLaunchInstalledMoonlightApp = viewModel::launchInstalledMoonlightApp,
                                onSetMoonlightRoutingPreference = viewModel::setMoonlightRoutingPreference,
                                onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                                onSetMoonlightSyncedBrightness = viewModel::setMoonlightSyncedBrightness,
                                onProbeMoonlightHost = viewModel::probeMoonlightHost,
                                onWakeMoonlightHost = viewModel::wakeMoonlightHost,
                                onSetTailnetRoutingPreference = viewModel::setTailnetRoutingPreference,
                                onUpdateEmbeddedTailnetConfig = viewModel::updateEmbeddedTailnetConfig,
                                onToggleEmbeddedTailnet = viewModel::toggleEmbeddedTailnet,
                                onOpenBuiltInBrowser = viewModel::openInBuiltInBrowser,
                                onOpenMoonlightInStream = {
                                    viewModel.selectRemoteMode(RemoteMode.MOONLIGHT)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onOpenRdpInStream = {
                                    viewModel.selectRemoteMode(RemoteMode.RDP)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onOpenVncInStream = {
                                    viewModel.selectRemoteMode(RemoteMode.VNC)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onLaunchInstalledTailscaleApp = viewModel::launchInstalledTailscaleApp,
                                onSetAllFeatureModulesEnabled = viewModel::setAllFeatureModulesEnabled,
                                embeddedWireGuardState = embeddedWireGuardState,
                                syncthingState = syncthingState,
                                remoteToolsState = remoteToolsState,
                                onSetVncRoutingPreference = viewModel::setVncRoutingPreference,
                                onUpdateVncConfig = viewModel::updateVncConfig,
                                onOpenVncApp = viewModel::launchVncApp,
                                onSetFreeRdpRoutingPreference = viewModel::setFreeRdpRoutingPreference,
                                onUpdateFreeRdpConfig = viewModel::updateFreeRdpConfig,
                                onOpenRdpApp = viewModel::launchRdpClient,
                                onSetWireGuardRoutingPreference = viewModel::setWireGuardRoutingPreference,
                                onUpdateEmbeddedWireGuardConfig = viewModel::updateEmbeddedWireGuardConfig,
                                onToggleEmbeddedWireGuard = viewModel::toggleEmbeddedWireGuard,
                                onLaunchInstalledWireGuardApp = viewModel::launchInstalledWireGuardApp,
                                onSetSyncthingRoutingPreference = viewModel::setSyncthingRoutingPreference,
                                onUpdateSyncthingConfig = viewModel::updateSyncthingConfig,
                                onRefreshSyncthing = viewModel::refreshSyncthing,
                                onRescanSyncthing = viewModel::rescanSyncthing,
                                onLaunchSyncthingApp = viewModel::launchSyncthingApp,
                                onUpdateSelfHostedAltIps = viewModel::updateSelfHostedAltIps,
                                onUpdateRemoteToolsConfig = viewModel::updateRemoteToolsConfig,
                                onRunRemoteToolAction = viewModel::runRemoteToolAction,
                                onExecuteRemoteSshCommand = viewModel::executeRemoteSshCommand,
                                onNavigateRemoteToolsPath = viewModel::navigateRemoteToolsPath,
                                onUploadRemoteToolsFile = viewModel::uploadRemoteToolsFile,
                                onUploadRemoteToolsUri = viewModel::uploadRemoteToolsUri,
                                onDownloadRemoteToolsFile = viewModel::downloadRemoteToolsFile,
                                onDownloadRemoteToolsToUri = viewModel::downloadRemoteToolsToUri,
                                onTrustPendingSshHostKey = viewModel::trustPendingSshHostKey,
                                onCreateRemoteToolsFolder = viewModel::createRemoteToolsFolder,
                                onDeleteRemoteToolsEntry = viewModel::deleteRemoteToolsEntry,
                                onLaunchExternalSshApp = viewModel::launchExternalSshApp,
                                automationRunState = automationRunState,
                                onRunAutomationRoutine = viewModel::runAutomationRoutine,
                                onCancelAutomationRoutine = viewModel::cancelAutomationRoutine,
                                onAddAutomationRoutine = viewModel::addCustomAutomationRoutine,
                                onDeleteAutomationRoutine = viewModel::deleteCustomAutomationRoutine,
                                extraRemoteState = extraRemoteState,
                                onUpdateExtraRemoteConfig = viewModel::updateExtraRemoteConfig,
                                onProbeOrConnectExtraRemote = viewModel::probeOrConnectExtraRemote,
                                onDisconnectDeskflowKvm = viewModel::disconnectDeskflowKvm,
                                onOpenExtraRemoteWebClient = viewModel::openExtraRemoteWebClient,
                                onOpenExtraRemoteExternalApp = viewModel::openExtraRemoteExternalApp,
                                onOpenExtraRemoteInStream = { proto ->
                                    viewModel.selectRemoteMode(RemoteMode.fromExtraRemoteProtocol(proto))
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onToggleExtraProtocolDisabled = viewModel::toggleExtraProtocolDisabled,
                                onToggleRemoteAppDisabled = viewModel::toggleRemoteAppDisabled,
                                onRemoveExtraRemoteProtocol = viewModel::removeExtraRemoteProtocol,
                                onRestoreHiddenExtraRemoteProtocols = viewModel::restoreHiddenExtraRemoteProtocols,
                                hiddenStreamModesCount = (
                                    settings.globallyHiddenModeIds +
                                        settings.extraRemoteConfig.hiddenProtocols +
                                        (matchedActiveAdbProfile?.hiddenModeIds ?: emptySet())
                                    ).size,
                                onRestoreHiddenStreamModes = viewModel::restoreHiddenStreamModes,
                                onEmbedSteamBigPicture = {
                                    viewModel.launchSteamBigPictureEmbedded()
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                steamLinkState = steamLinkState,
                                onDiscoverSteamHosts = viewModel::discoverSteamLinkHosts,
                                onPairSteamHost = viewModel::pairSteamLinkHost,
                                onConnectSteamClient = { host, appId ->
                                    viewModel.selectRemoteMode(RemoteMode.STEAM_REMOTE)
                                    viewModel.connectSteamLinkClient(host, appId)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onDisconnectSteamClient = viewModel::disconnectSteamLinkClient,
                                onLaunchMoonlightSteam = { appId ->
                                    viewModel.launchMoonlightSteam(steamAppId = appId)
                                    navigateTo(DockDestination.STREAM.route)
                                },
                                onSaveSteamGame = viewModel::saveSteamGameShortcut,
                                onDeleteSteamGame = viewModel::deleteSteamGameShortcut,
                                onOpenChromeRemoteAppOrBrowser = viewModel::launchChromeRemoteAppOrBrowser,
                                onOpenChromeRemoteInBrowser = viewModel::openChromeRemoteInBrowser,
                                onOpenChromeRemoteStore = viewModel::openChromeRemoteStore,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                shizukuStatus = shizukuStatus,
                                isStreamConnected = streamTelemetry.isStreaming,
                                onRunAdbShellCommand = viewModel::runAdbShellCommand,
                                onOpenTermux = viewModel::openExternalTermux,
                                onPickApkForAdb = { apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                                onRequestShizukuPermission = viewModel::requestShizukuPermission,
                                onRefreshShizukuStatus = viewModel::refreshShizukuStatus,
                                onPairEmbeddedLocalAdb = viewModel::pairEmbeddedLocalAdb,
                                onConnectEmbeddedLocalAdb = viewModel::connectEmbeddedLocalAdb,
                                onDisconnectEmbeddedLocalAdb = viewModel::disconnectEmbeddedLocalAdb,
                                moonlightHostState = moonlightHostState,
                                onStartMoonlightHost = {
                                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                                        as? android.media.projection.MediaProjectionManager
                                    if (mpm != null) {
                                        moonlightHostProjectionLauncher.launch(mpm.createScreenCaptureIntent())
                                    } else {
                                        viewModel.showBanner("MediaProjection unavailable on this device")
                                    }
                                },
                                onStopMoonlightHost = viewModel::stopMoonlightHost,
                                onRotateMoonlightHostPin = viewModel::rotateMoonlightHostPin,
                                onUpdateMoonlightHostConfig = viewModel::updateMoonlightHostConfig,
                                onSendClipboardToTarget = viewModel::sendRemoteText,
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenStartupGuide = { showStartupGuide = true },
                                onNotify = viewModel::showBanner
                            )
                        }
                    }
                    }
                }
            }
        }

        if (showWearPreview) {
            WearRemoteScreen(
                uiState = uiState,
                settings = settings,
                adbState = adbState,
                streamTelemetry = streamTelemetry,
                hidState = hidState,
                isPreviewMode = true,
                onEnableHid = ::requestEnableBluetoothHid,
                onMakeDiscoverable = ::requestBluetoothDiscoverable,
                onConnectHidHost = viewModel::connectBluetoothHost,
                onDisconnectHid = viewModel::disconnectBluetoothHost,
                onHidMouseMove = viewModel::sendHidMouseMove,
                onSetHidMouseButton = viewModel::setHidMouseButton,
                onHidMouseClick = viewModel::sendHidMouseClick,
                onHidConsumerKey = viewModel::sendHidConsumerKey,
                onSelectLocalMode = viewModel::selectRemoteMode,
                onStartLocalStream = viewModel::startStreamSession,
                onStopLocalStream = viewModel::stopStreamSession,
                onSendLocalKey = viewModel::sendRemoteKey,
                onSendLocalTap = { x, y ->
                    viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_DOWN, x, y)
                    viewModel.sendRemoteTouch(android.view.MotionEvent.ACTION_UP, x, y)
                },
                onLaunchLocalShortcut = viewModel::launchShortcutBySlug,
                onSaveWatchHubEndpoint = viewModel::saveWatchHubEndpoint,
                onApplyWatchSync = viewModel::applyWatchSync,
                onExitPreview = { showWearPreview = false },
                deviceLinkState = deviceLinkState,
                linkTransportState = linkTransportState,
                onAutoConnectLink = {
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.triggerAutoConnectIfIdle(savedDevices, tsPeers)
                },
                onConnectLinkPeer = viewModel.deviceLink::connectPeer,
                onRefreshAllLink = viewModel.deviceLink::refreshAll,
                onSetLinkVolume = viewModel.deviceLink::setVolume,
                onSetLinkRingerMode = viewModel.deviceLink::setRingerMode,
                onSetLinkDndMode = viewModel.deviceLink::setDndMode,
                onLinkMediaAction = viewModel.deviceLink::sendMediaAction,
                onToggleLinkFindDevice = viewModel.deviceLink::toggleFindDeviceRinging,
                onSetLinkBrightness = viewModel.deviceLink::setBrightness,
                onSetLinkAutoBrightness = viewModel.deviceLink::setAutoBrightness,
                onSetLinkDarkMode = viewModel.deviceLink::setDarkMode,
                onSetLinkNightLight = viewModel.deviceLink::setNightLight,
                onSetLinkAutoRotation = viewModel.deviceLink::setAutoRotation,
                onSetLinkExtraDim = { enabled -> viewModel.deviceLink.setExtraDim(enabled, null) },
                onSetLinkKeepScreenAwake = viewModel.deviceLink::setKeepScreenAwake,
                onSetLinkScreenAwake = viewModel.deviceLink::setScreenAwake,
                onSetLinkAod = viewModel.deviceLink::setAlwaysOnDisplay,
                onSetLinkBatterySaver = viewModel.deviceLink::setBatterySaver,
                onSetAutoConnectLink = viewModel.deviceLink::setAutoConnectEnabled,
                onToggleLinkHostServer = viewModel.deviceLink::setHostServerEnabled,
                onSelectLinkTransport = { type ->
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.selectTransport(type)
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onScanLinkPeers = {
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onStopScanLinkPeers = viewModel.deviceLink::stopScan,
                onDisconnectLinkPeer = viewModel.deviceLink::disconnectDirectPeer,
                onSetWearShowClockHeader = viewModel::setWearShowClockHeader,
                onSetAutoReconnectHid = viewModel::setAutoReconnectHidOnResume,
                onSetKeepScreenOn = viewModel::setKeepScreenOn,
                onSetThemeMode = viewModel::setThemeMode,
                onRefreshWatchQuickStatus = viewModel.deviceLink::refreshWatchQuickStatus,
                onToggleQuickSetting = viewModel.deviceLink::toggleQuickSetting,
                onSetWatchQuickCardCount = viewModel::setWatchQuickCardCount,
                onSetWatchQuickShortcutSlot = viewModel::setWatchQuickShortcutSlot,
                onResetWatchQuickShortcuts = viewModel::resetWatchQuickShortcuts,
                powerBudgetState = powerBudgetState,
                onSetBatteryPowerMode = viewModel::setBatteryPowerMode
            )
        }

        builtInBrowserSession?.let { session ->
            val browserBookmarks = remember(
                settings.homeServerUrl,
                settings.sunshineHost,
                settings.sunshinePort,
                isWebHubRunning,
                webHubActivePort,
                uiState.networkSnapshot.lanIp
            ) {
                buildList {
                    if (settings.homeServerUrl.isNotBlank()) {
                        add(BrowserBookmark("Home PC", settings.homeServerUrl))
                    }
                    val host = settings.sunshineHost.trim().ifBlank { viewModel.resolveHomeServerHost() }
                    if (host.isNotBlank()) {
                        add(BrowserBookmark("Sunshine UI", "https://$host:${settings.sunshinePort}"))
                        add(BrowserBookmark("Jellyfin", "http://$host:8096"))
                    }
                    if (isWebHubRunning) {
                        val hubHost = uiState.networkSnapshot.lanIp ?: "127.0.0.1"
                        add(BrowserBookmark("Web Hub", "http://$hubHost:$webHubActivePort"))
                    }
                    add(BrowserBookmark("Tailscale Admin", "https://login.tailscale.com/admin/machines"))
                }
            }
            BuiltInWebBrowserOverlay(
                initialUrl = session.url,
                initialTitle = session.title,
                tailnetState = embeddedTailnetState,
                systemTailscaleActive = uiState.networkSnapshot.isTailscaleActive,
                wireguardState = embeddedWireGuardState,
                systemWireGuardActive = uiState.networkSnapshot.isWireGuardVpnActive,
                bookmarks = browserBookmarks,
                onClose = viewModel::closeBuiltInBrowser
            )
        }
    }
    }
}
