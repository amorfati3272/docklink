package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AdbConnectionState
import com.example.core.moonlight.SunshineHostProfile
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

/**
 * Networking -> Wake-on-LAN card sending magic packets to Home PC and saved Moonlight hosts.
 */
@Composable
fun HubWakeOnLanCard(
    homePcMac: String,
    homePcBroadcastIp: String,
    homePcWolPort: Int,
    moonlightHostMac: String,
    savedHosts: List<SunshineHostProfile>,
    onWakeHomePc: () -> Unit,
    onWakeMac: (String) -> Unit,
    onConfigureHomeServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedHomeMac = homePcMac.trim()
    val normalizedMoonlightMac = moonlightHostMac.trim()
    val hostsWithMac = savedHosts.filter { it.macAddress.isNotBlank() }

    MachinedCard(
        borderColor = if (normalizedHomeMac.isNotBlank() || normalizedMoonlightMac.isNotBlank()) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text("Wake-on-LAN", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (normalizedHomeMac.isNotBlank()) {
                                "$normalizedHomeMac · $homePcBroadcastIp:$homePcWolPort"
                            } else {
                                "Send UDP magic packets to wake PCs on LAN"
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onConfigureHomeServer,
                    modifier = Modifier.testTag("hub_wol_configure_btn")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Configure Wake-on-LAN")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (normalizedHomeMac.isNotBlank()) {
                    Button(
                        onClick = onWakeHomePc,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_wol_wake_home_pc_btn")
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wake Home PC", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onConfigureHomeServer,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_wol_setup_btn")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Set MAC & Broadcast", maxLines = 1)
                    }
                }

                if (normalizedMoonlightMac.isNotBlank() && !normalizedMoonlightMac.equals(normalizedHomeMac, ignoreCase = true)) {
                    FilledTonalButton(
                        onClick = { onWakeMac(normalizedMoonlightMac) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hub_wol_wake_moonlight_btn")
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wake Stream PC", maxLines = 1)
                    }
                }
            }

            if (hostsWithMac.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    hostsWithMac.forEach { profile ->
                        AssistChip(
                            onClick = { onWakeMac(profile.macAddress) },
                            label = { Text("Wake ${profile.name}", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Administration -> ADB Shell & Target Control card.
 */
@Composable
fun HubAdbAdminCard(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    adbShellOutput: List<String>,
    onRunShellCommand: (String) -> Unit,
    onPickApkForTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = adbState == AdbConnectionState.CONNECTED
    var command by rememberSaveable { mutableStateOf("") }

    MachinedCard(
        borderColor = if (isConnected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text("ADB Shell & Diagnostics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (isConnected && !connectedEndpoint.isNullOrBlank()) {
                                "Connected · $connectedEndpoint"
                            } else {
                                "Connect a Wireless ADB target in Link tab"
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TelemetryPill(
                    label = if (isConnected) "ADB LIVE" else "OFFLINE",
                    dotColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                )
            }

            // Quick real shell presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Model" to "getprop ro.product.model",
                    "Display" to "wm size",
                    "IP" to "ip route",
                    "Battery" to "dumpsys battery | grep level"
                ).forEach { (label, cmd) ->
                    AssistChip(
                        onClick = { onRunShellCommand(cmd) },
                        enabled = isConnected,
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("adb shell command") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    enabled = isConnected,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_adb_shell_input")
                )
                FilledTonalButton(
                    onClick = {
                        val trimmed = command.trim()
                        if (trimmed.isNotEmpty()) {
                            onRunShellCommand(trimmed)
                            command = ""
                        }
                    },
                    enabled = isConnected && command.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_adb_shell_run_btn")
                ) {
                    Text("Run")
                }
                OutlinedButton(
                    onClick = onPickApkForTarget,
                    enabled = isConnected,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_adb_push_apk_btn")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Push APK", modifier = Modifier.size(16.dp))
                }
            }

            if (adbShellOutput.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        adbShellOutput.takeLast(6).forEach { line ->
                            Text(
                                text = line,
                                style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sharing -> Clipboard Sync & Remote Text Bridge card.
 */
@Composable
fun HubClipboardShareCard(
    isWebHubRunning: Boolean,
    isStreamConnected: Boolean,
    onSendTextToTarget: (String) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var draft by rememberSaveable { mutableStateOf("") }

    MachinedCard(
        borderColor = if (isWebHubRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text("Clipboard Sync", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (isWebHubRunning) {
                                "Web Hub /api/clipboard live · Paste or push to target"
                            } else {
                                "Read device clipboard or inject text over stream"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TelemetryPill(
                    label = if (isWebHubRunning) "SYNC LIVE" else "LOCAL",
                    dotColor = if (isWebHubRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Clipboard / Text buffer") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_clipboard_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.isNotBlank()) {
                            draft = clip
                            onNotify("Pulled device clipboard")
                        } else {
                            onNotify("Clipboard is empty")
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_clipboard_paste_btn")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Paste")
                }
                OutlinedButton(
                    onClick = {
                        if (draft.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(draft))
                            onNotify("Copied to device clipboard")
                        }
                    },
                    enabled = draft.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_clipboard_copy_btn")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                Button(
                    onClick = {
                        if (draft.isNotEmpty()) {
                            onSendTextToTarget(draft)
                            onNotify("Sent text to remote target")
                        }
                    },
                    enabled = isStreamConnected && draft.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_clipboard_send_target_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isStreamConnected) "Send to Target" else "Stream Offline")
                }
            }
        }
    }
}

/**
 * Sharing -> File & APK Transfer card using real Android Share Sheet (ACTION_SEND),
 * Wireless ADB APK sideload, and quick jump to Syncthing / SFTP / WebDAV.
 */
@Composable
fun HubFileTransferCard(
    adbConnected: Boolean,
    onPickApkForAdb: () -> Unit,
    onOpenFilesCategory: () -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shareFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val mimeType = context.contentResolver.getType(uri) ?: "*/*"
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Send File via Quick Share / Apps")
            runCatching {
                context.startActivity(chooser)
            }.onFailure {
                onNotify("No compatible share handler found")
            }
        }
    }

    MachinedCard(
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("File & APK Transfer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Android Share Sheet (Quick Share / Nearby), ADB .APK push, or SFTP/Syncthing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { shareFileLauncher.launch("*/*") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_share_file_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share File", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onPickApkForAdb,
                    enabled = adbConnected,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_transfer_push_apk_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (adbConnected) "Push .APK (ADB)" else "ADB Offline", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenFilesCategory,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_transfer_open_files_button")
                ) {
                    Text("Syncthing / SFTP", maxLines = 1)
                }
            }
        }
    }
}
