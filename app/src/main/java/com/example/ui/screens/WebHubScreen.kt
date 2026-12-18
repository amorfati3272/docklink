package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.data.DockSettings
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WebHubScreen(
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    isRunning: Boolean,
    activePort: Int,
    clientCount: Int,
    lastError: String?,
    sessionLogs: List<SessionLogEntity>,
    onToggleHub: () -> Unit,
    onUpdatePort: (Int) -> Unit,
    onRotatePin: () -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onOpenWearPreview: () -> Unit,
    onInstallSelfToTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var portInput by remember(settings.webHubPort) { mutableStateOf(settings.webHubPort.toString()) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val lanUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort" }
    val tailscaleUrl = uiState.networkSnapshot.tailscaleIp?.let { "http://$it:$activePort" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Master Web Hub Server Control Card
        item {
            MachinedCard(
                borderColor = if (isRunning) MeshEmerald else MaterialTheme.colorScheme.outlineVariant
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LOCAL WEB HUB",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRunning) MeshEmerald else SignalCyan
                        )
                        Text(
                            text = if (isRunning) "Serving Monitor & Input on :$activePort" else "Web Hub Server Offline",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Open from any laptop, tablet, or Tailscale peer browser to monitor telemetry and inject touch/keyboard input.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TelemetryPill(
                        label = if (isRunning) "$clientCount CLIENTS" else "STOPPED",
                        dotColor = if (isRunning) MeshEmerald else MaterialTheme.colorScheme.outline
                    )
                }

                if (!lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = lastError, style = MaterialTheme.typography.bodySmall, color = AlertCoral)
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = onToggleHub,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) AlertCoral else SignalCyan,
                        contentColor = if (isRunning) Color.White else ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("toggle_web_hub_button")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) stringResource(R.string.action_stop_hub)
                        else stringResource(R.string.action_start_hub),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Reachable Endpoints & PIN Security Card
        item {
            MachinedCard {
                SectionHeader(
                    title = "Reachable URLs & Access PIN",
                    icon = Icons.Filled.Security
                )
                Spacer(Modifier.height(12.dp))

                // LAN URL Row
                EndpointRow(
                    badge = "LAN",
                    badgeColor = SignalCyan,
                    url = lanUrl ?: "Connect Wi-Fi / Ethernet to expose LAN URL",
                    canCopy = lanUrl != null,
                    onCopy = { lanUrl?.let { clipboard.setText(AnnotatedString(it)) } },
                    testTag = "copy_lan_url_button"
                )

                Spacer(Modifier.height(8.dp))

                // Tailscale URL Row
                EndpointRow(
                    badge = "TAILSCALE",
                    badgeColor = if (tailscaleUrl != null) MeshEmerald else TelemetryAmber,
                    url = tailscaleUrl ?: "Start Tailscale VPN to expose 100.x.y.z mesh URL",
                    canCopy = tailscaleUrl != null,
                    onCopy = { tailscaleUrl?.let { clipboard.setText(AnnotatedString(it)) } },
                    testTag = "copy_tailscale_url_button"
                )

                Spacer(Modifier.height(14.dp))

                // Access PIN Vault Display
                Surface(
                    color = ObsidianBg,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, TelemetryAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = TelemetryAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "BEARER ACCESS PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryAmber
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = settings.webHubPin.ifBlank { "------" },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                letterSpacing = 4.sp,
                                color = Color.White,
                                modifier = Modifier.testTag("web_hub_pin_text")
                            )
                        }

                        Row {
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(settings.webHubPin)) },
                                modifier = Modifier.testTag("copy_pin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_token),
                                    tint = SignalCyan
                                )
                            }
                            IconButton(
                                onClick = onRotatePin,
                                modifier = Modifier.testTag("rotate_pin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_rotate_token),
                                    tint = TelemetryAmber
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Port & Dock Screen Configuration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("HTTP Port (1024-65535)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("web_hub_port_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val p = portInput.toIntOrNull() ?: 8765
                            onUpdatePort(p)
                        },
                        modifier = Modifier.testTag("apply_port_button")
                    ) {
                        Text("Apply")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Dock Display Awake", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Prevents sleep while acting as a desktop hub",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn,
                        modifier = Modifier.testTag("keep_screen_on_switch")
                    )
                }
            }
        }

        // 3. Exposed Capabilities Overview
        item {
            MachinedCard {
                SectionHeader(
                    title = "Web Hub Input & Monitor API",
                    icon = Icons.Filled.Hub
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CapabilityMiniBox(
                        icon = Icons.Filled.MonitorHeart,
                        title = "SSE Monitor",
                        detail = "Live FPS, decode ms, dock battery, Tailscale IP, ADB state",
                        accent = MeshEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityMiniBox(
                        icon = Icons.Filled.TouchApp,
                        title = "Remote Input",
                        detail = "Trackpad tap/swipe, keyboard inject, nav keys, mode & shortcuts",
                        accent = SignalCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3b. Wear OS Watch Remote Companion Card
        item {
            MachinedCard(borderColor = SignalCyan.copy(alpha = 0.4f)) {
                SectionHeader(
                    title = "Wear OS Watch Remote",
                    icon = Icons.Filled.Watch,
                    trailing = {
                        TelemetryPill(label = "STANDALONE", dotColor = MeshEmerald)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Pair & connect your Wear OS watch via Wireless ADB on the Dock tab, then install or launch DockLink directly from this phone—even if your watch launcher hides sideloaded icons.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onInstallSelfToTarget,
                        enabled = adbState == AdbConnectionState.CONNECTED && !uiState.isInstallingSelf,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeshEmerald,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_install_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (uiState.isInstallingSelf) "Installing..." else "Install (ADB)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onLaunchSelfOnTarget,
                        enabled = adbState == AdbConnectionState.CONNECTED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_launch_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Launch Watch")
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onOpenWearPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_wear_preview_button")
                ) {
                    Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview & Test Wear OS Watch UI")
                }
            }
        }

        // 4. Live Session Activity Feed
        item {
            MachinedCard {
                SectionHeader(
                    title = "Live Telemetry & Hub Log",
                    icon = Icons.Filled.MonitorHeart,
                    trailing = {
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear session logs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = ObsidianBg,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (sessionLogs.isEmpty()) {
                            Text(
                                text = "No events logged yet.",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            sessionLogs.take(15).forEach { log ->
                                val ts = timeFormatter.format(Date(log.timestampMs))
                                val catColor = when (log.category) {
                                    "ADB" -> SignalCyan
                                    "SCRCPY" -> MeshEmerald
                                    "HUB" -> TelemetryAmber
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(ts, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("[${log.category}]", style = MonoTextStyle, color = catColor)
                                    Text(
                                        text = log.message,
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EndpointRow(
    badge: String,
    badgeColor: Color,
    url: String,
    canCopy: Boolean,
    onCopy: () -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                Text(url, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurface)
            }
            if (canCopy) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag(testTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_url),
                        tint = SignalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CapabilityMiniBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
