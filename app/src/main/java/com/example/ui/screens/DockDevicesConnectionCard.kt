package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.filled.ContentCopy
import com.example.core.hid.BluetoothHidState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.SavedDeviceProfile
import com.example.core.network.DiscoveredRemoteHost
import com.example.core.network.RemoteDiscoveryService
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.ConnectionBtHidPanel
import com.example.ui.components.ConnectionRemoteHostsPanel
import com.example.ui.components.ConnectionTypeFilter
import com.example.ui.components.ConnectionTypeFilterRow
import com.example.ui.components.DockMotion
import com.example.ui.components.LiveTargetTelemetryCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.components.common.DockLinearProgressBar
import com.example.ui.components.common.HeaderSegmentItem
import com.example.ui.components.common.HeaderSegmentedRow
import com.example.ui.components.compactConnectionError
import com.example.ui.components.link.DiscoveredLinkPeerRow
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.DeveloperMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Pin
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.VpnKey
import com.example.ui.icons.filled.Wifi
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun DockDevicesConnectionCard(
    uiState: DockUiState,
    savedDevices: List<TargetDeviceEntity>,
    savedDeviceProfiles: List<SavedDeviceProfile>,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    adbLastError: String?,
    isMdnsScanning: Boolean,
    discoveredServices: List<DiscoveredAdbService>,
    linkTransportState: LinkTransportState,
    hidState: BluetoothHidState,
    discoveredRemoteHosts: Map<String, List<DiscoveredRemoteHost>>,
    scanningRemoteServices: Set<String>,
    devicesPanelExpanded: Boolean,
    devicesPanelMode: String,
    connectionFilter: ConnectionTypeFilter,
    connectionFilterName: String,
    inlineAddName: String,
    inlineAddHost: String,
    inlineAddAdbPort: String,
    inlineAddScrcpyPort: String,
    inlinePairHost: String,
    inlinePairPort: String,
    inlinePairCode: String,
    onSetDevicesPanelExpanded: (Boolean) -> Unit,
    onSetDevicesPanelMode: (String) -> Unit,
    onSetConnectionFilterName: (String) -> Unit,
    onSetInlineAddName: (String) -> Unit,
    onSetInlineAddHost: (String) -> Unit,
    onSetInlineAddAdbPort: (String) -> Unit,
    onSetInlineAddScrcpyPort: (String) -> Unit,
    onSetInlinePairHost: (String) -> Unit,
    onSetInlinePairPort: (String) -> Unit,
    onSetInlinePairCode: (String) -> Unit,
    onRequestPanelScroll: () -> Unit,
    onClearPairingFeedback: () -> Unit,
    onPairDevice: (String, Int, String) -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onDisconnectAdb: () -> Unit,
    onSearchAllDevices: () -> Unit,
    onStopSearchAllDevices: () -> Unit,
    onScanAllRemoteHosts: () -> Unit,
    onSelectDiscoveredRemoteHost: (RemoteDiscoveryService, DiscoveredRemoteHost) -> Unit,
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit,
    onSaveDiscoveredPeerAsProfile: (DiscoveredLinkPeer) -> Unit,
    onSaveMdnsService: (DiscoveredAdbService) -> Unit,
    onEnableHid: () -> Unit,
    onMakeHidDiscoverable: () -> Unit,
    onRefreshHidHosts: () -> Unit,
    onConnectHidHost: (String) -> Unit,
    onDisconnectHidHost: () -> Unit,
    onScanHidNearby: () -> Unit,
    onStopScanHidNearby: () -> Unit,
    onPairDiscoveredHidHost: (String) -> Unit,
    onOpenBtSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSearchingAny = isMdnsScanning ||
        linkTransportState.isScanning ||
        linkTransportState.status == TransportLinkStatus.DISCOVERING ||
        hidState.isScanning ||
        scanningRemoteServices.isNotEmpty()

    MachinedCard(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        val (adbLabel, adbDot) = when {
            adbState == AdbConnectionState.CONNECTED -> stringResource(R.string.conn_status_adb_online) to MaterialTheme.colorScheme.secondary
            adbState == AdbConnectionState.CONNECTING -> stringResource(R.string.conn_status_handshake) to MaterialTheme.colorScheme.tertiary
            adbState == AdbConnectionState.AWAITING_AUTHORIZATION -> stringResource(R.string.conn_status_approve) to MaterialTheme.colorScheme.tertiary
            adbState == AdbConnectionState.ERROR -> stringResource(R.string.conn_status_error) to MaterialTheme.colorScheme.error
            isSearchingAny -> stringResource(R.string.conn_status_scanning) to MaterialTheme.colorScheme.primary
            else -> stringResource(R.string.conn_status_offline) to MaterialTheme.colorScheme.outline
        }
        SectionHeader(
            title = stringResource(R.string.section_wireless_devices),
            icon = Icons.Filled.DeveloperMode,
            trailing = { TelemetryPill(label = adbLabel, dotColor = adbDot) }
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = {
                    if (!devicesPanelExpanded) {
                        if (inlineAddHost.isBlank()) onSetInlineAddHost(uiState.selectedDevice?.host.orEmpty())
                        if (inlinePairHost.isBlank()) onSetInlinePairHost(uiState.selectedDevice?.host.orEmpty())
                    } else {
                        onClearPairingFeedback()
                    }
                    val openingPanel = !devicesPanelExpanded
                    onSetDevicesPanelExpanded(openingPanel)
                    if (openingPanel) onRequestPanelScroll()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = if (devicesPanelExpanded) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("devices_toggle_pair_add_btn")
            ) {
                Icon(
                    imageVector = if (devicesPanelExpanded) Icons.Filled.ExpandLess else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(if (devicesPanelExpanded) R.string.action_close_form else R.string.action_pair_add_ip),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = {
                    if (isSearchingAny) {
                        onStopSearchAllDevices()
                        onStopScanHidNearby()
                    } else {
                        onSearchAllDevices()
                        onScanAllRemoteHosts()
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = if (isSearchingAny) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("devices_search_all_btn")
            ) {
                Icon(
                    imageVector = if (isSearchingAny) Icons.Filled.Stop else Icons.Filled.Radar,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(if (isSearchingAny) R.string.action_stop_search else R.string.action_search),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AnimatedVisibility(
            visible = devicesPanelExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("devices_inline_pair_add_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderSegmentedRow(
                        items = listOf(
                            HeaderSegmentItem(
                                label = stringResource(R.string.action_add_ip),
                                icon = Icons.Filled.Add,
                                selected = devicesPanelMode == "add_ip",
                                testTag = "devices_inline_mode_add_ip",
                                onClick = { onSetDevicesPanelMode("add_ip") }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.action_pair_code),
                                icon = Icons.Filled.Pin,
                                selected = devicesPanelMode == "pair",
                                testTag = "devices_inline_mode_pair",
                                onClick = { onSetDevicesPanelMode("pair") }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.conn_filter_bt_hid),
                                icon = Icons.Filled.Bluetooth,
                                selected = devicesPanelMode == "bt_hid",
                                testTag = "devices_inline_mode_bt_hid",
                                onClick = { onSetDevicesPanelMode("bt_hid") }
                            )
                        )
                    )

                    when (devicesPanelMode) {
                        "add_ip" -> {
                            Text(
                                text = stringResource(R.string.conn_add_ip_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = inlineAddName,
                                onValueChange = onSetInlineAddName,
                                label = { Text(stringResource(R.string.conn_device_label)) },
                                placeholder = { Text("Pixel 9 Pro / Tab S9") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("device_name_input")
                            )
                            OutlinedTextField(
                                value = inlineAddHost,
                                onValueChange = onSetInlineAddHost,
                                label = { Text(stringResource(R.string.conn_host_ip_label)) },
                                placeholder = { Text("192.168.1.42 · 100.84.12.9") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("device_host_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = inlineAddAdbPort,
                                    onValueChange = { onSetInlineAddAdbPort(it.filter(Char::isDigit).take(5)) },
                                    label = { Text(stringResource(R.string.conn_adb_port_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("device_adb_port_input")
                                )
                                OutlinedTextField(
                                    value = inlineAddScrcpyPort,
                                    onValueChange = { onSetInlineAddScrcpyPort(it.filter(Char::isDigit).take(5)) },
                                    label = { Text(stringResource(R.string.conn_scrcpy_port_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("device_scrcpy_port_input")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onSetDevicesPanelExpanded(false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                                Button(
                                    onClick = {
                                        onAddDevice(
                                            inlineAddName,
                                            inlineAddHost,
                                            inlineAddAdbPort.toIntOrNull() ?: 5555,
                                            inlineAddScrcpyPort.toIntOrNull() ?: 27183
                                        )
                                        onSetInlineAddName("")
                                        onSetInlineAddHost("")
                                        onSetDevicesPanelExpanded(false)
                                    },
                                    enabled = inlineAddHost.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("confirm_add_device_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.conn_save_target_btn), maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        "bt_hid" -> {
                            ConnectionBtHidPanel(
                                hidState = hidState,
                                onEnableHid = onEnableHid,
                                onMakeDiscoverable = onMakeHidDiscoverable,
                                onRefreshHosts = onRefreshHidHosts,
                                onConnectHost = onConnectHidHost,
                                onDisconnectHost = onDisconnectHidHost,
                                onScanNearby = onScanHidNearby,
                                onStopScanNearby = onStopScanHidNearby,
                                onPairDiscoveredHost = onPairDiscoveredHidHost,
                                onOpenBtSettings = onOpenBtSettings,
                                showContainer = false
                            )
                        }

                        else -> {
                            Text(
                                text = stringResource(R.string.conn_pair_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = inlinePairHost,
                                onValueChange = { raw ->
                                    if (raw.count { it == ':' } == 1 && !raw.contains('[')) {
                                        val h = raw.substringBefore(':')
                                        val p = raw.substringAfter(':').filter(Char::isDigit).take(5)
                                        onSetInlinePairHost(h)
                                        if (p.isNotEmpty()) onSetInlinePairPort(p)
                                    } else {
                                        onSetInlinePairHost(raw)
                                    }
                                },
                                label = { Text(stringResource(R.string.conn_target_ip_label)) },
                                placeholder = { Text("192.168.1.42") },
                                singleLine = true,
                                enabled = !uiState.isPairing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pair_host_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = inlinePairPort,
                                    onValueChange = { onSetInlinePairPort(it.filter(Char::isDigit).take(5)) },
                                    label = { Text(stringResource(R.string.conn_pairing_port_label)) },
                                    placeholder = { Text("37421") },
                                    singleLine = true,
                                    enabled = !uiState.isPairing,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pair_port_input")
                                )
                                OutlinedTextField(
                                    value = inlinePairCode,
                                    onValueChange = { onSetInlinePairCode(it.filter(Char::isDigit).take(6)) },
                                    label = { Text(stringResource(R.string.conn_pairing_code_label)) },
                                    placeholder = { Text("482910") },
                                    singleLine = true,
                                    enabled = !uiState.isPairing,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pair_code_input")
                                )
                            }
                            if (!uiState.pairingStatusMessage.isNullOrBlank()) {
                                Surface(
                                    color = if (uiState.pairingSucceeded) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.pairingStatusMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.pairingSucceeded) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onSetDevicesPanelExpanded(false)
                                        onClearPairingFeedback()
                                    },
                                    enabled = !uiState.isPairing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        stringResource(
                                            if (uiState.pairingSucceeded) R.string.conn_done_btn else R.string.conn_close_btn
                                        )
                                    )
                                }
                                Button(
                                    onClick = {
                                        onPairDevice(
                                            inlinePairHost.trim(),
                                            inlinePairPort.toIntOrNull() ?: 0,
                                            inlinePairCode
                                        )
                                    },
                                    enabled = !uiState.isPairing &&
                                        inlinePairHost.isNotBlank() &&
                                        (inlinePairPort.toIntOrNull() ?: 0) in 1..65535 &&
                                        inlinePairCode.length == 6,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("confirm_pair_device_button")
                                ) {
                                    Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(
                                            if (uiState.isPairing) R.string.conn_pairing_progress else R.string.conn_pair_device_btn
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    val localIp = uiState.localDeviceTelemetry?.ipAddress?.trim().orEmpty()
                    val activeBtMac = hidState.connectedHostAddress?.trim().orEmpty()
                        .ifBlank { hidState.bondedHosts.firstOrNull()?.address?.trim().orEmpty() }
                    val hasIdentityDetails = uiState.adbKeyFingerprint.isNotBlank() ||
                        localIp.isNotBlank() ||
                        activeBtMac.isNotBlank()
                    if (hasIdentityDetails) {
                        val copyCtx = LocalContext.current
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("devices_expanded_identity_strip"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.dock_device_identity_title),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (localIp.isNotBlank() || activeBtMac.isNotBlank()) {
                                val netParts = buildList {
                                    if (localIp.isNotBlank()) add("IP · $localIp")
                                    if (activeBtMac.isNotBlank()) add("BT MAC · $activeBtMac")
                                }.joinToString("  •  ")
                                Text(
                                    text = netParts,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (uiState.adbKeyFingerprint.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VpnKey,
                                        contentDescription = "ADB RSA key fingerprint",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "ADB RSA · ${uiState.adbKeyFingerprint}",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val cm = copyCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(
                                                ClipData.newPlainText("ADB RSA Fingerprint", uiState.adbKeyFingerprint)
                                            )
                                            Toast.makeText(copyCtx, "RSA key copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("devices_copy_rsa_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.dock_copy_rsa_cd),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = adbState == AdbConnectionState.AWAITING_AUTHORIZATION,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.dock_adb_rsa_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = !adbLastError.isNullOrBlank() && adbState == AdbConnectionState.ERROR,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Text(
                text = compactConnectionError(adbLastError.orEmpty(), "ADB"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = adbState == AdbConnectionState.CONNECTED,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveTargetTelemetryCard(
                    telemetry = uiState.deviceTelemetry,
                    endpointLabel = connectedEndpoint.orEmpty()
                )
                OutlinedButton(
                    onClick = onDisconnectAdb,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("disconnect_adb_button")
                ) {
                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_disconnect),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        val savedAdbHosts = remember(savedDevices, savedDeviceProfiles) {
            buildSet {
                savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                savedDeviceProfiles.forEach {
                    if (it.adbHost.isNotBlank()) add(it.adbHost.lowercase())
                    if (it.tailscaleHost.isNotBlank()) add(it.tailscaleHost.lowercase())
                }
            }
        }
        val newDiscoveredServices = remember(discoveredServices, savedAdbHosts) {
            discoveredServices.filter { svc ->
                svc.isPairingService || svc.host.lowercase() !in savedAdbHosts
            }
        }
        val discoveredLinkTargets = remember(linkTransportState.discoveredPeers, savedDeviceProfiles, savedDevices) {
            linkTransportState.discoveredPeers.filter { peer ->
                val matchedSaved = DeviceProfileMatcher.findForLinkPeer(
                    profiles = savedDeviceProfiles,
                    peerName = peer.name,
                    address = peer.address,
                    transportId = peer.transport.id
                ) != null
                val cleanAddr = peer.address.substringBefore(":").trim()
                val matchedLegacyAdb = cleanAddr.isNotBlank() && savedDevices.any {
                    it.host.equals(cleanAddr, ignoreCase = true)
                }
                !matchedSaved && !matchedLegacyAdb
            }
        }
        val rdFoundCount = remember(discoveredRemoteHosts) {
            discoveredRemoteHosts.values.sumOf { it.size }
        }
        val hasDiscoveredAdb = newDiscoveredServices.isNotEmpty()
        val hasDiscoveredLink = discoveredLinkTargets.isNotEmpty()
        val hasDiscoveredRd = rdFoundCount > 0
        val totalFoundDevices = newDiscoveredServices.size + discoveredLinkTargets.size + rdFoundCount
        val hasAnyFoundDevices = totalFoundDevices > 0

        val availableFoundFilters = remember(hasDiscoveredAdb, hasDiscoveredLink, hasDiscoveredRd) {
            buildList {
                add(ConnectionTypeFilter.ALL)
                if (hasDiscoveredAdb) add(ConnectionTypeFilter.ADB)
                if (hasDiscoveredLink) add(ConnectionTypeFilter.LINK)
                if (hasDiscoveredRd) add(ConnectionTypeFilter.RD)
            }
        }
        val effectiveFilter = if (connectionFilter in availableFoundFilters) {
            connectionFilter
        } else {
            ConnectionTypeFilter.ALL
        }
        LaunchedEffect(hasAnyFoundDevices, availableFoundFilters) {
            if (!hasAnyFoundDevices || connectionFilter !in availableFoundFilters) {
                if (connectionFilterName != ConnectionTypeFilter.ALL.name) {
                    onSetConnectionFilterName(ConnectionTypeFilter.ALL.name)
                }
            }
        }

        AnimatedVisibility(
            visible = hasAnyFoundDevices,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            ConnectionTypeFilterRow(
                selected = effectiveFilter,
                onSelect = { nextFilter -> onSetConnectionFilterName(nextFilter.name) },
                availableFilters = availableFoundFilters,
                counts = mapOf(
                    ConnectionTypeFilter.ALL to totalFoundDevices,
                    ConnectionTypeFilter.ADB to newDiscoveredServices.size,
                    ConnectionTypeFilter.LINK to discoveredLinkTargets.size,
                    ConnectionTypeFilter.RD to rdFoundCount
                ),
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        val showAdbResults = effectiveFilter == ConnectionTypeFilter.ALL ||
            effectiveFilter == ConnectionTypeFilter.ADB
        val showLinkResults = effectiveFilter == ConnectionTypeFilter.ALL ||
            effectiveFilter == ConnectionTypeFilter.LINK
        val showRdResults = effectiveFilter == ConnectionTypeFilter.ALL ||
            effectiveFilter == ConnectionTypeFilter.RD
        val visibleAdbServices = if (showAdbResults) newDiscoveredServices else emptyList()
        val visibleLinkTargets = if (showLinkResults) discoveredLinkTargets else emptyList()
        val showAdbLinkSection = (showAdbResults || showLinkResults) && (
            isMdnsScanning || linkTransportState.isScanning ||
                linkTransportState.status == TransportLinkStatus.DISCOVERING ||
                visibleAdbServices.isNotEmpty() || visibleLinkTargets.isNotEmpty()
            )

        AnimatedVisibility(
            visible = showAdbLinkSection,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (linkTransportState.isScanning) Icons.Filled.Bluetooth else Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            if (isMdnsScanning || linkTransportState.isScanning) R.string.dock_scanning_title
                            else R.string.dock_discovered_title
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if ((isMdnsScanning || linkTransportState.isScanning) &&
                    visibleAdbServices.isEmpty() && visibleLinkTargets.isEmpty()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DockLinearProgressBar(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = stringResource(R.string.dock_scanning_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    if (isMdnsScanning || linkTransportState.isScanning) {
                        DockLinearProgressBar(modifier = Modifier.fillMaxWidth())
                    }
                    visibleAdbServices.forEach { svc ->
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
                                        text = stringResource(
                                            if (svc.isPairingService) R.string.dock_wifi_pairing_port
                                            else R.string.dock_wifi_adb_connect_port
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (svc.isPairingService) {
                                    Button(
                                        onClick = {
                                            onSetInlinePairHost(svc.host)
                                            onSetInlinePairPort(svc.port.toString())
                                            onSetDevicesPanelMode("pair")
                                            onSetDevicesPanelExpanded(true)
                                            onRequestPanelScroll()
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
                                        Text(stringResource(R.string.action_pair), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { onSaveMdnsService(svc) },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("import_mdns_${svc.port}")
                                    ) {
                                        Text(stringResource(R.string.action_save), maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                    visibleLinkTargets.forEach { peer ->
                        DiscoveredLinkPeerRow(
                            peer = peer,
                            isConnected = linkTransportState.connectedPeer?.id == peer.id,
                            onConnect = { onConnectLinkPeer(peer) },
                            onSaveProfile = { onSaveDiscoveredPeerAsProfile(peer) }
                        )
                    }
                }
            }
        }

        if (showRdResults) {
            ConnectionRemoteHostsPanel(
                discoveredRemoteHosts = discoveredRemoteHosts,
                scanningRemoteServices = scanningRemoteServices,
                onSelectHost = onSelectDiscoveredRemoteHost,
                showEmptyHint = false,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}
