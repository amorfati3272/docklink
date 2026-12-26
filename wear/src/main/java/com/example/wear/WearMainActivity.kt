package com.example.wear

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.integrations.WakeOnLanClient
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportType
import com.example.core.wear.AirMouseSensorController
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.WatchQuickShortcut
import com.example.data.DockSettings
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

class WearMainActivity : ComponentActivity() {

    private var requestedSurface by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedSurface = intent?.getStringExtra("wear_surface")
        val wearApp = application as DockLinkWearApplication
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = WearConsolePalette.SignalCyan,
                    secondary = WearConsolePalette.MeshEmerald,
                    background = Color.Black,
                    surface = WearConsolePalette.CardBg,
                    onPrimary = WearConsolePalette.ObsidianBg,
                    onBackground = Color(0xFFF2F6FA),
                    onSurface = Color(0xFFF2F6FA)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    WearStandaloneConsole(wearApp = wearApp, surfaceExtra = requestedSurface)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val surface = intent.getStringExtra("wear_surface")
        if (!surface.isNullOrBlank()) requestedSurface = surface
    }
}

@Composable
private fun WearStandaloneConsole(wearApp: DockLinkWearApplication, surfaceExtra: String?) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by wearApp.preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = DockSettings())
    val hidState by wearApp.bluetoothHid.state.collectAsStateWithLifecycle()
    val transportState by wearApp.linkTransportRouter.state.collectAsStateWithLifecycle()
    val powerBudgetState by wearApp.powerBudgetManager.state.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(resolveInitialWearTab(surfaceExtra)) }
    var dockSurface by remember { mutableStateOf(resolveInitialDockSurface(surfaceExtra)) }
    var linkCategory by remember { mutableStateOf(WearPhoneLinkCategory.ALL) }
    var settingsSection by remember { mutableStateOf(resolveInitialSettingsSection(surfaceExtra)) }
    var linkState by remember { mutableStateOf(DeviceLinkState()) }
    var isWatchResumed by remember { mutableStateOf(true) }
    var feedbackText by remember { mutableStateOf<String?>(null) }

    var airMouseActive by remember { mutableStateOf(dockSurface == WearDockSurface.AIR_MOUSE) }
    var airMouseSpeedLevel by remember { mutableIntStateOf(1) }
    var pinchClickEnabled by remember { mutableStateOf(true) }
    var pinchMode by remember { mutableStateOf(PinchGestureMode.SINGLE_CLICK_DOUBLE_HOLD) }
    var pinchClickCount by remember { mutableIntStateOf(0) }
    var isPinchHeld by remember { mutableStateOf(false) }
    var impulseLevel by remember { mutableFloatStateOf(0f) }

    var mouseBezelScrollsWheel by remember { mutableStateOf(true) }
    var mediaBezelControlsVolume by remember { mutableStateOf(true) }
    var slidesBezelControlsSlides by remember { mutableStateOf(true) }
    var rotaryAccumPx by remember { mutableFloatStateOf(0f) }
    var autoReconnectAttempted by remember { mutableStateOf(false) }
    var airMouseAmoled by remember { mutableStateOf(false) }
    val airMouseLastTouchMs = remember { LongArray(1) { SystemClock.uptimeMillis() } }

    fun checkBtPerms(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
    } else true

    var hasBtPerms by remember { mutableStateOf(checkBtPerms()) }
    val btPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (res[Manifest.permission.BLUETOOTH_CONNECT] == true || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) &&
                (res[Manifest.permission.BLUETOOTH_ADVERTISE] == true || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED)
        } else true
        hasBtPerms = ok
        if (ok) {
            wearApp.bluetoothHid.refreshBondedHosts()
            wearApp.bluetoothHid.registerHidProfile()
            feedbackText = "BT HID Ready"
        } else {
            feedbackText = "BT Perm Denied"
        }
    }
    val discoverableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        wearApp.bluetoothHid.refreshBondedHosts()
    }

    fun enableBtHidFlow() {
        if (!hasBtPerms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE))
        } else {
            hasBtPerms = true
            wearApp.bluetoothHid.refreshBondedHosts()
            wearApp.bluetoothHid.registerHidProfile()
            feedbackText = "Enabling BT HID…"
        }
    }

    LaunchedEffect(surfaceExtra) {
        if (!surfaceExtra.isNullOrBlank()) {
            activeTab = resolveInitialWearTab(surfaceExtra)
            dockSurface = resolveInitialDockSurface(surfaceExtra)
            settingsSection = resolveInitialSettingsSection(surfaceExtra)
            airMouseActive = dockSurface == WearDockSurface.AIR_MOUSE
        }
    }

    DisposableEffect(settings.keepScreenOn) {
        val window = activity?.window
        if (settings.keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> {
                    isWatchResumed = true
                    wearApp.powerBudgetManager.setAppForeground(true)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isWatchResumed = false
                    wearApp.powerBudgetManager.setAppForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    suspend fun refreshPhoneState(full: Boolean = true) {
        if (!wearApp.linkTransportRouter.isAnyLinkConnected()) return
        linkState = linkState.copy(isRefreshing = true)
        coroutineScope {
            val pwrD = async { wearApp.deviceLinkController.fetchPowerSystemState(linkState.powerSystem) }
            val sndD = async { wearApp.deviceLinkController.fetchSoundMediaState(linkState.soundMedia) }
            val dspD = if (full) async { wearApp.deviceLinkController.fetchDisplayState(linkState.display) } else null
            val qtD = if (full) async { wearApp.deviceLinkController.fetchQuickTogglesState(linkState.quickToggles) } else null
            val pwrR = pwrD.await()
            val sndR = sndD.await()
            linkState = if (full && dspD != null && qtD != null) {
                summarizeFullWatchSync(linkState, pwrR, sndR, dspD.await(), qtD.await())
            } else {
                val ok = pwrR.isSuccess && sndR.isSuccess
                linkState.copy(
                    lastSyncedAtMs = if (ok) System.currentTimeMillis() else linkState.lastSyncedAtMs,
                    isPartialSync = pwrR.isSuccess != sndR.isSuccess,
                    lastError = if (ok) null else (pwrR.exceptionOrNull()?.message ?: sndR.exceptionOrNull()?.message),
                    powerSystem = pwrR.getOrElse { linkState.powerSystem },
                    soundMedia = sndR.getOrElse { linkState.soundMedia },
                    isRefreshing = false
                )
            }
        }
    }

    suspend fun autoConnectPhone() {
        val router = wearApp.linkTransportRouter
        router.refreshAvailability()
        if (router.isUsingDirectPeerTransport()) {
            refreshPhoneState(true)
            return
        }
        if (router.wearDataLayer.isPlayServicesAvailable()) {
            val nodes = router.wearDataLayer.refreshConnectedNodes()
            for (nodePeer in nodes) {
                if (router.connectPeer(nodePeer).isSuccess) break
            }
        }
        if (!router.isAnyLinkConnected()) router.scanForPeers() else refreshPhoneState(true)
    }

    val pendingDx = remember { AtomicInteger(0) }
    val pendingDy = remember { AtomicInteger(0) }
    val pendingWheel = remember { AtomicInteger(0) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val dx = pendingDx.getAndSet(0)
            val dy = pendingDy.getAndSet(0)
            val wheel = pendingWheel.getAndSet(0)
            if ((dx != 0 || dy != 0 || wheel != 0) && !wearApp.bluetoothHid.isConnected() && wearApp.linkTransportRouter.isAnyLinkConnected()) {
                wearApp.linkTransportRouter.sendRpc("wear_pointer_delta", JSONObject().put("dx", dx).put("dy", dy).put("wheel", wheel), 2_000L)
            }
            delay(36L)
        }
    }

    val isHidConnected = hidState.connectedHostAddress != null
    val isPhoneLinked = transportState.isDirectPeerConnected || wearApp.linkTransportRouter.isAnyLinkConnected()

    fun dispatchPointerMove(dx: Int, dy: Int, wheel: Int = 0) {
        if (dx == 0 && dy == 0 && wheel == 0) return
        if (wearApp.bluetoothHid.isConnected()) {
            wearApp.bluetoothHid.sendMouseReport(dx, dy, wheel)
        } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
            if (dx != 0) pendingDx.addAndGet(dx)
            if (dy != 0) pendingDy.addAndGet(dy)
            if (wheel != 0) pendingWheel.addAndGet(wheel)
        }
    }

    fun dispatchMouseClick(buttonBit: Int, label: String) {
        if (wearApp.bluetoothHid.isConnected()) {
            wearApp.bluetoothHid.sendMouseClick(buttonBit)
            feedbackText = "$label (BT HID)"
        } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
            val btn = if (buttonBit == BluetoothHidController.MOUSE_RIGHT) "right" else "left"
            scope.launch { wearApp.linkTransportRouter.sendRpc("wear_mouse_click", JSONObject().put("button", btn), 2_000L) }
            feedbackText = label
        } else {
            feedbackText = if (!hasBtPerms) "Grant BT or Link Phone" else "Connect BT HID or Phone"
        }
    }

    fun sendMediaOrKey(keyCode: Int, label: String, hidConsumerUsage: Int?, linkMediaAction: String?) {
        if (wearApp.bluetoothHid.isConnected() && hidConsumerUsage != null) {
            wearApp.bluetoothHid.sendConsumerKey(hidConsumerUsage)
            feedbackText = "$label (BT HID)"
        } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
            scope.launch {
                if (!linkMediaAction.isNullOrBlank()) {
                    when (linkMediaAction) {
                        "vol_up" -> {
                            val vs = linkState.soundMedia.volumes[VolumeStreamType.MEDIA]
                            val max = (vs?.max ?: 15).coerceAtLeast(1)
                            wearApp.deviceLinkController.setVolume(VolumeStreamType.MEDIA, ((vs?.current ?: 7) + 1).coerceAtMost(max), max)
                            refreshPhoneState(false)
                        }
                        "vol_down" -> {
                            val vs = linkState.soundMedia.volumes[VolumeStreamType.MEDIA]
                            val max = (vs?.max ?: 15).coerceAtLeast(1)
                            wearApp.deviceLinkController.setVolume(VolumeStreamType.MEDIA, ((vs?.current ?: 7) - 1).coerceAtLeast(0), max)
                            refreshPhoneState(false)
                        }
                        else -> wearApp.deviceLinkController.sendMediaAction(linkMediaAction)
                    }
                } else {
                    wearApp.linkTransportRouter.sendRpc("wear_key_event", JSONObject().put("keyCode", keyCode), 2_500L)
                }
            }
            feedbackText = label
        } else {
            feedbackText = "Connect BT HID or Phone"
        }
    }

    fun sendWakePc(mac: String, broadcastIp: String, port: Int) {
        if (mac.isBlank()) {
            feedbackText = "Set PC MAC first"
            return
        }
        scope.launch {
            val direct = WakeOnLanClient.sendMagicPacket(mac, broadcastIp, port)
            if (direct.isSuccess) {
                feedbackText = "Wake packet sent"
            } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
                val relayed = wearApp.deviceLinkController.wakePc(mac, broadcastIp, port)
                feedbackText = if (relayed.isSuccess) "Wake sent via Phone" else "Wake PC failed"
            } else {
                feedbackText = "Wake PC failed"
            }
        }
    }

    fun executeQuickShortcut(shortcut: WatchQuickShortcut) {
        scope.launch {
            when (shortcut) {
                WatchQuickShortcut.WIFI -> wearApp.deviceLinkController.setQuickToggle("wifi", !linkState.quickToggles.wifiEnabled)
                WatchQuickShortcut.BLUETOOTH -> wearApp.deviceLinkController.setQuickToggle("bt", !linkState.quickToggles.bluetoothEnabled)
                WatchQuickShortcut.MOBILE_DATA -> wearApp.deviceLinkController.setQuickToggle("mobile_data", !linkState.quickToggles.mobileDataEnabled)
                WatchQuickShortcut.FLASHLIGHT -> wearApp.deviceLinkController.setQuickToggle("flashlight", !linkState.quickToggles.flashlightEnabled)
                WatchQuickShortcut.TETHER -> wearApp.deviceLinkController.setQuickToggle("tether", !linkState.quickToggles.tetherEnabled)
                WatchQuickShortcut.RING_MODE -> {
                    val next = when (linkState.soundMedia.ringerMode) {
                        RingerMode.NORMAL -> RingerMode.VIBRATE
                        RingerMode.VIBRATE -> RingerMode.SILENT
                        RingerMode.SILENT -> RingerMode.NORMAL
                    }
                    wearApp.deviceLinkController.setRingerMode(next)
                }
                WatchQuickShortcut.DND -> wearApp.deviceLinkController.setDndMode(if (linkState.soundMedia.dndMode == DndMode.OFF) DndMode.PRIORITY else DndMode.OFF)
                WatchQuickShortcut.DARK_MODE -> wearApp.deviceLinkController.setDarkMode(if (linkState.display.darkMode == DarkModeState.YES) DarkModeState.NO else DarkModeState.YES)
                WatchQuickShortcut.BATTERY_SAVER -> wearApp.deviceLinkController.setBatterySaver(!linkState.powerSystem.batterySaverEnabled)
                WatchQuickShortcut.AUTO_ROTATE -> wearApp.deviceLinkController.setAutoRotation(!linkState.display.autoRotation)
                WatchQuickShortcut.NIGHT_LIGHT -> wearApp.deviceLinkController.setNightLight(!linkState.display.nightLightEnabled)
                WatchQuickShortcut.KEEP_AWAKE -> wearApp.deviceLinkController.setKeepScreenAwake(!linkState.display.keepScreenAwake)
                WatchQuickShortcut.FIND_PHONE -> if (linkState.soundMedia.isFindingDevice) wearApp.deviceLinkController.stopFindDeviceAlert() else wearApp.deviceLinkController.triggerFindDevicePulse(7, 15)
                WatchQuickShortcut.MEDIA_PLAY_PAUSE -> wearApp.deviceLinkController.sendMediaAction("play_pause")
                WatchQuickShortcut.VOL_UP -> sendMediaOrKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP, "vol_up")
                WatchQuickShortcut.VOL_DOWN -> sendMediaOrKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN, "vol_down")
                WatchQuickShortcut.WAKE_PC -> sendWakePc(settings.homePcMacAddress, settings.homePcBroadcastIp, settings.homePcWolPort)
                WatchQuickShortcut.STREAM_TOGGLE -> {
                    activeTab = WearPaneTab.DOCK
                    dockSurface = WearDockSurface.TOUCHPAD
                }
            }
            refreshPhoneState(true)
            DockLinkWatchTileService.requestTileUpdate(context)
        }
    }

    val latestMove by rememberUpdatedState(::dispatchPointerMove)
    val latestClick by rememberUpdatedState(::dispatchMouseClick)
    val latestIsHid by rememberUpdatedState(isHidConnected)
    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy -> latestMove(dx, dy, 0) },
            onDoublePinchClick = {
                pinchClickCount += 1
                latestClick(BluetoothHidController.MOUSE_LEFT, "Pinch Click")
            },
            onLeftButtonHoldChanged = { held ->
                isPinchHeld = held
                pinchClickCount += 1
                if (latestIsHid) wearApp.bluetoothHid.setMouseButton(BluetoothHidController.MOUSE_LEFT, held)
                feedbackText = if (held) "Hold L-Down" else "Hold Released"
            },
            onImpulseLevel = { impulseLevel = it }
        )
    }

    DisposableEffect(Unit) {
        wearApp.bluetoothHid.startMonitoring()
        if (hasBtPerms) wearApp.bluetoothHid.refreshBondedHosts()
        onDispose {
            sensorController.stop()
            wearApp.bluetoothHid.stopMonitoring()
        }
    }

    LaunchedEffect(Unit) {
        wearApp.linkTransportRouter.setHostServerEnabled(settings.linkHostServerEnabled)
        wearApp.linkTransportRouter.selectTransport(LinkTransportType.fromId(settings.lastLinkTransportId))
        wearApp.powerBudgetManager.setUserPowerMode(settings.batteryPowerMode)
        if (settings.autoConnectLinkPeer) autoConnectPhone()
    }

    LaunchedEffect(hidState.isRegistered, settings.autoReconnectHidOnResume, settings.lastHidHostAddress) {
        if (settings.autoReconnectHidOnResume && !autoReconnectAttempted && hidState.isRegistered && hidState.connectedHostAddress == null && settings.lastHidHostAddress.isNotBlank()) {
            autoReconnectAttempted = true
            wearApp.bluetoothHid.connectHost(settings.lastHidHostAddress)
        }
    }

    LaunchedEffect(activeTab, dockSurface, airMouseActive, airMouseSpeedLevel, pinchClickEnabled, pinchMode, airMouseAmoled) {
        sensorController.airMouseEnabled = airMouseActive
        sensorController.pointerSensitivity = when (airMouseSpeedLevel) { 0 -> 9f; 2 -> 21f; else -> 14f }
        sensorController.pinchClickEnabled = pinchClickEnabled
        sensorController.impulseMeterEnabled = activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.AIR_MOUSE && pinchClickEnabled && !airMouseAmoled
        sensorController.setPinchMode(pinchMode)
    }

    DisposableEffect(isWatchResumed, activeTab, dockSurface, airMouseActive, pinchClickEnabled) {
        val listen = isWatchResumed && activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.AIR_MOUSE && (airMouseActive || pinchClickEnabled)
        if (listen) sensorController.start() else { sensorController.stop(); impulseLevel = 0f; isPinchHeld = false }
        onDispose { sensorController.stop(); isPinchHeld = false }
    }

    val inActiveAirMouse = activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.AIR_MOUSE && airMouseActive
    LaunchedEffect(inActiveAirMouse, isWatchResumed) {
        if (!inActiveAirMouse || !isWatchResumed) { airMouseAmoled = false; return@LaunchedEffect }
        airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
        while (isActive) {
            if (airMouseAmoled) delay(2_000L) else {
                val rem = (10_000L - (SystemClock.uptimeMillis() - airMouseLastTouchMs[0])).coerceAtLeast(0L)
                if (rem == 0L) airMouseAmoled = true else delay(rem)
            }
        }
    }

    BackHandler(enabled = activeTab == WearPaneTab.DOCK && dockSurface != WearDockSurface.PICKER) {
        if (airMouseAmoled) {
            airMouseAmoled = false
            airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
        } else {
            airMouseActive = false
            dockSurface = WearDockSurface.PICKER
            feedbackText = null
        }
    }

    LaunchedEffect(activeTab, isWatchResumed, isPhoneLinked) {
        if (isWatchResumed && (activeTab == WearPaneTab.LINK || (activeTab == WearPaneTab.SETTINGS && settingsSection == WearSettingsSection.TILE))) {
            if (isPhoneLinked) refreshPhoneState(true) else autoConnectPhone()
        }
    }

    LaunchedEffect(feedbackText) {
        val cur = feedbackText ?: return@LaunchedEffect
        delay(2_200L)
        if (feedbackText == cur) feedbackText = null
    }

    var clockText by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    LaunchedEffect(airMouseAmoled, isWatchResumed) {
        if (airMouseAmoled || !isWatchResumed) return@LaunchedEffect
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            val now = System.currentTimeMillis()
            clockText = fmt.format(Date(now))
            delay((60_000L - (now % 60_000L)).coerceAtLeast(1_000L) + 150L)
        }
    }

    val isRound = LocalConfiguration.current.isScreenRound
    val airListState = rememberLazyListState()
    val linkListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(activeTab, dockSurface, linkCategory, settingsSection) {
        airListState.scrollToItem(0); linkListState.scrollToItem(0); settingsListState.scrollToItem(0)
        rotaryAccumPx = 0f; airMouseAmoled = false; airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
        runCatching { focusRequester.requestFocus() }
    }

    val statusLabel = feedbackText?.takeIf { it.isNotBlank() } ?: when {
        isHidConnected -> "BT: ${hidState.connectedHostName?.take(8) ?: "HID"}"
        isPhoneLinked -> transportState.connectedPeer?.transport?.badgeTag ?: "LINK"
        else -> "DOCKLINK"
    }
    val isDockSub = activeTab == WearPaneTab.DOCK && dockSurface != WearDockSurface.PICKER

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .testTag("wear_standalone_root")
            .pointerInput(inActiveAirMouse) {
                if (!inActiveAirMouse) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
                    }
                }
            }
            .onKeyEvent { ev ->
                val c = ev.nativeKeyEvent.keyCode
                if (isDockSub && ev.type == KeyEventType.KeyUp && (c == AndroidKeyEvent.KEYCODE_DPAD_CENTER || c == AndroidKeyEvent.KEYCODE_ENTER)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Pinch L-Click")
                    true
                } else false
            }
            .onRotaryScrollEvent { ev ->
                val d = ev.verticalScrollPixels
                val inPtr = activeTab == WearPaneTab.DOCK && (dockSurface == WearDockSurface.TOUCHPAD || dockSurface == WearDockSurface.AIR_MOUSE)
                when {
                    inPtr && mouseBezelScrollsWheel -> {
                        rotaryAccumPx += d
                        val ticks = (rotaryAccumPx / 36f).toInt()
                        if (ticks != 0) {
                            rotaryAccumPx -= ticks * 36f
                            dispatchPointerMove(0, 0, (-ticks).coerceIn(-6, 6))
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        true
                    }
                    activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.MEDIA && mediaBezelControlsVolume -> {
                        rotaryAccumPx += d
                        val ticks = (rotaryAccumPx / 42f).toInt()
                        if (ticks != 0) {
                            rotaryAccumPx -= ticks * 42f
                            if (ticks < 0) sendMediaOrKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP, "vol_up")
                            else sendMediaOrKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN, "vol_down")
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        true
                    }
                    activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.SLIDES && slidesBezelControlsSlides -> {
                        rotaryAccumPx += d
                        val ticks = (rotaryAccumPx / 48f).toInt()
                        if (ticks != 0) {
                            rotaryAccumPx -= ticks * 48f
                            val next = ticks < 0
                            if (isHidConnected) wearApp.bluetoothHid.sendKeyTap(if (next) HidKeyMap.KEY_RIGHT else HidKeyMap.KEY_LEFT, 0)
                            else sendMediaOrKey(if (next) 22 else 21, if (next) "Next Slide" else "Prev Slide", null, null)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        true
                    }
                    activeTab == WearPaneTab.DOCK && dockSurface == WearDockSurface.AIR_MOUSE && !mouseBezelScrollsWheel -> {
                        if (d != 0f) airListState.dispatchRawDelta(d); true
                    }
                    activeTab == WearPaneTab.LINK -> { if (d != 0f) linkListState.dispatchRawDelta(d); true }
                    activeTab == WearPaneTab.SETTINGS -> { if (d != 0f) settingsListState.dispatchRawDelta(d); true }
                    else -> {
                        rotaryAccumPx += d
                        val step = when { rotaryAccumPx <= -48f -> 1; rotaryAccumPx >= 48f -> -1; else -> 0 }
                        if (step != 0) {
                            rotaryAccumPx = 0f
                            val tabs = WearPaneTab.entries
                            val next = (activeTab.ordinal + step).coerceIn(0, tabs.lastIndex)
                            if (next != activeTab.ordinal) { airMouseActive = false; activeTab = tabs[next] }
                        }
                        true
                    }
                }
            }
    ) {
        val diameter = minOf(maxWidth, maxHeight)
        val topPad = if (isRound) (diameter * 0.045f).coerceIn(8.dp, 15.dp) else 6.dp
        val bottomPad = if (isRound) (diameter * 0.032f).coerceIn(6.dp, 11.dp) else 6.dp
        val arcLift = if (isRound) (if (diameter < 240.dp) 15.dp else 11.dp) else 0.dp
        val dockHeight = 48.dp + arcLift
        val dockSideOffset = if (isRound) (diameter * 0.242f).coerceIn(48.dp, 64.dp) else 56.dp
        val headerMaxWidth = if (isRound) diameter * 0.62f else maxWidth - 18.dp
        val bodyMaxWidth = if (isRound) diameter * 0.80f else maxWidth - 18.dp
        val middlePadV = if (diameter < 240.dp) 3.dp else 5.dp
        val estMiddleH = (maxHeight - topPad - bottomPad - 20.dp - dockHeight - middlePadV * 2).coerceAtLeast(94.dp)
        val isTightWatch = estMiddleH < 120.dp
        val bodyGap = if (estMiddleH < 110.dp) 3.dp else if (isTightWatch) 5.dp else 7.dp
        val pickerTileHeight = if (isTightWatch) 48.dp else 58.dp
        val primaryCircleSize = if (isTightWatch) 48.dp else 54.dp
        val activeAccent = WearConsolePalette.accentFor(activeTab, dockSurface)

        // Subtle OLED-safe radial top glow that adapts to active tab/surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to activeAccent.copy(alpha = 0.14f),
                        0.32f to Color.Black,
                        1f to Color.Black
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(top = topPad, bottom = bottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = WearConsolePalette.CardBg.copy(alpha = 0.9f),
                border = BorderStroke(
                    0.8.dp,
                    if (feedbackText != null) WearConsolePalette.SignalCyan.copy(alpha = 0.55f)
                    else WearConsolePalette.CardBorder.copy(alpha = 0.7f)
                ),
                modifier = Modifier.widthIn(max = headerMaxWidth)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    if (settings.wearShowClockHeader) {
                        Text(
                            text = clockText,
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.testTag("wear_clock_text")
                        )
                        val battPct = linkState.powerSystem.batteryPercent.takeIf { it in 0..100 }
                        if (battPct != null) {
                            val bolt = if (linkState.powerSystem.isCharging) "⚡" else ""
                            Text(
                                text = "$bolt$battPct%",
                                style = WearConsolePalette.MonoStyle,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (battPct <= 20) WearConsolePalette.AlertCoral else WearConsolePalette.MeshEmerald,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isHidConnected || isPhoneLinked) WearConsolePalette.MeshEmerald else WearConsolePalette.TelemetryAmber)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = if (feedbackText != null) FontWeight.Bold else FontWeight.Medium,
                        color = if (feedbackText != null) WearConsolePalette.SignalCyan else WearConsolePalette.SubText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = middlePadV),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(110)) },
                    label = "wear_tab_content"
                ) { tab ->
                    when (tab) {
                        WearPaneTab.DOCK -> WearDockInputPanes(
                            surface = dockSurface, onSelectSurface = { dockSurface = it },
                            bodyMaxWidth = bodyMaxWidth, bodyGap = bodyGap, pickerTileHeight = pickerTileHeight, primaryCircleSize = primaryCircleSize,
                            isTightWatch = isTightWatch, isHidConnected = isHidConnected, listState = airListState,
                            airMouseActive = airMouseActive, onSetAirMouseActive = { airMouseActive = it },
                            airMouseSpeedLevel = airMouseSpeedLevel, onCycleAirMouseSpeed = {
                                airMouseSpeedLevel = (airMouseSpeedLevel + 1) % 3
                                feedbackText = when (airMouseSpeedLevel) { 0 -> "Speed: Slow"; 2 -> "Speed: Fast"; else -> "Speed: Norm" }
                            },
                            pinchClickEnabled = pinchClickEnabled,
                            onTogglePinchOrReleaseHold = { if (isPinchHeld) { sensorController.forceReleaseHold(); isPinchHeld = false } else pinchClickEnabled = !pinchClickEnabled },
                            pinchMode = pinchMode, onSelectPinchMode = { pinchMode = it; feedbackText = it.shortLabel },
                            pinchClickCount = pinchClickCount, isPinchHeld = isPinchHeld, impulseLevelProvider = { impulseLevel },
                            haptics = haptics, onFeedback = { feedbackText = it },
                            onSendMediaOrKey = ::sendMediaOrKey, onHidKeyTap = { u, m -> wearApp.bluetoothHid.sendKeyTap(u, m) },
                            onDispatchPointerMove = ::dispatchPointerMove, onDispatchMouseClick = ::dispatchMouseClick,
                            onRecenterAirMouse = { sensorController.recenter(); feedbackText = "Gyro centered" }
                        )

                        WearPaneTab.LINK -> LazyColumn(
                            state = linkListState,
                            modifier = Modifier.widthIn(max = bodyMaxWidth).fillMaxHeight().testTag("wear_link_lazy_column"),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            wearStandalonePhoneLinkItems(
                                filter = linkCategory, onSelectFilter = { linkCategory = it },
                                deviceLinkState = linkState, linkTransportState = transportState,
                                haptics = haptics, onFeedback = { feedbackText = it },
                                onConnectOrSync = { scope.launch { if (isPhoneLinked) refreshPhoneState(true) else autoConnectPhone() } },
                                onStopScan = { wearApp.linkTransportRouter.stopDiscovery() },
                                onConnectPeer = { peer: DiscoveredLinkPeer ->
                                    scope.launch {
                                        wearApp.linkTransportRouter.connectPeer(peer)
                                            .onSuccess {
                                                feedbackText = "Linked ${peer.name}"
                                                refreshPhoneState(true)
                                            }
                                            .onFailure { err ->
                                                feedbackText = err.message ?: "Link failed"
                                            }
                                    }
                                },
                                onToggleFindPhone = { scope.launch { if (linkState.soundMedia.isFindingDevice) wearApp.deviceLinkController.stopFindDeviceAlert() else wearApp.deviceLinkController.triggerFindDevicePulse(7, 15); refreshPhoneState(false) } },
                                onMediaAction = { act -> scope.launch { wearApp.deviceLinkController.sendMediaAction(act); refreshPhoneState(false) } },
                                onSetVolume = { s, v -> scope.launch { val max = (linkState.soundMedia.volumes[s]?.max ?: 15).coerceAtLeast(1); wearApp.deviceLinkController.setVolume(s, v, max); refreshPhoneState(false) } },
                                onSetRingerMode = { m -> scope.launch { wearApp.deviceLinkController.setRingerMode(m); refreshPhoneState(false) } },
                                onSetDndMode = { m -> scope.launch { wearApp.deviceLinkController.setDndMode(m); refreshPhoneState(false) } },
                                onSetBrightness = { v -> scope.launch { wearApp.deviceLinkController.setBrightness(v); refreshPhoneState(true) } },
                                onSetAutoBrightness = { en -> scope.launch { wearApp.deviceLinkController.setAutoBrightness(en); refreshPhoneState(true) } },
                                onSetDarkMode = { m -> scope.launch { wearApp.deviceLinkController.setDarkMode(m); refreshPhoneState(true) } },
                                onSetNightLight = { en -> scope.launch { wearApp.deviceLinkController.setNightLight(en); refreshPhoneState(true) } },
                                onSetAutoRotation = { en -> scope.launch { wearApp.deviceLinkController.setAutoRotation(en); refreshPhoneState(true) } },
                                onSetExtraDim = { en -> scope.launch { wearApp.deviceLinkController.setExtraDim(en); refreshPhoneState(true) } },
                                onSetKeepScreenAwake = { en -> scope.launch { wearApp.deviceLinkController.setKeepScreenAwake(en); refreshPhoneState(true) } },
                                onSetScreenAwake = { wake -> scope.launch { wearApp.deviceLinkController.setScreenAwake(wake); refreshPhoneState(true) } },
                                onSetAod = { en -> scope.launch { wearApp.deviceLinkController.setAlwaysOnDisplay(en); refreshPhoneState(true) } },
                                onSetBatterySaver = { en -> scope.launch { wearApp.deviceLinkController.setBatterySaver(en); refreshPhoneState(true) } },
                                onToggleQuickSetting = { k, en -> scope.launch { wearApp.deviceLinkController.setQuickToggle(k, en); refreshPhoneState(true) } }
                            )
                        }

                        WearPaneTab.SETTINGS -> LazyColumn(
                            state = settingsListState,
                            modifier = Modifier.widthIn(max = bodyMaxWidth).fillMaxHeight().testTag("wear_settings_lazy_column"),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            wearStandaloneSettingsItems(
                                section = settingsSection, onSelectSection = { settingsSection = it },
                                settings = settings, deviceLinkState = linkState, linkTransportState = transportState,
                                hidState = hidState, hasBtPermissions = hasBtPerms, isHidConnected = isHidConnected,
                                powerBudgetState = powerBudgetState, airMouseSpeedLevel = airMouseSpeedLevel, pinchClickEnabled = pinchClickEnabled,
                                haptics = haptics, onFeedback = { feedbackText = it },
                                onRefreshStatus = { scope.launch { if (isPhoneLinked) refreshPhoneState(true) else autoConnectPhone() } },
                                onExecuteShortcut = ::executeQuickShortcut,
                                onSetWatchQuickCardCount = { cnt -> scope.launch { wearApp.preferences.setWatchQuickCardCount(cnt); DockLinkWatchTileService.requestTileUpdate(context) } },
                                onSetWatchQuickShortcutSlot = { slot, sc -> scope.launch { wearApp.preferences.setWatchQuickShortcutSlot(slot, sc); DockLinkWatchTileService.requestTileUpdate(context) } },
                                onResetWatchQuickShortcuts = { scope.launch { wearApp.preferences.resetWatchQuickShortcuts(); DockLinkWatchTileService.requestTileUpdate(context) } },
                                onSaveHomePcConfig = { mac, bip, port -> scope.launch { wearApp.preferences.setHomePcWolConfig(mac, bip, port) } },
                                onSendWakePc = ::sendWakePc,
                                onEnableBtHid = ::enableBtHidFlow,
                                onMakeDiscoverable = { if (!hasBtPerms) enableBtHidFlow() else discoverableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180)) },
                                onConnectHidHost = { addr -> scope.launch { if (!hidState.isRegistered) wearApp.bluetoothHid.registerHidProfile(); wearApp.bluetoothHid.connectHost(addr); wearApp.preferences.setLastHidHostAddress(addr) } },
                                onDisconnectHid = { wearApp.bluetoothHid.disconnectHost() },
                                onSetAutoReconnectHid = { en -> scope.launch { wearApp.preferences.setAutoReconnectHidOnResume(en) } },
                                onSelectLinkTransport = { t -> scope.launch { wearApp.linkTransportRouter.selectTransport(t); wearApp.preferences.setLastLinkTransportId(t.id) } },
                                onSetAutoConnectLink = { en -> scope.launch { wearApp.preferences.setAutoConnectLinkPeer(en) } },
                                onSetLinkHostServer = { en -> scope.launch { wearApp.linkTransportRouter.setHostServerEnabled(en); wearApp.preferences.setLinkHostServerEnabled(en) } },
                                onScanLinkPeers = { wearApp.linkTransportRouter.scanForPeers() },
                                onStopScanLinkPeers = { wearApp.linkTransportRouter.stopDiscovery() },
                                onConnectLinkPeer = { p ->
                                    scope.launch {
                                        wearApp.linkTransportRouter.connectPeer(p)
                                            .onSuccess {
                                                feedbackText = "Linked ${p.name}"
                                                refreshPhoneState(true)
                                            }
                                            .onFailure { err ->
                                                feedbackText = err.message ?: "Link failed"
                                            }
                                    }
                                },
                                onDisconnectLinkPeer = { wearApp.linkTransportRouter.disconnectDirectPeersOnly(includeWear = true) },
                                onSetWearShowClockHeader = { en -> scope.launch { wearApp.preferences.setWearShowClockHeader(en) } },
                                onSetKeepScreenOn = { en -> scope.launch { wearApp.preferences.setKeepScreenOn(en) } },
                                onSetBatteryPowerMode = { m -> scope.launch { wearApp.powerBudgetManager.setUserPowerMode(m); wearApp.preferences.setBatteryPowerMode(m) } },
                                onTogglePinchClick = { pinchClickEnabled = !pinchClickEnabled },
                                onCycleAirMouseSpeed = { airMouseSpeedLevel = (airMouseSpeedLevel + 1) % 3 }
                            )
                        }
                    }
                }
            }

            WearStandaloneBottomDock(
                isDockSub = isDockSub, dockHeight = dockHeight, dockSideOffset = dockSideOffset,
                activeTab = activeTab, onSelectTab = { if (it != WearPaneTab.DOCK) airMouseActive = false; activeTab = it },
                dockSurface = dockSurface, mouseBezelScrollsWheel = mouseBezelScrollsWheel,
                mediaBezelControlsVolume = mediaBezelControlsVolume, slidesBezelControlsSlides = slidesBezelControlsSlides,
                onToggleBezelMode = {
                    rotaryAccumPx = 0f
                    when (dockSurface) {
                        WearDockSurface.MEDIA -> { mediaBezelControlsVolume = !mediaBezelControlsVolume; feedbackText = if (mediaBezelControlsVolume) "Bezel: Vol" else "Bezel: Tabs" }
                        WearDockSurface.SLIDES -> { slidesBezelControlsSlides = !slidesBezelControlsSlides; feedbackText = if (slidesBezelControlsSlides) "Bezel: Slides" else "Bezel: Tabs" }
                        else -> { mouseBezelScrollsWheel = !mouseBezelScrollsWheel; feedbackText = if (mouseBezelScrollsWheel) "Bezel: Wheel" else "Bezel: Page" }
                    }
                },
                onBackToPicker = { airMouseActive = false; dockSurface = WearDockSurface.PICKER; feedbackText = null },
                onSwitchToAirMouse = { airMouseActive = true; dockSurface = WearDockSurface.AIR_MOUSE; feedbackText = "Tilt wrist to aim" },
                onSwitchToTouchpad = { airMouseActive = false; dockSurface = WearDockSurface.TOUCHPAD; feedbackText = null }
            )
        }

        AnimatedVisibility(
            visible = airMouseAmoled && inActiveAirMouse,
            enter = fadeIn(tween(380)), exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null) {
                    airMouseAmoled = false; airMouseLastTouchMs[0] = SystemClock.uptimeMillis()
                }.testTag("wear_air_mouse_amoled_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isPinchHeld) "HOLDING LEFT" else "AIR MOUSE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.28f))
                    Text("Tap to wake", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.16f))
                }
            }
        }
    }
}

@Composable
private fun WearStandaloneBottomDock(
    isDockSub: Boolean,
    dockHeight: Dp,
    dockSideOffset: Dp,
    activeTab: WearPaneTab,
    onSelectTab: (WearPaneTab) -> Unit,
    dockSurface: WearDockSurface,
    mouseBezelScrollsWheel: Boolean,
    mediaBezelControlsVolume: Boolean,
    slidesBezelControlsSlides: Boolean,
    onToggleBezelMode: () -> Unit,
    onBackToPicker: () -> Unit,
    onSwitchToAirMouse: () -> Unit,
    onSwitchToTouchpad: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().height(dockHeight)) {
        if (!isDockSub) {
            WearPaneTab.entries.forEachIndexed { idx, tab ->
                val selected = activeTab == tab
                val tabAccent = when (tab) {
                    WearPaneTab.DOCK -> WearConsolePalette.SignalCyan
                    WearPaneTab.LINK -> WearConsolePalette.MeshEmerald
                    WearPaneTab.SETTINGS -> WearConsolePalette.TelemetryAmber
                }
                val icon = when (tab) {
                    WearPaneTab.DOCK -> Icons.Filled.TouchApp
                    WearPaneTab.LINK -> Icons.Filled.PhoneAndroid
                    WearPaneTab.SETTINGS -> Icons.Filled.Tune
                }
                val mod = when (idx) {
                    0 -> Modifier.align(Alignment.TopCenter).offset(x = -dockSideOffset)
                    1 -> Modifier.align(Alignment.BottomCenter)
                    else -> Modifier.align(Alignment.TopCenter).offset(x = dockSideOffset)
                }
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = CircleShape,
                    color = if (selected) tabAccent else WearConsolePalette.CardElevated,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) tabAccent else WearConsolePalette.CardBorder
                    ),
                    modifier = mod.size(48.dp).testTag("wear_tab_${tab.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) WearConsolePalette.ObsidianBg else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            val bezelActive = when (dockSurface) {
                WearDockSurface.MEDIA -> mediaBezelControlsVolume
                WearDockSurface.SLIDES -> slidesBezelControlsSlides
                else -> mouseBezelScrollsWheel
            }
            val bezelIcon = when (dockSurface) {
                WearDockSurface.MEDIA -> if (bezelActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.ViewCarousel
                WearDockSurface.SLIDES -> if (bezelActive) Icons.Filled.Slideshow else Icons.Filled.ViewCarousel
                else -> if (bezelActive) Icons.Filled.Mouse else Icons.Filled.ViewCarousel
            }
            val bezelShort = when (dockSurface) {
                WearDockSurface.MEDIA -> if (bezelActive) "VOL" else "TAB"
                WearDockSurface.SLIDES -> if (bezelActive) "SLD" else "TAB"
                else -> if (bezelActive) "WHL" else "SCR"
            }
            Box(modifier = Modifier.align(Alignment.TopCenter).offset(x = -dockSideOffset)) {
                WearCircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", Color.White, onBackToPicker, "wear_mouse_back_to_picker")
            }
            Surface(
                onClick = onToggleBezelMode,
                shape = CircleShape,
                color = if (bezelActive) WearConsolePalette.SignalCyan.copy(alpha = 0.22f) else WearConsolePalette.CardElevated,
                border = BorderStroke(1.2.dp, if (bezelActive) WearConsolePalette.SignalCyan else WearConsolePalette.CardBorder),
                modifier = Modifier.align(Alignment.BottomCenter).size(48.dp).testTag("wear_bezel_mode_toggle")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = bezelIcon,
                        contentDescription = "Toggle bezel mode",
                        tint = if (bezelActive) WearConsolePalette.SignalCyan else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bezelShort,
                        style = WearConsolePalette.MonoStyle,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (bezelActive) WearConsolePalette.SignalCyan else WearConsolePalette.SubText,
                        maxLines = 1
                    )
                }
            }
            Box(modifier = Modifier.align(Alignment.TopCenter).offset(x = dockSideOffset)) {
                val toAir = dockSurface == WearDockSurface.TOUCHPAD || dockSurface == WearDockSurface.SLIDES
                WearCircleIconButton(
                    icon = if (toAir) Icons.Filled.ScreenRotation else Icons.Filled.TouchApp,
                    label = if (toAir) "Air Mouse" else "Touchpad",
                    tint = if (toAir) WearConsolePalette.MeshEmerald else WearConsolePalette.SignalCyan,
                    onClick = if (toAir) onSwitchToAirMouse else onSwitchToTouchpad,
                    testTag = if (toAir) "wear_switch_to_air_mouse" else "wear_switch_to_touchpad"
                )
            }
        }
    }
}
