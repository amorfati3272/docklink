package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.data.DockSettings
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Tune

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ControlMediaPane(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    settings: DockSettings,
    onHidConsumerKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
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
    val haptics = LocalHapticFeedback.current
    // 3-tier Mouse-matched stage: Top Prev / Play-Pause / Next bar + Center D-pad & Volume stage + Bottom nav/slide pills
    val stageAccent = MaterialTheme.colorScheme.primary
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (mediaLayout) {
            com.example.ui.components.MediaLayoutVariant.MINIMAL_TV -> {
                MediaMinimalTvDeck(
                    transport = transport,
                    activeRdMode = activeRdMode,
                    onHidConsumerKey = onHidConsumerKey,
                    onHidKeyTap = onHidKeyTap,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                return@Column
            }
            com.example.ui.components.MediaLayoutVariant.SOUNDBAR -> {
                MediaSoundbarDeck(
                    transport = transport,
                    activeRdMode = activeRdMode,
                    onHidConsumerKey = onHidConsumerKey,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                return@Column
            }
            com.example.ui.components.MediaLayoutVariant.STREAMING -> {
                MediaStreamingDeck(
                    transport = transport,
                    activeRdMode = activeRdMode,
                    onHidConsumerKey = onHidConsumerKey,
                    onHidKeyTap = onHidKeyTap,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                return@Column
            }
            com.example.ui.components.MediaLayoutVariant.SLIDES -> {
                MediaSlidesDeck(
                    transport = transport,
                    activeRdMode = activeRdMode,
                    onHidKeyTap = onHidKeyTap,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                return@Column
            }
            com.example.ui.components.MediaLayoutVariant.JOG_WHEEL -> {
                MediaJogWheelDeck(
                    transport = transport,
                    activeRdMode = activeRdMode,
                    onHidConsumerKey = onHidConsumerKey,
                    onHidKeyTap = onHidKeyTap,
                    onHidMouseMove = onHidMouseMove,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                return@Column
            }
            else -> Unit
        }
        if (mediaLayout == com.example.ui.components.MediaLayoutVariant.MULTIMEDIA || multimediaMode) {
            androidx.compose.animation.AnimatedVisibility(visible = tuneExpanded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("multimedia_tune_panel")
                ) {
                    val speedSteps = listOf(0.75f, 1.0f, 1.5f, 2.0f)
                    val formatSpeed: (Float) -> String = { speed ->
                        if (kotlin.math.abs(speed * 10f - kotlin.math.round(speed * 10f)) < 0.01f) {
                            "${"%.1f".format(speed)}x"
                        } else {
                            "${"%.2f".format(speed)}x"
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.tune_media_pointer),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                speedSteps.forEach { speed ->
                                    val selected = kotlin.math.abs(pointerSpeed - speed) < 0.05f
                                    androidx.compose.material3.FilterChip(
                                        selected = selected,
                                        onClick = { onPointerSpeedChange(speed) },
                                        label = { Text(formatSpeed(speed), maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.tune_media_scroll),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                speedSteps.forEach { speed ->
                                    val selected = kotlin.math.abs(scrollSpeed - speed) < 0.05f
                                    androidx.compose.material3.FilterChip(
                                        selected = selected,
                                        onClick = { onScrollSpeedChange(speed) },
                                        label = { Text(formatSpeed(speed), maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            MultimediaRemoteDeck(
                transport = transport,
                activeRdMode = activeRdMode,
                onHidConsumerKey = onHidConsumerKey,
                onHidKeyTap = onHidKeyTap,
                onHidMouseMove = onHidMouseMove,
                onHidMouseClick = onHidMouseClick,
                onHidMouseButton = onSetHidMouseButton,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onAdbKey = onAdbKey,
                onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                pointerSpeed = pointerSpeed,
                scrollSpeed = scrollSpeed,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            return@Column
        }
        // 1. Pinned Top Transport Bar: Previous | Play / Pause | Next
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_PREV_TRACK)
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media PrevTrack")
                        else -> onAdbKey(88)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("media_prev")
            ) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.media_prev),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = {
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_PLAY_PAUSE)
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media PlayPause")
                        else -> onAdbKey(85)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .heightIn(min = 48.dp)
                    .testTag("media_play_pause")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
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
                onClick = {
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_NEXT_TRACK)
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media NextTrack")
                        else -> onAdbKey(87)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("media_next")
            ) {
                Text(
                    text = stringResource(R.string.media_next),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }

        // 2. Center Remote Focal Stage (matches Mouse rounded 22dp radial dot-grid canvas)
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, stageAccent.copy(alpha = 0.55f)),
            color = stageEdgeColor,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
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

                val dpadScale = when {
                    maxHeight < 320.dp -> 0.78f
                    maxHeight < 390.dp -> 0.90f
                    else -> 1.0f
                }
                val petalLong = (88.dp * dpadScale).coerceAtLeast(66.dp)
                val petalShort = (68.dp * dpadScale).coerceAtLeast(54.dp)
                val okSize = (78.dp * dpadScale).coerceAtLeast(60.dp)
                val dpadGap = (10.dp * dpadScale).coerceAtLeast(6.dp)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Ergonomic, friendly soft-rounded D-pad cluster
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(dpadGap)
                        ) {
                            MediaDpadButton(
                                icon = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Up",
                                tag = "dpad_up",
                                width = petalLong,
                                height = petalShort,
                                shape = RoundedCornerShape(
                                    topStart = 32.dp,
                                    topEnd = 32.dp,
                                    bottomStart = 18.dp,
                                    bottomEnd = 18.dp
                                ),
                                repeatable = true
                            ) {
                                onSendKeyWithStickyMods(HidKeyMap.KEY_UP, 19)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(dpadGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MediaDpadButton(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Left",
                                    tag = "dpad_left",
                                    width = petalShort,
                                    height = petalLong,
                                    shape = RoundedCornerShape(
                                        topStart = 32.dp,
                                        bottomStart = 32.dp,
                                        topEnd = 18.dp,
                                        bottomEnd = 18.dp
                                    ),
                                    repeatable = true
                                ) {
                                    onSendKeyWithStickyMods(HidKeyMap.KEY_LEFT, 21)
                                }
                                MediaDpadButton(
                                    icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                                    label = "OK",
                                    contentDescription = "Select / Enter",
                                    tag = "dpad_ok",
                                    width = okSize,
                                    height = okSize,
                                    shape = RoundedCornerShape(28.dp),
                                    primary = true
                                ) {
                                    onSendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66)
                                }
                                MediaDpadButton(
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Right",
                                    tag = "dpad_right",
                                    width = petalShort,
                                    height = petalLong,
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        bottomStart = 18.dp,
                                        topEnd = 32.dp,
                                        bottomEnd = 32.dp
                                    ),
                                    repeatable = true
                                ) {
                                    onSendKeyWithStickyMods(HidKeyMap.KEY_RIGHT, 22)
                                }
                            }
                            MediaDpadButton(
                                icon = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Down",
                                tag = "dpad_down",
                                width = petalLong,
                                height = petalShort,
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = 32.dp,
                                    bottomEnd = 32.dp
                                ),
                                repeatable = true
                            ) {
                                onSendKeyWithStickyMods(HidKeyMap.KEY_DOWN, 20)
                            }
                        }
                    }

                    // Custom Media Macros Row (placed directly on top of Volume keys) + Tune button
                    // In BT HID & RS modes only Media Key macros are shown; ADB mode shows TV app launchers & URLs too.
                    val visibleMediaMacros = remember(settings.mediaMacros, transport) {
                        if (transport != ControlTransport.SCRCPY) {
                            settings.mediaMacros.filter { it.actionType == MediaMacroActionType.MEDIA_KEY }
                        } else {
                            settings.mediaMacros
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (visibleMediaMacros.isEmpty()) {
                                    Surface(
                                        onClick = onShowMediaMacrosDialog,
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("media_macros_add_empty")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.media_macros_add_chip),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                } else {
                                    visibleMediaMacros.forEach { macro ->
                                        val accentBg = when (macro.actionType) {
                                            MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                            MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                        }
                                        val accentFg = when (macro.actionType) {
                                            MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.onPrimaryContainer
                                            MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.onSurface
                                            MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.onTertiaryContainer
                                        }
                                        val accentBorder = when (macro.actionType) {
                                            MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.outlineVariant
                                            MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                        }
                                        Surface(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (transport == ControlTransport.REMOTE_DESKTOP) {
                                                    onDispatchRemoteDesktopInput(activeRdMode, "Macro ${macro.label} (${macro.payload})")
                                                } else {
                                                    onExecuteMediaMacro(macro, transport == ControlTransport.BLUETOOTH_HID)
                                                }
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            color = accentBg,
                                            border = BorderStroke(1.dp, accentBorder),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("media_macro_btn_${macro.id}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = macro.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accentFg,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Surface(
                                onClick = onShowMediaQuickKeyboard,
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("media_quick_type_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Keyboard,
                                        contentDescription = stringResource(R.string.media_quick_type_cd),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = onShowMediaMacrosDialog,
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("media_macros_tune_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = stringResource(R.string.media_macros_tune_cd),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Volume Rocker Bar on the main screen of the remote (hold Vol-/Vol+ to repeat, hold Mute for TV Input)
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RepeatableMediaSurface(
                                    onStep = {
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_DOWN)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media VolDown")
                                            else -> onAdbKey(25)
                                        }
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    pressedColor = MaterialTheme.colorScheme.primaryContainer,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("media_vol_down")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeDown,
                                            contentDescription = stringResource(R.string.media_vol_down),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.media_vol_down),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .combinedClickable(
                                            onClick = {
                                                when (transport) {
                                                    ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_MUTE)
                                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Mute")
                                                    else -> onAdbKey(164)
                                                }
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                if (transport == ControlTransport.REMOTE_DESKTOP) {
                                                    onDispatchRemoteDesktopInput(activeRdMode, "Media Input")
                                                } else {
                                                    onExecuteMediaMacro(
                                                        MediaRemoteMacro("quick_input", "Input", MediaMacroActionType.MEDIA_KEY, "TV_INPUT"),
                                                        transport == ControlTransport.BLUETOOTH_HID
                                                    )
                                                }
                                            }
                                        )
                                        .testTag("media_mute")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeOff,
                                            contentDescription = stringResource(R.string.media_mute),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.media_mute),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                RepeatableMediaSurface(
                                    onStep = {
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_UP)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media VolUp")
                                            else -> onAdbKey(24)
                                        }
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    pressedColor = MaterialTheme.colorScheme.primaryContainer,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("media_vol_up")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = stringResource(R.string.media_vol_up),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.media_vol_up),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        val hintText = when {
                            transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT ->
                                stringResource(R.string.media_hold_power_hint)
                            else ->
                                "${stringResource(R.string.media_hold_input_hint)}  •  ${stringResource(R.string.media_hold_power_hint)}"
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. Pinned Bottom Action Row (matches Mouse 52.dp pill row; hold Home for Power)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_BACK)
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Back")
                        else -> onAdbKey(4)
                    }
                },
                shape = RoundedCornerShape(26.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.media_back), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .combinedClickable(
                        onClick = {
                            when (transport) {
                                ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_HOME)
                                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Home")
                                else -> onAdbKey(3)
                            }
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (transport == ControlTransport.REMOTE_DESKTOP) {
                                onDispatchRemoteDesktopInput(activeRdMode, "Media Power")
                            } else {
                                onExecuteMediaMacro(
                                    MediaRemoteMacro("quick_power", "Power", MediaMacroActionType.MEDIA_KEY, "POWER"),
                                    transport == ControlTransport.BLUETOOTH_HID
                                )
                            }
                        }
                    )
                    .testTag("media_home_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Home,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.media_home),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = { onSendKeyWithStickyMods(HidKeyMap.KEY_PAGE_UP, 92) },
                shape = RoundedCornerShape(26.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
            ) {
                Text(stringResource(R.string.media_prev_slide), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { onSendKeyWithStickyMods(HidKeyMap.KEY_PAGE_DOWN, 93) },
                shape = RoundedCornerShape(26.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
            ) {
                Text(stringResource(R.string.media_next_slide), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
