package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.camera.CameraRotationHelper
import com.example.core.model.AspectRatioOption
import com.example.core.model.AudioCodecType
import com.example.core.model.AudioSourceType
import com.example.core.model.CameraFacing
import com.example.core.model.CursorMode
import com.example.core.model.DisplayOrientation
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.TargetAppEntry
import com.example.core.model.VideoCodecType
import com.example.core.model.GamepadComboMacro
import com.example.ui.DockUiState
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.LocalCameraPreview
import com.example.ui.components.MachinedCard
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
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
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onApplyLiveConfigChange: ((StreamConfig) -> StreamConfig) -> Unit,
    onResetDeviceProfile: () -> Unit,
    onLoadTargetApps: () -> Unit,
    onLaunchGameApp: (TargetAppEntry) -> Unit,
    onTogglePinApp: (TargetAppEntry) -> Unit,
    onSendTouch: (Int, Float, Float) -> Unit,
    onSendKey: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onTogglePower: (Boolean) -> Unit,
    showKeyboardModifiers: Boolean = true,
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    trackpadSensitivity: Float = 1.4f,
    gamepadScale: Float = 1.0f,
    gamepadOpacity: Float = 1.0f,
    gamepadHapticsEnabled: Boolean = true,
    gamepadMacros: List<GamepadComboMacro> = emptyList(),
    onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>) -> Unit = { _, _, _ -> },
    onDeleteGamepadMacro: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> },
    autoStartOnOpen: Boolean = false,
    onConsumedAutoStart: () -> Unit = {},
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

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            initialScale = gamepadScale,
            initialOpacity = gamepadOpacity,
            initialHaptics = gamepadHapticsEnabled,
            macros = gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onAddMacro = onAddGamepadMacro,
            onDeleteMacro = onDeleteGamepadMacro,
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = false,
        onSendHidGamepad = { _, _, _, _, _, _ -> },
        onResetHidGamepad = {},
        onSendAdbKey = onSendKey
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

    var cameraPreviewEnabled by remember { mutableStateOf(false) }
    var autoRotateCamera by remember { mutableStateOf(true) }
    var manualRotationOffsetDeg by remember { mutableIntStateOf(0) }
    var liveLocalCameraRotationDeg by remember { mutableIntStateOf(0) }
    var cameraPreviewError by remember { mutableStateOf<String?>(null) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraPreviewError = null
            cameraPreviewEnabled = true
        } else {
            cameraPreviewError = context.getString(R.string.camera_permission_needed)
        }
    }

    fun toggleCameraPreview() {
        if (cameraPreviewEnabled) {
            cameraPreviewEnabled = false
            cameraPreviewError = null
        } else if (hasCameraPermission) {
            cameraPreviewError = null
            cameraPreviewEnabled = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun rotateCamera90() {
        manualRotationOffsetDeg = (manualRotationOffsetDeg + 90) % 360
    }

    fun flipCameraLens() {
        val nextFacing = if (uiState.streamConfig.cameraFacing == CameraFacing.BACK) {
            CameraFacing.FRONT
        } else {
            CameraFacing.BACK
        }
        onUpdateConfig { it.copy(cameraFacing = nextFacing) }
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
                .background(ObsidianBg)
                .testTag("stream_fullscreen_container")
        ) {
            StreamViewportCard(
                uiState = uiState,
                telemetry = streamTelemetry,
                connectedEndpoint = connectedEndpoint,
                resolutionLabelStyle = resolutionLabelStyle,
                targetScreenOn = targetScreenOn,
                cameraPreviewEnabled = cameraPreviewEnabled,
                hasCameraPermission = hasCameraPermission,
                autoRotateCamera = autoRotateCamera,
                manualRotationOffsetDeg = manualRotationOffsetDeg,
                liveLocalCameraRotationDeg = liveLocalCameraRotationDeg,
                cameraPreviewError = cameraPreviewError,
                onLocalCameraRotationChanged = { liveLocalCameraRotationDeg = it },
                onCameraPreviewError = { cameraPreviewError = it },
                onToggleCameraPreview = ::toggleCameraPreview,
                onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                onRotateCamera90 = ::rotateCamera90,
                onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                onFlipCameraLens = ::flipCameraLens,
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
                color = ObsidianBg.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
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
                        label = { Text("Touch") },
                        leadingIcon = {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stream_fs_touch_chip")
                    )
                    FilterChip(
                        selected = fullScreenTouchpad,
                        onClick = { fullScreenTouchpad = true },
                        label = { Text("Touchpad") },
                        leadingIcon = {
                            Icon(Icons.Filled.Mouse, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stream_fs_touchpad_chip")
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
                            tint = Color.White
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
                        cameraPreviewEnabled = cameraPreviewEnabled,
                        hasCameraPermission = hasCameraPermission,
                        autoRotateCamera = autoRotateCamera,
                        manualRotationOffsetDeg = manualRotationOffsetDeg,
                        liveLocalCameraRotationDeg = liveLocalCameraRotationDeg,
                        cameraPreviewError = cameraPreviewError,
                        onLocalCameraRotationChanged = { liveLocalCameraRotationDeg = it },
                        onCameraPreviewError = { cameraPreviewError = it },
                        onToggleCameraPreview = ::toggleCameraPreview,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onRotateCamera90 = ::rotateCamera90,
                        onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                        onFlipCameraLens = ::flipCameraLens,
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
                                aspectRatioOptions = uiState.aspectRatioOptions,
                                resolutionLabelStyle = resolutionLabelStyle,
                                activeDeviceName = activeDeviceName,
                                hasSavedDeviceProfile = hasSavedDeviceProfile,
                                lastCustomWidth = lastCustomWidth,
                                lastCustomHeight = lastCustomHeight,
                                lastCustomRatioW = lastCustomRatioW,
                                lastCustomRatioH = lastCustomRatioH,
                                serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                                cameraPreviewEnabled = cameraPreviewEnabled,
                                autoRotateCamera = autoRotateCamera,
                                manualRotationOffsetDeg = manualRotationOffsetDeg,
                                onToggleCameraPreview = ::toggleCameraPreview,
                                onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                                onRotateCamera90 = ::rotateCamera90,
                                onSelectMode = onSelectMode,
                                onUpdateConfig = onUpdateConfig,
                                onResetDeviceProfile = onResetDeviceProfile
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
                        cameraPreviewEnabled = cameraPreviewEnabled,
                        hasCameraPermission = hasCameraPermission,
                        autoRotateCamera = autoRotateCamera,
                        manualRotationOffsetDeg = manualRotationOffsetDeg,
                        liveLocalCameraRotationDeg = liveLocalCameraRotationDeg,
                        cameraPreviewError = cameraPreviewError,
                        onLocalCameraRotationChanged = { liveLocalCameraRotationDeg = it },
                        onCameraPreviewError = { cameraPreviewError = it },
                        onToggleCameraPreview = ::toggleCameraPreview,
                        onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        onRotateCamera90 = ::rotateCamera90,
                        onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                        onFlipCameraLens = ::flipCameraLens,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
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
                            aspectRatioOptions = uiState.aspectRatioOptions,
                            resolutionLabelStyle = resolutionLabelStyle,
                            activeDeviceName = activeDeviceName,
                            hasSavedDeviceProfile = hasSavedDeviceProfile,
                            lastCustomWidth = lastCustomWidth,
                            lastCustomHeight = lastCustomHeight,
                            lastCustomRatioW = lastCustomRatioW,
                            lastCustomRatioH = lastCustomRatioH,
                            serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                            cameraPreviewEnabled = cameraPreviewEnabled,
                            autoRotateCamera = autoRotateCamera,
                            manualRotationOffsetDeg = manualRotationOffsetDeg,
                            onToggleCameraPreview = ::toggleCameraPreview,
                            onToggleAutoRotateCamera = { autoRotateCamera = !autoRotateCamera },
                            onRotateCamera90 = ::rotateCamera90,
                            onSelectMode = onSelectMode,
                            onUpdateConfig = onUpdateConfig,
                            onResetDeviceProfile = onResetDeviceProfile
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
            FilterChip(
                selected = activeInput == mode,
                onClick = { onSelectInput(mode) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(mode.label, maxLines = 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_input_${mode.name.lowercase()}")
            )
        }
        Button(
            onClick = onEnterFullScreen,
            colors = ButtonDefaults.buttonColors(
                containerColor = SignalCyan,
                contentColor = ObsidianBg
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("stream_fullscreen_btn")
        ) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Full", fontWeight = FontWeight.Bold)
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
                        tint = SignalCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Direct touch is active on the video feed above. Switch to Touchpad, Keyboard, Gamepad, or tap Full for landscape fullscreen.",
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
                    hintTitle = if (virtualDragHeld) "DRAGGING CURSOR" else "STREAM TOUCHPAD",
                    hintSubtitle = "Drag to move cursor • Tap to click • Long-press to hold & drag",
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
                        Text("Click", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onSendKey(4) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("stream_touchpad_back_btn")
                    ) {
                        Text("Back / Right")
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
                    .height((padHeightDp + 50).dp)
            ) {
                VirtualControllerPanel(
                    gamepadState = gamepadState,
                    isBluetoothHid = false,
                    controlScale = gamepadScale,
                    controlOpacity = gamepadOpacity,
                    hapticsEnabled = gamepadHapticsEnabled,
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
    cameraPreviewEnabled: Boolean,
    hasCameraPermission: Boolean,
    autoRotateCamera: Boolean,
    manualRotationOffsetDeg: Int,
    liveLocalCameraRotationDeg: Int,
    cameraPreviewError: String?,
    onLocalCameraRotationChanged: (Int) -> Unit,
    onCameraPreviewError: (String?) -> Unit,
    onToggleCameraPreview: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRotateCamera90: () -> Unit,
    onToggleAutoRotateCamera: () -> Unit,
    onFlipCameraLens: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    var quickOverlayOpen by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var decoderSurface by remember { mutableStateOf<Surface?>(null) }

    val isCameraMode = uiState.streamConfig.mode == RemoteMode.REMOTE_CAM
    val isVideoMode = uiState.streamConfig.mode != RemoteMode.MIC_AUDIO
    val showFullCameraPreview = cameraPreviewEnabled && hasCameraPermission && (!telemetry.isStreaming || isCameraMode && telemetry.totalFrames == 0L)
    val showPipCameraPreview = cameraPreviewEnabled && hasCameraPermission && telemetry.isStreaming && !showFullCameraPreview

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
        color = ObsidianBg,
        border = if (isFullScreen) {
            null
        } else {
            BorderStroke(
                1.5.dp,
                when {
                    telemetry.isStreaming -> SignalCyan
                    cameraPreviewEnabled -> MeshEmerald
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewportSize = it }
        ) {
            // Hardware TextureView for MediaCodec output — supports smooth GPU rotation & PiP overlay compositing
            if (isVideoMode) {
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

            // Full-Viewport Live Camera Preview (when Camera Preview is enabled and no remote frame is occupying it)
            if (showFullCameraPreview) {
                LocalCameraPreview(
                    facing = uiState.streamConfig.cameraFacing,
                    autoRotate = autoRotateCamera,
                    manualRotationOffsetDeg = manualRotationOffsetDeg,
                    onRotationChanged = onLocalCameraRotationChanged,
                    onError = onCameraPreviewError,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("local_camera_preview_full")
                )
            }

            // Standby, Audio VU Meter, or Camera Permission Overlay
            if ((!telemetry.isStreaming && !showFullCameraPreview) || uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg.copy(alpha = if (telemetry.isStreaming) 0.88f else 0.72f))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                        val audioSrc = uiState.streamConfig.audioSource
                        val isMic = audioSrc == AudioSourceType.MIC
                        val audioAccent = if (isMic) TelemetryAmber else SignalCyan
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
                            color = audioAccent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = audioSrc.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        AudioLevelMeter(db = telemetry.audioLevelDb)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${"%.1f".format(telemetry.audioLevelDb)} dBFS • ${uiState.streamConfig.audioCodec.label}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = uiState.streamConfig.mode.title.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = cameraPreviewError ?: telemetry.statusDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = connectedEndpoint?.let { "Target: $it" }
                                ?: uiState.selectedDevice?.let { "Selected: ${it.host}:${it.adbPort}" }
                                ?: "Select or connect a device in the Dock tab",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = if (telemetry.isStreaming) onStopStream else onStartStream,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (telemetry.isStreaming) AlertCoral else SignalCyan,
                                contentColor = if (telemetry.isStreaming) Color.White else ObsidianBg
                            ),
                            modifier = Modifier.testTag("stream_toggle_button")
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
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isCameraMode && !telemetry.isStreaming) {
                            OutlinedButton(
                                onClick = if (hasCameraPermission) onToggleCameraPreview else onRequestCameraPermission,
                                modifier = Modifier.testTag("camera_preview_standby_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (hasCameraPermission) {
                                        stringResource(R.string.action_camera_preview)
                                    } else {
                                        stringResource(R.string.camera_permission_grant)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Corner Picture-in-Picture Camera Preview while streaming to another device
            if (showPipCameraPreview) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = ObsidianBg,
                    border = BorderStroke(1.5.dp, MeshEmerald),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = if (quickOverlayOpen) 62.dp else 10.dp)
                        .width(126.dp)
                        .aspectRatio(
                            if (liveLocalCameraRotationDeg == 90 || liveLocalCameraRotationDeg == 270) 16f / 10f
                            else 10f / 13f
                        )
                        .testTag("local_camera_preview_pip")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LocalCameraPreview(
                            facing = uiState.streamConfig.cameraFacing,
                            autoRotate = autoRotateCamera,
                            manualRotationOffsetDeg = manualRotationOffsetDeg,
                            onRotationChanged = onLocalCameraRotationChanged,
                            onError = onCameraPreviewError,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(ObsidianBg.copy(alpha = 0.6f))
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CAM ${liveLocalCameraRotationDeg}°",
                                style = MonoTextStyle,
                                color = MeshEmerald,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                            IconButton(
                                onClick = onToggleCameraPreview,
                                modifier = Modifier.testTag("close_pip_camera_preview")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_hide_camera_preview),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full-camera preview bottom control bar (so user can start/stop stream, flip lens, rotate, or close)
            if (showFullCameraPreview) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = ObsidianBg.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .testTag("camera_preview_controls_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = if (telemetry.isStreaming) onStopStream else onStartStream,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (telemetry.isStreaming) AlertCoral else SignalCyan,
                                contentColor = if (telemetry.isStreaming) Color.White else ObsidianBg
                            ),
                            modifier = Modifier.testTag("cam_preview_stream_toggle")
                        ) {
                            Icon(
                                imageVector = if (telemetry.isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (telemetry.isStreaming) "Stop" else "Stream",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onFlipCameraLens,
                            modifier = Modifier.testTag("cam_preview_flip_lens")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_flip_camera_lens),
                                tint = SignalCyan
                            )
                        }
                        IconButton(
                            onClick = onRotateCamera90,
                            modifier = Modifier.testTag("cam_preview_rotate_90")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RotateRight,
                                contentDescription = stringResource(R.string.cd_rotate_camera_preview),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onToggleCameraPreview,
                            modifier = Modifier.testTag("cam_preview_hide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = stringResource(R.string.action_hide_camera_preview),
                                tint = AlertCoral
                            )
                        }
                    }
                }
            }

            // Glowing virtual cursor reticle when Stream Touchpad mode is active
            if (showVirtualCursor && isVideoMode) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = cursorX.coerceIn(0f, 1f) * size.width
                    val cy = cursorY.coerceIn(0f, 1f) * size.height
                    val tint = if (cursorHeld) TelemetryAmber else SignalCyan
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

            // Top HUD Telemetry Overlay (hidden in fullscreen so floating Touch/Touchpad/X pill has full focus)
            if (!isFullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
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
                        label = if (showFullCameraPreview && !telemetry.isStreaming) "CAM PREVIEW" else telemetry.transportLabel,
                        dotColor = when {
                            telemetry.isStreaming -> MeshEmerald
                            showFullCameraPreview -> MeshEmerald
                            else -> MaterialTheme.colorScheme.outline
                        }
                    )
                    if (isCameraMode || cameraPreviewEnabled) {
                        val badgeAngle = if (showFullCameraPreview) liveLocalCameraRotationDeg else effectiveRemoteRotationDeg
                        TelemetryPill(
                            label = if (autoRotateCamera) "ROT ${badgeAngle}° AUTO" else "ROT ${badgeAngle}°",
                            dotColor = if (autoRotateCamera) SignalCyan else TelemetryAmber
                        )
                    }
                    if (telemetry.isStreaming && isVideoMode) {
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.fps)} FPS",
                            dotColor = SignalCyan
                        )
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.decodeLatencyMs)} ms",
                            dotColor = if (telemetry.decodeLatencyMs <= 16f) MeshEmerald else TelemetryAmber
                        )
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.bitrateMbps)} Mbps",
                            dotColor = SignalCyan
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
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleCameraPreview,
                            modifier = Modifier.testTag("hud_camera_preview_toggle")
                        ) {
                            Icon(
                                imageVector = if (cameraPreviewEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = stringResource(R.string.cd_camera_preview_toggle),
                                tint = if (cameraPreviewEnabled) MeshEmerald else Color.White
                            )
                        }
                        IconButton(
                            onClick = { quickOverlayOpen = !quickOverlayOpen },
                            modifier = Modifier.testTag("hud_quick_overlay_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = stringResource(R.string.cd_stream_quick_overlay),
                                tint = if (quickOverlayOpen) SignalCyan else Color.White
                            )
                        }
                        IconButton(
                            onClick = onStopStream,
                            modifier = Modifier.testTag("hud_stop_stream_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = stringResource(R.string.action_stop_stream),
                                tint = AlertCoral
                            )
                        }
                    }
                }
            }
            }

            // Floating Stream Quick-Overlay Pill (Cam Preview, Auto-Rotate, Rotate 90°, Flip, Quick Res, Power, Reconnect)
            AnimatedVisibility(
                visible = telemetry.isStreaming && isVideoMode && quickOverlayOpen && !showFullCameraPreview,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = ObsidianBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("stream_quick_overlay_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = cameraPreviewEnabled,
                            onClick = onToggleCameraPreview,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (cameraPreviewEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.action_camera_preview)) },
                            modifier = Modifier.testTag("overlay_camera_preview")
                        )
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
                            label = { Text(if (targetScreenOn) "Screen Off" else "Wake") },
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
                i >= activeBars -> Color(0xFF1E293B)
                i > 19 -> AlertCoral
                i > 14 -> TelemetryAmber
                else -> MeshEmerald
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
                    tint = if (keyboardActive) TelemetryAmber else SignalCyan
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
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = stringResource(R.string.cd_remote_power), tint = TelemetryAmber)
            }
        }
    }
}

@Composable
private fun StreamTuningCard(
    config: StreamConfig,
    aspectRatioOptions: List<AspectRatioOption>,
    resolutionLabelStyle: ResolutionLabelStyle,
    activeDeviceName: String?,
    hasSavedDeviceProfile: Boolean,
    lastCustomWidth: Int,
    lastCustomHeight: Int,
    lastCustomRatioW: Float,
    lastCustomRatioH: Float,
    serial: String,
    cameraPreviewEnabled: Boolean,
    autoRotateCamera: Boolean,
    manualRotationOffsetDeg: Int,
    onToggleCameraPreview: () -> Unit,
    onToggleAutoRotateCamera: () -> Unit,
    onRotateCamera90: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onResetDeviceProfile: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val cmd = remember(config, serial) { config.buildScrcpyCommand(serial) }
    var customPanelTab by remember { mutableStateOf<CustomDisplayTab?>(null) }
    var showScrcpyCommand by remember { mutableStateOf(false) }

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
                            tint = TelemetryAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_reset_device_profile),
                            color = TelemetryAmber
                        )
                    }
                }
            }
        )
        if (!activeDeviceName.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (hasSavedDeviceProfile) {
                    "Saved per-device profile active for $activeDeviceName"
                } else {
                    "Changes auto-save for $activeDeviceName"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))

        // Mode Switcher Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RemoteMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.mode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.shortLabel) },
                    modifier = Modifier.testTag("stream_mode_chip_${mode.id}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (config.mode) {
            RemoteMode.MIC_AUDIO -> {
                Text("Audio Source", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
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
                Spacer(Modifier.height(10.dp))
                Text("Audio Codec", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioCodecType.entries.forEach { codec ->
                        FilterChip(
                            selected = config.audioCodec == codec,
                            onClick = { onUpdateConfig { it.copy(audioCodec = codec) } },
                            label = { Text(codec.label) }
                        )
                    }
                }
            }
            else -> {
                val isMirrorMode = config.mode == RemoteMode.MIRROR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isMirrorMode) "Max Resolution" else "Display & Ratio",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (isMirrorMode) {
                        Surface(
                            color = SignalCyan.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Native • ${maxOf(config.width, config.height)}px max",
                                style = MonoTextStyle,
                                color = SignalCyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = if (customPanelTab != null || config.isCustomResolution || config.aspectRatioOption.isCustom) {
                                SignalCyan.copy(alpha = 0.16f)
                            } else {
                                Color.Transparent
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (customPanelTab != null) SignalCyan else SignalCyan.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    customPanelTab = if (customPanelTab == null) CustomDisplayTab.RESOLUTION else null
                                }
                                .testTag("resolution_readout_quick_edit")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${config.width}×${config.height}",
                                    style = MonoTextStyle,
                                    color = SignalCyan,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.custom_res_tab),
                                    tint = SignalCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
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

                if (isMirrorMode) {
                    Text(
                        text = "Mirrors the target device's native aspect ratio and rotation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                    )
                } else {
                    // Aspect Ratio (Device Native merged if matching preset + 16:9, 18:9, 21:9) & Orientation
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        aspectRatioOptions.forEach { ratioOpt ->
                            FilterChip(
                                selected = config.aspectRatioOption.id == ratioOpt.id,
                                onClick = { onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) } },
                                label = { Text(ratioOpt.label, style = MonoTextStyle) },
                                modifier = Modifier.testTag("aspect_ratio_chip_${ratioOpt.id}")
                            )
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
                                label = { Text(orient.label) },
                                modifier = Modifier.testTag("orientation_chip_${orient.id}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = customPanelTab != null) {
                        val activeTab = customPanelTab ?: CustomDisplayTab.RESOLUTION
                        Column {
                            Spacer(Modifier.height(6.dp))
                            QuickCustomDisplayPanel(
                                config = config,
                                activeTab = activeTab,
                                onSelectTab = { customPanelTab = it },
                                onApplyCustomResolution = { w, h ->
                                    onUpdateConfig { it.withCustomResolution(w, h) }
                                },
                                onApplyCustomRatio = { wPart, hPart ->
                                    onUpdateConfig { it.withCustomAspectRatio(wPart, hPart) }
                                },
                                onApplyPresetRatio = { ratioOpt ->
                                    onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) }
                                },
                                onClose = { customPanelTab = null },
                                lastCustomWidth = lastCustomWidth,
                                lastCustomHeight = lastCustomHeight,
                                lastCustomRatioW = lastCustomRatioW,
                                lastCustomRatioH = lastCustomRatioH
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 60, 90, 120).forEach { fps ->
                        FilterChip(
                            selected = config.maxFps == fps,
                            onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                            label = { Text("${fps}fps", style = MonoTextStyle) }
                        )
                    }
                }

                if (config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.GAME_MODE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(160, 240, 320, 420).forEach { dpi ->
                            FilterChip(
                                selected = config.dpi == dpi,
                                onClick = { onUpdateConfig { it.copy(dpi = dpi) } },
                                label = { Text("${dpi} DPI", style = MonoTextStyle) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CursorMode.entries.forEach { cursor ->
                            FilterChip(
                                selected = config.cursorMode == cursor,
                                onClick = { onUpdateConfig { it.copy(cursorMode = cursor) } },
                                label = { Text(cursor.label) },
                                modifier = Modifier.testTag("cursor_mode_${cursor.id}")
                            )
                        }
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
                            selected = cameraPreviewEnabled,
                            onClick = onToggleCameraPreview,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (cameraPreviewEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (cameraPreviewEnabled) stringResource(R.string.action_hide_camera_preview)
                                    else stringResource(R.string.action_camera_preview)
                                )
                            },
                            modifier = Modifier.testTag("tuning_camera_preview_chip")
                        )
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

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Video Bitrate", style = MaterialTheme.typography.bodyMedium)
                    Text("${config.bitrateMbps} Mbps", style = MonoTextStyle, color = SignalCyan)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 8, 12, 16, 24, 32).forEach { mbps ->
                        FilterChip(
                            selected = config.bitrateMbps == mbps,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(bitrateMbps = mbps) } },
                            label = { Text("${mbps}M", style = MonoTextStyle) },
                            modifier = Modifier.testTag("bitrate_chip_${mbps}m")
                        )
                    }
                }
                Slider(
                    value = config.bitrateMbps.toFloat(),
                    onValueChange = { onUpdateConfig { cfg -> cfg.copy(bitrateMbps = it.roundToInt()) } },
                    valueRange = 2f..32f,
                    steps = 29,
                    modifier = Modifier.testTag("bitrate_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoCodecType.entries.forEach { codec ->
                        FilterChip(
                            selected = config.videoCodec == codec,
                            onClick = { onUpdateConfig { it.copy(videoCodec = codec) } },
                            label = { Text(codec.label) },
                            modifier = Modifier.testTag("video_codec_chip_${codec.id}")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Turn Target Screen Off", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = config.turnScreenOff,
                onCheckedChange = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = it) } },
                modifier = Modifier.testTag("turn_target_screen_off_switch")
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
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
                label = { Text(if (showScrcpyCommand) "Hide Command" else "Command") },
                modifier = Modifier.testTag("toggle_scrcpy_cmd_chip")
            )
        }
        AnimatedVisibility(visible = showScrcpyCommand) {
            Surface(
                color = ObsidianBg,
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
                        color = SignalCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(cmd)) },
                        modifier = Modifier.testTag("copy_scrcpy_cmd_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy scrcpy profile command",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
