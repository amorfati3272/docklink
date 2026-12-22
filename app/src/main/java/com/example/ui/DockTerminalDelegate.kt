package com.example.ui

import android.content.Intent
import android.provider.Settings
import com.example.DockLinkApplication
import com.example.core.adb.AdbTcpClient
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.DeviceLinkState
import com.example.core.link.LinkCategory
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModuleManager
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.terminal.DockTerminalBridge
import com.example.core.terminal.DockTerminalContext
import com.example.core.terminal.DockTerminalInterpreter
import com.example.core.vnc.VncConfig
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.data.DockPreferences
import com.example.data.DockSettings
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Handles the multi-context interactive Dock Terminal interpreter, ADB shell relay,
 * terminal output buffers, and Termux / companion app launching from terminal aliases.
 */
internal class DockTerminalDelegate(
    private val app: DockLinkApplication,
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val adbClient: AdbTcpClient,
    private val ecosystemLauncher: EcosystemLauncher,
    private val featureModuleManager: FeatureModuleManager,
    private val embeddedTailnetStateProvider: () -> EmbeddedTailnetState,
    private val embeddedWireGuardStateProvider: () -> EmbeddedWireGuardState,
    private val uiState: MutableStateFlow<DockUiState>,
    private val settingsProvider: () -> DockSettings,
    private val savedDevicesProvider: () -> List<TargetDeviceEntity>,
    private val streamTelemetryProvider: () -> StreamTelemetry,
    private val moonlightSessionStateProvider: () -> MoonlightSessionState,
    private val hidStateProvider: () -> BluetoothHidState,
    private val linkTransportStateProvider: () -> LinkTransportState,
    private val deviceLinkStateProvider: () -> DeviceLinkState,
    private val deviceLink: DeviceLinkDelegate,
    private val onResetTargetDisplay: () -> Unit,
    private val onStopStreamSession: () -> Unit,
    private val onStartStreamSession: () -> Unit,
    private val onSendHidConsumerKey: (Int) -> Unit,
    private val onSendHidKeyTap: (Byte, Byte) -> Unit,
    private val onSendHidText: (String) -> Unit,
    private val onSendRemoteKey: (Int) -> Unit,
    private val onSendRemoteText: (String) -> Unit,
    private val onReleaseAllHidInputs: () -> Unit,
    private val onSelectRemoteMode: (RemoteMode) -> Unit,
    private val onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    private val onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    private val onUpdateSunshineEndpoint: (String, Int) -> Unit,
    private val onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    private val onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit,
    private val onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    private val onLaunchSteamBigPictureEmbedded: () -> Unit,
    private val onProbeOrConnectExtraRemote: (ExtraRemoteProtocol) -> Unit,
    private val onRemoveStreamMode: (modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) -> Unit,
    private val onSetFeatureModuleEnabled: (String, Boolean) -> Unit,
    private val onRestoreHiddenStreamModes: () -> Unit,
    private val onLaunchVncApp: () -> Unit,
    private val onLaunchRdpClient: (String) -> Unit,
    private val onLaunchChromeRemoteAppOrBrowser: () -> Unit,
    private val onOpenExternalUrl: (String, String) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {

    fun openExternalTermuxPackage(packageName: String?) {
        val opened = ecosystemLauncher.openTermux(packageName)
        if (!opened) showBanner("Install Termux from F-Droid or GitHub")
    }

    fun clearTerminalOutput(context: DockTerminalContext = DockTerminalContext.DOCK) {
        uiState.update { state ->
            val updatedMap = state.terminalOutputByContext + (context to emptyList())
            state.copy(
                adbShellOutput = if (context == DockTerminalContext.DOCK) emptyList() else state.adbShellOutput,
                terminalOutputByContext = updatedMap
            )
        }
    }

    fun appendTerminalLine(context: DockTerminalContext, line: String) {
        uiState.update { state ->
            val cur = state.terminalOutputByContext[context].orEmpty()
            val next = (cur + line).takeLast(60)
            val updatedMap = state.terminalOutputByContext + (context to next)
            state.copy(
                adbShellOutput = if (context == DockTerminalContext.DOCK) next else state.adbShellOutput,
                terminalOutputByContext = updatedMap
            )
        }
    }

    fun runAdbShellCommand(command: String) =
        runTerminalCommand(DockTerminalContext.DOCK, command)

    fun runTerminalCommand(context: DockTerminalContext, command: String) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val bridge = object : DockTerminalBridge {
                override val context: DockTerminalContext = context
                override val activeMode: RemoteMode
                    get() = uiState.value.streamConfig.mode
                override val streamConfig: StreamConfig
                    get() = uiState.value.streamConfig
                override val adbConnectedEndpoint: String?
                    get() = adbClient.connectedEndpoint.value
                override val termuxInstalled: Boolean
                    get() = uiState.value.installedStatus.termuxInstalled
                override val hiddenModeIds: Set<String>
                    get() = settingsProvider().globallyHiddenModeIds +
                        settingsProvider().extraRemoteConfig.hiddenProtocols.map { protoId ->
                            RemoteMode.fromExtraRemoteProtocol(ExtraRemoteProtocol.fromId(protoId)).id
                        }
                override val disabledModeIds: Set<String>
                    get() = buildSet {
                        val fm = featureModuleManager.state.value
                        if (!fm.moonlight.isReady) add(RemoteMode.MOONLIGHT.id)
                        if (!fm.freerdp.isReady) add(RemoteMode.RDP.id)
                        if (!fm.vnc.isReady) add(RemoteMode.VNC.id)
                        val extraDisabled = settingsProvider().extraRemoteConfig.disabledProtocols
                        if (RemoteMode.CHROME_REMOTE.id in extraDisabled) add(RemoteMode.CHROME_REMOTE.id)
                        ExtraRemoteProtocol.entries.forEach { proto ->
                            if (proto.id in extraDisabled) add(RemoteMode.fromExtraRemoteProtocol(proto).id)
                        }
                    }
                override val activeNetworkSummary: String
                    get() {
                        val tailnet = embeddedTailnetStateProvider()
                        val wg = embeddedWireGuardStateProvider()
                        return when {
                            tailnet.isConnected -> "Tailnet (${tailnet.assignedLabel.ifBlank { "online" }})"
                            wg.isConnected -> "WireGuard (${wg.assignedTunnelIp.ifBlank { "online" }})"
                            else -> "LAN / Direct"
                        }
                    }

                // Dock context
                override val savedDevicesSummary: List<String>
                    get() = savedDevicesProvider().map { "${it.name} (${it.host}:${it.adbPort})" }
                override fun resetTargetDisplay() = onResetTargetDisplay()

                // Stream context
                override val isStreaming: Boolean
                    get() = streamTelemetryProvider().isStreaming || moonlightSessionStateProvider().isStreaming
                override val streamTransportLabel: String
                    get() = streamTelemetryProvider().transportLabel
                override fun stopActiveStream() = onStopStreamSession()

                // Control context
                override val controlTransportSummary: String
                    get() {
                        val hid = hidStateProvider()
                        val moonlight = moonlightSessionStateProvider()
                        return when {
                            moonlight.isStreaming -> "Remote Desktop (LIVE)"
                            hid.connectedHostName != null -> "Bluetooth HID (${hid.connectedHostName})"
                            adbClient.connectedEndpoint.value != null -> "Wireless ADB (${adbClient.connectedEndpoint.value})"
                            hid.isRegistered -> "Bluetooth HID (Ready)"
                            else -> "Standby"
                        }
                    }
                override val hidHostSummary: String
                    get() {
                        val hid = hidStateProvider()
                        return hid.connectedHostName
                            ?: if (hid.isRegistered) "Registered (awaiting host)" else "Not registered"
                    }
                override fun sendControlKey(keyCode: Int) {
                    if (hidStateProvider().connectedHostName != null) {
                        val consumer = when (keyCode) {
                            3 -> BluetoothHidController.CONSUMER_HOME
                            4 -> BluetoothHidController.CONSUMER_BACK
                            else -> null
                        }
                        if (consumer != null) {
                            onSendHidConsumerKey(consumer)
                        } else {
                            val hidUsage: Byte? = when (keyCode) {
                                66 -> 0x28.toByte()
                                67 -> 0x2A.toByte()
                                111 -> 0x29.toByte()
                                19 -> 0x52.toByte()
                                20 -> 0x51.toByte()
                                21 -> 0x50.toByte()
                                22 -> 0x4F.toByte()
                                else -> null
                            }
                            if (hidUsage != null) {
                                onSendHidKeyTap(hidUsage, 0)
                            } else {
                                onSendRemoteKey(keyCode)
                            }
                        }
                    } else {
                        onSendRemoteKey(keyCode)
                    }
                }
                override fun sendControlText(text: String) {
                    if (hidStateProvider().connectedHostName != null) {
                        onSendHidText(text)
                    } else {
                        onSendRemoteText(text)
                    }
                }
                override fun sendControlMediaAction(action: String) {
                    if (hidStateProvider().connectedHostName != null) {
                        val usage = when (action) {
                            "play_pause" -> BluetoothHidController.CONSUMER_PLAY_PAUSE
                            "next" -> BluetoothHidController.CONSUMER_NEXT_TRACK
                            "prev" -> BluetoothHidController.CONSUMER_PREV_TRACK
                            "vol_up" -> BluetoothHidController.CONSUMER_VOL_UP
                            "vol_down" -> BluetoothHidController.CONSUMER_VOL_DOWN
                            "mute" -> BluetoothHidController.CONSUMER_MUTE
                            else -> BluetoothHidController.CONSUMER_PLAY_PAUSE
                        }
                        onSendHidConsumerKey(usage)
                    } else {
                        val adbKey = when (action) {
                            "play_pause" -> 85
                            "next" -> 87
                            "prev" -> 88
                            "vol_up" -> 24
                            "vol_down" -> 25
                            "mute" -> 164
                            else -> 85
                        }
                        onSendRemoteKey(adbKey)
                    }
                }
                override fun releaseAllControlInputs() = onReleaseAllHidInputs()

                // Link context
                override val linkPeerSummary: String
                    get() = linkTransportStateProvider().connectedPeer?.let { "${it.name} (${it.transport.shortLabel})" }
                        ?: adbClient.connectedEndpoint.value?.let { "Wireless ADB ($it)" }
                        ?: "offline"
                override val linkBatterySummary: String
                    get() = deviceLinkStateProvider().powerSystem.let { p ->
                        if (p.batteryPercent >= 0) "${p.batteryPercent}% (${p.chargingSource})" else "unknown"
                    }
                override val linkVolumeSummary: String
                    get() = deviceLinkStateProvider().soundMedia.volumes[VolumeStreamType.MEDIA]?.let {
                        "${it.current}/${it.max}"
                    } ?: "unknown"
                override val linkBrightnessSummary: String
                    get() = "${(deviceLinkStateProvider().display.brightness * 100 / 255).coerceIn(0, 100)}%"
                override fun linkSetVolume(level: Int) =
                    deviceLink.setVolume(VolumeStreamType.MEDIA, level)
                override fun linkSetBrightness(pct: Int) =
                    deviceLink.setBrightness((pct * 255 / 100).coerceIn(0, 255))
                override fun linkMediaAction(action: String) = deviceLink.sendMediaAction(action)
                override fun linkToggleFindDevice() = deviceLink.toggleFindDeviceRinging()
                override fun linkRefreshAll() {
                    LinkCategory.entries.forEach { cat ->
                        deviceLink.refreshCategory(cat, true)
                    }
                }

                override fun appendLine(line: String) = appendTerminalLine(context, line)
                override fun clearOutput() = clearTerminalOutput(context)

                override fun selectMode(mode: RemoteMode) = onSelectRemoteMode(mode)
                override fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig) =
                    onUpdateStreamConfig(transform)
                override fun updateMoonlightConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig) =
                    onUpdateMoonlightVPlusConfig(transform)
                override fun updateSunshineHost(host: String) =
                    onUpdateSunshineEndpoint(host, settingsProvider().sunshinePort)
                override fun updateFreeRdpConfig(transform: (FreeRdpConfig) -> FreeRdpConfig) =
                    onUpdateFreeRdpConfig(transform)
                override fun updateVncConfig(transform: (VncConfig) -> VncConfig) =
                    onUpdateVncConfig(transform)
                override fun updateExtraRemoteConfig(transform: (ExtraRemoteConfig) -> ExtraRemoteConfig) =
                    onUpdateExtraRemoteConfig(transform)

                override fun startActiveStream() = onStartStreamSession()
                override fun launchSteamEmbedded() = onLaunchSteamBigPictureEmbedded()
                override fun probeExtraRemote(protocol: ExtraRemoteProtocol) =
                    onProbeOrConnectExtraRemote(protocol)
                override fun openExternalTermux(): Boolean = ecosystemLauncher.openTermux()
                override fun openExternalApp(target: String): Result<String> =
                    launchExternalAppFromTerminal(target)

                override fun installModePackage(mode: RemoteMode) {
                    scope.launch(Dispatchers.IO) {
                        val cur = preferences.settingsFlow.first()
                        if (mode.id in cur.globallyHiddenModeIds) {
                            preferences.setGloballyHiddenModeIds(cur.globallyHiddenModeIds - mode.id)
                        }
                        val extraProto = mode.toExtraRemoteProtocolOrNull()
                        val extraCfg = cur.extraRemoteConfig
                        val nextHidden = if (extraProto != null) extraCfg.hiddenProtocols - extraProto.id else extraCfg.hiddenProtocols
                        val nextDisabled = extraCfg.disabledProtocols - mode.id - (extraProto?.id ?: "")
                        if (nextHidden != extraCfg.hiddenProtocols || nextDisabled != extraCfg.disabledProtocols) {
                            preferences.setExtraRemoteConfig(
                                extraCfg.copy(hiddenProtocols = nextHidden, disabledProtocols = nextDisabled)
                            )
                        }
                    }
                    when (mode) {
                        RemoteMode.MOONLIGHT -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, true)
                        RemoteMode.RDP -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true)
                        RemoteMode.VNC -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true)
                        else -> Unit
                    }
                }

                override fun removeModePackage(mode: RemoteMode) {
                    onRemoveStreamMode(mode.id, false, true)
                }

                override fun setModePackageDisabled(mode: RemoteMode, disabled: Boolean) {
                    when (mode) {
                        RemoteMode.MOONLIGHT -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, !disabled)
                        RemoteMode.RDP -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, !disabled)
                        RemoteMode.VNC -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, !disabled)
                        RemoteMode.CHROME_REMOTE -> {
                            scope.launch(Dispatchers.IO) {
                                val cur = preferences.settingsFlow.first().extraRemoteConfig
                                val next = if (disabled) cur.disabledProtocols + mode.id else cur.disabledProtocols - mode.id
                                preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = next))
                            }
                        }
                        else -> {
                            val proto = mode.toExtraRemoteProtocolOrNull() ?: return
                            scope.launch(Dispatchers.IO) {
                                val cur = preferences.settingsFlow.first().extraRemoteConfig
                                val next = if (disabled) cur.disabledProtocols + proto.id else cur.disabledProtocols - proto.id
                                preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = next))
                            }
                        }
                    }
                }

                override fun restoreAllModePackages() {
                    onRestoreHiddenStreamModes()
                    scope.launch(Dispatchers.IO) {
                        val cur = preferences.settingsFlow.first().extraRemoteConfig
                        if (cur.disabledProtocols.isNotEmpty() || cur.hiddenProtocols.isNotEmpty()) {
                            preferences.setExtraRemoteConfig(
                                cur.copy(disabledProtocols = emptySet(), hiddenProtocols = emptySet())
                            )
                        }
                    }
                    onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, true)
                    onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true)
                    onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true)
                }

                override suspend fun runAdbShell(command: String): Result<String> {
                    val result = adbClient.shell(command)
                    if (result.isSuccess) logEvent("ADB", "shell: $command")
                    return result
                }
            }
            DockTerminalInterpreter.execute(trimmed, bridge)
        }
    }

    fun launchExternalAppFromTerminal(rawTarget: String): Result<String> {
        val clean = rawTarget.trim()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Enter an app name, package, or URL"))
        val key = clean.lowercase()
        val pm = app.packageManager

        fun startIntent(intent: Intent, label: String): Result<String> =
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
                "Opened $label"
            }

        return when (key) {
            "bt", "bluetooth" -> startIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth Settings")
            "wifi", "wi-fi" -> startIntent(Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi Settings")
            "settings" -> startIntent(Intent(Settings.ACTION_SETTINGS), "System Settings")
            "termux" -> if (ecosystemLauncher.openTermux()) Result.success("Opened Termux") else Result.failure(IllegalStateException("Termux is not installed"))
            "moonlight", "ml" -> {
                val pkg = settingsProvider().preferredMoonlightPackage.ifBlank { uiState.value.installedStatus.moonlightPackage }
                if (ecosystemLauncher.launchPackageOrFallback(pkg, EcosystemLauncher.URL_MOONLIGHT_STORE)) Result.success("Opened Moonlight")
                else Result.failure(IllegalStateException("Could not open Moonlight"))
            }
            "tailscale", "ts" -> if (ecosystemLauncher.launchPackageOrFallback(EcosystemLauncher.PKG_TAILSCALE, EcosystemLauncher.URL_TAILSCALE_STORE)) Result.success("Opened Tailscale") else Result.failure(IllegalStateException("Could not open Tailscale"))
            "wireguard", "wg" -> if (ecosystemLauncher.launchPackageOrFallback("com.wireguard.android", "https://play.google.com/store/apps/details?id=com.wireguard.android")) Result.success("Opened WireGuard") else Result.failure(IllegalStateException("Could not open WireGuard"))
            "steam", "steamlink", "steam-link" -> if (ecosystemLauncher.launchPackageOrFallback("com.valvesoftware.steamlink", "https://play.google.com/store/apps/details?id=com.valvesoftware.steamlink")) Result.success("Opened Steam Link") else Result.failure(IllegalStateException("Could not open Steam Link"))
            "syncthing" -> if (ecosystemLauncher.launchPackageOrFallback("com.nutomic.syncthingandroid", "https://play.google.com/store/apps/details?id=com.nutomic.syncthingandroid")) Result.success("Opened Syncthing") else Result.failure(IllegalStateException("Could not open Syncthing"))
            "rustdesk" -> if (ecosystemLauncher.launchPackageOrFallback("com.carriez.flutter_hbb", "https://github.com/rustdesk/rustdesk/releases")) Result.success("Opened RustDesk") else Result.failure(IllegalStateException("Could not open RustDesk"))
            "nomachine", "nx" -> if (ecosystemLauncher.launchPackageOrFallback("com.nomachine.nxplayer", "https://play.google.com/store/apps/details?id=com.nomachine.nxplayer")) Result.success("Opened NoMachine") else Result.failure(IllegalStateException("Could not open NoMachine"))
            "vnc" -> {
                onLaunchVncApp()
                Result.success("Opened VNC client")
            }
            "rdp", "freerdp" -> {
                onLaunchRdpClient("")
                Result.success("Opened RDP client")
            }
            "crd", "chrome-rd" -> {
                onLaunchChromeRemoteAppOrBrowser()
                Result.success("Opened Chrome Remote Desktop")
            }
            else -> {
                if (clean.contains("://")) {
                    onOpenExternalUrl(clean, clean)
                    Result.success("Opened URI $clean")
                } else {
                    val launchIntent = pm.getLaunchIntentForPackage(clean)
                    if (launchIntent != null) {
                        startIntent(launchIntent, clean)
                    } else {
                        Result.failure(IllegalStateException("App or alias '$clean' not found"))
                    }
                }
            }
        }
    }
}
