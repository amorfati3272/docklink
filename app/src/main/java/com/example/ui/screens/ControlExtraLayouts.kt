package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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

@Composable
private fun ExtraDeckTextKey(
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(14.dp),
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (emphasized) 1.5.dp else 1.dp,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                color = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExtraDeckIconKey(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(14.dp),
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (emphasized) 1.5.dp else 1.dp,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Keyboard Layout 4: Dedicated Arrows & Navigation deck.
 */
@Composable
internal fun KeyboardArrowsDeck(
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKey: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("kb_arrows_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(0.85f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Esc", "kb_arr_esc", { onSendKey(HidKeyMap.KEY_ESC, 0, 111) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Tab", "kb_arr_tab", { onSendKey(HidKeyMap.KEY_TAB, 0, 61) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Ins", "kb_arr_ins", { onSendKey(0x49, 0, 124) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Del", "kb_arr_del", { onSendKey(0x4C, 0, 112) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.85f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Home", "kb_arr_home", { onSendKey(0x4A, 0, 122) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("End", "kb_arr_end", { onSendKey(0x4D, 0, 123) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("PgUp", "kb_arr_pgup", { onSendKey(HidKeyMap.KEY_PAGE_UP, 0, 92) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("PgDn", "kb_arr_pgdn", { onSendKey(HidKeyMap.KEY_PAGE_DOWN, 0, 93) }, Modifier.weight(1f).fillMaxHeight())
        }
        Column(modifier = Modifier.fillMaxWidth().weight(2.2f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExtraDeckTextKey("Back", "kb_arr_back", { onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67) }, Modifier.weight(1f).fillMaxHeight())
                ExtraDeckIconKey(Icons.Filled.KeyboardArrowUp, "Up", "kb_arr_up", { onSendKey(HidKeyMap.KEY_UP, 0, 19) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
                ExtraDeckTextKey("Enter", "kb_arr_enter", { onSendKey(HidKeyMap.KEY_ENTER, 0, 66) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExtraDeckIconKey(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", "kb_arr_left", { onSendKey(HidKeyMap.KEY_LEFT, 0, 21) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
                ExtraDeckIconKey(Icons.Filled.KeyboardArrowDown, "Down", "kb_arr_down", { onSendKey(HidKeyMap.KEY_DOWN, 0, 20) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
                ExtraDeckIconKey(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", "kb_arr_right", { onSendKey(HidKeyMap.KEY_RIGHT, 0, 22) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.75f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Space", "kb_arr_space", { onSendKey(HidKeyMap.KEY_SPACE, 0, 62) }, Modifier.weight(2f).fillMaxHeight())
            ExtraDeckTextKey("Menu", "kb_arr_menu", { onSendKey(0x65, 0, 82) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Keyboard Layout 5: F1-F12 & quick OS shortcuts deck.
 */
@Composable
internal fun KeyboardFKeysDeck(
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKey: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("kb_fkeys_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val rows = listOf(1..4, 5..8, 9..12)
        rows.forEach { range ->
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                range.forEach { fn ->
                    val usage = (0x39 + fn).toByte()
                    val adb = 130 + fn
                    ExtraDeckTextKey("F$fn", "kb_fn_$fn", { onSendKey(usage, 0, adb) }, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Ctrl+C", "kb_fk_copy", { onSendKey(0x06, BluetoothHidController.MOD_CTRL, 278) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
            ExtraDeckTextKey("Ctrl+V", "kb_fk_paste", { onSendKey(0x19, BluetoothHidController.MOD_CTRL, 279) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
            ExtraDeckTextKey("Ctrl+Z", "kb_fk_undo", { onSendKey(0x1D, BluetoothHidController.MOD_CTRL, 54) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Ctrl+A", "kb_fk_all", { onSendKey(0x04, BluetoothHidController.MOD_CTRL, 29) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Ctrl+W", "kb_fk_close", { onSendKey(0x1A, BluetoothHidController.MOD_CTRL, 51) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Alt+Tab", "kb_fk_alttab", { onSendKey(HidKeyMap.KEY_TAB, BluetoothHidController.MOD_ALT, 187) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Keyboard Layout 6: Standalone numeric keypad in both portrait & landscape.
 */
@Composable
internal fun KeyboardStandaloneNumpadDeck(
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKey: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("kb_numpad_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Esc", "kb_num_esc", { onSendKey(HidKeyMap.KEY_ESC, 0, 111) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("/", "kb_num_div", { onSendKey(0x54, 0, 154) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("*", "kb_num_mul", { onSendKey(0x55, 0, 155) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("⌫", "kb_num_bksp", { onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("7", "kb_num_7", { onSendKey(0x5F, 0, 151) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("8", "kb_num_8", { onSendKey(0x60, 0, 152) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("9", "kb_num_9", { onSendKey(0x61, 0, 153) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("−", "kb_num_sub", { onSendKey(0x56, 0, 156) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("4", "kb_num_4", { onSendKey(0x5C, 0, 148) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("5", "kb_num_5", { onSendKey(0x5D, 0, 149) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("6", "kb_num_6", { onSendKey(0x5E, 0, 150) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("+", "kb_num_add", { onSendKey(0x57, 0, 157) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("1", "kb_num_1", { onSendKey(0x59, 0, 145) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("2", "kb_num_2", { onSendKey(0x5A, 0, 146) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("3", "kb_num_3", { onSendKey(0x5B, 0, 147) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Tab", "kb_num_tab", { onSendKey(HidKeyMap.KEY_TAB, 0, 61) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("0", "kb_num_0", { onSendKey(0x62, 0, 144) }, Modifier.weight(2f).fillMaxHeight())
            ExtraDeckTextKey(".", "kb_num_dot", { onSendKey(0x63, 0, 158) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Enter", "kb_num_enter", { onSendKey(HidKeyMap.KEY_ENTER, 0, 66) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
        }
    }
}

private fun sendMediaConsumerAction(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    hidUsage: Int,
    adbKey: Int,
    rdAction: String,
    onHidConsumerKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit
) {
    when (transport) {
        ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(hidUsage)
        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, rdAction)
        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbKey(adbKey)
    }
}

private fun sendMediaNavAction(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    hidUsage: Byte,
    adbKey: Int,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    hidMods: Byte = 0
) {
    when (transport) {
        ControlTransport.BLUETOOTH_HID -> onHidKeyTap(hidUsage, hidMods)
        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Key adb=$adbKey")
        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbKey(adbKey)
    }
}

/**
 * Media Layout 3: Minimal TV — oversized thumb-friendly D-pad, Back/Home, and volume rocker.
 */
@Composable
internal fun MediaMinimalTvDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidConsumerKey: (Int) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_minimal_tv_deck"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val gap = 8.dp
            val cell = minOf((maxWidth - gap * 2) / 3f, (maxHeight - gap * 2) / 3f).coerceIn(52.dp, 108.dp)
            Column(
                modifier = Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ExtraDeckIconKey(Icons.Filled.KeyboardArrowUp, "Up", "tv_up", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_UP, 19, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.size(cell * 1.15f, cell))
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    ExtraDeckIconKey(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", "tv_left", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_LEFT, 21, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.size(cell, cell * 1.1f))
                    ExtraDeckTextKey("OK", "tv_ok", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_ENTER, 66, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.size(cell), emphasized = true)
                    ExtraDeckIconKey(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", "tv_right", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_RIGHT, 22, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.size(cell, cell * 1.1f))
                }
                ExtraDeckIconKey(Icons.Filled.KeyboardArrowDown, "Down", "tv_down", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_DOWN, 20, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.size(cell * 1.15f, cell))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.ArrowBack, "Back", "tv_back", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_ESC, 4, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.Filled.Home, "Home", "tv_home", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_HOME, 3, "Media Home", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeDown, "Vol Down", "tv_vol_down", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_DOWN, 25, "Media VolDown", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeUp, "Vol Up", "tv_vol_up", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_UP, 24, "Media VolUp", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Media Layout 4: Soundbar — large volume buttons, mute, transport controls, and audio actions.
 */
@Composable
internal fun MediaSoundbarDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidConsumerKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_soundbar_deck"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1.4f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExtraDeckTextKey("VOL −", "sb_vol_down", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_DOWN, 25, "Media VolDown", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("VOL +", "sb_vol_up", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_UP, 24, "Media VolUp", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight(), emphasized = true)
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.95f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckIconKey(Icons.Filled.SkipPrevious, "Previous", "sb_prev", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_PREV_TRACK, 88, "Media PrevTrack", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.Filled.PlayArrow, "Play/Pause", "sb_play", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_PLAY_PAUSE, 85, "Media PlayPause", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1.3f).fillMaxHeight(), emphasized = true)
            ExtraDeckIconKey(Icons.Filled.SkipNext, "Next", "sb_next", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_NEXT_TRACK, 87, "Media NextTrack", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.8f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeOff, "Mute", "sb_mute", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_MUTE, 164, "Media Mute", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Stop", "sb_stop", { sendMediaConsumerAction(transport, activeRdMode, 0x00B7, 86, "Media Stop", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Power", "sb_power", { sendMediaConsumerAction(transport, activeRdMode, 0x0030, 26, "Media Power", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Media Layout 5: Streaming — seek ±10s/±30s, captions, info, and quick D-pad.
 */
@Composable
internal fun MediaStreamingDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidConsumerKey: (Int) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_streaming_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(0.8f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("−30s", "str_rw30", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_LEFT, 89, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey, hidMods = BluetoothHidController.MOD_SHIFT) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("−10s", "str_rw10", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_LEFT, 21, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("+10s", "str_ff10", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_RIGHT, 22, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("+30s", "str_ff30", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_RIGHT, 90, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey, hidMods = BluetoothHidController.MOD_SHIFT) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("CC", "str_cc", { sendMediaNavAction(transport, activeRdMode, 0x06, 175, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.Filled.PlayArrow, "Play/Pause", "str_play", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_PLAY_PAUSE, 85, "Media PlayPause", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1.4f).fillMaxHeight(), emphasized = true)
            ExtraDeckTextKey("Info", "str_info", { sendMediaNavAction(transport, activeRdMode, 0x0C, 165, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.ArrowBack, "Back", "str_back", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_ESC, 4, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("OK", "str_ok", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_ENTER, 66, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1.2f).fillMaxHeight(), emphasized = true)
            ExtraDeckIconKey(Icons.Filled.Home, "Home", "str_home", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_HOME, 3, "Media Home", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.8f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeDown, "Vol Down", "str_vol_down", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_DOWN, 25, "Media VolDown", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeOff, "Mute", "str_mute", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_MUTE, 164, "Media Mute", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckIconKey(Icons.AutoMirrored.Filled.VolumeUp, "Vol Up", "str_vol_up", { sendMediaConsumerAction(transport, activeRdMode, BluetoothHidController.CONSUMER_VOL_UP, 24, "Media VolUp", onHidConsumerKey, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Media Layout 6: Slide Deck — presentation remote with huge Prev / Next buttons.
 */
@Composable
internal fun MediaSlidesDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_slides_deck"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1.7f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExtraDeckTextKey("PREV", "slide_prev", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_PAGE_UP, 92, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("NEXT", "slide_next", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_PAGE_DOWN, 93, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1.35f).fillMaxHeight(), emphasized = true)
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.75f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("Start", "slide_start", { sendMediaNavAction(transport, activeRdMode, 0x3E, 135, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Black", "slide_black", { sendMediaNavAction(transport, activeRdMode, 0x05, 30, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Esc", "slide_esc", { sendMediaNavAction(transport, activeRdMode, HidKeyMap.KEY_ESC, 111, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth().weight(0.65f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraDeckTextKey("First", "slide_first", { sendMediaNavAction(transport, activeRdMode, 0x4A, 122, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
            ExtraDeckTextKey("Last", "slide_last", { sendMediaNavAction(transport, activeRdMode, 0x4D, 123, onHidKeyTap, onDispatchRemoteDesktopInput, onAdbKey) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Compact Presenter action strip attached under the Trackpad when MouseLayoutVariant.PRESENTER is active.
 */
@Composable
internal fun MousePresenterBar(
    onPrevSlide: () -> Unit,
    onNextSlide: () -> Unit,
    onBlackScreen: () -> Unit,
    onClickOk: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mouse_presenter_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExtraDeckTextKey("Prev", "mouse_pres_prev", onPrevSlide, Modifier.weight(1f).height(48.dp))
        ExtraDeckTextKey("Black", "mouse_pres_black", onBlackScreen, Modifier.weight(1f).height(48.dp))
        ExtraDeckTextKey("OK", "mouse_pres_ok", onClickOk, Modifier.weight(0.9f).height(48.dp))
        ExtraDeckTextKey("Next", "mouse_pres_next", onNextSlide, Modifier.weight(1.25f).height(48.dp), emphasized = true)
    }
}
