package com.example.ui.screens

import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.RotateRight
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.StayCurrentLandscape
import com.example.ui.icons.filled.StayCurrentPortrait
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.camera.CameraRotationHelper
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.AspectRatioOption
import com.example.core.model.AudioSourceType
import com.example.core.model.CameraFacing
import com.example.core.model.CustomDockMode
import com.example.core.model.DisplayOrientation
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.TargetAppEntry
import com.example.core.model.GamepadComboMacro
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.DockUiState
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.MoonlightPipelinePanel
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.components.resolveCustomModeIcon
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

internal enum class StreamInputMode(val label: String) {
    TOUCH("Touch"),
    TOUCHPAD("Touchpad"),
    KEYBOARD("Keyboard"),
    GAMEPAD("Gamepad")
}

@Composable
fun StreamScreen(
    uiState: DockUiState,
    streamTelemetry: StreamTelemetry,
    connectedEndpoint: String?,
    resolutionLabelStyle: ResolutionLabelStyle,
    activeDeviceName: String?,
    hasSavedDeviceProfile: Boolean,
    lastCustomWidth: Int,
    lastCustomHeight: Int,
    lastCustomRatioW: Float,
    lastCustomRatioH: Float,
    pinnedPackages: Set<String>,
    onAttachSurface: (Surface?) -> Unit,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onReconnectStream: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    customDockModes: List<CustomDockMode> = emptyList(),
    hiddenModeIds: Set<String> = emptySet(),
    onApplyCustomDockMode: (CustomDockMode) -> Unit = {},
    onSaveCustomDockMode: (CustomDockMode) -> Unit = {},
    onDeleteCustomDockMode: (String) -> Unit = {},
    onRemoveMode: (modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) -> Unit = { _, _, _ -> },
    onRestoreHiddenModes: () -> Unit = {},
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onApplyLiveConfigChange: ((StreamConfig) -> StreamConfig) -> Unit,
    onResetDeviceProfile: () -> Unit,
    onLoadTargetApps: () -> Unit,
    onLaunchGameApp: (TargetAppEntry) -> Unit,
    onTogglePinApp: (TargetAppEntry) -> Unit,
    onSendTouch: (Int, Float, Float) -> Unit,
    onSendSwipe: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onSendKey: (Int) -> Unit,
    onSendKeyAction: (Int, Boolean) -> Unit = { key, pressed -> if (pressed) onSendKey(key) },
    onSendText: (String) -> Unit,
    onTogglePower: (Boolean) -> Unit,
    showKeyboardModifiers: Boolean = true,
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    trackpadSensitivity: Float = 1.4f,
    gamepadScale: Float = 1.0f,
    gamepadOpacity: Float = 1.0f,
    gamepadHapticsEnabled: Boolean = true,
    gamepadVibrationIntensity: Float = 0.75f,
    gamepadStyle: GamepadStyle = GamepadStyle.XBOX,
    gamepadLayoutMode: GamepadLayoutMode = GamepadLayoutMode.AUTO,
    gamepadTouchpadVisibility: GamepadTouchpadVisibility = GamepadTouchpadVisibility.AUTO,
    gamepadShowL3R3: Boolean = true,
    gamepadGyroEnabled: Boolean = false,
    gamepadGyroSensitivity: Float = 1.6f,
    gamepadGyroTarget: com.example.data.GamepadGyroTarget = com.example.data.GamepadGyroTarget.RIGHT_STICK,
    gamepadAnalogTriggersEnabled: Boolean = false,
    gamepadDigitalTriggerButtonsEnabled: Boolean = true,
    gamepadReportIntervalMs: Int = 8,
    gamepadFreeSticksEnabled: Boolean = false,
    gamepadAbxyHoldLockEnabled: Boolean = false,
    gamepadStickClickL3R3Enabled: Boolean = false,
    gamepadDsuServerEnabled: Boolean = false,
    gamepadHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    gamepadButtonBoxCount: Int = 32,
    gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    dsuServerStatus: DsuServerStatus = DsuServerStatus(),
    onUpdateDsuGamepadState: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    gamepadShowReadouts: Boolean = true,
    gamepadMacros: List<GamepadComboMacro> = emptyList(),
    onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    onSetGamepadVibrationIntensity: (Float) -> Unit = {},
    onTestGamepadVibration: (Float) -> Unit = {},
    onSetGamepadStyle: (GamepadStyle) -> Unit = {},
    onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit = { _, _, _ -> },
    onSetGamepadGyro: (enabled: Boolean, sensitivity: Float) -> Unit = { _, _ -> },
    onSetGamepadGyroTarget: (com.example.data.GamepadGyroTarget) -> Unit = {},
    onSetGamepadAnalogTriggers: (Boolean) -> Unit = {},
    onSetGamepadDigitalTriggerButtons: (Boolean) -> Unit = {},
    onSetGamepadReportIntervalMs: (Int) -> Unit = {},
    onSetGamepadFreeSticks: (Boolean) -> Unit = {},
    onSetGamepadAbxyHoldLock: (Boolean) -> Unit = {},
    onSetGamepadStickClickL3R3: (Boolean) -> Unit = {},
    onSetGamepadDsuServerEnabled: (Boolean) -> Unit = {},
    onSetGamepadHidProfile: (HidControllerProfile) -> Unit = {},
    onSetGamepadButtonBoxCount: (Int) -> Unit = {},
    onSetGamepadButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onSetGamepadShowReadouts: (Boolean) -> Unit = {},
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit = { _, _, _, _ -> },
    onRenameGamepadMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onToggleGamepadMacroTurbo: (String) -> Unit = {},
    onDeleteGamepadMacro: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> },
    autoStartOnOpen: Boolean = false,
    onConsumedAutoStart: () -> Unit = {},
    sunshineHost: String = "",
    sunshinePort: Int = 47990,
    moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    moonlightModuleState: ModuleInstallState = ModuleInstallState("feature_moonlight"),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    onSetMoonlightRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onInstallMoonlightModule: () -> Unit = {},
    onUninstallMoonlightModule: () -> Unit = {},
    onLaunchInstalledMoonlightApp: () -> Unit = {},
    onUpdateSunshineHost: (String) -> Unit = {},
    onProbeMoonlightHost: (String) -> Unit = {},
    onPairMoonlightHost: (String) -> Unit = {},
    onOpenSunshineWebUi: () -> Unit = {},
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    onStartMoonlightEmbeddedStream: () -> Unit = {},
    onStopMoonlightEmbeddedStream: (Boolean) -> Unit = {},
    onEnterPipMode: () -> Unit = {},
    onSetSyncedBrightness: (Int) -> Unit = {},
    onLaunchRdpClient: (String) -> Unit = {},
    onOpenRdpStore: () -> Unit = {},
    onLaunchChromeRemote: () -> Unit = {},
    onOpenChromeRemoteInBrowser: () -> Unit = {},
    onOpenChromeRemoteStore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeInput by remember { mutableStateOf(StreamInputMode.TOUCH) }
    val keyboardOpen = activeInput == StreamInputMode.KEYBOARD
    var fullScreenTouchpad by remember { mutableStateOf(false) }
    var showGamepadCustomize by remember { mutableStateOf(false) }
    var virtualCursorX by remember { mutableFloatStateOf(0.5f) }
    var virtualCursorY by remember { mutableFloatStateOf(0.5f) }
    var virtualDragHeld by remember { mutableStateOf(false) }
    var targetScreenOn by remember { mutableStateOf(true) }

    val cycleGamepadStyle = {
        val styles = GamepadStyle.entries
        onSetGamepadStyle(styles[(gamepadStyle.ordinal + 1) % styles.size])
    }

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            initialScale = gamepadScale,
            initialOpacity = gamepadOpacity,
            initialHaptics = gamepadHapticsEnabled,
            initialVibrationIntensity = gamepadVibrationIntensity,
            initialStyle = gamepadStyle,
            initialLayoutMode = gamepadLayoutMode,
            initialTouchpadVisibility = gamepadTouchpadVisibility,
            initialShowL3R3 = gamepadShowL3R3,
            initialGyroEnabled = gamepadGyroEnabled,
            initialGyroSensitivity = gamepadGyroSensitivity,
            initialGyroTarget = gamepadGyroTarget,
            initialAnalogTriggers = gamepadAnalogTriggersEnabled,
            initialDigitalTriggerButtons = gamepadDigitalTriggerButtonsEnabled,
            initialReportIntervalMs = gamepadReportIntervalMs,
            initialFreeSticks = gamepadFreeSticksEnabled,
            initialAbxyHoldLock = gamepadAbxyHoldLockEnabled,
            initialStickClickL3R3 = gamepadStickClickL3R3Enabled,
            initialDsuServerEnabled = gamepadDsuServerEnabled,
            initialHidProfile = gamepadHidProfile,
            initialButtonBoxCount = gamepadButtonBoxCount,
            dsuServerStatus = dsuServerStatus,
            initialShowReadouts = gamepadShowReadouts,
            macros = gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onSaveVibrationIntensity = onSetGamepadVibrationIntensity,
            onTestVibration = onTestGamepadVibration,
            onSaveStyle = onSetGamepadStyle,
            onSaveLayoutConfig = onSetGamepadLayoutConfig,
            onSaveGyro = onSetGamepadGyro,
            onSaveGyroTarget = onSetGamepadGyroTarget,
            onSaveAnalogTriggers = onSetGamepadAnalogTriggers,
            onSaveDigitalTriggerButtons = onSetGamepadDigitalTriggerButtons,
            onSaveReportIntervalMs = onSetGamepadReportIntervalMs,
            onSaveFreeSticks = onSetGamepadFreeSticks,
            onSaveAbxyHoldLock = onSetGamepadAbxyHoldLock,
            onSaveStickClickL3R3 = onSetGamepadStickClickL3R3,
            onSaveDsuServerEnabled = onSetGamepadDsuServerEnabled,
            onSaveHidProfile = onSetGamepadHidProfile,
            onSaveButtonBoxCount = onSetGamepadButtonBoxCount,
            onSaveShowReadouts = onSetGamepadShowReadouts,
            onAddMacro = onAddGamepadMacro,
            onRenameMacro = onRenameGamepadMacro,
            onToggleMacroTurbo = onToggleGamepadMacroTurbo,
            onDeleteMacro = onDeleteGamepadMacro,
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = false,
        digitalTriggerButtonsEnabled = gamepadDigitalTriggerButtonsEnabled,
        onSendHidGamepad = { _, _, _, _, _, _, _, _ -> },
        onResetHidGamepad = {},
        onSendAdbKey = onSendKey,
        onSendAdbKeyAction = onSendKeyAction,
        onSendAdbSwipe = onSendSwipe,
        onGamepadSnapshot = onUpdateDsuGamepadState
    )

    DisposableEffect(Unit) {
        onDispose {
            if (isFullScreen) {
                onFullScreenChanged(false, false)
            }
        }
    }

    LaunchedEffect(autoStartOnOpen) {
        if (autoStartOnOpen) {
            onStartStream()
            onConsumedAutoStart()
        }
    }

    fun moveVirtualCursor(dxPx: Float, dyPx: Float) {
        val nextX = (virtualCursorX + dxPx / 900f).coerceIn(0f, 1f)
        val nextY = (virtualCursorY + dyPx / 650f).coerceIn(0f, 1f)
        virtualCursorX = nextX
        virtualCursorY = nextY
        if (virtualDragHeld) {
            onSendTouch(MotionEvent.ACTION_MOVE, nextX, nextY)
        }
    }

    fun tapAtVirtualCursor() {
        onSendTouch(MotionEvent.ACTION_DOWN, virtualCursorX, virtualCursorY)
        onSendTouch(MotionEvent.ACTION_UP, virtualCursorX, virtualCursorY)
    }

    fun setVirtualDragHeld(held: Boolean) {
        if (held == virtualDragHeld) return
        virtualDragHeld = held
        if (held) {
            onSendTouch(MotionEvent.ACTION_DOWN, virtualCursorX, virtualCursorY)
        } else {
            onSendTouch(MotionEvent.ACTION_UP, virtualCursorX, virtualCursorY)
        }
    }

    var autoRotateCamera by remember { mutableStateOf(true) }
    var manualRotationOffsetDeg by remember { mutableIntStateOf(0) }

    fun rotateCamera90() {
        manualRotationOffsetDeg = (manualRotationOffsetDeg + 90) % 360
    }

    // Edge-to-edge Fullscreen Stream Mode with Touch or Touchpad overlay
    if (isFullScreen) {
        BackHandler {
            setVirtualDragHeld(false)
            onFullScreenChanged(false, false)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("stream_fullscreen_container")
        ) {
            StreamViewportCard(
                uiState = uiState,
                telemetry = streamTelemetry,
                connectedEndpoint = connectedEndpoint,
                resolutionLabelStyle = resolutionLabelStyle,
                targetScreenOn = targetScreenOn,
                autoRotateCamera = autoRotateCamera,
                manualRotationOffsetDeg = manualRotationOffsetDeg,
                onRotateCamera90 = ::rotateCamera90,
                onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                onAttachSurface = onAttachSurface,
                onStartStream = onStartStream,
                onStopStream = onStopStream,
                onReconnectStream = onReconnectStream,
                onApplyLiveConfigChange = onApplyLiveConfigChange,
                onTogglePower = {
                    targetScreenOn = !targetScreenOn
                    onTogglePower(targetScreenOn)
                },
                onSendTouch = onSendTouch,
                isFullScreen = true,
                showVirtualCursor = fullScreenTouchpad,
                cursorX = virtualCursorX,
                cursorY = virtualCursorY,
                cursorHeld = virtualDragHeld,
                modifier = Modifier.fillMaxSize()
            )

            if (fullScreenTouchpad) {
                TrackpadSurface(
                    isBluetoothHid = false,
                    sensitivity = trackpadSensitivity,
                    dragLocked = virtualDragHeld,
                    translucentOverlay = true,
                    testTagName = "stream_fullscreen_touchpad_overlay",
                    modifier = Modifier.fillMaxSize(),
                    onRelativeMove = ::moveVirtualCursor,
                    onRelativeTap = ::tapAtVirtualCursor,
                    onRelativeLongPressChanged = ::setVirtualDragHeld
                )
            }

            // Sleek floating top-right pill: Touch / Touchpad + Exit Fullscreen
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .testTag("stream_fullscreen_controls_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !fullScreenTouchpad,
                        onClick = {
                            setVirtualDragHeld(false)
                            fullScreenTouchpad = false
                        },
                        label = { Text(stringResource(R.string.stream_input_touch)) },
                        leadingIcon = {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("stream_fs_touch_chip")
                    )
                    FilterChip(
                        selected = fullScreenTouchpad,
                        onClick = { fullScreenTouchpad = true },
                        label = { Text(stringResource(R.string.stream_input_touchpad)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Mouse, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("stream_fs_touchpad_chip")
                    )
                    IconButton(
                        onClick = {
                            setVirtualDragHeld(false)
                            onFullScreenChanged(false, false)
                        },
                        modifier = Modifier.testTag("stream_fs_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit Fullscreen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        return
    }

    val isConnectedStreaming = streamTelemetry.isStreaming
    val showPipeline = !isConnectedStreaming && !keyboardOpen

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            // Side-by-side Landscape / Tablet Dock Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StreamViewportCard(
                        uiState = uiState,
                        telemetry = streamTelemetry,
                        connectedEndpoint = connectedEndpoint,
                        resolutionLabelStyle = resolutionLabelStyle,
                        targetScreenOn = targetScreenOn,
                        autoRotateCamera = autoRotateCamera,
                        manualRotationOffsetDeg = manualRotationOffsetDeg,
                        onRotateCamera90 = ::rotateCamera90,
                        onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                        onAttachSurface = onAttachSurface,
                        onStartStream = onStartStream,
                        onStopStream = onStopStream,
                        onReconnectStream = onReconnectStream,
                        onApplyLiveConfigChange = onApplyLiveConfigChange,
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        },
                        onSendTouch = onSendTouch,
                        showVirtualCursor = isConnectedStreaming && activeInput == StreamInputMode.TOUCHPAD,
                        cursorX = virtualCursorX,
                        cursorY = virtualCursorY,
                        cursorHeld = virtualDragHeld,
                        onEnterFullScreen = {
                            fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                            onFullScreenChanged(true, true)
                        },
                        sunshineHost = sunshineHost,
                        moonlightVPlusConfig = moonlightVPlusConfig,
                        moonlightSessionState = moonlightSessionState,
                        modifier = Modifier.weight(1f)
                    )
                    RemoteControlBar(
                        keyboardActive = keyboardOpen,
                        onSendKey = onSendKey,
                        onOpenKeyboard = {
                            activeInput = if (keyboardOpen) StreamInputMode.TOUCH else StreamInputMode.KEYBOARD
                        },
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        }
                    )
                    if (isConnectedStreaming) {
                        StreamInputModeStrip(
                            activeInput = activeInput,
                            onSelectInput = { mode ->
                                setVirtualDragHeld(false)
                                activeInput = mode
                            },
                            onEnterFullScreen = {
                                fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                                onFullScreenChanged(true, true)
                            }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isConnectedStreaming) {
                        item {
                            StreamActiveInputDeck(
                                activeInput = activeInput,
                                trackpadSensitivity = trackpadSensitivity,
                                virtualDragHeld = virtualDragHeld,
                                showKeyboardModifiers = showKeyboardModifiers,
                                onToggleShowModifiers = onSetShowKeyboardModifiers,
                                gamepadState = gamepadState,
                                gamepadScale = gamepadScale,
                                gamepadOpacity = gamepadOpacity,
                                gamepadHapticsEnabled = gamepadHapticsEnabled,
                                gamepadVibrationIntensity = gamepadVibrationIntensity,
                                gamepadStyle = gamepadStyle,
                                gamepadLayoutMode = gamepadLayoutMode,
                                gamepadTouchpadVisibility = gamepadTouchpadVisibility,
                                gamepadShowL3R3 = gamepadShowL3R3,
                                gamepadGyroEnabled = gamepadGyroEnabled,
                                gamepadGyroSensitivity = gamepadGyroSensitivity,
                                gamepadGyroTarget = gamepadGyroTarget,
                                gamepadAnalogTriggersEnabled = gamepadAnalogTriggersEnabled,
                                gamepadFreeSticksEnabled = gamepadFreeSticksEnabled,
                                gamepadAbxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
                                gamepadStickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
                                gamepadShowReadouts = gamepadShowReadouts,
                                gamepadHidProfile = gamepadHidProfile,
                                gamepadButtonBoxCount = gamepadButtonBoxCount,
                                gamepadButtonBoxLabels = gamepadButtonBoxLabels,
                                onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
                                onCycleGamepadStyle = cycleGamepadStyle,
                                onToggleGamepadGyro = { onSetGamepadGyro(!gamepadGyroEnabled, gamepadGyroSensitivity) },
                                gamepadMacros = gamepadMacros,
                                onRelativeMove = ::moveVirtualCursor,
                                onRelativeTap = ::tapAtVirtualCursor,
                                onRelativeLongPressChanged = ::setVirtualDragHeld,
                                onSendKey = onSendKey,
                                onSendText = onSendText,
                                onCloseKeyboard = { activeInput = StreamInputMode.TOUCH },
                                onOpenGamepadCustomize = { showGamepadCustomize = true },
                                onEnterFullScreen = {
                                    fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                                    onFullScreenChanged(true, true)
                                },
                                padHeightDp = 300
                            )
                        }
                    } else if (keyboardOpen) {
                        item {
                            RemoteKeyboardDeck(
                                isBluetoothHid = false,
                                showModifiers = showKeyboardModifiers,
                                onToggleShowModifiers = onSetShowKeyboardModifiers,
                                onSendText = onSendText,
                                onSendKey = { _, _, adbKey ->
                                    if (adbKey != null) onSendKey(adbKey)
                                },
                                autoFocus = true,
                                onClose = { activeInput = StreamInputMode.TOUCH }
                            )
                        }
                    }
                    if (showPipeline) {
                        item {
                            StreamTuningCard(
                                config = uiState.streamConfig,
                                activeCustomModeId = uiState.activeCustomModeId,
                                customDockModes = customDockModes,
                                hiddenModeIds = hiddenModeIds,
                                aspectRatioOptions = uiState.aspectRatioOptions,
                                resolutionLabelStyle = resolutionLabelStyle,
                                activeDeviceName = activeDeviceName,
                                hasSavedDeviceProfile = hasSavedDeviceProfile,
                                lastCustomWidth = lastCustomWidth,
                                lastCustomHeight = lastCustomHeight,
                                lastCustomRatioW = lastCustomRatioW,
                                lastCustomRatioH = lastCustomRatioH,
                                serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                                autoRotateCamera = autoRotateCamera,
                                manualRotationOffsetDeg = manualRotationOffsetDeg,
                                onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                                onRotateCamera90 = ::rotateCamera90,
                                onSelectMode = onSelectMode,
                                onApplyCustomDockMode = onApplyCustomDockMode,
                                onSaveCustomDockMode = onSaveCustomDockMode,
                                onDeleteCustomDockMode = onDeleteCustomDockMode,
                                onRemoveMode = onRemoveMode,
                                onRestoreHiddenModes = onRestoreHiddenModes,
                                onUpdateConfig = onUpdateConfig,
                                onResetDeviceProfile = onResetDeviceProfile,
                                sunshineHost = sunshineHost,
                                sunshinePort = sunshinePort,
                                moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                                moonlightAppName = uiState.installedStatus.moonlightForks.firstOrNull()?.name ?: "Moonlight",
                                moonlightRoutingPreference = moonlightRoutingPreference,
                                moonlightModuleState = moonlightModuleState,
                                moonlightVPlusConfig = moonlightVPlusConfig,
                                moonlightSessionState = moonlightSessionState,
                                onSetMoonlightRoutingPreference = onSetMoonlightRoutingPreference,
                                onInstallMoonlightModule = onInstallMoonlightModule,
                                onUninstallMoonlightModule = onUninstallMoonlightModule,
                                onLaunchInstalledMoonlightApp = onLaunchInstalledMoonlightApp,
                                onUpdateSunshineHost = onUpdateSunshineHost,
                                onProbeMoonlightHost = onProbeMoonlightHost,
                                onPairMoonlightHost = onPairMoonlightHost,
                                onOpenSunshineWebUi = onOpenSunshineWebUi,
                                onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                                onStartMoonlightEmbeddedStream = onStartMoonlightEmbeddedStream,
                                onStopMoonlightEmbeddedStream = onStopMoonlightEmbeddedStream,
                                onEnterPipMode = onEnterPipMode,
                                onSetSyncedBrightness = onSetSyncedBrightness,
                                onLaunchRdpClient = onLaunchRdpClient,
                                onOpenRdpStore = onOpenRdpStore,
                                onLaunchChromeRemote = onLaunchChromeRemote,
                                onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                                onOpenChromeRemoteStore = onOpenChromeRemoteStore
                            )
                        }
                    }
                    if (showPipeline && uiState.streamConfig.mode == RemoteMode.GAME_MODE) {
                        item {
                            GameModeAppPickerCard(
                                targetApps = uiState.targetApps,
                                isLoadingApps = uiState.isLoadingApps,
                                selectedPackage = uiState.streamConfig.launchAppPackage,
                                pinnedPackages = pinnedPackages,
                                isAdbConnected = connectedEndpoint != null,
                                onRefreshApps = onLoadTargetApps,
                                onLaunchApp = onLaunchGameApp,
                                onTogglePinApp = onTogglePinApp
                            )
                        }
                    }
                }
            }
        } else {
            // Compact Portrait Phone Layout
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    StreamViewportCard(
                        uiState = uiState,
                        telemetry = streamTelemetry,
                        connectedEndpoint = connectedEndpoint,
                        resolutionLabelStyle = resolutionLabelStyle,
                        targetScreenOn = targetScreenOn,
                        autoRotateCamera = autoRotateCamera,
                        manualRotationOffsetDeg = manualRotationOffsetDeg,
                        onRotateCamera90 = ::rotateCamera90,
                        onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                        onAttachSurface = onAttachSurface,
                        onStartStream = onStartStream,
                        onStopStream = onStopStream,
                        onReconnectStream = onReconnectStream,
                        onApplyLiveConfigChange = onApplyLiveConfigChange,
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        },
                        onSendTouch = onSendTouch,
                        showVirtualCursor = isConnectedStreaming && activeInput == StreamInputMode.TOUCHPAD,
                        cursorX = virtualCursorX,
                        cursorY = virtualCursorY,
                        cursorHeld = virtualDragHeld,
                        onEnterFullScreen = {
                            fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                            onFullScreenChanged(true, true)
                        },
                        fillViewportHeight = false,
                        sunshineHost = sunshineHost,
                        moonlightVPlusConfig = moonlightVPlusConfig,
                        moonlightSessionState = moonlightSessionState,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    RemoteControlBar(
                        keyboardActive = keyboardOpen,
                        onSendKey = onSendKey,
                        onOpenKeyboard = {
                            activeInput = if (keyboardOpen) StreamInputMode.TOUCH else StreamInputMode.KEYBOARD
                        },
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        }
                    )
                }
                if (isConnectedStreaming) {
                    item {
                        StreamInputModeStrip(
                            activeInput = activeInput,
                            onSelectInput = { mode ->
                                setVirtualDragHeld(false)
                                activeInput = mode
                            },
                            onEnterFullScreen = {
                                fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                                onFullScreenChanged(true, true)
                            }
                        )
                    }
                    item {
                        StreamActiveInputDeck(
                            activeInput = activeInput,
                            trackpadSensitivity = trackpadSensitivity,
                            virtualDragHeld = virtualDragHeld,
                            showKeyboardModifiers = showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
                            gamepadState = gamepadState,
                            gamepadScale = gamepadScale,
                            gamepadOpacity = gamepadOpacity,
                            gamepadHapticsEnabled = gamepadHapticsEnabled,
                            gamepadVibrationIntensity = gamepadVibrationIntensity,
                            gamepadStyle = gamepadStyle,
                            gamepadLayoutMode = gamepadLayoutMode,
                            gamepadTouchpadVisibility = gamepadTouchpadVisibility,
                            gamepadShowL3R3 = gamepadShowL3R3,
                            gamepadGyroEnabled = gamepadGyroEnabled,
                            gamepadGyroSensitivity = gamepadGyroSensitivity,
                            gamepadGyroTarget = gamepadGyroTarget,
                            gamepadAnalogTriggersEnabled = gamepadAnalogTriggersEnabled,
                            gamepadFreeSticksEnabled = gamepadFreeSticksEnabled,
                            gamepadAbxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
                            gamepadStickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
                            gamepadShowReadouts = gamepadShowReadouts,
                            gamepadHidProfile = gamepadHidProfile,
                            gamepadButtonBoxCount = gamepadButtonBoxCount,
                            gamepadButtonBoxLabels = gamepadButtonBoxLabels,
                            onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
                            onCycleGamepadStyle = cycleGamepadStyle,
                            onToggleGamepadGyro = { onSetGamepadGyro(!gamepadGyroEnabled, gamepadGyroSensitivity) },
                            gamepadMacros = gamepadMacros,
                            onRelativeMove = ::moveVirtualCursor,
                            onRelativeTap = ::tapAtVirtualCursor,
                            onRelativeLongPressChanged = ::setVirtualDragHeld,
                            onSendKey = onSendKey,
                            onSendText = onSendText,
                            onCloseKeyboard = { activeInput = StreamInputMode.TOUCH },
                            onOpenGamepadCustomize = { showGamepadCustomize = true },
                            onEnterFullScreen = {
                                fullScreenTouchpad = (activeInput == StreamInputMode.TOUCHPAD)
                                onFullScreenChanged(true, true)
                            },
                            padHeightDp = 240
                        )
                    }
                } else if (keyboardOpen) {
                    item {
                        RemoteKeyboardDeck(
                            isBluetoothHid = false,
                            showModifiers = showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
                            onSendText = onSendText,
                            onSendKey = { _, _, adbKey ->
                                if (adbKey != null) onSendKey(adbKey)
                            },
                            autoFocus = true,
                            onClose = { activeInput = StreamInputMode.TOUCH }
                        )
                    }
                }
                if (showPipeline) {
                    item {
                        StreamTuningCard(
                            config = uiState.streamConfig,
                            activeCustomModeId = uiState.activeCustomModeId,
                            customDockModes = customDockModes,
                            hiddenModeIds = hiddenModeIds,
                            aspectRatioOptions = uiState.aspectRatioOptions,
                            resolutionLabelStyle = resolutionLabelStyle,
                            activeDeviceName = activeDeviceName,
                            hasSavedDeviceProfile = hasSavedDeviceProfile,
                            lastCustomWidth = lastCustomWidth,
                            lastCustomHeight = lastCustomHeight,
                            lastCustomRatioW = lastCustomRatioW,
                            lastCustomRatioH = lastCustomRatioH,
                            serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                            autoRotateCamera = autoRotateCamera,
                            manualRotationOffsetDeg = manualRotationOffsetDeg,
                            onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                            onRotateCamera90 = ::rotateCamera90,
                            onSelectMode = onSelectMode,
                            onApplyCustomDockMode = onApplyCustomDockMode,
                            onSaveCustomDockMode = onSaveCustomDockMode,
                            onDeleteCustomDockMode = onDeleteCustomDockMode,
                            onRemoveMode = onRemoveMode,
                            onRestoreHiddenModes = onRestoreHiddenModes,
                            onUpdateConfig = onUpdateConfig,
                            onResetDeviceProfile = onResetDeviceProfile,
                            sunshineHost = sunshineHost,
                            sunshinePort = sunshinePort,
                            moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                            moonlightAppName = uiState.installedStatus.moonlightForks.firstOrNull()?.name ?: "Moonlight",
                            moonlightRoutingPreference = moonlightRoutingPreference,
                            moonlightModuleState = moonlightModuleState,
                            moonlightVPlusConfig = moonlightVPlusConfig,
                            moonlightSessionState = moonlightSessionState,
                            onSetMoonlightRoutingPreference = onSetMoonlightRoutingPreference,
                            onInstallMoonlightModule = onInstallMoonlightModule,
                            onUninstallMoonlightModule = onUninstallMoonlightModule,
                            onLaunchInstalledMoonlightApp = onLaunchInstalledMoonlightApp,
                            onUpdateSunshineHost = onUpdateSunshineHost,
                            onProbeMoonlightHost = onProbeMoonlightHost,
                            onPairMoonlightHost = onPairMoonlightHost,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                            onStartMoonlightEmbeddedStream = onStartMoonlightEmbeddedStream,
                            onStopMoonlightEmbeddedStream = onStopMoonlightEmbeddedStream,
                            onEnterPipMode = onEnterPipMode,
                            onSetSyncedBrightness = onSetSyncedBrightness,
                            onLaunchRdpClient = onLaunchRdpClient,
                            onOpenRdpStore = onOpenRdpStore,
                            onLaunchChromeRemote = onLaunchChromeRemote,
                            onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                            onOpenChromeRemoteStore = onOpenChromeRemoteStore
                        )
                    }
                }
                if (showPipeline && uiState.streamConfig.mode == RemoteMode.GAME_MODE) {
                    item {
                        GameModeAppPickerCard(
                            targetApps = uiState.targetApps,
                            isLoadingApps = uiState.isLoadingApps,
                            selectedPackage = uiState.streamConfig.launchAppPackage,
                            pinnedPackages = pinnedPackages,
                            isAdbConnected = connectedEndpoint != null,
                            onRefreshApps = onLoadTargetApps,
                            onLaunchApp = onLaunchGameApp,
                            onTogglePinApp = onTogglePinApp
                        )
                    }
                }
            }
        }
    }
}

