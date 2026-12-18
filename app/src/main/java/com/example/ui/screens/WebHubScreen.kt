package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.platform.LocalContext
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
    onPickCustomApkForTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var portInput by remember(settings.webHubPort) { mutableStateOf(settings.webHubPort.toString()) }
    var logsExpanded by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val lanUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort" }
    val watchUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort/watch" }
    val tailscaleUrl = uiState.networkSnapshot.tailscaleIp?.let { "http://$it:$activePort" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            text = if (isRunning) "Live on :$activePort" else "Web Hub Offline",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Browser HID mouse, media remote, clipboard text push, remote ADB shell, and /watch browser mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TelemetryPill(
                        label = if (isRunning) "$clientCount LIVE" else "OFF",
                        dotColor = if (isRunning) MeshEmerald else MaterialTheme.colorScheme.outline
                    )
                }

                if (!lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = lastError, style = MaterialTheme.typography.bodySmall, color = AlertCoral)
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleHub,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRunning) AlertCoral else SignalCyan,
                            contentColor = if (isRunning) Color.White else ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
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
                    if (isRunning) {
                        OutlinedButton(
                            onClick = {
                                val target = lanUrl ?: "http://127.0.0.1:$activePort"
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("open_web_hub_browser_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Web Hub in browser", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                    }
                }
            }
        }

        // 2. Reachable URLs, Watch Browser Link & Access PIN
        item {
            MachinedCard {
                SectionHeader(
                    title = "URLs, Watch Link & Access PIN",
                    icon = Icons.Filled.Security
                )
                Spacer(Modifier.height(10.dp))

                EndpointRow(
                    badge = "LAN DESKTOP / PHONE",
                    badgeColor = SignalCyan,
                    url = lanUrl ?: "Connect Wi-Fi to expose LAN URL",
                    canCopy = lanUrl != null,
                    onCopy = { lanUrl?.let { clipboard.setText(AnnotatedString(it)) } },
                    testTag = "copy_lan_url_button"
                )

                Spacer(Modifier.height(8.dp))

                EndpointRow(
                    badge = "WEAR OS BROWSER REMOTE (ZERO INSTALL)",
                    badgeColor = TelemetryAmber,
                    url = watchUrl ?: "Connect Wi-Fi to expose /watch URL",
                    canCopy = watchUrl != null,
                    onCopy = { watchUrl?.let { clipboard.setText(AnnotatedString(it)) } },
                    testTag = "copy_watch_url_button"
                )

                if (tailscaleUrl != null) {
                    Spacer(Modifier.height(8.dp))
                    EndpointRow(
                        badge = "TAILSCALE MESH",
                        badgeColor = MeshEmerald,
                        url = tailscaleUrl,
                        canCopy = true,
                        onCopy = { clipboard.setText(AnnotatedString(tailscaleUrl)) },
                        testTag = "copy_tailscale_url_button"
                    )
                }

                Spacer(Modifier.height(12.dp))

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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                    text = "ACCESS PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryAmber
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = settings.webHubPin.ifBlank { "------" },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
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

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("HTTP Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("web_hub_port_input")
                    )
                    OutlinedButton(
                        onClick = { onUpdatePort(portInput.toIntOrNull() ?: 8765) },
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("apply_port_button")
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
                            "Prevents sleep while acting as a desktop or Web Hub",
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

        // 3. Wear OS Watch Companion & Wireless ADB APK Pusher
        item {
            MachinedCard(borderColor = SignalCyan.copy(alpha = 0.4f)) {
                SectionHeader(
                    title = "Wear OS Watch & ADB Installer",
                    icon = Icons.Filled.Watch,
                    trailing = {
                        TelemetryPill(label = "ADB PUSH", dotColor = MeshEmerald)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Connect your watch via Wireless ADB on Dock. Push DockLink directly, pick any standalone .apk file from storage to sideload over ADB, or use the zero-install /watch Web Hub URL above.",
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
                            .heightIn(min = 48.dp)
                            .testTag("hub_install_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (uiState.isInstallingSelf) "Installing..." else "Install DockLink",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onLaunchSelfOnTarget,
                        enabled = adbState == AdbConnectionState.CONNECTED,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_launch_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Launch Watch")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPickCustomApkForTarget,
                    enabled = adbState == AdbConnectionState.CONNECTED && !uiState.isInstallingSelf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("hub_pick_apk_adb_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Push Standalone .APK File to Watch (ADB)")
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onOpenWearPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_wear_preview_button")
                ) {
                    Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview & Test Wear OS Watch UI")
                }
            }
        }

        // 4. Collapsible Live Activity Feed
        item {
            MachinedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.MonitorHeart, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Activity Log (${sessionLogs.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (logsExpanded && sessionLogs.isNotEmpty()) {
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
                        IconButton(
                            onClick = { logsExpanded = !logsExpanded },
                            modifier = Modifier.testTag("toggle_logs_expand_button")
                        ) {
                            Icon(
                                imageVector = if (logsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs"
                            )
                        }
                    }
                }
                if (logsExpanded) {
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
                                sessionLogs.take(12).forEach { log ->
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
