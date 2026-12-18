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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
    isWebHubRunning: Boolean,
    isTv: Boolean = false,
    onSelectMode: (RemoteMode) -> Unit,
    onOpenStream: () -> Unit,
    onToggleMdnsScan: () -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onImportDiscovered: (DiscoveredAdbService) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectAdb: () -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onRunShellCommand: (String) -> Unit,
    onResetVirtualDisplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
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
                isWebHubRunning = isWebHubRunning,
                isTv = isTv,
                streamTelemetry = streamTelemetry,
                onLaunchStream = onOpenStream
            )
        }

        // 2. Remote Control Modes (Virt Display / Mirror / Mic / Cam)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = stringResource(R.string.section_remote_modes),
                    icon = Icons.Filled.DesktopWindows
                )
                val modes = RemoteMode.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModeTile(
                            mode = modes[0],
                            icon = Icons.Filled.DesktopWindows,
                            accent = SignalCyan,
                            selected = uiState.streamConfig.mode == modes[0],
                            onClick = { onSelectMode(modes[0]) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeTile(
                            mode = modes[1],
                            icon = Icons.Filled.Cast,
                            accent = MeshEmerald,
                            selected = uiState.streamConfig.mode == modes[1],
                            onClick = { onSelectMode(modes[1]) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModeTile(
                            mode = modes[2],
                            icon = Icons.Filled.Mic,
                            accent = TelemetryAmber,
                            selected = uiState.streamConfig.mode == modes[2],
                            onClick = { onSelectMode(modes[2]) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeTile(
                            mode = modes[3],
                            icon = Icons.Filled.Videocam,
                            accent = AlertCoral,
                            selected = uiState.streamConfig.mode == modes[3],
                            onClick = { onSelectMode(modes[3]) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. Wireless Debugging & ADB Target Manager
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_wireless_devices),
                    icon = Icons.Filled.DeveloperMode,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

                Spacer(Modifier.height(8.dp))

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
                        AdbConnectionState.CONNECTING -> "HANDSHAKE..." to TelemetryAmber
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
                            text = "Check target Android device screen and tap 'Allow' on the Wireless Debugging RSA authorization prompt.",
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
                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                text = if (isMdnsScanning) "Scanning mDNS (_adb-tls-connect / _adb._tcp)..." else "Discovered Wireless Debugging Targets",
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalCyan
                            )
                        }
                        if (discoveredServices.isEmpty()) {
                            Text(
                                text = "Enable Developer Options -> Wireless Debugging on your target phone on the same Wi-Fi network.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            discoveredServices.forEach { svc ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f))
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
                                                text = "${svc.host}:${svc.port} • ${if (svc.isPairingService) "Pairing" else "Connect"}",
                                                style = MonoTextStyle,
                                                color = SignalCyan
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { onImportDiscovered(svc) },
                                            modifier = Modifier.testTag("import_mdns_${svc.port}")
                                        ) {
                                            Text("Import")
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
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No Wireless ADB Devices Saved",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tap Scan Wi-Fi ADB for mDNS auto-discovery, or add a LAN / Tailscale 100.x.y.z device manually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onToggleMdnsScan,
                                    modifier = Modifier.testTag("empty_scan_button")
                                ) {
                                    Text(if (isMdnsScanning) stringResource(R.string.action_stop_scan) else stringResource(R.string.action_scan_mdns))
                                }
                                Button(
                                    onClick = { showAddDialog = true },
                                    modifier = Modifier.testTag("empty_add_device_button")
                                ) {
                                    Text(stringResource(R.string.action_add_device))
                                }
                            }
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

        // 4. Pure-Kotlin ADB Shell Console
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_adb_console),
                    icon = Icons.Filled.Terminal
                )
                Spacer(Modifier.height(10.dp))

                // Quick diagnostic chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    AssistChip(
                        onClick = onResetVirtualDisplay,
                        label = { Text("reset virt display", style = MonoTextStyle) },
                        modifier = Modifier.testTag("chip_reset_virt")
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
                                else if (line.startsWith("error:")) AlertCoral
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
    isWebHubRunning: Boolean,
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

                // Live Telemetry Pill Row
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
                    TelemetryPill(
                        label = if (isWebHubRunning) "HUB LIVE" else "HUB IDLE",
                        dotColor = if (isWebHubRunning) MeshEmerald else MaterialTheme.colorScheme.outline
                    )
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
                                "Connect a wireless ADB target to launch low-latency stream"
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
    mode: RemoteMode,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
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
            .testTag("mode_tile_${mode.id}"),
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
                if (selected) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mode.description,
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
