package com.example.ui.wear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.WifiTetheringOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.wear.WatchQuickShortcut
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber

private data class ShortcutVisualState(
    val title: String,
    val icon: ImageVector,
    val active: Boolean,
    val accent: Color
)

/**
 * Watch Face quick-control card displaying the paired phone's battery percentage
 * and a configurable 6-card (3x2) or 9-card (3x3) shortcut grid.
 */
@Composable
fun WearWatchFaceQuickCard(
    clockText: String,
    showClockInCard: Boolean,
    phoneBatteryPercent: Int?,
    phoneIsCharging: Boolean,
    isPhoneLinked: Boolean,
    isStreaming: Boolean,
    deviceLinkState: DeviceLinkState,
    cardCount: Int,
    configuredSlots: List<WatchQuickShortcut>,
    haptics: HapticFeedback,
    onRefreshPhoneStatus: () -> Unit,
    onToggleQuickShortcut: (WatchQuickShortcut) -> Unit,
    onSetCardCount: (Int) -> Unit,
    onSetSlotShortcut: (Int, WatchQuickShortcut) -> Unit,
    onResetShortcuts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeCount = WatchQuickShortcut.sanitizeCount(cardCount)
    val visibleSlots = remember(configuredSlots, safeCount) {
        WatchQuickShortcut.normalizeSlots(configuredSlots.map { it.id }).take(safeCount)
    }
    var isEditing by remember { mutableStateOf(false) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    val battColor = when {
        phoneBatteryPercent == null -> Color(0xFF9AA0AA)
        phoneBatteryPercent <= 20 -> AlertCoral
        phoneIsCharging -> SignalCyan
        else -> MeshEmerald
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF14161B),
        border = BorderStroke(
            1.dp,
            if (isEditing) TelemetryAmber.copy(alpha = 0.65f) else SignalCyan.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wear_watch_face_quick_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header: Phone battery % + 6/9 switcher + customize toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshPhoneStatus()
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = battColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, battColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wear_watchface_phone_battery_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = "Paired phone",
                            tint = battColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Icon(
                            imageVector = if (phoneIsCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                            contentDescription = "Phone battery",
                            tint = battColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = phoneBatteryPercent?.let { "$it%" } ?: if (isPhoneLinked) "--%" else "Link",
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (phoneBatteryPercent != null) Color.White else battColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("wear_watchface_phone_battery_text")
                        )
                        if (showClockInCard && phoneBatteryPercent != null) {
                            Text(
                                text = clockText,
                                style = MonoTextStyle,
                                fontSize = 9.sp,
                                color = Color(0xFF9AA0AA),
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetCardCount(if (safeCount == 6) 9 else 6)
                    },
                    shape = CircleShape,
                    color = Color(0xFF20232C),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wear_watchface_count_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${safeCount}x",
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SignalCyan
                        )
                    }
                }

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isEditing = !isEditing
                        editingSlotIndex = null
                    },
                    shape = CircleShape,
                    color = if (isEditing) TelemetryAmber else Color(0xFF20232C),
                    border = BorderStroke(1.dp, if (isEditing) TelemetryAmber else Color(0xFF363943)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wear_watchface_customize_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isEditing) Icons.Filled.Check else Icons.Filled.Tune,
                            contentDescription = if (isEditing) "Done customizing" else "Customize shortcuts",
                            tint = if (isEditing) ObsidianBg else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!isEditing) {
                // Active Watch Face Grid (3x2 = 6 cards or 3x3 = 9 cards)
                val rows = visibleSlots.chunked(3)
                rows.forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEachIndexed { colIdx, shortcut ->
                            val slotIdx = rowIdx * 3 + colIdx
                            val visual = resolveShortcutVisual(
                                shortcut = shortcut,
                                state = deviceLinkState,
                                isStreaming = isStreaming
                            )
                            WatchFaceShortcutTile(
                                title = visual.title,
                                icon = visual.icon,
                                active = visual.active,
                                accent = visual.accent,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleQuickShortcut(shortcut)
                                },
                                testTag = "wear_wf_tile_${slotIdx}_${shortcut.id}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else if (editingSlotIndex == null) {
                // Customize mode: choose 6 vs 9 and pick a slot to replace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(6, 9).forEach { countOption ->
                        val selected = safeCount == countOption
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetCardCount(countOption)
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = if (selected) SignalCyan else Color(0xFF20232C),
                            border = BorderStroke(1.dp, if (selected) SignalCyan else Color(0xFF363943)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_wf_edit_count_$countOption")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$countOption Cards",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ObsidianBg else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Tap any slot to reassign",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = TelemetryAmber
                )

                val rows = visibleSlots.chunked(3)
                rows.forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEachIndexed { colIdx, shortcut ->
                            val slotIdx = rowIdx * 3 + colIdx
                            val visual = resolveShortcutVisual(shortcut, deviceLinkState, isStreaming)
                            WatchFaceShortcutTile(
                                title = "${slotIdx + 1}.${shortcut.label}",
                                icon = visual.icon,
                                active = false,
                                accent = TelemetryAmber,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editingSlotIndex = slotIdx
                                },
                                testTag = "wear_wf_edit_slot_$slotIdx",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResetShortcuts()
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, Color(0xFF3A3E4A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_wf_reset_defaults_btn")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset default shortcuts",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Reset Default 6",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else {
                // Slot shortcut picker
                val targetSlot = editingSlotIndex ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { editingSlotIndex = null },
                        shape = CircleShape,
                        color = Color(0xFF22242C),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("wear_wf_picker_back")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to slots",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Slot ${targetSlot + 1} Shortcut",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TelemetryAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                WatchQuickShortcut.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pair.forEach { option ->
                            val isCurrent = visibleSlots.getOrNull(targetSlot) == option
                            val vis = resolveShortcutVisual(option, deviceLinkState, isStreaming)
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetSlotShortcut(targetSlot, option)
                                    editingSlotIndex = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurrent) SignalCyan.copy(alpha = 0.22f) else Color(0xFF20222A),
                                border = BorderStroke(1.dp, if (isCurrent) SignalCyan else Color(0xFF343844)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wear_wf_pick_${option.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = vis.icon,
                                        contentDescription = option.label,
                                        tint = if (isCurrent) SignalCyan else vis.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchFaceShortcutTile(
    title: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.22f) else Color(0xFF1E2027),
        border = BorderStroke(1.dp, if (active) accent else Color(0xFF323642)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (active) accent else Color(0xFFB4BAC4),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else Color(0xFFD5DAE2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun resolveShortcutVisual(
    shortcut: WatchQuickShortcut,
    state: DeviceLinkState,
    isStreaming: Boolean
): ShortcutVisualState {
    val qt = state.quickToggles
    val sm = state.soundMedia
    val disp = state.display
    val pwr = state.powerSystem
    return when (shortcut) {
        WatchQuickShortcut.WIFI -> ShortcutVisualState(
            title = "Wi-Fi",
            icon = if (qt.wifiEnabled) Icons.Filled.Wifi else Icons.Filled.WifiOff,
            active = qt.wifiEnabled,
            accent = SignalCyan
        )
        WatchQuickShortcut.BLUETOOTH -> ShortcutVisualState(
            title = "BT",
            icon = if (qt.bluetoothEnabled) Icons.Filled.Bluetooth else Icons.Filled.BluetoothDisabled,
            active = qt.bluetoothEnabled,
            accent = SignalCyan
        )
        WatchQuickShortcut.MOBILE_DATA -> ShortcutVisualState(
            title = "Data",
            icon = Icons.Filled.SignalCellularAlt,
            active = qt.mobileDataEnabled,
            accent = MeshEmerald
        )
        WatchQuickShortcut.RING_MODE -> when (sm.ringerMode) {
            RingerMode.NORMAL -> ShortcutVisualState("Ring", Icons.AutoMirrored.Filled.VolumeUp, true, MeshEmerald)
            RingerMode.VIBRATE -> ShortcutVisualState("Vibe", Icons.Filled.Vibration, true, TelemetryAmber)
            RingerMode.SILENT -> ShortcutVisualState("Silent", Icons.AutoMirrored.Filled.VolumeOff, false, AlertCoral)
        }
        WatchQuickShortcut.FLASHLIGHT -> ShortcutVisualState(
            title = "Flash",
            icon = if (qt.flashlightEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
            active = qt.flashlightEnabled,
            accent = TelemetryAmber
        )
        WatchQuickShortcut.TETHER -> ShortcutVisualState(
            title = "Tether",
            icon = if (qt.tetherEnabled) Icons.Filled.WifiTethering else Icons.Filled.WifiTetheringOff,
            active = qt.tetherEnabled,
            accent = MeshEmerald
        )
        WatchQuickShortcut.DND -> ShortcutVisualState(
            title = if (sm.dndMode == DndMode.OFF) "DND" else sm.dndMode.label,
            icon = Icons.Filled.DoNotDisturbOn,
            active = sm.dndMode != DndMode.OFF,
            accent = AlertCoral
        )
        WatchQuickShortcut.DARK_MODE -> ShortcutVisualState(
            title = "Dark",
            icon = Icons.Filled.DarkMode,
            active = disp.darkMode == DarkModeState.YES,
            accent = SignalCyan
        )
        WatchQuickShortcut.BATTERY_SAVER -> ShortcutVisualState(
            title = "Saver",
            icon = Icons.Filled.BatterySaver,
            active = pwr.batterySaverEnabled,
            accent = TelemetryAmber
        )
        WatchQuickShortcut.AUTO_ROTATE -> ShortcutVisualState(
            title = "Rotate",
            icon = if (disp.autoRotation) Icons.Filled.ScreenRotation else Icons.Filled.ScreenLockRotation,
            active = disp.autoRotation,
            accent = MeshEmerald
        )
        WatchQuickShortcut.NIGHT_LIGHT -> ShortcutVisualState(
            title = "Night",
            icon = Icons.Filled.Bedtime,
            active = disp.nightLightEnabled,
            accent = TelemetryAmber
        )
        WatchQuickShortcut.KEEP_AWAKE -> ShortcutVisualState(
            title = "Awake",
            icon = Icons.Filled.WbSunny,
            active = disp.keepScreenAwake,
            accent = MeshEmerald
        )
        WatchQuickShortcut.FIND_PHONE -> ShortcutVisualState(
            title = if (sm.isFindingDevice) "Stop Ph" else "Ring Ph",
            icon = Icons.Filled.NotificationsActive,
            active = sm.isFindingDevice,
            accent = AlertCoral
        )
        WatchQuickShortcut.MEDIA_PLAY_PAUSE -> ShortcutVisualState(
            title = if (sm.activeMedia.isPlaying) "Pause" else "Play",
            icon = if (sm.activeMedia.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            active = sm.activeMedia.isPlaying,
            accent = TelemetryAmber
        )
        WatchQuickShortcut.VOL_UP -> ShortcutVisualState(
            title = "Vol +",
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            active = false,
            accent = SignalCyan
        )
        WatchQuickShortcut.VOL_DOWN -> ShortcutVisualState(
            title = "Vol -",
            icon = Icons.AutoMirrored.Filled.VolumeDown,
            active = false,
            accent = SignalCyan
        )
        WatchQuickShortcut.WAKE_PC -> ShortcutVisualState(
            title = "Wake PC",
            icon = Icons.Filled.PowerSettingsNew,
            active = false,
            accent = Color(0xFF8AB4F8)
        )
        WatchQuickShortcut.STREAM_TOGGLE -> ShortcutVisualState(
            title = if (isStreaming) "Stop" else "Stream",
            icon = Icons.Filled.Cast,
            active = isStreaming,
            accent = if (isStreaming) AlertCoral else MeshEmerald
        )
    }
}
