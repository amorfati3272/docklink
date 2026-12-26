package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.model.RemoteMode
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

private val SPEED_STEPS = listOf(0.75f, 1.0f, 1.5f, 2.0f)

/**
 * Second Media mode ("Multimedia"): landscape-first presentation & HTPC desk combining
 * a 3x4 media/nav grid, centered D-pad + OK + Back/Start/Menu, built-in trackpad with
 * L/M/R mouse buttons, and a vertical scroll strip.
 */
@Composable
internal fun MultimediaRemoteDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidConsumerKey: (Int) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onHidMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit = { _, _ -> },
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    onSendKeyWithStickyMods: (hidUsage: Byte, adbKeyCode: Int?) -> Unit,
    pointerSpeed: Float = 1.0f,
    scrollSpeed: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var screenBlanked by remember { mutableStateOf(false) }
    var lastTouchPoint by remember { mutableStateOf<Offset?>(null) }
    var moveAccumX by remember { mutableFloatStateOf(0f) }
    var moveAccumY by remember { mutableFloatStateOf(0f) }

    fun sendConsumer(hidUsage: Int, adbKey: Int, rdAction: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(hidUsage)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, rdAction)
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbKey(adbKey)
        }
    }

    fun sendNavKey(hidUsage: Byte, adbKey: Int) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidKeyTap(hidUsage, 0)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Key usage=${hidUsage.toInt() and 0xFF}")
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbKey(adbKey)
        }
    }

    fun sendMouseDelta(dx: Float, dy: Float) {
        moveAccumX += dx * pointerSpeed
        moveAccumY += dy * pointerSpeed
        val ix = moveAccumX.roundToInt()
        val iy = moveAccumY.roundToInt()
        if (ix != 0 || iy != 0) {
            moveAccumX -= ix
            moveAccumY -= iy
            when (transport) {
                ControlTransport.BLUETOOTH_HID,
                ControlTransport.SCRCPY,
                ControlTransport.SHARE_INPUT,
                ControlTransport.ALL -> onHidMouseMove(ix.coerceIn(-127, 127), iy.coerceIn(-127, 127), 0)
                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse move dx=$ix dy=$iy")
            }
        }
    }

    fun sendMouseButton(buttonBit: Int, rdLabel: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (transport) {
            ControlTransport.BLUETOOTH_HID,
            ControlTransport.SCRCPY,
            ControlTransport.SHARE_INPUT,
            ControlTransport.ALL -> onHidMouseClick(buttonBit)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse click=$rdLabel")
        }
    }

    fun sendScroll(direction: Int) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val delta = (direction * scrollSpeed * 2f).roundToInt().coerceIn(-12, 12)
        when (transport) {
            ControlTransport.BLUETOOTH_HID,
            ControlTransport.SCRCPY,
            ControlTransport.SHARE_INPUT,
            ControlTransport.ALL -> onHidMouseMove(0, 0, delta)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse wheel=$delta")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("multimedia_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val leftGrid: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MmIconKey(Icons.AutoMirrored.Filled.VolumeOff, "Mute", { sendConsumer(BluetoothHidController.CONSUMER_MUTE, 164, "Media Mute") }, Modifier.weight(1f).fillMaxHeight(), "mm_mute")
                    MmVolumeKey(Icons.AutoMirrored.Filled.VolumeDown, "−", "Volume Down", { sendConsumer(BluetoothHidController.CONSUMER_VOL_DOWN, 25, "Media VolDown") }, Modifier.weight(1f).fillMaxHeight(), "mm_vol_down")
                    MmVolumeKey(Icons.AutoMirrored.Filled.VolumeUp, "+", "Volume Up", { sendConsumer(BluetoothHidController.CONSUMER_VOL_UP, 24, "Media VolUp") }, Modifier.weight(1f).fillMaxHeight(), "mm_vol_up")
                }
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MmIconKey(Icons.Filled.SkipPrevious, "Previous", { sendConsumer(BluetoothHidController.CONSUMER_PREV_TRACK, 88, "Media PrevTrack") }, Modifier.weight(1f).fillMaxHeight(), "mm_prev")
                    MmIconKey(Icons.Filled.PlayArrow, "Play Pause", { sendConsumer(BluetoothHidController.CONSUMER_PLAY_PAUSE, 85, "Media PlayPause") }, Modifier.weight(1f).fillMaxHeight(), "mm_play", emphasized = true)
                    MmIconKey(Icons.Filled.SkipNext, "Next", { sendConsumer(BluetoothHidController.CONSUMER_NEXT_TRACK, 87, "Media NextTrack") }, Modifier.weight(1f).fillMaxHeight(), "mm_next")
                }
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MmTextKey("Esc", { sendNavKey(HidKeyMap.KEY_ESC, 111) }, Modifier.weight(1f).fillMaxHeight(), "mm_esc")
                    MmTextKey("Home", { sendNavKey(0x4A.toByte(), 122) }, Modifier.weight(1f).fillMaxHeight(), "mm_home")
                    MmTextKey("End", { sendNavKey(0x4D.toByte(), 123) }, Modifier.weight(1f).fillMaxHeight(), "mm_end")
                }
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MmTextKey("PgUp", { sendNavKey(HidKeyMap.KEY_PAGE_UP, 92) }, Modifier.weight(1f).fillMaxHeight(), "mm_pgup")
                    MmTextKey("PgDn", { sendNavKey(HidKeyMap.KEY_PAGE_DOWN, 93) }, Modifier.weight(1f).fillMaxHeight(), "mm_pgdn")
                    MmTextKey(
                        label = "Black",
                        onClick = {
                            screenBlanked = !screenBlanked
                            sendConsumer(0x0030, 223, "Key adb=223")
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        tag = "mm_black",
                        active = screenBlanked
                    )
                }
            }
        }

        val dpadGrid: @Composable (Modifier) -> Unit = { mod ->
            BoxWithConstraints(
                modifier = mod,
                contentAlignment = Alignment.Center
            ) {
                val gap = 6.dp
                val cellWidth = (maxWidth - gap * 2) / 3f
                val cellHeight = (maxHeight - gap * 2) / 3f
                val cellSize = minOf(cellWidth, cellHeight).coerceAtLeast(48.dp)
                Column(
                    verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MmIconKey(Icons.Filled.KeyboardArrowUp, "Up", { sendNavKey(HidKeyMap.KEY_UP, 19) }, Modifier.size(cellSize), "mm_up")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MmIconKey(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", { sendNavKey(HidKeyMap.KEY_LEFT, 21) }, Modifier.size(cellSize), "mm_left")
                        MmTextKey("OK", { sendNavKey(HidKeyMap.KEY_ENTER, 66) }, Modifier.size(cellSize), "mm_ok", emphasized = true)
                        MmIconKey(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", { sendNavKey(HidKeyMap.KEY_RIGHT, 22) }, Modifier.size(cellSize), "mm_right")
                    }
                    MmIconKey(Icons.Filled.KeyboardArrowDown, "Down", { sendNavKey(HidKeyMap.KEY_DOWN, 20) }, Modifier.size(cellSize), "mm_down")
                }
            }
        }

        val navActionBar: @Composable (Modifier) -> Unit = { mod ->
            Row(
                modifier = mod.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MmTextKey("Back", { sendSendKeyCompat(onSendKeyWithStickyMods, HidKeyMap.KEY_ESC, 4) }, Modifier.weight(1f).height(48.dp), "mm_back")
                MmTextKey("Start", { sendNavKey(HidKeyMap.KEY_ENTER, 66) }, Modifier.weight(1f).height(48.dp), "mm_start")
                MmTextKey("Menu", { sendConsumer(BluetoothHidController.CONSUMER_HOME, 82, "Media Menu") }, Modifier.weight(1f).height(48.dp), "mm_menu")
            }
        }

        val centerPad: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                dpadGrid(Modifier.fillMaxWidth().weight(1f))
                navActionBar(Modifier)
            }
        }

        val rightTrackpadAndScroll: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(pointerSpeed) {
                                detectTapGestures(
                                    onTap = {
                                        lastTouchPoint = it
                                        sendMouseButton(BluetoothHidController.MOUSE_LEFT, "left")
                                    }
                                )
                            }
                            .pointerInput(pointerSpeed) {
                                detectDragGestures(
                                    onDragEnd = { lastTouchPoint = null },
                                    onDragCancel = { lastTouchPoint = null },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        lastTouchPoint = change.position
                                        sendMouseDelta(dragAmount.x, dragAmount.y)
                                    }
                                )
                            }
                            .testTag("mm_trackpad")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = if (lastTouchPoint != null) "Tracking" else "Touchpad",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.width(50.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MmIconKey(Icons.Filled.KeyboardArrowUp, "Scroll Up", { sendScroll(1) }, Modifier.fillMaxWidth().weight(1f), "mm_scroll_up")
                        MmIconKey(Icons.Filled.KeyboardArrowDown, "Scroll Down", { sendScroll(-1) }, Modifier.fillMaxWidth().weight(1f), "mm_scroll_down")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldableLeftClickButton(
                        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                        dragLocked = false,
                        isExternallyPressed = false,
                        isExternallyHeld = false,
                        cornerRadiusDp = 12,
                        minHeightDp = 48,
                        testTagName = "mm_mouse_left",
                        compactLabel = "L",
                        onHeldChanged = {},
                        onUnlockDrag = {},
                        onHidClick = { sendMouseButton(BluetoothHidController.MOUSE_LEFT, "left") },
                        onSetHidButton = onHidMouseButton,
                        onAdbTap = { _, _ -> sendMouseButton(BluetoothHidController.MOUSE_LEFT, "left") },
                        modifier = Modifier.weight(1f)
                    )
                    CompactMiddleClickButton(
                        enabled = true,
                        minHeightDp = 48,
                        cornerRadiusDp = 12,
                        testTagName = "mm_mouse_middle",
                        onClick = { sendMouseButton(BluetoothHidController.MOUSE_MIDDLE, "middle") }
                    )
                    HoldableRightClickButton(
                        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                        cornerRadiusDp = 12,
                        minHeightDp = 48,
                        testTagName = "mm_mouse_right",
                        compactLabel = "R",
                        onHidClick = { sendMouseButton(BluetoothHidController.MOUSE_RIGHT, "right") },
                        onSetHidButton = onHidMouseButton,
                        onFallbackTap = { sendMouseButton(BluetoothHidController.MOUSE_RIGHT, "right") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    leftGrid(Modifier.weight(0.95f).fillMaxHeight())
                    centerPad(Modifier.weight(0.85f).fillMaxHeight())
                    rightTrackpadAndScroll(Modifier.weight(1.25f).fillMaxHeight())
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rightTrackpadAndScroll(Modifier.fillMaxWidth().weight(1.0f))
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1.05f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        leftGrid(Modifier.weight(1.02f).fillMaxHeight())
                        dpadGrid(Modifier.weight(0.98f).fillMaxHeight())
                    }
                    navActionBar(Modifier)
                }
            }
        }
    }
}

private fun sendSendKeyCompat(sender: (Byte, Int?) -> Unit, hidUsage: Byte, adbKey: Int?) {
    sender(hidUsage, adbKey)
}

@Composable
private fun MmVolumeKey(
    icon: ImageVector,
    badge: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp).testTag(tag)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MmIconKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String,
    emphasized: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun MmTextKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String,
    emphasized: Boolean = false,
    active: Boolean = false
) {
    val bg = when {
        active -> MaterialTheme.colorScheme.tertiaryContainer
        emphasized -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        active -> MaterialTheme.colorScheme.onTertiaryContainer
        emphasized -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val stroke = when {
        active -> MaterialTheme.colorScheme.tertiary
        emphasized -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, stroke),
        modifier = modifier.heightIn(min = 48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = label,
                style = if (label.length >= 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (emphasized || active) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
