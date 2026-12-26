package com.example.ui.screens

import androidx.compose.runtime.Stable
import com.example.core.hid.HidControllerProfile
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode

@Stable
data class ControlScreenCallbacks(
    val onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    val onStartInputPassthrough: () -> Unit,
    val onStopInputPassthrough: () -> Unit,
    val onSelectShareInputTarget: (com.example.ui.ShareInputTarget) -> Unit = {},
    val onToggleShareInputPad: (Int) -> Unit = {},
    val onStopShareInputSession: () -> Unit = {},
    val onEnableHid: () -> Unit,
    val onMakeDiscoverable: () -> Unit,
    val onRefreshHosts: () -> Unit,
    val onConnectHost: (String) -> Unit,
    val onDisconnectHost: () -> Unit,
    val onOpenConnectionHub: () -> Unit = {},
    val onReleaseAllHidInputs: () -> Unit,
    val onSetTrackpadSensitivity: (Float) -> Unit,
    val onSetAirMouseSensitivity: (Float) -> Unit = {},
    val onSetNaturalScroll: (Boolean) -> Unit = {},
    val onSetShowTrackpadButtons: (Boolean) -> Unit,
    val onSetAmoledFullScreen: (Boolean) -> Unit,
    val onSetPinchCalibration: (Float, Float) -> Unit,
    val onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    val onSetHidMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    val onHidMouseClick: (buttonBit: Int) -> Unit,
    val onHidZoomWheel: (Int) -> Unit = {},
    val onHidKeyTap: (usage: Byte, modifiers: Byte) -> Unit,
    val onHidText: (String) -> Unit,
    val onHidConsumerKey: (Int) -> Unit,
    val onHidGamepadReport: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit,
    val onHidGamepadReport16: ((buttonsMask: Int, hat: Int, lx16: Int, ly16: Int, rx16: Int, ry16: Int, lt16: Int, rt16: Int) -> Unit)? = null,
    val onHidWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    val onHidFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    val onHidMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    val onHidButtonBoxReport: (Set<Int>) -> Unit = {},
    val onHidAdvancedExtras: (Int, Int, Int) -> Unit = { _, _, _ -> },
    val onHidAdvancedGyroAxes: (Int, Int) -> Unit = { _, _ -> },
    val onUpdateDsuGamepadState: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onResetHidGamepad: () -> Unit,
    val onAdbTap: (Float, Float) -> Unit,
    val onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    val onAdbKey: (Int) -> Unit,
    val onAdbKeyWithMeta: (Int, Int) -> Unit = { key, _ -> onAdbKey(key) },
    val onAdbKeyAction: (Int, Boolean) -> Unit = { key, pressed -> if (pressed) onAdbKey(key) },
    val onAdbText: (String) -> Unit,
    val onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    val onSetGamepadVibrationIntensity: (Float) -> Unit = {},
    val onTestGamepadVibration: (Float) -> Unit = {},
    val onSetGamepadStyle: (GamepadStyle) -> Unit = {},
    val onSetGamepadGyro: (enabled: Boolean, sensitivity: Float) -> Unit = { _, _ -> },
    val onSetGamepadGyroTarget: (GamepadGyroTarget) -> Unit = {},
    val onSetGamepadAnalogTriggers: (Boolean) -> Unit = {},
    val onSetGamepadDigitalTriggerButtons: (Boolean) -> Unit = {},
    val onSetGamepadReportIntervalMs: (Int) -> Unit = {},
    val onSetGamepadFreeSticks: (Boolean) -> Unit = {},
    val onSetGamepadAbxyHoldLock: (Boolean) -> Unit = {},
    val onSetGamepadStickClickL3R3: (Boolean) -> Unit = {},
    val onSetGamepadDsuServerEnabled: (Boolean) -> Unit = {},
    val onSetGamepadHidProfile: (HidControllerProfile) -> Unit = {},
    val onSetGamepadButtonBoxCount: (Int) -> Unit = {},
    val onSetGamepadButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    val onSetGamepadShowReadouts: (Boolean) -> Unit = {},
    val onSetGamepadControlOffsets: (Map<String, GamepadControlOffset>) -> Unit = {},
    val onApplyGamepadGenrePreset: (GamepadGenrePreset) -> Unit = {},
    val onSetGamepadGeometryLayout: (GamepadGeometryLayout) -> Unit = {},
    val onSaveGamepadSpecialistSubModes: (Int, Boolean, Boolean) -> Unit = { _, _, _ -> },
    val onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit = { _, _, _ -> },
    val onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit = { _, _, _, _ -> },
    val onRenameGamepadMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    val onToggleGamepadMacroTurbo: (String) -> Unit = {},
    val onDeleteGamepadMacro: (String) -> Unit = {},
    val onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    val onDispatchGameStreamInput: (String) -> Unit = {},
    val onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit = { _, summary -> onDispatchGameStreamInput(summary) },
    val onOpenRemoteDesktopTab: () -> Unit = {},
    val onResetGamepadCustomization: () -> Unit = {},
    val onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit = { _, _ -> },
    val onAddMediaMacro: (String, MediaMacroActionType, String) -> Unit = { _, _, _ -> },
    val onUpdateMediaMacro: (MediaRemoteMacro) -> Unit = {},
    val onDeleteMediaMacro: (String) -> Unit = {},
    val onResetMediaMacros: () -> Unit = {},
    val onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    val onSetVolumeKeyClickMode: (VolumeKeyClickMode) -> Unit = {},
    val onSetTrackpadAccelCurve: (TrackpadAccelCurve) -> Unit = {},
    val onConsumedInitialPane: () -> Unit = {},
    val onConsumedInitialControlMode: () -> Unit = {},
    val onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit = {},
    val onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> },
    val onRunTerminalCommand: (String) -> Unit = {},
    val onOpenTermux: () -> Unit = {},
    val onConnectScrcpyControl: () -> Unit = {},
    val onScrcpyMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit = { _, _, _ -> },
    val onSetScrcpyMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit = { _, _ -> },
    val onScrcpyMouseClick: (buttonBit: Int) -> Unit = {},
    val onScrcpyExpandNotifs: () -> Unit = {},
    val onScrcpyRotate: () -> Unit = {},
    val onScrcpyBackOrWake: (Boolean) -> Unit = {},
    val onAutoReconnectHid: () -> Unit = {},
    val onOpenBluetoothSettings: () -> Unit = {}
)
