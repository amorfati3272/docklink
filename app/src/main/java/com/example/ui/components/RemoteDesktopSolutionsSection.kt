package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModulesState
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.steam.SteamLinkSessionState
import com.example.core.vnc.VncConfig

/**
 * Shared section used by both Hub -> Remote Desktop and the dedicated Remote Desktop tab.
 * Shows the active-solutions toggle strip and renders Moonlight-like config cards ONLY for
 * solutions that are currently turned ON (turned-off config tiles are hidden).
 */
@Composable
fun RemoteDesktopSolutionsSection(
    featureModulesState: FeatureModulesState,
    sunshineHost: String,
    sunshinePort: Int,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    moonlightSessionState: MoonlightSessionState,
    freeRdpRoutingPreference: ClientRoutingPreference,
    freeRdpConfig: FreeRdpConfig,
    vncRoutingPreference: ClientRoutingPreference,
    vncConfig: VncConfig,
    extraRemoteConfig: ExtraRemoteConfig,
    extraRemoteState: ExtraRemoteState,
    rustdeskInstalled: Boolean,
    nomachineInstalled: Boolean,
    steamLinkInstalled: Boolean,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onToggleSolution: (RemoteMode) -> Unit,
    onSetFeatureModuleEnabled: (String, Boolean) -> Unit,
    onUpdateSunshineHost: (String) -> Unit,
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onSetMoonlightSyncedBrightness: (Int) -> Unit,
    onProbeMoonlightHost: (String) -> Unit,
    onWakeMoonlightHost: (String) -> Unit,
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit,
    onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    onOpenRdpApp: (String) -> Unit,
    onOpenRdpInStream: () -> Unit,
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit,
    onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit,
    onOpenVncApp: () -> Unit,
    onOpenVncInStream: () -> Unit,
    onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onProbeOrConnectExtraRemote: (ExtraRemoteProtocol) -> Unit,
    onDisconnectDeskflowKvm: () -> Unit,
    onOpenExtraRemoteWebClient: (ExtraRemoteProtocol) -> Unit,
    onOpenExtraRemoteExternalApp: (ExtraRemoteProtocol) -> Unit,
    onOpenExtraRemoteInStream: (ExtraRemoteProtocol) -> Unit,
    onEmbedSteamBigPicture: () -> Unit,
    onOpenChromeRemoteAppOrBrowser: () -> Unit,
    onOpenChromeRemoteInBrowser: () -> Unit,
    onOpenChromeRemoteStore: () -> Unit,
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onDiscoverSteamHosts: () -> Unit = {},
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onLaunchMoonlightSteam: (String) -> Unit = {},
    onSaveSteamGame: (String, String) -> Unit = { _, _ -> },
    onDeleteSteamGame: (String) -> Unit = {},
    onNotify: (String) -> Unit = {},
    setupOnlyMode: Boolean = false,
    moonlightHeaderSlot: (@Composable (inlineSettings: @Composable () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val moonlightOn = isRemoteDesktopModeEnabled(RemoteMode.MOONLIGHT, featureModulesState, extraRemoteConfig)
    val rdpOn = isRemoteDesktopModeEnabled(RemoteMode.RDP, featureModulesState, extraRemoteConfig)
    val chromeOn = isRemoteDesktopModeEnabled(RemoteMode.CHROME_REMOTE, featureModulesState, extraRemoteConfig)
    val steamOn = isRemoteDesktopModeEnabled(RemoteMode.STEAM_REMOTE, featureModulesState, extraRemoteConfig)
    val vncOn = isRemoteDesktopModeEnabled(RemoteMode.VNC, featureModulesState, extraRemoteConfig)
    val enabledExtras = listOf(
        ExtraRemoteProtocol.RUSTDESK,
        ExtraRemoteProtocol.XPRA,
        ExtraRemoteProtocol.SELKIES,
        ExtraRemoteProtocol.NOMACHINE,
        ExtraRemoteProtocol.DESKFLOW
    ).filter { !extraRemoteConfig.isProtocolDisabled(it) }

    val anyEnabled = moonlightOn || rdpOn || chromeOn || steamOn || vncOn || enabledExtras.isNotEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RemoteDesktopSolutionsStrip(
            featureModulesState = featureModulesState,
            extraRemoteConfig = extraRemoteConfig,
            onToggleSolution = onToggleSolution
        )

        if (!anyEnabled) {
            MachinedCard {
                Text(
                    text = "All remote desktop solutions are turned off.",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Toggle any chip above to show its settings and launch actions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (moonlightOn) {
            if (moonlightHeaderSlot != null) {
                moonlightHeaderSlot {
                    HubMoonlightSettingsContent(
                        sunshineHost = sunshineHost,
                        fallbackWireGuardIp = fallbackWireGuardIp,
                        vPlusConfig = moonlightVPlusConfig,
                        sessionState = moonlightSessionState,
                        onUpdateSunshineHost = onUpdateSunshineHost,
                        onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                        onSetSyncedBrightness = onSetMoonlightSyncedBrightness,
                        onProbeHost = onProbeMoonlightHost,
                        onWakeHost = onWakeMoonlightHost,
                        onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                        onSaveSteamGame = onSaveSteamGame,
                        onDeleteSteamGame = onDeleteSteamGame
                    )
                }
            } else {
                HubMoonlightSettingsCard(
                    sunshineHost = sunshineHost,
                    fallbackWireGuardIp = fallbackWireGuardIp,
                    vPlusConfig = moonlightVPlusConfig,
                    sessionState = moonlightSessionState,
                    onUpdateSunshineHost = onUpdateSunshineHost,
                    onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onSetSyncedBrightness = onSetMoonlightSyncedBrightness,
                    onProbeHost = onProbeMoonlightHost,
                    onWakeHost = onWakeMoonlightHost,
                    onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                    onSaveSteamGame = onSaveSteamGame,
                    onDeleteSteamGame = onDeleteSteamGame
                )
            }
        }

        if (rdpOn) {
            HubWindowsRdpSettingsCard(
                moduleState = featureModulesState.freerdp,
                routingPreference = freeRdpRoutingPreference,
                rdpConfig = freeRdpConfig,
                onSetRoutingPreference = onSetFreeRdpRoutingPreference,
                onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, enabled) },
                onUpdateConfig = onUpdateFreeRdpConfig,
                onOpenRdpApp = {
                    onOpenRdpApp(freeRdpConfig.resolveEndpoint(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp))
                },
                onOpenInStream = onOpenRdpInStream,
                setupOnlyMode = setupOnlyMode
            )
        }

        if (chromeOn) {
            HubChromeRemoteSettingsCard(
                config = extraRemoteConfig,
                onUpdateConfig = onUpdateExtraRemoteConfig,
                onOpenAppOrBrowser = onOpenChromeRemoteAppOrBrowser,
                onOpenInBrowser = onOpenChromeRemoteInBrowser,
                onOpenStore = onOpenChromeRemoteStore,
                onDisable = { onToggleSolution(RemoteMode.CHROME_REMOTE) },
                setupOnlyMode = setupOnlyMode
            )
        }

        if (steamOn) {
            HubSteamLinkSettingsCard(
                config = extraRemoteConfig,
                state = extraRemoteState,
                steamLinkState = steamLinkState,
                steamLinkInstalled = steamLinkInstalled,
                fallbackLanIp = fallbackLanIp,
                fallbackTailnetIp = fallbackTailnetIp,
                fallbackWireGuardIp = fallbackWireGuardIp,
                onUpdateConfig = onUpdateExtraRemoteConfig,
                onProbe = { onProbeOrConnectExtraRemote(ExtraRemoteProtocol.STEAM_REMOTE) },
                onDiscoverSteamHosts = onDiscoverSteamHosts,
                onPairSteamHost = onPairSteamHost,
                onConnectSteamClient = onConnectSteamClient,
                onDisconnectSteamClient = onDisconnectSteamClient,
                onOpenExternalApp = { onOpenExtraRemoteExternalApp(ExtraRemoteProtocol.STEAM_REMOTE) },
                onEmbedInStream = onEmbedSteamBigPicture,
                onDisable = { onToggleSolution(RemoteMode.STEAM_REMOTE) },
                setupOnlyMode = setupOnlyMode
            )
        }

        if (vncOn) {
            HubVncSettingsCard(
                moduleState = featureModulesState.vnc,
                routingPreference = vncRoutingPreference,
                vncConfig = vncConfig,
                onSetRoutingPreference = onSetVncRoutingPreference,
                onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, enabled) },
                onUpdateConfig = onUpdateVncConfig,
                onOpenVncApp = onOpenVncApp,
                onOpenInStream = onOpenVncInStream,
                setupOnlyMode = setupOnlyMode
            )
        }

        enabledExtras.forEach { proto ->
            val installed = when (proto) {
                ExtraRemoteProtocol.RUSTDESK -> rustdeskInstalled
                ExtraRemoteProtocol.NOMACHINE -> nomachineInstalled
                ExtraRemoteProtocol.STEAM_REMOTE -> steamLinkInstalled
                else -> false
            }
            HubSingleExtraProtocolCard(
                proto = proto,
                config = extraRemoteConfig,
                state = extraRemoteState,
                appInstalled = installed,
                fallbackLanIp = fallbackLanIp,
                fallbackTailnetIp = fallbackTailnetIp,
                fallbackWireGuardIp = fallbackWireGuardIp,
                onUpdateConfig = onUpdateExtraRemoteConfig,
                onProbeOrConnect = { onProbeOrConnectExtraRemote(proto) },
                onDisconnectDeskflow = onDisconnectDeskflowKvm,
                onOpenWebClient = { onOpenExtraRemoteWebClient(proto) },
                onOpenExternalApp = { onOpenExtraRemoteExternalApp(proto) },
                onOpenInStream = { onOpenExtraRemoteInStream(proto) },
                onDisable = { onToggleSolution(RemoteMode.fromExtraRemoteProtocol(proto)) },
                onNotify = onNotify,
                setupOnlyMode = setupOnlyMode
            )
        }
    }
}
