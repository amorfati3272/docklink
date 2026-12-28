package com.example.ui.components

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.modules.ModuleInstallState
import com.example.core.remotetools.RemoteFileEntry
import com.example.core.remotetools.RemoteToolProtocol
import com.example.core.remotetools.RemoteToolRoute
import com.example.core.remotetools.RemoteToolsClient
import com.example.core.remotetools.RemoteToolsConfig
import com.example.core.remotetools.RemoteToolsState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

/**
 * Hub card for **SSH / SFTP / FTP / WebDAV** with:
 * - Authenticated SSH command execution + console output
 * - Full SFTP / FTP / WebDAV file browser (navigate directories, Upload via SAF, Download via SAF, Create Folder, Delete)
 * - LAN / Tailnet / WireGuard route switching & Remove/Enable toggle.
 */
@Composable
fun HubRemoteToolsCard(
    moduleState: ModuleInstallState,
    config: RemoteToolsConfig,
    state: RemoteToolsState,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onSetModuleEnabled: (Boolean) -> Unit,
    onUpdateConfig: ((RemoteToolsConfig) -> RemoteToolsConfig) -> Unit,
    onRunAction: () -> Unit,
    onOpenExternalSshApp: () -> Unit,
    onExecuteSshCommand: (String) -> Unit = {},
    onNavigatePath: (String) -> Unit = {},
    onUploadFile: (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> },
    onUploadFileUri: ((android.net.Uri) -> Unit)? = null,
    onDownloadFile: (entry: RemoteFileEntry, onDownloaded: (String, ByteArray) -> Unit) -> Unit = { _, _ -> },
    onDownloadFileToUri: ((entry: RemoteFileEntry, uri: android.net.Uri) -> Unit)? = null,
    onTrustPendingHostKey: () -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onDeleteEntry: (RemoteFileEntry) -> Unit = {},
    onNotify: (String) -> Unit = {},
    title: String = "SSH / SFTP / FTP / WebDAV",
    allowedProtocols: List<RemoteToolProtocol> = RemoteToolProtocol.entries,
    showExternalAppButton: Boolean = true,
    onRunProtocolAction: ((RemoteToolProtocol) -> Unit)? = null,
    testTagPrefix: String = "hub_remote_tools",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var sshCommandInput by rememberSaveable { mutableStateOf("") }
    var newFolderName by rememberSaveable { mutableStateOf("") }
    var showMkdirRow by rememberSaveable { mutableStateOf(false) }
    var pendingDownloadEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var pendingDownloadBytes by remember { mutableStateOf<ByteArray?>(null) }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (onUploadFileUri != null) {
            onUploadFileUri(uri)
        } else {
            runCatching {
                val cr = context.contentResolver
                var name = "upload.bin"
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = c.getString(idx) ?: name
                    }
                }
                val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
                onUploadFile(name, bytes)
            }.onFailure {
                onNotify(it.message ?: "Unable to read selected file")
            }
        }
    }

    val saveFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val streamEntry = pendingDownloadEntry
        pendingDownloadEntry = null
        if (uri != null && streamEntry != null && onDownloadFileToUri != null) {
            onDownloadFileToUri(streamEntry, uri)
            return@rememberLauncherForActivityResult
        }
        val payload = pendingDownloadBytes
        pendingDownloadBytes = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(payload); it.flush() }
            onNotify("Saved downloaded file (${payload.size} bytes)")
        }.onFailure {
            onNotify(it.message ?: "Unable to save file")
        }
    }

    val effectiveProtocols = allowedProtocols.ifEmpty { RemoteToolProtocol.entries }
    val activeProtocol = if (config.protocol in effectiveProtocols) config.protocol else effectiveProtocols.first()
    val effectiveConfig = if (config.protocol == activeProtocol) config else config.copy(
        protocol = activeProtocol,
        port = activeProtocol.defaultPort
    )
    val uri = effectiveConfig.buildUri(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val stateMatchesCard = state.protocol in effectiveProtocols

    MachinedCard(
        borderColor = when {
            state.isReachable && stateMatchesCard -> MaterialTheme.colorScheme.primary
            moduleState.isReady -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Terminal, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (moduleState.isReady) {
                            if (stateMatchesCard) state.statusDetail else "Ready · ${activeProtocol.label}"
                        } else "Disabled · external client only",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (stateMatchesCard && state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (moduleState.isReady) {
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
        }

        if (effectiveProtocols.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                effectiveProtocols.forEach { proto ->
                    FilterChip(
                        selected = activeProtocol == proto,
                        onClick = {
                            onUpdateConfig { it.copy(protocol = proto, port = proto.defaultPort) }
                        },
                        label = { Text("${proto.label} :${proto.defaultPort}", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteToolRoute.entries.forEach { route ->
                FilterChip(
                    selected = effectiveConfig.route == route,
                    onClick = {
                        onUpdateConfig { it.copy(protocol = activeProtocol, route = route) }
                    },
                    label = { Text(route.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Primary actions
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (moduleState.isReady) {
                Button(
                    onClick = {
                        if (onRunProtocolAction != null) onRunProtocolAction(activeProtocol)
                        else {
                            if (config.protocol != activeProtocol) {
                                onUpdateConfig { it.copy(protocol = activeProtocol, port = activeProtocol.defaultPort) }
                            }
                            onRunAction()
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_connect_btn")
                ) {
                    Text(
                        if (state.isBusy) "Working…"
                        else if (activeProtocol.supportsFileOps) "List ${activeProtocol.label}"
                        else "Connect SSH"
                    )
                }
                if (activeProtocol.supportsFileOps) {
                    OutlinedButton(
                        onClick = {
                            if (config.protocol != activeProtocol) {
                                onUpdateConfig { it.copy(protocol = activeProtocol, port = activeProtocol.defaultPort) }
                            }
                            uploadPicker.launch(arrayOf("*/*"))
                        },
                        enabled = !state.isBusy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_upload_btn")
                    ) {
                        Icon(Icons.Filled.Save, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload")
                    }
                    OutlinedButton(
                        onClick = { showMkdirRow = !showMkdirRow },
                        enabled = !state.isBusy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_mkdir_btn")
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Folder")
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(uri))
                    onNotify("Copied $uri")
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Copy URI")
            }
            if (showExternalAppButton) {
                OutlinedButton(
                    onClick = onOpenExternalSshApp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SSH App")
                }
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "${testTagPrefix}_settings_btn"
            )
        }

        // Interactive SSH Command Runner
        if (moduleState.isReady && activeProtocol == RemoteToolProtocol.SSH) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = sshCommandInput,
                    onValueChange = { sshCommandInput = it },
                    label = { Text("SSH command (e.g. uptime, ls -la)") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_ssh_cmd_input")
                )
                Button(
                    onClick = {
                        if (sshCommandInput.isNotBlank()) {
                            onExecuteSshCommand(sshCommandInput)
                        }
                    },
                    enabled = !state.isBusy && sshCommandInput.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_ssh_run_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Run SSH command", modifier = Modifier.size(18.dp))
                }
            }
        }

        // New Folder Input Row (SFTP / FTP / WebDAV)
        AnimatedVisibility(visible = moduleState.isReady && activeProtocol.supportsFileOps && showMkdirRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("New folder name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName.trim())
                            newFolderName = ""
                            showMkdirRow = false
                        }
                    },
                    enabled = !state.isBusy && newFolderName.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Create")
                }
            }
        }

        // Streaming transfer progress indicator
        val transferProgress = state.transferProgress
        if (stateMatchesCard && state.isBusy && transferProgress != null) {
            com.example.ui.components.common.DockLinearProgressBar(
                progress = { transferProgress.coerceIn(0f, 1f) },
                nodeCount = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // SSH Host Key Mismatch warning banner with explicit Trust New Key override
        val mismatch = if (stateMatchesCard) state.pendingHostKeyMismatch else null
        if (mismatch != null) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "SSH Host Key Changed (${mismatch.host}:${mismatch.port})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        "Expected: ${mismatch.expectedFingerprint}\nReceived: ${mismatch.actualFingerprint}",
                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    OutlinedButton(
                        onClick = onTrustPendingHostKey,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_trust_ssh_key_btn")
                    ) {
                        Text("Trust New Key & Retry")
                    }
                }
            }
        }

        // Interactive File Browser (SFTP / FTP / WebDAV) OR Console Output (SSH)
        if (stateMatchesCard && (state.banner.isNotBlank() || state.fileEntries.isNotEmpty() || state.entries.isNotEmpty() || state.error != null)) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.error?.let { err ->
                        Text(err, style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize), color = MaterialTheme.colorScheme.error)
                    }
                    if (state.banner.isNotBlank()) {
                        Text(
                            state.banner,
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.verifiedHostFingerprint.isNotBlank() && (activeProtocol == RemoteToolProtocol.SSH || activeProtocol == RemoteToolProtocol.SFTP)) {
                        Text(
                            "Host Key Verified: ${state.verifiedHostFingerprint}",
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (activeProtocol.supportsFileOps && state.fileEntries.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Path: ${state.currentPath}",
                                style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.currentPath != "/" && state.currentPath.isNotBlank()) {
                                TextButton(
                                    onClick = { onNavigatePath(RemoteToolsClient.parentRemotePath(state.currentPath)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Up ..")
                                }
                            }
                        }
                        state.fileEntries.take(12).forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        if (entry.isDirectory) {
                                            onNavigatePath(entry.fullPath)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (entry.isDirectory) {
                                        Icon(Icons.Filled.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        RemoteToolsClient.formatEntryLine(entry),
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!entry.isDirectory) {
                                        IconButton(
                                            onClick = {
                                                if (onDownloadFileToUri != null) {
                                                    pendingDownloadEntry = entry
                                                    saveFileLauncher.launch(entry.name)
                                                } else {
                                                    onDownloadFile(entry) { fileName, bytes ->
                                                        pendingDownloadBytes = bytes
                                                        saveFileLauncher.launch(fileName)
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = "Download ${entry.name}", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteEntry(entry) },
                                        modifier = Modifier.testTag("${testTagPrefix}_delete_${entry.name}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Delete ${entry.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (state.lastCommandOutput.isNotBlank() && activeProtocol == RemoteToolProtocol.SSH) {
                        Text(
                            state.lastCommandOutput.take(1200),
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.entries.take(8).forEach { entry ->
                            Text(
                                entry,
                                style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.lanHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(lanHost = v) } },
                        label = { Text("LAN IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.port.toString(),
                        onValueChange = { raw ->
                            val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                            onUpdateConfig { it.copy(port = p.coerceIn(1, 65535)) }
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.55f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.tailnetHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(tailnetHost = v) } },
                        label = { Text("Tailnet IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.wireguardHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(wireguardHost = v) } },
                        label = { Text("WireGuard IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.username,
                        onValueChange = { v -> onUpdateConfig { it.copy(username = v) } },
                        label = { Text("User") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.remotePath,
                        onValueChange = { v -> onUpdateConfig { it.copy(remotePath = v) } },
                        label = { Text("Path") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = config.password,
                    onValueChange = { v -> onUpdateConfig { it.copy(password = v) } },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (activeProtocol == RemoteToolProtocol.WEBDAV) {
                    SettingToggleChip(
                        label = "Use HTTPS (WebDAV)",
                        selected = config.useHttpsForWebDav,
                        onToggle = { v -> onUpdateConfig { it.copy(useHttpsForWebDav = v) } },
                        testTag = "hub_webdav_https_chip"
                    )
                }
            }
        }
    }
}
