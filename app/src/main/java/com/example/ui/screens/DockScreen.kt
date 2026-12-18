package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.AddDeviceDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.PairWirelessAdbDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber

@Composable
fun DockScreen(
    uiState: DockUiState,
    savedDevices: List<TargetDeviceEntity>,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    adbLastError: String?,
    streamTelemetry: StreamTelemetry,
    isMdnsScanning: Boolean,
    discoveredServices: List<DiscoveredAdbService>,
    dirtyDisplaySession: Boolean,
    autoRestoreDisplayOnEnd: Boolean,
    isTv: Boolean = false,
    onSelectMode: (RemoteMode) -> Unit,
    onSetAutoRestoreDisplayOnEnd: (Boolean) -> Unit,
    onOpenStream: () -> Unit,
    onToggleMdnsScan: () -> Unit,
    onPairDevice: (String, Int, String) -> Unit,
    onClearPairingFeedback: () -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onImportDiscovered: (DiscoveredAdbService) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectAdb: () -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onRunShellCommand: (String) -> Unit,
    onResetTargetDisplay: () -> Unit,
    onInstallSelfToTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var pairPrefillHost by remember { mutableStateOf("") }
    var pairPrefillPort by remember { mutableStateOf("") }
    var shellInput by remember { mutableStateOf("") }

    if (showAddDialog) {
        AddDeviceDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, host, adbPort, scrcpyPort ->
                onAddDevice(name, host, adbPort, scrcpyPort)
                showAddDialog = false
            }
        )
    }

    if (showPairDialog) {
        PairWirelessAdbDialog(
            initialHost = pairPrefillHost,
            initialPort = pairPrefillPort,
            isPairing = uiState.isPairing,
            statusMessage = uiState.pairingStatusMessage,
            pairingSucceeded = uiState.pairingSucceeded,
            onDismiss = {
                showPairDialog = false
                onClearPairingFeedback()
            },
            onPair = onPairDevice
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Atmospheric Control Deck Hero Card
        item {
            DockHeroBanner(
                uiState = uiState,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                isTv = isTv,
                streamTelemetry = streamTelemetry,
                onLaunchStream = onOpenStream
            )
        }

        // Recovery Journal Banner (Dock 0.2.0 Reset Mode)
        if (dirtyDisplaySession) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, TelemetryAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val snapSummary = uiState.preConnectDisplaySnapshot?.summaryLabel()
                            Text(
                                text = "RECOVERY JOURNAL ACTIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = TelemetryAmber
                            )
                            Text(
                                text = if (snapSummary != null) {
                                    "Display was modified. Tap Reset to restore pre-connect settings ($snapSummary)."
                                } else {
                                    "A virtual display session modified target settings. Tap Reset to restore defaults."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onResetTargetDisplay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TelemetryAmber,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier.testTag("recovery_reset_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Remote Modes (Dock / Mirror / Game / Reset Display / Audio / Camera)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = stringResource(R.string.section_remote_modes),
                    icon = Icons.Filled.DesktopWindows
                )
                val activeSnapshot = uiState.preConnectDisplaySnapshot
                    ?.takeIf { connectedEndpoint == null || it.endpoint == connectedEndpoint }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTile(
                        tileId = RemoteMode.VIRTUAL_DISPLAY.id,
                        title = RemoteMode.VIRTUAL_DISPLAY.title,
                        description = RemoteMode.VIRTUAL_DISPLAY.description,
                        icon = Icons.Filled.DesktopWindows,
                        accent = SignalCyan,
                        selected = uiState.streamConfig.mode == RemoteMode.VIRTUAL_DISPLAY,
                        onClick = { onSelectMode(RemoteMode.VIRTUAL_DISPLAY) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTile(
                        tileId = RemoteMode.MIRROR.id,
                        title = RemoteMode.MIRROR.title,
                        description = RemoteMode.MIRROR.description,
                        icon = Icons.Filled.Cast,
                        accent = MeshEmerald,
                        selected = uiState.streamConfig.mode == RemoteMode.MIRROR,
                        onClick = { onSelectMode(RemoteMode.MIRROR) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTile(
                        tileId = RemoteMode.GAME_MODE.id,
                        title = RemoteMode.GAME_MODE.title,
                        description = RemoteMode.GAME_MODE.description,
                        icon = Icons.Filled.SportsEsports,
                        accent = Color(0xFFA855F7),
                        selected = uiState.streamConfig.mode == RemoteMode.GAME_MODE,
                        onClick = { onSelectMode(RemoteMode.GAME_MODE) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTile(
                        tileId = "reset_display",
                        title = if (uiState.isResettingDisplay) "Resetting..." else "Reset Display",
                        description = if (activeSnapshot != null) {
                            "Restore pre-connect (${activeSnapshot.summaryLabel()})"
                        } else {
                            "Restore size, DPI, rotation & clear virtual display"
                        },
                        icon = Icons.Filled.RestartAlt,
                        accent = TelemetryAmber,
                        selected = dirtyDisplaySession || uiState.isResettingDisplay,
                        badgeLabel = when {
                            uiState.isResettingDisplay -> "RESETTING"
                            dirtyDisplaySession -> "RESTORE"
                            else -> null
                        },
                        onClick = onResetTargetDisplay,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTile(
                        tileId = RemoteMode.MIC_AUDIO.id,
                        title = RemoteMode.MIC_AUDIO.title,
                        description = RemoteMode.MIC_AUDIO.description,
                        icon = Icons.Filled.Mic,
                        accent = TelemetryAmber,
                        selected = uiState.streamConfig.mode == RemoteMode.MIC_AUDIO,
                        onClick = { onSelectMode(RemoteMode.MIC_AUDIO) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTile(
                        tileId = RemoteMode.REMOTE_CAM.id,
                        title = RemoteMode.REMOTE_CAM.title,
                        description = RemoteMode.REMOTE_CAM.description,
                        icon = Icons.Filled.Videocam,
                        accent = AlertCoral,
                        selected = uiState.streamConfig.mode == RemoteMode.REMOTE_CAM,
                        onClick = { onSelectMode(RemoteMode.REMOTE_CAM) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Wireless Debugging Pairing & ADB Target Manager
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_wireless_devices),
                    icon = Icons.Filled.DeveloperMode,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = onToggleMdnsScan,
                                modifier = Modifier.testTag("scan_mdns_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = stringResource(R.string.cd_scan_devices),
                                    tint = if (isMdnsScanning) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    pairPrefillHost = uiState.selectedDevice?.host ?: ""
                                    pairPrefillPort = ""
                                    showPairDialog = true
                                },
                                modifier = Modifier.testTag("open_pair_dialog_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Pin,
                                    contentDescription = "Pair Wireless Debugging with 6-digit code",
                                    tint = TelemetryAmber
                                )
                            }
                            IconButton(
                                onClick = { showAddDialog = true },
                                modifier = Modifier.testTag("add_device_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.cd_add_device),
                                    tint = SignalCyan
                                )
                            }
                        }
                    }
                )

                Spacer(Modifier.height(10.dp))

                // Quick Wireless Debugging Action Strip: Pair with Code + Scan mDNS + Add Target
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pairPrefillHost = uiState.selectedDevice?.host ?: ""
                            pairPrefillPort = ""
                            showPairDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TelemetryAmber,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier.testTag("pair_with_code_button")
                    ) {
                        Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pair Code (IP:Port)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onToggleMdnsScan,
                        modifier = Modifier.testTag("quick_scan_mdns_button")
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isMdnsScanning) stringResource(R.string.action_stop_scan) else stringResource(R.string.action_scan_mdns))
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("quick_add_device_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add IP")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // RSA Key Fingerprint & Connection Status Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VpnKey,
                            contentDescription = null,
                            tint = TelemetryAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "RSA ${uiState.adbKeyFingerprint.ifBlank { "Generating..." }}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val (adbLabel, adbDot) = when (adbState) {
                        AdbConnectionState.CONNECTED -> "ADB ONLINE" to MeshEmerald
                        AdbConnectionState.CONNECTING -> "TLS / HANDSHAKE" to TelemetryAmber
                        AdbConnectionState.AWAITING_AUTHORIZATION -> "APPROVE ON TARGET" to TelemetryAmber
                        AdbConnectionState.ERROR -> "ERROR" to AlertCoral
                        AdbConnectionState.DISCONNECTED -> "OFFLINE" to MaterialTheme.colorScheme.outline
                    }
                    TelemetryPill(label = adbLabel, dotColor = adbDot)
                }

                if (adbState == AdbConnectionState.AWAITING_AUTHORIZATION) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Check target Android device screen and tap 'Allow' on the Debugging RSA authorization prompt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!adbLastError.isNullOrBlank() && adbState == AdbConnectionState.ERROR) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = adbLastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertCoral
                    )
                }

                // Live Target Telemetry if connected
                AnimatedVisibility(visible = adbState == AdbConnectionState.CONNECTED) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = uiState.deviceTelemetry.model,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${connectedEndpoint ?: ""} • ${uiState.deviceTelemetry.androidVersion} • ${uiState.deviceTelemetry.resolution}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onDisconnectAdb,
                                        modifier = Modifier.testTag("disconnect_adb_button")
                                    ) {
                                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_disconnect))
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                val savedSnap = uiState.preConnectDisplaySnapshot
                                    ?.takeIf { connectedEndpoint == null || it.endpoint == connectedEndpoint }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Reset screen on disconnect",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (savedSnap != null) {
                                                "Saved pre-connect: ${savedSnap.summaryLabel()}"
                                            } else {
                                                "Restores size, DPI & virtual display when session ends"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = autoRestoreDisplayOnEnd,
                                        onCheckedChange = onSetAutoRestoreDisplayOnEnd,
                                        modifier = Modifier.testTag("dock_auto_restore_display_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                // Live mDNS Wireless Debugging Discoveries
                AnimatedVisibility(visible = isMdnsScanning || discoveredServices.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isMdnsScanning) "Scanning mDNS (_adb-tls-pairing / _adb-tls-connect)..." else "Discovered Wireless Debugging Targets",
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalCyan
                            )
                        }
                        if (discoveredServices.isEmpty()) {
                            Text(
                                text = "Open Developer Options -> Wireless debugging on your target phone. Tap 'Pair device with pairing code' to advertise a pairing port.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            discoveredServices.forEach { svc ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (svc.isPairingService) TelemetryAmber.copy(alpha = 0.5f)
                                        else SignalCyan.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = svc.serviceName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${svc.host}:${svc.port} • ${if (svc.isPairingService) "Pairing Port" else "Connect Port"}",
                                                style = MonoTextStyle,
                                                color = if (svc.isPairingService) TelemetryAmber else SignalCyan
                                            )
                                        }
                                        if (svc.isPairingService) {
                                            Button(
                                                onClick = {
                                                    pairPrefillHost = svc.host
                                                    pairPrefillPort = svc.port.toString()
                                                    showPairDialog = true
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = TelemetryAmber,
                                                    contentColor = ObsidianBg
                                                ),
                                                modifier = Modifier.testTag("pair_mdns_${svc.port}")
                                            ) {
                                                Text("Pair", fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = { onImportDiscovered(svc) },
                                                modifier = Modifier.testTag("import_mdns_${svc.port}")
                                            ) {
                                                Text("Save")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Saved Targets List
                if (savedDevices.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No Wireless ADB Targets Saved", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "1) Tap 'Pair Code (IP:Port)' with the 6-digit code from Android Wireless Debugging. 2) Tap 'Scan Wi-Fi ADB' or 'Add IP' with the main Wireless Debugging port and Connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedDevices.forEach { device ->
                            val isActive = connectedEndpoint == "${device.host}:${device.adbPort}"
                            SavedDeviceRow(
                                device = device,
                                isConnected = isActive,
                                onConnect = { onConnectDevice(device) },
                                onDelete = { onDeleteDevice(device.id) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Pure-Kotlin ADB Shell Console + Reset Mode Chip
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_adb_console),
                    icon = Icons.Filled.Terminal
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = onInstallSelfToTarget,
                        enabled = !uiState.isInstallingSelf,
                        label = {
                            Text(
                                if (uiState.isInstallingSelf) "Installing..." else "Install DockLink (Watch/TV)",
                                style = MonoTextStyle,
                                color = MeshEmerald
                            )
                        },
                        modifier = Modifier.testTag("chip_install_docklink")
                    )
                    AssistChip(
                        onClick = onLaunchSelfOnTarget,
                        label = { Text("Launch DockLink", style = MonoTextStyle, color = SignalCyan) },
                        modifier = Modifier.testTag("chip_launch_docklink")
                    )
                    AssistChip(
                        onClick = onResetTargetDisplay,
                        label = { Text("Reset Mode", style = MonoTextStyle, color = TelemetryAmber) },
                        modifier = Modifier.testTag("chip_reset_virt")
                    )
                    AssistChip(
                        onClick = { onRunShellCommand("wm size") },
                        label = { Text("wm size", style = MonoTextStyle) },
                        modifier = Modifier.testTag("chip_wm_size")
                    )
                    AssistChip(
                        onClick = { onRunShellCommand("dumpsys battery | grep level") },
                        label = { Text("battery", style = MonoTextStyle) },
                        modifier = Modifier.testTag("chip_battery")
                    )
                    AssistChip(
                        onClick = { onRunShellCommand("dumpsys display | grep mDisplayId") },
                        label = { Text("displays", style = MonoTextStyle) },
                        modifier = Modifier.testTag("chip_displays")
                    )
                }

                Spacer(Modifier.height(8.dp))

                Surface(
                    color = ObsidianBg,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        uiState.adbShellOutput.takeLast(8).forEach { line ->
                            Text(
                                text = line,
                                style = MonoTextStyle,
                                color = if (line.startsWith("$")) SignalCyan
                                else if (line.startsWith("error:") || line.startsWith("pair error:")) AlertCoral
                                else if (line.startsWith("Successfully paired")) MeshEmerald
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = shellInput,
                        onValueChange = { shellInput = it },
                        placeholder = { Text("adb shell command...", style = MonoTextStyle) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adb_shell_input")
                    )
                    Button(
                        onClick = {
                            onRunShellCommand(shellInput)
                            shellInput = ""
                        },
                        enabled = shellInput.isNotBlank() && adbState == AdbConnectionState.CONNECTED,
                        modifier = Modifier.testTag("adb_shell_run_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_send_command))
                    }
                }
            }
        }
    }
}

@Composable
private fun DockHeroBanner(
    uiState: DockUiState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    isTv: Boolean,
    streamTelemetry: StreamTelemetry,
    onLaunchStream: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_dock_hero_banner_1797562393701),
                contentDescription = stringResource(R.string.cd_hero_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.55f),
                                ObsidianBg.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DOCKLINK DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalCyan
                        )
                        Text(
                            text = stringResource(R.string.hero_subtitle),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                    TelemetryPill(
                        label = if (uiState.networkSnapshot.isTailscaleActive) "TAILSCALE" else "LAN ONLY",
                        dotColor = if (uiState.networkSnapshot.isTailscaleActive) MeshEmerald else TelemetryAmber
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryPill(
                        label = "LAN ${uiState.networkSnapshot.lanIp ?: "Offline"}",
                        dotColor = if (uiState.networkSnapshot.lanIp != null) SignalCyan else AlertCoral
                    )
                    if (uiState.networkSnapshot.tailscaleIp != null) {
                        TelemetryPill(
                            label = "TS ${uiState.networkSnapshot.tailscaleIp}",
                            dotColor = MeshEmerald
                        )
                    }
                    if (isTv) {
                        TelemetryPill(
                            label = "TV D-PAD",
                            dotColor = SignalCyan
                        )
                    }
                    if (uiState.networkSnapshot.dockBatteryPct >= 0) {
                        TelemetryPill(
                            label = "DOCK ${uiState.networkSnapshot.dockBatteryPct}% • ${"%.1f".format(uiState.networkSnapshot.dockTempC)}°C",
                            dotColor = TelemetryAmber
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Mode: ${uiState.streamConfig.mode.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = if (streamTelemetry.isStreaming) {
                                "${streamTelemetry.transportLabel} • ${"%.1f".format(streamTelemetry.fps)} fps"
                            } else if (adbState == AdbConnectionState.CONNECTED) {
                                "Ready on $connectedEndpoint (${uiState.streamConfig.width}x${uiState.streamConfig.height} @ ${uiState.streamConfig.maxFps}fps)"
                            } else {
                                "Pair with 6-digit code & connect wireless ADB to launch"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onLaunchStream,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier.testTag("hero_open_stream_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stream", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTile(
    tileId: String,
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    badgeLabel: String? = if (selected) "ACTIVE" else null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = spring(),
        label = "modeBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = spring(),
        label = "modeBg"
    )

    Surface(
        modifier = modifier
            .tvFocusHighlight(shape = MaterialTheme.shapes.large, focusColor = accent)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("mode_tile_$tileId"),
        shape = MaterialTheme.shapes.large,
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                if (!badgeLabel.isNullOrBlank()) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedDeviceRow(
    device: TargetDeviceEntity,
    isConnected: Boolean,
    onConnect: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (isConnected) MeshEmerald else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (device.isTailscale) {
                        Text(
                            text = "TAILSCALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshEmerald
                        )
                    }
                }
                Text(
                    text = "${device.host}:${device.adbPort} • scrcpy:${device.scrcpyPort}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = onConnect,
                    modifier = Modifier.testTag("connect_device_${device.id}")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isConnected) "Reconnect" else stringResource(R.string.action_connect))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_device),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
