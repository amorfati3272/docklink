package com.example.wear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.hid.BluetoothHidState
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.wear.WatchQuickShortcut
import com.example.data.DockSettings
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.Bedtime
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothDisabled
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.DoNotDisturbOn
import com.example.ui.icons.filled.FlashlightOff
import com.example.ui.icons.filled.FlashlightOn
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.NotificationsActive
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.ScreenLockPortrait
import com.example.ui.icons.filled.ScreenLockRotation
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SignalCellularAlt
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Vibration
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import com.example.ui.icons.filled.WifiTethering
import com.example.ui.icons.filled.WifiTetheringOff

internal fun LazyListScope.wearStandaloneSettingsItems(
    section: WearSettingsSection,
    onSelectSection: (WearSettingsSection) -> Unit,
    settings: DockSettings,
    deviceLinkState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    hidState: BluetoothHidState,
    hasBtPermissions: Boolean,
    isHidConnected: Boolean,
    powerBudgetState: PowerBudgetState,
    airMouseSpeedLevel: Int,
    pinchClickEnabled: Boolean,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onExecuteShortcut: (WatchQuickShortcut) -> Unit,
    onSetWatchQuickCardCount: (Int) -> Unit,
    onSetWatchQuickShortcutSlot: (Int, WatchQuickShortcut) -> Unit,
    onResetWatchQuickShortcuts: () -> Unit,
    onSaveHomePcConfig: (mac: String, broadcastIp: String, port: Int) -> Unit,
    onSendWakePc: (mac: String, broadcastIp: String, port: Int) -> Unit,
    onEnableBtHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onConnectHidHost: (String) -> Unit,
    onDisconnectHid: () -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit,
    onSelectLinkTransport: (LinkTransportType) -> Unit,
    onSetAutoConnectLink: (Boolean) -> Unit,
    onSetLinkHostServer: (Boolean) -> Unit,
    onScanLinkPeers: () -> Unit,
    onStopScanLinkPeers: () -> Unit,
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit,
    onDisconnectLinkPeer: () -> Unit,
    onSetWearShowClockHeader: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit,
    onTogglePinchClick: () -> Unit,
    onCycleAirMouseSpeed: () -> Unit
) {
    item(key = "wear_settings_subtab_row") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WearSettingsSection.entries.forEach { tab ->
                val selected = section == tab
                val accent = when (tab) {
                    WearSettingsSection.TILE -> WearConsolePalette.SignalCyan
                    WearSettingsSection.WAKE_PC -> WearConsolePalette.TelemetryAmber
                    WearSettingsSection.SETTINGS -> WearConsolePalette.MeshEmerald
                }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSection(tab)
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = if (selected) accent else WearConsolePalette.CardBg,
                    border = BorderStroke(1.dp, if (selected) accent else WearConsolePalette.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wear_settings_tab_${tab.id}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) WearConsolePalette.ObsidianBg else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    when (section) {
        WearSettingsSection.TILE -> {
            item(key = "wear_settings_tile_preview_card") {
                WearQuickTilePreviewEditorCard(
                    settings = settings,
                    deviceLinkState = deviceLinkState,
                    isPhoneLinked = linkTransportState.isDirectPeerConnected,
                    haptics = haptics,
                    onRefreshStatus = onRefreshStatus,
                    onExecuteShortcut = onExecuteShortcut,
                    onSetCardCount = onSetWatchQuickCardCount,
                    onSetSlotShortcut = onSetWatchQuickShortcutSlot,
                    onResetShortcuts = onResetWatchQuickShortcuts
                )
            }
        }

        WearSettingsSection.WAKE_PC -> {
            item(key = "wear_settings_wake_pc_card") {
                WearWakePcCard(
                    settings = settings,
                    haptics = haptics,
                    onFeedback = onFeedback,
                    onSaveHomePcConfig = onSaveHomePcConfig,
                    onSendWakePc = onSendWakePc
                )
            }
        }

        WearSettingsSection.SETTINGS -> {
            item(key = "wear_settings_bt_hid_card") {
                WearBluetoothHidSettingsCard(
                    hidState = hidState,
                    hasBtPermissions = hasBtPermissions,
                    isHidConnected = isHidConnected,
                    autoReconnectHid = settings.autoReconnectHidOnResume,
                    haptics = haptics,
                    onEnableBtHid = onEnableBtHid,
                    onMakeDiscoverable = onMakeDiscoverable,
                    onConnectHidHost = onConnectHidHost,
                    onDisconnectHid = onDisconnectHid,
                    onSetAutoReconnectHid = onSetAutoReconnectHid
                )
            }

            item(key = "wear_settings_link_transport_card") {
                WearLinkTransportSettingsCard(
                    transportState = linkTransportState,
                    autoConnectEnabled = settings.autoConnectLinkPeer,
                    haptics = haptics,
                    onFeedback = onFeedback,
                    onSelectTransport = onSelectLinkTransport,
                    onSetAutoConnectLink = onSetAutoConnectLink,
                    onSetLinkHostServer = onSetLinkHostServer,
                    onScanPeers = onScanLinkPeers,
                    onStopScan = onStopScanLinkPeers,
                    onConnectPeer = onConnectLinkPeer,
                    onDisconnectPeer = onDisconnectLinkPeer
                )
            }

            item(key = "wear_settings_watch_power_card") {
                WearWatchAndPowerPrefsCard(
                    settings = settings,
                    powerBudgetState = powerBudgetState,
                    airMouseSpeedLevel = airMouseSpeedLevel,
                    pinchClickEnabled = pinchClickEnabled,
                    haptics = haptics,
                    onFeedback = onFeedback,
                    onSetWearShowClockHeader = onSetWearShowClockHeader,
                    onSetKeepScreenOn = onSetKeepScreenOn,
                    onSetBatteryPowerMode = onSetBatteryPowerMode,
                    onTogglePinchClick = onTogglePinchClick,
                    onCycleAirMouseSpeed = onCycleAirMouseSpeed
                )
            }
        }
    }
}

@Composable
private fun WearQuickTilePreviewEditorCard(
    settings: DockSettings,
    deviceLinkState: DeviceLinkState,
    isPhoneLinked: Boolean,
    haptics: HapticFeedback,
    onRefreshStatus: () -> Unit,
    onExecuteShortcut: (WatchQuickShortcut) -> Unit,
    onSetCardCount: (Int) -> Unit,
    onSetSlotShortcut: (Int, WatchQuickShortcut) -> Unit,
    onResetShortcuts: () -> Unit
) {
    val safeCount = WatchQuickShortcut.sanitizeCount(settings.watchQuickCardCount)
    val visibleSlots = remember(settings.watchQuickShortcuts, safeCount) {
        WatchQuickShortcut.normalizeSlots(settings.watchQuickShortcuts.map { it.id }).take(safeCount)
    }
    var isEditing by remember { mutableStateOf(false) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    val battPct = deviceLinkState.powerSystem.batteryPercent.takeIf { it in 0..100 }
    val isCharging = deviceLinkState.powerSystem.isCharging
    val battColor = when {
        battPct == null -> Color(0xFF9BA8B8)
        battPct <= 20 -> WearConsolePalette.AlertCoral
        isCharging -> WearConsolePalette.SignalCyan
        else -> WearConsolePalette.MeshEmerald
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, if (isEditing) WearConsolePalette.TelemetryAmber else WearConsolePalette.SignalCyan.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("wear_watch_face_quick_card")
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshStatus()
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = battColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, battColor.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_tile_battery_btn")
                ) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = battColor, modifier = Modifier.size(13.dp))
                        Icon(if (isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd, contentDescription = null, tint = battColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = battPct?.let { "$it%" } ?: if (isPhoneLinked) "--%" else "Link",
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (battPct != null) Color.White else battColor,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetCardCount(if (safeCount == 6) 9 else 6)
                    },
                    shape = CircleShape,
                    color = WearConsolePalette.CardElevated,
                    border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.size(48.dp).testTag("wear_tile_count_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${safeCount}x", style = WearConsolePalette.MonoStyle, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WearConsolePalette.SignalCyan)
                    }
                }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isEditing = !isEditing
                        editingSlotIndex = null
                    },
                    shape = CircleShape,
                    color = if (isEditing) WearConsolePalette.TelemetryAmber else WearConsolePalette.CardElevated,
                    modifier = Modifier.size(48.dp).testTag("wear_tile_customize_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isEditing) Icons.Filled.Check else Icons.Filled.Tune,
                            contentDescription = if (isEditing) "Done editing tile" else "Customize tile",
                            tint = if (isEditing) WearConsolePalette.ObsidianBg else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!isEditing) {
                visibleSlots.chunked(3).forEachIndexed { rowIdx, row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEachIndexed { colIdx, shortcut ->
                            val vis = resolveWearShortcutVisual(shortcut, deviceLinkState)
                            val slotIdx = rowIdx * 3 + colIdx
                            WearTileGridCell(
                                title = vis.first,
                                icon = vis.second,
                                active = vis.third.first,
                                accent = vis.third.second,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExecuteShortcut(shortcut)
                                },
                                testTag = "wear_wf_tile_${slotIdx}_${shortcut.id}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else if (editingSlotIndex == null) {
                Text("Tap a slot to change", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = WearConsolePalette.TelemetryAmber)
                visibleSlots.chunked(3).forEachIndexed { rowIdx, row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEachIndexed { colIdx, shortcut ->
                            val slotIdx = rowIdx * 3 + colIdx
                            val vis = resolveWearShortcutVisual(shortcut, deviceLinkState)
                            WearTileGridCell(
                                title = "${slotIdx + 1}.${shortcut.label}",
                                icon = vis.second,
                                active = false,
                                accent = WearConsolePalette.TelemetryAmber,
                                onClick = { editingSlotIndex = slotIdx },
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
                    color = WearConsolePalette.CardElevated,
                    border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_wf_reset_defaults_btn")
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Default 6", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            } else {
                val targetSlot = editingSlotIndex ?: 0
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { editingSlotIndex = null },
                        shape = CircleShape,
                        color = WearConsolePalette.CardElevated,
                        modifier = Modifier.size(48.dp).testTag("wear_wf_picker_back")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text("Slot ${targetSlot + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = WearConsolePalette.TelemetryAmber)
                }
                WatchQuickShortcut.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pair.forEach { option ->
                            val current = visibleSlots.getOrNull(targetSlot) == option
                            val vis = resolveWearShortcutVisual(option, deviceLinkState)
                            Surface(
                                onClick = {
                                    onSetSlotShortcut(targetSlot, option)
                                    editingSlotIndex = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (current) WearConsolePalette.SignalCyan.copy(alpha = 0.22f) else WearConsolePalette.CardElevated,
                                border = BorderStroke(1.dp, if (current) WearConsolePalette.SignalCyan else WearConsolePalette.CardBorder),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_wf_pick_${option.id}")
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(vis.second, contentDescription = option.label, tint = if (current) WearConsolePalette.SignalCyan else vis.third.second, modifier = Modifier.size(15.dp))
                                    Text(option.label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WearWakePcCard(
    settings: DockSettings,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onSaveHomePcConfig: (String, String, Int) -> Unit,
    onSendWakePc: (String, String, Int) -> Unit
) {
    var macInput by remember(settings.homePcMacAddress) { mutableStateOf(settings.homePcMacAddress) }
    var broadcastInput by remember(settings.homePcBroadcastIp) { mutableStateOf(settings.homePcBroadcastIp) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, WearConsolePalette.TelemetryAmber.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("wear_settings_wake_pc_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = WearConsolePalette.TelemetryAmber, modifier = Modifier.size(16.dp))
                Text("Wake Home PC (WOL)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSaveHomePcConfig(macInput.trim(), broadcastInput.trim(), settings.homePcWolPort)
                    onSendWakePc(macInput.trim(), broadcastInput.trim(), settings.homePcWolPort)
                },
                shape = RoundedCornerShape(99.dp),
                color = WearConsolePalette.TelemetryAmber,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_wake_pc_send_btn")
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = WearConsolePalette.ObsidianBg, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Wake PC", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = WearConsolePalette.ObsidianBg)
                }
            }
            OutlinedTextField(
                value = macInput,
                onValueChange = { macInput = it },
                label = { Text("PC MAC") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("wear_wake_pc_mac_input")
            )
            OutlinedTextField(
                value = broadcastInput,
                onValueChange = { broadcastInput = it },
                label = { Text("Broadcast IP") },
                placeholder = { Text("255.255.255.255") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("wear_wake_pc_broadcast_input")
            )
            Surface(
                onClick = {
                    onSaveHomePcConfig(macInput.trim(), broadcastInput.trim(), settings.homePcWolPort)
                    onFeedback("Wake PC saved")
                },
                shape = RoundedCornerShape(99.dp),
                color = WearConsolePalette.CardElevated,
                border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_wake_pc_save_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Save PC Target", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = WearConsolePalette.SignalCyan)
                }
            }
        }
    }
}

@Composable
private fun WearBluetoothHidSettingsCard(
    hidState: BluetoothHidState,
    hasBtPermissions: Boolean,
    isHidConnected: Boolean,
    autoReconnectHid: Boolean,
    haptics: HapticFeedback,
    onEnableBtHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onConnectHidHost: (String) -> Unit,
    onDisconnectHid: () -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, if (isHidConnected) WearConsolePalette.MeshEmerald.copy(alpha = 0.65f) else WearConsolePalette.SignalCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("wear_settings_bt_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (isHidConnected) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth, contentDescription = null, tint = if (isHidConnected) WearConsolePalette.MeshEmerald else WearConsolePalette.SignalCyan, modifier = Modifier.size(16.dp))
                    Text("Bluetooth HID", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text(
                    text = when {
                        !hasBtPermissions -> "PERM"
                        isHidConnected -> "ON"
                        hidState.isRegistered -> "READY"
                        else -> "OFF"
                    },
                    style = WearConsolePalette.MonoStyle,
                    fontSize = 10.sp,
                    color = if (isHidConnected) WearConsolePalette.MeshEmerald else WearConsolePalette.SignalCyan
                )
            }
            Text(hidState.statusDetail, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9BA8B8), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!hasBtPermissions || !hidState.isRegistered) {
                WearActionPillButton(
                    label = if (!hasBtPermissions) "Grant BT" else "Enable BT",
                    icon = Icons.Filled.Bluetooth,
                    containerColor = WearConsolePalette.MeshEmerald,
                    contentColor = WearConsolePalette.ObsidianBg,
                    onClick = onEnableBtHid,
                    testTag = "wear_enable_bt_hid_btn"
                )
            } else if (isHidConnected) {
                WearActionPillButton(
                    label = "Disconnect",
                    icon = Icons.Filled.LinkOff,
                    containerColor = WearConsolePalette.AlertCoral,
                    contentColor = Color.White,
                    onClick = onDisconnectHid,
                    testTag = "wear_disconnect_bt_hid_btn"
                )
            }
            WearActionPillButton(
                label = "Pair Host",
                icon = Icons.Filled.BluetoothConnected,
                containerColor = WearConsolePalette.CardElevated,
                contentColor = WearConsolePalette.SignalCyan,
                onClick = onMakeDiscoverable,
                testTag = "wear_discoverable_btn"
            )
            hidState.bondedHosts.take(4).forEach { host ->
                val connected = hidState.connectedHostAddress == host.address
                WearActionPillButton(
                    label = host.name.ifBlank { host.address },
                    icon = Icons.Filled.Bluetooth,
                    containerColor = if (connected) WearConsolePalette.MeshEmerald else WearConsolePalette.CardElevated,
                    contentColor = if (connected) WearConsolePalette.ObsidianBg else Color.White,
                    onClick = { if (connected) onDisconnectHid() else onConnectHidHost(host.address) },
                    testTag = "wear_bt_host_${host.address}"
                )
            }
            WearToggleRow("Auto-BT HID", Icons.Filled.Bluetooth, autoReconnectHid, WearConsolePalette.MeshEmerald, {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSetAutoReconnectHid(!autoReconnectHid)
            }, "wear_setting_auto_bt")
        }
    }
}

@Composable
private fun WearLinkTransportSettingsCard(
    transportState: LinkTransportState,
    autoConnectEnabled: Boolean,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onSelectTransport: (LinkTransportType) -> Unit,
    onSetAutoConnectLink: (Boolean) -> Unit,
    onSetLinkHostServer: (Boolean) -> Unit,
    onScanPeers: () -> Unit,
    onStopScan: () -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onDisconnectPeer: () -> Unit
) {
    val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("wear_link_settings_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = WearConsolePalette.SignalCyan, modifier = Modifier.size(16.dp))
                    Text("Link Transport", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text(transportState.selectedTransport.shortLabel, style = WearConsolePalette.MonoStyle, fontSize = 10.sp, color = WearConsolePalette.SignalCyan)
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LinkTransportType.cycleOrder.forEach { mode ->
                    val selected = transportState.selectedTransport == mode
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTransport(mode)
                            onFeedback("Link: ${mode.shortLabel}")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (selected) WearConsolePalette.SignalCyan else WearConsolePalette.CardElevated,
                        border = BorderStroke(1.dp, if (selected) WearConsolePalette.SignalCyan else WearConsolePalette.CardBorder),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("wear_link_transport_${mode.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (selected) WearConsolePalette.ObsidianBg else Color.White)
                        }
                    }
                }
            }
            WearToggleRow("Auto-Connect", Icons.Filled.Link, autoConnectEnabled, WearConsolePalette.MeshEmerald, {
                onSetAutoConnectLink(!autoConnectEnabled)
            }, "wear_link_auto_connect_toggle")
            WearToggleRow("Host Server", Icons.Filled.Watch, transportState.hostServerRunning, WearConsolePalette.SignalCyan, {
                onSetLinkHostServer(!transportState.hostServerRunning)
            }, "wear_link_host_server_toggle")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = { if (isScanning) onStopScan() else onScanPeers() },
                    shape = RoundedCornerShape(99.dp),
                    color = if (isScanning) WearConsolePalette.AlertCoral.copy(alpha = 0.22f) else WearConsolePalette.CardElevated,
                    border = BorderStroke(1.dp, if (isScanning) WearConsolePalette.AlertCoral else WearConsolePalette.SignalCyan),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_link_scan_peers_btn")
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Icon(if (isScanning) Icons.Filled.Stop else Icons.Filled.Radar, contentDescription = null, tint = if (isScanning) WearConsolePalette.AlertCoral else WearConsolePalette.SignalCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isScanning) "Stop" else "Scan", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                if (transportState.isDirectPeerConnected) {
                    Surface(
                        onClick = onDisconnectPeer,
                        shape = RoundedCornerShape(99.dp),
                        color = WearConsolePalette.AlertCoral.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, WearConsolePalette.AlertCoral),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_link_disconnect_peer_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Unlink", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
            transportState.discoveredPeers.take(4).forEach { peer ->
                val connected = transportState.connectedPeer?.id == peer.id
                WearActionPillButton(
                    label = if (connected) "${peer.name} (ON)" else peer.name,
                    icon = Icons.Filled.Link,
                    containerColor = if (connected) WearConsolePalette.MeshEmerald else WearConsolePalette.CardElevated,
                    contentColor = if (connected) WearConsolePalette.ObsidianBg else Color.White,
                    onClick = { if (connected) onDisconnectPeer() else onConnectPeer(peer) },
                    testTag = "wear_link_settings_peer_${peer.id}"
                )
            }
        }
    }
}

@Composable
private fun WearWatchAndPowerPrefsCard(
    settings: DockSettings,
    powerBudgetState: PowerBudgetState,
    airMouseSpeedLevel: Int,
    pinchClickEnabled: Boolean,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onSetWearShowClockHeader: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit,
    onTogglePinchClick: () -> Unit,
    onCycleAirMouseSpeed: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
        modifier = Modifier.fillMaxWidth().testTag("wear_settings_prefs_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WearToggleRow("Clock Header", Icons.Filled.Watch, settings.wearShowClockHeader, WearConsolePalette.SignalCyan, {
                onSetWearShowClockHeader(!settings.wearShowClockHeader)
            }, "wear_setting_clock_header")
            WearToggleRow("Keep Awake", Icons.Filled.ScreenLockPortrait, settings.keepScreenOn, WearConsolePalette.TelemetryAmber, {
                onSetKeepScreenOn(!settings.keepScreenOn)
            }, "wear_setting_keep_awake")
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val modes = BatteryPowerMode.entries
                    val next = modes[(modes.indexOf(settings.batteryPowerMode) + 1) % modes.size]
                    onSetBatteryPowerMode(next)
                    onFeedback("Battery: ${next.label}")
                },
                shape = RoundedCornerShape(14.dp),
                color = WearConsolePalette.CardElevated,
                border = BorderStroke(1.dp, WearConsolePalette.MeshEmerald.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_setting_battery_mode_cycle")
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.BatterySaver, contentDescription = null, tint = WearConsolePalette.MeshEmerald, modifier = Modifier.size(16.dp))
                        Text("Battery", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Text(powerBudgetState.summaryLabel, style = WearConsolePalette.MonoStyle, fontSize = 10.sp, color = WearConsolePalette.MeshEmerald)
                }
            }
            WearToggleRow("Pinch Click", Icons.Filled.TouchApp, pinchClickEnabled, WearConsolePalette.MeshEmerald, onTogglePinchClick, "wear_setting_pinch_click")
            Surface(
                onClick = onCycleAirMouseSpeed,
                shape = RoundedCornerShape(14.dp),
                color = WearConsolePalette.CardElevated,
                border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_setting_air_speed")
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = WearConsolePalette.SignalCyan, modifier = Modifier.size(16.dp))
                        Text("Air Speed", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = when (airMouseSpeedLevel) { 0 -> "Slow"; 2 -> "Fast"; else -> "Normal" },
                        style = WearConsolePalette.MonoStyle,
                        fontSize = 10.sp,
                        color = WearConsolePalette.SignalCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun WearToggleRow(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = if (checked) accent.copy(alpha = 0.16f) else WearConsolePalette.CardElevated,
        border = BorderStroke(1.dp, if (checked) accent else WearConsolePalette.CardBorder),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = if (checked) accent else Color(0xFF9BA8B8), modifier = Modifier.size(16.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            }
            Text(if (checked) "ON" else "OFF", style = WearConsolePalette.MonoStyle, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (checked) accent else Color(0xFF9BA8B8))
        }
    }
}

@Composable
private fun WearTileGridCell(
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
        color = if (active) accent.copy(alpha = 0.22f) else WearConsolePalette.CardElevated,
        border = BorderStroke(1.dp, if (active) accent else WearConsolePalette.CardBorder),
        modifier = modifier.heightIn(min = 48.dp).testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
            Icon(icon, contentDescription = title, tint = if (active) accent else Color(0xFFB4BAC4), modifier = Modifier.size(16.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun resolveWearShortcutVisual(shortcut: WatchQuickShortcut, state: DeviceLinkState): Triple<String, ImageVector, Pair<Boolean, Color>> {
    val qt = state.quickToggles
    val sm = state.soundMedia
    val disp = state.display
    val pwr = state.powerSystem
    return when (shortcut) {
        WatchQuickShortcut.WIFI -> Triple("Wi-Fi", if (qt.wifiEnabled) Icons.Filled.Wifi else Icons.Filled.WifiOff, qt.wifiEnabled to WearConsolePalette.SignalCyan)
        WatchQuickShortcut.BLUETOOTH -> Triple("BT", if (qt.bluetoothEnabled) Icons.Filled.Bluetooth else Icons.Filled.BluetoothDisabled, qt.bluetoothEnabled to WearConsolePalette.SignalCyan)
        WatchQuickShortcut.MOBILE_DATA -> Triple("Data", Icons.Filled.SignalCellularAlt, qt.mobileDataEnabled to WearConsolePalette.MeshEmerald)
        WatchQuickShortcut.RING_MODE -> when (sm.ringerMode) {
            RingerMode.NORMAL -> Triple("Ring", Icons.AutoMirrored.Filled.VolumeUp, true to WearConsolePalette.MeshEmerald)
            RingerMode.VIBRATE -> Triple("Vibe", Icons.Filled.Vibration, true to WearConsolePalette.TelemetryAmber)
            RingerMode.SILENT -> Triple("Silent", Icons.AutoMirrored.Filled.VolumeOff, false to WearConsolePalette.AlertCoral)
        }
        WatchQuickShortcut.FLASHLIGHT -> Triple("Flash", if (qt.flashlightEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff, qt.flashlightEnabled to WearConsolePalette.TelemetryAmber)
        WatchQuickShortcut.TETHER -> Triple("Tether", if (qt.tetherEnabled) Icons.Filled.WifiTethering else Icons.Filled.WifiTetheringOff, qt.tetherEnabled to WearConsolePalette.MeshEmerald)
        WatchQuickShortcut.DND -> Triple(if (sm.dndMode == DndMode.OFF) "DND" else sm.dndMode.label, Icons.Filled.DoNotDisturbOn, (sm.dndMode != DndMode.OFF) to WearConsolePalette.AlertCoral)
        WatchQuickShortcut.DARK_MODE -> Triple("Dark", Icons.Filled.DarkMode, (disp.darkMode == DarkModeState.YES) to WearConsolePalette.SignalCyan)
        WatchQuickShortcut.BATTERY_SAVER -> Triple("Saver", Icons.Filled.BatterySaver, pwr.batterySaverEnabled to WearConsolePalette.TelemetryAmber)
        WatchQuickShortcut.AUTO_ROTATE -> Triple("Rotate", if (disp.autoRotation) Icons.Filled.ScreenRotation else Icons.Filled.ScreenLockRotation, disp.autoRotation to WearConsolePalette.MeshEmerald)
        WatchQuickShortcut.NIGHT_LIGHT -> Triple("Night", Icons.Filled.Bedtime, disp.nightLightEnabled to WearConsolePalette.TelemetryAmber)
        WatchQuickShortcut.KEEP_AWAKE -> Triple("Awake", Icons.Filled.WbSunny, disp.keepScreenAwake to WearConsolePalette.MeshEmerald)
        WatchQuickShortcut.FIND_PHONE -> Triple(if (sm.isFindingDevice) "Stop Ph" else "Ring Ph", Icons.Filled.NotificationsActive, sm.isFindingDevice to WearConsolePalette.AlertCoral)
        WatchQuickShortcut.MEDIA_PLAY_PAUSE -> Triple(if (sm.activeMedia.isPlaying) "Pause" else "Play", if (sm.activeMedia.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, sm.activeMedia.isPlaying to WearConsolePalette.TelemetryAmber)
        WatchQuickShortcut.VOL_UP -> Triple("Vol +", Icons.AutoMirrored.Filled.VolumeUp, false to WearConsolePalette.SignalCyan)
        WatchQuickShortcut.VOL_DOWN -> Triple("Vol -", Icons.AutoMirrored.Filled.VolumeDown, false to WearConsolePalette.SignalCyan)
        WatchQuickShortcut.WAKE_PC -> Triple("Wake PC", Icons.Filled.PowerSettingsNew, false to Color(0xFF8AB4F8))
        WatchQuickShortcut.STREAM_TOGGLE -> Triple("Dock", Icons.Filled.Cast, false to WearConsolePalette.MeshEmerald)
    }
}
