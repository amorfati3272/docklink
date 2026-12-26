package com.example.ui.components.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DockCompactOutlinedButton
import com.example.ui.components.DockCompactPrimaryButton
import com.example.ui.components.DockCompactTonalButton
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Security
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.launch

@Composable
internal fun LocalAdbDeviceInfoPane(
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<LocalAdbDeviceInfo?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun load() {
        if (!isReady) return
        scope.launch {
            busy = true
            LocalAdbShellEngine.fetchDeviceInfo(exec).fold(
                onSuccess = {
                    info = it
                    onOutput("Loaded device info (${it.brand} ${it.model}, Android ${it.androidVersion})")
                },
                onFailure = { onOutput(it.message ?: "Failed to read device info") }
            )
            busy = false
        }
    }

    LaunchedEffect(isReady) { if (isReady) load() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DockCompactPrimaryButton(
            onClick = { load() },
            enabled = isReady && !busy,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_device_info_refresh")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (busy) "Reading…" else "Refresh Device Info", fontWeight = FontWeight.Bold)
        }
        val d = info
        if (d != null) {
            val rows = listOf(
                "Model" to "${d.brand} ${d.model}",
                "Android / SDK" to "Android ${d.androidVersion} (API ${d.sdkInt})",
                "Security Patch" to d.securityPatch,
                "CPU / ABI" to "${d.hardware} • ${d.abi}",
                "SELinux" to d.selinux,
                "Display" to "${d.displaySize} • ${d.displayDensity}",
                "Memory" to d.memorySummary,
                "Storage (/data)" to d.storageSummary,
                "Battery" to d.batterySummary,
                "Shell Identity" to d.uidSummary
            )
            rows.forEach { (k, v) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(v, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalAdbMoreAppsPane(
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onJumpToToolWithPackage: (LocalAdbToolId, String) -> Unit,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(LocalAdbPackageFilter.USER) }
    var search by remember { mutableStateOf("") }
    var packages by remember { mutableStateOf<List<LocalAdbPackageEntry>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    fun load(targetFilter: LocalAdbPackageFilter = filter) {
        if (!isReady) return
        scope.launch {
            busy = true
            LocalAdbShellEngine.listPackages(exec, targetFilter).fold(
                onSuccess = {
                    packages = it
                    onOutput("Listed ${it.size} ${targetFilter.label.lowercase()} packages")
                },
                onFailure = { onOutput(it.message ?: "Failed to list packages") }
            )
            busy = false
        }
    }

    LaunchedEffect(isReady, filter) { if (isReady) load(filter) }

    val filtered = remember(packages, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) packages.take(60)
        else packages.filter { it.packageName.lowercase().contains(q) }.take(60)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LocalAdbPackageFilter.entries.forEach { mode ->
                FilterChip(
                    selected = filter == mode,
                    onClick = { filter = mode },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("local_adb_pkg_filter_${mode.name.lowercase()}")
                )
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search package name") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_more_apps_search")
        )
        Text(
            text = if (busy) "Loading packages…" else "Showing ${filtered.size} of ${packages.size} packages",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        filtered.forEach { entry ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.packageName,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        entry.uid?.let { uid ->
                            Text(
                                text = "UID $uid",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DockCompactTonalButton(
                            onClick = { onJumpToToolWithPackage(LocalAdbToolId.APP_ACTIONS, entry.packageName) },
                            modifier = Modifier.testTag("local_adb_pkg_actions_${entry.packageName}")
                        ) { Text("Actions", style = MaterialTheme.typography.labelSmall) }
                        DockCompactOutlinedButton(
                            onClick = { onJumpToToolWithPackage(LocalAdbToolId.ACTIVITY_LAUNCHER, entry.packageName) },
                            modifier = Modifier.testTag("local_adb_pkg_act_${entry.packageName}")
                        ) { Text("Activities", style = MaterialTheme.typography.labelSmall) }
                        DockCompactOutlinedButton(
                            onClick = { onJumpToToolWithPackage(LocalAdbToolId.PERMISSION_HISTORY, entry.packageName) },
                            modifier = Modifier.testTag("local_adb_pkg_ops_${entry.packageName}")
                        ) { Text("AppOps", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalAdbFilesPane(
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var currentPath by remember { mutableStateOf("/sdcard") }
    var entries by remember { mutableStateOf<List<LocalAdbFileEntry>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    fun load(path: String) {
        if (!isReady) return
        val safe = LocalAdbShellEngine.sanitizeShellPath(path)
        currentPath = safe
        scope.launch {
            busy = true
            LocalAdbShellEngine.listFiles(exec, safe).fold(
                onSuccess = {
                    entries = it
                    onOutput("$safe (${it.size} items)")
                },
                onFailure = { onOutput(it.message ?: "Cannot list $safe") }
            )
            busy = false
        }
    }

    LaunchedEffect(isReady) { if (isReady) load(currentPath) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("/sdcard", "/sdcard/Download", "/data/local/tmp").forEach { shortcut ->
                FilterChip(
                    selected = currentPath == shortcut,
                    onClick = { load(shortcut) },
                    label = { Text(shortcut.substringAfterLast('/').ifBlank { "/" }) },
                    modifier = Modifier.testTag("local_adb_files_preset_${shortcut.replace('/', '_')}")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = currentPath,
                onValueChange = { currentPath = it },
                label = { Text("Directory path") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_files_path_input")
            )
            DockCompactPrimaryButton(
                onClick = { load(currentPath) },
                enabled = isReady && !busy,
                modifier = Modifier.testTag("local_adb_files_go_btn")
            ) { Text("Open") }
        }
        if (currentPath != "/") {
            DockCompactOutlinedButton(
                onClick = {
                    val parent = currentPath.trimEnd('/').substringBeforeLast('/', "").ifBlank { "/" }
                    load(parent)
                },
                enabled = isReady && !busy,
                modifier = Modifier.testTag("local_adb_files_up_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Up Directory")
            }
        }
        entries.take(80).forEach { file ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = file.isDirectory && isReady) {
                        val next = if (currentPath.endsWith("/")) "$currentPath${file.name}" else "$currentPath/${file.name}"
                        load(next)
                    }
                    .testTag("local_adb_file_${file.name}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = if (file.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (file.isDirectory) "${file.name}/" else file.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (file.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${file.permissions}  •  ${file.sizeLabel} B",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalAdbActivityLauncherPane(
    initialPackage: String,
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pkgInput by remember(initialPackage) { mutableStateOf(initialPackage.ifBlank { "com.android.settings" }) }
    var activities by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    fun scan() {
        if (!isReady) return
        scope.launch {
            busy = true
            LocalAdbShellEngine.listPackageActivities(exec, pkgInput).fold(
                onSuccess = {
                    activities = it
                    onOutput("Found ${it.size} activities in $pkgInput")
                },
                onFailure = { onOutput(it.message ?: "Failed to query activities") }
            )
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = pkgInput,
            onValueChange = { pkgInput = it },
            label = { Text("Target package (e.g. com.android.settings)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_activity_pkg_input")
        )
        DockCompactPrimaryButton(
            onClick = { scan() },
            enabled = isReady && !busy && pkgInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("local_adb_activity_scan_btn")
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (busy) "Scanning…" else "List Activities", fontWeight = FontWeight.Bold)
        }
        activities.forEach { component ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = component.substringAfter('/'),
                        style = MonoTextStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    DockCompactTonalButton(
                        onClick = {
                            scope.launch {
                                LocalAdbShellEngine.launchActivity(exec, component).fold(
                                    onSuccess = { onOutput(it.ifBlank { "Launched $component" }) },
                                    onFailure = { onOutput(it.message ?: "Launch failed") }
                                )
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_launch_activity_${component.hashCode()}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run")
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalAdbHideAppsPane(
    initialPackage: String,
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pkgInput by remember(initialPackage) { mutableStateOf(initialPackage) }
    var hiddenApps by remember { mutableStateOf<List<LocalAdbPackageEntry>>(emptyList()) }

    fun loadHidden() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.listPackages(exec, LocalAdbPackageFilter.DISABLED, includeUid = false).fold(
                onSuccess = {
                    hiddenApps = it
                    onOutput("${it.size} hidden/disabled apps")
                },
                onFailure = { onOutput(it.message ?: "Failed to read disabled apps") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) loadHidden() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = pkgInput,
            onValueChange = { pkgInput = it },
            label = { Text("Package to hide or restore") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_hide_pkg_input")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockCompactPrimaryButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setPackageHidden(exec, pkgInput, hide = true).fold(
                            onSuccess = { onOutput(it.ifBlank { "Hidden $pkgInput" }); loadHidden() },
                            onFailure = { onOutput(it.message ?: "Hide failed") }
                        )
                    }
                },
                enabled = isReady && pkgInput.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("local_adb_hide_apply_btn")
            ) { Text("Hide (Disable)", fontWeight = FontWeight.Bold) }
            DockCompactOutlinedButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setPackageHidden(exec, pkgInput, hide = false).fold(
                            onSuccess = { onOutput(it.ifBlank { "Enabled $pkgInput" }); loadHidden() },
                            onFailure = { onOutput(it.message ?: "Enable failed") }
                        )
                    }
                },
                enabled = isReady && pkgInput.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("local_adb_unhide_apply_btn")
            ) { Text("Restore (Enable)", fontWeight = FontWeight.Bold) }
        }
        Text(
            text = "Currently Disabled / Hidden (${hiddenApps.size})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        hiddenApps.take(40).forEach { entry ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.packageName,
                        style = MonoTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    DockCompactTonalButton(
                        onClick = {
                            scope.launch {
                                LocalAdbShellEngine.setPackageHidden(exec, entry.packageName, hide = false).fold(
                                    onSuccess = { onOutput(it.ifBlank { "Restored ${entry.packageName}" }); loadHidden() },
                                    onFailure = { onOutput(it.message ?: "Restore failed") }
                                )
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_restore_${entry.packageName}")
                    ) { Text("Enable") }
                }
            }
        }
    }
}

@Composable
internal fun LocalAdbFirewallPane(
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var userApps by remember { mutableStateOf<List<LocalAdbPackageEntry>>(emptyList()) }
    var blockedUids by remember { mutableStateOf<Set<Int>>(emptySet()) }

    fun load() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.listFirewallBlockedUids(exec).onSuccess { blockedUids = it }
            LocalAdbShellEngine.listPackages(exec, LocalAdbPackageFilter.USER, includeUid = true).fold(
                onSuccess = {
                    userApps = it
                    onOutput("Firewall ready: ${blockedUids.size} restricted UIDs")
                },
                onFailure = { onOutput(it.message ?: "Failed to query netpolicy") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) load() }

    val visible = remember(userApps, search) {
        val q = search.trim().lowercase()
        (if (q.isEmpty()) userApps else userApps.filter { it.packageName.lowercase().contains(q) }).take(40)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Controls Android NetPolicy background/metered network blacklist per UID without VPN or root.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Filter user apps") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_firewall_search")
        )
        visible.forEach { app ->
            val uid = app.uid ?: return@forEach
            val isBlocked = uid in blockedUids
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isBlocked) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.packageName, style = MonoTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("UID $uid • ${if (isBlocked) "Restricted" else "Allowed"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DockCompactOutlinedButton(
                        onClick = {
                            scope.launch {
                                LocalAdbShellEngine.setFirewallBlockedUid(exec, uid, !isBlocked).fold(
                                    onSuccess = {
                                        onOutput("${if (!isBlocked) "Blocked" else "Allowed"} background data for ${app.packageName} (UID $uid)")
                                        load()
                                    },
                                    onFailure = { onOutput(it.message ?: "NetPolicy update failed") }
                                )
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_firewall_toggle_$uid")
                    ) {
                        Text(if (isBlocked) "Allow" else "Block")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalAdbPermissionHistoryPane(
    initialPackage: String,
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pkgInput by remember(initialPackage) { mutableStateOf(initialPackage.ifBlank { "com.android.chrome" }) }
    val commonPerms = listOf(
        "CAMERA" to "android.permission.CAMERA",
        "MIC" to "android.permission.RECORD_AUDIO",
        "LOCATION" to "android.permission.ACCESS_FINE_LOCATION",
        "NOTIFS" to "android.permission.POST_NOTIFICATIONS"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = pkgInput,
            onValueChange = { pkgInput = it },
            label = { Text("Package for AppOps & runtime permissions") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_perm_pkg_input")
        )
        DockCompactPrimaryButton(
            onClick = {
                scope.launch {
                    LocalAdbShellEngine.fetchPermissionHistory(exec, pkgInput).fold(
                        onSuccess = { onOutput(it.ifBlank { "No AppOps entries returned" }) },
                        onFailure = { onOutput(it.message ?: "Failed to read AppOps") }
                    )
                }
            },
            enabled = isReady && pkgInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("local_adb_perm_fetch_btn")
        ) { Text("Inspect AppOps & Permission History", fontWeight = FontWeight.Bold) }

        Text("Quick Runtime Grant / Revoke", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        commonPerms.forEach { (shortLabel, fullPerm) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(shortLabel, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                DockCompactTonalButton(
                    onClick = {
                        scope.launch {
                            LocalAdbShellEngine.setRuntimePermission(exec, pkgInput, fullPerm, grant = true).fold(
                                onSuccess = { onOutput("Granted $shortLabel to $pkgInput") },
                                onFailure = { onOutput(it.message ?: "Grant failed") }
                            )
                        }
                    },
                    enabled = isReady && pkgInput.isNotBlank(),
                    modifier = Modifier.testTag("local_adb_perm_grant_${shortLabel.lowercase()}")
                ) { Text("Grant") }
                DockCompactOutlinedButton(
                    onClick = {
                        scope.launch {
                            LocalAdbShellEngine.setRuntimePermission(exec, pkgInput, fullPerm, grant = false).fold(
                                onSuccess = { onOutput("Revoked $shortLabel from $pkgInput") },
                                onFailure = { onOutput(it.message ?: "Revoke failed") }
                            )
                        }
                    },
                    enabled = isReady && pkgInput.isNotBlank(),
                    modifier = Modifier.testTag("local_adb_perm_revoke_${shortLabel.lowercase()}")
                ) { Text("Revoke") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalAdbAutostartPane(
    initialPackage: String,
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pkgInput by remember(initialPackage) { mutableStateOf(initialPackage) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = pkgInput,
            onValueChange = { pkgInput = it },
            label = { Text("Package name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_autostart_pkg_input")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockCompactPrimaryButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setAutostart(exec, pkgInput, allow = false).fold(
                            onSuccess = { onOutput("Restricted background autostart for $pkgInput") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady && pkgInput.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("local_adb_autostart_block_btn")
            ) { Text("Restrict Auto", fontWeight = FontWeight.Bold) }
            DockCompactOutlinedButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setAutostart(exec, pkgInput, allow = true).fold(
                            onSuccess = { onOutput("Allowed background autostart for $pkgInput") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady && pkgInput.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("local_adb_autostart_allow_btn")
            ) { Text("Allow Auto", fontWeight = FontWeight.Bold) }
        }
        Text("App Standby Bucket", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("active", "working_set", "frequent", "rare", "restricted").forEach { bucket ->
                DockCompactOutlinedButton(
                    onClick = {
                        scope.launch {
                            LocalAdbShellEngine.setStandbyBucket(exec, pkgInput, bucket).fold(
                                onSuccess = { onOutput("Set $pkgInput standby bucket -> $bucket") },
                                onFailure = { onOutput(it.message ?: "Standby update failed") }
                            )
                        }
                    },
                    enabled = isReady && pkgInput.isNotBlank(),
                    modifier = Modifier.testTag("local_adb_bucket_$bucket")
                ) { Text(bucket) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalAdbAppActionsPane(
    initialPackage: String,
    isReady: Boolean,
    exec: LocalAdbShellExecutor,
    onOutput: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pkgInput by remember(initialPackage) { mutableStateOf(initialPackage) }
    var pendingConfirm by remember { mutableStateOf<LocalAdbAppAction?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = pkgInput,
            onValueChange = { pkgInput = it },
            label = { Text("Package name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_app_actions_pkg_input")
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalAdbAppAction.entries.forEach { action ->
                DockCompactOutlinedButton(
                    onClick = {
                        if (action.destructive) {
                            pendingConfirm = action
                        } else {
                            scope.launch {
                                LocalAdbShellEngine.runAppAction(exec, pkgInput, action).fold(
                                    onSuccess = { onOutput(it.ifBlank { "${action.label} OK" }) },
                                    onFailure = { onOutput(it.message ?: "${action.label} failed") }
                                )
                            }
                        }
                    },
                    enabled = isReady && pkgInput.isNotBlank(),
                    modifier = Modifier.testTag("local_adb_app_action_${action.name.lowercase()}")
                ) { Text(action.label) }
            }
        }
        pendingConfirm?.let { act ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        text = "Confirm ${act.label} on $pkgInput?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    DockCompactPrimaryButton(
                        onClick = {
                            pendingConfirm = null
                            scope.launch {
                                LocalAdbShellEngine.runAppAction(exec, pkgInput, act).fold(
                                    onSuccess = { onOutput(it.ifBlank { "${act.label} OK" }) },
                                    onFailure = { onOutput(it.message ?: "${act.label} failed") }
                                )
                            }
                        },
                        modifier = Modifier.testTag("local_adb_app_action_confirm")
                    ) { Text("Confirm") }
                }
            }
        }
    }
}

@Composable
internal fun LocalAdbAppInstallerPane(
    isReady: Boolean,
    isInstallingApk: Boolean,
    installStatus: String?,
    onPickApkToInstallViaShizuku: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.shizuku_install_apk_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DockCompactPrimaryButton(
            onClick = onPickApkToInstallViaShizuku,
            enabled = isReady && !isInstallingApk,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_installer_pick_btn")
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (isInstallingApk) R.string.action_shizuku_installing_apk
                    else R.string.action_shizuku_install_apk_play_tag
                ),
                fontWeight = FontWeight.Bold
            )
        }
        if (!installStatus.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = installStatus,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
