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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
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
import com.example.core.adb.ShizukuStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.AddDeviceDialog
import com.example.ui.components.LiveTargetTelemetryCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.PairWirelessAdbDialog
import com.example.ui.components.PinnedRemoteAppsCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShizukuStatusCard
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
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    savedProfileKeys: Set<String> = emptySet(),
    isTv: Boolean = false,
    activeControlInputMode: String = "mouse",
    onSelectControlInputMode: (String) -> Unit = {},
    onSelectMode: (RemoteMode) -> Unit,
    onOpenStream: () -> Unit,
    onOpenAndStartStream: () -> Unit = onOpenStream,
    onOpenControlMode: (String) -> Unit = {},
    onToggleMdnsScan: () -> Unit,
    onPairDevice: (String, Int, String) -> Unit,
    onClearPairingFeedback: () -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onImportDiscovered: (DiscoveredAdbService) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectAdb: () -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onResetDeviceProfile: (String) -> Unit = {},
    onLaunchPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onStreamPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onUnpinRemoteApp: (PinnedRemoteApp) -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
    onRefreshShizukuStatus: () -> Unit = {},
    onRunShellCommand: (String) -> Unit,
    onResetTargetDisplay: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var pairPrefillHost by remember { mutableStateOf("") }
    var pairPrefillPort by remember { mutableStateOf("") }
    var shellInput by remember { mutableStateOf("") }
    var shellExpanded by remember { mutableStateOf(false) }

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
        // 1. Atmospheric Dock Deck Hero Card (tap mode area to cycle, Stream starts immediately)
        item {
            DockHeroBanner(
                uiState = uiState,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                isTv = isTv,
                streamTelemetry = streamTelemetry,
                onCycleMode = {
                    val modes = RemoteMode.entries
                    val nextIdx = (modes.indexOf(uiState.streamConfig.mode) + 1) % modes.size
                    onSelectMode(modes[nextIdx])
                },
                onLaunchStream = onOpenAndStartStream,
                onOpenSettings = onOpenSettings
            )
        }

        // 1b. Matching Control Deck Card (tap input area to cycle, Control opens straight to it)
        item {
            ControlDeckBanner(
                activeInputModeId = activeControlInputMode,
                onCycleInputMode = { nextId -> onSelectControlInputMode(nextId) },
                onOpenControl = onOpenControlMode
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

        // 2. Pinned Favorite Remote Apps (one-tap Launch or Stream across devices)
        item {
            PinnedRemoteAppsCard(
                pinnedApps = pinnedRemoteApps,
                connectedEndpoint = connectedEndpoint,
                onLaunchApp = onLaunchPinnedApp,
                onStreamApp = onStreamPinnedApp,
                onUnpinApp = onUnpinRemoteApp
            )
        }

        // 3. Wireless Debugging Pairing & ADB Target Manager
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_wireless_devices),
                    icon = Icons.Filled.DeveloperMode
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

                // Ephemeral Live Target Telemetry while connected (never stored/collected)
                AnimatedVisibility(visible = adbState == AdbConnectionState.CONNECTED) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveTargetTelemetryCard(
                            telemetry = uiState.deviceTelemetry,
                            endpointLabel = connectedEndpoint.orEmpty()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onResetTargetDisplay,
                                enabled = !uiState.isResettingDisplay,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("connected_reset_display_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (uiState.isResettingDisplay) "Resetting..." else "Reset Display")
                            }
                            OutlinedButton(
                                onClick = onDisconnectAdb,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("disconnect_adb_button")
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_disconnect))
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
                            val epKey = "${device.host}:${device.adbPort}"
                            val isActive = connectedEndpoint == epKey
                            val hasProfile = epKey in savedProfileKeys
                            SavedDeviceRow(
                                device = device,
                                isConnected = isActive,
                                hasSavedProfile = hasProfile,
                                onConnect = { onConnectDevice(device) },
                                onResetProfile = { onResetDeviceProfile(epKey) },
                                onDelete = { onDeleteDevice(device.id) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Shizuku Local Privileged Bridge Status
        item {
            ShizukuStatusCard(
                status = shizukuStatus,
                onRequestPermission = onRequestShizukuPermission,
                onRefresh = onRefreshShizukuStatus
            )
        }

        // 4. Collapsible Pure-Kotlin ADB Shell Console
        item {
            MachinedCard {
                SectionHeader(
                    title = stringResource(R.string.section_adb_console),
                    icon = Icons.Filled.Terminal,
                    trailing = {
                        IconButton(
                            onClick = { shellExpanded = !shellExpanded },
                            modifier = Modifier.testTag("toggle_adb_shell_expand_button")
                        ) {
                            Icon(
                                imageVector = if (shellExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (shellExpanded) "Collapse ADB shell" else "Expand ADB shell"
                            )
                        }
                    }
                )

                AnimatedVisibility(visible = shellExpanded) {
                    Column {
                        Spacer(Modifier.height(10.dp))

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
    }
}

@Composable
private fun DockHeroBanner(
    uiState: DockUiState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    isTv: Boolean,
    streamTelemetry: StreamTelemetry,
    onCycleMode: () -> Unit,
    onLaunchStream: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.hero_subtitle),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TelemetryPill(
                            label = if (uiState.networkSnapshot.isTailscaleActive) "TAILSCALE" else "LAN ONLY",
                            dotColor = if (uiState.networkSnapshot.isTailscaleActive) MeshEmerald else TelemetryAmber
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = Color.White
                            )
                        }
                    }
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Single tap cycles active stream mode directly
                    Surface(
                        onClick = onCycleMode,
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("hero_cycle_stream_mode")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Active Mode: ${uiState.streamConfig.mode.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Tap to cycle stream mode",
                                    tint = SignalCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (streamTelemetry.isStreaming) {
                                    "${streamTelemetry.transportLabel} • ${"%.1f".format(streamTelemetry.fps)} fps"
                                } else if (adbState == AdbConnectionState.CONNECTED) {
                                    "Tap to switch • ${uiState.streamConfig.width}x${uiState.streamConfig.height} @ ${uiState.streamConfig.maxFps}fps"
                                } else {
                                    "Tap to switch • ${uiState.streamConfig.width}x${uiState.streamConfig.height} @ ${uiState.streamConfig.maxFps}fps"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onLaunchStream,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("hero_open_stream_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stream", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
    hasSavedProfile: Boolean,
    onConnect: () -> Unit,
    onResetProfile: () -> Unit,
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
                    if (hasSavedProfile) {
                        Text(
                            text = "PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan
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
                if (hasSavedProfile) {
                    IconButton(
                        onClick = onResetProfile,
                        modifier = Modifier.testTag("reset_profile_device_${device.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = stringResource(R.string.action_reset_device_profile),
                            tint = TelemetryAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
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

private enum class ControlLaunchOption(
    val id: String,
    val label: String,
    val description: String,
    val icon: ImageVector
) {
    MOUSE("mouse", "Mouse", "Trackpad & Air Mouse pointer", Icons.Filled.Mouse),
    GAMEPAD("gamepad", "Controller", "Virtual gamepad & macros", Icons.Filled.SportsEsports),
    KEYBOARD("keyboard", "Keyboard", "Live typing & OS modifiers", Icons.Filled.Keyboard),
    MEDIA("media", "Media & TV", "Playback, volume & D-pad", Icons.Filled.Tv),
    PASSTHROUGH("passthrough", "Share Input", "Forward USB/BT peripherals", Icons.Filled.Gamepad);

    companion object {
        fun fromId(id: String?): ControlLaunchOption = when (id) {
            "trackpad", "air_mouse", "mouse" -> MOUSE
            else -> entries.firstOrNull { it.id == id } ?: MOUSE
        }
    }
}

@Composable
private fun ControlDeckBanner(
    activeInputModeId: String,
    onCycleInputMode: (String) -> Unit,
    onOpenControl: (String) -> Unit
) {
    val activeOption = remember(activeInputModeId) { ControlLaunchOption.fromId(activeInputModeId) }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0E1D1B),
                            ObsidianBg.copy(alpha = 0.96f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CONTROL DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MeshEmerald
                        )
                        Text(
                            text = "Wireless Mouse, Gamepad & Input",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    TelemetryPill(
                        label = "BT / ADB",
                        dotColor = MeshEmerald
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Single tap cycles input mode directly (Mouse merges Trackpad & Air Mouse)
                    Surface(
                        onClick = {
                            val entries = ControlLaunchOption.entries
                            val nextIdx = (entries.indexOf(activeOption) + 1) % entries.size
                            onCycleInputMode(entries[nextIdx].id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("control_deck_cycle_mode")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = activeOption.icon,
                                    contentDescription = null,
                                    tint = MeshEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Input: ${activeOption.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Tap to cycle input mode",
                                    tint = MeshEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Tap to switch • ${activeOption.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = { onOpenControl(activeOption.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeshEmerald,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("control_deck_open_button")
                    ) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Control", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

