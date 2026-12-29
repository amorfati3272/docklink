package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.core.wear.AirMouseSensorController
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.components.DockMotion
import com.example.ui.components.GamepadQuickSlot
import com.example.ui.components.KeyboardLayoutVariant
import com.example.ui.components.MachinedCard
import com.example.ui.components.MechanicalKeyboardDeck
import com.example.ui.components.MediaLayoutVariant
import com.example.ui.components.MouseLayoutVariant
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.StripChoice
import com.example.ui.components.TapCycleStripSurface
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.VirtualGamepadControllerState
import com.example.ui.components.loadMechKeycapTheme
import com.example.ui.components.loadMechSwitchSound
import com.example.ui.components.loadT9Language
import com.example.ui.components.saveMechKeycapTheme
import com.example.ui.components.saveMechSwitchSound
import com.example.ui.components.saveT9Language
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.ViewCarousel
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay

@Composable
internal fun StreamInputModeStrip(
    activeInput: StreamInputMode,
    onSelectInput: (StreamInputMode) -> Unit,
    onEnterFullScreen: () -> Unit,
    activeGamepadQuickSlot: GamepadQuickSlot = GamepadQuickSlot.XBOX,
    gamepadQuickSlots: List<GamepadQuickSlot> = GamepadQuickSlot.DEFAULT_SLOTS,
    onCycleGamepadSlot: () -> Unit = {},
    onApplyGamepadSlot: (GamepadQuickSlot) -> Unit = {},
    onOpenGamepadSlots: () -> Unit = {},
    mouseLayout: MouseLayoutVariant = MouseLayoutVariant.TRACKPAD,
    mouseQuickSlots: List<MouseLayoutVariant> = MouseLayoutVariant.DEFAULT_SLOTS,
    onCycleMouseSlot: () -> Unit = {},
    onSelectMouseLayout: (MouseLayoutVariant) -> Unit = {},
    onOpenMouseSlots: () -> Unit = {},
    keyboardLayout: KeyboardLayoutVariant = KeyboardLayoutVariant.LIVE,
    keyboardQuickSlots: List<KeyboardLayoutVariant> = KeyboardLayoutVariant.DEFAULT_SLOTS,
    onCycleKeyboardSlot: () -> Unit = {},
    onSelectKeyboardLayout: (KeyboardLayoutVariant) -> Unit = {},
    onOpenKeyboardSlots: () -> Unit = {},
    mediaLayout: MediaLayoutVariant = MediaLayoutVariant.REMOTE,
    mediaQuickSlots: List<MediaLayoutVariant> = MediaLayoutVariant.DEFAULT_SLOTS,
    onCycleMediaSlot: () -> Unit = {},
    onSelectMediaLayout: (MediaLayoutVariant) -> Unit = {},
    onOpenMediaSlots: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val popupOffsetPx = remember(density) { with(density) { (-60).dp.roundToPx() } }
    val slotsMoreLabel = stringResource(R.string.control_slots_more)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StreamInputMode.entries.forEach { mode ->
            val selected = activeInput == mode
            val icon = when (mode) {
                StreamInputMode.TOUCHPAD -> mouseLayout.iconVector()
                StreamInputMode.KEYBOARD -> keyboardLayout.iconVector()
                StreamInputMode.GAMEPAD -> activeGamepadQuickSlot.iconVector()
                StreamInputMode.MEDIA -> mediaLayout.iconVector()
            }
            val baseLabel = stringResource(
                when (mode) {
                    StreamInputMode.TOUCHPAD -> R.string.control_pane_mouse
                    StreamInputMode.KEYBOARD -> R.string.stream_input_keyboard
                    StreamInputMode.GAMEPAD -> R.string.stream_input_gamepad
                    StreamInputMode.MEDIA -> R.string.control_pane_media
                }
            )
            val subLabel = when (mode) {
                StreamInputMode.TOUCHPAD -> stringResource(mouseLayout.labelRes)
                StreamInputMode.KEYBOARD -> stringResource(keyboardLayout.labelRes)
                StreamInputMode.GAMEPAD -> activeGamepadQuickSlot.label
                StreamInputMode.MEDIA -> stringResource(mediaLayout.labelRes)
            }
            val modeLabel = if (selected) subLabel else baseLabel
            val contentDesc = subLabel
            val stripChoices = when (mode) {
                StreamInputMode.TOUCHPAD -> mouseQuickSlots.map { variant ->
                    StripChoice(
                        id = "stream_mouse_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && mouseLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) {
                        onSelectInput(StreamInputMode.TOUCHPAD)
                        onSelectMouseLayout(variant)
                    }
                } + StripChoice(
                    id = "stream_edit_mouse_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenMouseSlots() }
                StreamInputMode.KEYBOARD -> keyboardQuickSlots.map { variant ->
                    StripChoice(
                        id = "stream_kb_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && keyboardLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) {
                        onSelectInput(StreamInputMode.KEYBOARD)
                        onSelectKeyboardLayout(variant)
                    }
                } + StripChoice(
                    id = "stream_edit_kb_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenKeyboardSlots() }
                StreamInputMode.GAMEPAD -> gamepadQuickSlots.map { slot ->
                    StripChoice(
                        id = "stream_slot_${slot.id}",
                        label = slot.label,
                        selected = selected && activeGamepadQuickSlot == slot,
                        icon = slot.iconVector(),
                        iconOnly = true
                    ) {
                        onSelectInput(StreamInputMode.GAMEPAD)
                        onApplyGamepadSlot(slot)
                    }
                } + StripChoice(
                    id = "stream_edit_gamepad_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenGamepadSlots() }
                StreamInputMode.MEDIA -> mediaQuickSlots.map { variant ->
                    StripChoice(
                        id = "stream_media_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && mediaLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) {
                        onSelectInput(StreamInputMode.MEDIA)
                        onSelectMediaLayout(variant)
                    }
                } + StripChoice(
                    id = "stream_edit_media_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenMediaSlots() }
            }
            val slotCount = when (mode) {
                StreamInputMode.TOUCHPAD -> mouseQuickSlots.size
                StreamInputMode.KEYBOARD -> keyboardQuickSlots.size
                StreamInputMode.GAMEPAD -> gamepadQuickSlots.size
                StreamInputMode.MEDIA -> mediaQuickSlots.size
            }
            val activeSlotIndex = when (mode) {
                StreamInputMode.TOUCHPAD -> mouseQuickSlots.indexOf(mouseLayout)
                StreamInputMode.KEYBOARD -> keyboardQuickSlots.indexOf(keyboardLayout)
                StreamInputMode.GAMEPAD -> gamepadQuickSlots.indexOf(activeGamepadQuickSlot)
                StreamInputMode.MEDIA -> mediaQuickSlots.indexOf(mediaLayout)
            }

            TapCycleStripSurface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                stripChoices = stripChoices,
                popupAlignment = Alignment.BottomCenter,
                popupOffset = IntOffset(0, popupOffsetPx),
                fillSurfaceWidth = true,
                onClick = {
                    if (selected) {
                        when (mode) {
                            StreamInputMode.TOUCHPAD -> onCycleMouseSlot()
                            StreamInputMode.KEYBOARD -> onCycleKeyboardSlot()
                            StreamInputMode.GAMEPAD -> onCycleGamepadSlot()
                            StreamInputMode.MEDIA -> onCycleMediaSlot()
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        onSelectInput(mode)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("stream_input_${mode.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDesc.takeUnless { it.equals(modeLabel, ignoreCase = true) },
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (slotCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            repeat(slotCount.coerceIn(1, 5)) { dotIdx ->
                                val isActiveDot = selected && dotIdx == activeSlotIndex
                                Box(
                                    modifier = Modifier
                                        .size(if (isActiveDot) 4.5.dp else 3.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isActiveDot -> MaterialTheme.colorScheme.primary
                                                selected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                            }
                                        )
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(5.dp))
                    }
                }
            }
        }
        Surface(
            onClick = onEnterFullScreen,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .heightIn(min = 50.dp)
                .testTag("stream_fullscreen_btn")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = stringResource(R.string.control_fullscreen_btn),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun StreamActiveInputDeck(
    activeInput: StreamInputMode,
    trackpadSensitivity: Float,
    virtualDragHeld: Boolean,
    showKeyboardModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    gamepadState: VirtualGamepadControllerState,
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
    gamepadGyroTarget: GamepadGyroTarget = GamepadGyroTarget.RIGHT_STICK,
    gamepadAnalogTriggersEnabled: Boolean = false,
    gamepadFreeSticksEnabled: Boolean = false,
    gamepadAbxyHoldLockEnabled: Boolean = false,
    gamepadStickClickL3R3Enabled: Boolean = false,
    gamepadShowReadouts: Boolean = true,
    gamepadControlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    gamepadEditLayoutMode: Boolean = false,
    onSetGamepadEditLayoutMode: (Boolean) -> Unit = {},
    onUpdateGamepadControlOffsets: (Map<String, GamepadControlOffset>) -> Unit = {},
    gamepadHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    gamepadGeometryLayout: com.example.data.GamepadGeometryLayout = com.example.data.GamepadGeometryLayout.STANDARD,
    gamepadButtonBoxCount: Int = 32,
    gamepadButtonBoxTapLanes: Int = 0,
    gamepadWheelThreePedal: Boolean = true,
    gamepadFlightHotas: Boolean = true,
    gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onCycleGamepadStyle: () -> Unit = {},
    onSelectGamepadStyle: ((GamepadStyle) -> Unit)? = null,
    onToggleGamepadGyro: () -> Unit = {},
    gamepadMacros: List<GamepadComboMacro>,
    activeRouteLabel: String = "",
    isMoonlightMode: Boolean = false,
    isBluetoothHid: Boolean = isMoonlightMode,
    fillAvailableHeight: Boolean = false,
    onRelativeMove: (Float, Float) -> Unit,
    onRelativeTap: () -> Unit,
    onRelativeLongPressChanged: (Boolean) -> Unit,
    onSendKey: (Int) -> Unit,
    onSendHidKey: (Byte?, Byte, Int?) -> Unit = { _, _, adb -> if (adb != null) onSendKey(adb) },
    onSendMediaAction: (String, Int) -> Unit = { _, adb -> onSendKey(adb) },
    onSendMouseButton: (Int, Boolean) -> Unit = { _, _ -> },
    onSendWheel: (Int) -> Unit = {},
    onSendText: (String) -> Unit,
    onCloseKeyboard: () -> Unit,
    onOpenGamepadCustomize: () -> Unit,
    onEnterFullScreen: () -> Unit,
    padHeightDp: Int,
    mouseLayout: MouseLayoutVariant = MouseLayoutVariant.TRACKPAD,
    keyboardLayout: KeyboardLayoutVariant = KeyboardLayoutVariant.LIVE,
    mediaLayout: MediaLayoutVariant = MediaLayoutVariant.REMOTE,
    onSelectKeyboardLayout: (KeyboardLayoutVariant) -> Unit = {}
) {
    when (activeInput) {
        StreamInputMode.TOUCHPAD -> {
            when (mouseLayout) {
                MouseLayoutVariant.DIRECT_TOUCH -> {
                    MachinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stream_direct_touch_card")
                    ) {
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
                MouseLayoutVariant.AIR_MOUSE -> {
                    StreamAirMouseStage(
                        sensitivity = trackpadSensitivity,
                        dragLocked = virtualDragHeld,
                        isMoonlightMode = isMoonlightMode,
                        fillAvailableHeight = fillAvailableHeight,
                        padHeightDp = padHeightDp,
                        onRelativeMove = onRelativeMove,
                        onRelativeTap = onRelativeTap,
                        onSendMouseButton = onSendMouseButton,
                        onSendWheel = onSendWheel,
                        onSendKey = onSendKey
                    )
                }
                MouseLayoutVariant.DRAWING_TABLET -> {
                    DrawingTabletDeck(
                        transport = if (isBluetoothHid) ControlTransport.BLUETOOTH_HID else ControlTransport.SCRCPY,
                        activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                        sensitivity = (trackpadSensitivity * 0.75f).coerceAtLeast(0.35f),
                        effectiveMouseMove = { dx, dy, wheel ->
                            if (wheel != 0) onSendWheel(wheel) else onRelativeMove(dx.toFloat(), dy.toFloat())
                        },
                        effectiveMouseClick = { btn ->
                            if (btn == BluetoothHidController.MOUSE_LEFT) onRelativeTap()
                            else {
                                onSendMouseButton(btn, true)
                                onSendMouseButton(btn, false)
                            }
                        },
                        effectiveSetMouseButton = onSendMouseButton,
                        onAdbTap = { _, _ -> onRelativeTap() },
                        onAdbSwipe = { x1, y1, x2, y2 -> onRelativeMove((x2 - x1) * 500f, (y2 - y1) * 500f) },
                        onSendKey = { u, adb, m -> onSendHidKey(u, m, adb) },
                        modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                    )
                }
                MouseLayoutVariant.CAD_3D -> {
                    CadViewportNavDeck(
                        sensitivity = trackpadSensitivity,
                        effectiveMouseMove = { dx, dy, wheel ->
                            if (wheel != 0) onSendWheel(wheel) else onRelativeMove(dx.toFloat(), dy.toFloat())
                        },
                        effectiveSetMouseButton = onSendMouseButton,
                        onSendKey = { u, adb, m -> onSendHidKey(u, m, adb) },
                        modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                    )
                }
                else -> {
                    val effectiveSensitivity = when (mouseLayout) {
                        MouseLayoutVariant.PRECISION -> (trackpadSensitivity * 0.5f).coerceAtLeast(0.25f)
                        else -> trackpadSensitivity
                    }
                    Column(
                        modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TrackpadSurface(
                            isBluetoothHid = false,
                            sensitivity = effectiveSensitivity,
                            dragLocked = virtualDragHeld,
                            hintTitle = stringResource(
                                when {
                                    virtualDragHeld -> R.string.stream_touchpad_holding
                                    mouseLayout == MouseLayoutVariant.PRECISION -> R.string.mouse_layout_precision
                                    mouseLayout == MouseLayoutVariant.PRESENTER -> R.string.mouse_layout_presenter
                                    mouseLayout == MouseLayoutVariant.LEFT_HAND -> R.string.mouse_layout_left_hand
                                    mouseLayout == MouseLayoutVariant.CLICKPAD -> R.string.mouse_layout_clickpad
                                    else -> R.string.stream_touchpad_title
                                }
                            ),
                            hintSubtitle = stringResource(R.string.stream_touchpad_subtitle),
                            testTagName = "stream_inline_touchpad",
                            modifier = if (fillAvailableHeight) {
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .height(padHeightDp.dp)
                            },
                            onRelativeMove = onRelativeMove,
                            onRelativeTap = onRelativeTap,
                            onRelativeLongPressChanged = onRelativeLongPressChanged
                        )
                        if (mouseLayout != MouseLayoutVariant.CLICKPAD) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (mouseLayout == MouseLayoutVariant.PRESENTER) {
                                    OutlinedButton(
                                        onClick = { onSendKey(92) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_presenter_prev_btn")
                                    ) {
                                        Text("Prev", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onSendKey(93) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_presenter_next_btn")
                                    ) {
                                        Text("Next", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                                if (mouseLayout == MouseLayoutVariant.LEFT_HAND) {
                                    OutlinedButton(
                                        onClick = {
                                            onSendMouseButton(0x02, true)
                                            onSendMouseButton(0x02, false)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_touchpad_rclick_btn")
                                    ) {
                                        Text("R-Click", maxLines = 1)
                                    }
                                }
                                Button(
                                    onClick = onRelativeTap,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_touchpad_click_btn")
                                ) {
                                    Text(
                                        stringResource(R.string.stream_touchpad_click_btn),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                if (mouseLayout != MouseLayoutVariant.LEFT_HAND) {
                                    OutlinedButton(
                                        onClick = {
                                            onSendMouseButton(0x02, true)
                                            onSendMouseButton(0x02, false)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_touchpad_rclick_btn")
                                    ) {
                                        Text("R-Click", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSendMouseButton(0x04, true)
                                        onSendMouseButton(0x04, false)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_touchpad_mclick_btn")
                                ) {
                                    Text("Mid", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onSendWheel(-1) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_touchpad_scroll_up_btn")
                                ) {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll up", modifier = Modifier.size(18.dp))
                                }
                                OutlinedButton(
                                    onClick = { onSendWheel(1) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_touchpad_scroll_down_btn")
                                ) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll down", modifier = Modifier.size(18.dp))
                                }
                                AnimatedVisibility(
                                    visible = !isMoonlightMode,
                                    enter = DockMotion.chipEnter,
                                    exit = DockMotion.chipExit
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendKey(4) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("stream_touchpad_back_btn")
                                    ) {
                                        Text(stringResource(R.string.stream_touchpad_back_btn), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        StreamInputMode.KEYBOARD -> {
            val streamKbCtx = LocalContext.current
            var mechSwitchSound by remember(streamKbCtx) { mutableStateOf(loadMechSwitchSound(streamKbCtx)) }
            var mechKeycapTheme by remember(streamKbCtx) { mutableStateOf(loadMechKeycapTheme(streamKbCtx)) }
            var t9Lang by remember(streamKbCtx) { mutableStateOf(loadT9Language(streamKbCtx)) }
            Box(
                modifier = if (fillAvailableHeight) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(padHeightDp.dp)
                }
            ) {
                when (keyboardLayout) {
                    KeyboardLayoutVariant.MECHANICAL,
                    KeyboardLayoutVariant.T9 -> MechanicalKeyboardDeck(
                        isBluetoothHid = isBluetoothHid,
                        onSendKey = onSendHidKey,
                        onSendText = onSendText,
                        onRequestLandscape = onEnterFullScreen,
                        onSwitchToLive = { onSelectKeyboardLayout(KeyboardLayoutVariant.LIVE) },
                        initialT9Mode = keyboardLayout == KeyboardLayoutVariant.T9,
                        t9Language = t9Lang,
                        onT9LanguageChange = {
                            t9Lang = it
                            saveT9Language(streamKbCtx, it)
                        },
                        switchSound = mechSwitchSound,
                        onSwitchSoundChange = {
                            mechSwitchSound = it
                            saveMechSwitchSound(streamKbCtx, it)
                        },
                        keycapTheme = mechKeycapTheme,
                        onKeycapThemeChange = {
                            mechKeycapTheme = it
                            saveMechKeycapTheme(streamKbCtx, it)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    KeyboardLayoutVariant.STREAM_DECK -> StreamDeckMacroGrid(
                        macros = emptyList(),
                        isBluetoothHid = isBluetoothHid,
                        onSendKey = onSendHidKey,
                        onExecuteMacro = { macro, _ -> onSendText(macro.payload) },
                        onOpenMacrosDialog = {},
                        modifier = Modifier.fillMaxSize()
                    )
                    KeyboardLayoutVariant.ARROWS -> KeyboardArrowsDeck(
                        onSendKey = onSendHidKey,
                        modifier = Modifier.fillMaxSize()
                    )
                    KeyboardLayoutVariant.FKEYS -> KeyboardFKeysDeck(
                        onSendKey = onSendHidKey,
                        modifier = Modifier.fillMaxSize()
                    )
                    KeyboardLayoutVariant.NUMPAD -> KeyboardStandaloneNumpadDeck(
                        onSendKey = onSendHidKey,
                        modifier = Modifier.fillMaxSize()
                    )
                    KeyboardLayoutVariant.LIVE -> Box(
                        modifier = if (fillAvailableHeight) {
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    ) {
                        RemoteKeyboardDeck(
                            isBluetoothHid = false,
                            showModifiers = showKeyboardModifiers,
                            onToggleShowModifiers = onToggleShowModifiers,
                            onSendText = onSendText,
                            onSendKey = onSendHidKey,
                            autoFocus = true,
                            onClose = onCloseKeyboard
                        )
                    }
                }
            }
        }
        StreamInputMode.GAMEPAD -> {
            Box(
                modifier = if (fillAvailableHeight) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height((padHeightDp + 160).dp)
                }
            ) {
                VirtualControllerPanel(
                    gamepadState = gamepadState,
                    isBluetoothHid = isBluetoothHid,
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
                    controlOffsets = gamepadControlOffsets,
                    editLayoutMode = gamepadEditLayoutMode,
                    onEditLayoutModeChange = onSetGamepadEditLayoutMode,
                    onControlOffsetsChange = onUpdateGamepadControlOffsets,
                    hidProfile = gamepadHidProfile,
                    geometryLayout = gamepadGeometryLayout,
                    dualTouchpads = gamepadGeometryLayout.dualTouchpads,
                    buttonBoxCount = gamepadButtonBoxCount,
                    tapDeckLanes = gamepadButtonBoxTapLanes,
                    wheelThreePedal = gamepadWheelThreePedal,
                    flightHotas = gamepadFlightHotas,
                    buttonBoxLabels = gamepadButtonBoxLabels,
                    onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                    onCycleStyle = onCycleGamepadStyle,
                    onSelectStyle = onSelectGamepadStyle,
                    onToggleGyro = onToggleGamepadGyro,
                    onTouchpadMove = { dx, dy -> onRelativeMove(dx.toFloat(), dy.toFloat()) },
                    onTouchpadClick = onRelativeTap,
                    macros = gamepadMacros,
                    onOpenCustomize = onOpenGamepadCustomize,
                    onEnterFullScreenLandscape = onEnterFullScreen,
                    showToolbar = false,
                    isStreamMidPanel = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        StreamInputMode.MEDIA -> {
            when (mediaLayout) {
                MediaLayoutVariant.MULTIMEDIA -> MultimediaRemoteDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidConsumerKey = {},
                    onHidKeyTap = { u, m -> onSendHidKey(u, m, null) },
                    onHidMouseMove = { dx, dy, wheel ->
                        if (wheel != 0) onSendWheel(wheel) else onRelativeMove(dx.toFloat(), dy.toFloat())
                    },
                    onHidMouseClick = { btn ->
                        if (btn == BluetoothHidController.MOUSE_LEFT) onRelativeTap()
                        else {
                            onSendMouseButton(btn, true)
                            onSendMouseButton(btn, false)
                        }
                    },
                    onHidMouseButton = onSendMouseButton,
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    onSendKeyWithStickyMods = { u, adb -> onSendHidKey(u, 0, adb) },
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.MINIMAL_TV -> MediaMinimalTvDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidConsumerKey = {},
                    onHidKeyTap = { u, m -> onSendHidKey(u, m, null) },
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.SOUNDBAR -> MediaSoundbarDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidConsumerKey = {},
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.STREAMING -> MediaStreamingDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidConsumerKey = {},
                    onHidKeyTap = { u, m -> onSendHidKey(u, m, null) },
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.SLIDES -> MediaSlidesDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidKeyTap = { u, m -> onSendHidKey(u, m, null) },
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.JOG_WHEEL -> MediaJogWheelDeck(
                    transport = ControlTransport.SCRCPY,
                    activeRdMode = com.example.core.model.RemoteMode.VIRTUAL_DISPLAY,
                    onHidConsumerKey = {},
                    onHidKeyTap = { u, m -> onSendHidKey(u, m, null) },
                    onHidMouseMove = { dx, dy, _ -> onRelativeMove(dx.toFloat(), dy.toFloat()) },
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onAdbKey = onSendKey,
                    modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(padHeightDp.dp)
                )
                MediaLayoutVariant.REMOTE -> {
            val stageAccent = MaterialTheme.colorScheme.primary
            val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
            val dotGridColor = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = (if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .testTag("stream_media_deck"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Transport Bar: Prev | Play / Pause | Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onSendMediaAction("PrevTrack", 88) },
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_prev")
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.media_prev), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.media_prev),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onSendMediaAction("PlayPause", 85) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_play_pause")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.media_play_pause), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.media_play_pause_short),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onSendMediaAction("NextTrack", 87) },
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_next")
                    ) {
                        Text(
                            text = stringResource(R.string.media_next),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.media_next), modifier = Modifier.size(18.dp))
                    }
                }

                // 2. Center D-pad Stage (dedicated header slot for route label prevents overlap & clipping)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, stageAccent.copy(alpha = 0.5f)),
                    color = stageEdgeColor,
                    modifier = if (fillAvailableHeight) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 188.dp)
                            .clip(RoundedCornerShape(20.dp))
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .clip(RoundedCornerShape(20.dp))
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
                    ) {
                        if (activeRouteLabel.isNotBlank()) {
                            Text(
                                text = activeRouteLabel,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 32.dp.toPx()
                                val dotColor = dotGridColor.copy(alpha = 0.65f)
                                var x = step
                                while (x < size.width) {
                                    var y = step
                                    while (y < size.height) {
                                        drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
                                        y += step
                                    }
                                    x += step
                                }
                            }
                            val verticalGap = if (maxHeight < 168.dp) 4.dp else 7.dp
                            val rawCell = ((minOf(maxWidth, maxHeight) - verticalGap * 2) / 3f)
                            val cellHeight = rawCell.coerceIn(48.dp, 64.dp)
                            val petalLong = (cellHeight * 1.15f).coerceIn(50.dp, 72.dp)
                            val okSize = cellHeight.coerceIn(48.dp, 64.dp)

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(verticalGap)
                            ) {
                                StreamMediaDpadKey(
                                    icon = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Up",
                                    tag = "stream_media_dpad_up",
                                    widthDp = petalLong.value,
                                    heightDp = cellHeight.value,
                                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                                    onClick = { onSendKey(19) }
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(verticalGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StreamMediaDpadKey(
                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Left",
                                        tag = "stream_media_dpad_left",
                                        widthDp = cellHeight.value,
                                        heightDp = okSize.value,
                                        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                                        onClick = { onSendKey(21) }
                                    )
                                    StreamMediaDpadKey(
                                        icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                                        contentDescription = "OK",
                                        label = "OK",
                                        tag = "stream_media_dpad_ok",
                                        widthDp = okSize.value,
                                        heightDp = okSize.value,
                                        shape = RoundedCornerShape(20.dp),
                                        primary = true,
                                        onClick = { onSendKey(66) }
                                    )
                                    StreamMediaDpadKey(
                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Right",
                                        tag = "stream_media_dpad_right",
                                        widthDp = cellHeight.value,
                                        heightDp = okSize.value,
                                        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                                        onClick = { onSendKey(22) }
                                    )
                                }
                                StreamMediaDpadKey(
                                    icon = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Down",
                                    tag = "stream_media_dpad_down",
                                    widthDp = petalLong.value,
                                    heightDp = cellHeight.value,
                                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
                                    onClick = { onSendKey(20) }
                                )
                            }
                        }
                    }
                }

                // 3. Volume Bar: Vol- | Mute | Vol+
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onSendMediaAction("VolDown", 25) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_vol_down")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = stringResource(R.string.media_vol_down), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.media_vol_down),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = { onSendMediaAction("Mute", 164) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_mute")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = stringResource(R.string.media_mute), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.media_mute),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onSendMediaAction("VolUp", 24) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_vol_up")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.media_vol_up), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.media_vol_up),
                            maxLines = 1,
                            softWrap = false,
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

@Composable
private fun StreamAirMouseStage(
    sensitivity: Float,
    dragLocked: Boolean,
    isMoonlightMode: Boolean,
    fillAvailableHeight: Boolean,
    padHeightDp: Int,
    onRelativeMove: (Float, Float) -> Unit,
    onRelativeTap: () -> Unit,
    onSendMouseButton: (Int, Boolean) -> Unit,
    onSendWheel: (Int) -> Unit,
    onSendKey: (Int) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val latestMove by rememberUpdatedState(onRelativeMove)
    val latestTap by rememberUpdatedState(onRelativeTap)
    val latestWheel by rememberUpdatedState(onSendWheel)
    var recenteredNonce by remember { mutableIntStateOf(0) }
    var showRecenteredBadge by remember { mutableStateOf(false) }

    LaunchedEffect(recenteredNonce) {
        if (recenteredNonce > 0) {
            showRecenteredBadge = true
            delay(1200L)
            showRecenteredBadge = false
        }
    }

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy -> latestMove(dx.toFloat(), dy.toFloat()) },
            onDoublePinchClick = { latestTap() },
            onLeftButtonHoldChanged = {},
            onTelemetrySample = {}
        )
    }

    LaunchedEffect(sensitivity) {
        sensorController.airMouseEnabled = true
        sensorController.pinchClickEnabled = false
        sensorController.pointerSensitivity = (sensitivity * 10f).coerceIn(6f, 36f)
    }

    DisposableEffect(sensorController) {
        sensorController.start()
        onDispose { sensorController.stop() }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val holdColor = MaterialTheme.colorScheme.tertiary
    val padCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val padEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(
                width = 1.5.dp,
                color = if (dragLocked) holdColor else accentColor.copy(alpha = 0.55f)
            ),
            color = padEdgeColor,
            modifier = (if (fillAvailableHeight) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(padHeightDp.dp)
            })
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(Unit) {
                    var lastTapMs = 0L
                    var lastTapPos = Offset.Zero
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        var prevPos = downPos
                        val downTime = android.os.SystemClock.uptimeMillis()
                        var maxTravel = 0f
                        var scrollAccum = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            val dy = change.position.y - prevPos.y
                            prevPos = change.position
                            maxTravel = maxOf(maxTravel, (change.position - downPos).getDistance())
                            if (maxTravel > 18f) {
                                change.consume()
                                scrollAccum += dy
                                val steps = (scrollAccum / 28f).toInt()
                                if (steps != 0) {
                                    scrollAccum -= steps * 28f
                                    latestWheel(steps.coerceIn(-6, 6))
                                }
                            }
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                val now = android.os.SystemClock.uptimeMillis()
                                if (maxTravel <= 18f && (now - downTime) <= 320L) {
                                    val isDoubleTap = lastTapMs > 0L &&
                                        (now - lastTapMs) <= 380L &&
                                        (downPos - lastTapPos).getDistance() <= 140f
                                    if (isDoubleTap) {
                                        lastTapMs = 0L
                                        lastTapPos = Offset.Zero
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sensorController.recenter()
                                        recenteredNonce += 1
                                    } else {
                                        lastTapMs = now
                                        lastTapPos = downPos
                                    }
                                }
                                break
                            }
                        }
                    }
                }
                .testTag("stream_air_mouse_surface")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(colors = listOf(padCenterColor, padEdgeColor)))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    val dotColor = dotGridColor.copy(alpha = 0.72f)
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
                androidx.compose.animation.AnimatedVisibility(
                    visible = dragLocked || showRecenteredBadge,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (dragLocked) holdColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, if (dragLocked) holdColor else MaterialTheme.colorScheme.secondary)
                    ) {
                        Text(
                            text = stringResource(
                                if (dragLocked) R.string.control_dragging_badge else R.string.control_recentered_badge
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (dragLocked) holdColor else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mouse,
                        contentDescription = null,
                        tint = if (dragLocked) holdColor else accentColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = stringResource(R.string.airmouse_title_default),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.airmouse_tap_recenter_hint),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onRelativeTap,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_airmouse_click_btn")
            ) {
                Text(
                    text = stringResource(R.string.stream_touchpad_click_btn),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            OutlinedButton(
                onClick = {
                    sensorController.recenter()
                    recenteredNonce += 1
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_airmouse_recenter_btn")
            ) {
                Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.control_recenter), maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    onSendMouseButton(0x02, true)
                    onSendMouseButton(0x02, false)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_airmouse_rclick_btn")
            ) {
                Text("R-Click", maxLines = 1)
            }
            if (!isMoonlightMode) {
                OutlinedButton(
                    onClick = { onSendKey(4) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("stream_airmouse_back_btn")
                ) {
                    Text(stringResource(R.string.stream_touchpad_back_btn), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StreamMediaDpadKey(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    widthDp: Float,
    heightDp: Float,
    shape: RoundedCornerShape,
    label: String? = null,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = if (primary) 1.5.dp else 1.dp,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(widthDp.dp)
            .height(heightDp.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(24.dp))
            }
        }
    }
}
