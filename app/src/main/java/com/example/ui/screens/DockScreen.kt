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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamTelemetry
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.AddDeviceDialog
import com.example.ui.components.ControlDeckBanner
import com.example.ui.components.CustomModeEditorDialog
import com.example.ui.components.DockHeroBanner
import com.example.ui.components.LiveTargetTelemetryCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.PairWirelessAdbDialog
import com.example.ui.components.PinnedRemoteAppsCard
import com.example.ui.components.SavedDeviceProfilesCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.MonoTextStyle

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
    pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    savedProfileKeys: Set<String> = emptySet(),
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    activeProfileIds: Set<String> = emptySet(),
    isTv: Boolean = false,
    activeControlInputMode: String = "mouse",
    customDockModes: List<CustomDockMode> = emptyList(),
    onApplyCustomDockMode: (CustomDockMode) -> Unit = {},
    onSaveCustomDockMode: (CustomDockMode) -> Unit = {},
    onDeleteCustomDockMode: (String) -> Unit = {},
    onApplyDeviceProfile: (SavedDeviceProfile) -> Unit = {},
    onSaveCurrentToProfile: (String) -> Unit = {},
    onRenameDeviceProfile: (String, String) -> Unit = { _, _ -> },
    onSetDeviceProfileRole: (String, DeviceRole) -> Unit = { _, _ -> },
    onResetSavedDeviceProfile: (String) -> Unit = {},
    onDeleteSavedDeviceProfile: (String) -> Unit = {},
    onMergeDeviceProfiles: (String, String) -> Unit = { _, _ -> },
    onSelectControlInputMode: (String) -> Unit = {},
    onSelectMode: (RemoteMode) -> Unit,
    onOpenStream: () -> Unit,
    onOpenAndStartStream: () -> Unit = onOpenStream,
    onOpenControlMode: (String) -> Unit = {},
    onToggleMdnsScan: () -> Unit,
    onPairDevice: (String, Int, String) -> Unit,
    onClearPairingFeedback: () -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onImportDiscovered: (DiscoveredAdbService, String?) -> Unit,
    onRenameDevice: (Long, String) -> Unit = { _, _ -> },
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectAdb: () -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onResetDeviceProfile: (String) -> Unit = {},
    onLaunchPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onStreamPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onRenamePinnedApp: (PinnedRemoteApp, String) -> Unit = { _, _ -> },
    onUnpinRemoteApp: (PinnedRemoteApp) -> Unit = {},
    onResetTargetDisplay: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var pairPrefillHost by remember { mutableStateOf("") }
    var pairPrefillPort by remember { mutableStateOf("") }
    var pendingMdnsSave by remember { mutableStateOf<DiscoveredAdbService?>(null) }
    var renamingDevice by remember { mutableStateOf<TargetDeviceEntity?>(null) }
    var editingDeckCustomMode by remember { mutableStateOf<CustomDockMode?>(null) }
    var showDeckCustomModeDialog by remember { mutableStateOf(false) }

    if (showDeckCustomModeDialog) {
        CustomModeEditorDialog(
            initialMode = editingDeckCustomMode,
            currentConfig = uiState.streamConfig,
            onDismiss = {
                showDeckCustomModeDialog = false
                editingDeckCustomMode = null
            },
            onSave = { mode -> onSaveCustomDockMode(mode) },
            onDelete = if (editingDeckCustomMode != null) { id -> onDeleteCustomDockMode(id) } else null
        )
    }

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

    pendingMdnsSave?.let { svc ->
        FriendlyDeviceNameDialog(
            title = "Save Wireless Target",
            subtitle = "${svc.host}:${svc.port} • ${svc.serviceName}",
            initialName = suggestFriendlyMdnsName(svc),
            confirmLabel = "Save",
            onDismiss = { pendingMdnsSave = null },
            onConfirm = { name ->
                onImportDiscovered(svc, name)
                pendingMdnsSave = null
            }
        )
    }

    renamingDevice?.let { device ->
        FriendlyDeviceNameDialog(
            title = "Rename Saved Target",
            subtitle = "${device.host}:${device.adbPort}",
            initialName = device.name,
            confirmLabel = "Save Name",
            onDismiss = { renamingDevice = null },
            onConfirm = { name ->
                onRenameDevice(device.id, name)
                renamingDevice = null
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Atmospheric Dock Deck Hero Card
        item {
            val pinnedDeckModes = remember(customDockModes) {
                customDockModes.filter { it.pinToDockDeck }
            }
            DockHeroBanner(
                uiState = uiState,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                isTv = isTv,
                streamTelemetry = streamTelemetry,
                pinnedCustomModes = pinnedDeckModes,
                allCustomModes = customDockModes,
                onCycleMode = {
                    val builtIns = RemoteMode.entries
                    val currentCustomId = uiState.activeCustomModeId
                    if (pinnedDeckModes.isEmpty()) {
                        val nextIdx = (builtIns.indexOf(uiState.streamConfig.mode) + 1) % builtIns.size
                        onSelectMode(builtIns[nextIdx])
                    } else if (currentCustomId != null) {
                        val customIdx = pinnedDeckModes.indexOfFirst { it.id == currentCustomId }
                        if (customIdx >= 0 && customIdx + 1 < pinnedDeckModes.size) {
                            onApplyCustomDockMode(pinnedDeckModes[customIdx + 1])
                        } else {
                            onSelectMode(builtIns.first())
                        }
                    } else {
                        val builtInIdx = builtIns.indexOf(uiState.streamConfig.mode)
                        if (builtInIdx + 1 < builtIns.size) {
                            onSelectMode(builtIns[builtInIdx + 1])
                        } else {
                            onApplyCustomDockMode(pinnedDeckModes.first())
                        }
                    }
                },
                onSelectCustomMode = onApplyCustomDockMode,
                onEditCustomMode = { mode ->
                    editingDeckCustomMode = mode
                    showDeckCustomModeDialog = true
                },
                onLaunchStream = onOpenAndStartStream,
                onOpenSettings = onOpenSettings
            )
        }

        // 1b. Matching Control Deck Card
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
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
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
                                color = MaterialTheme.colorScheme.onTertiaryContainer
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
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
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
                onRenameApp = onRenamePinnedApp,
                onUnpinApp = onUnpinRemoteApp
            )
        }

        // 3. Wireless Debugging Pairing & ADB Target Manager
        item {
            MachinedCard {
                val (adbLabel, adbDot) = when (adbState) {
                    AdbConnectionState.CONNECTED -> "ADB ONLINE" to MaterialTheme.colorScheme.secondary
                    AdbConnectionState.CONNECTING -> "TLS / HANDSHAKE" to MaterialTheme.colorScheme.tertiary
                    AdbConnectionState.AWAITING_AUTHORIZATION -> "APPROVE" to MaterialTheme.colorScheme.tertiary
                    AdbConnectionState.ERROR -> "ERROR" to MaterialTheme.colorScheme.error
                    AdbConnectionState.DISCONNECTED -> "OFFLINE" to MaterialTheme.colorScheme.outline
                }
                SectionHeader(
                    title = stringResource(R.string.section_wireless_devices),
                    icon = Icons.Filled.DeveloperMode,
                    trailing = {
                        TelemetryPill(label = adbLabel, dotColor = adbDot)
                    }
                )

                Spacer(Modifier.height(10.dp))

                // Compact single-row Wireless Debugging actions: Pair, Scan, Add IP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pairPrefillHost = uiState.selectedDevice?.host ?: ""
                            pairPrefillPort = ""
                            showPairDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pair_with_code_button")
                    ) {
                        Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Pair",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onToggleMdnsScan,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_scan_mdns_button")
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isMdnsScanning) "Stop" else "Scan",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_add_device_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add IP",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // RSA Key Fingerprint Strip (full card width so it never crowds the status pill)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VpnKey,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "RSA ${uiState.adbKeyFingerprint.ifBlank { "Generating..." }}",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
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
                        color = MaterialTheme.colorScheme.error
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isMdnsScanning) "Scanning mDNS (_adb-tls-pairing / _adb-tls-connect)..." else "Discovered Wireless Debugging Targets",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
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
                                        if (svc.isPairingService) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = svc.serviceName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${svc.host}:${svc.port}",
                                                style = MonoTextStyle,
                                                color = if (svc.isPairingService) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (svc.isPairingService) "Pairing Port" else "Connect Port",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        if (svc.isPairingService) {
                                            Button(
                                                onClick = {
                                                    pairPrefillHost = svc.host
                                                    pairPrefillPort = svc.port.toString()
                                                    showPairDialog = true
                                                },
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("pair_mdns_${svc.port}")
                                            ) {
                                                Text("Pair", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = { pendingMdnsSave = svc },
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("import_mdns_${svc.port}")
                                            ) {
                                                Text("Save", maxLines = 1, softWrap = false)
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
                            val isActive = connectedEndpoint == epKey ||
                                (connectedEndpoint?.substringBefore(":") == device.host && adbState == AdbConnectionState.CONNECTED)
                            val matchedProfile = DeviceProfileMatcher.findForAdb(
                                profiles = savedDeviceProfiles,
                                host = device.host,
                                port = device.adbPort,
                                adbTargetId = device.id,
                                friendlyName = device.name
                            )
                            val hasProfile = epKey in savedProfileKeys || matchedProfile?.streamProfile != null
                            SavedDeviceRow(
                                device = device,
                                isConnected = isActive,
                                hasSavedProfile = hasProfile,
                                roleBadge = matchedProfile?.role?.shortBadge,
                                onConnect = { onConnectDevice(device) },
                                onRename = { renamingDevice = device },
                                onResetProfile = { onResetDeviceProfile(epKey) },
                                onDelete = { onDeleteDevice(device.id) }
                            )
                        }
                    }
                }
            }
        }

        // Remembered Device Identity Registry (ADB + BT HID + Link unified profiles)
        item {
            SavedDeviceProfilesCard(
                profiles = savedDeviceProfiles,
                activeProfileIds = activeProfileIds,
                onApplyProfile = onApplyDeviceProfile,
                onSaveCurrentToProfile = onSaveCurrentToProfile,
                onRenameProfile = onRenameDeviceProfile,
                onSetRole = onSetDeviceProfileRole,
                onResetSettings = onResetSavedDeviceProfile,
                onDeleteProfile = onDeleteSavedDeviceProfile,
                onMergeProfiles = onMergeDeviceProfiles
            )
        }
    }
}

@Composable
private fun SavedDeviceRow(
    device: TargetDeviceEntity,
    isConnected: Boolean,
    hasSavedProfile: Boolean,
    roleBadge: String? = null,
    onConnect: () -> Unit,
    onRename: () -> Unit,
    onResetProfile: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!roleBadge.isNullOrBlank()) {
                        Text(
                            text = roleBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (device.isTailscale) {
                        Text(
                            text = "TAILSCALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (hasSavedProfile) {
                        Text(
                            text = "PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = "${device.host}:${device.adbPort} • scrcpy:${device.scrcpyPort}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(
                    onClick = onConnect,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_device_${device.id}")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "Reconnect" else stringResource(R.string.action_connect),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRename,
                    modifier = Modifier.testTag("rename_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Rename device",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (hasSavedProfile) {
                    IconButton(
                        onClick = onResetProfile,
                        modifier = Modifier.testTag("reset_profile_device_${device.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = stringResource(R.string.action_reset_device_profile),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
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

private fun suggestFriendlyMdnsName(service: DiscoveredAdbService): String {
    val raw = service.serviceName.trim()
    val cleaned = raw
        .substringBefore("._adb-tls-")
        .removePrefix("adb-")
        .trim()
    return if (cleaned.isNotBlank() && cleaned != raw) cleaned else raw.ifBlank { "Wi-Fi ADB" }
}

@Composable
private fun FriendlyDeviceNameDialog(
    title: String,
    subtitle: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Friendly name") },
                    placeholder = { Text("e.g. Living Room TV, Galaxy Watch") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("friendly_device_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput.trim().ifBlank { initialName }) },
                modifier = Modifier.testTag("friendly_device_name_save_btn")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

