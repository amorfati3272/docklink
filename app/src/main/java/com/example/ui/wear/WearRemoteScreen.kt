package com.example.ui.wear

import android.annotation.SuppressLint
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import com.example.core.model.AdbConnectionState
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.core.wear.AirMouseSensorController
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.SensorTelemetrySample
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
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class WearTab(val label: String, val icon: ImageVector) {
    MOUSE("Mouse", Icons.Filled.Mouse),
    MODES("Modes", Icons.Filled.Tune),
    REMOTE("Remote", Icons.Filled.Gamepad),
    SETUP("Link", Icons.Filled.Settings)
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
    onSelectLocalMode: (RemoteMode) -> Unit,
    onStartLocalStream: () -> Unit,
    onStopLocalStream: () -> Unit,
    onSendLocalKey: (Int) -> Unit,
    onSendLocalTap: (Float, Float) -> Unit,
    onLaunchLocalShortcut: (String) -> Unit,
    onSaveWatchHubEndpoint: (String, Int, String) -> Unit,
    onExitPreview: (() -> Unit)? = null
) {
    if (isPreviewMode && onExitPreview != null) {
        BackHandler(onBack = onExitPreview)
    }

    val context = LocalContext.current
    val wearHubClient = remember { WearHubClient() }
    val scope = rememberCoroutineScope()
    val hasRemoteHub = settings.watchHubHost.isNotBlank() && settings.watchHubPin.isNotBlank()
    val isHidConnected = hidState.connectedHostName != null

    var remoteSnapshot by remember { mutableStateOf<WearHubSnapshot?>(null) }
    var hubConnected by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableStateOf(WearTab.MOUSE) }

    // WearMouse Air Mouse + Double-Touch / Pinch & Hold + Raw Sensor Lab state
    var airMouseActive by remember { mutableStateOf(false) }
    var pinchClickEnabled by remember { mutableStateOf(true) }
    var pinchMode by remember { mutableStateOf(PinchGestureMode.DOUBLE_PINCH_CLICK) }
    var thresholdMs2 by remember { mutableFloatStateOf(2.8f) }
    var impulseLevel by remember { mutableFloatStateOf(0f) }
    var pinchClickCount by remember { mutableIntStateOf(0) }
    var isPinchHeld by remember { mutableStateOf(false) }
    var showRawSensors by remember { mutableStateOf(false) }
    val sensorSamples = remember { mutableStateListOf<SensorTelemetrySample>() }
    var latestSample by remember { mutableStateOf(SensorTelemetrySample()) }
    var peakAccel by remember { mutableFloatStateOf(0f) }
    var lastHubMoveMs by remember { mutableStateOf(0L) }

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
                latestDispatchClick(BluetoothHidController.MOUSE_LEFT, "Double-Pinch L-Click")
            },
            onLeftButtonHoldChanged = { held ->
                isPinchHeld = held
                pinchClickCount += 1
                if (latestIsHidConnected) {
                    latestSetHidButton(BluetoothHidController.MOUSE_LEFT, held)
                }
                feedbackText = if (held) "Pinch HOLD: L-Down" else "Pinch HOLD: Released"
            },
            onImpulseLevel = { lvl -> impulseLevel = lvl },
            onTelemetrySample = { sample ->
                latestSample = sample
                if (sample.linMag > peakAccel) peakAccel = sample.linMag
                sensorSamples.add(sample)
                if (sensorSamples.size > 60) sensorSamples.removeAt(0)
            }
        )
    }

    LaunchedEffect(airMouseActive, pinchClickEnabled, pinchMode, thresholdMs2) {
        sensorController.airMouseEnabled = airMouseActive
        sensorController.pinchClickEnabled = pinchClickEnabled
        sensorController.setPinchMode(pinchMode)
        sensorController.setThresholdMs2(thresholdMs2)
    }

    DisposableEffect(activeTab, airMouseActive, pinchClickEnabled, showRawSensors) {
        val shouldListen = activeTab == WearTab.MOUSE && (airMouseActive || pinchClickEnabled || showRawSensors)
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

    // Live Wear OS clock
    var clockText by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    LaunchedEffect(Unit) {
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
        val horizontalSafePadding = if (isRoundDisplay) 16.dp else 10.dp
        val verticalTopPadding = if (isRoundDisplay) 14.dp else 8.dp
        val verticalBottomPadding = if (isRoundDisplay) 32.dp else 14.dp

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
            contentPadding = PaddingValues(
                start = horizontalSafePadding,
                end = horizontalSafePadding,
                top = verticalTopPadding,
                bottom = verticalBottomPadding
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Top Clock & Active Link Dot
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = clockText,
                        style = MonoTextStyle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.testTag("wear_clock_text")
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isHidConnected -> MeshEmerald
                                        hasRemoteHub && hubConnected -> SignalCyan
                                        hasRemoteHub && !hubConnected -> AlertCoral
                                        adbState == AdbConnectionState.CONNECTED -> SignalCyan
                                        else -> TelemetryAmber
                                    }
                                )
                        )
                        Text(
                            text = when {
                                isHidConnected -> "BT: ${hidState.connectedHostName?.take(12)}"
                                hasRemoteHub && hubConnected -> "HUB LIVE"
                                hasRemoteHub -> "HUB OFFLINE"
                                adbState == AdbConnectionState.CONNECTED -> "LOCAL ADB"
                                else -> "WEARMOUSE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. 4-Tab Watch Bar (48.dp targets)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WearTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            onClick = { activeTab = tab },
                            shape = CircleShape,
                            color = if (selected) SignalCyan else Color(0xFF151C28),
                            border = BorderStroke(
                                1.dp,
                                if (selected) SignalCyan else Color(0xFF283449)
                            ),
                            modifier = Modifier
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
            }

            if (!feedbackText.isNullOrBlank()) {
                item {
                    Text(
                        text = feedbackText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when (activeTab) {
                WearTab.MOUSE -> {
                    // WearMouse Circular Touchpad + Quick Click Row
                    item {
                        WearTouchpadMini(
                            onMove = { dx, dy -> dispatchPointerMove(dx, dy, 0) },
                            onTapClick = { dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Tap L-Click") }
                        )
                    }

                    // Primary L-Click / R-Click / Scroll Up / Scroll Down (48.dp targets)
                    // Also handles Wear OS Universal Gesture Double-Pinch (KEYCODE_DPAD_CENTER / ENTER)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Surface(
                                onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Left Click") },
                                shape = CircleShape,
                                color = SignalCyan,
                                modifier = Modifier
                                    .size(48.dp)
                                    .onKeyEvent { keyEvent ->
                                        val code = keyEvent.nativeKeyEvent.keyCode
                                        if (keyEvent.type == KeyEventType.KeyUp &&
                                            (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                                                code == AndroidKeyEvent.KEYCODE_ENTER)
                                        ) {
                                            dispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "OS Pinch L-Click")
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("wear_mouse_left_click")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("L", fontWeight = FontWeight.Bold, color = ObsidianBg)
                                }
                            }
                            Surface(
                                onClick = { dispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                                shape = CircleShape,
                                color = Color(0xFF1A2232),
                                border = BorderStroke(1.dp, Color(0xFF2D3C55)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("wear_mouse_right_click")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("R", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            WearCircleKeyButton(
                                icon = Icons.Filled.KeyboardArrowUp,
                                label = "Scroll Up",
                                onClick = { dispatchPointerMove(0, 0, 2) },
                                testTag = "wear_mouse_scroll_up"
                            )
                            WearCircleKeyButton(
                                icon = Icons.Filled.KeyboardArrowDown,
                                label = "Scroll Down",
                                onClick = { dispatchPointerMove(0, 0, -2) },
                                testTag = "wear_mouse_scroll_down"
                            )
                        }
                    }

                    // Air Mouse (Gyro) Toggle Pill
                    item {
                        WearPillButton(
                            label = if (airMouseActive) "Air Mouse: ON" else "Air Mouse (Gyro)",
                            icon = Icons.Filled.ScreenRotation,
                            containerColor = if (airMouseActive) MeshEmerald else Color(0xFF141B27),
                            contentColor = if (airMouseActive) ObsidianBg else Color.White,
                            onClick = {
                                airMouseActive = !airMouseActive
                                feedbackText = if (airMouseActive) "Tilt wrist to aim" else "Air Mouse paused"
                            },
                            testTag = "wear_air_mouse_toggle"
                        )
                    }

                    // Pinch Gesture Pill (Click / Drag Hold / Single Hold) + Impulse Meter
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF111824),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isPinchHeld -> MeshEmerald
                                    pinchClickEnabled -> SignalCyan.copy(alpha = 0.7f)
                                    else -> Color(0xFF263248)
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
                                        else -> Color(0xFF1A2232)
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
                                // Live tendon micro-impulse meter
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xFF1E293B))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(impulseLevel.coerceIn(0.04f, 1f))
                                            .fillMaxHeight()
                                            .background(if (impulseLevel > 0.72f) MeshEmerald else SignalCyan)
                                    )
                                }
                                // Pinch Gesture Mode selector (2x Click / 2x Hold / 1x Hold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    PinchGestureMode.entries.forEach { mode ->
                                        val selected = pinchMode == mode
                                        Surface(
                                            onClick = { pinchMode = mode },
                                            shape = RoundedCornerShape(99.dp),
                                            color = if (selected) TelemetryAmber else Color(0xFF1A2232),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("wear_pinch_mode_${mode.name.lowercase()}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            ) {
                                                Text(
                                                    text = mode.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) ObsidianBg else Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Toggleable Live Raw Sensor Oscilloscope right on the Watch!
                    item {
                        WearPillButton(
                            label = if (showRawSensors) "Hide Raw Sensors" else "Live Raw Sensors",
                            icon = Icons.Filled.Sensors,
                            containerColor = if (showRawSensors) TelemetryAmber else Color(0xFF141B27),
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

                WearTab.MODES -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF111824),
                            border = BorderStroke(
                                1.dp,
                                if (effectiveIsStreaming) MeshEmerald else Color(0xFF263248)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = effectiveModeTitle.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = effectivePerf,
                                    style = MonoTextStyle,
                                    fontSize = 11.sp,
                                    color = if (effectiveIsStreaming) MeshEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!hasRemoteHub) {
                        item {
                            WearPillButton(
                                label = if (effectiveIsStreaming) "Stop Stream" else "Start Stream",
                                icon = if (effectiveIsStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                containerColor = if (effectiveIsStreaming) AlertCoral else SignalCyan,
                                contentColor = if (effectiveIsStreaming) Color.White else ObsidianBg,
                                onClick = {
                                    if (effectiveIsStreaming) onStopLocalStream() else onStartLocalStream()
                                },
                                testTag = "wear_stream_toggle_btn"
                            )
                        }
                    }

                    RemoteMode.entries.forEach { mode ->
                        item(key = "wear_mode_${mode.id}") {
                            val selected = effectiveModeId == mode.id
                            WearPillButton(
                                label = mode.title,
                                icon = Icons.Filled.Tune,
                                containerColor = if (selected) SignalCyan else Color(0xFF141B27),
                                contentColor = if (selected) ObsidianBg else Color.White,
                                onClick = { sendMode(mode) },
                                testTag = "wear_mode_pill_${mode.id}"
                            )
                        }
                    }
                }

                WearTab.REMOTE -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            WearCircleKeyButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "Back",
                                onClick = { sendKey(4, "Back", BluetoothHidController.CONSUMER_BACK) },
                                testTag = "wear_key_back"
                            )
                            WearCircleKeyButton(
                                icon = Icons.Filled.Home,
                                label = "Home",
                                onClick = { sendKey(3, "Home", BluetoothHidController.CONSUMER_HOME) },
                                testTag = "wear_key_home"
                            )
                            WearCircleKeyButton(
                                icon = Icons.Filled.ViewCarousel,
                                label = "Recents",
                                onClick = { sendKey(187, "Recents") },
                                testTag = "wear_key_recents"
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            WearCircleKeyButton(
                                icon = Icons.AutoMirrored.Filled.VolumeDown,
                                label = "Vol -",
                                onClick = { sendKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN) },
                                testTag = "wear_key_voldown"
                            )
                            WearCircleKeyButton(
                                icon = Icons.Filled.PlayArrow,
                                label = "Play / Pause",
                                tint = SignalCyan,
                                onClick = { sendKey(85, "Play/Pause", BluetoothHidController.CONSUMER_PLAY_PAUSE) },
                                testTag = "wear_key_playpause"
                            )
                            WearCircleKeyButton(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                label = "Vol +",
                                onClick = { sendKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP) },
                                testTag = "wear_key_volup"
                            )
                        }
                    }
                    item {
                        WearPillButton(
                            label = "Wake / Power",
                            icon = Icons.Filled.PowerSettingsNew,
                            containerColor = Color(0xFF1A2232),
                            contentColor = TelemetryAmber,
                            onClick = { sendKey(26, "Power") },
                            testTag = "wear_key_power"
                        )
                    }
                    item {
                        WearPillButton(
                            label = "Moonlight",
                            icon = Icons.Filled.SportsEsports,
                            containerColor = Color(0xFF141B27),
                            contentColor = SignalCyan,
                            onClick = { launchApp("moonlight", "Moonlight") },
                            testTag = "wear_shortcut_moonlight"
                        )
                    }
                    item {
                        WearPillButton(
                            label = "Sunshine",
                            icon = Icons.Filled.WbSunny,
                            containerColor = Color(0xFF141B27),
                            contentColor = TelemetryAmber,
                            onClick = { launchApp("sunshine", "Sunshine") },
                            testTag = "wear_shortcut_sunshine"
                        )
                    }
                    item {
                        WearPillButton(
                            label = "Tailscale",
                            icon = Icons.Filled.VpnLock,
                            containerColor = Color(0xFF141B27),
                            contentColor = MeshEmerald,
                            onClick = { launchApp("tailscale", "Tailscale") },
                            testTag = "wear_shortcut_tailscale"
                        )
                    }
                }

                WearTab.SETUP -> {
                    // 1. Direct Bluetooth HID WearMouse Pairing
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "BLUETOOTH WEARMOUSE",
                                style = MaterialTheme.typography.labelLarge,
                                color = MeshEmerald
                            )
                            if (!hidState.isRegistered) {
                                WearPillButton(
                                    label = "Enable BT Mouse",
                                    icon = Icons.Filled.Bluetooth,
                                    containerColor = MeshEmerald,
                                    contentColor = ObsidianBg,
                                    onClick = onEnableHid,
                                    testTag = "wear_enable_bt_hid_btn"
                                )
                            } else if (isHidConnected) {
                                WearPillButton(
                                    label = "Disconnect BT",
                                    icon = Icons.Filled.LinkOff,
                                    containerColor = AlertCoral,
                                    contentColor = Color.White,
                                    onClick = onDisconnectHid,
                                    testTag = "wear_disconnect_bt_hid_btn"
                                )
                            }
                            WearPillButton(
                                label = "Pair New Host",
                                icon = Icons.Filled.BluetoothConnected,
                                containerColor = Color(0xFF1A2232),
                                contentColor = SignalCyan,
                                onClick = onMakeDiscoverable,
                                testTag = "wear_discoverable_btn"
                            )
                            hidState.bondedHosts.take(4).forEach { host ->
                                val connected = hidState.connectedHostAddress == host.address
                                WearPillButton(
                                    label = host.name,
                                    icon = Icons.Filled.Bluetooth,
                                    containerColor = if (connected) MeshEmerald else Color(0xFF141B27),
                                    contentColor = if (connected) ObsidianBg else Color.White,
                                    onClick = {
                                        if (connected) onDisconnectHid() else onConnectHidHost(host.address)
                                    },
                                    testTag = "wear_bt_host_${host.address}"
                                )
                            }
                        }
                    }

                    // 2. Dock Web Hub (Wi-Fi / Tailscale)
                    item {
                        var hostInput by remember(settings.watchHubHost) { mutableStateOf(settings.watchHubHost) }
                        var portInput by remember(settings.watchHubPort) { mutableStateOf(settings.watchHubPort.toString()) }
                        var pinInput by remember(settings.watchHubPin) { mutableStateOf(settings.watchHubPin) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "DOCK WEB HUB (WI-FI)",
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalCyan
                            )
                            OutlinedTextField(
                                value = hostInput,
                                onValueChange = { hostInput = it },
                                label = { Text("Dock IP") },
                                placeholder = { Text("192.168.1.42") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wear_hub_host_input")
                            )
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wear_hub_port_input")
                            )
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                                label = { Text("6-Digit PIN") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wear_hub_pin_input")
                            )
                            WearPillButton(
                                label = "Save & Link Hub",
                                icon = Icons.Filled.Hub,
                                containerColor = SignalCyan,
                                contentColor = ObsidianBg,
                                onClick = {
                                    onSaveWatchHubEndpoint(
                                        hostInput.trim(),
                                        portInput.toIntOrNull() ?: 8765,
                                        pinInput.trim()
                                    )
                                    feedbackText = "Hub link saved"
                                    activeTab = WearTab.MOUSE
                                },
                                testTag = "wear_save_hub_btn"
                            )
                            if (hasRemoteHub) {
                                OutlinedButton(
                                    onClick = {
                                        onSaveWatchHubEndpoint("", 8765, "")
                                        feedbackText = "Switched to local mode"
                                    },
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("wear_clear_hub_btn")
                                ) {
                                    Text("Clear Hub Link")
                                }
                            }
                        }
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
                        text = "Wear OS WearMouse Preview",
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
                    border = BorderStroke(4.dp, Color(0xFF2B374D)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(watchDiameter)
                        .clip(CircleShape)
                ) {
                    WatchFaceContent()
                }

                Text(
                    text = "WearMouse Bluetooth HID + Air Mouse Gyro + Double-Touch Fingertips Left-Click.",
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
    onTapClick: () -> Unit
) {
    val latestMove by rememberUpdatedState(onMove)
    val latestTap by rememberUpdatedState(onTapClick)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0E1522),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(24.dp))
            .testTag("wear_touchpad_surface")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "WATCH TOUCHPAD",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        var lastX = 0f
                        var lastY = 0f
                        var downTime = 0L
                        var totalTravel = 0f
                        setOnTouchListener { v, event ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    lastX = event.x
                                    lastY = event.y
                                    downTime = event.eventTime
                                    totalTravel = 0f
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    val dxRaw = event.x - lastX
                                    val dyRaw = event.y - lastY
                                    totalTravel += hypot(dxRaw.toDouble(), dyRaw.toDouble()).toFloat()
                                    lastX = event.x
                                    lastY = event.y
                                    val dx = (dxRaw * 1.6f).roundToInt().coerceIn(-127, 127)
                                    val dy = (dyRaw * 1.6f).roundToInt().coerceIn(-127, 127)
                                    if (dx != 0 || dy != 0) latestMove(dx, dy)
                                }
                                MotionEvent.ACTION_UP -> {
                                    if (event.eventTime - downTime < 220L && totalTravel < 18f) {
                                        latestTap()
                                    }
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                MotionEvent.ACTION_CANCEL -> {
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
        color = Color(0xFF1A2232),
        border = BorderStroke(1.dp, Color(0xFF2D3C55)),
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
