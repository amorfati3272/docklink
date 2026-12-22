package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncSessionState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.theme.MonoTextStyle

/**
 * Compact PC remote middle deck that swaps into the ADB control bar slot so the Pipeline card
 * stays anchored at the same position across Dock/Mirror/Game/Camera/Audio and PC remote modes.
 */
@Composable
fun StreamMiddleControlDeck(
    mode: RemoteMode,
    adbControlBar: @Composable () -> Unit,
    sunshineHost: String,
    moonlightAppInstalled: Boolean,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onInstallModule: () -> Unit,
    onLaunchInstalledApp: () -> Unit,
    onUpdateHost: (String) -> Unit,
    onProbeHost: (String) -> Unit,
    onPairHost: (String) -> Unit,
    onOpenSunshineWebUi: () -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onStartEmbeddedStream: () -> Unit,
    onStopEmbeddedStream: (quitRemoteApp: Boolean) -> Unit,
    onEnterPipMode: () -> Unit,
    onLaunchRdpClient: (String) -> Unit,
    onOpenRdpStore: () -> Unit,
    onLaunchChromeRemote: () -> Unit,
    onOpenChromeRemoteInBrowser: () -> Unit,
    onOpenChromeRemoteStore: () -> Unit,
    vncInstalled: Boolean = false,
    vncPackage: String = "",
    vncApps: List<EcosystemLauncher.InstalledAppOption> = emptyList(),
    vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    vncModuleState: ModuleInstallState = ModuleInstallState("feature_vnc"),
    vncConfig: VncConfig = VncConfig(),
    vncState: VncSessionState = VncSessionState(),
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit = {},
    onSelectVncApp: (String) -> Unit = {},
    onEnableVncModule: () -> Unit = {},
    onProbeVncHost: () -> Unit = {},
    onConnectVncEmbedded: () -> Unit = {},
    onDisconnectVncEmbedded: () -> Unit = {},
    onOpenVncApp: () -> Unit = {},
    rdpInstalled: Boolean = false,
    freeRdpAppInstalled: Boolean = false,
    freeRdpRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    freeRdpModuleState: ModuleInstallState = ModuleInstallState("feature_freerdp"),
    freeRdpConfig: FreeRdpConfig = FreeRdpConfig(),
    freeRdpState: FreeRdpSessionState = FreeRdpSessionState(),
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit = {},
    onEnableFreeRdpModule: () -> Unit = {},
    onProbeFreeRdpHost: () -> Unit = {},
    onConnectFreeRdpEmbedded: () -> Unit = {},
    onDisconnectFreeRdpEmbedded: () -> Unit = {},
    extraRemoteModuleState: ModuleInstallState = ModuleInstallState("feature_extra_remote"),
    extraRemoteConfig: ExtraRemoteConfig = ExtraRemoteConfig(),
    extraRemoteState: ExtraRemoteState = ExtraRemoteState(),
    rustdeskInstalled: Boolean = false,
    nomachineInstalled: Boolean = false,
    steamLinkInstalled: Boolean = false,
    isInlineWebActive: Boolean = false,
    onEnableExtraRemoteModule: () -> Unit = {},
    onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit = {},
    onProbeOrConnectExtraRemote: (ExtraRemoteProtocol) -> Unit = {},
    onDisconnectDeskflow: () -> Unit = {},
    onEmbedExtraWebClient: (ExtraRemoteProtocol) -> Unit = {},
    onStopEmbeddedWeb: () -> Unit = {},
    onOpenExtraFullBrowser: (ExtraRemoteProtocol) -> Unit = {},
    onOpenExtraExternalApp: (ExtraRemoteProtocol) -> Unit = {},
    onEmbedSteamBigPicture: () -> Unit = {},
    onToggleRemoteAppDisabled: (RemoteMode) -> Unit = {},
    onRemoveRemoteModeFromList: (RemoteMode) -> Unit = {},
    fallbackWireGuardIp: String = "",
    discoveredRemoteHosts: Map<String, List<com.example.core.network.DiscoveredRemoteHost>> = emptyMap(),
    scanningRemoteServices: Set<String> = emptySet(),
    onScanRemoteHosts: (com.example.core.network.RemoteDiscoveryService) -> Unit = {},
    onSelectDiscoveredRemoteHost: (com.example.core.network.RemoteDiscoveryService, com.example.core.network.DiscoveredRemoteHost) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val slotKey = if (mode.isPcRemote) mode else RemoteMode.VIRTUAL_DISPLAY
    AnimatedContent(
        targetState = slotKey,
        transitionSpec = { DockMotion.contentSwitch },
        label = "stream_middle_control_deck",
        modifier = modifier
    ) { targetMode ->
        val extraProto = targetMode.toExtraRemoteProtocolOrNull()
        if (extraProto != null) {
            MachinedCard(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                val extraDiscService = when (extraProto) {
                    ExtraRemoteProtocol.RUSTDESK -> com.example.core.network.RemoteDiscoveryService.RUSTDESK
                    ExtraRemoteProtocol.NOMACHINE -> com.example.core.network.RemoteDiscoveryService.NOMACHINE
                    ExtraRemoteProtocol.XPRA -> com.example.core.network.RemoteDiscoveryService.XPRA
                    ExtraRemoteProtocol.SELKIES -> com.example.core.network.RemoteDiscoveryService.SELKIES
                    ExtraRemoteProtocol.DESKFLOW -> com.example.core.network.RemoteDiscoveryService.DESKFLOW
                    ExtraRemoteProtocol.STEAM_REMOTE -> com.example.core.network.RemoteDiscoveryService.STEAM
                }
                ExtraRemoteSetupSection(
                    protocol = extraProto,
                    moduleState = extraRemoteModuleState,
                    config = extraRemoteConfig,
                    state = extraRemoteState,
                    rustdeskInstalled = rustdeskInstalled,
                    nomachineInstalled = nomachineInstalled,
                    steamLinkInstalled = steamLinkInstalled,
                    isInlineWebActive = isInlineWebActive,
                    fallbackLanIp = sunshineHost,
                    fallbackTailnetIp = vPlusConfig.tailnetHost,
                    fallbackWireGuardIp = fallbackWireGuardIp,
                    onEnableModule = onEnableExtraRemoteModule,
                    onUpdateConfig = onUpdateExtraRemoteConfig,
                    onProbeOrConnect = onProbeOrConnectExtraRemote,
                    onDisconnectDeskflow = onDisconnectDeskflow,
                    onEmbedWebClient = onEmbedExtraWebClient,
                    onStopEmbeddedWeb = onStopEmbeddedWeb,
                    onOpenFullBrowser = onOpenExtraFullBrowser,
                    onOpenExternalApp = onOpenExtraExternalApp,
                    onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                    onToggleDisabled = { onToggleRemoteAppDisabled(targetMode) },
                    onRemoveFromList = { onRemoveRemoteModeFromList(targetMode) },
                    onNotify = onNotify,
                    discoveredHosts = discoveredRemoteHosts[extraDiscService.id].orEmpty(),
                    isScanningHosts = extraDiscService.id in scanningRemoteServices,
                    onScanHosts = { onScanRemoteHosts(extraDiscService) },
                    onSelectDiscoveredHost = { onSelectDiscoveredRemoteHost(extraDiscService, it) },
                    showRoutingChips = false
                )
            }
        } else {
            when (targetMode) {
                RemoteMode.MOONLIGHT -> {
                    MachinedCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        MoonlightSetupSection(
                            sunshineHost = sunshineHost,
                            moonlightAppInstalled = moonlightAppInstalled,
                            routingPreference = routingPreference,
                            moduleState = moduleState,
                            vPlusConfig = vPlusConfig,
                            sessionState = sessionState,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            onSetRoutingPreference = onSetRoutingPreference,
                            onInstallModule = onInstallModule,
                            onLaunchInstalledApp = onLaunchInstalledApp,
                            onUpdateHost = onUpdateHost,
                            onProbeHost = onProbeHost,
                            onPairHost = onPairHost,
                            onOpenSunshineWebUi = onOpenSunshineWebUi,
                            onUpdateVPlusConfig = onUpdateVPlusConfig,
                            onStartEmbeddedStream = onStartEmbeddedStream,
                            onStopEmbeddedStream = onStopEmbeddedStream,
                            onEnterPipMode = onEnterPipMode,
                            onDisableModule = { onToggleRemoteAppDisabled(RemoteMode.MOONLIGHT) },
                            onRemoveFromList = { onRemoveRemoteModeFromList(RemoteMode.MOONLIGHT) },
                            discoveredHosts = discoveredRemoteHosts[com.example.core.network.RemoteDiscoveryService.MOONLIGHT.id].orEmpty(),
                            isScanningHosts = com.example.core.network.RemoteDiscoveryService.MOONLIGHT.id in scanningRemoteServices,
                            onScanHosts = { onScanRemoteHosts(com.example.core.network.RemoteDiscoveryService.MOONLIGHT) },
                            onSelectDiscoveredHost = { onSelectDiscoveredRemoteHost(com.example.core.network.RemoteDiscoveryService.MOONLIGHT, it) },
                            showRoutingChips = false
                        )
                    }
                }
                RemoteMode.RDP -> {
                    MachinedCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        RdpPipelinePanel(
                            rdpInstalled = rdpInstalled,
                            freeRdpAppInstalled = freeRdpAppInstalled,
                            routingPreference = freeRdpRoutingPreference,
                            moduleState = freeRdpModuleState,
                            rdpConfig = freeRdpConfig,
                            rdpState = freeRdpState,
                            fallbackLanIp = sunshineHost,
                            fallbackTailnetIp = vPlusConfig.tailnetHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            onSetRoutingPreference = onSetFreeRdpRoutingPreference,
                            onUpdateConfig = onUpdateFreeRdpConfig,
                            onEnableModule = onEnableFreeRdpModule,
                            onProbeHost = onProbeFreeRdpHost,
                            onConnectEmbedded = onConnectFreeRdpEmbedded,
                            onDisconnectEmbedded = onDisconnectFreeRdpEmbedded,
                            onOpenExternalRdp = onLaunchRdpClient,
                            onDisableModule = { onToggleRemoteAppDisabled(RemoteMode.RDP) },
                            onRemoveFromList = { onRemoveRemoteModeFromList(RemoteMode.RDP) },
                            onNotify = onNotify,
                            discoveredHosts = discoveredRemoteHosts[com.example.core.network.RemoteDiscoveryService.RDP.id].orEmpty(),
                            isScanningHosts = com.example.core.network.RemoteDiscoveryService.RDP.id in scanningRemoteServices,
                            onScanHosts = { onScanRemoteHosts(com.example.core.network.RemoteDiscoveryService.RDP) },
                            onSelectDiscoveredHost = { onSelectDiscoveredRemoteHost(com.example.core.network.RemoteDiscoveryService.RDP, it) },
                            showRoutingChips = false
                        )
                    }
                }
                RemoteMode.VNC -> {
                    MachinedCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        VncSetupSection(
                            vncInstalled = vncInstalled,
                            vncPackage = vncPackage,
                            vncApps = vncApps,
                            routingPreference = vncRoutingPreference,
                            moduleState = vncModuleState,
                            vncConfig = vncConfig,
                            vncState = vncState,
                            fallbackLanIp = sunshineHost,
                            fallbackTailnetIp = vPlusConfig.tailnetHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            onSetRoutingPreference = onSetVncRoutingPreference,
                            onUpdateConfig = onUpdateVncConfig,
                            onSelectVncApp = onSelectVncApp,
                            onEnableModule = onEnableVncModule,
                            onProbeHost = onProbeVncHost,
                            onConnectEmbedded = onConnectVncEmbedded,
                            onDisconnectEmbedded = onDisconnectVncEmbedded,
                            onOpenVncApp = onOpenVncApp,
                            onDisableModule = { onToggleRemoteAppDisabled(RemoteMode.VNC) },
                            onRemoveFromList = { onRemoveRemoteModeFromList(RemoteMode.VNC) },
                            discoveredHosts = discoveredRemoteHosts[com.example.core.network.RemoteDiscoveryService.VNC.id].orEmpty(),
                            isScanningHosts = com.example.core.network.RemoteDiscoveryService.VNC.id in scanningRemoteServices,
                            onScanHosts = { onScanRemoteHosts(com.example.core.network.RemoteDiscoveryService.VNC) },
                            onSelectDiscoveredHost = { onSelectDiscoveredRemoteHost(com.example.core.network.RemoteDiscoveryService.VNC, it) },
                            showRoutingChips = false
                        )
                    }
                }
                RemoteMode.CHROME_REMOTE -> {
                    ChromeRdSetupCard(
                        isDisabled = RemoteMode.CHROME_REMOTE.id in extraRemoteConfig.disabledProtocols,
                        onLaunchChromeRemote = onLaunchChromeRemote,
                        onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                        onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                        onToggleDisabled = { onToggleRemoteAppDisabled(RemoteMode.CHROME_REMOTE) },
                        onRemoveFromList = { onRemoveRemoteModeFromList(RemoteMode.CHROME_REMOTE) }
                    )
                }
                else -> adbControlBar()
            }
        }
    }
}

/**
 * Slim Chrome RD card sitting directly in the middle control slot.
 */
@Composable
fun ChromeRdSetupCard(
    isDisabled: Boolean = false,
    onLaunchChromeRemote: () -> Unit,
    onOpenChromeRemoteInBrowser: () -> Unit,
    onOpenChromeRemoteStore: () -> Unit,
    onToggleDisabled: () -> Unit = {},
    onRemoveFromList: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    MachinedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDisabled) {
                PipelineActionChip(
                    label = "Enable Chrome RD",
                    icon = Icons.Filled.PowerSettingsNew,
                    emphasized = true,
                    onClick = onToggleDisabled,
                    testTag = "chrome_rd_enable_btn"
                )
            } else {
                FilterChip(
                    selected = true,
                    onClick = onLaunchChromeRemote,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_open_app_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_open_app_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenChromeRemoteInBrowser,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_open_browser_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_open_browser_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenChromeRemoteStore,
                    label = {
                        Text(
                            text = stringResource(R.string.chrome_rd_get_app_btn),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("chrome_rd_get_app_btn")
                )
                ChipGroupSeparator()
                PipelineActionChip(
                    label = "Disable",
                    icon = Icons.Filled.PowerSettingsNew,
                    onClick = onToggleDisabled,
                    testTag = "chrome_rd_disable_btn"
                )
            }
            PipelineActionChip(
                label = "Remove",
                icon = Icons.Filled.Close,
                destructive = true,
                onClick = onRemoveFromList,
                testTag = "chrome_rd_remove_btn"
            )
        }
    }
}
