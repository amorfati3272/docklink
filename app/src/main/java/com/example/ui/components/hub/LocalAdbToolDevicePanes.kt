package com.example.ui.components.hub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.DockCompactOutlinedButton
import com.example.ui.components.DockCompactPrimaryButton
import com.example.ui.components.DockCompactTonalButton
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.LockOpen
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun LocalAdbToolDetailDialog(
    tool: LocalAdbToolId,
    initialPackage: String,
    isReady: Boolean,
    isInstallingApk: Boolean,
    installStatus: String?,
    onPickApkToInstallViaShizuku: () -> Unit,
    onRunShell: LocalAdbShellExecutor,
    onSwitchTool: (LocalAdbToolId, String) -> Unit,
    onDismiss: () -> Unit,
    targetBadge: String? = null,
    notReadyHint: String? = null
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    var outputLog by remember(tool) { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .testTag("local_adb_tool_dialog_${tool.testTagId}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(7.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (targetBadge.isNullOrBlank()) stringResource(tool.titleRes)
                            else "${stringResource(tool.titleRes)} ($targetBadge)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(tool.subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("local_adb_tool_dialog_close")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isReady) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = notReadyHint ?: stringResource(R.string.local_adb_connect_first_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    when (tool) {
                        LocalAdbToolId.DEVICE_INFO -> LocalAdbDeviceInfoPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.MORE_APPS -> LocalAdbMoreAppsPane(isReady, onRunShell, onSwitchTool) { outputLog = it }
                        LocalAdbToolId.FILES -> LocalAdbFilesPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.ROTATION -> LocalAdbRotationPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.DISPLAY -> LocalAdbDisplayPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.ACCESSIBILITY -> LocalAdbAccessibilityPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.ACTIVITY_LAUNCHER -> LocalAdbActivityLauncherPane(initialPackage, isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.HIDE_APPS -> LocalAdbHideAppsPane(initialPackage, isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.LOGS -> LocalAdbLogsPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.FIREWALL -> LocalAdbFirewallPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.POWER -> LocalAdbPowerPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.QS_TILES -> LocalAdbQsTilesPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.PERMISSION_HISTORY -> LocalAdbPermissionHistoryPane(initialPackage, isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.SHELL -> LocalAdbShellConsolePane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.FORCE_DARK -> LocalAdbForceDarkPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.AUTOSTART -> LocalAdbAutostartPane(initialPackage, isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.VOLUME_LOCK -> LocalAdbVolumeLockPane(isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.APP_ACTIONS -> LocalAdbAppActionsPane(initialPackage, isReady, onRunShell) { outputLog = it }
                        LocalAdbToolId.APP_INSTALLER -> LocalAdbAppInstallerPane(isReady, isInstallingApk, installStatus, onPickApkToInstallViaShizuku)
                        LocalAdbToolId.WIFI_INFO -> LocalAdbWifiInfoPane(isReady, onRunShell) { outputLog = it }
                    }

                    if (outputLog.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Shell Output", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Local ADB Output", outputLog))
                                        },
                                        modifier = Modifier.testTag("local_adb_copy_output_btn")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy output", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = outputLog.take(4000),
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbRotationPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var autoRotate by remember { mutableStateOf(true) }
    var userRotation by remember { mutableIntStateOf(0) }

    LaunchedEffect(isReady) {
        if (isReady) {
            LocalAdbShellEngine.readRotation(exec).onSuccess { (auto, rot) ->
                autoRotate = auto
                userRotation = rot
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-Rotate Screen", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Switch(
                checked = autoRotate,
                enabled = isReady,
                onCheckedChange = { checked ->
                    autoRotate = checked
                    scope.launch {
                        LocalAdbShellEngine.applyRotation(exec, checked, userRotation).fold(
                            onSuccess = { onOutput("Auto-rotate = $checked") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                modifier = Modifier.testTag("local_adb_rotation_auto_switch")
            )
        }
        Text("Force Orientation (Locks Auto-Rotate Off)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "0° Portrait", 1 to "90° Landscape", 2 to "180° Reverse", 3 to "270° Rev-Land").forEach { (rot, label) ->
                FilterChip(
                    selected = !autoRotate && userRotation == rot,
                    enabled = isReady,
                    onClick = {
                        autoRotate = false
                        userRotation = rot
                        scope.launch {
                            LocalAdbShellEngine.applyRotation(exec, autoRotate = false, userRotation = rot).fold(
                                onSuccess = { onOutput("Locked orientation -> $label") },
                                onFailure = { onOutput(it.message ?: "Rotation failed") }
                            )
                        }
                    },
                    label = { Text(label) },
                    modifier = Modifier.testTag("local_adb_rotation_$rot")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbDisplayPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var customSize by remember { mutableStateOf("1080x2400") }
    var customDpi by remember { mutableStateOf("420") }

    fun runDisplay(cmd: String, label: String) {
        scope.launch {
            exec(cmd).fold(
                onSuccess = { onOutput("$label\n${it.trim()}".trim()) },
                onFailure = { onOutput(it.message ?: "$label failed") }
            )
        }
    }

    LaunchedEffect(isReady) {
        if (isReady) {
            LocalAdbShellEngine.readDisplayInfo(exec).onSuccess { onOutput(it) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Resolution Presets (wm size)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("720x1600", "1080x2400", "1440x3200", "reset").forEach { preset ->
                DockCompactOutlinedButton(
                    onClick = { runDisplay("wm size $preset", "wm size $preset") },
                    enabled = isReady,
                    modifier = Modifier.testTag("local_adb_display_size_$preset")
                ) { Text(if (preset == "reset") "Reset Size" else preset) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customSize,
                onValueChange = { customSize = it.filter { c -> c.isDigit() || c == 'x' } },
                label = { Text("Custom WxH") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_display_custom_size")
            )
            DockCompactTonalButton(
                onClick = { runDisplay("wm size $customSize", "Set size $customSize") },
                enabled = isReady && customSize.contains('x'),
                modifier = Modifier.testTag("local_adb_display_apply_size")
            ) { Text("Apply") }
        }
        Text("Density / DPI (wm density)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("320", "400", "480", "reset").forEach { dpi ->
                DockCompactOutlinedButton(
                    onClick = { runDisplay("wm density $dpi", "wm density $dpi") },
                    enabled = isReady,
                    modifier = Modifier.testTag("local_adb_display_dpi_$dpi")
                ) { Text(if (dpi == "reset") "Reset DPI" else "$dpi dpi") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customDpi,
                onValueChange = { customDpi = it.filter(Char::isDigit).take(4) },
                label = { Text("Custom DPI") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_display_custom_dpi")
            )
            DockCompactTonalButton(
                onClick = { runDisplay("wm density $customDpi", "Set DPI $customDpi") },
                enabled = isReady && (customDpi.toIntOrNull() ?: 0) in 120..960,
                modifier = Modifier.testTag("local_adb_display_apply_dpi")
            ) { Text("Apply") }
        }
        Text("Refresh Rate & Stay Awake", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(60, 90, 120).forEach { hz ->
                DockCompactOutlinedButton(
                    onClick = { runDisplay("settings put system peak_refresh_rate $hz && settings put system min_refresh_rate $hz", "Refresh -> ${hz}Hz") },
                    enabled = isReady,
                    modifier = Modifier.testTag("local_adb_display_hz_$hz")
                ) { Text("${hz} Hz") }
            }
            DockCompactTonalButton(
                onClick = { runDisplay("svc power stayon usb", "Stay Awake (USB)") },
                enabled = isReady,
                modifier = Modifier.testTag("local_adb_display_stayon_usb")
            ) { Text("Stay On (USB)") }
            DockCompactOutlinedButton(
                onClick = { runDisplay("svc power stayon false", "Stay Awake Off") },
                enabled = isReady,
                modifier = Modifier.testTag("local_adb_display_stayon_off")
            ) { Text("Stay On Off") }
        }
    }
}

@Composable
private fun LocalAdbAccessibilityPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var services by remember { mutableStateOf<List<String>>(emptyList()) }
    var newComponent by remember { mutableStateOf("") }

    fun load() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.readAccessibilityServices(exec).fold(
                onSuccess = {
                    services = it
                    onOutput("${it.size} enabled accessibility service(s)")
                },
                onFailure = { onOutput(it.message ?: "Failed to read accessibility services") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) load() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Manage enabled Android accessibility services via secure settings shell (no Accessibility permission declared by DockLink).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newComponent,
                onValueChange = { newComponent = it },
                label = { Text("pkg/.AccessibilityService") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_a11y_input")
            )
            DockCompactPrimaryButton(
                onClick = {
                    val next = (services + newComponent.trim()).distinct()
                    scope.launch {
                        LocalAdbShellEngine.writeAccessibilityServices(exec, next).fold(
                            onSuccess = { newComponent = ""; onOutput("Enabled service"); load() },
                            onFailure = { onOutput(it.message ?: "Update failed") }
                        )
                    }
                },
                enabled = isReady && newComponent.contains('/'),
                modifier = Modifier.testTag("local_adb_a11y_add_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        services.forEach { svc ->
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
                    Text(svc, style = MonoTextStyle, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            val next = services.filterNot { it == svc }
                            scope.launch {
                                LocalAdbShellEngine.writeAccessibilityServices(exec, next).fold(
                                    onSuccess = { onOutput("Disabled $svc"); load() },
                                    onFailure = { onOutput(it.message ?: "Disable failed") }
                                )
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_a11y_remove_${svc.hashCode()}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove service", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbLogsPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf("W") }
    var tagFilter by remember { mutableStateOf("") }

    fun fetch() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.fetchLogs(exec, level, tagFilter).fold(
                onSuccess = { onOutput(it.ifBlank { "(logcat empty)" }) },
                onFailure = { onOutput(it.message ?: "Logcat failed") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) fetch() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL" to "All", "E" to "Error", "W" to "Warn", "I" to "Info", "D" to "Debug").forEach { (key, label) ->
                FilterChip(
                    selected = level == key,
                    onClick = { level = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("local_adb_logs_level_$key")
                )
            }
        }
        OutlinedTextField(
            value = tagFilter,
            onValueChange = { tagFilter = it },
            label = { Text("Optional tag filter (e.g. ActivityManager)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_logs_tag_input")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockCompactPrimaryButton(
                onClick = { fetch() },
                enabled = isReady,
                modifier = Modifier.weight(1f).testTag("local_adb_logs_refresh_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Capture Logcat", fontWeight = FontWeight.Bold)
            }
            DockCompactOutlinedButton(
                onClick = {
                    scope.launch {
                        exec("logcat -c && echo Cleared logcat buffer").fold(
                            onSuccess = { onOutput(it) },
                            onFailure = { onOutput(it.message ?: "Clear failed") }
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.testTag("local_adb_logs_clear_btn")
            ) { Text("Clear") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbPowerPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var pendingReboot by remember { mutableStateOf<LocalAdbPowerAction?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalAdbPowerAction.entries.forEach { action ->
                DockCompactOutlinedButton(
                    onClick = {
                        if (action.needsConfirm) {
                            pendingReboot = action
                        } else {
                            scope.launch {
                                exec(action.command).fold(
                                    onSuccess = { onOutput(it.ifBlank { "${action.label} executed" }) },
                                    onFailure = { onOutput(it.message ?: "${action.label} failed") }
                                )
                            }
                        }
                    },
                    enabled = isReady,
                    modifier = Modifier.testTag("local_adb_power_${action.name.lowercase()}")
                ) { Text(action.label) }
            }
        }
        pendingReboot?.let { act ->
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
                        text = "Confirm ${act.label} now?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    DockCompactPrimaryButton(
                        onClick = {
                            pendingReboot = null
                            scope.launch {
                                exec(act.command).fold(
                                    onSuccess = { onOutput("${act.label} sent") },
                                    onFailure = { onOutput(it.message ?: "Failed") }
                                )
                            }
                        },
                        modifier = Modifier.testTag("local_adb_power_confirm_btn")
                    ) { Text("Reboot") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbQsTilesPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var tiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var newTile by remember { mutableStateOf("") }

    fun load() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.readQsTiles(exec).fold(
                onSuccess = {
                    tiles = it
                    onOutput("Loaded ${it.size} Quick Settings tiles")
                },
                onFailure = { onOutput(it.message ?: "Failed to read QS tiles") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) load() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DockCompactTonalButton(
                onClick = {
                    scope.launch {
                        exec("cmd statusbar expand-settings").fold(
                            onSuccess = { onOutput("Expanded Quick Settings panel") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.weight(1f).testTag("local_adb_qs_expand_btn")
            ) { Text("Expand QS") }
            DockCompactOutlinedButton(
                onClick = {
                    scope.launch {
                        exec("settings delete secure sysui_qs_tiles && echo Reset default QS tiles").fold(
                            onSuccess = { onOutput(it); load() },
                            onFailure = { onOutput(it.message ?: "Reset failed") }
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.weight(1f).testTag("local_adb_qs_reset_btn")
            ) { Text("Reset Defaults") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newTile,
                onValueChange = { newTile = it },
                label = { Text("Add tile (e.g. wifi, bt, flashlight)") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_qs_add_input")
            )
            DockCompactPrimaryButton(
                onClick = {
                    val next = (tiles + newTile.trim()).distinct()
                    scope.launch {
                        LocalAdbShellEngine.writeQsTiles(exec, next).fold(
                            onSuccess = { newTile = ""; onOutput("Added tile"); load() },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady && newTile.isNotBlank(),
                modifier = Modifier.testTag("local_adb_qs_add_btn")
            ) { Text("Add") }
        }
        Text("Tap a tile chip to remove it from Quick Settings:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tiles.forEach { tile ->
                FilterChip(
                    selected = true,
                    enabled = isReady && tiles.size > 1,
                    onClick = {
                        val next = tiles.filterNot { it == tile }
                        scope.launch {
                            LocalAdbShellEngine.writeQsTiles(exec, next).fold(
                                onSuccess = { onOutput("Removed tile: $tile"); load() },
                                onFailure = { onOutput(it.message ?: "Failed") }
                            )
                        }
                    },
                    label = { Text(tile.substringAfterLast('/')) },
                    modifier = Modifier.testTag("local_adb_qs_tile_${tile.hashCode()}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbShellConsolePane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var cmdInput by remember { mutableStateOf("id && getprop ro.product.model") }
    var busy by remember { mutableStateOf(false) }

    fun run(command: String) {
        if (!isReady || command.isBlank()) return
        scope.launch {
            busy = true
            exec(command).fold(
                onSuccess = { onOutput("$ $command\n${it.ifBlank { "(no output)" }}") },
                onFailure = { onOutput("$ $command\nERROR: ${it.message}") }
            )
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "id" to "id",
                "Battery" to "dumpsys battery",
                "IP Addr" to "ip -br addr",
                "Top Procs" to "ps -A | head -n 25",
                "Props" to "getprop ro.build.fingerprint"
            ).forEach { (label, preset) ->
                DockCompactOutlinedButton(
                    onClick = { cmdInput = preset; run(preset) },
                    enabled = isReady && !busy,
                    modifier = Modifier.testTag("local_adb_shell_preset_${label.lowercase().replace(' ', '_')}")
                ) { Text(label) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = cmdInput,
                onValueChange = { cmdInput = it },
                label = { Text("Local ADB shell command") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("local_adb_shell_cmd_input")
            )
            DockCompactPrimaryButton(
                onClick = { run(cmdInput) },
                enabled = isReady && !busy && cmdInput.isNotBlank(),
                modifier = Modifier.testTag("local_adb_shell_run_btn")
            ) {
                Icon(Icons.Filled.Send, contentDescription = "Run command", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalAdbForceDarkPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("System Night Mode (cmd uimode night)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("yes" to "Dark ON", "no" to "Light ON", "auto" to "Auto").forEach { (mode, label) ->
                DockCompactOutlinedButton(
                    onClick = {
                        scope.launch {
                            LocalAdbShellEngine.setForceDark(exec, nightMode = mode, forceHwuiDark = null).fold(
                                onSuccess = { onOutput(it.ifBlank { "Night mode -> $label" }) },
                                onFailure = { onOutput(it.message ?: "Failed") }
                            )
                        }
                    },
                    enabled = isReady,
                    modifier = Modifier.testTag("local_adb_dark_mode_$mode")
                ) { Text(label) }
            }
        }
        Text("Force Dark Rendering (HWUI Override)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockCompactPrimaryButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setForceDark(exec, nightMode = null, forceHwuiDark = true).fold(
                            onSuccess = { onOutput("Enabled debug.hwui.force_dark = true") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.weight(1f).testTag("local_adb_force_dark_on")
            ) { Text("Force Dark ON", fontWeight = FontWeight.Bold) }
            DockCompactOutlinedButton(
                onClick = {
                    scope.launch {
                        LocalAdbShellEngine.setForceDark(exec, nightMode = null, forceHwuiDark = false).fold(
                            onSuccess = { onOutput("Disabled debug.hwui.force_dark = false") },
                            onFailure = { onOutput(it.message ?: "Failed") }
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.weight(1f).testTag("local_adb_force_dark_off")
            ) { Text("Force Dark OFF", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun LocalAdbVolumeLockPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var volumes by remember { mutableStateOf<List<LocalAdbVolumeSnapshot>>(emptyList()) }
    var lockedStreams by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }

    fun load() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.readVolumes(exec).fold(
                onSuccess = { volumes = it },
                onFailure = { onOutput(it.message ?: "Failed to read volumes") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) load() }

    LaunchedEffect(isReady, lockedStreams) {
        if (!isReady || lockedStreams.isEmpty()) return@LaunchedEffect
        while (isActive) {
            delay(2_500L)
            lockedStreams.forEach { (stream, target) ->
                LocalAdbShellEngine.setStreamVolume(exec, stream, target)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Pin any volume stream via Local ADB. While locked, DockLink enforces the pinned level.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        volumes.forEach { snap ->
            val isLocked = lockedStreams.containsKey(snap.streamKey)
            val displayVal = lockedStreams[snap.streamKey] ?: snap.current
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("$displayVal / ${snap.max}", style = MonoTextStyle, color = MaterialTheme.colorScheme.primary)
                    }
                    DockCompactOutlinedButton(
                        onClick = {
                            val next = (displayVal - 1).coerceAtLeast(0)
                            scope.launch {
                                LocalAdbShellEngine.setStreamVolume(exec, snap.streamKey, next)
                                if (isLocked) lockedStreams = lockedStreams + (snap.streamKey to next)
                                load()
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_vol_minus_${snap.streamKey}")
                    ) { Text("-") }
                    DockCompactOutlinedButton(
                        onClick = {
                            val next = (displayVal + 1).coerceAtMost(snap.max)
                            scope.launch {
                                LocalAdbShellEngine.setStreamVolume(exec, snap.streamKey, next)
                                if (isLocked) lockedStreams = lockedStreams + (snap.streamKey to next)
                                load()
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_vol_plus_${snap.streamKey}")
                    ) { Text("+") }
                    DockCompactTonalButton(
                        onClick = {
                            lockedStreams = if (isLocked) {
                                onOutput("Unlocked ${snap.label} volume")
                                lockedStreams - snap.streamKey
                            } else {
                                onOutput("Locked ${snap.label} volume at $displayVal")
                                lockedStreams + (snap.streamKey to displayVal)
                            }
                        },
                        enabled = isReady,
                        modifier = Modifier.testTag("local_adb_vol_lock_${snap.streamKey}")
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = if (isLocked) "Unlock volume" else "Lock volume",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalAdbWifiInfoPane(isReady: Boolean, exec: LocalAdbShellExecutor, onOutput: (String) -> Unit) {
    val scope = rememberCoroutineScope()

    fun fetch() {
        if (!isReady) return
        scope.launch {
            LocalAdbShellEngine.fetchWifiInfo(exec).fold(
                onSuccess = { onOutput(it.ifBlank { "No Wi-Fi networks returned" }) },
                onFailure = { onOutput(it.message ?: "Failed to query Wi-Fi") }
            )
        }
    }

    LaunchedEffect(isReady) { if (isReady) fetch() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Lists saved Wi-Fi SSIDs, network IDs, and live link status via Local ADB shell (UID 2000). Plaintext PSK passwords remain protected by Android unless rooted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DockCompactPrimaryButton(
            onClick = { fetch() },
            enabled = isReady,
            modifier = Modifier.fillMaxWidth().testTag("local_adb_wifi_refresh_btn")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Refresh Saved Wi-Fi Networks", fontWeight = FontWeight.Bold)
        }
    }
}
