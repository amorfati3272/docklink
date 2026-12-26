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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.components.ChipGroupSeparator
import com.example.ui.components.DockCompactChipButton
import com.example.ui.components.DockMotion
import com.example.ui.components.MachinedCard
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.VirtualGamepadControllerState
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun StreamInputModeStrip(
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
                StreamInputMode.TOUCHPAD -> Icons.Filled.Touchpad
                StreamInputMode.KEYBOARD -> Icons.Filled.Keyboard
                StreamInputMode.GAMEPAD -> Icons.Filled.SportsEsports
                StreamInputMode.MEDIA -> Icons.Filled.PlayCircle
            }
            val labelRes = when (mode) {
                StreamInputMode.TOUCH -> R.string.stream_input_touch
                StreamInputMode.TOUCHPAD -> R.string.stream_input_touchpad
                StreamInputMode.KEYBOARD -> R.string.stream_input_keyboard
                StreamInputMode.GAMEPAD -> R.string.stream_input_gamepad
                StreamInputMode.MEDIA -> R.string.control_pane_media
            }
            FilterChip(
                selected = activeInput == mode,
                onClick = { onSelectInput(mode) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(stringResource(labelRes), maxLines = 1) },
                modifier = Modifier.testTag("stream_input_${mode.name.lowercase()}")
            )
        }
        ChipGroupSeparator()
        DockCompactChipButton(
            onClick = onEnterFullScreen,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            borderColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("stream_fullscreen_btn")
        ) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(R.string.control_fullscreen_btn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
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
            Column(
                modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackpadSurface(
                    isBluetoothHid = false,
                    sensitivity = trackpadSensitivity,
                    dragLocked = virtualDragHeld,
                    hintTitle = stringResource(
                        if (virtualDragHeld) R.string.stream_touchpad_holding else R.string.stream_touchpad_title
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
                            .testTag("stream_touchpad_click_btn")
                    ) {
                        Text(
                            stringResource(R.string.stream_touchpad_click_btn),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
        StreamInputMode.KEYBOARD -> {
            Box(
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
                    isStreamMidPanel = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        StreamInputMode.MEDIA -> {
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
