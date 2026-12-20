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
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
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

private enum class StreamInputMode(val label: String) {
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

@Composable
private fun StreamInputModeStrip(
    activeInput: StreamInputMode,
    onSelectInput: (StreamInputMode) -> Unit,
    onEnterFullScreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StreamInputMode.entries.forEach { mode ->
            val icon = when (mode) {
                StreamInputMode.TOUCH -> Icons.Filled.TouchApp
                StreamInputMode.TOUCHPAD -> Icons.Filled.Mouse
                StreamInputMode.KEYBOARD -> Icons.Filled.Keyboard
                StreamInputMode.GAMEPAD -> Icons.Filled.Gamepad
            }
            val labelRes = when (mode) {
                StreamInputMode.TOUCH -> R.string.stream_input_touch
                StreamInputMode.TOUCHPAD -> R.string.stream_input_touchpad
                StreamInputMode.KEYBOARD -> R.string.stream_input_keyboard
                StreamInputMode.GAMEPAD -> R.string.stream_input_gamepad
            }
            FilterChip(
                selected = activeInput == mode,
                onClick = { onSelectInput(mode) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(stringResource(labelRes), maxLines = 1) },
                modifier = Modifier.testTag("stream_input_${mode.name.lowercase()}")
            )
        }
        Button(
            onClick = onEnterFullScreen,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("stream_fullscreen_btn")
        ) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.control_fullscreen_btn), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StreamActiveInputDeck(
    activeInput: StreamInputMode,
    trackpadSensitivity: Float,
    virtualDragHeld: Boolean,
    showKeyboardModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    gamepadState: com.example.ui.components.VirtualGamepadControllerState,
    gamepadScale: Float,
    gamepadOpacity: Float,
    gamepadHapticsEnabled: Boolean,
    gamepadVibrationIntensity: Float = 0.75f,
    gamepadStyle: GamepadStyle,
    gamepadLayoutMode: GamepadLayoutMode = GamepadLayoutMode.AUTO,
    gamepadTouchpadVisibility: GamepadTouchpadVisibility = GamepadTouchpadVisibility.AUTO,
    gamepadShowL3R3: Boolean = true,
    gamepadGyroEnabled: Boolean = false,
    gamepadGyroSensitivity: Float = 1.6f,
    gamepadGyroTarget: com.example.data.GamepadGyroTarget = com.example.data.GamepadGyroTarget.RIGHT_STICK,
    gamepadAnalogTriggersEnabled: Boolean = false,
    gamepadFreeSticksEnabled: Boolean = false,
    gamepadAbxyHoldLockEnabled: Boolean = false,
    gamepadStickClickL3R3Enabled: Boolean = false,
    gamepadShowReadouts: Boolean = true,
    gamepadHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    gamepadButtonBoxCount: Int = 32,
    gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onCycleGamepadStyle: () -> Unit = {},
    onToggleGamepadGyro: () -> Unit = {},
    gamepadMacros: List<GamepadComboMacro>,
    onRelativeMove: (Float, Float) -> Unit,
    onRelativeTap: () -> Unit,
    onRelativeLongPressChanged: (Boolean) -> Unit,
    onSendKey: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onCloseKeyboard: () -> Unit,
    onOpenGamepadCustomize: () -> Unit,
    onEnterFullScreen: () -> Unit,
    padHeightDp: Int
) {
    when (activeInput) {
        StreamInputMode.TOUCH -> {
            MachinedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.stream_direct_touch_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        StreamInputMode.TOUCHPAD -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TrackpadSurface(
                    isBluetoothHid = false,
                    sensitivity = trackpadSensitivity,
                    dragLocked = virtualDragHeld,
                    hintTitle = stringResource(
                        if (virtualDragHeld) R.string.stream_touchpad_holding else R.string.stream_touchpad_title
                    ),
                    hintSubtitle = stringResource(R.string.stream_touchpad_subtitle),
                    testTagName = "stream_inline_touchpad",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(padHeightDp.dp),
                    onRelativeMove = onRelativeMove,
                    onRelativeTap = onRelativeTap,
                    onRelativeLongPressChanged = onRelativeLongPressChanged
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRelativeTap,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("stream_touchpad_click_btn")
                    ) {
                        Text(stringResource(R.string.stream_touchpad_click_btn), fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onSendKey(4) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("stream_touchpad_back_btn")
                    ) {
                        Text(stringResource(R.string.stream_touchpad_back_btn))
                    }
                }
            }
        }
        StreamInputMode.KEYBOARD -> {
            RemoteKeyboardDeck(
                isBluetoothHid = false,
                showModifiers = showKeyboardModifiers,
                onToggleShowModifiers = onToggleShowModifiers,
                onSendText = onSendText,
                onSendKey = { _, _, adbKey ->
                    if (adbKey != null) onSendKey(adbKey)
                },
                autoFocus = true,
                onClose = onCloseKeyboard
            )
        }
        StreamInputMode.GAMEPAD -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((padHeightDp + 160).dp)
            ) {
                VirtualControllerPanel(
                    gamepadState = gamepadState,
                    isBluetoothHid = false,
                    controlScale = gamepadScale,
                    controlOpacity = gamepadOpacity,
                    hapticsEnabled = gamepadHapticsEnabled,
                    vibrationIntensity = gamepadVibrationIntensity,
                    gamepadStyle = gamepadStyle,
                    layoutMode = gamepadLayoutMode,
                    touchpadVisibility = gamepadTouchpadVisibility,
                    showL3R3 = gamepadShowL3R3,
                    gyroEnabled = gamepadGyroEnabled,
                    gyroSensitivity = gamepadGyroSensitivity,
                    gyroTarget = gamepadGyroTarget,
                    analogTriggersEnabled = gamepadAnalogTriggersEnabled,
                    freeSticksEnabled = gamepadFreeSticksEnabled,
                    abxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
                    stickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
                    showReadouts = gamepadShowReadouts,
                    hidProfile = gamepadHidProfile,
                    buttonBoxCount = gamepadButtonBoxCount,
                    buttonBoxLabels = gamepadButtonBoxLabels,
                    onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                    onCycleStyle = onCycleGamepadStyle,
                    onToggleGyro = onToggleGamepadGyro,
                    onTouchpadMove = { dx, dy -> onRelativeMove(dx * 0.0025f, dy * 0.0025f) },
                    onTouchpadClick = { onSendKey(109) },
                    macros = gamepadMacros,
                    onOpenCustomize = onOpenGamepadCustomize,
                    onEnterFullScreenLandscape = onEnterFullScreen,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun StreamViewportCard(
    uiState: DockUiState,
    telemetry: StreamTelemetry,
    connectedEndpoint: String?,
    resolutionLabelStyle: ResolutionLabelStyle,
    targetScreenOn: Boolean,
    autoRotateCamera: Boolean,
    manualRotationOffsetDeg: Int,
    onRotateCamera90: () -> Unit,
    onToggleAutoRotateCamera: () -> Unit,
    onAttachSurface: (Surface?) -> Unit,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onReconnectStream: () -> Unit,
    onApplyLiveConfigChange: ((StreamConfig) -> StreamConfig) -> Unit,
    onTogglePower: () -> Unit,
    onSendTouch: (Int, Float, Float) -> Unit,
    isFullScreen: Boolean = false,
    showVirtualCursor: Boolean = false,
    cursorX: Float = 0.5f,
    cursorY: Float = 0.5f,
    cursorHeld: Boolean = false,
    onEnterFullScreen: (() -> Unit)? = null,
    fillViewportHeight: Boolean = true,
    modifier: Modifier = Modifier
) {
    var quickOverlayOpen by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var decoderSurface by remember { mutableStateOf<Surface?>(null) }

    val isCameraMode = uiState.streamConfig.mode == RemoteMode.REMOTE_CAM
    val isVideoMode = uiState.streamConfig.mode != RemoteMode.MIC_AUDIO

    // Effective rotation applied to the incoming remote stream viewport
    val effectiveRemoteRotationDeg = remember(
        isCameraMode,
        autoRotateCamera,
        telemetry.remoteRotationDegrees,
        manualRotationOffsetDeg
    ) {
        val autoPart = if (isCameraMode && autoRotateCamera) telemetry.remoteRotationDegrees else 0
        CameraRotationHelper.normalizeDegrees(autoPart + manualRotationOffsetDeg)
    }
    val animatedStreamRotation by animateFloatAsState(
        targetValue = effectiveRemoteRotationDeg.toFloat(),
        animationSpec = tween(durationMillis = 220),
        label = "stream_rotation_anim"
    )

    val latestVideoW by rememberUpdatedState(
        (telemetry.videoWidth.takeIf { it > 0 } ?: uiState.streamConfig.width).toFloat().coerceAtLeast(1f)
    )
    val latestVideoH by rememberUpdatedState(
        (telemetry.videoHeight.takeIf { it > 0 } ?: uiState.streamConfig.height).toFloat().coerceAtLeast(1f)
    )
    val latestRotationDeg by rememberUpdatedState(effectiveRemoteRotationDeg)
    val latestOnSendTouch by rememberUpdatedState(onSendTouch)

    val (streamScaleX, streamScaleY) = remember(
        viewportSize,
        latestVideoW,
        latestVideoH,
        effectiveRemoteRotationDeg
    ) {
        CameraRotationHelper.computeRotatedFitScale(
            viewWidth = viewportSize.width.toFloat(),
            viewHeight = viewportSize.height.toFloat(),
            contentWidth = latestVideoW,
            contentHeight = latestVideoH,
            rotationDeg = effectiveRemoteRotationDeg
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (isFullScreen) RectangleShape else MaterialTheme.shapes.extraLarge,
        color = if (isFullScreen || (telemetry.isStreaming && isVideoMode)) Color.Black else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (isFullScreen) {
            null
        } else {
            BorderStroke(
                1.5.dp,
                if (telemetry.isStreaming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
        }
    ) {
        Column(modifier = if (fillViewportHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            // Top HUD bar placed ABOVE the video viewport so buttons never overlap the screen
            if (!isFullScreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            TelemetryPill(
                                label = telemetry.transportLabel,
                                dotColor = if (telemetry.isStreaming) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            )
                            if (isCameraMode) {
                                TelemetryPill(
                                    label = if (autoRotateCamera) "ROT ${effectiveRemoteRotationDeg}° AUTO" else "ROT ${effectiveRemoteRotationDeg}°",
                                    dotColor = if (autoRotateCamera) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (telemetry.isStreaming && isVideoMode) {
                                TelemetryPill(
                                    label = "${"%.1f".format(telemetry.fps)} FPS",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                                TelemetryPill(
                                    label = "${"%.1f".format(telemetry.decodeLatencyMs)} ms",
                                    dotColor = if (telemetry.decodeLatencyMs <= 16f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                )
                                TelemetryPill(
                                    label = "${"%.1f".format(telemetry.bitrateMbps)} Mbps",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (telemetry.isStreaming && uiState.streamConfig.mode != RemoteMode.MIC_AUDIO) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (onEnterFullScreen != null) {
                                    IconButton(
                                        onClick = onEnterFullScreen,
                                        modifier = Modifier.testTag("hud_fullscreen_stream_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen stream",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { quickOverlayOpen = !quickOverlayOpen },
                                    modifier = Modifier.testTag("hud_quick_overlay_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = stringResource(R.string.cd_stream_quick_overlay),
                                        tint = if (quickOverlayOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onStopStream,
                                    modifier = Modifier.testTag("hud_stop_stream_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = stringResource(R.string.action_stop_stream),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pure unobstructed video viewport
            val showStandby = !telemetry.isStreaming || uiState.streamConfig.mode == RemoteMode.MIC_AUDIO
            val viewportBoxModifier = when {
                fillViewportHeight -> Modifier
                    .fillMaxWidth()
                    .weight(1f)
                !showStandby && isVideoMode -> Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                else -> Modifier
                    .fillMaxWidth()
                    .heightIn(min = 196.dp)
            }
            Box(
                modifier = viewportBoxModifier.onSizeChanged { viewportSize = it }
            ) {
                if (isVideoMode && telemetry.isStreaming) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                        decoderSurface?.release()
                                        val s = Surface(st)
                                        decoderSurface = s
                                        onAttachSurface(s)
                                    }

                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                                        val existing = decoderSurface
                                        if (existing != null && existing.isValid) {
                                            onAttachSurface(existing)
                                        } else {
                                            existing?.release()
                                            val s = Surface(st)
                                            decoderSurface = s
                                            onAttachSurface(s)
                                        }
                                    }

                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        onAttachSurface(null)
                                        decoderSurface?.release()
                                        decoderSurface = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                                }
                                setOnTouchListener { v, event ->
                                    val vw = v.width.toFloat().coerceAtLeast(1f)
                                    val vh = v.height.toFloat().coerceAtLeast(1f)
                                    val rot = CameraRotationHelper.normalizeDegrees(latestRotationDeg)
                                    val isQuarter = rot == 90 || rot == 270
                                    val videoAspect = if (isQuarter) latestVideoH / latestVideoW else latestVideoW / latestVideoH
                                    val viewAspect = vw / vh
                                    val drawW: Float
                                    val drawH: Float
                                    val offsetX: Float
                                    val offsetY: Float
                                    if (viewAspect > videoAspect) {
                                        drawH = vh
                                        drawW = vh * videoAspect
                                        offsetX = (vw - drawW) * 0.5f
                                        offsetY = 0f
                                    } else {
                                        drawW = vw
                                        drawH = vw / videoAspect
                                        offsetX = 0f
                                        offsetY = (vh - drawH) * 0.5f
                                    }
                                    val ux = ((event.x - offsetX) / drawW.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    val uy = ((event.y - offsetY) / drawH.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    val (nx, ny) = when (rot) {
                                        90 -> uy to (1f - ux)
                                        180 -> (1f - ux) to (1f - uy)
                                        270 -> (1f - uy) to ux
                                        else -> ux to uy
                                    }
                                    if (event.action == MotionEvent.ACTION_DOWN ||
                                        event.action == MotionEvent.ACTION_UP ||
                                        event.action == MotionEvent.ACTION_MOVE ||
                                        event.action == MotionEvent.ACTION_CANCEL
                                    ) {
                                        latestOnSendTouch(event.action, nx, ny)
                                    }
                                    if (event.action == MotionEvent.ACTION_UP) {
                                        v.performClick()
                                    }
                                    true
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = animatedStreamRotation
                                scaleX = streamScaleX
                                scaleY = streamScaleY
                            }
                            .testTag("stream_surface_view")
                    )
                }

                // Standby or Audio VU Meter view
                if (showStandby) {
                    Column(
                        modifier = (if (fillViewportHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = 196.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (telemetry.isStreaming) 0.92f else 0.96f))
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                            val audioSrc = uiState.streamConfig.audioSource
                            val isMic = audioSrc == AudioSourceType.MIC
                            val audioAccent = if (isMic) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            Icon(
                                imageVector = if (isMic) Icons.Filled.Mic else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = audioAccent,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "AUDIO MODE • ${audioSrc.label.uppercase()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = audioAccent,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = audioSrc.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            AudioLevelMeter(db = telemetry.audioLevelDb)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${"%.1f".format(telemetry.audioLevelDb)} dBFS • ${uiState.streamConfig.audioCodec.label}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else if (uiState.streamConfig.mode == RemoteMode.MOONLIGHT) {
                            Text(
                                text = "MOONLIGHT",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = telemetry.statusDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${uiState.streamConfig.width}×${uiState.streamConfig.height} • ${StreamConfig.formatFpsLabel(uiState.streamConfig.maxFps)} • ${StreamConfig.formatBitrateLabel(uiState.streamConfig.bitrateMbps)}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = uiState.streamConfig.mode.title.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = telemetry.statusDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = connectedEndpoint?.let { stringResource(R.string.stream_target_label, it) }
                                    ?: uiState.selectedDevice?.let { stringResource(R.string.stream_selected_label, "${it.host}:${it.adbPort}") }
                                    ?: stringResource(R.string.stream_select_device_hint),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = if (telemetry.isStreaming) onStopStream else onStartStream,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (telemetry.isStreaming) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                contentColor = if (telemetry.isStreaming) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stream_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (telemetry.isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (telemetry.isStreaming) stringResource(R.string.action_stop_stream)
                                else stringResource(R.string.action_start_stream),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Glowing virtual cursor reticle when Stream Touchpad mode is active
                if (showVirtualCursor && isVideoMode) {
                    val primaryTint = MaterialTheme.colorScheme.primary
                    val tertiaryTint = MaterialTheme.colorScheme.tertiary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = cursorX.coerceIn(0f, 1f) * size.width
                        val cy = cursorY.coerceIn(0f, 1f) * size.height
                        val tint = if (cursorHeld) tertiaryTint else primaryTint
                        drawCircle(
                            color = tint.copy(alpha = 0.25f),
                            radius = (if (cursorHeld) 22.dp else 18.dp).toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = tint,
                            radius = (if (cursorHeld) 11.dp else 9.dp).toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            // Quick-Overlay Control Strip placed BELOW the video viewport so it never overlaps
            AnimatedVisibility(visible = !isFullScreen && telemetry.isStreaming && isVideoMode && quickOverlayOpen) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_quick_overlay_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = autoRotateCamera,
                            onClick = onToggleAutoRotateCamera,
                            leadingIcon = {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.action_auto_rotate_camera)) },
                            modifier = Modifier.testTag("overlay_auto_rotate_camera")
                        )
                        FilterChip(
                            selected = manualRotationOffsetDeg != 0,
                            onClick = onRotateCamera90,
                            leadingIcon = {
                                Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("${effectiveRemoteRotationDeg}°") },
                            modifier = Modifier.testTag("overlay_rotate_90")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextOrient = if (uiState.streamConfig.orientation == DisplayOrientation.HORIZONTAL) {
                                    DisplayOrientation.VERTICAL
                                } else {
                                    DisplayOrientation.HORIZONTAL
                                }
                                onApplyLiveConfigChange { it.withOrientation(nextOrient) }
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.action_flip_orientation)) },
                            modifier = Modifier.testTag("overlay_flip_orientation")
                        )
                        listOf(ResolutionTier.P720, ResolutionTier.P1080, ResolutionTier.P1440).forEach { tier ->
                            FilterChip(
                                selected = !uiState.streamConfig.isCustomResolution && uiState.streamConfig.resolutionTier == tier,
                                onClick = {
                                    onApplyLiveConfigChange { it.withDisplayGeometry(tier = tier) }
                                },
                                label = { Text(tier.labelFor(resolutionLabelStyle), style = MonoTextStyle) },
                                modifier = Modifier.testTag("overlay_res_${tier.id}")
                            )
                        }
                        FilterChip(
                            selected = !targetScreenOn,
                            onClick = onTogglePower,
                            leadingIcon = {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(stringResource(if (targetScreenOn) R.string.stream_screen_off_chip else R.string.stream_wake_chip))
                            },
                            modifier = Modifier.testTag("overlay_screen_power")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onReconnectStream,
                            leadingIcon = {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.action_reconnect_stream)) },
                            modifier = Modifier.testTag("overlay_reconnect_stream")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioLevelMeter(db: Float) {
    val norm = ((db + 60f) / 60f).coerceIn(0f, 1f)
    val barError = MaterialTheme.colorScheme.error
    val barTertiary = MaterialTheme.colorScheme.tertiary
    val barSecondary = MaterialTheme.colorScheme.secondary
    val barInactive = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.75f)
            .height(14.dp)
    ) {
        val barCount = 24
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val activeBars = (norm * barCount).roundToInt()
        for (i in 0 until barCount) {
            val color = when {
                i >= activeBars -> barInactive
                i > 19 -> barError
                i > 14 -> barTertiary
                else -> barSecondary
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barWidth + gap), 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun RemoteControlBar(
    keyboardActive: Boolean,
    onSendKey: (Int) -> Unit,
    onOpenKeyboard: () -> Unit,
    onTogglePower: () -> Unit
) {
    MachinedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSendKey(4) },
                modifier = Modifier.testTag("remote_key_back")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_remote_back))
            }
            IconButton(
                onClick = { onSendKey(3) },
                modifier = Modifier.testTag("remote_key_home")
            ) {
                Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.cd_remote_home))
            }
            IconButton(
                onClick = { onSendKey(187) },
                modifier = Modifier.testTag("remote_key_recents")
            ) {
                Icon(Icons.Filled.ViewCarousel, contentDescription = stringResource(R.string.cd_remote_recents))
            }
            IconButton(
                onClick = onOpenKeyboard,
                modifier = Modifier.testTag("remote_key_keyboard")
            ) {
                Icon(
                    Icons.Filled.Keyboard,
                    contentDescription = stringResource(R.string.cd_keyboard_input),
                    tint = if (keyboardActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { onSendKey(25) },
                modifier = Modifier.testTag("remote_key_voldown")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = stringResource(R.string.cd_remote_vol_down))
            }
            IconButton(
                onClick = { onSendKey(24) },
                modifier = Modifier.testTag("remote_key_volup")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.cd_remote_vol_up))
            }
            IconButton(
                onClick = onTogglePower,
                modifier = Modifier.testTag("remote_key_power")
            ) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = stringResource(R.string.cd_remote_power), tint = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

private data class PendingModeRemoval(
    val modeId: String,
    val label: String,
    val isCustomMode: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StreamModeChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(8.dp)
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (selected) {
        null
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (leadingContent != null) 8.dp else 14.dp,
                end = if (trailingContent != null) 8.dp else 14.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            leadingContent?.invoke()
            Text(
                text = label,
                style = MonoTextStyle,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
            trailingContent?.invoke()
        }
    }
}

@Composable
private fun StreamTuningCard(
    config: StreamConfig,
    activeCustomModeId: String?,
    customDockModes: List<CustomDockMode>,
    hiddenModeIds: Set<String>,
    aspectRatioOptions: List<AspectRatioOption>,
    resolutionLabelStyle: ResolutionLabelStyle,
    activeDeviceName: String?,
    hasSavedDeviceProfile: Boolean,
    lastCustomWidth: Int,
    lastCustomHeight: Int,
    lastCustomRatioW: Float,
    lastCustomRatioH: Float,
    serial: String,
    autoRotateCamera: Boolean,
    manualRotationOffsetDeg: Int,
    onToggleAutoRotateCamera: () -> Unit,
    onRotateCamera90: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onApplyCustomDockMode: (CustomDockMode) -> Unit,
    onSaveCustomDockMode: (CustomDockMode) -> Unit,
    onDeleteCustomDockMode: (String) -> Unit,
    onRemoveMode: (modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) -> Unit,
    onRestoreHiddenModes: () -> Unit,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onResetDeviceProfile: () -> Unit,
    sunshineHost: String = "",
    sunshinePort: Int = 47990,
    moonlightAppInstalled: Boolean = false,
    moonlightAppName: String = "Moonlight",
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
    onOpenChromeRemoteStore: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val cmd = remember(config, serial) { config.buildScrcpyCommand(serial) }
    var showCustomDisplayPanel by remember { mutableStateOf(false) }
    var showScrcpyCommand by remember { mutableStateOf(true) }
    var pendingRemoveMode by remember { mutableStateOf<PendingModeRemoval?>(null) }

    // Inline chip-based Custom Mode creator state (no popup dialog!)
    var isCreatingCustomMode by remember { mutableStateOf(false) }
    var editingCustomMode by remember { mutableStateOf<CustomDockMode?>(null) }
    var configSnapshotBeforeCreate by remember { mutableStateOf<StreamConfig?>(null) }
    var customNameDraft by remember { mutableStateOf("") }
    var customUseEmoji by remember { mutableStateOf(false) }
    var customIconKey by remember { mutableStateOf("star") }
    var customEmoji by remember { mutableStateOf("🎮") }
    var customPinToDockDeck by remember { mutableStateOf(true) }

    fun beginInlineCustomMode(existing: CustomDockMode? = null) {
        configSnapshotBeforeCreate = config
        editingCustomMode = existing
        customNameDraft = existing?.name ?: ""
        customUseEmoji = existing?.usesEmoji == true
        customIconKey = existing?.iconKey?.ifBlank { "star" } ?: "star"
        customEmoji = existing?.emoji?.ifBlank { "🎮" } ?: "🎮"
        customPinToDockDeck = existing?.pinToDockDeck ?: true
        isCreatingCustomMode = true
    }

    fun cancelInlineCustomMode() {
        configSnapshotBeforeCreate?.let { snapshot ->
            onUpdateConfig { snapshot }
        }
        configSnapshotBeforeCreate = null
        editingCustomMode = null
        isCreatingCustomMode = false
    }

    fun commitInlineCustomMode() {
        val fallbackName = if (config.mode == RemoteMode.MIC_AUDIO) {
            "Audio ${customDockModes.size + 1}"
        } else {
            val resPart = if (config.isCustomResolution) "${config.width}×${config.height}" else config.resolutionTier.label
            "${config.mode.shortLabel} $resPart"
        }
        val cleanName = customNameDraft.trim().take(24).ifBlank { fallbackName }
        val saved = CustomDockMode(
            id = editingCustomMode?.id ?: "cmode_${System.currentTimeMillis()}",
            name = cleanName,
            iconKey = customIconKey,
            emoji = if (customUseEmoji) customEmoji.trim().take(4) else "",
            baseModeId = config.mode.id,
            resolutionTierId = config.resolutionTier.id,
            width = config.width,
            height = config.height,
            isCustomResolution = config.isCustomResolution,
            dpi = config.dpi,
            maxFps = config.maxFps,
            bitrateMbps = config.bitrateMbps,
            pinToDockDeck = customPinToDockDeck
        )
        onSaveCustomDockMode(saved)
        configSnapshotBeforeCreate = null
        editingCustomMode = null
        isCreatingCustomMode = false
    }

    MachinedCard {
        SectionHeader(
            title = stringResource(R.string.section_hardware_pipeline),
            icon = Icons.Filled.Tune,
            trailing = {
                if (hasSavedDeviceProfile || !activeDeviceName.isNullOrBlank()) {
                    TextButton(
                        onClick = onResetDeviceProfile,
                        modifier = Modifier.testTag("reset_active_device_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_reset_device_profile),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        )
        if (!activeDeviceName.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (hasSavedDeviceProfile) {
                    stringResource(R.string.stream_saved_profile_active, activeDeviceName)
                } else {
                    stringResource(R.string.stream_changes_autosave, activeDeviceName)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))

        pendingRemoveMode?.let { pending ->
            AlertDialog(
                onDismissRequest = { pendingRemoveMode = null },
                title = {
                    Text(text = stringResource(R.string.remove_mode_dialog_title, pending.label))
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (!activeDeviceName.isNullOrBlank()) {
                                stringResource(R.string.remove_mode_dialog_body_with_profile, activeDeviceName)
                            } else {
                                stringResource(R.string.remove_mode_dialog_body_global_only)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!activeDeviceName.isNullOrBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        onRemoveMode(pending.modeId, pending.isCustomMode, false)
                                        pendingRemoveMode = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("remove_mode_this_profile_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.remove_mode_this_profile, activeDeviceName),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onRemoveMode(pending.modeId, pending.isCustomMode, true)
                                    pendingRemoveMode = null
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("remove_mode_all_profiles_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.remove_mode_all_profiles),
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = { pendingRemoveMode = null },
                        modifier = Modifier.testTag("remove_mode_cancel_btn")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        // Remote Mode selector rows:
        // Row 1: Primary Android/scrcpy modes + Custom
        // Row 2 (below): PC / Remote modes (Moonlight, RDP, Chrome RD)
        val visibleBuiltInModes = remember(isCreatingCustomMode, hiddenModeIds) {
            val base = if (isCreatingCustomMode) RemoteMode.entries
            else RemoteMode.entries.filterNot { it.id in hiddenModeIds }
            base.filterNot { it.isPcRemote }
        }
        val visiblePcRemoteModes = remember(isCreatingCustomMode, hiddenModeIds) {
            val base = if (isCreatingCustomMode) RemoteMode.entries
            else RemoteMode.entries.filterNot { it.id in hiddenModeIds }
            base.filter { it.isPcRemote }
        }
        val visibleCustomModes = remember(customDockModes, hiddenModeIds) {
            customDockModes.filterNot { it.id in hiddenModeIds }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleBuiltInModes.forEach { mode ->
                val modeTitleRes = when (mode) {
                    RemoteMode.VIRTUAL_DISPLAY -> R.string.stream_mode_short_dock
                    RemoteMode.MIRROR -> R.string.stream_mode_short_mirror
                    RemoteMode.MIC_AUDIO -> R.string.stream_mode_short_audio
                    RemoteMode.REMOTE_CAM -> R.string.stream_mode_short_cam
                    RemoteMode.GAME_MODE -> R.string.stream_mode_short_game
                    RemoteMode.MOONLIGHT -> R.string.stream_mode_short_moonlight
                    RemoteMode.RDP -> R.string.stream_mode_short_rdp
                    RemoteMode.CHROME_REMOTE -> R.string.stream_mode_short_chrome_rd
                }
                val modeLabel = stringResource(modeTitleRes)
                StreamModeChip(
                    selected = (isCreatingCustomMode || activeCustomModeId == null) && config.mode == mode,
                    label = modeLabel,
                    onClick = { onSelectMode(mode) },
                    onLongClick = {
                        if (!isCreatingCustomMode) {
                            pendingRemoveMode = PendingModeRemoval(
                                modeId = mode.id,
                                label = modeLabel,
                                isCustomMode = false
                            )
                        }
                    },
                    modifier = Modifier.testTag("stream_mode_${mode.id}")
                )
            }

            if (isCreatingCustomMode) {
                // Inline Done & Cancel chips right in the Modes row while creating/editing
                FilterChip(
                    selected = true,
                    onClick = ::commitInlineCustomMode,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.action_done),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("stream_mode_custom_done")
                )
                FilterChip(
                    selected = false,
                    onClick = ::cancelInlineCustomMode,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("stream_mode_custom_cancel")
                )
                editingCustomMode?.let { target ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onDeleteCustomDockMode(target.id)
                            configSnapshotBeforeCreate = null
                            editingCustomMode = null
                            isCreatingCustomMode = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("stream_mode_custom_delete")
                    )
                }
            } else {
                // Icon-only "+" chip right next to Audio (no "Custom" text clutter)
                FilterChip(
                    selected = false,
                    onClick = { beginInlineCustomMode(null) },
                    label = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_custom_mode),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("stream_mode_add_custom")
                )

                // User-created custom modes (long-press also prompts This profile / All profiles removal)
                visibleCustomModes.forEach { customMode ->
                    val isSelected = activeCustomModeId == customMode.id
                    StreamModeChip(
                        selected = isSelected,
                        label = customMode.name,
                        onClick = {
                            if (isSelected) {
                                beginInlineCustomMode(customMode)
                            } else {
                                onApplyCustomDockMode(customMode)
                            }
                        },
                        onLongClick = {
                            pendingRemoveMode = PendingModeRemoval(
                                modeId = customMode.id,
                                label = customMode.name,
                                isCustomMode = true
                            )
                        },
                        leadingContent = {
                            if (customMode.usesEmoji) {
                                Text(text = customMode.emoji, style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = resolveCustomModeIcon(customMode.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        trailingContent = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_custom_mode, customMode.name),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("stream_custom_mode_${customMode.id}")
                    )
                }

                if (hiddenModeIds.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = onRestoreHiddenModes,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = stringResource(R.string.cd_restore_hidden_modes),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.restore_hidden_modes_chip, hiddenModeIds.size),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("stream_mode_restore_hidden")
                    )
                }
            }
        }

        // Row 2 (below built-in modes): PC / Remote options (Moonlight, RDP, Chrome RD)
        if (visiblePcRemoteModes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visiblePcRemoteModes.forEach { mode ->
                    val modeTitleRes = when (mode) {
                        RemoteMode.MOONLIGHT -> R.string.stream_mode_short_moonlight
                        RemoteMode.RDP -> R.string.stream_mode_short_rdp
                        RemoteMode.CHROME_REMOTE -> R.string.stream_mode_short_chrome_rd
                        else -> R.string.stream_mode_short_moonlight
                    }
                    val modeLabel = stringResource(modeTitleRes)
                    StreamModeChip(
                        selected = (isCreatingCustomMode || activeCustomModeId == null) && config.mode == mode,
                        label = modeLabel,
                        onClick = { onSelectMode(mode) },
                        onLongClick = {
                            if (!isCreatingCustomMode) {
                                pendingRemoveMode = PendingModeRemoval(
                                    modeId = mode.id,
                                    label = modeLabel,
                                    isCustomMode = false
                                )
                            }
                        },
                        modifier = Modifier.testTag("stream_mode_${mode.id}")
                    )
                }
            }
        }

        // Row 3 (directly under Moonlight): Sunshine / Apollo host apps row
        if (config.mode == RemoteMode.MOONLIGHT) {
            val activeProbeHost = when (moonlightVPlusConfig.hostRoute) {
                com.example.core.moonlight.MoonlightHostRoute.TAILNET ->
                    moonlightVPlusConfig.tailnetHost.ifBlank { sunshineHost }
                com.example.core.moonlight.MoonlightHostRoute.LAN ->
                    sunshineHost.ifBlank { moonlightVPlusConfig.tailnetHost }
                com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL ->
                    sunshineHost.ifBlank { moonlightVPlusConfig.tailnetHost }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (moonlightSessionState.apps.isNotEmpty()) {
                    moonlightSessionState.apps.forEach { app ->
                        val selected = moonlightVPlusConfig.selectedAppId == app.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateMoonlightVPlusConfig {
                                    it.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                                }
                            },
                            label = {
                                Text(
                                    text = app.title,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_sunshine_app_${app.id}")
                        )
                    }
                } else {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = {
                            Text(
                                text = moonlightVPlusConfig.selectedAppTitle.ifBlank { "Desktop" },
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("stream_sunshine_app_default")
                    )
                }
                FilterChip(
                    selected = false,
                    enabled = !moonlightSessionState.isQueryingHost && activeProbeHost.isNotBlank(),
                    onClick = { onProbeMoonlightHost(activeProbeHost) },
                    label = {
                        Text(
                            text = if (moonlightSessionState.isQueryingHost) "Loading…"
                            else if (moonlightSessionState.apps.isEmpty()) "Load Apps"
                            else "Refresh Apps",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("stream_sunshine_load_apps_btn")
                )
            }
        }

        // Inline chip-based custom mode metadata strip (no popup!)
        AnimatedVisibility(visible = isCreatingCustomMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Compact name field with live badge preview + Dock Deck pin chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customNameDraft,
                        onValueChange = { customNameDraft = it.take(24) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.custom_mode_name_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            if (customUseEmoji) {
                                Text(text = customEmoji.ifBlank { "🎮" }, style = MaterialTheme.typography.titleMedium)
                            } else {
                                Icon(
                                    imageVector = resolveCustomModeIcon(customIconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_mode_name_input")
                    )
                    FilterChip(
                        selected = customPinToDockDeck,
                        onClick = { customPinToDockDeck = !customPinToDockDeck },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.custom_mode_pin_deck_chip),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("custom_mode_pin_deck_chip")
                    )
                }

                // Row 2: Scrollable chip strip for Badge Type (Icon / Emoji) + Curated Icon/Emoji choices
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !customUseEmoji,
                        onClick = { customUseEmoji = false },
                        label = { Text(stringResource(R.string.custom_mode_badge_icon), style = MonoTextStyle) },
                        modifier = Modifier.testTag("custom_mode_badge_type_icon")
                    )
                    FilterChip(
                        selected = customUseEmoji,
                        onClick = { customUseEmoji = true },
                        label = { Text(stringResource(R.string.custom_mode_badge_emoji), style = MonoTextStyle) },
                        modifier = Modifier.testTag("custom_mode_badge_type_emoji")
                    )
                    if (!customUseEmoji) {
                        CustomDockMode.CURATED_ICON_KEYS.forEach { (key, label) ->
                            FilterChip(
                                selected = customIconKey == key,
                                onClick = { customIconKey = key },
                                label = {
                                    Icon(
                                        imageVector = resolveCustomModeIcon(key),
                                        contentDescription = label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("custom_mode_icon_$key")
                            )
                        }
                    } else {
                        CustomDockMode.CURATED_EMOJIS.forEachIndexed { idx, emoji ->
                            FilterChip(
                                selected = customEmoji == emoji,
                                onClick = { customEmoji = emoji },
                                label = { Text(text = emoji, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("custom_mode_emoji_$idx")
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // Unified Header Row with Tune badge (opens QuickCustomDisplayPanel in ALL modes)
        val isMirrorMode = config.mode == RemoteMode.MIRROR
        val isAudioMode = config.mode == RemoteMode.MIC_AUDIO
        val tuneBadgeLabel = when {
            isAudioMode -> "${config.audioCodec.label} • ${stringResource(R.string.stream_tune_badge)}"
            isMirrorMode -> "Native • ${stringResource(R.string.stream_tune_badge)}"
            else -> "${config.width}×${config.height}"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(if (isAudioMode) R.string.stream_audio_source_label else R.string.stream_display_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                color = if (showCustomDisplayPanel || config.isCustomResolution || config.aspectRatioOption.isCustom) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                } else {
                    Color.Transparent
                },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(
                    1.dp,
                    if (showCustomDisplayPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        showCustomDisplayPanel = !showCustomDisplayPanel
                    }
                    .testTag("resolution_readout_quick_edit")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = tuneBadgeLabel,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.custom_panel_title_tune),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (isAudioMode) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioSourceType.entries.forEach { src ->
                    FilterChip(
                        selected = config.audioSource == src,
                        onClick = { onUpdateConfig { it.copy(audioSource = src) } },
                        label = { Text(src.label) },
                        modifier = Modifier.testTag("audio_source_chip_${src.id}")
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = config.audioSource.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(Modifier.height(4.dp))
            // Base Resolution Tiers (labeled according to Settings: 480p-2160p, SD-UHD, or 1K-4K)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResolutionTier.entries.forEach { tier ->
                    FilterChip(
                        selected = !config.isCustomResolution && config.resolutionTier == tier,
                        onClick = { onUpdateConfig { it.withDisplayGeometry(tier = tier) } },
                        label = { Text(tier.labelFor(resolutionLabelStyle), style = MonoTextStyle) },
                        modifier = Modifier.testTag("resolution_chip_${tier.id}")
                    )
                }
            }

            // Aspect Ratio (or single "Target ratio" chip in Mirror mode) & Orientation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isMirrorMode) {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = { Text(stringResource(R.string.stream_target_ratio_chip), style = MonoTextStyle) },
                        modifier = Modifier.testTag("aspect_ratio_chip_target")
                    )
                } else {
                    aspectRatioOptions.forEach { ratioOpt ->
                        FilterChip(
                            selected = config.aspectRatioOption.id == ratioOpt.id,
                            onClick = { onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) } },
                            label = { Text(ratioOpt.label, style = MonoTextStyle) },
                            modifier = Modifier.testTag("aspect_ratio_chip_${ratioOpt.id}")
                        )
                    }
                }
                DisplayOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = config.orientation == orient,
                        onClick = { onUpdateConfig { it.withOrientation(orient) } },
                        leadingIcon = {
                            Icon(
                                imageVector = if (orient == DisplayOrientation.HORIZONTAL) {
                                    Icons.Filled.StayCurrentLandscape
                                } else {
                                    Icons.Filled.StayCurrentPortrait
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    if (orient == DisplayOrientation.HORIZONTAL) R.string.custom_orient_landscape
                                    else R.string.custom_orient_portrait
                                )
                            )
                        },
                        modifier = Modifier.testTag("orientation_chip_${orient.id}")
                    )
                }
            }
        }

        AnimatedVisibility(visible = showCustomDisplayPanel) {
            Column {
                Spacer(Modifier.height(6.dp))
                QuickCustomDisplayPanel(
                    config = config,
                    onApplyCustomResolution = { w, h, alignStep ->
                        onUpdateConfig { it.withCustomResolution(w, h, alignStep) }
                    },
                    onApplyCustomRatio = { wPart, hPart, alignStep ->
                        onUpdateConfig { it.withCustomAspectRatio(wPart, hPart, alignStep) }
                    },
                    onSetDpi = { dpi ->
                        onUpdateConfig { it.copy(dpi = dpi) }
                    },
                    onSetMaxFps = { fps ->
                        onUpdateConfig { it.copy(maxFps = fps) }
                    },
                    onSetBitrate = { mbps ->
                        onUpdateConfig { it.copy(bitrateMbps = mbps) }
                    },
                    onSetVideoCodec = { codec ->
                        onUpdateConfig { it.copy(videoCodec = codec) }
                    },
                    onSetAudioCodec = { codec ->
                        onUpdateConfig { it.copy(audioCodec = codec) }
                    },
                    onSetCursorMode = { cursor ->
                        onUpdateConfig { it.copy(cursorMode = cursor) }
                    },
                    onSetScrcpyPort = { port ->
                        onUpdateConfig { it.copy(scrcpyPort = port) }
                    },
                    onResetToStandard = {
                        onUpdateConfig {
                            it.withDisplayGeometry(
                                ratioOption = AspectRatioOption.DEFAULT_16_9
                            ).copy(maxFps = 60, dpi = 0, bitrateMbps = 0f, scrcpyPort = 27183)
                        }
                    },
                    onClose = { showCustomDisplayPanel = false }
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        if (!isAudioMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreamConfig.FPS_PRESETS.forEach { fps ->
                    val fpsLabel = if (fps == 0) {
                        stringResource(R.string.custom_fps_auto)
                    } else {
                        StreamConfig.formatFpsLabel(fps)
                    }
                    FilterChip(
                        selected = config.maxFps == fps,
                        onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                        label = { Text(fpsLabel, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("fps_preset_$fps")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val bitrateStops = if (config.mode == RemoteMode.MOONLIGHT) {
                    listOf(0f, 8f, 12f, 20f, 40f, 64f, 100f)
                } else {
                    listOf(0f, 4f, 8f, 12f, 20f, 32f)
                }
                bitrateStops.forEach { mbps ->
                    val selected = if (mbps == 0f) {
                        config.bitrateMbps <= 0f
                    } else {
                        kotlin.math.abs(config.bitrateMbps - mbps) < 0.25f
                    }
                    val label = if (mbps == 0f) {
                        stringResource(R.string.custom_bitrate_auto)
                    } else {
                        "${mbps.roundToInt()}M"
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateConfig { it.copy(bitrateMbps = mbps) } },
                        label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("bitrate_preset_${mbps.roundToInt()}")
                    )
                }
            }
        }

        if (config.mode == RemoteMode.MOONLIGHT) {
            MoonlightPipelinePanel(
                sunshineHost = sunshineHost,
                sunshinePort = sunshinePort,
                moonlightAppInstalled = moonlightAppInstalled,
                moonlightAppName = moonlightAppName,
                routingPreference = moonlightRoutingPreference,
                moduleState = moonlightModuleState,
                vPlusConfig = moonlightVPlusConfig,
                sessionState = moonlightSessionState,
                onSetRoutingPreference = onSetMoonlightRoutingPreference,
                onInstallModule = onInstallMoonlightModule,
                onUninstallModule = onUninstallMoonlightModule,
                onLaunchInstalledApp = onLaunchInstalledMoonlightApp,
                onUpdateHost = onUpdateSunshineHost,
                onProbeHost = onProbeMoonlightHost,
                onPairHost = onPairMoonlightHost,
                onOpenSunshineWebUi = onOpenSunshineWebUi,
                onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                onStartEmbeddedStream = onStartMoonlightEmbeddedStream,
                onStopEmbeddedStream = onStopMoonlightEmbeddedStream,
                onEnterPipMode = onEnterPipMode,
                onSetSyncedBrightness = onSetSyncedBrightness
            )
        }

        if (config.mode == RemoteMode.RDP) {
            var rdpHostDraft by remember(sunshineHost) { mutableStateOf(sunshineHost) }
            var rdpTailnetDraft by remember(moonlightVPlusConfig.tailnetHost) {
                mutableStateOf(moonlightVPlusConfig.tailnetHost)
            }
            var editingRdpHost by remember { mutableStateOf(false) }
            var editingRdpTailnet by remember { mutableStateOf(false) }
            val activeRdpHost = when (moonlightVPlusConfig.hostRoute) {
                com.example.core.moonlight.MoonlightHostRoute.TAILNET -> rdpTailnetDraft.ifBlank { rdpHostDraft }
                com.example.core.moonlight.MoonlightHostRoute.LAN -> rdpHostDraft.ifBlank { rdpTailnetDraft }
                com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL -> rdpTailnetDraft.ifBlank { rdpHostDraft }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = { onLaunchRdpClient(activeRdpHost) },
                    label = {
                        Text(
                            text = stringResource(R.string.rdp_open_app_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_open_windows_app_btn")
                )
                com.example.core.moonlight.MoonlightHostRoute.entries.forEach { route ->
                    FilterChip(
                        selected = moonlightVPlusConfig.hostRoute == route,
                        onClick = { onUpdateMoonlightVPlusConfig { it.copy(hostRoute = route) } },
                        label = {
                            Text(
                                text = route.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("rdp_route_${route.id}")
                    )
                }
                FilterChip(
                    selected = editingRdpHost,
                    onClick = {
                        editingRdpHost = !editingRdpHost
                        if (editingRdpHost) editingRdpTailnet = false
                    },
                    label = {
                        Text(
                            text = rdpHostDraft.ifBlank { "LAN Host" },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_host_chip")
                )
                FilterChip(
                    selected = editingRdpTailnet,
                    onClick = {
                        editingRdpTailnet = !editingRdpTailnet
                        if (editingRdpTailnet) editingRdpHost = false
                    },
                    label = {
                        Text(
                            text = rdpTailnetDraft.ifBlank { stringResource(R.string.moonlight_tailnet_host_short) },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_tailnet_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val h = activeRdpHost.ifBlank { "192.168.1.100" }
                        clipboard.setText(AnnotatedString("rdp://full%20address=s:$h"))
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.rdp_copy_uri_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_copy_uri_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenRdpStore,
                    label = {
                        Text(
                            text = stringResource(R.string.rdp_open_rd_store_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_get_app_btn")
                )
            }
            AnimatedVisibility(visible = editingRdpHost) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rdpHostDraft,
                        onValueChange = {
                            rdpHostDraft = it
                            onUpdateSunshineHost(it)
                        },
                        label = { Text("LAN Host", maxLines = 1) },
                        placeholder = { Text("192.168.1.100:3389") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rdp_host_input")
                    )
                    IconButton(onClick = { editingRdpHost = false }) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.action_done),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            AnimatedVisibility(visible = editingRdpTailnet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rdpTailnetDraft,
                        onValueChange = {
                            rdpTailnetDraft = it
                            onUpdateMoonlightVPlusConfig { cfg -> cfg.copy(tailnetHost = it.trim()) }
                        },
                        label = { Text(stringResource(R.string.moonlight_tailnet_host_short), maxLines = 1) },
                        placeholder = { Text("100.x.y.z or pc.tailnet.ts.net:3389") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rdp_tailnet_input")
                    )
                    IconButton(onClick = { editingRdpTailnet = false }) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.action_done),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (config.mode == RemoteMode.CHROME_REMOTE) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = onLaunchChromeRemote,
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_open_app_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_open_app_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenChromeRemoteInBrowser,
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_open_browser_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_open_browser_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenChromeRemoteStore,
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_get_app_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_get_app_btn")
                )
            }
        }

        if (config.mode == RemoteMode.REMOTE_CAM) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraFacing.entries.forEach { facing ->
                    FilterChip(
                        selected = config.cameraFacing == facing,
                        onClick = { onUpdateConfig { it.copy(cameraFacing = facing) } },
                        label = { Text(facing.label) },
                        modifier = Modifier.testTag("camera_facing_${facing.id}")
                    )
                }
                FilterChip(
                    selected = autoRotateCamera,
                    onClick = onToggleAutoRotateCamera,
                    leadingIcon = {
                        Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.action_auto_rotate_camera)) },
                    modifier = Modifier.testTag("tuning_auto_rotate_chip")
                )
                FilterChip(
                    selected = manualRotationOffsetDeg != 0,
                    onClick = onRotateCamera90,
                    leadingIcon = {
                        Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.action_rotate_camera)) },
                    modifier = Modifier.testTag("tuning_rotate_90_chip")
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !config.turnScreenOff,
                onClick = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = false) } },
                label = { Text(stringResource(R.string.stream_keep_screen_on)) },
                modifier = Modifier.testTag("target_screen_keep_on_chip")
            )
            FilterChip(
                selected = config.turnScreenOff,
                onClick = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = true) } },
                label = { Text(stringResource(R.string.stream_turn_screen_off)) },
                modifier = Modifier.testTag("turn_target_screen_off_chip")
            )
            FilterChip(
                selected = showScrcpyCommand,
                onClick = { showScrcpyCommand = !showScrcpyCommand },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        stringResource(
                            if (showScrcpyCommand) R.string.stream_hide_command else R.string.stream_show_command
                        )
                    )
                },
                modifier = Modifier.testTag("toggle_scrcpy_cmd_chip")
            )
        }

        AnimatedVisibility(visible = showScrcpyCommand) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cmd,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(cmd)) },
                        modifier = Modifier.testTag("copy_scrcpy_cmd_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy scrcpy profile command",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
