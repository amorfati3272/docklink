package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import com.example.ui.components.TrackpadSurface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.example.ui.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.InputSubset
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


@Composable
internal fun MediaDpadButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    width: Dp,
    height: Dp,
    shape: Shape,
    label: String? = null,
    primary: Boolean = false,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }

    if (repeatable) {
        RepeatableMediaSurface(
            onStep = onClick,
            shape = shape,
            containerColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            pressedColor = MaterialTheme.colorScheme.primaryContainer,
            borderColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            borderWidth = if (primary) 2.dp else 1.5.dp,
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    } else {
        Surface(
            onClick = onClick,
            shape = shape,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (primary) 2.dp else 1.5.dp,
                color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    }
}

@Composable
internal fun RepeatableMediaSurface(
    onStep: () -> Unit,
    shape: Shape,
    containerColor: Color,
    pressedColor: Color,
    borderColor: Color,
    borderWidth: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnStep by rememberUpdatedState(onStep)
    var isPressed by remember { mutableStateOf(false) }
    var repeatJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            repeatJob?.cancel()
            repeatJob = null
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        label = "repeatable_media_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed) pressedColor else containerColor,
        label = "repeatable_media_bg"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, if (isPressed) MaterialTheme.colorScheme.primary else borderColor),
        tonalElevation = tonalElevation,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnStep()
                    repeatJob?.cancel()
                    repeatJob = scope.launch {
                        delay(360L)
                        while (true) {
                            latestOnStep()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            delay(115L)
                        }
                    }
                    waitForUpOrCancellation()
                    repeatJob?.cancel()
                    repeatJob = null
                    isPressed = false
                }
            },
        content = content
    )
}

@Composable
internal fun FullScreenKeyboardStage(
    isBluetoothHid: Boolean,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    onSendText: (String) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    mechanicalMode: Boolean = false,
    onMechanicalModeChange: (Boolean) -> Unit = {},
    t9Mode: Boolean = false,
    onSelectKeyboardMode: ((com.example.ui.components.DockKeyboardMode) -> Unit)? = null,
    t9Language: com.example.ui.components.T9Language = com.example.ui.components.T9Language.EN,
    onT9LanguageChange: ((com.example.ui.components.T9Language) -> Unit)? = null,
    mechSwitchSound: com.example.ui.components.MechSwitchSound? = null,
    onMechSwitchSoundChange: ((com.example.ui.components.MechSwitchSound) -> Unit)? = null,
    mechKeycapTheme: com.example.ui.components.MechKeycapTheme? = null,
    onMechKeycapThemeChange: ((com.example.ui.components.MechKeycapTheme) -> Unit)? = null,
    onRequestLandscape: (() -> Unit)? = null,
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant = com.example.ui.components.KeyboardLayoutVariant.LIVE
) {
    val activeKbdMode = when {
        !mechanicalMode -> com.example.ui.components.DockKeyboardMode.LIVE
        t9Mode -> com.example.ui.components.DockKeyboardMode.T9
        else -> com.example.ui.components.DockKeyboardMode.MECHANICAL
    }
    val supportsLandscape = when (keyboardLayout) {
        com.example.ui.components.KeyboardLayoutVariant.ARROWS,
        com.example.ui.components.KeyboardLayoutVariant.FKEYS,
        com.example.ui.components.KeyboardLayoutVariant.NUMPAD -> false
        else -> !(mechanicalMode && t9Mode)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("control_fullscreen_container")
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = mechanicalMode,
                onClick = {
                    if (onSelectKeyboardMode != null) {
                        val entries = com.example.ui.components.DockKeyboardMode.entries
                        val next = entries[(entries.indexOf(activeKbdMode) + 1) % entries.size]
                        onSelectKeyboardMode(next)
                    } else {
                        onMechanicalModeChange(!mechanicalMode)
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(
                            when (activeKbdMode) {
                                com.example.ui.components.DockKeyboardMode.LIVE -> R.string.control_mode_live
                                com.example.ui.components.DockKeyboardMode.MECHANICAL -> R.string.control_mode_mechanical
                                com.example.ui.components.DockKeyboardMode.T9 -> R.string.control_mode_t9
                            }
                        ),
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 4.dp)
                    .heightIn(min = 48.dp)
                    .testTag("fs_kbd_mode_swap_chip")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (supportsLandscape) {
                    IconButton(
                        onClick = onToggleRotate,
                        modifier = Modifier.testTag("fullscreen_rotate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OrientationSwitch,
                            contentDescription = "Rotate full screen",
                            tint = if (landscapeLocked) MaterialTheme.colorScheme.primary
                            else if (amoledBlack) androidx.compose.ui.graphics.Color.White
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onToggleAmoled,
                    modifier = Modifier.testTag("fullscreen_amoled_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "Toggle AMOLED Black mode",
                        tint = if (amoledBlack) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag("fullscreen_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (keyboardLayout) {
                com.example.ui.components.KeyboardLayoutVariant.ARROWS -> {
                    KeyboardArrowsDeck(onSendKey = onSendKey)
                }
                com.example.ui.components.KeyboardLayoutVariant.FKEYS -> {
                    KeyboardFKeysDeck(onSendKey = onSendKey)
                }
                com.example.ui.components.KeyboardLayoutVariant.NUMPAD -> {
                    KeyboardStandaloneNumpadDeck(onSendKey = onSendKey)
                }
                else -> if (mechanicalMode) {
                    com.example.ui.components.MechanicalKeyboardDeck(
                        isBluetoothHid = isBluetoothHid,
                        onSendKey = onSendKey,
                        onSendText = onSendText,
                        onRequestLandscape = if (t9Mode) null else onRequestLandscape,
                        onSwitchToLive = { onMechanicalModeChange(false) },
                        initialT9Mode = t9Mode,
                        t9Language = t9Language,
                        onT9LanguageChange = onT9LanguageChange,
                        switchSound = mechSwitchSound,
                        onSwitchSoundChange = onMechSwitchSoundChange,
                        keycapTheme = mechKeycapTheme,
                        onKeycapThemeChange = onMechKeycapThemeChange,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    RemoteKeyboardDeck(
                        isBluetoothHid = isBluetoothHid,
                        showModifiers = showModifiers,
                        onToggleShowModifiers = onToggleShowModifiers,
                        stageMode = true,
                        onSendText = onSendText,
                        onSendKey = onSendKey,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
internal fun FullScreenMediaStage(
    transport: ControlTransport,
    activeRdMode: com.example.core.model.RemoteMode,
    settings: DockSettings,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (com.example.core.model.RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    onSendKeyWithStickyMods: (hidUsage: Byte, adbKeyCode: Int?) -> Unit,
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit = { _, _ -> },
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit = { _, _, _ -> },
    onHidMouseClick: (Int) -> Unit = {},
    onSetHidMouseButton: (Int, Boolean) -> Unit = { _, _ -> },
    multimediaMode: Boolean = false,
    pointerSpeed: Float = 1.0f,
    onPointerSpeedChange: (Float) -> Unit = {},
    scrollSpeed: Float = 1.0f,
    onScrollSpeedChange: (Float) -> Unit = {},
    tuneExpanded: Boolean = false,
    onToggleTuneExpanded: () -> Unit = {},
    mediaLayout: com.example.ui.components.MediaLayoutVariant = if (multimediaMode) {
        com.example.ui.components.MediaLayoutVariant.MULTIMEDIA
    } else {
        com.example.ui.components.MediaLayoutVariant.REMOTE
    }
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("control_fullscreen_container")
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val mediaHeaderLabel = if (multimediaMode && mediaLayout == com.example.ui.components.MediaLayoutVariant.REMOTE) {
                "FULLSCREEN MULTIMEDIA"
            } else {
                "FULLSCREEN ${stringResource(mediaLayout.labelRes).uppercase()}"
            }
            Text(
                text = mediaHeaderLabel,
                style = MonoTextStyle,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (multimediaMode || mediaLayout == com.example.ui.components.MediaLayoutVariant.MULTIMEDIA) {
                    IconButton(
                        onClick = onToggleTuneExpanded,
                        modifier = Modifier.testTag("fullscreen_media_tune_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Pointer and scroll tuning",
                            tint = if (tuneExpanded) MaterialTheme.colorScheme.primary
                            else if (amoledBlack) androidx.compose.ui.graphics.Color.White
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onToggleRotate,
                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OrientationSwitch,
                        contentDescription = "Rotate full screen",
                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary
                        else if (amoledBlack) androidx.compose.ui.graphics.Color.White
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onToggleAmoled,
                    modifier = Modifier.testTag("fullscreen_amoled_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "Toggle AMOLED Black mode",
                        tint = if (amoledBlack) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag("fullscreen_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            ControlMediaPane(
                transport = transport,
                activeRdMode = activeRdMode,
                settings = settings,
                onHidConsumerKey = onHidConsumerKey,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onAdbKey = onAdbKey,
                onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                onExecuteMediaMacro = onExecuteMediaMacro,
                onShowMediaMacrosDialog = onShowMediaMacrosDialog,
                onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
                onHidKeyTap = onHidKeyTap,
                onHidMouseMove = onHidMouseMove,
                onHidMouseClick = onHidMouseClick,
                onSetHidMouseButton = onSetHidMouseButton,
                multimediaMode = multimediaMode,
                pointerSpeed = pointerSpeed,
                onPointerSpeedChange = onPointerSpeedChange,
                scrollSpeed = scrollSpeed,
                onScrollSpeedChange = onScrollSpeedChange,
                tuneExpanded = tuneExpanded,
                onToggleTuneExpanded = onToggleTuneExpanded,
                mediaLayout = mediaLayout
            )
        }
    }
}

