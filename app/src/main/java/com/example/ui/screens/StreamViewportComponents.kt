package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.example.ui.components.DockMotion
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.RotateRight
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.StayCurrentLandscape
import com.example.ui.icons.filled.StayCurrentPortrait
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.icons.filled.Key
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.example.core.model.AudioCodecType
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
import com.example.core.moonlight.MoonlightAppEntry
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.MoonlightVideoStretchMode
import com.example.core.moonlight.isLaunchPermissionErrorMessage
import com.example.data.GamepadControlOffset
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.DockUiState
import com.example.ui.components.ChipGroupSeparator
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.ProxiedWebView
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.components.resolveCustomModeIcon
import com.example.ui.theme.MonoTextStyle
import android.webkit.WebView
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.steam.SteamLinkSessionState
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncHostRoute
import com.example.core.vnc.VncSessionState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.LinkOff
import kotlin.math.roundToInt


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StreamViewportCard(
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
    onEnterPipMode: (() -> Unit)? = null,
    onOpenTerminal: (() -> Unit)? = null,
    topBarHidden: Boolean = false,
    onToggleTopBarHidden: (() -> Unit)? = null,
    fillViewportHeight: Boolean = true,
    sunshineHost: String = "",
    fallbackWireGuardIp: String = "",
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    moonlightModuleReady: Boolean = false,
    moonlightAppInstalled: Boolean = false,
    moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    onProbeMoonlightHost: (String) -> Unit = {},
    onPairMoonlightHost: (String) -> Unit = {},
    onOpenSunshineWebUi: () -> Unit = {},
    onSelectMoonlightApp: (MoonlightAppEntry) -> Unit = {},
    extraRemoteConfig: ExtraRemoteConfig = ExtraRemoteConfig(),
    extraRemoteState: ExtraRemoteState = ExtraRemoteState(),
    rustdeskInstalled: Boolean = false,
    nomachineInstalled: Boolean = false,
    steamLinkInstalled: Boolean = false,
    embeddedStreamWebUrl: String? = null,
    embeddedStreamWebLabel: String = "",
    tailnetState: EmbeddedTailnetState = EmbeddedTailnetState(),
    wireguardState: EmbeddedWireGuardState = EmbeddedWireGuardState(),
    onOpenExtraExternalApp: (ExtraRemoteProtocol) -> Unit = {},
    onEmbedExtraWebClient: (ExtraRemoteProtocol) -> Unit = {},
    onEmbedSteamBigPicture: () -> Unit = {},
    onProbeExtraRemote: (ExtraRemoteProtocol) -> Unit = {},
    onToggleRemoteAppDisabled: (RemoteMode) -> Unit = {},
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onDiscoverSteamHosts: () -> Unit = {},
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onLaunchChromeRemote: () -> Unit = {},
    onOpenChromeRemoteInBrowser: () -> Unit = {},
    onOpenChromeRemoteStore: () -> Unit = {},
    vncFramebuffer: Bitmap? = null,
    vncConfig: VncConfig = VncConfig(),
    vncSessionState: VncSessionState = VncSessionState(),
    vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    onProbeVncHost: () -> Unit = {},
    onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit = {},
    freeRdpFramebuffer: Bitmap? = null,
    freeRdpConfig: FreeRdpConfig = FreeRdpConfig(),
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    freeRdpRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    onProbeFreeRdpHost: () -> Unit = {},
    onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var quickOverlayOpen by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var decoderSurface by remember { mutableStateOf<Surface?>(null) }
    var inlineWebViewRef by remember { mutableStateOf<WebView?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var liveStatusExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val viewportPrefs = remember(context) {
        context.getSharedPreferences(VIEWPORT_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var gestureHintDismissed by remember(viewportPrefs) {
        mutableStateOf(viewportPrefs.getBoolean(KEY_GESTURE_HINT_DISMISSED, false))
    }
    val dismissGestureHint: () -> Unit = remember(viewportPrefs) {
        {
            if (!gestureHintDismissed) {
                gestureHintDismissed = true
                viewportPrefs.edit().putBoolean(KEY_GESTURE_HINT_DISMISSED, true).apply()
            }
        }
    }

    val isCameraMode = uiState.streamConfig.mode == RemoteMode.REMOTE_CAM
    val isMoonlightMode = uiState.streamConfig.mode == RemoteMode.MOONLIGHT
    val isVideoMode = uiState.streamConfig.mode != RemoteMode.MIC_AUDIO
    val extraProto = uiState.streamConfig.mode.toExtraRemoteProtocolOrNull()
    val isInlineWebStreaming = isVideoMode && telemetry.isStreaming && extraProto != null && !embeddedStreamWebUrl.isNullOrBlank()
    val isDeskflowKvmStreaming = uiState.streamConfig.mode == RemoteMode.DESKFLOW && telemetry.isStreaming
    val isSteamLinkClientStreaming = uiState.streamConfig.mode == RemoteMode.STEAM_REMOTE &&
        (steamLinkState.isStreaming || steamLinkState.isConnected)
    val isSteamLinkVideoLive = uiState.streamConfig.mode == RemoteMode.STEAM_REMOTE &&
        steamLinkState.isStreaming && steamLinkState.decodedFrames > 0L
    val isLiveVideoViewport = isVideoMode && !isDeskflowKvmStreaming &&
        ((telemetry.isStreaming && !isInlineWebStreaming) || isSteamLinkVideoLive)
    LaunchedEffect(isLiveVideoViewport) {
        if (!isLiveVideoViewport) {
            liveStatusExpanded = false
        }
    }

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

    val activeStretchMode = if (isMoonlightMode) {
        moonlightVPlusConfig.videoStretchMode
    } else {
        MoonlightVideoStretchMode.FIT
    }
    val (streamScaleX, streamScaleY) = remember(
        viewportSize,
        latestVideoW,
        latestVideoH,
        effectiveRemoteRotationDeg,
        activeStretchMode
    ) {
        val vw = viewportSize.width.toFloat()
        val vh = viewportSize.height.toFloat()
        if (vw <= 0f || vh <= 0f || latestVideoW <= 0f || latestVideoH <= 0f) {
            1f to 1f
        } else {
            when (activeStretchMode) {
                MoonlightVideoStretchMode.STRETCH -> 1f to 1f
                MoonlightVideoStretchMode.FILL -> {
                    val norm = CameraRotationHelper.normalizeDegrees(effectiveRemoteRotationDeg)
                    val isQuarter = norm == 90 || norm == 270
                    val srcAspect = latestVideoW / latestVideoH
                    val viewAspect = vw / vh
                    if (isQuarter) {
                        val rotAspect = 1f / srcAspect
                        if (viewAspect > rotAspect) {
                            ((vw / rotAspect) / vw) to 1f
                        } else {
                            1f to ((vh * rotAspect) / vh)
                        }
                    } else {
                        if (viewAspect > srcAspect) {
                            1f to ((vw / srcAspect) / vh)
                        } else {
                            ((vh * srcAspect) / vw) to 1f
                        }
                    }
                }
                MoonlightVideoStretchMode.FIT -> CameraRotationHelper.computeRotatedFitScale(
                    viewWidth = vw,
                    viewHeight = vh,
                    contentWidth = latestVideoW,
                    contentHeight = latestVideoH,
                    rotationDeg = effectiveRemoteRotationDeg
                )
            }
        }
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
            AnimatedVisibility(
                visible = !isFullScreen && !topBarHidden,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                            if (telemetry.isStreaming && isVideoMode && !isInlineWebStreaming && !isDeskflowKvmStreaming) {
                                TelemetryPill(
                                    label = "${"%.0f".format(telemetry.fps)} FPS",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                                TelemetryPill(
                                    label = "${"%.1f".format(telemetry.decodeLatencyMs)} ms",
                                    dotColor = if (telemetry.decodeLatencyMs <= 16f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                )
                                TelemetryPill(
                                    label = "${"%.1f".format(telemetry.bitrateMbps)}M",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            } else if (isInlineWebStreaming && embeddedStreamWebLabel.isNotBlank()) {
                                TelemetryPill(
                                    label = embeddedStreamWebLabel,
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            } else if (!telemetry.isStreaming && isMoonlightMode) {
                                val moonlightPill = if (moonlightVPlusConfig.isSteamSelected() && moonlightVPlusConfig.steamAppId.isNotBlank()) {
                                    "Steam #${moonlightVPlusConfig.steamAppId}"
                                } else {
                                    moonlightVPlusConfig.selectedAppTitle.ifBlank { "Desktop" }
                                }
                                TelemetryPill(
                                    label = moonlightPill,
                                    dotColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.widthIn(max = 172.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onOpenTerminal != null) {
                                IconButton(
                                    onClick = onOpenTerminal,
                                    modifier = Modifier.testTag("stream_header_terminal_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Terminal,
                                        contentDescription = "Open Stream Terminal",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (onEnterFullScreen != null && uiState.streamConfig.mode != RemoteMode.MIC_AUDIO) {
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
                            val showStopInHeader = (telemetry.isStreaming || (isMoonlightMode && (moonlightSessionState.isConnected || moonlightSessionState.isConnecting))) &&
                                uiState.streamConfig.mode != RemoteMode.MIC_AUDIO
                            if (showStopInHeader) {
                                if (isInlineWebStreaming) {
                                    IconButton(
                                        onClick = { inlineWebViewRef?.reload() },
                                        modifier = Modifier.testTag("hud_inline_web_reload_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Reload",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                if (!isMoonlightMode && !isInlineWebStreaming && !isDeskflowKvmStreaming) {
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
            val showStandby = (!telemetry.isStreaming && !isSteamLinkVideoLive) ||
                uiState.streamConfig.mode == RemoteMode.MIC_AUDIO ||
                isDeskflowKvmStreaming ||
                (isSteamLinkClientStreaming && !isSteamLinkVideoLive)
            val viewportBoxModifier = when {
                fillViewportHeight -> Modifier
                    .fillMaxWidth()
                    .weight(1f)
                !showStandby && isVideoMode -> Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (topBarHidden) 16f / 9.2f else 16f / 10f)
                else -> Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
            }
            Box(
                modifier = viewportBoxModifier
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(isLiveVideoViewport, isMoonlightMode, isInlineWebStreaming, isDeskflowKvmStreaming) {
                        if (!isLiveVideoViewport) return@pointerInput
                        awaitEachGesture {
                            var multiTouchTriggered = false
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                if (event.changes.size >= 2 && !multiTouchTriggered) {
                                    multiTouchTriggered = true
                                    dismissGestureHint()
                                    if (!isMoonlightMode && !isInlineWebStreaming && !isDeskflowKvmStreaming) {
                                        quickOverlayOpen = !quickOverlayOpen
                                    }
                                }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
            ) {
                if (isInlineWebStreaming) {
                    ProxiedWebView(
                        initialUrl = embeddedStreamWebUrl.orEmpty(),
                        proxyRule = tailnetState.localProxyRule ?: wireguardState.localProxyRule,
                        autoSyncUrl = true,
                        sslProceedTestTag = "stream_inline_ssl_proceed",
                        sslCancelTestTag = "stream_inline_ssl_cancel",
                        onWebViewReady = { inlineWebViewRef = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("stream_inline_webview")
                    )
                } else if (uiState.streamConfig.mode == RemoteMode.VNC && telemetry.isStreaming && vncFramebuffer != null) {
                    val vncImg = remember(vncFramebuffer) { vncFramebuffer.asImageBitmap() }
                    Image(
                        bitmap = vncImg,
                        contentDescription = "Live VNC desktop framebuffer",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(vncFramebuffer.width, vncFramebuffer.height) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val vw = size.width.toFloat().coerceAtLeast(1f)
                                    val vh = size.height.toFloat().coerceAtLeast(1f)
                                    val fbAspect = vncFramebuffer.width.toFloat().coerceAtLeast(1f) /
                                        vncFramebuffer.height.toFloat().coerceAtLeast(1f)
                                    val viewAspect = vw / vh
                                    val drawW = if (viewAspect > fbAspect) vh * fbAspect else vw
                                    val drawH = if (viewAspect > fbAspect) vh else vw / fbAspect
                                    val offX = (vw - drawW) * 0.5f
                                    val offY = (vh - drawH) * 0.5f
                                    fun toNorm(pos: Offset): Pair<Float, Float> =
                                        ((pos.x - offX) / drawW.coerceAtLeast(1f)).coerceIn(0f, 1f) to
                                            ((pos.y - offY) / drawH.coerceAtLeast(1f)).coerceIn(0f, 1f)

                                    val (dx, dy) = toNorm(down.position)
                                    latestOnSendTouch(MotionEvent.ACTION_DOWN, dx, dy)
                                    var lastX = dx
                                    var lastY = dy
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        val (nx, ny) = toNorm(change.position)
                                        lastX = nx
                                        lastY = ny
                                        if (change.pressed) {
                                            latestOnSendTouch(MotionEvent.ACTION_MOVE, nx, ny)
                                        } else {
                                            latestOnSendTouch(MotionEvent.ACTION_UP, nx, ny)
                                            break
                                        }
                                    }
                                    if (!currentEvent.changes.any { it.pressed }) {
                                        latestOnSendTouch(MotionEvent.ACTION_UP, lastX, lastY)
                                    }
                                }
                            }
                            .testTag("stream_vnc_framebuffer")
                    )
                } else if (uiState.streamConfig.mode == RemoteMode.VNC && telemetry.isStreaming && vncFramebuffer == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = vncSessionState.statusDetail.ifBlank { "Receiving VNC desktop framebuffer…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (uiState.streamConfig.mode == RemoteMode.RDP && telemetry.isStreaming && freeRdpFramebuffer != null) {
                    val rdpImg = remember(freeRdpFramebuffer) { freeRdpFramebuffer.asImageBitmap() }
                    Image(
                        bitmap = rdpImg,
                        contentDescription = "Live Windows RD framebuffer",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(freeRdpFramebuffer.width, freeRdpFramebuffer.height) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val vw = size.width.toFloat().coerceAtLeast(1f)
                                    val vh = size.height.toFloat().coerceAtLeast(1f)
                                    val fbAspect = freeRdpFramebuffer.width.toFloat().coerceAtLeast(1f) /
                                        freeRdpFramebuffer.height.toFloat().coerceAtLeast(1f)
                                    val viewAspect = vw / vh
                                    val drawW = if (viewAspect > fbAspect) vh * fbAspect else vw
                                    val drawH = if (viewAspect > fbAspect) vh else vw / fbAspect
                                    val offX = (vw - drawW) * 0.5f
                                    val offY = (vh - drawH) * 0.5f
                                    fun toNorm(pos: Offset): Pair<Float, Float> =
                                        ((pos.x - offX) / drawW.coerceAtLeast(1f)).coerceIn(0f, 1f) to
                                            ((pos.y - offY) / drawH.coerceAtLeast(1f)).coerceIn(0f, 1f)

                                    val (dx, dy) = toNorm(down.position)
                                    latestOnSendTouch(MotionEvent.ACTION_DOWN, dx, dy)
                                    var lastX = dx
                                    var lastY = dy
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        val (nx, ny) = toNorm(change.position)
                                        lastX = nx
                                        lastY = ny
                                        if (change.pressed) {
                                            latestOnSendTouch(MotionEvent.ACTION_MOVE, nx, ny)
                                        } else {
                                            latestOnSendTouch(MotionEvent.ACTION_UP, nx, ny)
                                            break
                                        }
                                    }
                                    if (!currentEvent.changes.any { it.pressed }) {
                                        latestOnSendTouch(MotionEvent.ACTION_UP, lastX, lastY)
                                    }
                                }
                            }
                            .testTag("stream_rdp_framebuffer")
                    )
                } else if (uiState.streamConfig.mode == RemoteMode.RDP && telemetry.isStreaming && freeRdpFramebuffer == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = freeRdpSessionState.statusDetail.ifBlank { "Receiving RDP desktop graphics…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (isVideoMode && ((telemetry.isStreaming && !isDeskflowKvmStreaming) || isSteamLinkClientStreaming || (isMoonlightMode && (moonlightSessionState.isConnected || moonlightSessionState.isConnecting)))) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                textureViewRef = this
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                        textureViewRef = this@apply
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
                                        if (textureViewRef === this@apply) {
                                            textureViewRef = null
                                        }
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
                        modifier = (if (fillViewportHeight) {
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth().heightIn(min = 240.dp)
                        })
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (telemetry.isStreaming) 0.92f else 0.96f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                            val audioSrc = uiState.streamConfig.audioSource
                            val isMic = audioSrc == AudioSourceType.MIC
                            val audioAccent = if (isMic) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            val audioSrcLabel = if (isMic) {
                                stringResource(R.string.stream_audio_src_mic)
                            } else {
                                stringResource(R.string.stream_audio_src_output)
                            }
                            val audioSrcDesc = if (isMic) {
                                stringResource(R.string.stream_audio_src_mic_desc)
                            } else {
                                stringResource(R.string.stream_audio_src_output_desc)
                            }
                            val effectiveCodecLabel = when {
                                telemetry.transportLabel.contains("sndcpy", ignoreCase = true) ->
                                    "sndcpy Raw PCM 48kHz"
                                telemetry.transportLabel.contains("PCM", ignoreCase = true) ->
                                    "Raw PCM 48kHz"
                                telemetry.codecName.isNotBlank() && telemetry.codecName != "None" ->
                                    telemetry.codecName
                                else -> uiState.streamConfig.audioCodec.label
                            }
                            Icon(
                                imageVector = if (isMic) Icons.Filled.Mic else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = audioAccent,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.stream_audio_mode_header, audioSrcLabel.uppercase()),
                                style = MaterialTheme.typography.labelLarge,
                                color = audioAccent,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = audioSrcDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            AudioLevelMeter(db = telemetry.audioLevelDb)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${"%.1f".format(telemetry.audioLevelDb)} dBFS • $effectiveCodecLabel",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (telemetry.isStreaming) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AudioSourceType.entries.forEach { src ->
                                        val srcChipLabel = when (src) {
                                            AudioSourceType.OUTPUT -> stringResource(R.string.stream_audio_src_output)
                                            AudioSourceType.PLAYBACK -> src.label
                                            AudioSourceType.MIC -> stringResource(R.string.stream_audio_src_mic)
                                        }
                                        FilterChip(
                                            selected = audioSrc == src,
                                            onClick = { onApplyLiveConfigChange { it.copy(audioSource = src) } },
                                            label = {
                                                Text(
                                                    text = srcChipLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("active_audio_src_${src.id}")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AudioCodecType.entries.forEach { codec ->
                                        val shortLabel = when (codec) {
                                            AudioCodecType.OPUS -> "Opus"
                                            AudioCodecType.AAC -> "AAC"
                                            AudioCodecType.RAW_PCM -> "Raw PCM"
                                        }
                                        FilterChip(
                                            selected = uiState.streamConfig.audioCodec == codec,
                                            onClick = { onApplyLiveConfigChange { it.copy(audioCodec = codec) } },
                                            label = {
                                                Text(
                                                    text = shortLabel,
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("active_audio_codec_${codec.id}")
                                        )
                                    }
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.MOONLIGHT) {
                            val activeSavedHost = moonlightVPlusConfig.activeSavedHost()
                            val resolvedLan = sunshineHost.ifBlank { activeSavedHost?.lanHost.orEmpty() }
                            val resolvedTailnet = moonlightVPlusConfig.tailnetHost.ifBlank {
                                activeSavedHost?.tailnetHost.orEmpty()
                            }
                            val resolvedWireGuard = moonlightVPlusConfig.wireguardHost.ifBlank {
                                activeSavedHost?.wireguardHost.orEmpty()
                            }.ifBlank { fallbackWireGuardIp }
                            val activeHost = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                                lanHost = resolvedLan,
                                tailnetHost = resolvedTailnet,
                                wireguardHost = resolvedWireGuard
                            )
                            val routeLabel = when (moonlightVPlusConfig.hostRoute) {
                                MoonlightHostRoute.TAILNET -> "Tailnet"
                                MoonlightHostRoute.WIREGUARD -> "WireGuard"
                                MoonlightHostRoute.LAN -> "LAN"
                                MoonlightHostRoute.AUTO_DUAL -> stringResource(R.string.label_auto)
                            }
                            val info = moonlightSessionState.hostInfo
                            val probeMatchesHost = info != null && (
                                info.host.equals(resolvedLan.trim(), ignoreCase = true) ||
                                    info.host.equals(resolvedTailnet.trim(), ignoreCase = true) ||
                                    (resolvedWireGuard.isNotBlank() && info.host.equals(resolvedWireGuard.trim(), ignoreCase = true)) ||
                                    activeSavedHost?.matchesIdentity(info) == true
                                )
                            val isHostPaired = (info?.isPaired == true && probeMatchesHost) ||
                                (activeSavedHost?.isPaired == true && !(probeMatchesHost && info?.isPaired == false))
                            val hostTitle = info?.hostName?.takeIf { probeMatchesHost && it.isNotBlank() }
                                ?: activeSavedHost?.displayLabel()?.takeIf { it.isNotBlank() }
                                ?: activeHost.ifBlank { "MOONLIGHT" }
                            val preferExternalApp =
                                moonlightRoutingPreference == ClientRoutingPreference.EXTERNAL_APP

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = hostTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(8.dp))
                                TelemetryPill(
                                    label = when {
                                        preferExternalApp -> "EXTERNAL"
                                        moonlightSessionState.activePairPin != null ->
                                            "PIN ${moonlightSessionState.activePairPin}"
                                        moonlightSessionState.isStreaming -> "STREAMING"
                                        moonlightSessionState.isConnected -> "CONNECTED"
                                        moonlightSessionState.isConnecting -> "CONNECTING"
                                        isHostPaired -> "PAIRED"
                                        probeMatchesHost && info?.isPaired == false -> "UNPAIRED"
                                        else -> "STANDBY"
                                    },
                                    dotColor = when {
                                        preferExternalApp -> MaterialTheme.colorScheme.secondary
                                        moonlightSessionState.activePairPin != null -> MaterialTheme.colorScheme.tertiary
                                        moonlightSessionState.isStreaming || moonlightSessionState.isConnected -> MaterialTheme.colorScheme.secondary
                                        moonlightSessionState.isConnecting -> MaterialTheme.colorScheme.tertiary
                                        isHostPaired -> MaterialTheme.colorScheme.primary
                                        probeMatchesHost -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            val specSummary = buildString {
                                if (activeHost.isNotBlank()) append("$routeLabel · $activeHost  •  ")
                                append("${uiState.streamConfig.width}×${uiState.streamConfig.height}")
                                append(" · ${StreamConfig.formatFpsLabel(uiState.streamConfig.maxFps)}")
                                append(" · ${moonlightVPlusConfig.preferredCodec.label}")
                            }
                            Text(
                                text = specSummary,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (preferExternalApp) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Configure hosts, pairing & stream settings inside the Moonlight app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (moonlightSessionState.activePairPin != null) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("preview_moonlight_pin_banner")
                                ) {
                                    Text(
                                        text = "Enter PIN ${moonlightSessionState.activePairPin} in Sunshine Web UI",
                                        style = MonoTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (moonlightSessionState.apps.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    moonlightSessionState.apps.forEach { app ->
                                        FilterChip(
                                            selected = moonlightVPlusConfig.selectedAppId == app.id,
                                            onClick = { onSelectMoonlightApp(app) },
                                            label = {
                                                Text(
                                                    text = app.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("preview_sunshine_app_${app.id}")
                                        )
                                    }
                                }
                                if (!moonlightSessionState.error.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = moonlightSessionState.error.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("preview_moonlight_error_text")
                                    )
                                    if (isLaunchPermissionErrorMessage(moonlightSessionState.error)) {
                                        Spacer(Modifier.height(4.dp))
                                        FilledTonalButton(
                                            onClick = onOpenSunshineWebUi,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("preview_moonlight_open_webui_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Language,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.moonlight_host_permissions_btn), maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = moonlightSessionState.error ?: telemetry.statusDetail.ifBlank {
                                        stringResource(R.string.moonlight_ready_sunshine)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (moonlightSessionState.error != null) {
                                        MaterialTheme.colorScheme.error
                                    } else if (moonlightSessionState.isConnected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = if (moonlightSessionState.error != null) 4 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("preview_moonlight_error_text")
                                )
                                if (isLaunchPermissionErrorMessage(moonlightSessionState.error)) {
                                    Spacer(Modifier.height(4.dp))
                                    FilledTonalButton(
                                        onClick = onOpenSunshineWebUi,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_moonlight_open_webui_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Language,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.moonlight_host_permissions_btn), maxLines = 1, softWrap = false)
                                    }
                                }
                                if (info != null && probeMatchesHost) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (info.supportsHevc) {
                                            TelemetryPill(label = "HEVC", dotColor = MaterialTheme.colorScheme.primary)
                                        }
                                        if (info.supportsAv1) {
                                            TelemetryPill(label = "AV1", dotColor = MaterialTheme.colorScheme.primary)
                                        }
                                        if (info.supportsHdr) {
                                            TelemetryPill(label = "HDR", dotColor = MaterialTheme.colorScheme.tertiary)
                                        }
                                        if (moonlightVPlusConfig.virtualDisplayOnHost) {
                                            TelemetryPill(label = "V-Display", dotColor = MaterialTheme.colorScheme.secondary)
                                        }
                                    }
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.RDP) {
                            val activeRdpHost = freeRdpConfig.resolveEndpoint(
                                fallbackLan = sunshineHost,
                                fallbackTailnet = moonlightVPlusConfig.tailnetHost,
                                fallbackWg = fallbackWireGuardIp
                            ).trim()
                            val preferExternalRdp = freeRdpRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
                            var standbyCredsOpen by remember(freeRdpSessionState.needsCredentials) {
                                mutableStateOf(freeRdpSessionState.needsCredentials)
                            }
                            var standbyUserDraft by remember(freeRdpSessionState.needsCredentials) {
                                mutableStateOf(freeRdpConfig.username)
                            }
                            var standbyDomainDraft by remember(freeRdpSessionState.needsCredentials) {
                                mutableStateOf(freeRdpConfig.domain)
                            }
                            var standbyPassDraft by remember(freeRdpSessionState.needsCredentials) {
                                mutableStateOf(freeRdpConfig.password)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "WINDOWS RD",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TelemetryPill(
                                    label = when {
                                        preferExternalRdp -> "EXTERNAL"
                                        freeRdpSessionState.isConnecting -> "CONNECTING"
                                        freeRdpSessionState.needsCredentials -> "SIGN IN"
                                        freeRdpSessionState.negotiatedProtocol.isNotBlank() -> freeRdpSessionState.negotiatedProtocol
                                        else -> "RDP"
                                    },
                                    dotColor = when {
                                        freeRdpSessionState.needsCredentials -> MaterialTheme.colorScheme.tertiary
                                        freeRdpSessionState.isConnected -> MaterialTheme.colorScheme.secondary
                                        freeRdpSessionState.error != null -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail.ifBlank { "Built-in RDP (NLA / TLS) or External App" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!freeRdpSessionState.error.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeRdpHost.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                TelemetryPill(
                                    label = "${freeRdpConfig.hostRoute.label}: $activeRdpHost:${freeRdpConfig.port}",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!preferExternalRdp && (standbyCredsOpen || freeRdpSessionState.needsCredentials)) {
                                Spacer(Modifier.height(8.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth(0.92f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = standbyUserDraft,
                                            onValueChange = { standbyUserDraft = it },
                                            label = { Text("Username", maxLines = 1) },
                                            singleLine = true,
                                            textStyle = MonoTextStyle,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("stream_rdp_standby_user_input")
                                        )
                                        OutlinedTextField(
                                            value = standbyDomainDraft,
                                            onValueChange = { standbyDomainDraft = it },
                                            label = { Text("Domain", maxLines = 1) },
                                            singleLine = true,
                                            textStyle = MonoTextStyle,
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .testTag("stream_rdp_standby_domain_input")
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = standbyPassDraft,
                                            onValueChange = { standbyPassDraft = it },
                                            label = { Text("Password", maxLines = 1) },
                                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                            singleLine = true,
                                            textStyle = MonoTextStyle,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("stream_rdp_standby_password_input")
                                        )
                                        FilledTonalButton(
                                            enabled = standbyUserDraft.isNotBlank() && standbyPassDraft.isNotEmpty(),
                                            onClick = {
                                                val u = standbyUserDraft.trim()
                                                val d = standbyDomainDraft.trim()
                                                val p = standbyPassDraft
                                                onUpdateFreeRdpConfig { it.copy(username = u, domain = d, password = p) }
                                                standbyCredsOpen = false
                                                onStartStream()
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("stream_rdp_standby_connect_btn")
                                        ) {
                                            Text("Connect", maxLines = 1)
                                        }
                                    }
                                }
                            } else if (!preferExternalRdp && activeRdpHost.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = onProbeFreeRdpHost,
                                        enabled = !freeRdpSessionState.isProbing,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_rdp_standby_ping_btn")
                                    ) {
                                        Text(
                                            text = if (freeRdpSessionState.isProbing) "Pinging…" else "Ping :${freeRdpConfig.port}",
                                            style = MonoTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            standbyUserDraft = freeRdpConfig.username
                                            standbyDomainDraft = freeRdpConfig.domain
                                            standbyPassDraft = freeRdpConfig.password
                                            standbyCredsOpen = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_rdp_standby_creds_btn")
                                    ) {
                                        Text(
                                            text = if (freeRdpConfig.username.isNotBlank() && freeRdpConfig.password.isNotEmpty()) {
                                                "Credentials ✓"
                                            } else {
                                                "Credentials"
                                            },
                                            style = MonoTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.VNC) {
                            val activeVncHost = vncConfig.resolveEndpoint(
                                fallbackLan = sunshineHost,
                                fallbackTailnet = moonlightVPlusConfig.tailnetHost,
                                fallbackWg = fallbackWireGuardIp
                            ).trim()
                            val preferExternalVnc = vncRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
                            var standbyPwOpen by remember(vncSessionState.needsPassword) {
                                mutableStateOf(vncSessionState.needsPassword)
                            }
                            var standbyPwDraft by remember(vncSessionState.needsPassword) {
                                mutableStateOf(vncConfig.password)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = vncSessionState.desktopName.ifBlank { "VNC (RFB)" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TelemetryPill(
                                    label = when {
                                        preferExternalVnc -> "EXTERNAL"
                                        vncSessionState.isConnecting -> "CONNECTING"
                                        vncSessionState.needsPassword -> "AUTH"
                                        vncSessionState.rfbVersion.isNotBlank() -> vncSessionState.rfbVersion
                                        else -> "RFB"
                                    },
                                    dotColor = when {
                                        vncSessionState.needsPassword -> MaterialTheme.colorScheme.tertiary
                                        vncSessionState.isConnected -> MaterialTheme.colorScheme.secondary
                                        vncSessionState.error != null -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail.ifBlank { "VNC (Built-in or App)" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!vncSessionState.error.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeVncHost.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                val secSummary = if (vncSessionState.securityTypes.isNotEmpty()) {
                                    " · ${vncSessionState.securityTypes.joinToString("/")}"
                                } else ""
                                TelemetryPill(
                                    label = "${vncConfig.hostRoute.label}: $activeVncHost:${vncConfig.port}$secSummary",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!preferExternalVnc && (standbyPwOpen || vncSessionState.needsPassword)) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(0.9f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = standbyPwDraft,
                                        onValueChange = { standbyPwDraft = it },
                                        label = { Text("VNC Password", maxLines = 1) },
                                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                        singleLine = true,
                                        textStyle = MonoTextStyle,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("stream_vnc_standby_password_input")
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val pw = standbyPwDraft
                                            onUpdateVncConfig { it.copy(password = pw) }
                                            standbyPwOpen = false
                                            onStartStream()
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_vnc_standby_password_connect")
                                    ) {
                                        Text("Connect", maxLines = 1)
                                    }
                                }
                            } else if (!preferExternalVnc && activeVncHost.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = onProbeVncHost,
                                        enabled = !vncSessionState.isProbing,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_vnc_standby_ping_btn")
                                    ) {
                                        Text(
                                            text = if (vncSessionState.isProbing) "Pinging…" else "Ping :${vncConfig.port}",
                                            style = MonoTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            standbyPwDraft = vncConfig.password
                                            standbyPwOpen = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_vnc_standby_password_btn")
                                    ) {
                                        Text(
                                            text = if (vncConfig.password.isNotEmpty()) "Password ✓" else "Password",
                                            style = MonoTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.CHROME_REMOTE) {
                            val chromeDisabled = RemoteMode.CHROME_REMOTE.id in extraRemoteConfig.disabledProtocols
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "CHROME RD",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (chromeDisabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                TelemetryPill(
                                    label = if (chromeDisabled) "DISABLED" else "APP / WEB",
                                    dotColor = if (chromeDisabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (chromeDisabled) {
                                    "Chrome Remote Desktop is disabled"
                                } else {
                                    telemetry.statusDetail.ifBlank { "Launch Chrome Remote Desktop app or browser" }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (extraProto != null) {
                            val isDisabled = extraRemoteConfig.isProtocolDisabled(extraProto)
                            val matchesState = extraRemoteState.activeProtocol == extraProto
                            val summary = extraRemoteConfig.buildEndpointSummary(
                                protocolOverride = extraProto,
                                fallbackLan = sunshineHost,
                                fallbackTailnet = moonlightVPlusConfig.tailnetHost,
                                fallbackWg = fallbackWireGuardIp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = extraProto.label.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDisabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                TelemetryPill(
                                    label = when {
                                        isDisabled -> "DISABLED"
                                        isSteamLinkVideoLive -> "${"%.0f".format(steamLinkState.fps)} FPS · ${"%.0f".format(steamLinkState.rttMs)}ms"
                                        isSteamLinkClientStreaming -> "RTP :${steamLinkState.localVideoPort.takeIf { it > 0 } ?: 27031} · ${"%.0f".format(steamLinkState.rttMs)}ms"
                                        extraProto == ExtraRemoteProtocol.STEAM_REMOTE && steamLinkState.activePairPin != null ->
                                            "PIN ${steamLinkState.activePairPin}"
                                        extraProto == ExtraRemoteProtocol.STEAM_REMOTE && steamLinkState.discoveredHosts.isNotEmpty() ->
                                            "${steamLinkState.discoveredHosts.size} LAN"
                                        isDeskflowKvmStreaming -> "KVM LIVE"
                                        matchesState && extraRemoteState.latencyMs != null -> "${extraRemoteState.latencyMs}ms"
                                        matchesState && extraRemoteState.isReachable -> "ONLINE"
                                        else -> "STANDBY"
                                    },
                                    dotColor = when {
                                        isDisabled -> MaterialTheme.colorScheme.error
                                        isSteamLinkClientStreaming || isDeskflowKvmStreaming || (matchesState && extraRemoteState.isReachable) ->
                                            MaterialTheme.colorScheme.secondary
                                        extraProto == ExtraRemoteProtocol.STEAM_REMOTE && steamLinkState.activePairPin != null ->
                                            MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isSteamLinkClientStreaming) {
                                    buildString {
                                        append(steamLinkState.activeHostName.ifBlank { steamLinkState.activeHost })
                                        append(" · ")
                                        append(steamLinkState.activeCodec)
                                        append(" · ")
                                        append("${"%.1f".format(steamLinkState.estimatedBitrateMbps)} Mbps")
                                        if (steamLinkState.activeLaunchUri.isNotBlank()) {
                                            append(" · ${steamLinkState.activeLaunchUri}")
                                        }
                                    }
                                } else {
                                    summary
                                },
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            val detailMsg = when {
                                isDisabled -> "${extraProto.label} is disabled"
                                extraProto == ExtraRemoteProtocol.STEAM_REMOTE && !steamLinkState.error.isNullOrBlank() ->
                                    steamLinkState.error
                                extraProto == ExtraRemoteProtocol.STEAM_REMOTE && steamLinkState.activePairPin != null ->
                                    "Enter PIN ${steamLinkState.activePairPin} on Steam host to pair"
                                isSteamLinkClientStreaming ->
                                    steamLinkState.statusMessage.ifBlank { "Steam Link client active" }
                                matchesState && !extraRemoteState.error.isNullOrBlank() -> extraRemoteState.error
                                else -> telemetry.statusDetail.ifBlank { extraProto.transportSummary }
                            }
                            Text(
                                text = detailMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDisabled ||
                                    (extraProto == ExtraRemoteProtocol.STEAM_REMOTE && !steamLinkState.error.isNullOrBlank()) ||
                                    (matchesState && !extraRemoteState.error.isNullOrBlank())
                                ) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            val targetLabel = connectedEndpoint
                                ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" }
                            Text(
                                text = uiState.streamConfig.mode.title.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            if (targetLabel != null) {
                                TelemetryPill(
                                    label = targetLabel,
                                    dotColor = if (connectedEndpoint != null) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.stream_select_device_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }

                        val isPairingStage = moonlightSessionState.isPairing ||
                            moonlightSessionState.activePairPin != null ||
                            steamLinkState.activePairPin != null
                        val isProbingStage = moonlightSessionState.isQueryingHost ||
                            steamLinkState.isDiscovering ||
                            (extraProto != null && extraRemoteState.isBusy && extraRemoteState.activeProtocol == extraProto)
                        val detailLower = telemetry.statusDetail.lowercase()
                        val isHandshaking = isPairingStage ||
                            isProbingStage ||
                            (isSteamLinkClientStreaming && !isSteamLinkVideoLive) ||
                            detailLower.contains("connecting") ||
                            detailLower.contains("handshak") ||
                            detailLower.contains("negoti") ||
                            detailLower.contains("starting") ||
                            detailLower.contains("reconnecting") ||
                            detailLower.contains("pairing") ||
                            detailLower.contains("probing")
                        if (isHandshaking) {
                            Spacer(Modifier.height(10.dp))
                            val isDesktopProtocol = uiState.streamConfig.mode == RemoteMode.RDP ||
                                uiState.streamConfig.mode == RemoteMode.VNC ||
                                uiState.streamConfig.mode == RemoteMode.XPRA ||
                                uiState.streamConfig.mode == RemoteMode.SELKIES
                            val stageLabels = if (isDesktopProtocol) {
                                listOf("Connect", "Auth", "Desktop")
                            } else {
                                listOf("Pairing", "Video", "Audio")
                            }
                            val activeStageIdx = when {
                                detailLower.contains("audio") || detailLower.contains("desktop") || detailLower.contains("final") -> 2
                                isSteamLinkClientStreaming || detailLower.contains("video") || detailLower.contains("starting") || detailLower.contains("auth") -> 1
                                else -> 0
                            }
                            ViewportConnectionStageCues(
                                stages = stageLabels,
                                activeIndex = activeStageIdx
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        if (extraProto != null) {
                            val isDisabled = extraRemoteConfig.isProtocolDisabled(extraProto)
                            val matchesState = extraRemoteState.activeProtocol == extraProto
                            val appInstalled = when (extraProto) {
                                ExtraRemoteProtocol.RUSTDESK -> rustdeskInstalled
                                ExtraRemoteProtocol.NOMACHINE -> nomachineInstalled
                                ExtraRemoteProtocol.STEAM_REMOTE -> steamLinkInstalled
                                else -> false
                            }
                            val preferExternal = extraProto.hasExternalApp &&
                                extraRemoteConfig.routingPreference == ClientRoutingPreference.EXTERNAL_APP
                            if (isDisabled) {
                                Button(
                                    onClick = { onToggleRemoteAppDisabled(uiState.streamConfig.mode) },
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_extra_enable_button")
                                ) {
                                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enable ${extraProto.label}", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            } else if (isDeskflowKvmStreaming) {
                                Button(
                                    onClick = onStopStream,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_toggle_button")
                                ) {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Disconnect KVM", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (extraProto != ExtraRemoteProtocol.DESKFLOW && !preferExternal) {
                                        OutlinedButton(
                                            onClick = { onProbeExtraRemote(extraProto) },
                                            enabled = !(extraRemoteState.isBusy && matchesState),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("stream_extra_ping_btn")
                                        ) {
                                            if (extraRemoteState.isBusy && matchesState) {
                                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text("Ping", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    when (extraProto) {
                                        ExtraRemoteProtocol.XPRA,
                                        ExtraRemoteProtocol.SELKIES -> {
                                            Button(
                                                onClick = { onEmbedExtraWebClient(extraProto) },
                                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("stream_toggle_button")
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(extraProto.label, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                        ExtraRemoteProtocol.RUSTDESK,
                                        ExtraRemoteProtocol.NOMACHINE -> {
                                            Button(
                                                onClick = {
                                                    if (preferExternal) onOpenExtraExternalApp(extraProto)
                                                    else onEmbedExtraWebClient(extraProto)
                                                },
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("stream_toggle_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (preferExternal) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (preferExternal) {
                                                        if (appInstalled) "Open ${extraProto.label}" else "Get ${extraProto.label}"
                                                    } else {
                                                        extraProto.label
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                            if (!preferExternal) {
                                                FilledTonalButton(
                                                    onClick = { onOpenExtraExternalApp(extraProto) },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("stream_extra_secondary_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (appInstalled) extraProto.label else "Get App",
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                        ExtraRemoteProtocol.DESKFLOW -> {
                                            Button(
                                                onClick = onStartStream,
                                                enabled = !(extraRemoteState.isBusy && matchesState),
                                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("stream_toggle_button")
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Connect KVM", fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                        ExtraRemoteProtocol.STEAM_REMOTE -> {
                                            val preferExternalSteam = extraRemoteConfig.routingPreference == ClientRoutingPreference.EXTERNAL_APP
                                            if (isSteamLinkClientStreaming) {
                                                Button(
                                                    onClick = onDisconnectSteamClient,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.error,
                                                        contentColor = MaterialTheme.colorScheme.onError
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("stream_toggle_button")
                                                ) {
                                                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Disconnect", fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                                FilledTonalButton(
                                                    onClick = onEmbedSteamBigPicture,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("stream_extra_secondary_btn")
                                                ) {
                                                    Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Moonlight", maxLines = 1)
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (preferExternalSteam) {
                                                            onOpenExtraExternalApp(ExtraRemoteProtocol.STEAM_REMOTE)
                                                        } else {
                                                            onConnectSteamClient("", moonlightVPlusConfig.steamAppId.trim())
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("stream_toggle_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (preferExternalSteam) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.PlayArrow,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = if (preferExternalSteam) {
                                                            if (steamLinkInstalled) "Open Steam Link" else "Get Steam Link"
                                                        } else {
                                                            "Steam Link"
                                                        },
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                                FilledTonalButton(
                                                    onClick = { onPairSteamHost("") },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("stream_viewport_steam_pair_btn")
                                                ) {
                                                    Text(
                                                        text = steamLinkState.activePairPin?.let { "PIN $it" } ?: "Pair PIN",
                                                        style = MonoTextStyle,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                                if (!preferExternalSteam) {
                                                    FilledTonalButton(
                                                        onClick = onEmbedSteamBigPicture,
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("stream_extra_secondary_btn")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.SportsEsports,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Moonlight", maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.CHROME_REMOTE &&
                            RemoteMode.CHROME_REMOTE.id in extraRemoteConfig.disabledProtocols
                        ) {
                            Button(
                                onClick = { onToggleRemoteAppDisabled(RemoteMode.CHROME_REMOTE) },
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("stream_chrome_enable_button")
                            ) {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Enable Chrome RD", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.CHROME_REMOTE) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onLaunchChromeRemote,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_chrome_open_app_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.chrome_rd_open_app_btn),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onOpenChromeRemoteInBrowser,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_chrome_open_browser_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Language,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.chrome_rd_open_browser_btn),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenChromeRemoteStore,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_chrome_get_app_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.chrome_rd_get_app_btn),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.MOONLIGHT && !telemetry.isStreaming) {
                            val activeSavedHost = moonlightVPlusConfig.activeSavedHost()
                            val resolvedLan = sunshineHost.ifBlank { activeSavedHost?.lanHost.orEmpty() }
                            val resolvedTailnet = moonlightVPlusConfig.tailnetHost.ifBlank {
                                activeSavedHost?.tailnetHost.orEmpty()
                            }
                            val resolvedWireGuard = moonlightVPlusConfig.wireguardHost.ifBlank {
                                activeSavedHost?.wireguardHost.orEmpty()
                            }.ifBlank { fallbackWireGuardIp }
                            val activeHost = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                                lanHost = resolvedLan,
                                tailnetHost = resolvedTailnet,
                                wireguardHost = resolvedWireGuard
                            )
                            val info = moonlightSessionState.hostInfo
                            val probeMatchesHost = info != null && (
                                info.host.equals(resolvedLan.trim(), ignoreCase = true) ||
                                    info.host.equals(resolvedTailnet.trim(), ignoreCase = true) ||
                                    (resolvedWireGuard.isNotBlank() && info.host.equals(resolvedWireGuard.trim(), ignoreCase = true)) ||
                                    activeSavedHost?.matchesIdentity(info) == true
                                )
                            val isHostPaired = (info?.isPaired == true && probeMatchesHost) ||
                                (activeSavedHost?.isPaired == true && !(probeMatchesHost && info?.isPaired == false))
                            val preferExternalApp =
                                moonlightRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
                            val showEmbedded = !preferExternalApp && (moonlightModuleReady ||
                                moonlightRoutingPreference == ClientRoutingPreference.EMBEDDED)
                            val appLabel = if (moonlightVPlusConfig.isSteamSelected() && moonlightVPlusConfig.steamAppId.isNotBlank()) {
                                "Steam #${moonlightVPlusConfig.steamAppId}"
                            } else {
                                moonlightVPlusConfig.selectedAppTitle.ifBlank { "Stream" }
                            }
                            val needsPairingFlow = showEmbedded && !isHostPaired
                            val hasActivePin = moonlightSessionState.activePairPin != null
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (showEmbedded && activeHost.isNotBlank() && moonlightSessionState.isPairing) {
                                    OutlinedButton(
                                        onClick = { onPairMoonlightHost(activeHost) },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_moonlight_pair_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.moonlight_cancel_pair),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                } else if (showEmbedded && activeHost.isNotBlank() && moonlightSessionState.apps.isEmpty()) {
                                    OutlinedButton(
                                        onClick = { onProbeMoonlightHost(activeHost) },
                                        enabled = !moonlightSessionState.isQueryingHost,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_moonlight_ping_btn")
                                    ) {
                                        if (moonlightSessionState.isQueryingHost) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.moonlight_ping_short),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Button(
                                    onClick = onStartStream,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = when {
                                            preferExternalApp -> Icons.AutoMirrored.Filled.OpenInNew
                                            needsPairingFlow || hasActivePin -> Icons.Filled.Key
                                            else -> Icons.Filled.PlayArrow
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    val pairPin = moonlightSessionState.activePairPin
                                    Text(
                                        text = when {
                                            preferExternalApp -> stringResource(R.string.moonlight_open_app_btn)
                                            pairPin != null ->
                                                stringResource(
                                                    R.string.moonlight_copy_pin_code_open_host,
                                                    pairPin
                                                )
                                            needsPairingFlow && activeHost.isNotBlank() ->
                                                stringResource(R.string.moonlight_copy_pin_open_host)
                                            moonlightSessionState.apps.isNotEmpty() || moonlightVPlusConfig.isSteamSelected() ->
                                                stringResource(R.string.moonlight_launch_app_fmt, appLabel)
                                            else -> stringResource(R.string.action_start_stream)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else {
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
                if (isLiveVideoViewport) {
                    ViewportLiveStatusStrip(
                        telemetry = telemetry,
                        expanded = liveStatusExpanded,
                        onToggleExpanded = { liveStatusExpanded = !liveStatusExpanded },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    )
                    ViewportCornerQuickActions(
                        showPip = onEnterPipMode != null,
                        showScreenshot = textureViewRef != null ||
                            (uiState.streamConfig.mode == RemoteMode.VNC && vncFramebuffer != null) ||
                            (uiState.streamConfig.mode == RemoteMode.RDP && freeRdpFramebuffer != null),
                        onEnterPipMode = { onEnterPipMode?.invoke() },
                        onCaptureScreenshot = {
                            val bmp = try {
                                if (uiState.streamConfig.mode == RemoteMode.VNC && vncFramebuffer != null) {
                                    vncFramebuffer.copy(Bitmap.Config.ARGB_8888, false)
                                } else if (uiState.streamConfig.mode == RemoteMode.RDP && freeRdpFramebuffer != null) {
                                    freeRdpFramebuffer.copy(Bitmap.Config.ARGB_8888, false)
                                } else {
                                    textureViewRef?.bitmap
                                }
                            } catch (_: Throwable) {
                                null
                            }
                            if (bmp == null) {
                                Toast.makeText(context, "Screenshot unavailable right now", Toast.LENGTH_SHORT).show()
                            } else {
                                coroutineScope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        saveViewportBitmapToGallery(context, bmp)
                                    }
                                    val msg = result.fold(
                                        onSuccess = { "Saved $it to Pictures/DockLink" },
                                        onFailure = { it.message ?: "Could not save screenshot" }
                                    )
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    )
                    ViewportGestureHintPill(
                        visible = !gestureHintDismissed,
                        onDismiss = dismissGestureHint,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp, start = 12.dp, end = 104.dp)
                    )
                }
                if (!isFullScreen && topBarHidden && onToggleTopBarHidden != null) {
                    Surface(
                        onClick = onToggleTopBarHidden,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .minimumInteractiveComponentSize()
                            .height(30.dp)
                            .testTag("hud_show_topbar_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = "Show top bar",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Quick-Overlay Control Strip placed BELOW the video viewport so it never overlaps
            AnimatedVisibility(
                visible = !isFullScreen && !isMoonlightMode && !isInlineWebStreaming && !isDeskflowKvmStreaming && telemetry.isStreaming && isVideoMode && quickOverlayOpen,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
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
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(16.dp))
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
                        ChipGroupSeparator()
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
                        ChipGroupSeparator()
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
internal fun AudioLevelMeter(db: Float) {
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
internal fun RemoteControlBar(
    keyboardActive: Boolean,
    onSendKey: (Int) -> Unit,
    onOpenKeyboard: () -> Unit,
    onTogglePower: () -> Unit
) {
    MachinedCard(
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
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

internal data class PendingModeRemoval(
    val modeId: String,
    val label: String,
    val isCustomMode: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StreamModeChip(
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
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
            trailingContent?.invoke()
        }
    }
}

