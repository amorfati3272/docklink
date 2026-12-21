package com.example.ui.screens

import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.icons.filled.Key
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
import com.example.data.GamepadControlOffset
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.DockUiState
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TrackpadSurface
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.components.resolveCustomModeIcon
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt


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
        Surface(
            onClick = onEnterFullScreen,
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .testTag("stream_fullscreen_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(R.string.control_fullscreen_btn),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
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
    gamepadControlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    gamepadEditLayoutMode: Boolean = false,
    onSetGamepadEditLayoutMode: (Boolean) -> Unit = {},
    onUpdateGamepadControlOffsets: (Map<String, GamepadControlOffset>) -> Unit = {},
    gamepadHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    gamepadButtonBoxCount: Int = 32,
    gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onCycleGamepadStyle: () -> Unit = {},
    onToggleGamepadGyro: () -> Unit = {},
    gamepadMacros: List<GamepadComboMacro>,
    activeRouteLabel: String = "",
    isMoonlightMode: Boolean = false,
    fillAvailableHeight: Boolean = false,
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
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
                    AnimatedVisibility(
                        visible = !isMoonlightMode,
                        enter = DockMotion.chipEnter,
                        exit = DockMotion.chipExit
                    ) {
                        Row {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onSendKey(4) },
                                modifier = Modifier
                                    .width(128.dp)
                                    .heightIn(min = 50.dp)
                                    .testTag("stream_touchpad_back_btn")
                            ) {
                                Text(stringResource(R.string.stream_touchpad_back_btn))
                            }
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
                    onSendKey = { _, _, adbKey ->
                        if (adbKey != null) onSendKey(adbKey)
                    },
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
                    analogTriggersEnabled = false,
                    freeSticksEnabled = gamepadFreeSticksEnabled,
                    abxyHoldLockEnabled = gamepadAbxyHoldLockEnabled,
                    stickClickL3R3Enabled = gamepadStickClickL3R3Enabled,
                    showReadouts = gamepadShowReadouts,
                    controlOffsets = gamepadControlOffsets,
                    editLayoutMode = gamepadEditLayoutMode,
                    onEditLayoutModeChange = onSetGamepadEditLayoutMode,
                    onControlOffsetsChange = onUpdateGamepadControlOffsets,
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
                        onClick = { onSendKey(88) },
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_prev")
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.media_prev), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.media_prev),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onSendKey(85) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_play_pause")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.media_play_pause), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.media_play_pause),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onSendKey(87) },
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("stream_media_next")
                    ) {
                        Text(
                            text = stringResource(R.string.media_next),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.media_next), modifier = Modifier.size(20.dp))
                    }
                }

                // 2. Center D-pad Stage (matches Control tab Media focal stage)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, stageAccent.copy(alpha = 0.5f)),
                    color = stageEdgeColor,
                    modifier = if (fillAvailableHeight) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .clip(RoundedCornerShape(20.dp))
                    }
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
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
                        if (activeRouteLabel.isNotBlank()) {
                            Text(
                                text = activeRouteLabel,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        val dpadScale = when {
                            maxHeight < 185.dp -> 0.72f
                            maxHeight < 225.dp -> 0.84f
                            else -> 0.96f
                        }
                        val petalLong = (72.dp * dpadScale).coerceAtLeast(52.dp)
                        val petalShort = (56.dp * dpadScale).coerceAtLeast(48.dp)
                        val okSize = (64.dp * dpadScale).coerceAtLeast(48.dp)
                        val gap = (8.dp * dpadScale).coerceAtLeast(5.dp)

                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            StreamMediaDpadKey(
                                icon = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Up",
                                tag = "stream_media_dpad_up",
                                widthDp = petalLong.value,
                                heightDp = petalShort.value,
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                                onClick = { onSendKey(19) }
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StreamMediaDpadKey(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Left",
                                    tag = "stream_media_dpad_left",
                                    widthDp = petalShort.value,
                                    heightDp = petalLong.value,
                                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 14.dp, bottomEnd = 14.dp),
                                    onClick = { onSendKey(21) }
                                )
                                StreamMediaDpadKey(
                                    icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                                    contentDescription = "OK",
                                    label = "OK",
                                    tag = "stream_media_dpad_ok",
                                    widthDp = okSize.value,
                                    heightDp = okSize.value,
                                    shape = RoundedCornerShape(22.dp),
                                    primary = true,
                                    onClick = { onSendKey(66) }
                                )
                                StreamMediaDpadKey(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Right",
                                    tag = "stream_media_dpad_right",
                                    widthDp = petalShort.value,
                                    heightDp = petalLong.value,
                                    shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                                    onClick = { onSendKey(22) }
                                )
                            }
                            StreamMediaDpadKey(
                                icon = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Down",
                                tag = "stream_media_dpad_down",
                                widthDp = petalLong.value,
                                heightDp = petalShort.value,
                                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                                onClick = { onSendKey(20) }
                            )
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
                        onClick = { onSendKey(25) },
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
                        onClick = { onSendKey(164) },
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
                        onClick = { onSendKey(24) },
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    topBarHidden: Boolean = false,
    onToggleTopBarHidden: (() -> Unit)? = null,
    fillViewportHeight: Boolean = true,
    sunshineHost: String = "",
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    moonlightModuleReady: Boolean = false,
    moonlightAppInstalled: Boolean = false,
    moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    onProbeMoonlightHost: (String) -> Unit = {},
    onPairMoonlightHost: (String) -> Unit = {},
    onSelectMoonlightApp: (MoonlightAppEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var quickOverlayOpen by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var decoderSurface by remember { mutableStateOf<Surface?>(null) }

    val isCameraMode = uiState.streamConfig.mode == RemoteMode.REMOTE_CAM
    val isMoonlightMode = uiState.streamConfig.mode == RemoteMode.MOONLIGHT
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
                            if (telemetry.isStreaming && isVideoMode) {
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
                            } else if (!telemetry.isStreaming && isMoonlightMode) {
                                TelemetryPill(
                                    label = moonlightVPlusConfig.selectedAppTitle.ifBlank { "Desktop" },
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            } else if (!telemetry.isStreaming && !uiState.streamConfig.mode.isPcRemote && isVideoMode) {
                                val resTag = if (uiState.streamConfig.isCustomResolution) {
                                    "${uiState.streamConfig.width}×${uiState.streamConfig.height}"
                                } else {
                                    uiState.streamConfig.resolutionTier.labelFor(resolutionLabelStyle)
                                }
                                TelemetryPill(
                                    label = "$resTag · ${StreamConfig.formatFpsLabel(uiState.streamConfig.maxFps)} · ${StreamConfig.formatBitrateLabel(uiState.streamConfig.bitrateMbps)}",
                                    dotColor = MaterialTheme.colorScheme.outline
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (telemetry.isStreaming && uiState.streamConfig.mode != RemoteMode.MIC_AUDIO) {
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
                                if (!isMoonlightMode) {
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
                            if (onToggleTopBarHidden != null) {
                                IconButton(
                                    onClick = onToggleTopBarHidden,
                                    modifier = Modifier.testTag("hud_hide_topbar_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ExpandLess,
                                        contentDescription = "Hide top bar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                    .aspectRatio(if (topBarHidden) 16f / 9.2f else 16f / 10f)
                else -> Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
            }
            Box(
                modifier = viewportBoxModifier
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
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
                        modifier = (if (fillViewportHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = 240.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (telemetry.isStreaming) 0.92f else 0.96f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(6.dp))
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
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            AudioLevelMeter(db = telemetry.audioLevelDb)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${"%.1f".format(telemetry.audioLevelDb)} dBFS • ${uiState.streamConfig.audioCodec.label}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else if (uiState.streamConfig.mode == RemoteMode.MOONLIGHT) {
                            val activeSavedHost = moonlightVPlusConfig.activeSavedHost()
                            val resolvedLan = sunshineHost.ifBlank { activeSavedHost?.lanHost.orEmpty() }
                            val resolvedTailnet = moonlightVPlusConfig.tailnetHost.ifBlank {
                                activeSavedHost?.tailnetHost.orEmpty()
                            }
                            val activeHost = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                                lanHost = resolvedLan,
                                tailnetHost = resolvedTailnet
                            )
                            val routeLabel = when (moonlightVPlusConfig.hostRoute) {
                                MoonlightHostRoute.TAILNET -> "Tailnet"
                                MoonlightHostRoute.LAN -> "LAN"
                                MoonlightHostRoute.AUTO_DUAL -> "Auto"
                            }
                            val info = moonlightSessionState.hostInfo
                            val probeMatchesHost = info != null && (
                                info.host.equals(resolvedLan.trim(), ignoreCase = true) ||
                                    info.host.equals(resolvedTailnet.trim(), ignoreCase = true)
                                )
                            val isHostPaired = (info?.isPaired == true && probeMatchesHost) ||
                                (activeSavedHost?.isPaired == true && !(probeMatchesHost && info?.isPaired == false))
                            val hostTitle = info?.hostName?.takeIf { probeMatchesHost && it.isNotBlank() }
                                ?: activeSavedHost?.displayLabel()?.takeIf { it.isNotBlank() }
                                ?: activeHost.ifBlank { "MOONLIGHT" }
                            val preferExternalApp = moonlightAppInstalled &&
                                moonlightRoutingPreference != ClientRoutingPreference.EMBEDDED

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
                                        moonlightSessionState.activePairPin != null ->
                                            "PIN ${moonlightSessionState.activePairPin}"
                                        preferExternalApp -> "APP"
                                        isHostPaired -> "PAIRED"
                                        probeMatchesHost && info?.isPaired == false -> "UNPAIRED"
                                        else -> "STANDBY"
                                    },
                                    dotColor = when {
                                        moonlightSessionState.activePairPin != null -> MaterialTheme.colorScheme.tertiary
                                        isHostPaired || preferExternalApp -> MaterialTheme.colorScheme.secondary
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

                            if (moonlightSessionState.activePairPin != null) {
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
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("preview_sunshine_app_${app.id}")
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = moonlightSessionState.error ?: telemetry.statusDetail.ifBlank {
                                        "Ready to stream from Sunshine / Apollo"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (moonlightSessionState.error != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                            val activeRdpHost = when (moonlightVPlusConfig.hostRoute) {
                                com.example.core.moonlight.MoonlightHostRoute.TAILNET ->
                                    moonlightVPlusConfig.tailnetHost.ifBlank { sunshineHost }
                                com.example.core.moonlight.MoonlightHostRoute.LAN ->
                                    sunshineHost.ifBlank { moonlightVPlusConfig.tailnetHost }
                                com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL ->
                                    moonlightVPlusConfig.tailnetHost.ifBlank { sunshineHost }
                            }.trim()
                            Text(
                                text = "WINDOWS RD",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail.ifBlank { "Embedded FreeRDP or Windows App" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeRdpHost.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                TelemetryPill(
                                    label = "${moonlightVPlusConfig.hostRoute.label}: $activeRdpHost",
                                    dotColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else if (uiState.streamConfig.mode == RemoteMode.VNC) {
                            Text(
                                text = "VNC (RFB)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail.ifBlank { "Embedded RFB or external VNC app" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            TelemetryPill(
                                label = telemetry.transportLabel.ifBlank { "VNC" },
                                dotColor = if (telemetry.isStreaming) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        } else if (uiState.streamConfig.mode == RemoteMode.CHROME_REMOTE) {
                            Text(
                                text = "CHROME RD",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = telemetry.statusDetail.ifBlank { "Launch Chrome Remote Desktop app or browser" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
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

                        Spacer(Modifier.height(10.dp))

                        if (uiState.streamConfig.mode == RemoteMode.MOONLIGHT && !telemetry.isStreaming) {
                            val activeSavedHost = moonlightVPlusConfig.activeSavedHost()
                            val resolvedLan = sunshineHost.ifBlank { activeSavedHost?.lanHost.orEmpty() }
                            val resolvedTailnet = moonlightVPlusConfig.tailnetHost.ifBlank {
                                activeSavedHost?.tailnetHost.orEmpty()
                            }
                            val activeHost = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                                lanHost = resolvedLan,
                                tailnetHost = resolvedTailnet
                            )
                            val info = moonlightSessionState.hostInfo
                            val probeMatchesHost = info != null && (
                                info.host.equals(resolvedLan.trim(), ignoreCase = true) ||
                                    info.host.equals(resolvedTailnet.trim(), ignoreCase = true)
                                )
                            val isHostPaired = (info?.isPaired == true && probeMatchesHost) ||
                                (activeSavedHost?.isPaired == true && !(probeMatchesHost && info?.isPaired == false))
                            val showEmbedded = moonlightModuleReady ||
                                moonlightRoutingPreference == ClientRoutingPreference.EMBEDDED
                            val appLabel = moonlightVPlusConfig.selectedAppTitle.ifBlank { "Stream" }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (showEmbedded && activeHost.isNotBlank() && !isHostPaired) {
                                    OutlinedButton(
                                        onClick = { onPairMoonlightHost(activeHost) },
                                        enabled = !moonlightSessionState.isPairing,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_moonlight_pair_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Key,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = moonlightSessionState.activePairPin?.let { "PIN $it" }
                                                ?: stringResource(R.string.moonlight_pair_pin),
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
                                            text = "Ping",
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
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (moonlightSessionState.apps.isNotEmpty()) {
                                            "Launch $appLabel"
                                        } else {
                                            stringResource(R.string.action_start_stream)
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
                visible = !isFullScreen && !isMoonlightMode && telemetry.isStreaming && isVideoMode && quickOverlayOpen,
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
                style = MonoTextStyle,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
            trailingContent?.invoke()
        }
    }
}

