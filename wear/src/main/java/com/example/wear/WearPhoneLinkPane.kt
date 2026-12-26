package com.example.wear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.TransportLinkStatus
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.Bedtime
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothDisabled
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.BrightnessLow
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.DoNotDisturbOn
import com.example.ui.icons.filled.FlashlightOff
import com.example.ui.icons.filled.FlashlightOn
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.NotificationsActive
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.Remove
import com.example.ui.icons.filled.ScreenLockRotation
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SignalCellularAlt
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Vibration
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import com.example.ui.icons.filled.WifiTethering
import com.example.ui.icons.filled.WifiTetheringOff
import kotlin.math.roundToInt

internal fun LazyListScope.wearStandalonePhoneLinkItems(
    filter: WearPhoneLinkCategory,
    onSelectFilter: (WearPhoneLinkCategory) -> Unit,
    deviceLinkState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onConnectOrSync: () -> Unit,
    onStopScan: () -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onToggleFindPhone: () -> Unit,
    onMediaAction: (String) -> Unit,
    onSetVolume: (VolumeStreamType, Int) -> Unit,
    onSetRingerMode: (RingerMode) -> Unit,
    onSetDndMode: (DndMode) -> Unit,
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetDarkMode: (DarkModeState) -> Unit,
    onSetNightLight: (Boolean) -> Unit,
    onSetAutoRotation: (Boolean) -> Unit,
    onSetExtraDim: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetScreenAwake: (Boolean) -> Unit,
    onSetAod: (Boolean) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit,
    onToggleQuickSetting: (key: String, enabled: Boolean) -> Unit
) {
    val isLinked = linkTransportState.isDirectPeerConnected
    val isScanning = linkTransportState.isScanning || linkTransportState.status == TransportLinkStatus.DISCOVERING
    val peer = linkTransportState.connectedPeer
    val sm = deviceLinkState.soundMedia
    val disp = deviceLinkState.display
    val pwr = deviceLinkState.powerSystem
    val qt = deviceLinkState.quickToggles

    item(key = "wear_link_header") {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = WearConsolePalette.CardBg,
            border = BorderStroke(
                1.dp,
                when {
                    deviceLinkState.isPartialSync -> WearConsolePalette.TelemetryAmber.copy(alpha = 0.7f)
                    isLinked -> WearConsolePalette.MeshEmerald.copy(alpha = 0.65f)
                    else -> WearConsolePalette.TelemetryAmber.copy(alpha = 0.55f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_link_phone_header")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                (if (isLinked) WearConsolePalette.MeshEmerald else WearConsolePalette.TelemetryAmber)
                                    .copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = if (isLinked) WearConsolePalette.MeshEmerald else WearConsolePalette.TelemetryAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = peer?.name ?: "Link Phone",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                deviceLinkState.isPartialSync -> "${peer?.transport?.badgeTag ?: "LINK"} • ${deviceLinkState.syncSummary}"
                                deviceLinkState.lastError != null && isLinked -> "${peer?.transport?.badgeTag ?: "LINK"} • Sync error"
                                peer != null -> "${peer.transport.badgeTag} • Connected"
                                isScanning -> "Searching phone…"
                                !linkTransportState.lastError.isNullOrBlank() -> "Watch/Phone offline — tap Connect"
                                else -> "Tap Connect or turn bezel"
                            },
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 10.sp,
                            color = when {
                                deviceLinkState.isPartialSync -> WearConsolePalette.TelemetryAmber
                                deviceLinkState.lastError != null && isLinked -> WearConsolePalette.AlertCoral
                                !isLinked && !linkTransportState.lastError.isNullOrBlank() -> WearConsolePalette.AlertCoral
                                isLinked -> WearConsolePalette.MeshEmerald
                                else -> WearConsolePalette.SubText
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isLinked) {
                    val battPct = pwr.batteryPercent.takeIf { it in 0..100 }
                    val battText = battPct?.let { "${if (pwr.isCharging) "⚡" else ""}$it%" } ?: "--%"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WearConsolePalette.CardElevated.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = battText,
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if ((battPct ?: 100) <= 20) WearConsolePalette.AlertCoral else WearConsolePalette.MeshEmerald,
                            maxLines = 1
                        )
                        Text(
                            text = if (sm.dndMode != DndMode.OFF) "DND" else sm.ringerMode.label,
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 9.sp,
                            color = if (sm.dndMode != DndMode.OFF) WearConsolePalette.AlertCoral else WearConsolePalette.SignalCyan,
                            maxLines = 1
                        )
                        Text(
                            text = "${if (qt.wifiEnabled) "WiFi" else "NoWiFi"}·${if (qt.bluetoothEnabled) "BT" else "--"}",
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 9.sp,
                            color = WearConsolePalette.SubText,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConnectOrSync()
                            onFeedback(if (isLinked) "Syncing phone…" else "Searching phone…")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (isLinked) WearConsolePalette.SignalCyan.copy(alpha = 0.2f) else WearConsolePalette.MeshEmerald,
                        border = BorderStroke(1.dp, if (isLinked) WearConsolePalette.SignalCyan else WearConsolePalette.MeshEmerald),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_refresh_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = if (isLinked) WearConsolePalette.SignalCyan else WearConsolePalette.ObsidianBg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isLinked && deviceLinkState.isRefreshing -> "Syncing"
                                    isLinked -> "Sync"
                                    else -> "Connect"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLinked) WearConsolePalette.SignalCyan else WearConsolePalette.ObsidianBg,
                                maxLines = 1
                            )
                        }
                    }

                    if (!isLinked && isScanning) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStopScan()
                                onFeedback("Search stopped")
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = WearConsolePalette.AlertCoral.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, WearConsolePalette.AlertCoral),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_link_stop_scan_btn")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, tint = WearConsolePalette.AlertCoral, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFindPhone()
                            onFeedback(if (sm.isFindingDevice) "Stopped ring" else "Ringing phone…")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (sm.isFindingDevice) WearConsolePalette.AlertCoral else WearConsolePalette.CardElevated,
                        border = BorderStroke(1.dp, if (sm.isFindingDevice) WearConsolePalette.AlertCoral else WearConsolePalette.TelemetryAmber.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_find_phone")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (sm.isFindingDevice) Icons.Filled.Stop else Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (sm.isFindingDevice) Color.White else WearConsolePalette.TelemetryAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (sm.isFindingDevice) "Stop" else "Ring",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (!isLinked && linkTransportState.discoveredPeers.isNotEmpty()) {
        items(
            count = linkTransportState.discoveredPeers.take(4).size,
            key = { idx -> "wear_link_peer_${linkTransportState.discoveredPeers[idx].id}" }
        ) { idx ->
            val discovered = linkTransportState.discoveredPeers[idx]
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConnectPeer(discovered)
                    onFeedback("Connecting ${discovered.name}")
                },
                shape = RoundedCornerShape(16.dp),
                color = WearConsolePalette.CardBg,
                border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wear_link_peer_${discovered.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = discovered.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = discovered.transport.badgeTag,
                        style = WearConsolePalette.MonoStyle,
                        fontSize = 10.sp,
                        color = WearConsolePalette.SignalCyan
                    )
                }
            }
        }
    }

    item(key = "wear_link_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            WearPhoneLinkCategory.entries.forEach { cat ->
                val selected = filter == cat
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectFilter(cat)
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = if (selected) WearConsolePalette.SignalCyan else WearConsolePalette.CardBg,
                    border = BorderStroke(1.dp, if (selected) WearConsolePalette.SignalCyan else WearConsolePalette.CardBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wear_link_filter_${cat.id}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) WearConsolePalette.ObsidianBg else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (filter == WearPhoneLinkCategory.ALL) {
        item(key = "wear_link_quick_toggles") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WearLinkSectionHeader("QUICK TOGGLES", Icons.Filled.Wifi, WearConsolePalette.SignalCyan)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WearLinkToggleButton(
                        label = if (qt.wifiEnabled) "Wi-Fi: ON" else "Wi-Fi",
                        icon = if (qt.wifiEnabled) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        active = qt.wifiEnabled,
                        accent = WearConsolePalette.SignalCyan,
                        onClick = { onToggleQuickSetting("wifi", !qt.wifiEnabled) },
                        testTag = "wear_qt_wifi",
                        modifier = Modifier.weight(1f)
                    )
                    WearLinkToggleButton(
                        label = if (qt.bluetoothEnabled) "BT: ON" else "BT",
                        icon = if (qt.bluetoothEnabled) Icons.Filled.Bluetooth else Icons.Filled.BluetoothDisabled,
                        active = qt.bluetoothEnabled,
                        accent = WearConsolePalette.SignalCyan,
                        onClick = { onToggleQuickSetting("bt", !qt.bluetoothEnabled) },
                        testTag = "wear_qt_bt",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WearLinkToggleButton(
                        label = if (qt.mobileDataEnabled) "Data: ON" else "Data",
                        icon = Icons.Filled.SignalCellularAlt,
                        active = qt.mobileDataEnabled,
                        accent = WearConsolePalette.MeshEmerald,
                        onClick = { onToggleQuickSetting("mobile_data", !qt.mobileDataEnabled) },
                        testTag = "wear_qt_data",
                        modifier = Modifier.weight(1f)
                    )
                    WearLinkToggleButton(
                        label = if (qt.flashlightEnabled) "Flash: ON" else "Flash",
                        icon = if (qt.flashlightEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        active = qt.flashlightEnabled,
                        accent = WearConsolePalette.TelemetryAmber,
                        onClick = { onToggleQuickSetting("flashlight", !qt.flashlightEnabled) },
                        testTag = "wear_qt_flash",
                        modifier = Modifier.weight(1f)
                    )
                }
                WearLinkToggleButton(
                    label = if (qt.tetherEnabled) "Hotspot Tether: ON" else "Hotspot Tether: OFF",
                    icon = if (qt.tetherEnabled) Icons.Filled.WifiTethering else Icons.Filled.WifiTetheringOff,
                    active = qt.tetherEnabled,
                    accent = WearConsolePalette.MeshEmerald,
                    onClick = { onToggleQuickSetting("tether", !qt.tetherEnabled) },
                    testTag = "wear_qt_tether",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (filter == WearPhoneLinkCategory.ALL || filter == WearPhoneLinkCategory.SOUND) {
        item(key = "wear_link_sound_header") {
            WearLinkSectionHeader("SOUND & MEDIA", Icons.AutoMirrored.Filled.VolumeUp, WearConsolePalette.TelemetryAmber)
        }
        item(key = "wear_link_now_playing") {
            val media = sm.activeMedia
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WearConsolePalette.CardBg,
                border = BorderStroke(1.dp, WearConsolePalette.TelemetryAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("wear_link_media_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = WearConsolePalette.TelemetryAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (media.title.isNotBlank()) media.title else "No Active Media",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (media.artist.isNotBlank()) {
                        Text(
                            text = media.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9BA8B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WearCircleIconButton(
                            icon = Icons.Filled.SkipPrevious,
                            label = "Previous track",
                            onClick = { onMediaAction("previous") },
                            testTag = "wear_link_media_prev"
                        )
                        Surface(
                            onClick = { onMediaAction(if (media.isPlaying) "pause" else "play") },
                            shape = CircleShape,
                            color = WearConsolePalette.TelemetryAmber,
                            modifier = Modifier.size(48.dp).testTag("wear_link_media_playpause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (media.isPlaying) "Pause" else "Play",
                                    tint = WearConsolePalette.ObsidianBg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        WearCircleIconButton(
                            icon = Icons.Filled.SkipNext,
                            label = "Next track",
                            onClick = { onMediaAction("next") },
                            testTag = "wear_link_media_next"
                        )
                    }
                }
            }
        }

        val streams = listOf(
            VolumeStreamType.MEDIA,
            VolumeStreamType.RING,
            VolumeStreamType.NOTIFICATION,
            VolumeStreamType.ALARM
        )
        items(count = streams.size, key = { idx -> "wear_link_vol_${streams[idx].name}" }) { idx ->
            val stream = streams[idx]
            val vs = sm.volumes[stream]
            val max = (vs?.max ?: 15).coerceAtLeast(1)
            val cur = (vs?.current ?: 0).coerceIn(0, max)
            WearLinkStepper(
                title = "${stream.label} Vol",
                valueLabel = "$cur/$max",
                progress = cur.toFloat() / max.toFloat(),
                accent = WearConsolePalette.SignalCyan,
                onMinus = { onSetVolume(stream, (cur - 1).coerceAtLeast(vs?.min ?: 0)) },
                onPlus = { onSetVolume(stream, (cur + 1).coerceAtMost(max)) },
                testTagPrefix = "wear_link_vol_${stream.name.lowercase()}"
            )
        }

        item(key = "wear_link_ringer_dnd") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WearConsolePalette.CardBg,
                border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ringer & DND", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9BA8B8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RingerMode.entries.forEach { mode ->
                            val selected = sm.ringerMode == mode
                            val icon = when (mode) {
                                RingerMode.NORMAL -> Icons.AutoMirrored.Filled.VolumeUp
                                RingerMode.VIBRATE -> Icons.Filled.Vibration
                                RingerMode.SILENT -> Icons.AutoMirrored.Filled.VolumeOff
                            }
                            Surface(
                                onClick = {
                                    onSetRingerMode(mode)
                                    onFeedback("Ringer: ${mode.label}")
                                },
                                shape = RoundedCornerShape(99.dp),
                                color = if (selected) WearConsolePalette.MeshEmerald else WearConsolePalette.CardElevated,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wear_link_ringer_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(icon, contentDescription = mode.label, tint = if (selected) WearConsolePalette.ObsidianBg else Color.White, modifier = Modifier.size(16.dp))
                                    Text(mode.label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (selected) WearConsolePalette.ObsidianBg else Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                    val nextDnd = when (sm.dndMode) {
                        DndMode.OFF -> DndMode.PRIORITY
                        DndMode.PRIORITY -> DndMode.ALARMS
                        DndMode.ALARMS -> DndMode.SILENCE
                        DndMode.SILENCE -> DndMode.OFF
                    }
                    val dndActive = sm.dndMode != DndMode.OFF
                    Surface(
                        onClick = {
                            onSetDndMode(nextDnd)
                            onFeedback("DND: ${nextDnd.label}")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (dndActive) WearConsolePalette.AlertCoral.copy(alpha = 0.25f) else WearConsolePalette.CardElevated,
                        border = BorderStroke(1.dp, if (dndActive) WearConsolePalette.AlertCoral else WearConsolePalette.CardBorder),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_link_dnd_cycle_btn")
                    ) {
                        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Icon(Icons.Filled.DoNotDisturbOn, contentDescription = null, tint = if (dndActive) WearConsolePalette.AlertCoral else Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DND: ${sm.dndMode.label}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (filter == WearPhoneLinkCategory.ALL || filter == WearPhoneLinkCategory.DISPLAY) {
        item(key = "wear_link_display_header") {
            WearLinkSectionHeader("DISPLAY", Icons.Filled.WbSunny, WearConsolePalette.SignalCyan)
        }
        item(key = "wear_link_brightness") {
            val pct = ((disp.brightness / 255f) * 100f).roundToInt().coerceIn(0, 100)
            WearLinkStepper(
                title = if (disp.autoBrightness) "Brightness (Auto)" else "Brightness",
                valueLabel = "$pct%",
                progress = disp.brightness.coerceIn(0, 255) / 255f,
                accent = WearConsolePalette.TelemetryAmber,
                onMinus = { onSetBrightness((disp.brightness - 26).coerceIn(1, 255)) },
                onPlus = { onSetBrightness((disp.brightness + 26).coerceIn(1, 255)) },
                testTagPrefix = "wear_link_brightness"
            )
        }
        item(key = "wear_link_display_row1") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WearLinkToggleButton(
                    label = if (disp.autoBrightness) "Auto Bri: ON" else "Auto Bri",
                    icon = Icons.Filled.BrightnessHigh,
                    active = disp.autoBrightness,
                    accent = WearConsolePalette.TelemetryAmber,
                    onClick = { onSetAutoBrightness(!disp.autoBrightness) },
                    testTag = "wear_link_auto_brightness",
                    modifier = Modifier.weight(1f)
                )
                val nextDark = when (disp.darkMode) {
                    DarkModeState.YES -> DarkModeState.NO
                    DarkModeState.NO -> DarkModeState.AUTO
                    DarkModeState.AUTO -> DarkModeState.YES
                }
                WearLinkToggleButton(
                    label = "Theme: ${disp.darkMode.label}",
                    icon = Icons.Filled.DarkMode,
                    active = disp.darkMode == DarkModeState.YES,
                    accent = WearConsolePalette.SignalCyan,
                    onClick = { onSetDarkMode(nextDark) },
                    testTag = "wear_link_dark_mode",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "wear_link_display_row2") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WearLinkToggleButton(
                    label = if (disp.nightLightEnabled) "Night: ON" else "Night Light",
                    icon = Icons.Filled.Bedtime,
                    active = disp.nightLightEnabled,
                    accent = WearConsolePalette.TelemetryAmber,
                    onClick = { onSetNightLight(!disp.nightLightEnabled) },
                    testTag = "wear_link_night_light",
                    modifier = Modifier.weight(1f)
                )
                WearLinkToggleButton(
                    label = if (disp.autoRotation) "Rotate: ON" else "Rotate: Lock",
                    icon = if (disp.autoRotation) Icons.Filled.ScreenRotation else Icons.Filled.ScreenLockRotation,
                    active = disp.autoRotation,
                    accent = WearConsolePalette.MeshEmerald,
                    onClick = { onSetAutoRotation(!disp.autoRotation) },
                    testTag = "wear_link_auto_rotate",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "wear_link_display_row3") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WearLinkToggleButton(
                    label = if (disp.extraDimEnabled) "Extra Dim" else "Dim: OFF",
                    icon = Icons.Filled.BrightnessLow,
                    active = disp.extraDimEnabled,
                    accent = WearConsolePalette.SignalCyan,
                    onClick = { onSetExtraDim(!disp.extraDimEnabled) },
                    testTag = "wear_link_extra_dim",
                    modifier = Modifier.weight(1f)
                )
                WearLinkToggleButton(
                    label = if (disp.keepScreenAwake) "Keep Awake" else "Sleep: Auto",
                    icon = Icons.Filled.WbSunny,
                    active = disp.keepScreenAwake,
                    accent = WearConsolePalette.MeshEmerald,
                    onClick = { onSetKeepScreenAwake(!disp.keepScreenAwake) },
                    testTag = "wear_link_keep_awake",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "wear_link_display_row4") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WearLinkToggleButton(
                    label = if (disp.isScreenAwake) "Sleep Now" else "Wake Phone",
                    icon = Icons.Filled.PhoneAndroid,
                    active = !disp.isScreenAwake,
                    accent = WearConsolePalette.AlertCoral,
                    onClick = { onSetScreenAwake(!disp.isScreenAwake) },
                    testTag = "wear_link_screen_power",
                    modifier = Modifier.weight(1f)
                )
                if (disp.aodSupported) {
                    WearLinkToggleButton(
                        label = if (disp.aodEnabled) "AOD: ON" else "AOD: OFF",
                        icon = Icons.Filled.Watch,
                        active = disp.aodEnabled,
                        accent = WearConsolePalette.SignalCyan,
                        onClick = { onSetAod(!disp.aodEnabled) },
                        testTag = "wear_link_aod",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (filter == WearPhoneLinkCategory.ALL || filter == WearPhoneLinkCategory.POWER) {
        item(key = "wear_link_power_header") {
            WearLinkSectionHeader("POWER & SYSTEM", Icons.Filled.Bolt, WearConsolePalette.MeshEmerald)
        }
        item(key = "wear_link_battery_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WearConsolePalette.CardBg,
                border = BorderStroke(1.dp, WearConsolePalette.MeshEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("wear_link_battery_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                tint = if (pwr.batteryPercent in 0..20) WearConsolePalette.AlertCoral else WearConsolePalette.MeshEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (pwr.batteryPercent >= 0) "${pwr.batteryPercent}%" else "—%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = buildString {
                                append(if (pwr.isCharging) "Charging (${pwr.chargingSource})" else pwr.chargingSource)
                                pwr.batteryTempC?.let { append(" · ${String.format(java.util.Locale.US, "%.1f", it)}°C") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9BA8B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (pwr.estimatedBatteryDuration.isNotBlank() && pwr.estimatedBatteryDuration != "Unavailable") {
                        Text(
                            text = "Est: ${pwr.estimatedBatteryDuration}",
                            style = WearConsolePalette.MonoStyle,
                            fontSize = 10.sp,
                            color = WearConsolePalette.SignalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { onSetBatterySaver(!pwr.batterySaverEnabled) },
                        shape = RoundedCornerShape(99.dp),
                        color = if (pwr.batterySaverEnabled) WearConsolePalette.TelemetryAmber else WearConsolePalette.CardElevated,
                        border = BorderStroke(1.dp, if (pwr.batterySaverEnabled) WearConsolePalette.TelemetryAmber else WearConsolePalette.CardBorder),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wear_link_battery_saver_btn")
                    ) {
                        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Icon(Icons.Filled.BatterySaver, contentDescription = null, tint = if (pwr.batterySaverEnabled) WearConsolePalette.ObsidianBg else WearConsolePalette.TelemetryAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (pwr.batterySaverEnabled) "Battery Saver: ON" else "Battery Saver: OFF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pwr.batterySaverEnabled) WearConsolePalette.ObsidianBg else Color.White
                            )
                        }
                    }
                }
            }
        }
        item(key = "wear_link_sys_metrics") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WearConsolePalette.CardBg,
                border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                modifier = Modifier.fillMaxWidth().testTag("wear_link_system_metrics")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = WearConsolePalette.SignalCyan, modifier = Modifier.size(15.dp))
                        Text("System Health", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Text(
                        text = "RAM: ${formatWearBytesGb(pwr.ramUsedBytes)} / ${formatWearBytesGb(pwr.ramTotalBytes)}",
                        style = WearConsolePalette.MonoStyle,
                        fontSize = 10.sp,
                        color = Color(0xFF9BA8B8)
                    )
                    Text(
                        text = "Storage: ${formatWearBytesGb(pwr.storageUsedBytes)} / ${formatWearBytesGb(pwr.storageTotalBytes)}",
                        style = WearConsolePalette.MonoStyle,
                        fontSize = 10.sp,
                        color = Color(0xFF9BA8B8)
                    )
                }
            }
        }
    }
}

@Composable
private fun WearLinkSectionHeader(title: String, icon: ImageVector, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(text = title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
    }
}

@Composable
private fun WearLinkStepper(
    title: String,
    valueLabel: String,
    progress: Float,
    accent: Color,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    testTagPrefix: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                Text(valueLabel, style = WearConsolePalette.MonoStyle, fontSize = 10.sp, color = accent)
            }
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)).background(Color(0xFF282B34))) {
                Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(accent))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onMinus,
                    shape = RoundedCornerShape(99.dp),
                    color = WearConsolePalette.CardElevated,
                    border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("${testTagPrefix}_minus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease $title", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = onPlus,
                    shape = RoundedCornerShape(99.dp),
                    color = accent.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("${testTagPrefix}_plus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase $title", tint = accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WearLinkToggleButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (active) accent.copy(alpha = 0.22f) else WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, if (active) accent else WearConsolePalette.CardBorder),
        modifier = modifier.heightIn(min = 48.dp).testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (active) accent else Color(0xFF9BA8B8), modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
