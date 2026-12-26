package com.example.ui.wear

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
import com.example.ui.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.Bedtime
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.BrightnessLow
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.DoNotDisturbOn
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.NotificationsActive
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.Remove
import com.example.ui.icons.filled.ScreenLockRotation
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Vibration
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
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
import androidx.compose.ui.text.style.TextAlign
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
import com.example.core.model.AdbConnectionState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlin.math.roundToInt

enum class WearPhoneLinkFilter(val id: String, val label: String) {
    ALL("all", "All"),
    SOUND("sound", "Sound"),
    DISPLAY("display", "Display"),
    POWER("power", "Power")
}

/**
 * Adds the phone-control Link UI directly into the Wear OS [LazyColumn] so rotating the
 * bezel or crown smoothly scrolls across connection, Sound & Media, Display, and Power controls.
 */
fun LazyListScope.wearPhoneLinkItems(
    filter: WearPhoneLinkFilter,
    onSelectFilter: (WearPhoneLinkFilter) -> Unit,
    deviceLinkState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    adbState: AdbConnectionState,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onAutoConnectLink: () -> Unit,
    onStopScanLinkPeers: () -> Unit = {},
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit,
    onRefreshAllLink: () -> Unit,
    onSetLinkVolume: (VolumeStreamType, Int) -> Unit,
    onSetLinkRingerMode: (RingerMode) -> Unit,
    onSetLinkDndMode: (DndMode) -> Unit,
    onLinkMediaAction: (String) -> Unit,
    onToggleLinkFindDevice: () -> Unit,
    onSetLinkBrightness: (Int) -> Unit,
    onSetLinkAutoBrightness: (Boolean) -> Unit,
    onSetLinkDarkMode: (DarkModeState) -> Unit,
    onSetLinkNightLight: (Boolean) -> Unit,
    onSetLinkAutoRotation: (Boolean) -> Unit,
    onSetLinkExtraDim: (Boolean) -> Unit,
    onSetLinkKeepScreenAwake: (Boolean) -> Unit,
    onSetLinkScreenAwake: (Boolean) -> Unit,
    onSetLinkAod: (Boolean) -> Unit,
    onSetLinkBatterySaver: (Boolean) -> Unit
) {
    val isLinked = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
    val isScanning = linkTransportState.isScanning || linkTransportState.status == TransportLinkStatus.DISCOVERING
    val peer = linkTransportState.connectedPeer
    val sm = deviceLinkState.soundMedia
    val disp = deviceLinkState.display
    val pwr = deviceLinkState.powerSystem

    // 1. Phone Connection Card + Ring Phone / Refresh
    item(key = "wear_link_conn_card") {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(
                1.dp,
                if (isLinked) MeshEmerald.copy(alpha = 0.65f) else TelemetryAmber.copy(alpha = 0.55f)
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
                    Icon(
                        imageVector = if (peer?.transport?.id == "wear") Icons.Filled.Watch else Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = if (isLinked) MeshEmerald else TelemetryAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                peer != null -> peer.name
                                adbState == AdbConnectionState.CONNECTED -> "ADB Phone"
                                else -> "Link Phone"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                deviceLinkState.isPartialSync -> "${peer?.transport?.badgeTag ?: "LINK"} • Partial sync"
                                deviceLinkState.lastError != null && isLinked -> "${peer?.transport?.badgeTag ?: "LINK"} • Sync error"
                                peer != null -> "${peer.transport.badgeTag} • Connected"
                                adbState == AdbConnectionState.CONNECTED -> "ADB • Connected"
                                isScanning -> "Searching devices…"
                                else -> "Turn bezel to scroll"
                            },
                            style = MonoTextStyle,
                            fontSize = 10.sp,
                            color = when {
                                deviceLinkState.isPartialSync -> TelemetryAmber
                                deviceLinkState.lastError != null && isLinked -> AlertCoral
                                isLinked -> MeshEmerald
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            if (isLinked) {
                                onRefreshAllLink()
                                onFeedback("Refreshing phone")
                            } else {
                                onAutoConnectLink()
                                onFeedback("Linking phone…")
                            }
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (isLinked) SignalCyan.copy(alpha = 0.2f) else MeshEmerald,
                        border = BorderStroke(1.dp, if (isLinked) SignalCyan else MeshEmerald),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_link_refresh_connect_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = if (isLinked) SignalCyan else ObsidianBg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isLinked) {
                                    if (deviceLinkState.isRefreshing) "Syncing" else "Sync"
                                } else {
                                    "Connect"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLinked) SignalCyan else ObsidianBg,
                                maxLines = 1
                            )
                        }
                    }

                    if (!isLinked && isScanning) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStopScanLinkPeers()
                                onFeedback("Search stopped")
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = AlertCoral.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, AlertCoral),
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
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = null,
                                    tint = AlertCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Stop",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (isLinked) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleLinkFindDevice()
                                onFeedback(if (sm.isFindingDevice) "Stopped ring" else "Ringing phone")
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = if (sm.isFindingDevice) AlertCoral else Color(0xFF252830),
                            border = BorderStroke(
                                1.dp,
                                if (sm.isFindingDevice) AlertCoral else TelemetryAmber.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_link_ring_phone_btn")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (sm.isFindingDevice) Icons.Filled.Stop else Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (sm.isFindingDevice) Color.White else TelemetryAmber,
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
    }

    // If not linked yet, show quick discovered Link peers (Wear Data Layer / Nearby / LAN / Tailscale)
    if (!isLinked && linkTransportState.discoveredPeers.isNotEmpty()) {
        items(
            count = linkTransportState.discoveredPeers.take(4).size,
            key = { idx -> "wear_link_peer_${linkTransportState.discoveredPeers[idx].id}" }
        ) { idx ->
            val discovered = linkTransportState.discoveredPeers[idx]
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConnectLinkPeer(discovered)
                    onFeedback("Connecting ${discovered.name}")
                },
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1C1E23),
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wear_link_peer_btn_${discovered.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = SignalCyan
                    )
                }
            }
        }
    }

    // Category filter bar (All / Sound / Display / Power)
    item(key = "wear_link_filter_bar") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            WearPhoneLinkFilter.entries.forEach { cat ->
                val selected = filter == cat
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectFilter(cat)
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = if (selected) SignalCyan else Color(0xFF1C1E23),
                    border = BorderStroke(1.dp, if (selected) SignalCyan else Color(0xFF363943)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wear_link_filter_${cat.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) ObsidianBg else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // --- SOUND & MEDIA ---
    if (filter == WearPhoneLinkFilter.ALL || filter == WearPhoneLinkFilter.SOUND) {
        item(key = "wear_link_sec_sound") {
            WearLinkSectionTitle("SOUND & MEDIA", Icons.AutoMirrored.Filled.VolumeUp, TelemetryAmber)
        }

        // Now Playing on Phone
        item(key = "wear_link_now_playing") {
            val media = sm.activeMedia
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF17181C),
                border = BorderStroke(1.dp, TelemetryAmber.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wear_link_media_card")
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
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = TelemetryAmber, modifier = Modifier.size(16.dp))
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        WearLinkIconCircle(
                            icon = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLinkMediaAction("previous")
                            },
                            testTag = "wear_link_media_prev"
                        )
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLinkMediaAction(if (media.isPlaying) "pause" else "play")
                            },
                            shape = CircleShape,
                            color = TelemetryAmber,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("wear_link_media_playpause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (media.isPlaying) "Pause" else "Play",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        WearLinkIconCircle(
                            icon = Icons.Filled.SkipNext,
                            contentDescription = "Next track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLinkMediaAction("next")
                            },
                            testTag = "wear_link_media_next"
                        )
                    }
                }
            }
        }

        // Volume Steppers (Media, Ring, Notification, Alarm)
        val streams = listOf(
            VolumeStreamType.MEDIA,
            VolumeStreamType.RING,
            VolumeStreamType.NOTIFICATION,
            VolumeStreamType.ALARM
        )
        items(
            count = streams.size,
            key = { idx -> "wear_link_vol_${streams[idx].name}" }
        ) { idx ->
            val stream = streams[idx]
            val vs = sm.volumes[stream]
            val max = (vs?.max ?: 15).coerceAtLeast(1)
            val cur = (vs?.current ?: 0).coerceIn(0, max)
            WearLinkStepperCard(
                title = "${stream.label} Vol",
                valueLabel = "$cur/$max",
                progress = cur.toFloat() / max.toFloat(),
                accent = SignalCyan,
                onMinus = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetLinkVolume(stream, (cur - 1).coerceAtLeast(vs?.min ?: 0))
                },
                onPlus = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetLinkVolume(stream, (cur + 1).coerceAtMost(max))
                },
                testTagPrefix = "wear_link_vol_${stream.name.lowercase()}"
            )
        }

        // Ringer Mode + DND
        item(key = "wear_link_ringer_dnd") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF17181C),
                border = BorderStroke(1.dp, Color(0xFF32353E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Ringer & DND",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RingerMode.entries.forEach { mode ->
                            val selected = sm.ringerMode == mode
                            val icon = when (mode) {
                                RingerMode.NORMAL -> Icons.AutoMirrored.Filled.VolumeUp
                                RingerMode.VIBRATE -> Icons.Filled.Vibration
                                RingerMode.SILENT -> Icons.Filled.VolumeOff
                            }
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetLinkRingerMode(mode)
                                    onFeedback("Ringer: ${mode.label}")
                                },
                                shape = RoundedCornerShape(99.dp),
                                color = if (selected) MeshEmerald else Color(0xFF252830),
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
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.label,
                                        tint = if (selected) ObsidianBg else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) ObsidianBg else Color.White,
                                        maxLines = 1
                                    )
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
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLinkDndMode(nextDnd)
                            onFeedback("DND: ${nextDnd.label}")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (dndActive) AlertCoral.copy(alpha = 0.25f) else Color(0xFF252830),
                        border = BorderStroke(1.dp, if (dndActive) AlertCoral else Color(0xFF3E424D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wear_link_dnd_cycle_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoNotDisturbOn,
                                contentDescription = null,
                                tint = if (dndActive) AlertCoral else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "DND: ${sm.dndMode.label}",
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

    // --- DISPLAY ---
    if (filter == WearPhoneLinkFilter.ALL || filter == WearPhoneLinkFilter.DISPLAY) {
        item(key = "wear_link_sec_display") {
            WearLinkSectionTitle("DISPLAY", Icons.Filled.WbSunny, SignalCyan)
        }

        item(key = "wear_link_brightness") {
            val pct = ((disp.brightness / 255f) * 100f).roundToInt().coerceIn(0, 100)
            WearLinkStepperCard(
                title = if (disp.autoBrightness) "Brightness (Auto)" else "Brightness",
                valueLabel = "$pct%",
                progress = disp.brightness.coerceIn(0, 255) / 255f,
                accent = TelemetryAmber,
                onMinus = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetLinkBrightness((disp.brightness - 26).coerceIn(1, 255))
                },
                onPlus = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetLinkBrightness((disp.brightness + 26).coerceIn(1, 255))
                },
                testTagPrefix = "wear_link_brightness"
            )
        }

        item(key = "wear_link_display_toggles_1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearLinkToggleChip(
                    label = if (disp.autoBrightness) "Auto Bri: ON" else "Auto Bri",
                    icon = Icons.Filled.BrightnessHigh,
                    active = disp.autoBrightness,
                    accent = TelemetryAmber,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkAutoBrightness(!disp.autoBrightness)
                    },
                    testTag = "wear_link_auto_brightness",
                    modifier = Modifier.weight(1f)
                )
                val nextDark = when (disp.darkMode) {
                    DarkModeState.YES -> DarkModeState.NO
                    DarkModeState.NO -> DarkModeState.AUTO
                    DarkModeState.AUTO -> DarkModeState.YES
                }
                WearLinkToggleChip(
                    label = "Theme: ${disp.darkMode.label}",
                    icon = Icons.Filled.DarkMode,
                    active = disp.darkMode == DarkModeState.YES,
                    accent = SignalCyan,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkDarkMode(nextDark)
                        onFeedback("Theme: ${nextDark.label}")
                    },
                    testTag = "wear_link_dark_mode",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "wear_link_display_toggles_2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearLinkToggleChip(
                    label = if (disp.nightLightEnabled) "Night: ON" else "Night Light",
                    icon = Icons.Filled.Bedtime,
                    active = disp.nightLightEnabled,
                    accent = TelemetryAmber,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkNightLight(!disp.nightLightEnabled)
                    },
                    testTag = "wear_link_night_light",
                    modifier = Modifier.weight(1f)
                )
                WearLinkToggleChip(
                    label = if (disp.autoRotation) "Rotate: ON" else "Rotate: Lock",
                    icon = if (disp.autoRotation) Icons.Filled.ScreenRotation else Icons.Filled.ScreenLockRotation,
                    active = disp.autoRotation,
                    accent = MeshEmerald,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkAutoRotation(!disp.autoRotation)
                    },
                    testTag = "wear_link_auto_rotate",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "wear_link_display_toggles_3") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearLinkToggleChip(
                    label = if (disp.extraDimEnabled) "Extra Dim" else "Dim: OFF",
                    icon = Icons.Filled.BrightnessLow,
                    active = disp.extraDimEnabled,
                    accent = SignalCyan,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkExtraDim(!disp.extraDimEnabled)
                    },
                    testTag = "wear_link_extra_dim",
                    modifier = Modifier.weight(1f)
                )
                WearLinkToggleChip(
                    label = if (disp.keepScreenAwake) "Keep Awake" else "Sleep: Auto",
                    icon = Icons.Filled.WbSunny,
                    active = disp.keepScreenAwake,
                    accent = MeshEmerald,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetLinkKeepScreenAwake(!disp.keepScreenAwake)
                    },
                    testTag = "wear_link_keep_awake",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "wear_link_display_wake_aod") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WearLinkToggleChip(
                    label = if (disp.isScreenAwake) "Sleep Now" else "Wake Phone",
                    icon = Icons.Filled.PhoneAndroid,
                    active = !disp.isScreenAwake,
                    accent = AlertCoral,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val wake = !disp.isScreenAwake
                        onSetLinkScreenAwake(wake)
                        onFeedback(if (wake) "Woke phone" else "Slept phone")
                    },
                    testTag = "wear_link_screen_power",
                    modifier = Modifier.weight(1f)
                )
                if (disp.aodSupported) {
                    WearLinkToggleChip(
                        label = if (disp.aodEnabled) "AOD: ON" else "AOD: OFF",
                        icon = Icons.Filled.Watch,
                        active = disp.aodEnabled,
                        accent = SignalCyan,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLinkAod(!disp.aodEnabled)
                        },
                        testTag = "wear_link_aod",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // --- POWER & SYSTEM ---
    if (filter == WearPhoneLinkFilter.ALL || filter == WearPhoneLinkFilter.POWER) {
        item(key = "wear_link_sec_power") {
            WearLinkSectionTitle("POWER & SYSTEM", Icons.Filled.Bolt, MeshEmerald)
        }

        item(key = "wear_link_battery_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF17181C),
                border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wear_link_battery_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isNoBatteryPower = pwr.batteryPercent < 0 && pwr.chargingSource.equals("AC Power", ignoreCase = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                tint = if (!isNoBatteryPower && pwr.batteryPercent in 0..20) AlertCoral else MeshEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    isNoBatteryPower -> "AC Power"
                                    pwr.batteryPercent >= 0 -> "${pwr.batteryPercent}%"
                                    else -> "—%"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        if (!isNoBatteryPower) {
                            Text(
                                text = buildString {
                                    append(if (pwr.isCharging) "Charging (${pwr.chargingSource})" else pwr.chargingSource)
                                    pwr.batteryTempC?.let { append(" · ${"%.1f".format(it)}°C") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isNoBatteryPower && pwr.estimatedBatteryDuration.isNotBlank() && pwr.estimatedBatteryDuration != "Unavailable") {
                        Text(
                            text = "Est: ${pwr.estimatedBatteryDuration}",
                            style = MonoTextStyle,
                            fontSize = 10.sp,
                            color = SignalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLinkBatterySaver(!pwr.batterySaverEnabled)
                            onFeedback(if (!pwr.batterySaverEnabled) "Battery Saver ON" else "Battery Saver OFF")
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (pwr.batterySaverEnabled) TelemetryAmber else Color(0xFF252830),
                        border = BorderStroke(1.dp, if (pwr.batterySaverEnabled) TelemetryAmber else Color(0xFF3E424D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wear_link_battery_saver_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatterySaver,
                                contentDescription = null,
                                tint = if (pwr.batterySaverEnabled) ObsidianBg else TelemetryAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (pwr.batterySaverEnabled) "Battery Saver: ON" else "Battery Saver: OFF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pwr.batterySaverEnabled) ObsidianBg else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item(key = "wear_link_sys_metrics") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF17181C),
                border = BorderStroke(1.dp, Color(0xFF32353E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wear_link_system_metrics")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(15.dp))
                        Text(
                            text = "System Health",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "RAM: ${formatWearBytesGb(pwr.ramUsedBytes)} / ${formatWearBytesGb(pwr.ramTotalBytes)}",
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "Storage: ${formatWearBytesGb(pwr.storageUsedBytes)} / ${formatWearBytesGb(pwr.storageTotalBytes)}",
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = buildString {
                            append("Thermal: ${pwr.thermalStatus.label}")
                            pwr.cpuTempC?.let { append(" · CPU ${"%.0f".format(it)}°C") }
                        },
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WearLinkSectionTitle(
    title: String,
    icon: ImageVector,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun WearLinkStepperCard(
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
        color = Color(0xFF17181C),
        border = BorderStroke(1.dp, Color(0xFF32353E)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WearLinkIconCircle(
                icon = Icons.Filled.Remove,
                contentDescription = "Decrease $title",
                onClick = onMinus,
                testTag = "${testTagPrefix}_minus"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = valueLabel,
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0xFF2E313B))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .background(accent)
                    )
                }
            }
            WearLinkIconCircle(
                icon = Icons.Filled.Add,
                contentDescription = "Increase $title",
                onClick = onPlus,
                testTag = "${testTagPrefix}_plus"
            )
        }
    }
}

@Composable
private fun WearLinkIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xFF252830),
        border = BorderStroke(1.dp, Color(0xFF3E424D)),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun WearLinkToggleChip(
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
        color = if (active) accent.copy(alpha = 0.22f) else Color(0xFF17181C),
        border = BorderStroke(1.dp, if (active) accent else Color(0xFF32353E)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun formatWearBytesGb(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 10.0) "${"%.0f".format(gb)}G" else "${"%.1f".format(gb)}G"
}
