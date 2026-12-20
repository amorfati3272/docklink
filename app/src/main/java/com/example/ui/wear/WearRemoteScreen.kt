package com.example.ui.wear

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.HidKeyMap
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.core.wear.AirMouseSensorController
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.SensorTelemetrySample
import com.example.core.wear.WatchQuickShortcut
import com.example.core.wear.WearHubClient
import com.example.core.wear.WearHubSnapshot
import com.example.data.DockSettings
import com.example.ui.DockUiState
import com.example.ui.components.WearSensorMiniLab
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class WearTab(val label: String, val icon: ImageVector) {
    DOCK("Dock", Icons.Filled.Dashboard),
    LINK("Link", Icons.Filled.Link),
    SETTINGS("Settings", Icons.Filled.Settings)
}

private enum class WearLinkSubTab {
    PHONE,
    SETTINGS,
    BT
}

private enum class WearMouseSurface {
    PICKER,
    TOUCHPAD,
    AIR_MOUSE,
    MEDIA,
    SLIDES
}

/**
 * WearMouse-inspired Wear OS Watch App + DockLink Remote designed for circular & square watches.
 * Supports:
 * 1. Standalone Bluetooth HID WearMouse (Watch -> PC / TV / Phone with zero server).
 * 2. Air Mouse (Gyroscope wrist pointer) + Watch Touchpad + Scroll/Click controls.
 * 3. Double-Touch Fingertips -> Left Click via both built-in IMU impulse DSP (`DoublePinchDetector`)
 *    AND native Wear OS Universal Gesture (`KEYCODE_DPAD_CENTER` / `KEYCODE_ENTER`).
 * 4. Wi-Fi / Tailscale remote control of a DockLink Web Hub.
 */
@Composable
fun WearRemoteScreen(
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    streamTelemetry: StreamTelemetry,
    hidState: BluetoothHidState,
    isPreviewMode: Boolean,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onConnectHidHost: (String) -> Unit,
    onDisconnectHid: () -> Unit,
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onSetHidMouseButton: (Int, Boolean) -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit = { _, _ -> },
    initialMouseSurface: String? = null,
    onSelectLocalMode: (RemoteMode) -> Unit,
    onStartLocalStream: () -> Unit,
    onStopLocalStream: () -> Unit,
    onSendLocalKey: (Int) -> Unit,
    onSendLocalTap: (Float, Float) -> Unit,
    onLaunchLocalShortcut: (String) -> Unit,
    onSaveWatchHubEndpoint: (String, Int, String) -> Unit,
    onApplyWatchSync: (com.example.core.wear.WatchSyncPayload) -> Unit = {},
    onExitPreview: (() -> Unit)? = null,
    // Device Link (Phone settings control over Wear OS Data Layer / Link transports)
    deviceLinkState: DeviceLinkState = DeviceLinkState(),
    linkTransportState: LinkTransportState = LinkTransportState(),
    onAutoConnectLink: () -> Unit = {},
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit = {},
    onRefreshAllLink: () -> Unit = {},
    onSetLinkVolume: (VolumeStreamType, Int) -> Unit = { _, _ -> },
    onSetLinkRingerMode: (RingerMode) -> Unit = {},
    onSetLinkDndMode: (DndMode) -> Unit = {},
    onLinkMediaAction: (String) -> Unit = {},
    onToggleLinkFindDevice: () -> Unit = {},
    onSetLinkBrightness: (Int) -> Unit = {},
    onSetLinkAutoBrightness: (Boolean) -> Unit = {},
    onSetLinkDarkMode: (DarkModeState) -> Unit = {},
    onSetLinkNightLight: (Boolean) -> Unit = {},
    onSetLinkAutoRotation: (Boolean) -> Unit = {},
    onSetLinkExtraDim: (Boolean) -> Unit = {},
    onSetLinkKeepScreenAwake: (Boolean) -> Unit = {},
    onSetLinkScreenAwake: (Boolean) -> Unit = {},
    onSetLinkAod: (Boolean) -> Unit = {},
    onSetLinkBatterySaver: (Boolean) -> Unit = {},
    // Link settings & Watch/App settings
    onSetAutoConnectLink: (Boolean) -> Unit = {},
    onToggleLinkHostServer: (Boolean) -> Unit = {},
    onSelectLinkTransport: (com.example.core.link.transports.LinkTransportType) -> Unit = {},
    onScanLinkPeers: () -> Unit = {},
    onDisconnectLinkPeer: () -> Unit = {},
    onSetWearShowClockHeader: (Boolean) -> Unit = {},
    onSetAutoReconnectHid: (Boolean) -> Unit = {},
    onSetKeepScreenOn: (Boolean) -> Unit = {},
    onSetThemeMode: (com.example.data.AppThemeMode) -> Unit = {},
    // Watch Face Quick-Controls Grid & Phone Battery
    onRefreshWatchQuickStatus: () -> Unit = {},
    onToggleQuickSetting: (key: String, enabled: Boolean, onResult: (String) -> Unit) -> Unit = { _, _, _ -> },
    onSetWatchQuickCardCount: (Int) -> Unit = {},
    onSetWatchQuickShortcutSlot: (Int, WatchQuickShortcut) -> Unit = { _, _ -> },
    onResetWatchQuickShortcuts: () -> Unit = {}
) {
    if (isPreviewMode && onExitPreview != null) {
        BackHandler(onBack = onExitPreview)
    }

    val context = LocalContext.current
    val wearHubClient = remember { WearHubClient() }
    val scope = rememberCoroutineScope()
    val hasRemoteHub = settings.watchHubHost.isNotBlank() && settings.watchHubPin.isNotBlank()
    val isHidConnected = hidState.connectedHostName != null

    val initialSurface = remember(initialMouseSurface) {
        when (initialMouseSurface?.lowercase()) {
            "touchpad" -> WearMouseSurface.TOUCHPAD
            "air_mouse" -> WearMouseSurface.AIR_MOUSE
            "media" -> WearMouseSurface.MEDIA
            "slides" -> WearMouseSurface.SLIDES
            else -> WearMouseSurface.PICKER
        }
    }

    val initialTab = remember(initialMouseSurface) {
        when (initialMouseSurface?.lowercase()) {
            "link" -> WearTab.LINK
            "mirror", "shortcuts", "web", "settings" -> WearTab.SETTINGS
            else -> WearTab.DOCK
        }
    }

    var remoteSnapshot by remember { mutableStateOf<WearHubSnapshot?>(null) }
    var hubConnected by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableStateOf(initialTab) }
    var mouseSurface by remember { mutableStateOf(initialSurface) }
    var linkSubTab by remember { mutableStateOf(WearLinkSubTab.PHONE) }
    var settingsSubTab by remember {
        mutableStateOf(
            when (initialMouseSurface?.lowercase()) {
                "web" -> WearSettingsSubTab.WEB
                "settings" -> WearSettingsSubTab.SETTINGS
                else -> WearSettingsSubTab.SHORTCUTS
            }
        )
    }
    var phoneLinkFilter by remember { mutableStateOf(WearPhoneLinkFilter.ALL) }

    // WearMouse Air Mouse + Double-Touch / Pinch & Hold + Raw Sensor Lab state
    var airMouseActive by remember { mutableStateOf(initialSurface == WearMouseSurface.AIR_MOUSE) }
    var airMouseSpeedLevel by remember { mutableIntStateOf(1) } // 0 = Slow, 1 = Norm, 2 = Fast
    var pinchClickEnabled by remember { mutableStateOf(true) }
    var pinchMode by remember { mutableStateOf(PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD) }
    var thresholdMs2 by remember { mutableFloatStateOf(2.8f) }
    var impulseLevel by remember { mutableFloatStateOf(0f) }
    var pinchClickCount by remember { mutableIntStateOf(0) }
    var isPinchHeld by remember { mutableStateOf(false) }
    var showRawSensors by remember { mutableStateOf(false) }
    val sensorSamples = remember { mutableStateListOf<SensorTelemetrySample>() }
    var latestSample by remember { mutableStateOf(SensorTelemetrySample()) }
    var peakAccel by remember { mutableFloatStateOf(0f) }
    var lastHubMoveMs by remember { mutableStateOf(0L) }
    // Bezel/crown action modes: on Mouse/Air Mouse Wheel vs Page; on Media Volume vs Page; on Slides Slides vs Page
    var mouseBezelScrollsWheel by remember { mutableStateOf(true) }
    var remoteBezelControlsVolume by remember { mutableStateOf(true) }
    var slidesBezelControlsSlides by remember { mutableStateOf(true) }
    var rotaryAccumPx by remember { mutableFloatStateOf(0f) }
    var autoReconnectAttempted by remember { mutableStateOf(false) }
    // Auto AMOLED idle blackout for Air Mouse mode (saves OLED battery & blocks accidental touches)
    var airMouseAmoled by remember { mutableStateOf(false) }
    val airMouseLastTouchMs = remember { LongArray(1) { SystemClock.uptimeMillis() } }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        if (!isPreviewMode && !linkTransportState.isDirectPeerConnected && adbState != AdbConnectionState.CONNECTED) {
            onAutoConnectLink()
        }
    }

    LaunchedEffect(activeTab, mouseSurface, linkTransportState.isDirectPeerConnected, adbState) {
        if (activeTab == WearTab.DOCK && mouseSurface == WearMouseSurface.PICKER &&
            (linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED)
        ) {
            while (isActive) {
                onRefreshWatchQuickStatus()
                delay(25_000L)
            }
        }
    }

    LaunchedEffect(activeTab, linkSubTab) {
        if (activeTab == WearTab.LINK && linkSubTab == WearLinkSubTab.PHONE) {
            if (linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED) {
                onRefreshAllLink()
            } else {
                onAutoConnectLink()
            }
        }
    }

    LaunchedEffect(feedbackText) {
        val current = feedbackText
        if (!current.isNullOrBlank() && !current.startsWith("Hub error")) {
            delay(2_200L)
            if (feedbackText == current) {
                feedbackText = null
            }
        }
    }

    // Unified pointer router: Bluetooth HID -> Remote Web Hub -> Local ADB fallback
    fun dispatchPointerMove(dx: Int, dy: Int, wheel: Int = 0) {
        if (isHidConnected) {
            onHidMouseMove(dx, dy, wheel)
        } else if (hasRemoteHub) {
            val now = System.currentTimeMillis()
            if (wheel != 0 || now - lastHubMoveMs >= 45L) {
                lastHubMoveMs = now
                scope.launch {
                    wearHubClient.sendMouse(
                        settings.watchHubHost,
                        settings.watchHubPort,
                        settings.watchHubPin,
                        dx = dx,
                        dy = dy,
                        wheel = wheel
                    )
                }
            }
        }
    }

    fun dispatchMouseClick(buttonBit: Int, sourceLabel: String) {
        if (isHidConnected) {
            onHidMouseClick(buttonBit)
            feedbackText = "$sourceLabel (BT HID)"
        } else if (hasRemoteHub) {
            scope.launch {
                wearHubClient.sendMouse(
                    settings.watchHubHost,
                    settings.watchHubPort,
                    settings.watchHubPin,
                    click = buttonBit
                ).onSuccess { feedbackText = "$sourceLabel (Hub)" }
                    .onFailure { feedbackText = "Hub error: ${it.message}" }
            }
        } else {
            if (buttonBit == BluetoothHidController.MOUSE_RIGHT) {
                onSendLocalKey(4)
            } else {
                onSendLocalTap(0.5f, 0.5f)
            }
            feedbackText = sourceLabel
        }
    }

    val latestDispatchMove by rememberUpdatedState(::dispatchPointerMove)
    val latestDispatchClick by rememberUpdatedState(::dispatchMouseClick)
    val latestSetHidButton by rememberUpdatedState(onSetHidMouseButton)
    val latestIsHidConnected by rememberUpdatedState(isHidConnected)

    // Hardware IMU controller (Gyroscope Air Mouse + Double-Touch / Pinch & Hold DSP + Raw Telemetry)
    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy -> latestDispatchMove(dx, dy, 0) },
            onDoublePinchClick = {
                pinchClickCount += 1
                val label = if (pinchMode == PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD) {
                    "Pinch L-Click"
                } else {
                    "Double-Pinch L-Click"
                }
                latestDispatchClick(BluetoothHidController.MOUSE_LEFT, label)
            },
            onLeftButtonHoldChanged = { held ->
                isPinchHeld = held
                pinchClickCount += 1
                if (latestIsHidConnected) {
                    latestSetHidButton(BluetoothHidController.MOUSE_LEFT, held)
                }
                feedbackText = if (held) "2x Pinch HOLD: L-Down" else "Pinch HOLD: Released"
            },
            onImpulseLevel = { lvl -> impulseLevel = lvl },
            onTelemetrySample = { sample ->
                if (!showRawSensors) return@AirMouseSensorController
                latestSample = sample
                if (sample.linMag > peakAccel) peakAccel = sample.linMag
                sensorSamples.add(sample)
                if (sensorSamples.size > 60) sensorSamples.removeAt(0)
            }
        )
    }

    val inActiveAirMouse = activeTab == WearTab.DOCK &&
        mouseSurface == WearMouseSurface.AIR_MOUSE &&
        airMouseActive &&
        !showRawSensors

    LaunchedEffect(hidState.isRegistered, settings.lastHidHostAddress, isPreviewMode) {
        if (!isPreviewMode &&
            !autoReconnectAttempted &&
            hidState.isRegistered &&
            hidState.connectedHostAddress == null &&
            settings.lastHidHostAddress.isNotBlank()
        ) {
            autoReconnectAttempted = true
            onConnectHidHost(settings.lastHidHostAddress)
            feedbackText = "Reconnecting BT..."
        }
    }

    LaunchedEffect(activeTab, mouseSurface, airMouseActive, airMouseSpeedLevel, pinchClickEnabled, pinchMode, thresholdMs2, showRawSensors, airMouseAmoled) {
        sensorController.airMouseEnabled = airMouseActive
        sensorController.pointerSensitivity = when (airMouseSpeedLevel) {
            0 -> 9f
            2 -> 21f
            else -> 14f
        }
        sensorController.pinchClickEnabled = pinchClickEnabled
        sensorController.telemetryEnabled = showRawSensors
        sensorController.impulseMeterEnabled = activeTab == WearTab.DOCK &&
            mouseSurface == WearMouseSurface.AIR_MOUSE &&
            pinchClickEnabled &&
            !airMouseAmoled
        sensorController.setPinchMode(pinchMode)
        sensorController.setThresholdMs2(thresholdMs2)
    }

    LaunchedEffect(inActiveAirMouse) {
        if (!inActiveAirMouse) {
            airMouseAmoled = false
            return@LaunchedEffect
        }
        airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
        while (isActive) {
            delay(500L)
            if (!airMouseAmoled && SystemClock.uptimeMillis() - airMouseLastTouchMs[0] >= 10_000L) {
                airMouseAmoled = true
            }
        }
    }

    BackHandler(enabled = activeTab == WearTab.DOCK && mouseSurface != WearMouseSurface.PICKER) {
        if (airMouseAmoled) {
            airMouseAmoled = false
            airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
        } else {
            airMouseActive = false
            mouseSurface = WearMouseSurface.PICKER
            feedbackText = null
        }
    }

    DisposableEffect(activeTab, mouseSurface, airMouseActive, pinchClickEnabled, showRawSensors) {
        val shouldListen = activeTab == WearTab.DOCK &&
            mouseSurface == WearMouseSurface.AIR_MOUSE &&
            (airMouseActive || pinchClickEnabled || showRawSensors)
        if (shouldListen) {
            sensorController.start()
        } else {
            sensorController.stop()
            impulseLevel = 0f
            isPinchHeld = false
        }
        onDispose {
            sensorController.stop()
            isPinchHeld = false
        }
    }

    // Live Wear OS clock (skips updates while screen is dimmed in AMOLED blackout)
    var clockText by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    LaunchedEffect(airMouseAmoled) {
        if (airMouseAmoled) return@LaunchedEffect
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    // Poll remote DockLink Web Hub when watch host + PIN are configured
    LaunchedEffect(settings.watchHubHost, settings.watchHubPort, settings.watchHubPin) {
        if (!hasRemoteHub) {
            remoteSnapshot = null
            hubConnected = false
            return@LaunchedEffect
        }
        while (isActive) {
            val res = wearHubClient.fetchStatus(
                host = settings.watchHubHost,
                port = settings.watchHubPort,
                pin = settings.watchHubPin
            )
            res.onSuccess { snap ->
                remoteSnapshot = snap
                hubConnected = true
                if (feedbackText?.startsWith("Hub error") == true) feedbackText = null
            }.onFailure { err ->
                hubConnected = false
                feedbackText = "Hub error: ${err.message ?: "Offline"}"
            }
            delay(3_000L)
        }
    }

    fun sendMode(mode: RemoteMode) {
        if (hasRemoteHub) {
            scope.launch {
                wearHubClient.switchMode(settings.watchHubHost, settings.watchHubPort, settings.watchHubPin, mode)
                    .onSuccess {
                        feedbackText = "Switched to ${mode.title}"
                        remoteSnapshot = remoteSnapshot?.copy(activeModeId = mode.id, activeModeTitle = mode.title)
                    }
                    .onFailure { feedbackText = "Hub error: ${it.message}" }
            }
        } else {
            onSelectLocalMode(mode)
            feedbackText = mode.title
        }
    }

    fun sendKey(keyCode: Int, label: String, hidConsumerUsage: Int? = null) {
        if (isHidConnected && hidConsumerUsage != null) {
            onHidConsumerKey(hidConsumerUsage)
            feedbackText = "$label (BT HID)"
        } else if (hasRemoteHub) {
            scope.launch {
                wearHubClient.sendKey(settings.watchHubHost, settings.watchHubPort, settings.watchHubPin, keyCode)
                    .onSuccess { feedbackText = "Sent $label" }
                    .onFailure { feedbackText = "Hub error: ${it.message}" }
            }
        } else {
            onSendLocalKey(keyCode)
            feedbackText = "Sent $label"
        }
    }

    fun launchApp(slug: String, label: String) {
        if (hasRemoteHub) {
            scope.launch {
                wearHubClient.launchShortcut(settings.watchHubHost, settings.watchHubPort, settings.watchHubPin, slug)
                    .onSuccess { feedbackText = "Opened $label" }
                    .onFailure { feedbackText = "Hub error: ${it.message}" }
            }
        } else {
            onLaunchLocalShortcut(slug)
            feedbackText = "Opened $label"
        }
    }

    val effectiveModeId = if (hasRemoteHub && remoteSnapshot != null) {
        remoteSnapshot!!.activeModeId
    } else {
        uiState.streamConfig.mode.id
    }
    val effectiveModeTitle = if (hasRemoteHub && remoteSnapshot != null) {
        remoteSnapshot!!.activeModeTitle
    } else {
        uiState.streamConfig.mode.title
    }
    val effectiveIsStreaming = if (hasRemoteHub && remoteSnapshot != null) {
        remoteSnapshot!!.isStreaming
    } else {
        streamTelemetry.isStreaming
    }
    val effectivePerf = if (hasRemoteHub && remoteSnapshot != null) {
        "${remoteSnapshot!!.fps} FPS • ${remoteSnapshot!!.latencyMs} ms"
    } else if (streamTelemetry.isStreaming) {
        "${"%.0f".format(streamTelemetry.fps)} FPS • ${"%.1f".format(streamTelemetry.decodeLatencyMs)} ms"
    } else {
        "Standby"
    }

    val isRoundDisplay = LocalConfiguration.current.isScreenRound || isPreviewMode

    @Composable
    fun WatchFaceContent(modifier: Modifier = Modifier) {
        val dockPickerListState = rememberLazyListState()
        val listState = rememberLazyListState()
        val settingsListState = rememberLazyListState()
        val linkListState = rememberLazyListState()
        val rotaryFocusRequester = remember { FocusRequester() }

        LaunchedEffect(activeTab, mouseSurface, linkSubTab, phoneLinkFilter, settingsSubTab) {
            dockPickerListState.scrollToItem(0)
            listState.scrollToItem(0)
            settingsListState.scrollToItem(0)
            linkListState.scrollToItem(0)
            rotaryAccumPx = 0f
            airMouseAmoled = false
            airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
            runCatching { rotaryFocusRequester.requestFocus() }
        }

        val statusLabel = feedbackText?.takeIf { it.isNotBlank() } ?: when {
            isHidConnected -> "BT: ${hidState.connectedHostName?.take(8)}"
            linkTransportState.isDirectPeerConnected -> linkTransportState.connectedPeer?.transport?.badgeTag ?: "LINK"
            hasRemoteHub && hubConnected -> "HUB LIVE"
            hasRemoteHub -> "HUB OFF"
            adbState == AdbConnectionState.CONNECTED -> "ADB"
            else -> "DOCKLINK"
        }
        val statusColor = if (!feedbackText.isNullOrBlank()) {
            SignalCyan
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

        val isMouseSubScreen = activeTab == WearTab.DOCK && mouseSurface != WearMouseSurface.PICKER

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(rotaryFocusRequester)
                .focusable()
                .pointerInput(inActiveAirMouse) {
                    if (!inActiveAirMouse) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
                        }
                    }
                }
                .onKeyEvent { keyEvent ->
                    val code = keyEvent.nativeKeyEvent.keyCode
                    if (isMouseSubScreen &&
                        keyEvent.type == KeyEventType.KeyUp &&
                        (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                            code == AndroidKeyEvent.KEYCODE_ENTER)
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "OS Pinch L-Click")
                        true
                    } else {
                        false
                    }
                }
                .onRotaryScrollEvent { rotaryEvent ->
                    val deltaPx = rotaryEvent.verticalScrollPixels
                    val inPointerMode = activeTab == WearTab.DOCK &&
                        (mouseSurface == WearMouseSurface.TOUCHPAD || mouseSurface == WearMouseSurface.AIR_MOUSE)
                    val inMediaMode = activeTab == WearTab.DOCK && mouseSurface == WearMouseSurface.MEDIA
                    val inSlidesMode = activeTab == WearTab.DOCK && mouseSurface == WearMouseSurface.SLIDES
                    when {
                        inPointerMode && mouseBezelScrollsWheel -> {
                            rotaryAccumPx += deltaPx
                            val stepThreshold = 36f
                            val ticks = (rotaryAccumPx / stepThreshold).toInt()
                            if (ticks != 0) {
                                rotaryAccumPx -= ticks * stepThreshold
                                val wheel = (-ticks).coerceIn(-6, 6)
                                dispatchPointerMove(0, 0, wheel)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            true
                        }
                        inMediaMode && remoteBezelControlsVolume -> {
                            rotaryAccumPx += deltaPx
                            val stepThreshold = 42f
                            val ticks = (rotaryAccumPx / stepThreshold).toInt()
                            if (ticks != 0) {
                                rotaryAccumPx -= ticks * stepThreshold
                                if (ticks < 0) {
                                    sendKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP)
                                } else {
                                    sendKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN)
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            true
                        }
                        inSlidesMode && slidesBezelControlsSlides -> {
                            rotaryAccumPx += deltaPx
                            val stepThreshold = 48f
                            val ticks = (rotaryAccumPx / stepThreshold).toInt()
                            if (ticks != 0) {
                                rotaryAccumPx -= ticks * stepThreshold
                                if (ticks < 0) {
                                    if (isHidConnected) onHidKeyTap(HidKeyMap.KEY_RIGHT, 0) else sendKey(22, "Next Slide")
                                    feedbackText = "Next Slide"
                                } else {
                                    if (isHidConnected) onHidKeyTap(HidKeyMap.KEY_LEFT, 0) else sendKey(21, "Prev Slide")
                                    feedbackText = "Prev Slide"
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            true
                        }
                        activeTab == WearTab.DOCK && mouseSurface == WearMouseSurface.PICKER -> {
                            if (deltaPx != 0f) {
                                dockPickerListState.dispatchRawDelta(deltaPx)
                                rotaryAccumPx += deltaPx
                                if (abs(rotaryAccumPx) >= 56f) {
                                    rotaryAccumPx = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            true
                        }
                        activeTab == WearTab.DOCK && mouseSurface == WearMouseSurface.AIR_MOUSE && !mouseBezelScrollsWheel -> {
                            if (deltaPx != 0f) {
                                listState.dispatchRawDelta(deltaPx)
                                rotaryAccumPx += deltaPx
                                if (abs(rotaryAccumPx) >= 64f) {
                                    rotaryAccumPx = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            true
                        }
                        activeTab == WearTab.LINK -> {
                            if (deltaPx != 0f) {
                                linkListState.dispatchRawDelta(deltaPx)
                                rotaryAccumPx += deltaPx
                                if (abs(rotaryAccumPx) >= 56f) {
                                    rotaryAccumPx = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            true
                        }
                        activeTab == WearTab.SETTINGS -> {
                            if (deltaPx != 0f) {
                                settingsListState.dispatchRawDelta(deltaPx)
                                rotaryAccumPx += deltaPx
                                if (abs(rotaryAccumPx) >= 56f) {
                                    rotaryAccumPx = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            true
                        }
                        else -> {
                            rotaryAccumPx += deltaPx
                            val tabThreshold = 48f
                            val step = when {
                                rotaryAccumPx <= -tabThreshold -> 1
                                rotaryAccumPx >= tabThreshold -> -1
                                else -> 0
                            }
                            if (step != 0) {
                                rotaryAccumPx = 0f
                                val tabs = WearTab.entries
                                val nextIdx = (activeTab.ordinal + step).coerceIn(0, tabs.lastIndex)
                                if (nextIdx != activeTab.ordinal) {
                                    airMouseActive = false
                                    activeTab = tabs[nextIdx]
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            true
                        }
                    }
                }
        ) {
            val diameter = minOf(maxWidth, maxHeight)
            val topPad = if (isRoundDisplay) (diameter * 0.045f).coerceIn(8.dp, 16.dp) else 6.dp
            val bottomPad = if (isRoundDisplay) (diameter * 0.032f).coerceIn(6.dp, 12.dp) else 6.dp
            val arcLift = if (isRoundDisplay) {
                if (diameter < 240.dp) 16.dp else 12.dp
            } else {
                0.dp
            }
            val dockHeight = 48.dp + arcLift
            val dockSideOffset = if (isRoundDisplay) (diameter * 0.238f).coerceIn(46.dp, 62.dp) else 56.dp
            val headerMaxWidth = if (isRoundDisplay) (diameter * 0.56f) else maxWidth - 20.dp
            val bodyMaxWidth = if (isRoundDisplay) (diameter * 0.78f) else maxWidth - 20.dp
            val middlePadV = if (diameter < 240.dp) 2.dp else 4.dp
            val estMiddleH = (maxHeight - topPad - bottomPad - 16.dp - dockHeight - middlePadV * 2).coerceAtLeast(94.dp)
            val isTightWatch = estMiddleH < 120.dp
            val bodyGap = if (estMiddleH < 110.dp) 2.dp else if (isTightWatch) 4.dp else 6.dp
            val pickerTileHeight = if (isTightWatch) 48.dp else 58.dp
            val primaryCircleSize = if (isTightWatch) 48.dp else 52.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPad, bottom = bottomPad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Arc: compact Clock + Battery% + Link/Feedback status
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.widthIn(max = headerMaxWidth)
                ) {
                    if (settings.wearShowClockHeader) {
                        Text(
                            text = clockText,
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.testTag("wear_clock_text")
                        )
                        val phoneBattPct = deviceLinkState.powerSystem.batteryPercent.takeIf { it in 0..100 }
                            ?: remoteSnapshot?.targetBatteryPct?.takeIf { it in 0..100 }
                            ?: remoteSnapshot?.dockBatteryPct?.takeIf { it in 0..100 }
                            ?: uiState.networkSnapshot.dockBatteryPct.takeIf { it in 0..100 }
                        if (phoneBattPct != null) {
                            val bolt = if (deviceLinkState.powerSystem.isCharging) "⚡" else ""
                            Text(
                                text = "$bolt$phoneBattPct%",
                                style = MonoTextStyle,
                                fontSize = 10.sp,
                                color = if (phoneBattPct <= 20) AlertCoral else MeshEmerald,
                                maxLines = 1,
                                modifier = Modifier.testTag("wear_battery_text")
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isHidConnected -> MeshEmerald
                                    linkTransportState.isDirectPeerConnected -> MeshEmerald
                                    hasRemoteHub && hubConnected -> SignalCyan
                                    hasRemoteHub && !hubConnected -> AlertCoral
                                    adbState == AdbConnectionState.CONNECTED -> SignalCyan
                                    else -> TelemetryAmber
                                }
                            )
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("wear_status_label")
                    )
                }

                // 2. Center Safe Zone: strictly between top arc & curved bottom dock
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = middlePadV),
                    contentAlignment = Alignment.Center
                ) {
                    when (activeTab) {
                        WearTab.DOCK -> when (mouseSurface) {
                            WearMouseSurface.PICKER -> {
                                val isPhoneLinked = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
                                val cardPhoneBattPct = deviceLinkState.powerSystem.batteryPercent.takeIf { it in 0..100 }
                                    ?: remoteSnapshot?.targetBatteryPct?.takeIf { it in 0..100 }
                                    ?: remoteSnapshot?.dockBatteryPct?.takeIf { it in 0..100 }
                                    ?: if (isPreviewMode) uiState.networkSnapshot.dockBatteryPct.takeIf { it in 0..100 } else null
                                LazyColumn(
                                    state = dockPickerListState,
                                    modifier = Modifier
                                        .widthIn(max = bodyMaxWidth)
                                        .fillMaxHeight()
                                        .testTag("wear_dock_picker_lazy_column"),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(bodyGap),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    item(key = "wear_watchface_quick_card") {
                                        WearWatchFaceQuickCard(
                                            clockText = clockText,
                                            showClockInCard = !settings.wearShowClockHeader,
                                            phoneBatteryPercent = cardPhoneBattPct,
                                            phoneIsCharging = deviceLinkState.powerSystem.isCharging,
                                            isPhoneLinked = isPhoneLinked,
                                            isStreaming = effectiveIsStreaming,
                                            deviceLinkState = deviceLinkState,
                                            cardCount = settings.watchQuickCardCount,
                                            configuredSlots = settings.watchQuickShortcuts,
                                            haptics = haptics,
                                            onRefreshPhoneStatus = {
                                                if (isPhoneLinked) {
                                                    onRefreshWatchQuickStatus()
                                                    feedbackText = "Syncing phone..."
                                                } else {
                                                    onAutoConnectLink()
                                                    feedbackText = "Linking phone..."
                                                }
                                            },
                                            onToggleQuickShortcut = { shortcut ->
                                                when (shortcut) {
                                                    WatchQuickShortcut.WIFI -> onToggleQuickSetting(
                                                        "wifi",
                                                        !deviceLinkState.quickToggles.wifiEnabled
                                                    ) { feedbackText = it }
                                                    WatchQuickShortcut.BLUETOOTH -> onToggleQuickSetting(
                                                        "bt",
                                                        !deviceLinkState.quickToggles.bluetoothEnabled
                                                    ) { feedbackText = it }
                                                    WatchQuickShortcut.MOBILE_DATA -> onToggleQuickSetting(
                                                        "mobile_data",
                                                        !deviceLinkState.quickToggles.mobileDataEnabled
                                                    ) { feedbackText = it }
                                                    WatchQuickShortcut.FLASHLIGHT -> onToggleQuickSetting(
                                                        "flashlight",
                                                        !deviceLinkState.quickToggles.flashlightEnabled
                                                    ) { feedbackText = it }
                                                    WatchQuickShortcut.TETHER -> onToggleQuickSetting(
                                                        "tether",
                                                        !deviceLinkState.quickToggles.tetherEnabled
                                                    ) { feedbackText = it }
                                                    WatchQuickShortcut.RING_MODE -> {
                                                        val next = when (deviceLinkState.soundMedia.ringerMode) {
                                                            RingerMode.NORMAL -> RingerMode.VIBRATE
                                                            RingerMode.VIBRATE -> RingerMode.SILENT
                                                            RingerMode.SILENT -> RingerMode.NORMAL
                                                        }
                                                        onSetLinkRingerMode(next)
                                                        feedbackText = "Ring: ${next.label}"
                                                    }
                                                    WatchQuickShortcut.DND -> {
                                                        val next = if (deviceLinkState.soundMedia.dndMode == DndMode.OFF) {
                                                            DndMode.PRIORITY
                                                        } else {
                                                            DndMode.OFF
                                                        }
                                                        onSetLinkDndMode(next)
                                                        feedbackText = "DND: ${next.label}"
                                                    }
                                                    WatchQuickShortcut.DARK_MODE -> {
                                                        val next = if (deviceLinkState.display.darkMode == DarkModeState.YES) {
                                                            DarkModeState.NO
                                                        } else {
                                                            DarkModeState.YES
                                                        }
                                                        onSetLinkDarkMode(next)
                                                        feedbackText = "Theme: ${next.label}"
                                                    }
                                                    WatchQuickShortcut.BATTERY_SAVER -> {
                                                        val next = !deviceLinkState.powerSystem.batterySaverEnabled
                                                        onSetLinkBatterySaver(next)
                                                        feedbackText = if (next) "Saver ON" else "Saver OFF"
                                                    }
                                                    WatchQuickShortcut.AUTO_ROTATE -> {
                                                        val next = !deviceLinkState.display.autoRotation
                                                        onSetLinkAutoRotation(next)
                                                        feedbackText = if (next) "Rotate ON" else "Rotate Lock"
                                                    }
                                                    WatchQuickShortcut.NIGHT_LIGHT -> {
                                                        val next = !deviceLinkState.display.nightLightEnabled
                                                        onSetLinkNightLight(next)
                                                        feedbackText = if (next) "Night ON" else "Night OFF"
                                                    }
                                                    WatchQuickShortcut.KEEP_AWAKE -> {
                                                        val next = !deviceLinkState.display.keepScreenAwake
                                                        onSetLinkKeepScreenAwake(next)
                                                        feedbackText = if (next) "Awake ON" else "Awake OFF"
                                                    }
                                                    WatchQuickShortcut.FIND_PHONE -> {
                                                        onToggleLinkFindDevice()
                                                        feedbackText = if (deviceLinkState.soundMedia.isFindingDevice) "Stop Ring" else "Ringing Phone"
                                                    }
                                                    WatchQuickShortcut.MEDIA_PLAY_PAUSE -> {
                                                        if (isHidConnected) {
                                                            sendKey(85, "Play/Pause", BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                                        } else {
                                                            onLinkMediaAction("play_pause")
                                                            feedbackText = "Play / Pause"
                                                        }
                                                    }
                                                    WatchQuickShortcut.VOL_UP -> {
                                                        if (isHidConnected) {
                                                            sendKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP)
                                                        } else {
                                                            val vs = deviceLinkState.soundMedia.volumes[VolumeStreamType.MEDIA]
                                                            if (vs != null) {
                                                                onSetLinkVolume(VolumeStreamType.MEDIA, (vs.current + 1).coerceAtMost(vs.max))
                                                                feedbackText = "Vol +"
                                                            } else {
                                                                sendKey(24, "Vol +")
                                                            }
                                                        }
                                                    }
                                                    WatchQuickShortcut.VOL_DOWN -> {
                                                        if (isHidConnected) {
                                                            sendKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN)
                                                        } else {
                                                            val vs = deviceLinkState.soundMedia.volumes[VolumeStreamType.MEDIA]
                                                            if (vs != null) {
                                                                onSetLinkVolume(VolumeStreamType.MEDIA, (vs.current - 1).coerceAtLeast(vs.min))
                                                                feedbackText = "Vol -"
                                                            } else {
                                                                sendKey(25, "Vol -")
                                                            }
                                                        }
                                                    }
                                                    WatchQuickShortcut.WAKE_PC -> launchApp("wake_pc", "Wake PC")
                                                    WatchQuickShortcut.STREAM_TOGGLE -> {
                                                        if (effectiveIsStreaming) onStopLocalStream() else onStartLocalStream()
                                                        feedbackText = if (effectiveIsStreaming) "Stopping" else "Starting"
                                                    }
                                                }
                                            },
                                            onSetCardCount = onSetWatchQuickCardCount,
                                            onSetSlotShortcut = onSetWatchQuickShortcutSlot,
                                            onResetShortcuts = onResetWatchQuickShortcuts
                                        )
                                    }

                                    item(key = "wear_dock_picker_row_1") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                        ) {
                                            WearCompactModeTile(
                                                title = "Touchpad",
                                                icon = Icons.Filled.TouchApp,
                                                accentColor = SignalCyan,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    airMouseActive = false
                                                    mouseSurface = WearMouseSurface.TOUCHPAD
                                                    feedbackText = null
                                                },
                                                testTag = "wear_select_touchpad",
                                                modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                            )
                                            WearCompactModeTile(
                                                title = "Air Mouse",
                                                icon = Icons.Filled.ScreenRotation,
                                                accentColor = MeshEmerald,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    airMouseActive = true
                                                    mouseSurface = WearMouseSurface.AIR_MOUSE
                                                    feedbackText = "Tilt wrist to aim"
                                                },
                                                testTag = "wear_select_air_mouse",
                                                modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                            )
                                        }
                                    }

                                    item(key = "wear_dock_picker_row_2") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                        ) {
                                            WearCompactModeTile(
                                                title = "Media",
                                                icon = Icons.Filled.PlayArrow,
                                                accentColor = TelemetryAmber,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    airMouseActive = false
                                                    mouseSurface = WearMouseSurface.MEDIA
                                                    feedbackText = null
                                                },
                                                testTag = "wear_select_media",
                                                modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                            )
                                            WearCompactModeTile(
                                                title = "Slides",
                                                icon = Icons.Filled.Slideshow,
                                                accentColor = Color(0xFFF8A8BC),
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    airMouseActive = false
                                                    mouseSurface = WearMouseSurface.SLIDES
                                                    feedbackText = null
                                                },
                                                testTag = "wear_select_slides",
                                                modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                            )
                                        }
                                    }
                                }
                            }

                            WearMouseSurface.SLIDES -> {
                                val slidesAccent = Color(0xFFF8A8BC)
                                fun sendSlideKey(hidUsage: Byte, androidKeyCode: Int, label: String) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (isHidConnected) {
                                        onHidKeyTap(hidUsage, 0)
                                        feedbackText = "$label (BT HID)"
                                    } else {
                                        sendKey(androidKeyCode, label)
                                    }
                                }
                                Column(
                                    modifier = Modifier.widthIn(max = bodyMaxWidth),
                                    verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(28.dp),
                                        color = Color(0xFF17181C),
                                        border = BorderStroke(1.dp, slidesAccent.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("wear_slides_nav_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = if (isTightWatch) 0.dp else 4.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            WearCircleKeyButton(
                                                icon = Icons.AutoMirrored.Filled.NavigateBefore,
                                                label = "Previous slide",
                                                onClick = { sendSlideKey(HidKeyMap.KEY_LEFT, 21, "Prev Slide") },
                                                testTag = "wear_slides_prev"
                                            )
                                            Surface(
                                                onClick = { sendSlideKey(HidKeyMap.KEY_RIGHT, 22, "Next Slide") },
                                                shape = CircleShape,
                                                color = slidesAccent,
                                                modifier = Modifier
                                                    .size(primaryCircleSize)
                                                    .testTag("wear_slides_next")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                                        contentDescription = "Next slide",
                                                        tint = ObsidianBg,
                                                        modifier = Modifier.size(30.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            onClick = { sendSlideKey(HidKeyMap.KEY_F5, 135, "Start Show") },
                                            shape = RoundedCornerShape(99.dp),
                                            color = Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_slides_start")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("F5", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MeshEmerald)
                                            }
                                        }
                                        Surface(
                                            onClick = { sendSlideKey(HidKeyMap.KEY_ESC, 111, "Exit Show") },
                                            shape = RoundedCornerShape(99.dp),
                                            color = Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_slides_esc")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("Esc", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AlertCoral)
                                            }
                                        }
                                        Surface(
                                            onClick = { sendSlideKey(HidKeyMap.KEY_B, 30, "Blank Screen") },
                                            shape = RoundedCornerShape(99.dp),
                                            color = Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, Color(0xFF3E424D)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_slides_blank")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("B", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }

                            WearMouseSurface.MEDIA -> {
                                Column(
                                    modifier = Modifier.widthIn(max = bodyMaxWidth),
                                    verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(28.dp),
                                        color = Color(0xFF17181C),
                                        border = BorderStroke(1.dp, TelemetryAmber.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("wear_media_playback_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = if (isTightWatch) 0.dp else 4.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            WearCircleKeyButton(
                                                icon = Icons.Filled.SkipPrevious,
                                                label = "Previous track",
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    sendKey(88, "Prev Track", BluetoothHidController.CONSUMER_PREV_TRACK)
                                                },
                                                testTag = "wear_media_prev"
                                            )
                                            Surface(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    sendKey(85, "Play/Pause", BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                                },
                                                shape = CircleShape,
                                                color = TelemetryAmber,
                                                modifier = Modifier
                                                    .size(primaryCircleSize)
                                                    .testTag("wear_media_playpause")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = "Play or pause",
                                                        tint = ObsidianBg,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
                                            WearCircleKeyButton(
                                                icon = Icons.Filled.SkipNext,
                                                label = "Next track",
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    sendKey(87, "Next Track", BluetoothHidController.CONSUMER_NEXT_TRACK)
                                                },
                                                testTag = "wear_media_next"
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        WearCircleKeyButton(
                                            icon = Icons.AutoMirrored.Filled.VolumeDown,
                                            label = "Vol -",
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sendKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN)
                                            },
                                            testTag = "wear_media_voldown"
                                        )
                                        WearCircleKeyButton(
                                            icon = Icons.AutoMirrored.Filled.VolumeOff,
                                            label = "Mute",
                                            tint = TelemetryAmber,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sendKey(164, "Mute", BluetoothHidController.CONSUMER_MUTE)
                                            },
                                            testTag = "wear_media_mute"
                                        )
                                        WearCircleKeyButton(
                                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                                            label = "Vol +",
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sendKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP)
                                            },
                                            testTag = "wear_media_volup"
                                        )
                                    }
                                }
                            }

                            WearMouseSurface.TOUCHPAD -> {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = bodyMaxWidth)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    WearTouchpadMini(
                                        onMove = { dx, dy -> dispatchPointerMove(dx, dy, 0) },
                                        onScroll = { wheel -> dispatchPointerMove(0, 0, wheel) },
                                        onTapClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Tap L-Click")
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Left Click") },
                                            shape = RoundedCornerShape(99.dp),
                                            color = SignalCyan,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_mouse_left_click")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("L Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ObsidianBg, maxLines = 1)
                                            }
                                        }
                                        Surface(
                                            onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                                            shape = RoundedCornerShape(99.dp),
                                            color = Color(0xFF252830),
                                            border = BorderStroke(1.dp, Color(0xFF3E424D)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_mouse_right_click")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("R Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }

                            WearMouseSurface.AIR_MOUSE -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .widthIn(max = bodyMaxWidth)
                                        .fillMaxHeight(),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item {
                                        WearPillButton(
                                            label = if (airMouseActive) "Air Mouse: ON" else "Air Mouse: PAUSED",
                                            icon = Icons.Filled.ScreenRotation,
                                            containerColor = if (airMouseActive) MeshEmerald else Color(0xFF1C1E23),
                                            contentColor = if (airMouseActive) ObsidianBg else Color.White,
                                            onClick = {
                                                airMouseActive = !airMouseActive
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                feedbackText = if (airMouseActive) "Tilt wrist to aim" else "Air Mouse paused"
                                            },
                                            testTag = "wear_air_mouse_toggle"
                                        )
                                    }

                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Left Click") },
                                                shape = RoundedCornerShape(99.dp),
                                                color = SignalCyan,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_mouse_left_click")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("L Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ObsidianBg, maxLines = 1)
                                                }
                                            }
                                            Surface(
                                                onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0xFF252830),
                                                border = BorderStroke(1.dp, Color(0xFF3E424D)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_mouse_right_click")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("R Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        val speedLabel = when (airMouseSpeedLevel) {
                                            0 -> "Slow"
                                            2 -> "Fast"
                                            else -> "Norm"
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                onClick = {
                                                    airMouseSpeedLevel = (airMouseSpeedLevel + 1) % 3
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    feedbackText = when (airMouseSpeedLevel) {
                                                        0 -> "Speed: Slow"
                                                        2 -> "Speed: Fast"
                                                        else -> "Speed: Normal"
                                                    }
                                                },
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0xFF1C1E23),
                                                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_air_mouse_speed_btn")
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                ) {
                                                    Icon(Icons.Filled.Speed, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(speedLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                                }
                                            }
                                            Surface(
                                                onClick = {
                                                    sensorController.recenter()
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    feedbackText = "Gyro centered"
                                                },
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0xFF1C1E23),
                                                border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_air_mouse_recenter_btn")
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                ) {
                                                    Icon(Icons.Filled.MyLocation, contentDescription = null, tint = MeshEmerald, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Center", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                onClick = { dispatchPointerMove(0, 0, 2) },
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0xFF252830),
                                                border = BorderStroke(1.dp, Color(0xFF3E424D)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_mouse_scroll_up")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll Up", tint = Color.White, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            Surface(
                                                onClick = { dispatchPointerMove(0, 0, -2) },
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0xFF252830),
                                                border = BorderStroke(1.dp, Color(0xFF3E424D)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_mouse_scroll_down")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll Down", tint = Color.White, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = Color(0xFF17181C),
                                            border = BorderStroke(
                                                1.dp,
                                                when {
                                                    isPinchHeld -> MeshEmerald
                                                    pinchClickEnabled -> SignalCyan.copy(alpha = 0.7f)
                                                    else -> Color(0xFF32353E)
                                                }
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                WearPillButton(
                                                    label = when {
                                                        isPinchHeld -> "HOLDING LEFT (Tap)"
                                                        pinchClickEnabled -> "Pinch: ${pinchMode.shortLabel}"
                                                        else -> "Pinch Gesture: OFF"
                                                    },
                                                    icon = Icons.Filled.PanToolAlt,
                                                    containerColor = when {
                                                        isPinchHeld -> MeshEmerald
                                                        pinchClickEnabled -> SignalCyan
                                                        else -> Color(0xFF252830)
                                                    },
                                                    contentColor = if (isPinchHeld || pinchClickEnabled) ObsidianBg else Color.White,
                                                    onClick = {
                                                        if (isPinchHeld) {
                                                            sensorController.forceReleaseHold()
                                                            isPinchHeld = false
                                                        } else {
                                                            pinchClickEnabled = !pinchClickEnabled
                                                        }
                                                    },
                                                    testTag = "wear_double_pinch_toggle"
                                                )
                                                Text(
                                                    text = "${pinchMode.shortLabel} • Evts: $pinchClickCount",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                                WearImpulseMeter(levelProvider = { impulseLevel })
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    PinchGestureMode.entries.chunked(2).forEach { rowModes ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            rowModes.forEach { mode ->
                                                                val selected = pinchMode == mode
                                                                Surface(
                                                                    onClick = {
                                                                        pinchMode = mode
                                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        feedbackText = mode.label
                                                                    },
                                                                    shape = RoundedCornerShape(99.dp),
                                                                    color = if (selected) TelemetryAmber else Color(0xFF252830),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .heightIn(min = 48.dp)
                                                                        .testTag("wear_pinch_mode_${mode.name.lowercase()}")
                                                                ) {
                                                                    Box(
                                                                        contentAlignment = Alignment.Center,
                                                                        modifier = Modifier.padding(horizontal = 6.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = mode.shortLabel,
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = if (selected) ObsidianBg else Color.White,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        WearPillButton(
                                            label = if (showRawSensors) "Hide Raw Sensors" else "Live Raw Sensors",
                                            icon = Icons.Filled.Sensors,
                                            containerColor = if (showRawSensors) TelemetryAmber else Color(0xFF1C1E23),
                                            contentColor = if (showRawSensors) ObsidianBg else Color.White,
                                            onClick = { showRawSensors = !showRawSensors },
                                            testTag = "wear_raw_sensors_toggle"
                                        )
                                    }

                                    if (showRawSensors) {
                                        item {
                                            WearSensorMiniLab(
                                                samples = sensorSamples,
                                                latest = latestSample,
                                                peakAccel = peakAccel,
                                                thresholdMs2 = thresholdMs2,
                                                onStepThreshold = { thresholdMs2 = it },
                                                onResetPeak = { peakAccel = 0f }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        WearTab.SETTINGS -> {
                            LazyColumn(
                                state = settingsListState,
                                modifier = Modifier
                                    .widthIn(max = bodyMaxWidth)
                                    .fillMaxHeight()
                                    .testTag("wear_settings_lazy_column"),
                                contentPadding = PaddingValues(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(bodyGap),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                item(key = "wear_settings_subtab_bar") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        WearSettingsSubTab.entries.forEach { tab ->
                                            val selected = settingsSubTab == tab
                                            val accent = when (tab) {
                                                WearSettingsSubTab.SHORTCUTS -> SignalCyan
                                                WearSettingsSubTab.WEB -> TelemetryAmber
                                                WearSettingsSubTab.SETTINGS -> MeshEmerald
                                            }
                                            Surface(
                                                onClick = { settingsSubTab = tab },
                                                shape = RoundedCornerShape(99.dp),
                                                color = if (selected) accent else Color(0xFF1C1E23),
                                                border = BorderStroke(1.dp, if (selected) accent else Color(0xFF363943)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_settings_tab_${tab.id}")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                ) {
                                                    Text(
                                                        text = tab.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selected) ObsidianBg else Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                when (settingsSubTab) {
                                    WearSettingsSubTab.SHORTCUTS -> {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                            ) {
                                                WearCompactModeTile(
                                                    title = "Moonlight",
                                                    icon = Icons.Filled.SportsEsports,
                                                    accentColor = SignalCyan,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        launchApp("moonlight", "Moonlight")
                                                    },
                                                    testTag = "wear_shortcut_moonlight",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                                WearCompactModeTile(
                                                    title = "Web Hub",
                                                    icon = Icons.Filled.Language,
                                                    accentColor = MeshEmerald,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onLaunchLocalShortcut("web_hub")
                                                        feedbackText = "Opened Web Hub"
                                                    },
                                                    testTag = "wear_shortcut_web_hub",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                            }
                                        }
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                            ) {
                                                WearCompactModeTile(
                                                    title = "Sunshine",
                                                    icon = Icons.Filled.WbSunny,
                                                    accentColor = TelemetryAmber,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        launchApp("sunshine", "Sunshine")
                                                    },
                                                    testTag = "wear_shortcut_sunshine",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                                WearCompactModeTile(
                                                    title = "Tailscale",
                                                    icon = Icons.Filled.VpnLock,
                                                    accentColor = Color(0xFFF8A8BC),
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        launchApp("tailscale", "Tailscale")
                                                    },
                                                    testTag = "wear_shortcut_tailscale",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                            }
                                        }
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                            ) {
                                                WearCompactModeTile(
                                                    title = "Wake PC",
                                                    icon = Icons.Filled.PowerSettingsNew,
                                                    accentColor = Color(0xFF8AB4F8),
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        launchApp("wake_pc", "Wake PC")
                                                    },
                                                    testTag = "wear_shortcut_wake_pc",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                                WearCompactModeTile(
                                                    title = if (streamTelemetry.isStreaming) "Stop" else "Stream",
                                                    icon = if (streamTelemetry.isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    accentColor = if (streamTelemetry.isStreaming) AlertCoral else MeshEmerald,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        if (streamTelemetry.isStreaming) onStopLocalStream() else onStartLocalStream()
                                                        feedbackText = if (streamTelemetry.isStreaming) "Stopping" else "Starting"
                                                    },
                                                    testTag = "wear_shortcut_wear_action",
                                                    modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                )
                                            }
                                        }
                                        val syncedCustom = settings.syncedWatchShortcuts
                                        if (syncedCustom.isNotEmpty()) {
                                            val rows = syncedCustom.chunked(2)
                                            items(rows.size) { rowIndex ->
                                                val pair = rows[rowIndex]
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(bodyGap)
                                                ) {
                                                    pair.forEach { custom ->
                                                        WearCompactModeTile(
                                                            title = custom.title,
                                                            icon = Icons.Filled.Hub,
                                                            accentColor = SignalCyan,
                                                            onClick = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                launchApp(custom.slug, custom.title)
                                                            },
                                                            testTag = "wear_shortcut_synced_${custom.slug}",
                                                            modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                                                        )
                                                    }
                                                    if (pair.size == 1) {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    WearSettingsSubTab.WEB -> {
                                        wearSettingsWebItems(
                                            settings = settings,
                                            hasRemoteHub = hasRemoteHub,
                                            hubConnected = hubConnected,
                                            wearHubClient = wearHubClient,
                                            scope = scope,
                                            onFeedback = { feedbackText = it },
                                            onSaveWatchHubEndpoint = onSaveWatchHubEndpoint,
                                            onApplyWatchSync = onApplyWatchSync
                                        )
                                    }

                                    WearSettingsSubTab.SETTINGS -> {
                                        wearSettingsAppItems(
                                            settings = settings,
                                            isPreviewMode = isPreviewMode,
                                            airMouseSpeedLevel = airMouseSpeedLevel,
                                            pinchClickEnabled = pinchClickEnabled,
                                            haptics = haptics,
                                            onFeedback = { feedbackText = it },
                                            onCycleAirMouseSpeed = {
                                                airMouseSpeedLevel = (airMouseSpeedLevel + 1) % 3
                                                val label = when (airMouseSpeedLevel) {
                                                    0 -> "Slow"
                                                    2 -> "Fast"
                                                    else -> "Normal"
                                                }
                                                feedbackText = "Speed: $label"
                                            },
                                            onTogglePinchClick = {
                                                pinchClickEnabled = !pinchClickEnabled
                                                feedbackText = if (pinchClickEnabled) "Pinch ON" else "Pinch OFF"
                                            },
                                            onSetWearShowClockHeader = onSetWearShowClockHeader,
                                            onSetAutoReconnectHid = onSetAutoReconnectHid,
                                            onSetKeepScreenOn = onSetKeepScreenOn,
                                            onSetThemeMode = onSetThemeMode,
                                            onSetWatchQuickCardCount = onSetWatchQuickCardCount,
                                            onExitPreview = onExitPreview
                                        )
                                    }
                                }
                            }
                        }

                        WearTab.LINK -> {
                            LazyColumn(
                                state = linkListState,
                                modifier = Modifier
                                    .widthIn(max = bodyMaxWidth)
                                    .fillMaxHeight()
                                    .testTag("wear_link_lazy_column"),
                                contentPadding = PaddingValues(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item(key = "wear_link_subtab_bar") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            onClick = { linkSubTab = WearLinkSubTab.PHONE },
                                            shape = RoundedCornerShape(99.dp),
                                            color = if (linkSubTab == WearLinkSubTab.PHONE) SignalCyan else Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, if (linkSubTab == WearLinkSubTab.PHONE) SignalCyan else Color(0xFF363943)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_link_tab_phone")
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.PhoneAndroid,
                                                    contentDescription = null,
                                                    tint = if (linkSubTab == WearLinkSubTab.PHONE) ObsidianBg else SignalCyan,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    "Phone",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (linkSubTab == WearLinkSubTab.PHONE) ObsidianBg else Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { linkSubTab = WearLinkSubTab.SETTINGS },
                                            shape = RoundedCornerShape(99.dp),
                                            color = if (linkSubTab == WearLinkSubTab.SETTINGS) TelemetryAmber else Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, if (linkSubTab == WearLinkSubTab.SETTINGS) TelemetryAmber else Color(0xFF363943)),
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_link_tab_settings")
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Tune,
                                                    contentDescription = null,
                                                    tint = if (linkSubTab == WearLinkSubTab.SETTINGS) ObsidianBg else TelemetryAmber,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    "Settings",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (linkSubTab == WearLinkSubTab.SETTINGS) ObsidianBg else Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { linkSubTab = WearLinkSubTab.BT },
                                            shape = RoundedCornerShape(99.dp),
                                            color = if (linkSubTab == WearLinkSubTab.BT) MeshEmerald else Color(0xFF1C1E23),
                                            border = BorderStroke(1.dp, if (linkSubTab == WearLinkSubTab.BT) MeshEmerald else Color(0xFF363943)),
                                            modifier = Modifier
                                                .weight(0.85f)
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_setup_tab_bt")
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Bluetooth,
                                                    contentDescription = null,
                                                    tint = if (linkSubTab == WearLinkSubTab.BT) ObsidianBg else MeshEmerald,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Text(
                                                    "BT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (linkSubTab == WearLinkSubTab.BT) ObsidianBg else Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                when (linkSubTab) {
                                    WearLinkSubTab.PHONE -> {
                                        wearPhoneLinkItems(
                                            filter = phoneLinkFilter,
                                            onSelectFilter = { phoneLinkFilter = it },
                                            deviceLinkState = deviceLinkState,
                                            linkTransportState = linkTransportState,
                                            adbState = adbState,
                                            haptics = haptics,
                                            onFeedback = { feedbackText = it },
                                            onAutoConnectLink = onAutoConnectLink,
                                            onConnectLinkPeer = onConnectLinkPeer,
                                            onRefreshAllLink = onRefreshAllLink,
                                            onSetLinkVolume = onSetLinkVolume,
                                            onSetLinkRingerMode = onSetLinkRingerMode,
                                            onSetLinkDndMode = onSetLinkDndMode,
                                            onLinkMediaAction = onLinkMediaAction,
                                            onToggleLinkFindDevice = onToggleLinkFindDevice,
                                            onSetLinkBrightness = onSetLinkBrightness,
                                            onSetLinkAutoBrightness = onSetLinkAutoBrightness,
                                            onSetLinkDarkMode = onSetLinkDarkMode,
                                            onSetLinkNightLight = onSetLinkNightLight,
                                            onSetLinkAutoRotation = onSetLinkAutoRotation,
                                            onSetLinkExtraDim = onSetLinkExtraDim,
                                            onSetLinkKeepScreenAwake = onSetLinkKeepScreenAwake,
                                            onSetLinkScreenAwake = onSetLinkScreenAwake,
                                            onSetLinkAod = onSetLinkAod,
                                            onSetLinkBatterySaver = onSetLinkBatterySaver
                                        )
                                    }
                                    WearLinkSubTab.SETTINGS -> {
                                        wearLinkSettingsItems(
                                            autoConnectEnabled = settings.autoConnectLinkPeer,
                                            transportState = linkTransportState,
                                            haptics = haptics,
                                            onFeedback = { feedbackText = it },
                                            onSetAutoConnectLink = onSetAutoConnectLink,
                                            onToggleLinkHostServer = onToggleLinkHostServer,
                                            onSelectLinkTransport = onSelectLinkTransport,
                                            onScanLinkPeers = onScanLinkPeers,
                                            onConnectLinkPeer = onConnectLinkPeer,
                                            onDisconnectLinkPeer = onDisconnectLinkPeer
                                        )
                                    }
                                    WearLinkSubTab.BT -> {
                                        item {
                                            Text(
                                                text = hidState.statusDetail,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("wear_bt_status_detail")
                                            )
                                        }
                                        if (!hidState.isRegistered) {
                                            item {
                                                WearPillButton(
                                                    label = "Enable BT",
                                                    icon = Icons.Filled.Bluetooth,
                                                    containerColor = MeshEmerald,
                                                    contentColor = ObsidianBg,
                                                    onClick = onEnableHid,
                                                    testTag = "wear_enable_bt_hid_btn"
                                                )
                                            }
                                        } else if (isHidConnected) {
                                            item {
                                                WearPillButton(
                                                    label = "Disconnect",
                                                    icon = Icons.Filled.LinkOff,
                                                    containerColor = AlertCoral,
                                                    contentColor = Color.White,
                                                    onClick = onDisconnectHid,
                                                    testTag = "wear_disconnect_bt_hid_btn"
                                                )
                                            }
                                        }
                                        item {
                                            WearPillButton(
                                                label = "Pair Host",
                                                icon = Icons.Filled.BluetoothConnected,
                                                containerColor = Color(0xFF252830),
                                                contentColor = SignalCyan,
                                                onClick = onMakeDiscoverable,
                                                testTag = "wear_discoverable_btn"
                                            )
                                        }
                                        hidState.bondedHosts.take(4).forEach { host ->
                                            item(key = "bt_host_${host.address}") {
                                                val connected = hidState.connectedHostAddress == host.address
                                                WearPillButton(
                                                    label = host.name,
                                                    icon = Icons.Filled.Bluetooth,
                                                    containerColor = if (connected) MeshEmerald else Color(0xFF1C1E23),
                                                    contentColor = if (connected) ObsidianBg else Color.White,
                                                    onClick = {
                                                        if (connected) onDisconnectHid() else onConnectHidHost(host.address)
                                                    },
                                                    testTag = "wear_bt_host_${host.address}"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Curved Bezel-Hugging Bottom Dock (follows circular watch glass with zero clipping)
                if (!isMouseSubScreen) {
                    val tabs = WearTab.entries
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dockHeight)
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = activeTab == tab
                            val slotModifier = when (idx) {
                                0 -> Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(x = -dockSideOffset)
                                1 -> Modifier.align(Alignment.BottomCenter)
                                else -> Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(x = dockSideOffset)
                            }
                            Surface(
                                onClick = {
                                    if (tab != WearTab.DOCK) {
                                        airMouseActive = false
                                    }
                                    activeTab = tab
                                },
                                shape = CircleShape,
                                color = if (selected) SignalCyan else Color(0xFF1F2127),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SignalCyan else Color(0xFF363943)
                                ),
                                modifier = slotModifier
                                    .size(48.dp)
                                    .testTag("wear_tab_${tab.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) ObsidianBg else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val bezelActive = when (mouseSurface) {
                        WearMouseSurface.MEDIA -> remoteBezelControlsVolume
                        WearMouseSurface.SLIDES -> slidesBezelControlsSlides
                        else -> mouseBezelScrollsWheel
                    }
                    val bezelIcon = when (mouseSurface) {
                        WearMouseSurface.MEDIA -> if (bezelActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.ViewCarousel
                        WearMouseSurface.SLIDES -> if (bezelActive) Icons.Filled.Slideshow else Icons.Filled.ViewCarousel
                        else -> if (bezelActive) Icons.Filled.Mouse else Icons.Filled.ViewCarousel
                    }
                    val bezelLabel = when (mouseSurface) {
                        WearMouseSurface.MEDIA -> if (bezelActive) "Vol" else "Tabs"
                        WearMouseSurface.SLIDES -> if (bezelActive) "Slides" else "Tabs"
                        else -> if (bezelActive) "Wheel" else if (mouseSurface == WearMouseSurface.AIR_MOUSE) "Page" else "Tabs"
                    }
                    val bezelAccent = when (mouseSurface) {
                        WearMouseSurface.SLIDES -> Color(0xFFF8A8BC)
                        else -> SignalCyan
                    }
                    val bezelTestTag = when (mouseSurface) {
                        WearMouseSurface.MEDIA -> "wear_media_bezel_mode_toggle"
                        WearMouseSurface.SLIDES -> "wear_slides_bezel_mode_toggle"
                        else -> "wear_mouse_bezel_mode_toggle"
                    }
                    val toggleBezel: () -> Unit = {
                        rotaryAccumPx = 0f
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (mouseSurface) {
                            WearMouseSurface.MEDIA -> {
                                remoteBezelControlsVolume = !remoteBezelControlsVolume
                                feedbackText = if (remoteBezelControlsVolume) "Bezel: Volume" else "Bezel: Tabs"
                            }
                            WearMouseSurface.SLIDES -> {
                                slidesBezelControlsSlides = !slidesBezelControlsSlides
                                feedbackText = if (slidesBezelControlsSlides) "Bezel: Slides" else "Bezel: Tabs"
                            }
                            else -> {
                                mouseBezelScrollsWheel = !mouseBezelScrollsWheel
                                feedbackText = if (mouseBezelScrollsWheel) "Bezel: Wheel" else if (mouseSurface == WearMouseSurface.AIR_MOUSE) "Bezel: Page" else "Bezel: Tabs"
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dockHeight)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(x = -dockSideOffset)
                        ) {
                            WearCircleKeyButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "Back to selector",
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    airMouseActive = false
                                    mouseSurface = WearMouseSurface.PICKER
                                    feedbackText = null
                                },
                                testTag = "wear_mouse_back_to_picker"
                            )
                        }
                        Surface(
                            onClick = toggleBezel,
                            shape = CircleShape,
                            color = if (bezelActive) bezelAccent.copy(alpha = 0.22f) else Color(0xFF1C1E23),
                            border = BorderStroke(1.2.dp, if (bezelActive) bezelAccent else Color(0xFF3E424D)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .size(48.dp)
                                .testTag(bezelTestTag)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = bezelIcon,
                                    contentDescription = "Bezel mode: $bezelLabel",
                                    tint = if (bezelActive) bezelAccent else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(x = dockSideOffset)
                        ) {
                            when (mouseSurface) {
                                WearMouseSurface.TOUCHPAD, WearMouseSurface.SLIDES -> {
                                    WearCircleKeyButton(
                                        icon = Icons.Filled.ScreenRotation,
                                        label = "Switch to Air Mouse",
                                        tint = MeshEmerald,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            airMouseActive = true
                                            mouseSurface = WearMouseSurface.AIR_MOUSE
                                            feedbackText = "Tilt wrist to aim"
                                        },
                                        testTag = if (mouseSurface == WearMouseSurface.SLIDES) "wear_slides_switch_air_mouse" else "wear_switch_to_air_mouse"
                                    )
                                }
                                else -> {
                                    WearCircleKeyButton(
                                        icon = Icons.Filled.TouchApp,
                                        label = "Switch to Touchpad",
                                        tint = SignalCyan,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            airMouseActive = false
                                            mouseSurface = WearMouseSurface.TOUCHPAD
                                            feedbackText = null
                                        },
                                        testTag = if (mouseSurface == WearMouseSurface.MEDIA) "wear_media_switch_touchpad" else "wear_switch_to_touchpad"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = airMouseAmoled && inActiveAirMouse,
                enter = fadeIn(animationSpec = tween(durationMillis = 380)),
                exit = fadeOut(animationSpec = tween(durationMillis = 180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                airMouseAmoled = false
                                airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        )
                        .testTag("wear_air_mouse_amoled_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPinchHeld) TelemetryAmber.copy(alpha = 0.55f)
                                    else MeshEmerald.copy(alpha = 0.35f)
                                )
                        )
                        Text(
                            text = if (isPinchHeld) "HOLDING LEFT" else "AIR MOUSE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.28f),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Tap to wake",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.16f)
                        )
                    }
                }
            }
        }
    }

    if (isPreviewMode) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.96f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val watchDiameter = minOf(maxWidth - 16.dp, maxHeight - 130.dp, 360.dp).coerceAtLeast(240.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Watch, contentDescription = null, tint = SignalCyan)
                    Text(
                        text = "Wear OS Remote Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    if (onExitPreview != null) {
                        IconButton(
                            onClick = onExitPreview,
                            modifier = Modifier.testTag("close_wear_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Wear OS preview",
                                tint = Color.White
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black,
                    border = BorderStroke(4.dp, Color(0xFF3B3E48)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(watchDiameter)
                        .clip(CircleShape)
                ) {
                    WatchFaceContent()
                }

                Text(
                    text = "Bluetooth HID + Air Mouse Gyro + Double-Touch Fingertips Left-Click.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        WatchFaceContent()
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun WearTouchpadMini(
    onMove: (dx: Int, dy: Int) -> Unit,
    onScroll: (wheel: Int) -> Unit,
    onTapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestMove by rememberUpdatedState(onMove)
    val latestScroll by rememberUpdatedState(onScroll)
    val latestTap by rememberUpdatedState(onTapClick)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141519),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .testTag("wear_touchpad_surface")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle center guide (left 78% pointer zone)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(end = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "TOUCHPAD",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Subtle right-edge scroll indicator strip (right 22% scroll zone)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(24.dp)
                    .background(SignalCyan.copy(alpha = 0.08f))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
            }
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        var lastX = 0f
                        var lastY = 0f
                        var remX = 0f
                        var remY = 0f
                        var scrollRemY = 0f
                        var isEdgeScroll = false
                        var downTime = 0L
                        var totalTravelSq = 0f
                        val tapSlopSq = 18f * 18f
                        setOnTouchListener { v, event ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    lastX = event.x
                                    lastY = event.y
                                    remX = 0f
                                    remY = 0f
                                    scrollRemY = 0f
                                    isEdgeScroll = v.width > 0 && event.x >= v.width * 0.78f
                                    downTime = event.eventTime
                                    totalTravelSq = 0f
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    val dxRaw = event.x - lastX
                                    val dyRaw = event.y - lastY
                                    totalTravelSq += dxRaw * dxRaw + dyRaw * dyRaw
                                    lastX = event.x
                                    lastY = event.y
                                    if (isEdgeScroll) {
                                        scrollRemY += dyRaw
                                        val stepPx = 18f
                                        val ticks = (scrollRemY / stepPx).toInt()
                                        if (ticks != 0) {
                                            scrollRemY -= ticks * stepPx
                                            latestScroll((-ticks).coerceIn(-6, 6))
                                        }
                                    } else {
                                        remX += dxRaw * 1.6f
                                        remY += dyRaw * 1.6f
                                        val dx = remX.roundToInt().coerceIn(-127, 127)
                                        val dy = remY.roundToInt().coerceIn(-127, 127)
                                        if (dx != 0 || dy != 0) {
                                            remX -= dx
                                            remY -= dy
                                            latestMove(dx, dy)
                                        }
                                    }
                                }
                                MotionEvent.ACTION_UP -> {
                                    if (!isEdgeScroll && event.eventTime - downTime < 220L && totalTravelSq < tapSlopSq) {
                                        latestTap()
                                    }
                                    isEdgeScroll = false
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    isEdgeScroll = false
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun WearPillButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WearCircleKeyButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xFF252830),
        border = BorderStroke(1.dp, Color(0xFF3E424D)),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WearSurfaceSelectCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF17181C),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WearCompactModeTile(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF17181C),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WearImpulseMeter(levelProvider: () -> Float) {
    val level = levelProvider().coerceIn(0.04f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Color(0xFF2E313B))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(level)
                .fillMaxHeight()
                .background(if (level > 0.72f) MeshEmerald else SignalCyan)
        )
    }
}
