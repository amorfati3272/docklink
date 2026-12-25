package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.adb.AdbTcpClient
import com.example.core.adb.ShizukuBridge
import com.example.core.automation.AutomationRoutine
import com.example.core.automation.AutomationRoutineRunner
import com.example.core.automation.AutomationStep
import com.example.core.automation.AutomationStepType
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.SelfHostedAltIpsConfig
import com.example.core.integrations.WakeOnLanClient
import com.example.core.link.DarkModeState
import com.example.core.link.DndMode
import com.example.core.link.VolumeStreamType
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModuleManager
import com.example.core.remotetools.RemoteFileEntry
import com.example.core.remotetools.RemoteToolProtocol
import com.example.core.remotetools.RemoteToolsClient
import com.example.core.remotetools.RemoteToolsConfig
import com.example.core.syncthing.SyncthingClient
import com.example.core.syncthing.SyncthingConfig
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetManager
import com.example.core.wireguard.EmbeddedWireGuardConfig
import com.example.core.wireguard.EmbeddedWireGuardManager
import com.example.data.DockPreferences
import com.example.data.DockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Coordinates Tailnet, WireGuard, Syncthing, SSH/SFTP/FTP/WebDAV Remote Tools,
 * Self-Hosted Alt IPs, and Automation Routines on behalf of DockViewModel.
 */
internal class RemoteNetworkAndToolsDelegate(
    private val app: Application,
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val settingsProvider: () -> DockSettings,
    private val adbClient: AdbTcpClient,
    private val shizukuBridge: ShizukuBridge,
    private val deviceLink: DeviceLinkDelegate,
    private val embeddedTailnetManager: EmbeddedTailnetManager,
    private val embeddedWireGuardManager: EmbeddedWireGuardManager,
    private val syncthingClient: SyncthingClient,
    private val remoteToolsClient: RemoteToolsClient,
    private val featureModuleManager: FeatureModuleManager,
    private val ecosystemLauncher: EcosystemLauncher,
    private val automationRunner: AutomationRoutineRunner,
    private val onInstallFeatureModule: (String) -> Unit,
    private val onSelectRemoteMode: (RemoteMode) -> Unit,
    private val onSendHidKeyTap: suspend (Byte, Byte) -> Boolean,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    @Volatile
    private var vpnConsentRequester: ((Intent) -> Unit)? = null

    fun setVpnConsentRequester(requester: ((Intent) -> Unit)?) {
        vpnConsentRequester = requester
    }

    fun onVpnConsentResult(granted: Boolean) {
        if (embeddedWireGuardManager.hasPendingConsent()) {
            embeddedWireGuardManager.resumePendingConsent(granted)
        }
        if (embeddedTailnetManager.hasPendingConsent()) {
            embeddedTailnetManager.resumePendingConsent(granted)
        }
    }

    // --- Tailnet ---
    fun setTailnetRoutingPreference(pref: ClientRoutingPreference) {
        scope.launch(Dispatchers.IO) {
            preferences.setTailnetRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && embeddedTailnetManager.state.value.isConnected) {
                embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
            }
        }
    }

    fun updateEmbeddedTailnetConfig(
        config: EmbeddedTailnetConfig,
        reconnectIfConnected: Boolean = false
    ) {
        scope.launch(Dispatchers.IO) {
            preferences.setEmbeddedTailnetConfig(config)
            if (reconnectIfConnected &&
                (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting)
            ) {
                embeddedTailnetManager.connect(
                    config = config,
                    onNeedVpnConsent = vpnConsentRequester
                ) { msg -> logEvent("TAILNET", msg) }
                showBanner("Tailnet settings applied & reconnecting")
            } else {
                showBanner("Tailnet settings saved")
            }
        }
    }

    fun toggleEmbeddedTailnet() {
        if (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting) {
            embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
            showBanner("Embedded Tailnet disconnected")
        } else {
            if (!featureModuleManager.state.value.tailnet.isReady) {
                onInstallFeatureModule(DynamicModuleIds.FEATURE_TAILNET)
            }
            embeddedTailnetManager.connect(
                config = settingsProvider().embeddedTailnetConfig,
                onNeedVpnConsent = vpnConsentRequester
            ) { msg ->
                logEvent("TAILNET", msg)
            }
            scope.launch(Dispatchers.IO) {
                if (settingsProvider().tailnetRoutingPreference == ClientRoutingPreference.EXTERNAL_APP) {
                    preferences.setTailnetRoutingPreference(ClientRoutingPreference.EMBEDDED)
                }
            }
        }
    }

    fun launchInstalledTailscaleApp() {
        val ok = ecosystemLauncher.launchPackageOrFallback(
            EcosystemLauncher.PKG_TAILSCALE,
            EcosystemLauncher.URL_TAILSCALE_STORE
        )
        if (!ok) showBanner("Could not open Tailscale")
    }

    // --- WireGuard ---
    fun setWireGuardRoutingPreference(pref: ClientRoutingPreference) {
        scope.launch(Dispatchers.IO) {
            preferences.setWireGuardRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && embeddedWireGuardManager.state.value.isConnected) {
                embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
            }
        }
    }

    fun updateEmbeddedWireGuardConfig(
        config: EmbeddedWireGuardConfig,
        reconnectIfConnected: Boolean = false
    ) {
        scope.launch(Dispatchers.IO) {
            preferences.setWireGuardConfig(config)
            if (reconnectIfConnected &&
                (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting)
            ) {
                embeddedWireGuardManager.connect(
                    config = config,
                    onNeedVpnConsent = vpnConsentRequester
                ) { msg -> logEvent("WIREGUARD", msg) }
                showBanner("WireGuard settings applied & reconnecting")
            } else {
                showBanner("WireGuard settings saved")
            }
        }
    }

    fun toggleEmbeddedWireGuard() {
        if (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting) {
            embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
            showBanner("Embedded WireGuard disconnected")
        } else {
            if (!featureModuleManager.state.value.wireguard.isReady) {
                onInstallFeatureModule(DynamicModuleIds.FEATURE_WIREGUARD)
            }
            embeddedWireGuardManager.connect(
                config = settingsProvider().wireguardConfig,
                onNeedVpnConsent = vpnConsentRequester
            ) { msg ->
                logEvent("WIREGUARD", msg)
            }
            scope.launch(Dispatchers.IO) {
                if (settingsProvider().wireguardRoutingPreference == ClientRoutingPreference.EXTERNAL_APP) {
                    preferences.setWireGuardRoutingPreference(ClientRoutingPreference.EMBEDDED)
                }
            }
        }
    }

    fun launchInstalledWireGuardApp() {
        val ok = ecosystemLauncher.openWireGuardApp()
        if (!ok) showBanner("Could not open WireGuard")
    }

    // --- Syncthing ---
    fun setSyncthingRoutingPreference(pref: ClientRoutingPreference) {
        scope.launch(Dispatchers.IO) {
            preferences.setSyncthingRoutingPreference(pref)
        }
    }

    fun updateSyncthingConfig(transform: (SyncthingConfig) -> SyncthingConfig) {
        val next = transform(settingsProvider().syncthingConfig)
        scope.launch(Dispatchers.IO) {
            preferences.setSyncthingConfig(next)
        }
    }

    fun refreshSyncthing() {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        syncthingClient.refresh(s.syncthingConfig, lanIp, tnIp, wgIp) { msg ->
            logEvent("SYNCTHING", msg)
        }
    }

    fun rescanSyncthing() {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        syncthingClient.triggerRescanAll(s.syncthingConfig, lanIp, tnIp, wgIp) { msg ->
            logEvent("SYNCTHING", msg)
            showBanner(msg)
        }
    }

    fun launchSyncthingApp() {
        val ok = ecosystemLauncher.openSyncthingApp(settingsProvider().syncthingConfig.preferredAppPackage)
        if (!ok) showBanner("Install Syncthing-Fork")
    }

    // --- Self-Hosted Alt IPs ---
    fun updateSelfHostedAltIps(transform: (SelfHostedAltIpsConfig) -> SelfHostedAltIpsConfig) {
        val next = transform(settingsProvider().selfHostedAltIps)
        scope.launch(Dispatchers.IO) {
            preferences.setSelfHostedAltIps(next)
        }
    }

    // --- SSH / SFTP / FTP / WebDAV ---
    fun updateRemoteToolsConfig(transform: (RemoteToolsConfig) -> RemoteToolsConfig) {
        val next = transform(settingsProvider().remoteToolsConfig)
        scope.launch(Dispatchers.IO) {
            preferences.setRemoteToolsConfig(next)
        }
    }

    fun runRemoteToolAction(overrideProtocol: RemoteToolProtocol? = null) {
        if (!featureModuleManager.state.value.remoteTools.isReady) {
            showBanner("Enable SSH / SFTP / FTP / WebDAV add-on first")
            return
        }
        val s = settingsProvider()
        val activeCfg = if (overrideProtocol != null && s.remoteToolsConfig.protocol != overrideProtocol) {
            val updated = s.remoteToolsConfig.copy(protocol = overrideProtocol, port = overrideProtocol.defaultPort)
            scope.launch(Dispatchers.IO) { preferences.setRemoteToolsConfig(updated) }
            updated
        } else {
            s.remoteToolsConfig
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.connectOrList(activeCfg, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun launchExternalSshApp() {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val host = s.remoteToolsConfig.resolveHost(lanIp, tnIp, wgIp)
        val ok = ecosystemLauncher.openSshClient(host, s.remoteToolsConfig.port, s.remoteToolsConfig.username)
        if (!ok) showBanner("Install ConnectBot or Termux")
    }

    fun executeRemoteSshCommand(command: String) {
        val s = settingsProvider()
        val activeCfg = s.remoteToolsConfig.copy(
            protocol = RemoteToolProtocol.SSH,
            port = if (s.remoteToolsConfig.protocol == RemoteToolProtocol.SSH) s.remoteToolsConfig.port else 22
        )
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.executeSshCommand(activeCfg, command, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun navigateRemoteToolsPath(newPath: String) {
        val s = settingsProvider()
        val updated = s.remoteToolsConfig.copy(remotePath = newPath.ifBlank { "/" })
        scope.launch(Dispatchers.IO) { preferences.setRemoteToolsConfig(updated) }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.connectOrList(updated, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun uploadRemoteToolsFile(fileName: String, bytes: ByteArray) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.uploadFile(s.remoteToolsConfig, fileName, bytes, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun uploadRemoteToolsUri(uri: Uri) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val cr = app.contentResolver
        var fileName = "upload.bin"
        var fileSize = -1L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) fileSize = c.getLong(sizeIdx)
                }
            }
        }
        remoteToolsClient.uploadFileStream(
            config = s.remoteToolsConfig,
            fileName = fileName,
            contentLength = fileSize,
            openInputStream = { cr.openInputStream(uri) },
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun downloadRemoteToolsFile(
        entry: RemoteFileEntry,
        onDownloaded: (fileName: String, bytes: ByteArray) -> Unit
    ) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.downloadFile(
            config = s.remoteToolsConfig,
            entry = entry,
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp,
            onDownloaded = onDownloaded
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun downloadRemoteToolsToUri(entry: RemoteFileEntry, uri: Uri) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val cr = app.contentResolver
        remoteToolsClient.downloadFileStream(
            config = s.remoteToolsConfig,
            entry = entry,
            openOutputStream = { cr.openOutputStream(uri) },
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun trustPendingSshHostKey() {
        remoteToolsClient.trustPendingHostKey { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun createRemoteToolsFolder(folderName: String) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.createDirectory(s.remoteToolsConfig, folderName, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun deleteRemoteToolsEntry(entry: RemoteFileEntry) {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.deleteEntry(s.remoteToolsConfig, entry, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    // --- Automation Routines Engine ---

    fun runAutomationRoutine(routine: AutomationRoutine) {
        automationRunner.runRoutine(
            routine = routine,
            executor = { step -> executeAutomationStep(step) },
            onComplete = { _, summary ->
                logEvent("AUTOMATION", summary)
                showBanner(summary)
            }
        )
    }

    fun cancelAutomationRoutine() {
        automationRunner.cancel()
        showBanner("Automation routine cancelled")
    }

    fun addCustomAutomationRoutine(
        name: String,
        description: String,
        steps: List<AutomationStep>
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || steps.isEmpty()) return
        val routine = AutomationRoutine(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName,
            description = description.trim(),
            steps = steps,
            isBuiltIn = false
        )
        scope.launch(Dispatchers.IO) {
            val current = settingsProvider().automationRoutines.filterNot { it.isBuiltIn }
            preferences.setCustomAutomationRoutines(current + routine)
            logEvent("AUTOMATION", "Saved routine '$cleanName' (${steps.size} steps)")
            showBanner("Saved routine '$cleanName'")
        }
    }

    fun deleteCustomAutomationRoutine(routineId: String) {
        scope.launch(Dispatchers.IO) {
            val updated = settingsProvider().automationRoutines
                .filterNot { it.isBuiltIn || it.id == routineId }
            preferences.setCustomAutomationRoutines(updated)
            showBanner("Deleted custom routine")
        }
    }

    internal suspend fun executeAutomationStep(step: AutomationStep): Result<String> {
        return when (step.type) {
            AutomationStepType.WAKE_ON_LAN -> {
                val mac = step.arg1.trim().ifBlank { settingsProvider().homePcMacAddress }
                val bcast = step.arg2.trim().ifBlank { settingsProvider().homePcBroadcastIp }
                if (mac.isBlank()) {
                    Result.failure(IllegalStateException("Configure Home PC MAC in Settings or routine step"))
                } else {
                    WakeOnLanClient.sendMagicPacket(mac, bcast, settingsProvider().homePcWolPort)
                        .map { "Sent Wake-on-LAN to $mac" }
                }
            }
            AutomationStepType.SHELL_COMMAND -> {
                val cmd = step.arg1.trim()
                if (cmd.isBlank()) Result.failure(IllegalArgumentException("Empty shell command"))
                else if (adbClient.isConnected()) adbClient.shell(cmd, 8_000L)
                else if (shizukuBridge.refreshStatus().isReady) shizukuBridge.runShell(cmd)
                else Result.failure(IllegalStateException("Connect Wireless ADB or activate Shizuku / Embedded Local ADB"))
            }
            AutomationStepType.LAUNCH_APP -> {
                val pkg = step.arg1.trim()
                if (pkg.isBlank()) Result.failure(IllegalArgumentException("Package name required"))
                else deviceLink.launchAppSuspending(pkg)
            }
            AutomationStepType.SET_VOLUME -> {
                val vol = step.arg1.trim().toIntOrNull()?.coerceIn(0, 15)
                    ?: return Result.failure(IllegalArgumentException("Invalid volume level: ${step.arg1}"))
                deviceLink.setVolumeSuspending(VolumeStreamType.MEDIA, vol)
            }
            AutomationStepType.SET_DARK_MODE -> {
                val mode = when (step.arg1.trim().lowercase(Locale.US)) {
                    "yes", "on", "dark", "true" -> DarkModeState.YES
                    "no", "off", "light", "false" -> DarkModeState.NO
                    else -> DarkModeState.AUTO
                }
                deviceLink.setDarkModeSuspending(mode)
            }
            AutomationStepType.SET_DND -> {
                val dnd = when (step.arg1.trim().lowercase(Locale.US)) {
                    "priority" -> DndMode.PRIORITY
                    "alarms" -> DndMode.ALARMS
                    "silence", "none" -> DndMode.SILENCE
                    else -> DndMode.OFF
                }
                deviceLink.setDndModeSuspending(dnd)
            }
            AutomationStepType.QUICK_TOGGLE -> {
                val key = step.arg1.trim().lowercase(Locale.US)
                if (key.isBlank()) {
                    Result.failure(IllegalArgumentException("Toggle key required"))
                } else {
                    val enable = step.arg2.trim().lowercase(Locale.US) !in setOf("off", "false", "0")
                    deviceLink.toggleQuickSettingSuspending(key, enable)
                }
            }
            AutomationStepType.HID_KEY_COMBO -> {
                val usage = step.arg1.trim().toIntOrNull()?.toByte() ?: 0x28.toByte()
                val mods = step.arg2.trim().toIntOrNull()?.toByte() ?: 0.toByte()
                val sent = onSendHidKeyTap(usage, mods)
                if (sent) {
                    Result.success("Sent HID key usage=$usage mod=$mods")
                } else {
                    Result.failure(IllegalStateException("Connect Bluetooth HID host first"))
                }
            }
            AutomationStepType.START_REMOTE_MODE -> {
                val mode = RemoteMode.fromId(step.arg1.trim())
                onSelectRemoteMode(mode)
                Result.success("Selected mode ${mode.title}")
            }
            AutomationStepType.DELAY_MS -> Result.success("Waited")
        }
    }
}
