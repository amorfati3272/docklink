package com.example.ui.screens

import android.graphics.SurfaceTexture
import android.os.Build
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.example.ui.components.DockMotion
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
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.StayCurrentLandscape
import com.example.ui.icons.filled.StayCurrentPortrait
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalDensity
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
import com.example.core.model.AdbConnectionState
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
import com.example.core.moonlight.MoonlightAppEntry
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.steam.SteamLinkSessionState
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.terminal.DockTerminalContext
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.DockUiState
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SectionHeader
import com.example.ui.components.StreamMiddleControlDeck
import com.example.ui.components.StreamTransportFamily
import com.example.ui.components.StreamTransportHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberIsAndroidTv
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

internal enum class StreamInputMode(val label: String) {
    TOUCHPAD("Mouse"),
    KEYBOARD("Keyboard"),
    GAMEPAD("Gamepad"),
    MEDIA("Media")
}

private enum class FullScreenStreamOverlay {
    TOUCH,
    TOUCHPAD,
    GAMEPAD
}

@Composable
fun StreamScreen(
    onMoonlightPad: (com.example.core.hid.PadFrame) -> Unit = {},
    onScrcpyGamepad: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    uiState: DockUiState,
    streamTelemetry: StreamTelemetry,
    connectedEndpoint: String?,
    embeddedLocalAdbEndpoint: String = "",
    savedDevices: List<com.example.data.local.TargetDeviceEntity> = emptyList(),
    onSelectDevice: (com.example.data.local.TargetDeviceEntity) -> Unit = {},
    onSelectLocalAdbDevice: (() -> Unit)? = null,
    onDisconnectAdb: (() -> Unit)? = null,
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
    onSendHidKey: (Byte?, Byte, Int?) -> Unit = { _, _, adb -> if (adb != null) onSendKey(adb) },
    onSendMediaAction: (String, Int) -> Unit = { _, adb -> onSendKey(adb) },
    onSendMouseButton: (Int, Boolean) -> Unit = { _, _ -> },
    onSendRelativeMouse: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onSendMouseClick: (Int) -> Unit = {},
    onSendWheel: (Int) -> Unit = {},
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
    gamepadGeometryLayout: com.example.data.GamepadGeometryLayout = com.example.data.GamepadGeometryLayout.STANDARD,
    gamepadButtonBoxCount: Int = 32,
    gamepadButtonBoxTapLanes: Int = 0,
    gamepadWheelThreePedal: Boolean = true,
    gamepadFlightHotas: Boolean = true,
    gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    dsuServerStatus: DsuServerStatus = DsuServerStatus(),
    onUpdateDsuGamepadState: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    gamepadShowReadouts: Boolean = true,
    gamepadControlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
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
    onSetGamepadControlOffsets: (Map<String, GamepadControlOffset>) -> Unit = {},
    onApplyGamepadGenrePreset: (GamepadGenrePreset) -> Unit = {},
    onSetGamepadGeometryLayout: (com.example.data.GamepadGeometryLayout) -> Unit = {},
    onSaveGamepadSpecialistSubModes: (Int, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit = { _, _, _, _ -> },
    onRenameGamepadMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onToggleGamepadMacroTurbo: (String) -> Unit = {},
    onDeleteGamepadMacro: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> },
    autoStartOnOpen: Boolean = false,
    onConsumedAutoStart: () -> Unit = {},
    vncFramebuffer: android.graphics.Bitmap? = null,
    freeRdpFramebuffer: android.graphics.Bitmap? = null,
    sunshineHost: String = "",
    sunshinePort: Int = 47990,
    moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    moonlightModuleState: ModuleInstallState = ModuleInstallState("feature_moonlight"),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    onSetMoonlightRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onInstallMoonlightModule: () -> Unit = {},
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
    hostVolumeState: com.example.core.remotedesktop.HostVolumeState = com.example.core.remotedesktop.HostVolumeState(),
    onSetRemoteHostVolume: (Int) -> Unit = {},
    onToggleRemoteHostMute: () -> Unit = {},
    onRefreshRemoteHostVolume: () -> Unit = {},
    onLaunchRdpClient: (String) -> Unit = {},
    onOpenRdpStore: () -> Unit = {},
    onLaunchChromeRemote: () -> Unit = {},
    onOpenChromeRemoteInBrowser: () -> Unit = {},
    onOpenChromeRemoteStore: () -> Unit = {},
    onApplyTargetResolution: (width: Int?, height: Int?, dpi: Int?) -> Unit = { _, _, _ -> },
    onWakeMoonlightHost: (String) -> Unit = {},
    vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    vncModuleState: ModuleInstallState = ModuleInstallState("feature_vnc"),
    vncConfig: com.example.core.vnc.VncConfig = com.example.core.vnc.VncConfig(),
    vncSessionState: com.example.core.vnc.VncSessionState = com.example.core.vnc.VncSessionState(),
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateVncConfig: ((com.example.core.vnc.VncConfig) -> com.example.core.vnc.VncConfig) -> Unit = {},
    onSelectVncApp: (String) -> Unit = {},
    onEnableVncModule: () -> Unit = {},
    onProbeVncHost: () -> Unit = {},
    onConnectVncEmbedded: () -> Unit = {},
    onDisconnectVncEmbedded: () -> Unit = {},
    onOpenVncApp: () -> Unit = {},
    onVncSpecialAction: (String) -> Unit = {},
    freeRdpRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    freeRdpModuleState: ModuleInstallState = ModuleInstallState("feature_freerdp"),
    freeRdpConfig: com.example.core.rdp.FreeRdpConfig = com.example.core.rdp.FreeRdpConfig(),
    freeRdpSessionState: com.example.core.rdp.FreeRdpSessionState = com.example.core.rdp.FreeRdpSessionState(),
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateFreeRdpConfig: ((com.example.core.rdp.FreeRdpConfig) -> com.example.core.rdp.FreeRdpConfig) -> Unit = {},
    onEnableFreeRdpModule: () -> Unit = {},
    onProbeFreeRdpHost: () -> Unit = {},
    onConnectFreeRdpEmbedded: () -> Unit = {},
    onDisconnectFreeRdpEmbedded: () -> Unit = {},
    extraRemoteModuleState: ModuleInstallState = ModuleInstallState("feature_extra_remote"),
    extraRemoteConfig: ExtraRemoteConfig = ExtraRemoteConfig(),
    extraRemoteState: ExtraRemoteState = ExtraRemoteState(),
    embeddedStreamWebUrl: String? = null,
    embeddedStreamWebLabel: String = "",
    tailnetState: EmbeddedTailnetState = EmbeddedTailnetState(),
    wireguardState: EmbeddedWireGuardState = EmbeddedWireGuardState(),
    onEnableExtraRemoteModule: () -> Unit = {},
    onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit = {},
    onProbeOrConnectExtraRemote: (ExtraRemoteProtocol) -> Unit = {},
    onDisconnectDeskflow: () -> Unit = {},
    onEmbedExtraWebClient: (ExtraRemoteProtocol) -> Unit = {},
    onStopEmbeddedWeb: () -> Unit = {},
    onOpenExtraFullBrowser: (ExtraRemoteProtocol) -> Unit = {},
    onOpenExtraExternalApp: (ExtraRemoteProtocol) -> Unit = {},
    onEmbedSteamBigPicture: () -> Unit = {},
    onToggleRemoteAppDisabled: (RemoteMode) -> Unit = {},
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onDiscoverSteamHosts: () -> Unit = {},
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onLaunchMoonlightSteam: (String) -> Unit = {},
    onSaveSteamGame: (String, String) -> Unit = { _, _ -> },
    onDeleteSteamGame: (String) -> Unit = {},
    fallbackWireGuardIp: String = "",
    discoveredRemoteHosts: Map<String, List<com.example.core.network.DiscoveredRemoteHost>> = emptyMap(),
    scanningRemoteServices: Set<String> = emptySet(),
    onScanRemoteHosts: (com.example.core.network.RemoteDiscoveryService) -> Unit = {},
    onSelectDiscoveredRemoteHost: (com.example.core.network.RemoteDiscoveryService, com.example.core.network.DiscoveredRemoteHost) -> Unit = { _, _ -> },
    adbState: AdbConnectionState = AdbConnectionState.DISCONNECTED,
    streamTerminalLines: List<String> = emptyList(),
    onRunStreamTerminalCommand: (String) -> Unit = {},
    onOpenTerminalInDock: (String) -> Unit = {},
    onOpenTermux: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMoonlightMode = uiState.streamConfig.mode == RemoteMode.MOONLIGHT
    val localIps = remember(context) { com.example.ui.LocalDeviceIdentity.resolveLocalIpv4Set() }
    val activeDeviceEndpoint = connectedEndpoint?.takeIf { it.isNotBlank() }
        ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" }
    val isLocalAdbSession = remember(activeDeviceEndpoint, localIps) {
        com.example.ui.LocalDeviceIdentity.isLocalHost(activeDeviceEndpoint, localIps)
    }
    var showTerminalOverlay by rememberSaveable { mutableStateOf(false) }
    var pendingTerminalPrefill by remember { mutableStateOf<String?>(null) }
    var activeInput by rememberSaveable { mutableStateOf(StreamInputMode.TOUCHPAD) }
    val keyboardOpen = activeInput == StreamInputMode.KEYBOARD
    var fullScreenOverlay by rememberSaveable { mutableStateOf(FullScreenStreamOverlay.TOUCH) }
    var topBarHidden by rememberSaveable { mutableStateOf(false) }
    var showGamepadCustomize by remember { mutableStateOf(false) }
    var showGamepadSlotsDialog by remember { mutableStateOf(false) }
    var showMouseSlotsDialog by remember { mutableStateOf(false) }
    var showKeyboardSlotsDialog by remember { mutableStateOf(false) }
    var showMediaSlotsDialog by remember { mutableStateOf(false) }
    var gamepadQuickSlots by remember(context) {
        mutableStateOf(com.example.ui.components.loadGamepadQuickSlots(context))
    }
    var mouseQuickSlots by remember(context) {
        mutableStateOf(com.example.ui.components.loadStreamMouseQuickSlots(context))
    }
    var keyboardQuickSlots by remember(context) {
        mutableStateOf(com.example.ui.components.loadKeyboardQuickSlots(context))
    }
    var mediaQuickSlots by remember(context) {
        mutableStateOf(com.example.ui.components.loadMediaQuickSlots(context))
    }
    var mouseLayout by rememberSaveable {
        mutableStateOf(com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH)
    }
    var keyboardLayout by rememberSaveable {
        mutableStateOf(com.example.ui.components.KeyboardLayoutVariant.LIVE)
    }
    var mediaLayout by rememberSaveable {
        mutableStateOf(com.example.ui.components.MediaLayoutVariant.REMOTE)
    }
    var specialistSlotOverride by rememberSaveable {
        mutableStateOf<com.example.ui.components.GamepadQuickSlot?>(null)
    }
    val streamPrefs = remember(context) {
        context.getSharedPreferences("docklink_stream_device_prefs", android.content.Context.MODE_PRIVATE)
    }
    val streamDeviceKey = remember(activeDeviceEndpoint, uiState.selectedDevice?.id) {
        activeDeviceEndpoint?.takeIf { it.isNotBlank() }
            ?: uiState.selectedDevice?.id?.let { "dev_$it" }
            ?: "default"
    }
    var streamVideoStretchMode by remember(streamPrefs) {
        val savedId = streamPrefs.getString("stretch_mode", null)
        mutableStateOf(
            com.example.core.moonlight.MoonlightVideoStretchMode.entries.firstOrNull { it.name == savedId }
                ?: com.example.core.moonlight.MoonlightVideoStretchMode.FIT
        )
    }
    val effectiveVideoStretchMode = if (isMoonlightMode) {
        moonlightVPlusConfig.videoStretchMode
    } else {
        streamVideoStretchMode
    }
    var gamepadEditLayoutMode by remember { mutableStateOf(false) }
    var virtualCursorX by remember { mutableFloatStateOf(0.5f) }
    var virtualCursorY by remember { mutableFloatStateOf(0.5f) }
    var virtualDragHeld by remember { mutableStateOf(false) }
    var targetScreenOn by rememberSaveable { mutableStateOf(true) }
    var fullScreenLandscape by rememberSaveable { mutableStateOf(false) }
    var fullScreenPipelineVisible by rememberSaveable { mutableStateOf(true) }
    var matchViewportRes by remember(streamPrefs) {
        mutableStateOf(streamPrefs.getBoolean("match_viewport_res", true))
    }
    val setMatchViewportRes: (Boolean) -> Unit = { enabled ->
        matchViewportRes = enabled
        streamPrefs.edit().putBoolean("match_viewport_res", enabled).apply()
    }

    val density = LocalDensity.current
    val physicalScreenPx = remember(context) {
        val wm = context.getSystemService(WindowManager::class.java)
        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width().coerceAtLeast(480) to b.height().coerceAtLeast(480)
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels.coerceAtLeast(480) to dm.heightPixels.coerceAtLeast(480)
        }
    }
    var dockAreaSizePx by remember { mutableStateOf(IntSize.Zero) }
    val shortScreenPx = minOf(physicalScreenPx.first, physicalScreenPx.second)
    val longScreenPx = maxOf(physicalScreenPx.first, physicalScreenPx.second)
    val wideThresholdPx = with(density) { 760.dp.roundToPx() }
    val fallbackDockW = if (dockAreaSizePx.width > 0) dockAreaSizePx.width else shortScreenPx
    val fallbackDockH = if (dockAreaSizePx.height > 0) dockAreaSizePx.height else longScreenPx
    val isDockWide = fallbackDockW >= wideThresholdPx
    val (targetViewportW, targetViewportH) = remember(
        isFullScreen,
        fullScreenLandscape,
        isDockWide,
        fallbackDockW,
        fallbackDockH,
        shortScreenPx,
        longScreenPx,
        density.density
    ) {
        val (rawW, rawH) = when {
            isFullScreen && fullScreenLandscape -> longScreenPx to shortScreenPx
            isFullScreen -> {
                val landH = (shortScreenPx * 9f / 16f).roundToInt().coerceAtLeast(360)
                shortScreenPx to landH
            }
            isDockWide -> {
                val padPx = with(density) { 48.dp.roundToPx() }
                val chromePx = with(density) { 120.dp.roundToPx() }
                val colW = ((fallbackDockW - padPx).coerceAtLeast(480) * (1.25f / 2.25f)).roundToInt()
                val colH = (fallbackDockH - chromePx).coerceAtLeast(360)
                colW to colH
            }
            else -> {
                val padPx = with(density) { 32.dp.roundToPx() }
                val inlineW = (fallbackDockW - padPx).coerceAtLeast(480)
                val inlineH = with(density) { 248.dp.roundToPx() }.coerceAtLeast(360)
                inlineW to inlineH
            }
        }
        StreamConfig.alignToMacroblock(rawW, min = 480, max = StreamConfig.MAX_STREAM_EDGE) to
            StreamConfig.alignToMacroblock(rawH, min = 360, max = StreamConfig.MAX_STREAM_EDGE)
    }

    LaunchedEffect(isLocalAdbSession, uiState.streamConfig.mode) {
        if (isLocalAdbSession &&
            !uiState.streamConfig.mode.isPcRemote &&
            uiState.streamConfig.mode != RemoteMode.VIRTUAL_DISPLAY &&
            uiState.streamConfig.mode != RemoteMode.GAME_MODE
        ) {
            onSelectMode(RemoteMode.VIRTUAL_DISPLAY)
        }
    }

    val terminalOverlay: @Composable () -> Unit = {
        if (showTerminalOverlay) {
            val streamStatusLine = buildString {
                append(uiState.streamConfig.mode.shortLabel)
                append(" · ")
                append(if (streamTelemetry.isStreaming) "LIVE (${streamTelemetry.transportLabel})" else "Standby")
                append(" · ${uiState.streamConfig.width}×${uiState.streamConfig.height} @ ${uiState.streamConfig.maxFps}fps")
            }
            DockTerminalOverlay(
                terminalContext = DockTerminalContext.STREAM,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                statusSubtitle = streamStatusLine,
                terminalLines = streamTerminalLines,
                termuxInstalled = uiState.installedStatus.termuxInstalled,
                prefillCommand = pendingTerminalPrefill,
                onConsumePrefill = { pendingTerminalPrefill = null },
                onRunCommand = onRunStreamTerminalCommand,
                onOpenTermux = onOpenTermux,
                onClose = { showTerminalOverlay = false }
            )
        }
    }

    val enterFullScreenOverlay = {
        fullScreenOverlay = when (activeInput) {
            StreamInputMode.TOUCHPAD -> if (mouseLayout == com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH) {
                FullScreenStreamOverlay.TOUCH
            } else {
                FullScreenStreamOverlay.TOUCHPAD
            }
            StreamInputMode.GAMEPAD -> FullScreenStreamOverlay.GAMEPAD
            else -> FullScreenStreamOverlay.TOUCH
        }
        val useLandscape = false
        fullScreenLandscape = useLandscape
        if (!streamTelemetry.isStreaming) {
            fullScreenPipelineVisible = true
        }
        onFullScreenChanged(true, useLandscape)
    }

    val showScrcpyControlBar = !uiState.streamConfig.mode.isPcRemote && !isLocalAdbSession
    val streamBottomControlBar: @Composable () -> Unit = {
        if (showScrcpyControlBar) {
            RemoteControlBar(
                keyboardActive = keyboardOpen,
                onSendKey = onSendKey,
                onOpenKeyboard = {
                    activeInput = if (keyboardOpen) StreamInputMode.TOUCHPAD else StreamInputMode.KEYBOARD
                },
                onTogglePower = {
                    targetScreenOn = !targetScreenOn
                    onTogglePower(targetScreenOn)
                }
            )
        }
    }

    val cycleGamepadStyle = {
        val styles = GamepadStyle.entries
        onSetGamepadStyle(styles[(gamepadStyle.ordinal + 1) % styles.size])
    }

    val activeGamepadQuickSlot = remember(
        specialistSlotOverride,
        gamepadStyle,
        gamepadGeometryLayout,
        gamepadHidProfile
    ) {
        when {
            specialistSlotOverride != null -> specialistSlotOverride!!
            gamepadGeometryLayout == com.example.data.GamepadGeometryLayout.ARCADE_6 ->
                com.example.ui.components.GamepadQuickSlot.ARCADE
            gamepadGeometryLayout == com.example.data.GamepadGeometryLayout.RETRO ->
                com.example.ui.components.GamepadQuickSlot.RETRO
            else -> when (gamepadStyle) {
                GamepadStyle.XBOX -> com.example.ui.components.GamepadQuickSlot.XBOX
                GamepadStyle.NINTENDO -> com.example.ui.components.GamepadQuickSlot.SWITCH
                GamepadStyle.DUALSENSE -> com.example.ui.components.GamepadQuickSlot.DUALSENSE
            }
        }
    }

    val applyGamepadQuickSlot: (com.example.ui.components.GamepadQuickSlot) -> Unit = { slot ->
        specialistSlotOverride = if (slot.isSpecialistStage) slot else null
        streamPrefs.edit().putString("gp_slot_$streamDeviceKey", slot.id).apply()
        slot.mappedStyle?.let { nextStyle ->
            onSetGamepadStyle(nextStyle)
            if (isMoonlightMode) {
                val mappedSpoof = when (nextStyle) {
                    GamepadStyle.XBOX -> com.example.core.moonlight.MoonlightControllerSpoof.XBOX_360
                    GamepadStyle.DUALSENSE -> com.example.core.moonlight.MoonlightControllerSpoof.PS5_DUALSENSE
                    GamepadStyle.NINTENDO -> com.example.core.moonlight.MoonlightControllerSpoof.SWITCH_PRO
                }
                onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
            }
        }
        slot.mappedGeometry?.let(onSetGamepadGeometryLayout)
        slot.mappedGenrePreset?.let(onApplyGamepadGenrePreset)
        if (slot.isSpecialistStage) {
            onSetGamepadHidProfile(slot.mappedHidProfile)
        } else if (gamepadHidProfile == HidControllerProfile.BUTTON_BOX ||
            gamepadHidProfile == HidControllerProfile.FLIGHT_STICK ||
            gamepadHidProfile == HidControllerProfile.RACING_WHEEL ||
            gamepadHidProfile == HidControllerProfile.MOTION_CONTROLLER
        ) {
            onSetGamepadHidProfile(HidControllerProfile.WINDOWS_DINPUT)
        }
    }

    val usesNativeUhidCursor = !uiState.streamConfig.mode.isPcRemote &&
        uiState.streamConfig.cursorMode == com.example.core.model.CursorMode.ANDROID_UHID

    fun moveVirtualCursor(dxPx: Float, dyPx: Float) {
        if (usesNativeUhidCursor) {
            val dx = dxPx.roundToInt()
            val dy = dyPx.roundToInt()
            if (dx != 0 || dy != 0) {
                onSendRelativeMouse(dx, dy, 0)
            }
            return
        }
        val nextX = (virtualCursorX + dxPx / 900f).coerceIn(0f, 1f)
        val nextY = (virtualCursorY + dyPx / 650f).coerceIn(0f, 1f)
        virtualCursorX = nextX
        virtualCursorY = nextY
        val supportsHover = uiState.streamConfig.mode == RemoteMode.MOONLIGHT ||
            uiState.streamConfig.mode == RemoteMode.VNC ||
            uiState.streamConfig.mode == RemoteMode.RDP
        if (virtualDragHeld || supportsHover) {
            onSendTouch(MotionEvent.ACTION_MOVE, nextX, nextY)
        }
    }

    fun tapAtVirtualCursor() {
        if (usesNativeUhidCursor) {
            onSendMouseClick(1)
            return
        }
        onSendTouch(MotionEvent.ACTION_DOWN, virtualCursorX, virtualCursorY)
        onSendTouch(MotionEvent.ACTION_UP, virtualCursorX, virtualCursorY)
    }

    fun setVirtualDragHeld(held: Boolean) {
        if (held == virtualDragHeld) return
        virtualDragHeld = held
        if (usesNativeUhidCursor) {
            onSendMouseButton(1, held)
            return
        }
        if (held) {
            onSendTouch(MotionEvent.ACTION_DOWN, virtualCursorX, virtualCursorY)
        } else {
            onSendTouch(MotionEvent.ACTION_UP, virtualCursorX, virtualCursorY)
        }
    }

    val cycleGamepadQuickSlot = {
        val slots = gamepadQuickSlots.ifEmpty { com.example.ui.components.GamepadQuickSlot.DEFAULT_SLOTS }
        val currentIdx = slots.indexOf(activeGamepadQuickSlot)
        val nextSlot = slots[(currentIdx + 1) % slots.size]
        applyGamepadQuickSlot(nextSlot)
    }

    val cycleMouseSlot = {
        setVirtualDragHeld(false)
        val slots = mouseQuickSlots.ifEmpty { com.example.ui.components.MouseLayoutVariant.STREAM_DEFAULT_SLOTS }
        val currentIdx = slots.indexOf(mouseLayout)
        val nextLayout = slots[(currentIdx + 1) % slots.size]
        mouseLayout = nextLayout
        streamPrefs.edit().putString("mouse_layout_$streamDeviceKey", nextLayout.id).apply()
    }

    val cycleKeyboardSlot = {
        val slots = keyboardQuickSlots.ifEmpty { com.example.ui.components.KeyboardLayoutVariant.DEFAULT_SLOTS }
        val currentIdx = slots.indexOf(keyboardLayout)
        keyboardLayout = slots[(currentIdx + 1) % slots.size]
    }

    val cycleMediaSlot = {
        val slots = mediaQuickSlots.ifEmpty { com.example.ui.components.MediaLayoutVariant.DEFAULT_SLOTS }
        val currentIdx = slots.indexOf(mediaLayout)
        mediaLayout = slots[(currentIdx + 1) % slots.size]
    }

    LaunchedEffect(streamDeviceKey) {
        val savedModeName = streamPrefs.getString("input_mode_$streamDeviceKey", null)
        if (savedModeName == "TOUCH") {
            activeInput = StreamInputMode.TOUCHPAD
            mouseLayout = com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH
        } else {
            StreamInputMode.entries.firstOrNull { it.name == savedModeName }?.let { savedMode ->
                activeInput = savedMode
            }
            val savedMouseLayoutId = streamPrefs.getString("mouse_layout_$streamDeviceKey", null)
            com.example.ui.components.MouseLayoutVariant.entries.firstOrNull { it.id == savedMouseLayoutId }?.let { savedMouse ->
                mouseLayout = savedMouse
            }
        }
        val savedSlotId = streamPrefs.getString("gp_slot_$streamDeviceKey", null)
        com.example.ui.components.GamepadQuickSlot.fromId(savedSlotId)?.let { savedSlot ->
            specialistSlotOverride = if (savedSlot.isSpecialistStage) savedSlot else null
            savedSlot.mappedStyle?.let(onSetGamepadStyle)
            savedSlot.mappedGeometry?.let(onSetGamepadGeometryLayout)
            savedSlot.mappedGenrePreset?.let(onApplyGamepadGenrePreset)
            if (savedSlot.isSpecialistStage) {
                onSetGamepadHidProfile(savedSlot.mappedHidProfile)
            }
        }
    }

    if (showGamepadSlotsDialog) {
        com.example.ui.components.GamepadQuickSlotsDialog(
            selectedSlots = gamepadQuickSlots,
            onSave = { nextSlots ->
                gamepadQuickSlots = nextSlots
                com.example.ui.components.saveGamepadQuickSlots(context, nextSlots)
            },
            onDismiss = { showGamepadSlotsDialog = false }
        )
    }
    if (showMouseSlotsDialog) {
        com.example.ui.components.MouseQuickSlotsDialog(
            selectedSlots = mouseQuickSlots,
            includeDirectTouch = true,
            onSave = { nextSlots ->
                mouseQuickSlots = nextSlots
                com.example.ui.components.saveStreamMouseQuickSlots(context, nextSlots)
                if (mouseLayout !in nextSlots && nextSlots.isNotEmpty()) {
                    setVirtualDragHeld(false)
                    mouseLayout = nextSlots.first()
                    streamPrefs.edit().putString("mouse_layout_$streamDeviceKey", mouseLayout.id).apply()
                }
            },
            onDismiss = { showMouseSlotsDialog = false }
        )
    }
    if (showKeyboardSlotsDialog) {
        com.example.ui.components.KeyboardQuickSlotsDialog(
            selectedSlots = keyboardQuickSlots,
            onSave = { nextSlots ->
                keyboardQuickSlots = nextSlots
                com.example.ui.components.saveKeyboardQuickSlots(context, nextSlots)
                if (keyboardLayout !in nextSlots && nextSlots.isNotEmpty()) {
                    keyboardLayout = nextSlots.first()
                }
            },
            onDismiss = { showKeyboardSlotsDialog = false }
        )
    }
    if (showMediaSlotsDialog) {
        com.example.ui.components.MediaQuickSlotsDialog(
            selectedSlots = mediaQuickSlots,
            onSave = { nextSlots ->
                mediaQuickSlots = nextSlots
                com.example.ui.components.saveMediaQuickSlots(context, nextSlots)
                if (mediaLayout !in nextSlots && nextSlots.isNotEmpty()) {
                    mediaLayout = nextSlots.first()
                }
            },
            onDismiss = { showMediaSlotsDialog = false }
        )
    }

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            bluetoothOptions = false,
            analogOptions = isMoonlightMode && moonlightVPlusConfig.controllerSpoof.analogTriggers,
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
            initialGeometryLayout = gamepadGeometryLayout,
            initialButtonBoxCount = gamepadButtonBoxCount,
            initialTapDeckLanes = gamepadButtonBoxTapLanes,
            initialWheelThreePedal = gamepadWheelThreePedal,
            initialFlightHotas = gamepadFlightHotas,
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
            onApplyGenrePreset = onApplyGamepadGenrePreset,
            onSelectGeometryLayout = onSetGamepadGeometryLayout,
            onSaveSpecialistSubModes = onSaveGamepadSpecialistSubModes,
            onEnterEditLayoutMode = {
                activeInput = StreamInputMode.GAMEPAD
                gamepadEditLayoutMode = true
            },
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    val useScrcpyUhidPad = streamTelemetry.isStreaming &&
        (uiState.streamConfig.mode == RemoteMode.VIRTUAL_DISPLAY || uiState.streamConfig.mode == RemoteMode.GAME_MODE)
    val useHidGamepad = isMoonlightMode || useScrcpyUhidPad
    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = useHidGamepad,
        digitalTriggerButtonsEnabled = gamepadDigitalTriggerButtonsEnabled,
        onSendHidGamepad = { b, h, x, y, u, v, l, r ->
            if (isMoonlightMode) {
                onMoonlightPad(com.example.core.hid.PadFrame(b, h, x, y, u, v, l, r))
            } else if (useScrcpyUhidPad) {
                onScrcpyGamepad(b, h, x, y, u, v, l, r)
            }
        },
        onResetHidGamepad = {
            if (isMoonlightMode) {
                onMoonlightPad(com.example.core.hid.PadFrame())
            } else if (useScrcpyUhidPad) {
                onScrcpyGamepad(0, 8, 0, 0, 0, 0, 0, 0)
            }
        },
        onSendAdbKey = onSendKey,
        onSendAdbKeyAction = onSendKeyAction,
        onSendAdbSwipe = onSendSwipe,
        onGamepadSnapshot = onUpdateDsuGamepadState
    )

    DisposableEffect(isMoonlightMode, useScrcpyUhidPad, activeInput) {
        val releaseMoonlight = isMoonlightMode && activeInput == StreamInputMode.GAMEPAD
        val releaseScrcpy = useScrcpyUhidPad && activeInput == StreamInputMode.GAMEPAD
        onDispose {
            if (releaseMoonlight) onMoonlightPad(com.example.core.hid.PadFrame())
            if (releaseScrcpy) onScrcpyGamepad(0, 8, 0, 0, 0, 0, 0, 0)
        }
    }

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



    val selectStreamInputMode: (StreamInputMode) -> Unit = { mode ->
        setVirtualDragHeld(false)
        activeInput = mode
        streamPrefs.edit().putString("input_mode_$streamDeviceKey", mode.name).apply()
    }

    val streamModeStripSlot: @Composable (() -> Unit) -> Unit = { onEnterFs ->
        StreamInputModeStrip(
            activeInput = activeInput,
            onSelectInput = selectStreamInputMode,
            onEnterFullScreen = onEnterFs,
            activeGamepadQuickSlot = activeGamepadQuickSlot,
            gamepadQuickSlots = gamepadQuickSlots,
            onCycleGamepadSlot = cycleGamepadQuickSlot,
            onApplyGamepadSlot = applyGamepadQuickSlot,
            onOpenGamepadSlots = { showGamepadSlotsDialog = true },
            mouseLayout = mouseLayout,
            mouseQuickSlots = mouseQuickSlots,
            onCycleMouseSlot = cycleMouseSlot,
            onSelectMouseLayout = { nextLayout ->
                setVirtualDragHeld(false)
                mouseLayout = nextLayout
                streamPrefs.edit().putString("mouse_layout_$streamDeviceKey", nextLayout.id).apply()
            },
            onOpenMouseSlots = { showMouseSlotsDialog = true },
            keyboardLayout = keyboardLayout,
            keyboardQuickSlots = keyboardQuickSlots,
            onCycleKeyboardSlot = cycleKeyboardSlot,
            onSelectKeyboardLayout = { keyboardLayout = it },
            onOpenKeyboardSlots = { showKeyboardSlotsDialog = true },
            mediaLayout = mediaLayout,
            mediaQuickSlots = mediaQuickSlots,
            onCycleMediaSlot = cycleMediaSlot,
            onSelectMediaLayout = { mediaLayout = it },
            onOpenMediaSlots = { showMediaSlotsDialog = true }
        )
    }

    val streamActiveDeckSlot: @Composable (Int, () -> Unit) -> Unit = { padHeightDp, onEnterFs ->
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
            gamepadGyroEnabled = isMoonlightMode && gamepadGyroEnabled,
            gamepadGyroSensitivity = gamepadGyroSensitivity,
            gamepadGyroTarget = gamepadGyroTarget,
            gamepadAnalogTriggersEnabled = isMoonlightMode && moonlightVPlusConfig.controllerSpoof.analogTriggers &&
                gamepadStyle != GamepadStyle.NINTENDO && gamepadAnalogTriggersEnabled,
            gamepadFreeSticksEnabled = gamepadFreeSticksEnabled,
            gamepadAbxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
            gamepadStickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
            gamepadShowReadouts = gamepadShowReadouts,
            gamepadControlOffsets = gamepadControlOffsets,
            gamepadEditLayoutMode = gamepadEditLayoutMode,
            onSetGamepadEditLayoutMode = { gamepadEditLayoutMode = it },
            onUpdateGamepadControlOffsets = onSetGamepadControlOffsets,
            gamepadHidProfile = gamepadHidProfile,
            gamepadGeometryLayout = gamepadGeometryLayout,
            gamepadButtonBoxCount = gamepadButtonBoxCount,
            gamepadButtonBoxTapLanes = gamepadButtonBoxTapLanes,
            gamepadWheelThreePedal = gamepadWheelThreePedal,
            gamepadFlightHotas = gamepadFlightHotas,
            gamepadButtonBoxLabels = gamepadButtonBoxLabels,
            onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
            onCycleGamepadStyle = cycleGamepadStyle,
            onSelectGamepadStyle = onSetGamepadStyle,
            onToggleGamepadGyro = { onSetGamepadGyro(!gamepadGyroEnabled, gamepadGyroSensitivity) },
            gamepadMacros = gamepadMacros,
            activeRouteLabel = if (isMoonlightMode) {
                streamTelemetry.transportLabel
            } else {
                connectedEndpoint?.let { "ADB • $it" }.orEmpty()
            },
            isMoonlightMode = isMoonlightMode,
            isBluetoothHid = isMoonlightMode,
            fillAvailableHeight = true,
            onRelativeMove = ::moveVirtualCursor,
            onRelativeTap = ::tapAtVirtualCursor,
            onRelativeLongPressChanged = ::setVirtualDragHeld,
            onSendKey = onSendKey,
            onSendHidKey = onSendHidKey,
            onSendMediaAction = onSendMediaAction,
            onSendMouseButton = onSendMouseButton,
            onSendWheel = onSendWheel,
            onSendText = onSendText,
            onCloseKeyboard = { activeInput = StreamInputMode.TOUCHPAD },
            onOpenGamepadCustomize = { showGamepadCustomize = true },
            onEnterFullScreen = onEnterFs,
            padHeightDp = padHeightDp,
            mouseLayout = mouseLayout,
            keyboardLayout = keyboardLayout,
            onSelectKeyboardLayout = { keyboardLayout = it },
            mediaLayout = mediaLayout
        )
    }

    var autoRotateCamera by rememberSaveable { mutableStateOf(true) }
    var manualRotationOffsetDeg by rememberSaveable { mutableIntStateOf(0) }

    fun rotateCamera90() {
        manualRotationOffsetDeg = (manualRotationOffsetDeg + 90) % 360
    }

    val isConnectedStreaming = streamTelemetry.isStreaming
    var lastAppliedViewportModeKey by remember {
        mutableStateOf<Triple<Boolean, Boolean, Boolean>?>(null)
    }
    LaunchedEffect(
        matchViewportRes,
        uiState.streamConfig.mode,
        targetViewportW,
        targetViewportH,
        isFullScreen,
        fullScreenLandscape,
        isDockWide,
        isConnectedStreaming
    ) {
        val modeSupportsViewport = uiState.streamConfig.mode != RemoteMode.MIC_AUDIO &&
            uiState.streamConfig.mode != RemoteMode.REMOTE_CAM
        if (!matchViewportRes || !modeSupportsViewport) {
            lastAppliedViewportModeKey = null
            return@LaunchedEffect
        }
        val currentKey = Triple(isFullScreen, fullScreenLandscape, isDockWide)
        val wDiff = kotlin.math.abs(uiState.streamConfig.width - targetViewportW)
        val hDiff = kotlin.math.abs(uiState.streamConfig.height - targetViewportH)
        if (!isConnectedStreaming) {
            if (wDiff >= 8 || hDiff >= 8 || !uiState.streamConfig.isCustomResolution) {
                onUpdateConfig { cfg ->
                    cfg.withCustomResolution(targetViewportW, targetViewportH, alignStep = 8)
                }
            }
            lastAppliedViewportModeKey = currentKey
        } else if (lastAppliedViewportModeKey != null && lastAppliedViewportModeKey != currentKey) {
            if (wDiff >= 16 || hDiff >= 16) {
                onApplyLiveConfigChange { cfg ->
                    cfg.withCustomResolution(targetViewportW, targetViewportH, alignStep = 8)
                }
            }
            lastAppliedViewportModeKey = currentKey
        } else if (lastAppliedViewportModeKey == null) {
            lastAppliedViewportModeKey = currentKey
        }
    }
    val showPipeline = !isConnectedStreaming && !keyboardOpen
    var selectedStreamFamilyName by rememberSaveable {
        mutableStateOf(
            if (isLocalAdbSession) StreamTransportFamily.THIS_DEVICE.name
            else StreamTransportFamily.ALL.name
        )
    }
    val activeStreamFamily = StreamTransportFamily.entries.firstOrNull {
        it.name == selectedStreamFamilyName
    } ?: StreamTransportFamily.ALL
    var prevIsLocalAdbSession by remember { mutableStateOf(isLocalAdbSession) }
    LaunchedEffect(isLocalAdbSession) {
        if (isLocalAdbSession && !prevIsLocalAdbSession) {
            selectedStreamFamilyName = StreamTransportFamily.THIS_DEVICE.name
        } else if (!isLocalAdbSession && prevIsLocalAdbSession && activeStreamFamily == StreamTransportFamily.THIS_DEVICE) {
            selectedStreamFamilyName = StreamTransportFamily.ALL.name
        }
        prevIsLocalAdbSession = isLocalAdbSession
    }
    var lastScrcpyMode by rememberSaveable { mutableStateOf(RemoteMode.VIRTUAL_DISPLAY) }
    var lastRdMode by rememberSaveable { mutableStateOf(RemoteMode.MOONLIGHT) }
    LaunchedEffect(uiState.streamConfig.mode) {
        if (uiState.streamConfig.mode.isPcRemote) {
            lastRdMode = uiState.streamConfig.mode
            if (activeStreamFamily == StreamTransportFamily.SCRCPY || activeStreamFamily == StreamTransportFamily.THIS_DEVICE) {
                selectedStreamFamilyName = StreamTransportFamily.REMOTE_DESKTOP.name
            }
        } else {
            lastScrcpyMode = uiState.streamConfig.mode
            if (activeStreamFamily == StreamTransportFamily.REMOTE_DESKTOP) {
                selectedStreamFamilyName = if (isLocalAdbSession) {
                    StreamTransportFamily.THIS_DEVICE.name
                } else {
                    StreamTransportFamily.SCRCPY.name
                }
            }
        }
    }
    val selectStreamFamily: (StreamTransportFamily) -> Unit = { targetFamily ->
        selectedStreamFamilyName = targetFamily.name
        when (targetFamily) {
            StreamTransportFamily.REMOTE_DESKTOP -> if (!uiState.streamConfig.mode.isPcRemote) {
                val visibleRd = RemoteMode.entries.filter {
                    it.isPcRemote && it.id !in hiddenModeIds
                }
                val nextMode = lastRdMode.takeIf { it in visibleRd } ?: visibleRd.firstOrNull() ?: RemoteMode.MOONLIGHT
                onSelectMode(nextMode)
            }
            StreamTransportFamily.SCRCPY -> {
                if (isLocalAdbSession) {
                    if (isConnectedStreaming) onStopStream()
                    onDisconnectAdb?.invoke()
                }
                if (uiState.streamConfig.mode.isPcRemote) {
                    val visibleScrcpy = RemoteMode.entries.filter {
                        !it.isPcRemote && it.id !in hiddenModeIds
                    }
                    val nextMode = lastScrcpyMode.takeIf { it in visibleScrcpy } ?: visibleScrcpy.firstOrNull() ?: RemoteMode.VIRTUAL_DISPLAY
                    onSelectMode(nextMode)
                }
            }
            StreamTransportFamily.THIS_DEVICE -> {
                if (uiState.streamConfig.mode != RemoteMode.VIRTUAL_DISPLAY) {
                    onSelectMode(RemoteMode.VIRTUAL_DISPLAY)
                }
                if (!isLocalAdbSession || connectedEndpoint.isNullOrBlank()) {
                    onSelectLocalAdbDevice?.invoke()
                }
            }
            StreamTransportFamily.ALL -> Unit
        }
    }

    // Edge-to-edge Fullscreen Stream Mode with pre-stream Pipeline overlay (auto-hides once stream starts)
    if (isFullScreen) {
        BackHandler {
            setVirtualDragHeld(false)
            fullScreenLandscape = false
            onFullScreenChanged(false, false)
        }
        val fullscreenViewport: @Composable (Modifier, Boolean) -> Unit = { viewportMod, fillHeight ->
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
                fillViewportHeight = fillHeight,
                videoStretchMode = effectiveVideoStretchMode,
                onEnterPipMode = onEnterPipMode,
                showVirtualCursor = isConnectedStreaming && if (fullScreenLandscape) {
                    fullScreenOverlay == FullScreenStreamOverlay.TOUCHPAD
                } else {
                    activeInput == StreamInputMode.TOUCHPAD &&
                        mouseLayout != com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH
                },
                cursorX = virtualCursorX,
                cursorY = virtualCursorY,
                cursorHeld = virtualDragHeld,
                sunshineHost = sunshineHost,
                fallbackWireGuardIp = fallbackWireGuardIp,
                moonlightVPlusConfig = moonlightVPlusConfig,
                moonlightSessionState = moonlightSessionState,
                moonlightModuleReady = moonlightModuleState.isReady,
                moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                moonlightRoutingPreference = moonlightRoutingPreference,
                onProbeMoonlightHost = onProbeMoonlightHost,
                onPairMoonlightHost = onPairMoonlightHost,
                onOpenSunshineWebUi = onOpenSunshineWebUi,
                onSelectMoonlightApp = { app ->
                    onUpdateMoonlightVPlusConfig { cfg ->
                        cfg.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                    }
                },
                extraRemoteConfig = extraRemoteConfig,
                extraRemoteState = extraRemoteState,
                rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                embeddedStreamWebUrl = embeddedStreamWebUrl,
                embeddedStreamWebLabel = embeddedStreamWebLabel,
                tailnetState = tailnetState,
                wireguardState = wireguardState,
                onOpenExtraExternalApp = onOpenExtraExternalApp,
                onEmbedExtraWebClient = onEmbedExtraWebClient,
                onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                onProbeExtraRemote = onProbeOrConnectExtraRemote,
                onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                vncFramebuffer = vncFramebuffer,
                vncConfig = vncConfig,
                vncSessionState = vncSessionState,
                vncRoutingPreference = vncRoutingPreference,
                onProbeVncHost = onProbeVncHost,
                onUpdateVncConfig = onUpdateVncConfig,
                freeRdpFramebuffer = freeRdpFramebuffer,
                freeRdpConfig = freeRdpConfig,
                freeRdpSessionState = freeRdpSessionState,
                freeRdpRoutingPreference = freeRdpRoutingPreference,
                onProbeFreeRdpHost = onProbeFreeRdpHost,
                onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                onUpdateSunshineHost = onUpdateSunshineHost,
                onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                steamLinkState = steamLinkState,
                onDiscoverSteamHosts = onDiscoverSteamHosts,
                onPairSteamHost = onPairSteamHost,
                onConnectSteamClient = onConnectSteamClient,
                onDisconnectSteamClient = onDisconnectSteamClient,
                onLaunchChromeRemote = onLaunchChromeRemote,
                onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                modifier = viewportMod
            )
        }
        val fullscreenPipelineItems: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (uiState.streamConfig.mode.isPcRemote || showScrcpyControlBar) {
                    StreamMiddleControlDeck(
                        mode = uiState.streamConfig.mode,
                        adbControlBar = {
                            streamBottomControlBar()
                        },
                    sunshineHost = sunshineHost,
                    moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                    routingPreference = moonlightRoutingPreference,
                    moduleState = moonlightModuleState,
                    vPlusConfig = moonlightVPlusConfig,
                    sessionState = moonlightSessionState,
                    onSetRoutingPreference = onSetMoonlightRoutingPreference,
                    onInstallModule = onInstallMoonlightModule,
                    onLaunchInstalledApp = onLaunchInstalledMoonlightApp,
                    onUpdateHost = onUpdateSunshineHost,
                    onProbeHost = onProbeMoonlightHost,
                    onPairHost = onPairMoonlightHost,
                    onOpenSunshineWebUi = onOpenSunshineWebUi,
                    onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onStartEmbeddedStream = onStartMoonlightEmbeddedStream,
                    onStopEmbeddedStream = onStopMoonlightEmbeddedStream,
                    onEnterPipMode = onEnterPipMode,
                    onLaunchRdpClient = onLaunchRdpClient,
                    onOpenRdpStore = onOpenRdpStore,
                    onLaunchChromeRemote = onLaunchChromeRemote,
                    onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                    onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                    vncInstalled = uiState.installedStatus.vncInstalled,
                    vncPackage = uiState.installedStatus.vncPackage,
                    vncApps = uiState.installedStatus.vncApps,
                    vncRoutingPreference = vncRoutingPreference,
                    vncModuleState = vncModuleState,
                    vncConfig = vncConfig,
                    vncState = vncSessionState,
                    onSetVncRoutingPreference = onSetVncRoutingPreference,
                    onUpdateVncConfig = onUpdateVncConfig,
                    onSelectVncApp = onSelectVncApp,
                    onEnableVncModule = onEnableVncModule,
                    onProbeVncHost = onProbeVncHost,
                    onConnectVncEmbedded = onConnectVncEmbedded,
                    onDisconnectVncEmbedded = onDisconnectVncEmbedded,
                    onOpenVncApp = onOpenVncApp,
                    rdpInstalled = uiState.installedStatus.rdpInstalled,
                    freeRdpAppInstalled = uiState.installedStatus.freeRdpInstalled,
                    freeRdpRoutingPreference = freeRdpRoutingPreference,
                    freeRdpModuleState = freeRdpModuleState,
                    freeRdpConfig = freeRdpConfig,
                    freeRdpState = freeRdpSessionState,
                    onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                    onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                    onEnableFreeRdpModule = onEnableFreeRdpModule,
                    onProbeFreeRdpHost = onProbeFreeRdpHost,
                    onConnectFreeRdpEmbedded = onConnectFreeRdpEmbedded,
                    onDisconnectFreeRdpEmbedded = onDisconnectFreeRdpEmbedded,
                    extraRemoteModuleState = extraRemoteModuleState,
                    extraRemoteConfig = extraRemoteConfig,
                    extraRemoteState = extraRemoteState,
                    rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                    nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                    steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                    isInlineWebActive = !embeddedStreamWebUrl.isNullOrBlank(),
                    onEnableExtraRemoteModule = onEnableExtraRemoteModule,
                    onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                    onProbeOrConnectExtraRemote = onProbeOrConnectExtraRemote,
                    onDisconnectDeskflow = onDisconnectDeskflow,
                    onEmbedExtraWebClient = onEmbedExtraWebClient,
                    onStopEmbeddedWeb = onStopEmbeddedWeb,
                    onOpenExtraFullBrowser = onOpenExtraFullBrowser,
                    onOpenExtraExternalApp = onOpenExtraExternalApp,
                    onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                    onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                    onRemoveRemoteModeFromList = { m -> onRemoveMode(m.id, false, true) },
                    fallbackWireGuardIp = fallbackWireGuardIp,
                    discoveredRemoteHosts = discoveredRemoteHosts,
                    scanningRemoteServices = scanningRemoteServices,
                    onScanRemoteHosts = onScanRemoteHosts,
                    onSelectDiscoveredRemoteHost = onSelectDiscoveredRemoteHost,
                    steamLinkState = steamLinkState,
                        onPairSteamHost = onPairSteamHost,
                        onNotify = onNotify
                    )
                }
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
                    onApplyTargetResolution = onApplyTargetResolution,
                    sunshineHost = sunshineHost,
                    fallbackWireGuardIp = fallbackWireGuardIp,
                    moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                    moonlightRoutingPreference = moonlightRoutingPreference,
                    moonlightModuleState = moonlightModuleState,
                    moonlightVPlusConfig = moonlightVPlusConfig,
                    moonlightSessionState = moonlightSessionState,
                    onProbeMoonlightHost = onProbeMoonlightHost,
                    onSetMoonlightRoutingPreference = onSetMoonlightRoutingPreference,
                    onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onSetSyncedBrightness = onSetSyncedBrightness,
                    hostVolumeState = hostVolumeState,
                    onSetRemoteHostVolume = onSetRemoteHostVolume,
                    onToggleRemoteHostMute = onToggleRemoteHostMute,
                    onRefreshRemoteHostVolume = onRefreshRemoteHostVolume,
                    onWakeMoonlightHost = onWakeMoonlightHost,
                    vncInstalled = uiState.installedStatus.vncInstalled,
                    vncRoutingPreference = vncRoutingPreference,
                    vncModuleState = vncModuleState,
                    vncConfig = vncConfig,
                    vncSessionState = vncSessionState,
                    onSetVncRoutingPreference = onSetVncRoutingPreference,
                    onUpdateVncConfig = onUpdateVncConfig,
                    onVncSpecialAction = onVncSpecialAction,
                    rdpInstalled = uiState.installedStatus.rdpInstalled,
                    freeRdpRoutingPreference = freeRdpRoutingPreference,
                    freeRdpModuleState = freeRdpModuleState,
                    freeRdpConfig = freeRdpConfig,
                    freeRdpSessionState = freeRdpSessionState,
                    onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                    onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                    extraRemoteConfig = extraRemoteConfig,
                    onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                    steamLinkState = steamLinkState,
                    onDiscoverSteamHosts = onDiscoverSteamHosts,
                    onPairSteamHost = onPairSteamHost,
                    onConnectSteamClient = onConnectSteamClient,
                    onDisconnectSteamClient = onDisconnectSteamClient,
                    onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                    onSaveSteamGame = onSaveSteamGame,
                    onDeleteSteamGame = onDeleteSteamGame,
                    termuxInstalled = uiState.installedStatus.termuxInstalled,
                    onOpenTerminalInDock = { cmd ->
                        pendingTerminalPrefill = cmd
                        showTerminalOverlay = true
                    },
                    onOpenTermux = onOpenTermux,
                    transportFamily = activeStreamFamily,
                    isLocalAdbSession = isLocalAdbSession,
                    matchViewportRes = matchViewportRes,
                    onToggleMatchViewportRes = setMatchViewportRes
                )
                AnimatedVisibility(
                    visible = uiState.streamConfig.mode == RemoteMode.GAME_MODE,
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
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

        if (!fullScreenLandscape) {
            StreamPortraitFullscreenScaffold(
                modeShortLabel = uiState.streamConfig.mode.shortLabel,
                isConnectedStreaming = isConnectedStreaming,
                fullScreenPipelineVisible = fullScreenPipelineVisible,
                showScrcpyControlBar = showScrcpyControlBar,
                onTogglePipeline = { fullScreenPipelineVisible = !fullScreenPipelineVisible },
                onRotateToLandscape = {
                    fullScreenLandscape = true
                    onFullScreenChanged(true, true)
                },
                onExitFullScreen = {
                    setVirtualDragHeld(false)
                    fullScreenLandscape = false
                    onFullScreenChanged(false, false)
                },
                viewport = fullscreenViewport,
                pipelineItems = fullscreenPipelineItems,
                bottomControlBar = streamBottomControlBar,
                modeStrip = streamModeStripSlot,
                activeDeck = streamActiveDeckSlot,
                terminalOverlay = terminalOverlay
            )
            return
        }

        if (!isConnectedStreaming) {
            StreamLandscapePreStreamScaffold(
                modeShortLabel = uiState.streamConfig.mode.shortLabel,
                fullScreenPipelineVisible = fullScreenPipelineVisible,
                fullScreenLandscape = fullScreenLandscape,
                onTogglePipeline = { fullScreenPipelineVisible = !fullScreenPipelineVisible },
                onToggleRotate = {
                    val next = !fullScreenLandscape
                    fullScreenLandscape = next
                    onFullScreenChanged(true, next)
                },
                onExitFullScreen = {
                    setVirtualDragHeld(false)
                    fullScreenLandscape = false
                    onFullScreenChanged(false, false)
                },
                viewport = fullscreenViewport,
                pipelineItems = fullscreenPipelineItems,
                terminalOverlay = terminalOverlay
            )
            return
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("stream_fullscreen_container")
        ) {
            fullscreenViewport(Modifier.fillMaxSize(), true)

            if (fullScreenOverlay == FullScreenStreamOverlay.TOUCHPAD) {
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

            if (fullScreenOverlay == FullScreenStreamOverlay.GAMEPAD) {
                FullScreenVirtualController(
                    gamepadState = gamepadState,
                    isBluetoothHid = isMoonlightMode,
                    amoledBlack = false,
                    controlScale = gamepadScale,
                    controlOpacity = gamepadOpacity,
                    hapticsEnabled = gamepadHapticsEnabled,
                    vibrationIntensity = gamepadVibrationIntensity,
                    gamepadStyle = gamepadStyle,
                    layoutMode = gamepadLayoutMode,
                    touchpadVisibility = gamepadTouchpadVisibility,
                    showL3R3 = gamepadShowL3R3,
                    gyroEnabled = isMoonlightMode && gamepadGyroEnabled,
                    gyroSensitivity = gamepadGyroSensitivity,
                    gyroTarget = gamepadGyroTarget,
                    analogTriggersEnabled = isMoonlightMode && moonlightVPlusConfig.controllerSpoof.analogTriggers &&
                        gamepadStyle != GamepadStyle.NINTENDO && gamepadAnalogTriggersEnabled,
                    freeSticksEnabled = gamepadFreeSticksEnabled,
                    abxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
                    stickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
                    showReadouts = gamepadShowReadouts,
                    controlOffsets = gamepadControlOffsets,
                    editLayoutMode = gamepadEditLayoutMode,
                    onEditLayoutModeChange = { gamepadEditLayoutMode = it },
                    onControlOffsetsChange = onSetGamepadControlOffsets,
                    hidProfile = gamepadHidProfile,
                    geometryLayout = gamepadGeometryLayout,
                    dualTouchpads = gamepadGeometryLayout.dualTouchpads,
                    buttonBoxCount = gamepadButtonBoxCount,
                    tapDeckLanes = gamepadButtonBoxTapLanes,
                    wheelThreePedal = gamepadWheelThreePedal,
                    flightHotas = gamepadFlightHotas,
                    buttonBoxLabels = gamepadButtonBoxLabels,
                    onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
                    onCycleStyle = cycleGamepadStyle,
                    onToggleGyro = { onSetGamepadGyro(!gamepadGyroEnabled, gamepadGyroSensitivity) },
                    onTouchpadMove = { dx, dy -> moveVirtualCursor(dx.toFloat(), dy.toFloat()) },
                    onTouchpadClick = { tapAtVirtualCursor() },
                    macros = gamepadMacros,
                    onOpenCustomize = { showGamepadCustomize = true },
                    onToggleAmoled = {},
                    onExitFullScreen = {
                        setVirtualDragHeld(false)
                        fullScreenLandscape = false
                        onFullScreenChanged(false, false)
                    },
                    overlayMode = true,
                    overlayHeaderContent = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    setVirtualDragHeld(false)
                                    fullScreenOverlay = FullScreenStreamOverlay.TOUCH
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stream_fullscreen_mode_touch")
                            ) {
                                Text(
                                    "Touch",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    setVirtualDragHeld(false)
                                    fullScreenOverlay = FullScreenStreamOverlay.TOUCHPAD
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stream_fullscreen_mode_pad")
                            ) {
                                Text(
                                    "Pad",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    val nextLand = !fullScreenLandscape
                                    fullScreenLandscape = nextLand
                                    onFullScreenChanged(true, nextLand)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stream_fullscreen_rotate_btn")
                            ) {
                                Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.ScreenRotation,
                                        contentDescription = "Rotate screen",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            } else {
                StreamOverlayModeChipsRow(
                    fullScreenOverlay = fullScreenOverlay,
                    onSelectOverlay = { overlay ->
                        setVirtualDragHeld(false)
                        fullScreenOverlay = overlay
                    },
                    onToggleRotate = {
                        val nextLand = !fullScreenLandscape
                        fullScreenLandscape = nextLand
                        onFullScreenChanged(true, nextLand)
                    },
                    onExitFullScreen = {
                        setVirtualDragHeld(false)
                        fullScreenLandscape = false
                        onFullScreenChanged(false, false)
                    },
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
            terminalOverlay()
        }
        return
    }
    val liveHeaderTitle = if (isConnectedStreaming) {
        if (isMoonlightMode) {
            val rtt = if (moonlightSessionState.enetRttMs > 0f) moonlightSessionState.enetRttMs else moonlightSessionState.rttMs
            val fpsVal = streamTelemetry.fps.takeIf { it > 0f }
            if (fpsVal != null) {
                "${"%.0f".format(rtt)}ms · ${"%.0f".format(fpsVal)} FPS"
            } else {
                "${"%.0f".format(rtt)}ms · LIVE"
            }
        } else {
            val decMs = streamTelemetry.decodeLatencyMs
            val fpsVal = streamTelemetry.fps
            when {
                fpsVal > 0f && decMs > 0f -> "${"%.0f".format(decMs)}ms · ${"%.0f".format(fpsVal)} FPS"
                fpsVal > 0f -> "${"%.0f".format(fpsVal)} FPS · LIVE"
                else -> "LIVE"
            }
        }
    } else null
    val headerTitle = liveHeaderTitle ?: if (uiState.streamConfig.mode.isPcRemote) {
        when (uiState.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                ?: sunshineHost.ifBlank { uiState.streamConfig.mode.title }
            else -> uiState.streamConfig.mode.title
        }
    } else {
        activeDeviceName ?: uiState.streamConfig.mode.title
    }
    val liveUpperLabel = stringResource(R.string.label_live_upper)
    val allTransportsLabel = stringResource(R.string.stream_family_all)
    val remoteDesktopLabel = stringResource(R.string.stream_family_rd)
    val readyLabel = stringResource(R.string.stream_ready)
    val headerSubtitle = buildString {
        if (isConnectedStreaming) {
            val vw = streamTelemetry.videoWidth.takeIf { it > 0 } ?: uiState.streamConfig.width
            val vh = streamTelemetry.videoHeight.takeIf { it > 0 } ?: uiState.streamConfig.height
            val codec = if (isMoonlightMode) {
                moonlightSessionState.activeCodec.ifBlank { streamTelemetry.codecName }
            } else {
                streamTelemetry.codecName
            }
            val parts = buildList {
                if (vw > 0 && vh > 0) add("${vw}×${vh}")
                if (codec.isNotBlank() && codec != "-") add(codec)
                if (isMoonlightMode && moonlightSessionState.packetLossPct > 0f) {
                    add("${"%.1f".format(moonlightSessionState.packetLossPct)}% loss")
                }
            }
            append(if (parts.isNotEmpty()) parts.joinToString(" · ") else streamTelemetry.transportLabel.ifBlank { liveUpperLabel })
        } else {
            append(uiState.streamConfig.mode.shortLabel)
            append(" · ")
            if (activeStreamFamily == StreamTransportFamily.ALL) {
                append(allTransportsLabel)
            } else if (activeStreamFamily == StreamTransportFamily.THIS_DEVICE) {
                append(connectedEndpoint?.takeIf { it.isNotBlank() } ?: stringResource(R.string.stream_drawer_device_local_adb))
            } else if (activeStreamFamily == StreamTransportFamily.REMOTE_DESKTOP) {
                val activeEndpoint = when (uiState.streamConfig.mode) {
                    RemoteMode.MOONLIGHT -> moonlightSessionState.activeHostRouteLabel.ifBlank {
                        moonlightVPlusConfig.hostRoute.label
                    }
                    RemoteMode.VNC -> vncConfig.resolveEndpoint(fallbackWg = fallbackWireGuardIp)
                        .takeIf { it.isNotBlank() }?.let { "$it:${vncConfig.port}" }
                        ?: vncSessionState.statusDetail.ifBlank { remoteDesktopLabel }
                    RemoteMode.RDP -> freeRdpConfig.resolveEndpoint(fallbackWg = fallbackWireGuardIp)
                        .takeIf { it.isNotBlank() }?.let { "$it:${freeRdpConfig.port}" }
                        ?: freeRdpSessionState.statusDetail.ifBlank { remoteDesktopLabel }
                    RemoteMode.STEAM_REMOTE -> steamLinkState.activeHostName.ifBlank {
                        steamLinkState.activeHost.ifBlank { remoteDesktopLabel }
                    }
                    RemoteMode.CHROME_REMOTE -> extraRemoteConfig.chromeRemoteWebUrl.removePrefix("https://").removePrefix("http://").ifBlank { "remotedesktop.google.com" }
                    else -> {
                        val proto = uiState.streamConfig.mode.toExtraRemoteProtocolOrNull()
                        if (proto != null) {
                            val h = extraRemoteConfig.resolveHost(fallbackWg = fallbackWireGuardIp)
                            if (h.isNotBlank()) "$h:${extraRemoteConfig.activePort(proto)}" else remoteDesktopLabel
                        } else {
                            remoteDesktopLabel
                        }
                    }
                }
                append(activeEndpoint)
            } else if (!connectedEndpoint.isNullOrBlank()) {
                val role = uiState.deviceTelemetry.detectedRoleLabel
                val os = uiState.deviceTelemetry.androidVersion.takeIf { it.isNotBlank() && it != "-" }
                val detail = listOfNotNull(role.takeIf { it.isNotBlank() }, os).joinToString(" · ")
                if (detail.isNotBlank()) {
                    append(detail)
                } else {
                    append(connectedEndpoint)
                }
            } else {
                append(if (!uiState.streamConfig.mode.isPcRemote) stringResource(R.string.stream_adb_offline) else readyLabel)
            }
        }
    }

    val headerClipboard = LocalClipboardManager.current
    val liveSnapshotText = if (isConnectedStreaming) {
        if (isMoonlightMode) {
            val host = moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                ?: sunshineHost.ifBlank { "PC Host" }
            val rtt = if (moonlightSessionState.enetRttMs > 0f) moonlightSessionState.enetRttMs else moonlightSessionState.rttMs
            "$host · ${moonlightSessionState.activeCodec} · RTT ${"%.0f".format(rtt)}ms · Dec ${"%.1f".format(moonlightSessionState.decodeMs)}ms · ${"%.1f".format(moonlightSessionState.packetLossPct)}% loss"
        } else {
            val ep = connectedEndpoint?.takeIf { it.isNotBlank() } ?: activeDeviceName ?: "Device"
            "$ep · ${streamTelemetry.codecName} · Dec ${"%.1f".format(streamTelemetry.decodeLatencyMs)}ms · ${"%.0f".format(streamTelemetry.fps)} fps"
        }
    } else null

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            StreamTransportHeader(
                activeFamily = activeStreamFamily,
                activeMode = uiState.streamConfig.mode,
                isStreaming = isConnectedStreaming,
                statusTitle = headerTitle,
                statusSubtitle = headerSubtitle,
                onSelectFamily = selectStreamFamily,
                onCycleFamily = {
                    val entries = StreamTransportFamily.entries
                    val next = entries[(entries.indexOf(activeStreamFamily) + 1) % entries.size]
                    selectStreamFamily(next)
                },
                onToggleStream = {
                    if (isConnectedStreaming) onStopStream() else onStartStream()
                },
                onOpenTerminal = { showTerminalOverlay = true },
                activeHostRoute = moonlightVPlusConfig.hostRoute,
                onSelectHostRoute = { route ->
                    onUpdateMoonlightVPlusConfig { it.copy(hostRoute = route) }
                },
                audioSource = uiState.streamConfig.audioSource,
                audioCodec = uiState.streamConfig.audioCodec,
                audioBufferMs = uiState.streamConfig.audioBufferMs,
                onSelectAudioSource = { src ->
                    onApplyLiveConfigChange { it.copy(audioSource = src) }
                },
                onSelectAudioCodec = { codec ->
                    onApplyLiveConfigChange { it.copy(audioCodec = codec) }
                },
                onSelectAudioBufferMs = { ms ->
                    onApplyLiveConfigChange { it.copy(audioBufferMs = ms) }
                },
                onReconnect = onReconnectStream,
                onEnterFullScreen = enterFullScreenOverlay,
                onWakeHost = {
                    val mode = uiState.streamConfig.mode
                    val mac = if (mode == RemoteMode.MOONLIGHT) {
                        moonlightVPlusConfig.hostMacAddress
                            .ifBlank { moonlightVPlusConfig.activeSavedHost()?.macAddress.orEmpty() }
                            .ifBlank { moonlightSessionState.hostInfo?.macAddress.orEmpty() }
                    } else {
                        moonlightVPlusConfig.activeSavedHost()?.macAddress.orEmpty()
                    }
                    if (mac.isBlank()) {
                        onNotify("No MAC address saved for ${mode.shortLabel} host")
                    } else {
                        onWakeMoonlightHost(mac)
                    }
                },
                onCopyCommand = {
                    val mode = uiState.streamConfig.mode
                    val (cmd, label) = when (mode) {
                        RemoteMode.RDP -> {
                            freeRdpConfig.buildFreeRdpCommand(fallbackWg = fallbackWireGuardIp) to "RDP command"
                        }
                        RemoteMode.VNC -> {
                            val host = vncConfig.resolveEndpoint(fallbackWg = fallbackWireGuardIp).ifBlank { "<host>" }
                            "vncviewer $host::${vncConfig.port}" to "VNC command"
                        }
                        RemoteMode.MOONLIGHT -> {
                            val savedHost = moonlightVPlusConfig.activeSavedHost()?.let {
                                it.lanHost.ifBlank { it.tailnetHost }.ifBlank { it.wireguardHost }.ifBlank { it.externalHost }
                            }.orEmpty()
                            val host = sunshineHost.ifBlank { savedHost }.ifBlank { "<host>" }
                            "moonlight stream $host" to "Moonlight command"
                        }
                        RemoteMode.STEAM_REMOTE -> {
                            val host = steamLinkState.activeHost.ifBlank { "<host>" }
                            "steam://connect/$host" to "Steam Link URI"
                        }
                        RemoteMode.CHROME_REMOTE -> {
                            extraRemoteConfig.chromeRemoteWebUrl.ifBlank { "https://remotedesktop.google.com/access" } to "Chrome Remote URL"
                        }
                        else -> {
                            val proto = mode.toExtraRemoteProtocolOrNull()
                            if (proto != null) {
                                val host = extraRemoteConfig.resolveHost(fallbackWg = fallbackWireGuardIp).ifBlank { "<host>" }
                                "${proto.name.lowercase()}://$host:${extraRemoteConfig.activePort(proto)}" to "${mode.shortLabel} URI"
                            } else {
                                val serial = connectedEndpoint?.takeIf { it.isNotBlank() } ?: "<device>"
                                uiState.streamConfig.buildScrcpyCommand(serial) to "scrcpy command"
                            }
                        }
                    }
                    headerClipboard.setText(AnnotatedString(cmd))
                    onNotify("Copied $label")
                },
                liveSnapshotText = liveSnapshotText,
                savedDevices = savedDevices,
                selectedDeviceId = uiState.selectedDevice?.id,
                connectedEndpoint = connectedEndpoint,
                embeddedLocalAdbEndpoint = embeddedLocalAdbEndpoint,
                onSelectDevice = { dev ->
                    if (activeStreamFamily == StreamTransportFamily.THIS_DEVICE) {
                        selectedStreamFamilyName = StreamTransportFamily.SCRCPY.name
                    }
                    onSelectDevice(dev)
                },
                onSelectLocalAdbDevice = onSelectLocalAdbDevice,
                onDisconnectDevice = if (onDisconnectAdb != null) {
                    {
                        if (isConnectedStreaming) onStopStream()
                        onDisconnectAdb()
                        if (activeStreamFamily == StreamTransportFamily.THIS_DEVICE) {
                            selectedStreamFamilyName = StreamTransportFamily.ALL.name
                        }
                        onNotify("Disconnected")
                    }
                } else null,
                videoStretchMode = effectiveVideoStretchMode,
                onSelectVideoStretchMode = { nextMode ->
                    if (isMoonlightMode) {
                        onUpdateMoonlightVPlusConfig { it.copy(videoStretchMode = nextMode) }
                    } else {
                        streamVideoStretchMode = nextMode
                        streamPrefs.edit().putString("stretch_mode", nextMode.name).apply()
                    }
                },
                isTv = rememberIsAndroidTv()
            )
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { dockAreaSizePx = it }
            ) {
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .animateContentSize(animationSpec = DockMotion.sizeSpring)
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
                                showVirtualCursor = isConnectedStreaming &&
                                    activeInput == StreamInputMode.TOUCHPAD &&
                                    mouseLayout != com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH,
                                cursorX = virtualCursorX,
                                cursorY = virtualCursorY,
                                cursorHeld = virtualDragHeld,
                                topBarHidden = topBarHidden,
                                onToggleTopBarHidden = { topBarHidden = !topBarHidden },
                                videoStretchMode = effectiveVideoStretchMode,
                                onEnterFullScreen = enterFullScreenOverlay,
                                onEnterPipMode = onEnterPipMode,
                                onOpenTerminal = null,
                            sunshineHost = sunshineHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            moonlightVPlusConfig = moonlightVPlusConfig,
                            moonlightSessionState = moonlightSessionState,
                            moonlightModuleReady = moonlightModuleState.isReady,
                            moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                            vncFramebuffer = vncFramebuffer,
                            vncConfig = vncConfig,
                            vncSessionState = vncSessionState,
                            vncRoutingPreference = vncRoutingPreference,
                            onProbeVncHost = onProbeVncHost,
                            onUpdateVncConfig = onUpdateVncConfig,
                            freeRdpFramebuffer = freeRdpFramebuffer,
                            freeRdpConfig = freeRdpConfig,
                            freeRdpSessionState = freeRdpSessionState,
                            freeRdpRoutingPreference = freeRdpRoutingPreference,
                            onProbeFreeRdpHost = onProbeFreeRdpHost,
                            onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                            onUpdateSunshineHost = onUpdateSunshineHost,
                            onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                            onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                            moonlightRoutingPreference = moonlightRoutingPreference,
                            onProbeMoonlightHost = onProbeMoonlightHost,
                            onPairMoonlightHost = onPairMoonlightHost,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            onSelectMoonlightApp = { app ->
                                onUpdateMoonlightVPlusConfig { cfg ->
                                    cfg.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                                }
                            },
                            extraRemoteConfig = extraRemoteConfig,
                            extraRemoteState = extraRemoteState,
                            rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                            nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                            steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                            embeddedStreamWebUrl = embeddedStreamWebUrl,
                            embeddedStreamWebLabel = embeddedStreamWebLabel,
                            tailnetState = tailnetState,
                            wireguardState = wireguardState,
                            onOpenExtraExternalApp = onOpenExtraExternalApp,
                            onEmbedExtraWebClient = onEmbedExtraWebClient,
                            onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                            onProbeExtraRemote = onProbeOrConnectExtraRemote,
                            onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                            steamLinkState = steamLinkState,
                            onDiscoverSteamHosts = onDiscoverSteamHosts,
                            onPairSteamHost = onPairSteamHost,
                            onConnectSteamClient = onConnectSteamClient,
                            onDisconnectSteamClient = onDisconnectSteamClient,
                            onLaunchChromeRemote = onLaunchChromeRemote,
                            onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                            onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                            modifier = Modifier.weight(1f)
                        )
                        if (isConnectedStreaming) {
                            AnimatedVisibility(
                                visible = showScrcpyControlBar,
                                enter = DockMotion.panelEnter,
                                exit = DockMotion.panelExit
                            ) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    streamBottomControlBar()
                                }
                            }
                        } else if (uiState.streamConfig.mode.isPcRemote || showScrcpyControlBar) {
                            Spacer(Modifier.height(12.dp))
                            StreamMiddleControlDeck(
                                mode = uiState.streamConfig.mode,
                                adbControlBar = {
                                    streamBottomControlBar()
                                },
                                sunshineHost = sunshineHost,
                                moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                                routingPreference = moonlightRoutingPreference,
                                moduleState = moonlightModuleState,
                                vPlusConfig = moonlightVPlusConfig,
                                sessionState = moonlightSessionState,
                                onSetRoutingPreference = onSetMoonlightRoutingPreference,
                                onInstallModule = onInstallMoonlightModule,
                                onLaunchInstalledApp = onLaunchInstalledMoonlightApp,
                                onUpdateHost = onUpdateSunshineHost,
                                onProbeHost = onProbeMoonlightHost,
                                onPairHost = onPairMoonlightHost,
                                onOpenSunshineWebUi = onOpenSunshineWebUi,
                                onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                                onStartEmbeddedStream = onStartMoonlightEmbeddedStream,
                                onStopEmbeddedStream = onStopMoonlightEmbeddedStream,
                                onEnterPipMode = onEnterPipMode,
                                onLaunchRdpClient = onLaunchRdpClient,
                                onOpenRdpStore = onOpenRdpStore,
                                onLaunchChromeRemote = onLaunchChromeRemote,
                                onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                                onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                                vncInstalled = uiState.installedStatus.vncInstalled,
                                vncPackage = uiState.installedStatus.vncPackage,
                                vncApps = uiState.installedStatus.vncApps,
                                vncRoutingPreference = vncRoutingPreference,
                                vncModuleState = vncModuleState,
                                vncConfig = vncConfig,
                                vncState = vncSessionState,
                                onSetVncRoutingPreference = onSetVncRoutingPreference,
                                onUpdateVncConfig = onUpdateVncConfig,
                                onSelectVncApp = onSelectVncApp,
                                onEnableVncModule = onEnableVncModule,
                                onProbeVncHost = onProbeVncHost,
                                onConnectVncEmbedded = onConnectVncEmbedded,
                                onDisconnectVncEmbedded = onDisconnectVncEmbedded,
                                onOpenVncApp = onOpenVncApp,
                                rdpInstalled = uiState.installedStatus.rdpInstalled,
                                freeRdpAppInstalled = uiState.installedStatus.freeRdpInstalled,
                                freeRdpRoutingPreference = freeRdpRoutingPreference,
                                freeRdpModuleState = freeRdpModuleState,
                                freeRdpConfig = freeRdpConfig,
                                freeRdpState = freeRdpSessionState,
                                onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                                onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                                onEnableFreeRdpModule = onEnableFreeRdpModule,
                                onProbeFreeRdpHost = onProbeFreeRdpHost,
                                onConnectFreeRdpEmbedded = onConnectFreeRdpEmbedded,
                                onDisconnectFreeRdpEmbedded = onDisconnectFreeRdpEmbedded,
                                extraRemoteModuleState = extraRemoteModuleState,
                                extraRemoteConfig = extraRemoteConfig,
                                extraRemoteState = extraRemoteState,
                                rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                                nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                                steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                                isInlineWebActive = !embeddedStreamWebUrl.isNullOrBlank(),
                                onEnableExtraRemoteModule = onEnableExtraRemoteModule,
                                onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                                onProbeOrConnectExtraRemote = onProbeOrConnectExtraRemote,
                                onDisconnectDeskflow = onDisconnectDeskflow,
                                onEmbedExtraWebClient = onEmbedExtraWebClient,
                                onStopEmbeddedWeb = onStopEmbeddedWeb,
                                onOpenExtraFullBrowser = onOpenExtraFullBrowser,
                                onOpenExtraExternalApp = onOpenExtraExternalApp,
                                onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                                onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                                onRemoveRemoteModeFromList = { m -> onRemoveMode(m.id, false, true) },
                                fallbackWireGuardIp = fallbackWireGuardIp,
                                discoveredRemoteHosts = discoveredRemoteHosts,
                                scanningRemoteServices = scanningRemoteServices,
                                onScanRemoteHosts = onScanRemoteHosts,
                                onSelectDiscoveredRemoteHost = onSelectDiscoveredRemoteHost,
                                steamLinkState = steamLinkState,
                                onPairSteamHost = onPairSteamHost,
                                onNotify = onNotify
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = isConnectedStreaming,
                        enter = DockMotion.rowEnter,
                        exit = DockMotion.rowExit
                    ) {
                        streamModeStripSlot(enterFullScreenOverlay)
                    }
                }

                if (isConnectedStreaming) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        streamActiveDeckSlot(300, enterFullScreenOverlay)
                    }
                } else LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (keyboardOpen) {
                        item {
                            RemoteKeyboardDeck(
                                isBluetoothHid = false,
                                showModifiers = showKeyboardModifiers,
                                onToggleShowModifiers = onSetShowKeyboardModifiers,
                                onSendText = onSendText,
                                onSendKey = onSendHidKey,
                                autoFocus = true,
                                onClose = { activeInput = StreamInputMode.TOUCHPAD }
                            )
                        }
                    }
                    if (showPipeline) {
                        item(key = "wide_stream_pipeline") {
                            Column {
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
                                    onApplyTargetResolution = onApplyTargetResolution,
                                    sunshineHost = sunshineHost,
                                    fallbackWireGuardIp = fallbackWireGuardIp,
                                    moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                                    moonlightRoutingPreference = moonlightRoutingPreference,
                                    moonlightModuleState = moonlightModuleState,
                                    moonlightVPlusConfig = moonlightVPlusConfig,
                                    moonlightSessionState = moonlightSessionState,
                                    onProbeMoonlightHost = onProbeMoonlightHost,
                                    onSetMoonlightRoutingPreference = onSetMoonlightRoutingPreference,
                                    onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                                    onSetSyncedBrightness = onSetSyncedBrightness,
                                    hostVolumeState = hostVolumeState,
                                    onSetRemoteHostVolume = onSetRemoteHostVolume,
                                    onToggleRemoteHostMute = onToggleRemoteHostMute,
                                    onRefreshRemoteHostVolume = onRefreshRemoteHostVolume,
                                    onWakeMoonlightHost = onWakeMoonlightHost,
                                    vncInstalled = uiState.installedStatus.vncInstalled,
                                    vncRoutingPreference = vncRoutingPreference,
                                    vncModuleState = vncModuleState,
                                    vncConfig = vncConfig,
                                    vncSessionState = vncSessionState,
                                    onSetVncRoutingPreference = onSetVncRoutingPreference,
                                    onUpdateVncConfig = onUpdateVncConfig,
                                    onVncSpecialAction = onVncSpecialAction,
                                    rdpInstalled = uiState.installedStatus.rdpInstalled,
                                    freeRdpRoutingPreference = freeRdpRoutingPreference,
                                    freeRdpModuleState = freeRdpModuleState,
                                    freeRdpConfig = freeRdpConfig,
                                    freeRdpSessionState = freeRdpSessionState,
                                    onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                                    onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                                    extraRemoteConfig = extraRemoteConfig,
                                    onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                                    steamLinkState = steamLinkState,
                                    onDiscoverSteamHosts = onDiscoverSteamHosts,
                                    onPairSteamHost = onPairSteamHost,
                                    onConnectSteamClient = onConnectSteamClient,
                                    onDisconnectSteamClient = onDisconnectSteamClient,
                                    onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                                    onSaveSteamGame = onSaveSteamGame,
                                    onDeleteSteamGame = onDeleteSteamGame,
                                    termuxInstalled = uiState.installedStatus.termuxInstalled,
                                    onOpenTerminalInDock = { cmd ->
                                        pendingTerminalPrefill = cmd
                                        showTerminalOverlay = true
                                    },
                                    onOpenTermux = onOpenTermux,
                                    transportFamily = activeStreamFamily,
                                    isLocalAdbSession = isLocalAdbSession,
                                    matchViewportRes = matchViewportRes,
                                    onToggleMatchViewportRes = setMatchViewportRes
                                )
                                AnimatedVisibility(
                                    visible = uiState.streamConfig.mode == RemoteMode.GAME_MODE,
                                    enter = DockMotion.panelEnter,
                                    exit = DockMotion.panelExit
                                ) {
                                    Column {
                                        Spacer(Modifier.height(14.dp))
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
            }
        } else {
            // Compact Portrait Phone Layout
            if (isConnectedStreaming) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = if (topBarHidden) 4.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                            showVirtualCursor = activeInput == StreamInputMode.TOUCHPAD &&
                                mouseLayout != com.example.ui.components.MouseLayoutVariant.DIRECT_TOUCH,
                            cursorX = virtualCursorX,
                            cursorY = virtualCursorY,
                            cursorHeld = virtualDragHeld,
                            topBarHidden = topBarHidden,
                            onToggleTopBarHidden = { topBarHidden = !topBarHidden },
                            videoStretchMode = effectiveVideoStretchMode,
                            onEnterFullScreen = enterFullScreenOverlay,
                            onEnterPipMode = onEnterPipMode,
                            onOpenTerminal = null,
                            fillViewportHeight = false,
                            sunshineHost = sunshineHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            moonlightVPlusConfig = moonlightVPlusConfig,
                            moonlightSessionState = moonlightSessionState,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            extraRemoteConfig = extraRemoteConfig,
                            extraRemoteState = extraRemoteState,
                            rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                            nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                            steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                            vncFramebuffer = vncFramebuffer,
                            vncConfig = vncConfig,
                            vncSessionState = vncSessionState,
                            vncRoutingPreference = vncRoutingPreference,
                            onProbeVncHost = onProbeVncHost,
                            onUpdateVncConfig = onUpdateVncConfig,
                            freeRdpFramebuffer = freeRdpFramebuffer,
                            freeRdpConfig = freeRdpConfig,
                            freeRdpSessionState = freeRdpSessionState,
                            freeRdpRoutingPreference = freeRdpRoutingPreference,
                            onProbeFreeRdpHost = onProbeFreeRdpHost,
                            onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                            onUpdateSunshineHost = onUpdateSunshineHost,
                            onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                            onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                            embeddedStreamWebUrl = embeddedStreamWebUrl,
                            embeddedStreamWebLabel = embeddedStreamWebLabel,
                            tailnetState = tailnetState,
                            wireguardState = wireguardState,
                            onOpenExtraExternalApp = onOpenExtraExternalApp,
                            onEmbedExtraWebClient = onEmbedExtraWebClient,
                            onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                            onProbeExtraRemote = onProbeOrConnectExtraRemote,
                            onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                            steamLinkState = steamLinkState,
                            onDiscoverSteamHosts = onDiscoverSteamHosts,
                            onPairSteamHost = onPairSteamHost,
                            onConnectSteamClient = onConnectSteamClient,
                            onDisconnectSteamClient = onDisconnectSteamClient,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AnimatedVisibility(
                            visible = showScrcpyControlBar,
                            enter = DockMotion.panelEnter,
                            exit = DockMotion.panelExit
                        ) {
                            Column {
                                Spacer(Modifier.height(8.dp))
                                streamBottomControlBar()
                            }
                        }
                    }
                    streamModeStripSlot(enterFullScreenOverlay)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        streamActiveDeckSlot(240, enterFullScreenOverlay)
                    }
                }
            } else LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "portrait_viewport_and_adb_bar") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = DockMotion.sizeSpring)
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
                            showVirtualCursor = false,
                            cursorX = virtualCursorX,
                            cursorY = virtualCursorY,
                            cursorHeld = virtualDragHeld,
                            topBarHidden = topBarHidden,
                            onToggleTopBarHidden = { topBarHidden = !topBarHidden },
                            videoStretchMode = effectiveVideoStretchMode,
                            onEnterFullScreen = enterFullScreenOverlay,
                            onEnterPipMode = onEnterPipMode,
                            onOpenTerminal = null,
                            fillViewportHeight = false,
                            sunshineHost = sunshineHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            moonlightVPlusConfig = moonlightVPlusConfig,
                            moonlightSessionState = moonlightSessionState,
                            moonlightModuleReady = moonlightModuleState.isReady,
                            moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                            moonlightRoutingPreference = moonlightRoutingPreference,
                            vncFramebuffer = vncFramebuffer,
                            vncConfig = vncConfig,
                            vncSessionState = vncSessionState,
                            vncRoutingPreference = vncRoutingPreference,
                            onProbeVncHost = onProbeVncHost,
                            onUpdateVncConfig = onUpdateVncConfig,
                            freeRdpFramebuffer = freeRdpFramebuffer,
                            freeRdpConfig = freeRdpConfig,
                            freeRdpSessionState = freeRdpSessionState,
                            freeRdpRoutingPreference = freeRdpRoutingPreference,
                            onProbeFreeRdpHost = onProbeFreeRdpHost,
                            onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                            onUpdateSunshineHost = onUpdateSunshineHost,
                            onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                            onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                            onProbeMoonlightHost = onProbeMoonlightHost,
                            onPairMoonlightHost = onPairMoonlightHost,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            onSelectMoonlightApp = { app ->
                                onUpdateMoonlightVPlusConfig { cfg ->
                                    cfg.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                                }
                            },
                            extraRemoteConfig = extraRemoteConfig,
                            extraRemoteState = extraRemoteState,
                            rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                            nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                            steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                            embeddedStreamWebUrl = embeddedStreamWebUrl,
                            embeddedStreamWebLabel = embeddedStreamWebLabel,
                            tailnetState = tailnetState,
                            wireguardState = wireguardState,
                            onOpenExtraExternalApp = onOpenExtraExternalApp,
                            onEmbedExtraWebClient = onEmbedExtraWebClient,
                            onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                            onProbeExtraRemote = onProbeOrConnectExtraRemote,
                            onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                            steamLinkState = steamLinkState,
                            onDiscoverSteamHosts = onDiscoverSteamHosts,
                            onPairSteamHost = onPairSteamHost,
                            onConnectSteamClient = onConnectSteamClient,
                            onDisconnectSteamClient = onDisconnectSteamClient,
                            onLaunchChromeRemote = onLaunchChromeRemote,
                            onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                            onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (uiState.streamConfig.mode.isPcRemote || showScrcpyControlBar) {
                            Spacer(Modifier.height(12.dp))
                            StreamMiddleControlDeck(
                                mode = uiState.streamConfig.mode,
                                adbControlBar = {
                                    streamBottomControlBar()
                                },
                            sunshineHost = sunshineHost,
                            moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                            routingPreference = moonlightRoutingPreference,
                            moduleState = moonlightModuleState,
                            vPlusConfig = moonlightVPlusConfig,
                            sessionState = moonlightSessionState,
                            onSetRoutingPreference = onSetMoonlightRoutingPreference,
                            onInstallModule = onInstallMoonlightModule,
                            onLaunchInstalledApp = onLaunchInstalledMoonlightApp,
                            onUpdateHost = onUpdateSunshineHost,
                            onProbeHost = onProbeMoonlightHost,
                            onPairHost = onPairMoonlightHost,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                            onStartEmbeddedStream = onStartMoonlightEmbeddedStream,
                            onStopEmbeddedStream = onStopMoonlightEmbeddedStream,
                            onEnterPipMode = onEnterPipMode,
                            onLaunchRdpClient = onLaunchRdpClient,
                            onOpenRdpStore = onOpenRdpStore,
                            onLaunchChromeRemote = onLaunchChromeRemote,
                            onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                            onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                            vncInstalled = uiState.installedStatus.vncInstalled,
                            vncPackage = uiState.installedStatus.vncPackage,
                            vncApps = uiState.installedStatus.vncApps,
                            vncRoutingPreference = vncRoutingPreference,
                            vncModuleState = vncModuleState,
                            vncConfig = vncConfig,
                            vncState = vncSessionState,
                            onSetVncRoutingPreference = onSetVncRoutingPreference,
                            onUpdateVncConfig = onUpdateVncConfig,
                            onSelectVncApp = onSelectVncApp,
                            onEnableVncModule = onEnableVncModule,
                            onProbeVncHost = onProbeVncHost,
                            onConnectVncEmbedded = onConnectVncEmbedded,
                            onDisconnectVncEmbedded = onDisconnectVncEmbedded,
                            onOpenVncApp = onOpenVncApp,
                            rdpInstalled = uiState.installedStatus.rdpInstalled,
                            freeRdpAppInstalled = uiState.installedStatus.freeRdpInstalled,
                            freeRdpRoutingPreference = freeRdpRoutingPreference,
                            freeRdpModuleState = freeRdpModuleState,
                            freeRdpConfig = freeRdpConfig,
                            freeRdpState = freeRdpSessionState,
                            onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                            onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                            onEnableFreeRdpModule = onEnableFreeRdpModule,
                            onProbeFreeRdpHost = onProbeFreeRdpHost,
                            onConnectFreeRdpEmbedded = onConnectFreeRdpEmbedded,
                            onDisconnectFreeRdpEmbedded = onDisconnectFreeRdpEmbedded,
                            extraRemoteModuleState = extraRemoteModuleState,
                            extraRemoteConfig = extraRemoteConfig,
                            extraRemoteState = extraRemoteState,
                            rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                            nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                            steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                            isInlineWebActive = !embeddedStreamWebUrl.isNullOrBlank(),
                            onEnableExtraRemoteModule = onEnableExtraRemoteModule,
                            onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                            onProbeOrConnectExtraRemote = onProbeOrConnectExtraRemote,
                            onDisconnectDeskflow = onDisconnectDeskflow,
                            onEmbedExtraWebClient = onEmbedExtraWebClient,
                            onStopEmbeddedWeb = onStopEmbeddedWeb,
                            onOpenExtraFullBrowser = onOpenExtraFullBrowser,
                            onOpenExtraExternalApp = onOpenExtraExternalApp,
                            onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                            onToggleRemoteAppDisabled = onToggleRemoteAppDisabled,
                            onRemoveRemoteModeFromList = { m -> onRemoveMode(m.id, false, true) },
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            discoveredRemoteHosts = discoveredRemoteHosts,
                            scanningRemoteServices = scanningRemoteServices,
                            onScanRemoteHosts = onScanRemoteHosts,
                            onSelectDiscoveredRemoteHost = onSelectDiscoveredRemoteHost,
                            steamLinkState = steamLinkState,
                            onPairSteamHost = onPairSteamHost,
                            onNotify = onNotify
                        )
                        }
                    }
                }
                if (keyboardOpen) {
                    item {
                        RemoteKeyboardDeck(
                            isBluetoothHid = false,
                            showModifiers = showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
                            onSendText = onSendText,
                            onSendKey = onSendHidKey,
                            autoFocus = true,
                            onClose = { activeInput = StreamInputMode.TOUCHPAD }
                        )
                    }
                }
                if (showPipeline) {
                    item(key = "portrait_stream_pipeline") {
                        Column {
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
                                onApplyTargetResolution = onApplyTargetResolution,
                                sunshineHost = sunshineHost,
                                fallbackWireGuardIp = fallbackWireGuardIp,
                                moonlightAppInstalled = uiState.installedStatus.moonlightInstalled,
                                moonlightRoutingPreference = moonlightRoutingPreference,
                                moonlightModuleState = moonlightModuleState,
                                moonlightVPlusConfig = moonlightVPlusConfig,
                                moonlightSessionState = moonlightSessionState,
                                onProbeMoonlightHost = onProbeMoonlightHost,
                                onSetMoonlightRoutingPreference = onSetMoonlightRoutingPreference,
                                onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                                onSetSyncedBrightness = onSetSyncedBrightness,
                                hostVolumeState = hostVolumeState,
                                onSetRemoteHostVolume = onSetRemoteHostVolume,
                                onToggleRemoteHostMute = onToggleRemoteHostMute,
                                onRefreshRemoteHostVolume = onRefreshRemoteHostVolume,
                                onWakeMoonlightHost = onWakeMoonlightHost,
                                vncInstalled = uiState.installedStatus.vncInstalled,
                                vncRoutingPreference = vncRoutingPreference,
                                vncModuleState = vncModuleState,
                                vncConfig = vncConfig,
                                vncSessionState = vncSessionState,
                                onSetVncRoutingPreference = onSetVncRoutingPreference,
                                onUpdateVncConfig = onUpdateVncConfig,
                                onVncSpecialAction = onVncSpecialAction,
                                rdpInstalled = uiState.installedStatus.rdpInstalled,
                                freeRdpRoutingPreference = freeRdpRoutingPreference,
                                freeRdpModuleState = freeRdpModuleState,
                                freeRdpConfig = freeRdpConfig,
                                freeRdpSessionState = freeRdpSessionState,
                                onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                                onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                                extraRemoteConfig = extraRemoteConfig,
                                onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                                steamLinkState = steamLinkState,
                                onDiscoverSteamHosts = onDiscoverSteamHosts,
                                onPairSteamHost = onPairSteamHost,
                                onConnectSteamClient = onConnectSteamClient,
                                onDisconnectSteamClient = onDisconnectSteamClient,
                                onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                                onSaveSteamGame = onSaveSteamGame,
                                onDeleteSteamGame = onDeleteSteamGame,
                                termuxInstalled = uiState.installedStatus.termuxInstalled,
                                onOpenTerminalInDock = { cmd ->
                                    pendingTerminalPrefill = cmd
                                    showTerminalOverlay = true
                                },
                                onOpenTermux = onOpenTermux,
                                transportFamily = activeStreamFamily,
                                isLocalAdbSession = isLocalAdbSession,
                                matchViewportRes = matchViewportRes,
                                onToggleMatchViewportRes = setMatchViewportRes
                            )
                            AnimatedVisibility(
                                visible = uiState.streamConfig.mode == RemoteMode.GAME_MODE,
                                enter = DockMotion.panelEnter,
                                exit = DockMotion.panelExit
                            ) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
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
        }
        }
        }

        terminalOverlay()
    }
}

@Composable
private fun StreamPortraitFullscreenScaffold(
    modeShortLabel: String,
    isConnectedStreaming: Boolean,
    fullScreenPipelineVisible: Boolean,
    showScrcpyControlBar: Boolean,
    onTogglePipeline: () -> Unit,
    onRotateToLandscape: () -> Unit,
    onExitFullScreen: () -> Unit,
    viewport: @Composable (Modifier, Boolean) -> Unit,
    pipelineItems: @Composable () -> Unit,
    bottomControlBar: @Composable () -> Unit,
    modeStrip: @Composable (() -> Unit) -> Unit,
    activeDeck: @Composable (Int, () -> Unit) -> Unit,
    terminalOverlay: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("stream_fullscreen_container")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TelemetryPill(
                        label = "$modeShortLabel · ${if (isConnectedStreaming) "LIVE" else "PORTRAIT"}",
                        dotColor = if (isConnectedStreaming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    if (!isConnectedStreaming) {
                        FilterChip(
                            selected = fullScreenPipelineVisible,
                            onClick = onTogglePipeline,
                            leadingIcon = {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = if (fullScreenPipelineVisible) "Pipeline On" else "Pipeline",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stream_fullscreen_pipeline_toggle")
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRotateToLandscape,
                        modifier = Modifier.testTag("stream_fullscreen_rotate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = "Rotate to landscape fullscreen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onExitFullScreen,
                        modifier = Modifier.testTag("stream_fullscreen_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit fullscreen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (!isConnectedStreaming) {
            if (!fullScreenPipelineVisible) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    viewport(Modifier.fillMaxWidth(), false)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "fullscreen_portrait_viewport") {
                        viewport(Modifier.fillMaxWidth(), false)
                    }
                    item(key = "fullscreen_portrait_pipeline") {
                        pipelineItems()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                viewport(Modifier.fillMaxWidth(), false)
                AnimatedVisibility(
                    visible = showScrcpyControlBar,
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
                    bottomControlBar()
                }
                modeStrip(onRotateToLandscape)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    activeDeck(240, onRotateToLandscape)
                }
            }
        }
        terminalOverlay()
    }
}

@Composable
private fun StreamLandscapePreStreamScaffold(
    modeShortLabel: String,
    fullScreenPipelineVisible: Boolean,
    fullScreenLandscape: Boolean,
    onTogglePipeline: () -> Unit,
    onToggleRotate: () -> Unit,
    onExitFullScreen: () -> Unit,
    viewport: @Composable (Modifier, Boolean) -> Unit,
    pipelineItems: @Composable () -> Unit,
    terminalOverlay: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("stream_fullscreen_container")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TelemetryPill(
                        label = "$modeShortLabel · FULLSCREEN",
                        dotColor = MaterialTheme.colorScheme.primary
                    )
                    FilterChip(
                        selected = fullScreenPipelineVisible,
                        onClick = onTogglePipeline,
                        leadingIcon = {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = if (fullScreenPipelineVisible) "Pipeline On" else "Pipeline",
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stream_fullscreen_pipeline_toggle")
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleRotate,
                        modifier = Modifier.testTag("stream_fullscreen_rotate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = "Rotate fullscreen viewport",
                            tint = if (fullScreenLandscape) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onExitFullScreen,
                        modifier = Modifier.testTag("stream_fullscreen_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit fullscreen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWideFullscreen = maxWidth >= 700.dp
            if (!fullScreenPipelineVisible) {
                viewport(Modifier.fillMaxSize(), true)
            } else if (isWideFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    viewport(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        true
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "fullscreen_wide_pipeline") {
                            pipelineItems()
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "fullscreen_portrait_viewport") {
                        viewport(Modifier.fillMaxWidth(), false)
                    }
                    item(key = "fullscreen_portrait_pipeline") {
                        pipelineItems()
                    }
                }
            }
        }
        terminalOverlay()
    }
}

@Composable
private fun StreamOverlayModeChipsRow(
    fullScreenOverlay: FullScreenStreamOverlay,
    onSelectOverlay: (FullScreenStreamOverlay) -> Unit,
    onToggleRotate: () -> Unit,
    onExitFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .safeDrawingPadding()
            .padding(10.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            FullScreenStreamOverlay.TOUCH to "Touch",
            FullScreenStreamOverlay.TOUCHPAD to "Pad",
            FullScreenStreamOverlay.GAMEPAD to "Pad+"
        ).forEach { (overlay, label) ->
            val selected = fullScreenOverlay == overlay
            Surface(
                onClick = { onSelectOverlay(overlay) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
                },
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_fullscreen_mode_${overlay.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (overlay == FullScreenStreamOverlay.GAMEPAD) "Gamepad" else label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
        Surface(
            onClick = onToggleRotate,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("stream_fullscreen_rotate_btn")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = "Rotate screen",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Surface(
            onClick = onExitFullScreen,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("stream_fullscreen_exit_btn")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Exit fullscreen",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}


