package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.InputSubset
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class ControlTransport(val label: String) {
    BLUETOOTH_HID("Bluetooth HID"),
    WIRELESS_ADB("Wireless ADB")
}

private enum class ControlPane(val label: String, val icon: ImageVector) {
    TRACKPAD("Mouse", Icons.Filled.Mouse),
    GAMEPAD("Controller", Icons.Filled.SportsEsports),
    KEYBOARD("Keyboard", Icons.Filled.Keyboard),
    MEDIA("Media & TV", Icons.Filled.Tv),
    PASSTHROUGH("Share Input", Icons.Filled.Gamepad)
}

/**
 * Bluke-inspired Wireless Controller Screen turning the phone into a Bluetooth HID
 * Mouse, Multi-Touch Trackpad, Keyboard with sticky modifiers, Media/TV Presenter Remote,
 * and USB/Bluetooth UHID Input Pass-Through to share connected peripherals with an ADB target.
 */
@Composable
fun ControlScreen(
    settings: DockSettings,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartInputPassthrough: () -> Unit,
    onStopInputPassthrough: () -> Unit,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit,
    onReleaseAllHidInputs: () -> Unit,
    onSetTrackpadSensitivity: (Float) -> Unit,
    onSetShowTrackpadButtons: (Boolean) -> Unit,
    onSetAmoledFullScreen: (Boolean) -> Unit,
    onSetPinchCalibration: (Float, Float) -> Unit,
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onSetHidMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onHidMouseClick: (buttonBit: Int) -> Unit,
    onHidKeyTap: (usage: Byte, modifiers: Byte) -> Unit,
    onHidText: (String) -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onHidGamepadReport: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit,
    onResetHidGamepad: () -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onAdbKey: (Int) -> Unit,
    onAdbText: (String) -> Unit,
    onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>) -> Unit = { _, _, _ -> },
    onDeleteGamepadMacro: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    openSharePaneInitially: Boolean = false,
    onConsumedInitialPane: () -> Unit = {},
    initialControlMode: String? = null,
    onConsumedInitialControlMode: () -> Unit = {},
    onVolumeMouseHandlerChanged: (((Int) -> Boolean)?) -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> }
) {
    var transport by remember { mutableStateOf(ControlTransport.BLUETOOTH_HID) }
    var activePane by remember { mutableStateOf(if (openSharePaneInitially) ControlPane.PASSTHROUGH else ControlPane.TRACKPAD) }
    var airMouseMode by remember { mutableStateOf(false) }
    var longPressHeld by remember { mutableStateOf(false) }
    var sensitivity by remember { mutableFloatStateOf(settings.trackpadSensitivity) }
    var dragLocked by remember { mutableStateOf(false) }
    var showPhysicalButtons by remember { mutableStateOf(settings.showTrackpadButtons) }
    var amoledBlack by remember { mutableStateOf(settings.amoledFullScreen) }
    var showGamepadCustomize by remember { mutableStateOf(false) }

    LaunchedEffect(settings.trackpadSensitivity) {
        sensitivity = settings.trackpadSensitivity
    }
    LaunchedEffect(settings.showTrackpadButtons) {
        showPhysicalButtons = settings.showTrackpadButtons
    }
    LaunchedEffect(settings.amoledFullScreen) {
        amoledBlack = settings.amoledFullScreen
    }

    LaunchedEffect(openSharePaneInitially) {
        if (openSharePaneInitially) {
            activePane = ControlPane.PASSTHROUGH
            onConsumedInitialPane()
        }
    }

    LaunchedEffect(initialControlMode) {
        if (!initialControlMode.isNullOrBlank()) {
            when (initialControlMode) {
                "mouse" -> activePane = ControlPane.TRACKPAD
                "trackpad" -> {
                    activePane = ControlPane.TRACKPAD
                    airMouseMode = false
                }
                "air_mouse" -> {
                    activePane = ControlPane.TRACKPAD
                    airMouseMode = true
                }
                "gamepad" -> activePane = ControlPane.GAMEPAD
                "keyboard" -> activePane = ControlPane.KEYBOARD
                "media" -> activePane = ControlPane.MEDIA
                "passthrough" -> activePane = ControlPane.PASSTHROUGH
            }
            onConsumedInitialControlMode()
        }
    }

    // Ensure full-screen / landscape lock resets & all HID inputs unstick when leaving ControlScreen
    DisposableEffect(Unit) {
        onDispose {
            onVolumeMouseHandlerChanged(null)
            onReleaseAllHidInputs()
            onFullScreenChanged(false, false)
        }
    }

    if (isFullScreen) {
        BackHandler {
            onFullScreenChanged(false, false)
        }
    }

    // Sticky keyboard modifiers
    var ctrlHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }

    // Air Mouse sensor controller (reused inside Trackpad -> Air Mouse mode)
    val context = LocalContext.current
    val latestTransport by rememberUpdatedState(transport)
    val latestOnHidMove by rememberUpdatedState(onHidMouseMove)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)
    val latestOnAdbKey by rememberUpdatedState(onAdbKey)
    val latestVolumeClickMode by rememberUpdatedState(settings.volumeKeyClickMode)

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy ->
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnHidMove(dx, dy, 0)
                }
            },
            onDoublePinchClick = {
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                } else {
                    latestOnAdbTap(0.5f, 0.5f)
                }
            },
            onLeftButtonHoldChanged = { held ->
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                }
            },
            onTelemetrySample = {}
        )
    }

    LaunchedEffect(airMouseMode, settings.pinchThresholdMs2, settings.pinchGyroGate) {
        sensorController.airMouseEnabled = airMouseMode
        sensorController.setThresholdMs2(settings.pinchThresholdMs2)
        sensorController.setMaxGyroGate(settings.pinchGyroGate)
    }

    DisposableEffect(activePane, airMouseMode) {
        dragLocked = false
        longPressHeld = false
        onReleaseAllHidInputs()
        if (activePane == ControlPane.TRACKPAD && airMouseMode) {
            sensorController.start()
        } else {
            sensorController.stop()
        }
        onDispose {
            sensorController.stop()
            longPressHeld = false
            onReleaseAllHidInputs()
        }
    }

    // Hardware volume button clicks while on Trackpad / Air Mouse
    DisposableEffect(activePane, settings.volumeKeyClickMode) {
        val handler: ((Int) -> Boolean)? =
            if (activePane == ControlPane.TRACKPAD && settings.volumeKeyClickMode != VolumeKeyClickMode.OFF) {
                { keyCode ->
                    val mode = latestVolumeClickMode
                    val triggerLeft = (mode == VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT && keyCode == KeyEvent.KEYCODE_VOLUME_UP) ||
                        (mode == VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT && keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
                    val triggerRight = (mode == VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT && keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) ||
                        (mode == VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT && keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                    when {
                        triggerLeft -> {
                            if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                            } else {
                                latestOnAdbTap(0.5f, 0.5f)
                            }
                            true
                        }
                        triggerRight -> {
                            if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                            } else {
                                latestOnAdbKey(4)
                            }
                            true
                        }
                        else -> false
                    }
                }
            } else {
                null
            }
        onVolumeMouseHandlerChanged(handler)
        onDispose {
            onVolumeMouseHandlerChanged(null)
        }
    }

    val activeModifiers: Byte = (
        (if (ctrlHeld) BluetoothHidController.MOD_CTRL.toInt() else 0) or
            (if (shiftHeld) BluetoothHidController.MOD_SHIFT.toInt() else 0) or
            (if (altHeld) BluetoothHidController.MOD_ALT.toInt() else 0) or
            (if (metaHeld) BluetoothHidController.MOD_META.toInt() else 0)
        ).toByte()

    fun sendKeyWithStickyMods(hidUsage: Byte, adbKeyCode: Int? = null) {
        if (transport == ControlTransport.BLUETOOTH_HID) {
            onHidKeyTap(hidUsage, activeModifiers)
            ctrlHeld = false
            altHeld = false
            shiftHeld = false
            metaHeld = false
        } else if (adbKeyCode != null) {
            onAdbKey(adbKeyCode)
        }
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
        onSendHidGamepad = onHidGamepadReport,
        onResetHidGamepad = onResetHidGamepad,
        onSendAdbKey = onAdbKey
    )

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            initialScale = settings.gamepadScale,
            initialOpacity = settings.gamepadOpacity,
            initialHaptics = settings.gamepadHapticsEnabled,
            macros = settings.gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onAddMacro = onAddGamepadMacro,
            onDeleteMacro = onDeleteGamepadMacro,
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    if (isFullScreen) {
        if (activePane == ControlPane.GAMEPAD) {
            FullScreenVirtualController(
                gamepadState = gamepadState,
                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                amoledBlack = amoledBlack,
                controlScale = settings.gamepadScale,
                controlOpacity = settings.gamepadOpacity,
                hapticsEnabled = settings.gamepadHapticsEnabled,
                macros = settings.gamepadMacros,
                onOpenCustomize = { showGamepadCustomize = true },
                onToggleAmoled = {
                    val next = !amoledBlack
                    amoledBlack = next
                    onSetAmoledFullScreen(next)
                },
                onExitFullScreen = { onFullScreenChanged(false, false) }
            )
        } else {
            FullScreenMousePad(
                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                sensitivity = sensitivity,
                dragLocked = dragLocked,
                amoledBlack = amoledBlack,
                onToggleAmoled = {
                    val next = !amoledBlack
                    amoledBlack = next
                    onSetAmoledFullScreen(next)
                },
                onExitFullScreen = { onFullScreenChanged(false, false) },
                onHidMove = onHidMouseMove,
                onHidClick = onHidMouseClick,
                onSetHidButton = onSetHidMouseButton,
                onAdbTap = onAdbTap,
                onAdbSwipe = onAdbSwipe
            )
        }
        return
    }

    var connectionExpanded by remember { mutableStateOf(false) }
    var speedPanelExpanded by remember { mutableStateOf(false) }

    val isLiveConnected = when (transport) {
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.WIRELESS_ADB -> adbState == AdbConnectionState.CONNECTED
    }
    val statusDotColor = when {
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MeshEmerald
        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> SignalCyan
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> TelemetryAmber
        else -> MaterialTheme.colorScheme.outline
    }
    val compactConnectionTitle = when (transport) {
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName
            ?: if (hidState.isRegistered) "BT HID Ready • Tap to connect" else "BT HID Standby • Tap to enable"
        ControlTransport.WIRELESS_ADB -> if (adbState == AdbConnectionState.CONNECTED) {
            "ADB • ${connectedEndpoint ?: "Connected"}"
        } else {
            "Wireless ADB • Not connected"
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Pinned Control Deck Architecture:
        // Top connection bar + pane selector NEVER scroll away, and Trackpad / Virtual Controller
        // occupy a locked, non-scrollable stage so thumb drags never slip the UI.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // 1. PINNED TOP BAR: Compact Connection Status + Quick Transport Toggle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact clickable Connection Pill (opens/closes connection drawer)
                    Surface(
                        onClick = { connectionExpanded = !connectionExpanded },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isLiveConnected) statusDotColor.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("control_connection_drawer_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = compactConnectionTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> "HID LIVE"
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> "HID READY"
                                        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> "ADB LIVE"
                                        else -> "Tap for pairing & hosts"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiveConnected) statusDotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = if (connectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (connectionExpanded) "Collapse connection panel" else "Expand connection panel",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Compact Transport Toggle Pills (BT / ADB)
                    FilterChip(
                        selected = transport == ControlTransport.BLUETOOTH_HID,
                        onClick = { transport = ControlTransport.BLUETOOTH_HID },
                        label = { Text("BT") },
                        leadingIcon = {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_transport_hid")
                    )
                    FilterChip(
                        selected = transport == ControlTransport.WIRELESS_ADB,
                        onClick = { transport = ControlTransport.WIRELESS_ADB },
                        label = { Text("ADB") },
                        leadingIcon = {
                            Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_transport_adb")
                    )
                }

                // Expandable Connection Panel (stays collapsed during active play/control so layout stays locked)
                AnimatedVisibility(visible = connectionExpanded) {
                    if (transport == ControlTransport.BLUETOOTH_HID) {
                        BluetoothHidConnectionCard(
                            hidState = hidState,
                            onEnableHid = onEnableHid,
                            onMakeDiscoverable = onMakeDiscoverable,
                            onRefreshHosts = onRefreshHosts,
                            onConnectHost = { addr ->
                                onConnectHost(addr)
                                connectionExpanded = false
                            },
                            onDisconnectHost = onDisconnectHost
                        )
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = if (adbState == AdbConnectionState.CONNECTED) SignalCyan else TelemetryAmber
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (adbState == AdbConnectionState.CONNECTED) {
                                            "Wireless ADB Target: ${connectedEndpoint ?: "Connected"}"
                                        } else {
                                            "No Wireless ADB Target Connected"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Pair & connect on the Dock tab, or switch to BT for zero-setup PC, Mac, TV & phone control.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. PINNED SUB-MODE SWITCHER STRIP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlPane.entries.forEach { pane ->
                        val selected = activePane == pane
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activePane = pane
                                connectionExpanded = false
                            },
                            label = {
                                Text(
                                    text = pane.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(pane.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("control_pane_${pane.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. PINNED ACTIVE STAGE (Trackpad & Controller have ZERO vertical scrolling)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activePane) {
                    ControlPane.TRACKPAD -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Compact Pinned Trackpad / Air Mouse Toolbar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = !airMouseMode,
                                    onClick = { airMouseMode = false },
                                    label = { Text("Trackpad") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_trackpad_mode_chip")
                                )
                                FilterChip(
                                    selected = airMouseMode,
                                    onClick = { airMouseMode = true },
                                    label = { Text("Air Mouse") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Mouse, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_air_mouse_mode_chip")
                                )
                                FilterChip(
                                    selected = dragLocked,
                                    onClick = {
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            dragLocked = !dragLocked
                                            onSetHidMouseButton(BluetoothHidController.MOUSE_LEFT, dragLocked)
                                        }
                                    },
                                    enabled = transport == ControlTransport.BLUETOOTH_HID,
                                    label = { Text(if (dragLocked) "Drag Held" else "Drag") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_drag_lock_chip")
                                )
                                if (!airMouseMode) {
                                    FilterChip(
                                        selected = showPhysicalButtons,
                                        onClick = {
                                            val next = !showPhysicalButtons
                                            showPhysicalButtons = next
                                            onSetShowTrackpadButtons(next)
                                        },
                                        label = { Text(if (showPhysicalButtons) "Buttons" else "No Buttons") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("control_buttons_toggle")
                                    )
                                    FilterChip(
                                        selected = speedPanelExpanded,
                                        onClick = { speedPanelExpanded = !speedPanelExpanded },
                                        label = { Text("${"%.1f".format(sensitivity)}x", style = MonoTextStyle) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("control_speed_toggle_chip")
                                    )
                                    Button(
                                        onClick = { onFullScreenChanged(true, true) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SignalCyan,
                                            contentColor = ObsidianBg
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("control_fullscreen_rotate_btn")
                                    ) {
                                        Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Full", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            AnimatedVisibility(visible = !airMouseMode && speedPanelExpanded) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Speed ${"%.1f".format(sensitivity)}x",
                                            style = MonoTextStyle,
                                            color = SignalCyan
                                        )
                                        Slider(
                                            value = sensitivity,
                                            onValueChange = { sensitivity = it },
                                            onValueChangeFinished = { onSetTrackpadSensitivity(sensitivity) },
                                            valueRange = 0.6f..3.0f,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("control_sensitivity_slider")
                                        )
                                    }
                                }
                            }

                            if (airMouseMode) {
                                // Air Mouse active stage with clear guidance + volume button hint
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.5.dp, if (dragLocked) TelemetryAmber else SignalCyan.copy(alpha = 0.65f)),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .testTag("control_air_mouse_surface")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(Color(0xFF152538), Color(0xFF0A0F18))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mouse,
                                                contentDescription = null,
                                                tint = if (dragLocked) TelemetryAmber else SignalCyan,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Text(
                                                text = if (dragLocked) "AIR MOUSE • DRAG HELD" else "AIR MOUSE ACTIVE",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (dragLocked) TelemetryAmber else SignalCyan
                                            )
                                            Text(
                                                text = "Tilt and aim your phone to move the cursor smoothly on your connected device.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            val volHint = when (settings.volumeKeyClickMode) {
                                                VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> "Vol+ = Left Click  •  Vol− = Right Click"
                                                VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> "Vol+ = Right Click  •  Vol− = Left Click"
                                                VolumeKeyClickMode.OFF -> "Volume button clicks are Off in Settings"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Text(
                                                    text = volHint,
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Two bottom buttons for Air Mouse (Left Click & Right Click)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                                onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                            } else {
                                                onAdbTap(0.5f, 0.5f)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 64.dp)
                                            .testTag("air_mouse_left_click_btn")
                                    ) {
                                        Text("Left Click", fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                                onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                            } else {
                                                onAdbKey(4)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 64.dp)
                                            .testTag("air_mouse_right_click_btn")
                                    ) {
                                        Text("Right Click", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                // Pinned Full-Weight Trackpad Surface (never slips vertically)
                                BlukeTrackpadSurface(
                                    isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                    sensitivity = sensitivity,
                                    dragLocked = dragLocked || longPressHeld,
                                    amoledBlack = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    onHidMove = onHidMouseMove,
                                    onHidClick = onHidMouseClick,
                                    onSetHidButton = { bit, pressed ->
                                        if (bit == BluetoothHidController.MOUSE_LEFT) {
                                            longPressHeld = pressed
                                        }
                                        onSetHidMouseButton(bit, pressed)
                                    },
                                    onAdbTap = onAdbTap,
                                    onAdbSwipe = onAdbSwipe
                                )

                                // Pinned Bottom Physical Mouse Buttons
                                if (showPhysicalButtons) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                                } else {
                                                    onAdbTap(0.5f, 0.5f)
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_left_click_btn")
                                        ) {
                                            Text("Left Click", fontWeight = FontWeight.SemiBold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_MIDDLE)
                                                }
                                            },
                                            enabled = transport == ControlTransport.BLUETOOTH_HID,
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_middle_click_btn")
                                        ) {
                                            Text("Mid")
                                        }
                                        Button(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                                } else {
                                                    onAdbKey(4)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_right_click_btn")
                                        ) {
                                            Text("Right Click", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ControlPane.GAMEPAD -> {
                        // 100% Pinned Non-Scrollable Virtual Gamepad Stage
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            VirtualControllerPanel(
                                gamepadState = gamepadState,
                                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                controlScale = settings.gamepadScale,
                                controlOpacity = settings.gamepadOpacity,
                                hapticsEnabled = settings.gamepadHapticsEnabled,
                                macros = settings.gamepadMacros,
                                onOpenCustomize = { showGamepadCustomize = true },
                                onEnterFullScreenLandscape = { onFullScreenChanged(true, true) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    ControlPane.KEYBOARD -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                RemoteKeyboardDeck(
                                    isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                    showModifiers = settings.showKeyboardModifiers,
                                    onToggleShowModifiers = onSetShowKeyboardModifiers,
                                    onSendText = { payload ->
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            onHidText(payload)
                                        } else {
                                            onAdbText(payload)
                                        }
                                    },
                                    onSendKey = { hidUsage, hidMods, adbKey ->
                                        if (transport == ControlTransport.BLUETOOTH_HID && hidUsage != null) {
                                            onHidKeyTap(hidUsage, hidMods)
                                        } else if (adbKey != null) {
                                            onAdbKey(adbKey)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    ControlPane.MEDIA -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Media Playback & Volume",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            RemoteIconButton(Icons.Filled.SkipPrevious, "Previous Track", "media_prev") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_PREV_TRACK)
                                                } else onAdbKey(88)
                                            }
                                            RemoteIconButton(Icons.Filled.PlayArrow, "Play / Pause", "media_play_pause", primary = true) {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                                } else onAdbKey(85)
                                            }
                                            RemoteIconButton(Icons.Filled.SkipNext, "Next Track", "media_next") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_NEXT_TRACK)
                                                } else onAdbKey(87)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeDown, "Volume Down", "media_vol_down") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_DOWN)
                                                } else onAdbKey(25)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeOff, "Mute", "media_mute") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_MUTE)
                                                } else onAdbKey(164)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeUp, "Volume Up", "media_vol_up") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_UP)
                                                } else onAdbKey(24)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "TV & Presenter D-Pad",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        RemoteIconButton(Icons.Filled.KeyboardArrowUp, "Up", "dpad_up") {
                                            sendKeyWithStickyMods(HidKeyMap.KEY_UP, 19)
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RemoteIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Left", "dpad_left") {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_LEFT, 21)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.KeyboardReturn, "Select / Enter", "dpad_ok", primary = true) {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.ArrowForward, "Right", "dpad_right") {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_RIGHT, 22)
                                            }
                                        }
                                        RemoteIconButton(Icons.Filled.KeyboardArrowDown, "Down", "dpad_down") {
                                            sendKeyWithStickyMods(HidKeyMap.KEY_DOWN, 20)
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                                        onHidConsumerKey(BluetoothHidController.CONSUMER_BACK)
                                                    } else onAdbKey(4)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Back")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                                        onHidConsumerKey(BluetoothHidController.CONSUMER_HOME)
                                                    } else onAdbKey(3)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Home")
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_UP, 92) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("Prev Slide")
                                            }
                                            OutlinedButton(
                                                onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_DOWN, 93) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("Next Slide")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ControlPane.PASSTHROUGH -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                InputDeviceShareCard(
                                    adbState = adbState,
                                    connectedEndpoint = connectedEndpoint,
                                    streamConfig = streamConfig,
                                    streamTelemetry = streamTelemetry,
                                    onUpdateStreamConfig = onUpdateStreamConfig,
                                    onStartPassthrough = onStartInputPassthrough,
                                    onStopPassthrough = onStopInputPassthrough
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothHidConnectionCard(
    hidState: BluetoothHidState,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (hidState.connectedHostName != null) MeshEmerald else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            hidState.connectedHostName != null -> Icons.Filled.BluetoothConnected
                            hidState.isRegistered -> Icons.Filled.BluetoothSearching
                            else -> Icons.Filled.Bluetooth
                        },
                        contentDescription = null,
                        tint = if (hidState.connectedHostName != null) MeshEmerald else SignalCyan
                    )
                    Column {
                        Text(
                            text = hidState.connectedHostName ?: "Bluetooth HID Peripheral",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hidState.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshHosts,
                    modifier = Modifier.testTag("hid_refresh_hosts_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh paired Bluetooth hosts")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hidState.isRegistered) {
                    Button(
                        onClick = onEnableHid,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_enable_btn")
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enable BT HID")
                    }
                } else if (hidState.connectedHostName != null) {
                    OutlinedButton(
                        onClick = onDisconnectHost,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Disconnect")
                    }
                }
                OutlinedButton(
                    onClick = onMakeDiscoverable,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hid_discoverable_btn")
                ) {
                    Text("Pair New Host")
                }
            }

            if (hidState.bondedHosts.isNotEmpty()) {
                Text(
                    text = "Paired Hosts (tap to connect)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    hidState.bondedHosts.forEach { host ->
                        val isConnected = hidState.connectedHostAddress == host.address
                        FilterChip(
                            selected = isConnected,
                            onClick = {
                                if (isConnected) onDisconnectHost() else onConnectHost(host.address)
                            },
                            label = { Text(host.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hid_host_chip_${host.address}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InputDeviceShareCard(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartPassthrough: () -> Unit,
    onStopPassthrough: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var scanNonce by remember { mutableIntStateOf(0) }
    val attachedPeripherals = remember(scanNonce) {
        InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (dev.isVirtual) return@mapNotNull null
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isKeyboard = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            if (isGamepad || isMouse || isKeyboard) {
                val tag = when {
                    isGamepad -> "Controller"
                    isMouse -> "Mouse"
                    else -> "Keyboard"
                }
                "${dev.name} ($tag)"
            } else {
                null
            }
        }.distinct()
    }
    val serial = connectedEndpoint ?: "192.168.1.42:5555"
    val uhidCommand = remember(streamConfig, serial) { streamConfig.buildUhidShareCommand(serial) }
    val isSharingActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share")

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, if (isSharingActive) MeshEmerald else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SHARE CONNECTED INPUT DEVICES",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                    Text(
                        text = "Forward USB or Bluetooth controllers, mice, and keyboards attached to this phone to your Wireless ADB target over UHID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { scanNonce += 1 },
                    modifier = Modifier.testTag("refresh_attached_inputs_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan attached input devices")
                }
            }

            // Live detected hardware peripherals
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ATTACHED CONTROLLERS / KEYBOARDS / MICE (${attachedPeripherals.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (attachedPeripherals.isNotEmpty()) MeshEmerald else TelemetryAmber
                    )
                    if (attachedPeripherals.isEmpty()) {
                        Text(
                            text = "No external USB/BT controller, mouse, or keyboard detected yet. Plug in or pair one and tap refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        attachedPeripherals.forEach { label ->
                            Text(
                                text = "• $label",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = "Input Subset (Zero-Video UHID)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InputSubset.entries.forEach { subset ->
                    FilterChip(
                        selected = streamConfig.inputSubset == subset,
                        onClick = { onUpdateStreamConfig { it.copy(inputSubset = subset) } },
                        label = { Text(subset.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_input_subset_${subset.id}")
                    )
                }
            }

            Text(
                text = "Pointer Mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CursorMode.entries.forEach { cursor ->
                    FilterChip(
                        selected = streamConfig.cursorMode == cursor,
                        onClick = { onUpdateStreamConfig { it.copy(cursorMode = cursor) } },
                        label = { Text(cursor.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_cursor_mode_${cursor.id}")
                    )
                }
            }

            // Generated scrcpy UHID pass-through command
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uhidCommand,
                        style = MonoTextStyle,
                        color = SignalCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(uhidCommand)) },
                        modifier = Modifier.testTag("copy_uhid_command_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UHID scrcpy command")
                    }
                }
            }

            Button(
                onClick = { if (isSharingActive) onStopPassthrough() else onStartPassthrough() },
                enabled = isSharingActive || adbState == AdbConnectionState.CONNECTED,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSharingActive) AlertCoral else MeshEmerald,
                    contentColor = if (isSharingActive) Color.White else ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("toggle_input_passthrough_btn")
            ) {
                Icon(
                    imageVector = if (isSharingActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isSharingActive -> "Stop Sharing Input"
                        adbState == AdbConnectionState.CONNECTED -> "Share to ${connectedEndpoint ?: "Target"}"
                        else -> "Connect Wireless ADB Target First"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FullScreenMousePad(
    isBluetoothHid: Boolean,
    sensitivity: Float,
    dragLocked: Boolean,
    amoledBlack: Boolean,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit
) {
    var showCornerControls by remember { mutableStateOf(true) }
    var showInitialHint by remember { mutableStateOf(true) }
    var longPressHeld by remember { mutableStateOf(false) }

    LaunchedEffect(showCornerControls, amoledBlack) {
        if (showCornerControls) {
            delay(3400L)
            showCornerControls = false
            showInitialHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) Color.Black else ObsidianBg)
            .testTag("control_fullscreen_container")
    ) {
        BlukeTrackpadSurface(
            isBluetoothHid = isBluetoothHid,
            sensitivity = sensitivity,
            dragLocked = dragLocked || longPressHeld,
            amoledBlack = amoledBlack,
            isEdgeToEdge = true,
            modifier = Modifier.fillMaxSize(),
            onTripleTap = {
                showInitialHint = false
                showCornerControls = !showCornerControls
            },
            onHidMove = onHidMove,
            onHidClick = onHidClick,
            onSetHidButton = { bit, pressed ->
                if (bit == BluetoothHidController.MOUSE_LEFT) longPressHeld = pressed
                onSetHidButton(bit, pressed)
            },
            onAdbTap = onAdbTap,
            onAdbSwipe = onAdbSwipe
        )

        AnimatedVisibility(
            visible = showInitialHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Triple-tap anywhere for AMOLED & X",
                style = MonoTextStyle,
                color = if (amoledBlack) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = showCornerControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (amoledBlack) Color(0xFF141414) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                border = BorderStroke(
                    1.dp,
                    if (amoledBlack) Color(0xFF2E2E2E) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleAmoled,
                        modifier = Modifier.testTag("fullscreen_amoled_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = "Toggle AMOLED Black mode",
                            tint = if (amoledBlack) TelemetryAmber else Color.White
                        )
                    }
                    IconButton(
                        onClick = onExitFullScreen,
                        modifier = Modifier.testTag("fullscreen_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit Full Screen",
                            tint = if (amoledBlack) Color(0xFFB5B5B5) else Color.White
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun BlukeTrackpadSurface(
    isBluetoothHid: Boolean,
    sensitivity: Float,
    dragLocked: Boolean,
    amoledBlack: Boolean = false,
    isEdgeToEdge: Boolean = false,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(270.dp),
    onTripleTap: (() -> Unit)? = null,
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit = { _, _ -> },
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit
) {
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestSensitivity by rememberUpdatedState(sensitivity)
    val latestTripleTap by rememberUpdatedState(onTripleTap)
    val latestHidMove by rememberUpdatedState(onHidMove)
    val latestHidClick by rememberUpdatedState(onHidClick)
    val latestSetHidButton by rememberUpdatedState(onSetHidButton)
    val latestAdbTap by rememberUpdatedState(onAdbTap)
    val latestAdbSwipe by rememberUpdatedState(onAdbSwipe)

    val surfaceShape = if (isEdgeToEdge) RectangleShape else RoundedCornerShape(22.dp)
    val surfaceBorder = if (isEdgeToEdge) {
        null
    } else {
        BorderStroke(
            width = if (amoledBlack) 1.dp else 1.5.dp,
            color = when {
                dragLocked -> TelemetryAmber
                amoledBlack -> Color(0xFF1A1A1A)
                else -> SignalCyan.copy(alpha = 0.45f)
            }
        )
    }

    Surface(
        shape = surfaceShape,
        border = surfaceBorder,
        color = if (amoledBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
            .then(if (isEdgeToEdge) Modifier else Modifier.clip(RoundedCornerShape(22.dp)))
            .testTag("control_trackpad_surface")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (amoledBlack) {
                        Modifier.background(Color.Black)
                    } else {
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF152033), Color(0xFF0A0F18))
                            )
                        )
                    }
                )
        ) {
            // Subtle precision reticle grid (hidden in pure AMOLED Black mode so pixels stay off)
            if (!amoledBlack) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    val dotColor = Color(0xFF23324B)
                    var x = step
                    while (x < size.width) {
                        var y = step
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }

            // In edge-to-edge AMOLED Black mode render zero labels so every OLED pixel stays off
            if (!(isEdgeToEdge && amoledBlack)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!amoledBlack) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = if (dragLocked) TelemetryAmber else SignalCyan.copy(alpha = 0.45f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (dragLocked) "HOLDING LEFT CLICK" else "MULTI-TOUCH TRACKPAD",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (dragLocked) TelemetryAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isBluetoothHid) {
                                "Move/tap • Long-press to hold & drag • 2-finger tap Right-Click • 2-finger scroll"
                            } else {
                                "Tap or drag to inject normalized touch on Wireless ADB target"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    } else {
                        Text(
                            text = if (dragLocked) "HOLDING" else "AMOLED BLACK TRACKPAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dragLocked) TelemetryAmber.copy(alpha = 0.7f) else Color(0xFF262626)
                        )
                    }
                }
            }

            // Native View touch listener with stationary long-press-to-hold drag support
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        var lastX = 0f
                        var lastY = 0f
                        var downX = 0f
                        var downY = 0f
                        var downTime = 0L
                        var maxPointers = 1
                        var totalTravel = 0f
                        var scrollAccum = 0f
                        var tapStreak = 0
                        var lastTapUpTime = 0L
                        var longPressHolding = false
                        var longPressRunnable: Runnable? = null

                        fun cancelPendingLongPress(hostView: View) {
                            longPressRunnable?.let { hostView.removeCallbacks(it) }
                            longPressRunnable = null
                        }

                        setOnTouchListener { v, event ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    lastX = event.x
                                    lastY = event.y
                                    downX = event.x
                                    downY = event.y
                                    downTime = event.eventTime
                                    maxPointers = 1
                                    totalTravel = 0f
                                    scrollAccum = 0f
                                    longPressHolding = false
                                    cancelPendingLongPress(v)
                                    val runnable = Runnable {
                                        if (maxPointers == 1 && totalTravel < 28f && latestIsHid) {
                                            longPressHolding = true
                                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            latestSetHidButton(BluetoothHidController.MOUSE_LEFT, true)
                                        }
                                    }
                                    longPressRunnable = runnable
                                    v.postDelayed(runnable, 380L)
                                }
                                MotionEvent.ACTION_POINTER_DOWN -> {
                                    maxPointers = maxOf(maxPointers, event.pointerCount)
                                    lastY = event.getY(0)
                                    cancelPendingLongPress(v)
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    maxPointers = maxOf(maxPointers, event.pointerCount)
                                    val dxRaw = event.x - lastX
                                    val dyRaw = event.y - lastY
                                    totalTravel += hypot(dxRaw.toDouble(), dyRaw.toDouble()).toFloat()
                                    lastX = event.x
                                    lastY = event.y

                                    if (!longPressHolding && totalTravel >= 28f) {
                                        cancelPendingLongPress(v)
                                    }

                                    if (latestIsHid) {
                                        if (event.pointerCount >= 2) {
                                            scrollAccum += dyRaw
                                            val steps = (scrollAccum / 28f).toInt()
                                            if (steps != 0) {
                                                scrollAccum -= steps * 28f
                                                latestHidMove(0, 0, (-steps).coerceIn(-6, 6))
                                            }
                                        } else {
                                            val dx = (dxRaw * latestSensitivity).roundToInt().coerceIn(-127, 127)
                                            val dy = (dyRaw * latestSensitivity).roundToInt().coerceIn(-127, 127)
                                            if (dx != 0 || dy != 0) {
                                                latestHidMove(dx, dy, 0)
                                            }
                                        }
                                    }
                                }
                                MotionEvent.ACTION_UP -> {
                                    cancelPendingLongPress(v)
                                    if (longPressHolding) {
                                        longPressHolding = false
                                        latestSetHidButton(BluetoothHidController.MOUSE_LEFT, false)
                                        tapStreak = 0
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                        return@setOnTouchListener true
                                    }

                                    val dt = event.eventTime - downTime
                                    val isQuickTap = dt < 260L && totalTravel < 26f
                                    val tripleHandler = latestTripleTap

                                    if (isQuickTap && tripleHandler != null && maxPointers >= 3) {
                                        tapStreak = 0
                                        lastTapUpTime = 0L
                                        tripleHandler()
                                    } else if (isQuickTap && maxPointers == 1 && tripleHandler != null) {
                                        if (event.eventTime - lastTapUpTime <= 420L) {
                                            tapStreak += 1
                                        } else {
                                            tapStreak = 1
                                        }
                                        lastTapUpTime = event.eventTime

                                        if (tapStreak >= 3) {
                                            tapStreak = 0
                                            lastTapUpTime = 0L
                                            tripleHandler()
                                        } else if (latestIsHid) {
                                            latestHidClick(BluetoothHidController.MOUSE_LEFT)
                                        } else {
                                            val w = v.width.coerceAtLeast(1).toFloat()
                                            val h = v.height.coerceAtLeast(1).toFloat()
                                            latestAdbTap((event.x / w).coerceIn(0f, 1f), (event.y / h).coerceIn(0f, 1f))
                                        }
                                    } else {
                                        tapStreak = 0
                                        if (latestIsHid) {
                                            if (isQuickTap) {
                                                if (maxPointers >= 2) {
                                                    latestHidClick(BluetoothHidController.MOUSE_RIGHT)
                                                } else {
                                                    latestHidClick(BluetoothHidController.MOUSE_LEFT)
                                                }
                                            }
                                        } else {
                                            val w = v.width.coerceAtLeast(1).toFloat()
                                            val h = v.height.coerceAtLeast(1).toFloat()
                                            val nx1 = (downX / w).coerceIn(0f, 1f)
                                            val ny1 = (downY / h).coerceIn(0f, 1f)
                                            val nx2 = (event.x / w).coerceIn(0f, 1f)
                                            val ny2 = (event.y / h).coerceIn(0f, 1f)
                                            if (totalTravel < 22f) {
                                                latestAdbTap(nx2, ny2)
                                            } else {
                                                latestAdbSwipe(nx1, ny1, nx2, ny2)
                                            }
                                        }
                                    }
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    cancelPendingLongPress(v)
                                    if (longPressHolding) {
                                        longPressHolding = false
                                        latestSetHidButton(BluetoothHidController.MOUSE_LEFT, false)
                                    }
                                    tapStreak = 0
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
private fun ModifierChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    )
}

@Composable
private fun KeyButton(
    label: String,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Text(label, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ComboChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RemoteIconButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (primary) SignalCyan else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (primary) SignalCyan else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .size(56.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
