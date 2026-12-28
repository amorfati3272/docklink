package com.example.ui

import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.HomeServerClient
import com.example.core.model.AspectRatioOption
import com.example.core.model.DeviceTelemetry
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.NetworkSnapshot
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.TargetAppEntry
import com.example.core.model.TargetDisplaySnapshot
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockSettings
import com.example.data.local.TargetDeviceEntity

data class DockUiState(
    val streamConfig: StreamConfig = StreamConfig(),
    val aspectRatioOptions: List<AspectRatioOption> = listOf(AspectRatioOption.DEFAULT_16_9),
    val selectedDevice: TargetDeviceEntity? = null,
    val deviceTelemetry: DeviceTelemetry = DeviceTelemetry(),
    val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    val hardwareDecoders: List<HardwareCodecInfo> = emptyList(),
    val installedStatus: EcosystemLauncher.InstalledStatus = EcosystemLauncher.InstalledStatus(
        moonlightInstalled = false,
        moonlightPackage = EcosystemLauncher.PKG_MOONLIGHT,
        moonlightForks = emptyList(),
        tailscaleInstalled = false,
        termuxInstalled = false
    ),
    val adbKeyFingerprint: String = "",
    val adbShellOutput: List<String> = listOf(
        "Dock Terminal ready (devices · pkg packages · Wireless ADB). Type 'help' or 'devices'."
    ),
    val terminalOutputByContext: Map<com.example.core.terminal.DockTerminalContext, List<String>> = mapOf(
        com.example.core.terminal.DockTerminalContext.DOCK to listOf(
            "Dock Terminal ready (devices · pkg packages · Wireless ADB). Type 'help' or 'devices'."
        ),
        com.example.core.terminal.DockTerminalContext.STREAM to listOf(
            "Stream Terminal ready (stream start|stop|fps|res|codec · scrcpy · moonlight). Type 'help'."
        ),
        com.example.core.terminal.DockTerminalContext.CONTROL to listOf(
            "Control Terminal ready (hid status · key home|back|play · type <text>). Type 'help'."
        ),
        com.example.core.terminal.DockTerminalContext.LINK to listOf(
            "Link Terminal ready (link status · vol <0-15> · bright <0-100> · find · ADB). Type 'help'."
        )
    ),
    val isPairing: Boolean = false,
    val pairingStatusMessage: String? = null,
    val pairingSucceeded: Boolean = false,
    val targetApps: List<TargetAppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val probeLatenciesMs: Map<Long, Long?> = emptyMap(),
    val probingShortcutIds: Set<Long> = emptySet(),
    val isInstallingSelf: Boolean = false,
    val wearInstallStatus: String? = null,
    val shizukuApkInstallStatus: String? = null,
    val preConnectDisplaySnapshot: TargetDisplaySnapshot? = null,
    val isResettingDisplay: Boolean = false,
    val activeCustomModeId: String? = null,
    val statusBanner: String? = null,
    val localDeviceTelemetry: com.example.core.link.PeerDeviceTelemetry? = null,
    val peerTelemetryMap: Map<String, com.example.core.link.PeerDeviceTelemetry> = emptyMap(),
    val isRefreshingPeerTelemetry: Boolean = false,
    val lastFleetTelemetryRefreshMs: Long = 0L,
    val pendingTelemetryPermissionPrompt: PendingTelemetryPermissionPrompt? = null
)

data class PendingTelemetryPermissionPrompt(
    val profileId: String,
    val displayName: String,
    val host: String = ""
)

data class AppearanceSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: AppAccentPreset = AppAccentPreset.DUCKLING,
    val useDynamicColor: Boolean = false,
    val beautifulLoadingBars: Boolean = true,
    val amoledFullScreen: Boolean = false,
    val keepScreenOn: Boolean = true
)

data class HomeServerUiState(
    val isRefreshingHome: Boolean = false,
    val homeSnapshot: HomeServerClient.HomeSnapshot? = null,
    val homeError: String? = null,
    val lastHomeUpdatedMs: Long = 0L,
    val isPollingPerformance: Boolean = false,
    val performancePaused: Boolean = false,
    val telemetry: HomeServerClient.TelemetrySnapshot? = null,
    val telemetryError: String? = null,
    val isLoadingNetwork: Boolean = false,
    val networkSnapshot: HomeServerClient.NetworkSnapshotData? = null,
    val networkError: String? = null,
    val pingingPeerIp: String? = null,
    val pingStatusText: String? = null
)

data class BuiltInBrowserSession(
    val url: String,
    val title: String = "Built-in Browser"
)

data class EmbeddedStreamWebSession(
    val mode: RemoteMode,
    val url: String,
    val label: String
)

internal fun resolveFallbackHostIps(s: DockSettings): Triple<String, String, String> {
    val lanIp = s.sunshineHost.ifBlank { s.selfHostedAltIps.lanIp }
    val tnIp = s.moonlightVPlusConfig.tailnetHost.ifBlank { s.selfHostedAltIps.tailnetIp }
    val wgIp = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
    return Triple(lanIp, tnIp, wgIp)
}

enum class ShareInputTarget(val label: String, val shortCode: String) {
    ADB_UHID("ADB UHID", "UHID"),
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    MOONLIGHT("Moonlight", "ML")
}

data class ShareInputSessionState(
    val target: ShareInputTarget = ShareInputTarget.ADB_UHID,
    val selectedPadId: Int? = null,
    val availablePads: List<Pair<Int, String>> = emptyList(),
    val isRoutingActive: Boolean = false
)

