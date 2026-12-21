package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightAudioBitrate
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightBackButtonAction
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.MoonlightVideoStretchMode
import com.example.core.moonlight.SunshineHostProfile
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.filled.Brightness6
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.Headphones
import com.example.ui.icons.filled.HdrOn
import com.example.ui.icons.filled.Key
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PictureInPictureAlt
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Vibration
import com.example.ui.theme.MonoTextStyle

/**
 * Compact PC remote middle deck that swaps in the ADB control bar slot so the Pipeline card
 * stays anchored at the same position across Dock/Mirror/Game/Camera/Audio and PC modes.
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
    vncApps: List<com.example.core.integrations.EcosystemLauncher.InstalledAppOption> = emptyList(),
    vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    vncModuleState: ModuleInstallState = ModuleInstallState("feature_vnc"),
    vncConfig: com.example.core.vnc.VncConfig = com.example.core.vnc.VncConfig(),
    vncState: com.example.core.vnc.VncSessionState = com.example.core.vnc.VncSessionState(),
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateVncConfig: ((com.example.core.vnc.VncConfig) -> com.example.core.vnc.VncConfig) -> Unit = {},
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
    freeRdpConfig: com.example.core.rdp.FreeRdpConfig = com.example.core.rdp.FreeRdpConfig(),
    freeRdpState: com.example.core.rdp.FreeRdpSessionState = com.example.core.rdp.FreeRdpSessionState(),
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateFreeRdpConfig: ((com.example.core.rdp.FreeRdpConfig) -> com.example.core.rdp.FreeRdpConfig) -> Unit = {},
    onEnableFreeRdpModule: () -> Unit = {},
    onProbeFreeRdpHost: () -> Unit = {},
    onConnectFreeRdpEmbedded: () -> Unit = {},
    onDisconnectFreeRdpEmbedded: () -> Unit = {},
    fallbackWireGuardIp: String = "",
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val slotKey = when (mode) {
        RemoteMode.MOONLIGHT -> RemoteMode.MOONLIGHT
        RemoteMode.RDP -> RemoteMode.RDP
        RemoteMode.VNC -> RemoteMode.VNC
        RemoteMode.CHROME_REMOTE -> RemoteMode.CHROME_REMOTE
        else -> RemoteMode.VIRTUAL_DISPLAY
    }
    AnimatedContent(
        targetState = slotKey,
        transitionSpec = { DockMotion.panelEnter togetherWith DockMotion.panelExit },
        label = "stream_middle_control_deck",
        modifier = modifier
    ) { targetMode ->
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
                        onEnterPipMode = onEnterPipMode
                    )
                }
            }
            RemoteMode.RDP -> {
                MachinedCard(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    WindowsRdpSetupCard(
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
                        onNotify = onNotify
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
                        onOpenVncApp = onOpenVncApp
                    )
                }
            }
            RemoteMode.CHROME_REMOTE -> {
                ChromeRdSetupCard(
                    onLaunchChromeRemote = onLaunchChromeRemote,
                    onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                    onOpenChromeRemoteStore = onOpenChromeRemoteStore
                )
            }
            else -> adbControlBar()
        }
    }
}

/**
 * Slim Microsoft RD (Windows App) card sitting directly in the middle control slot.
 */
@Composable
fun RdpSetupCard(
    sunshineHost: String,
    vPlusConfig: MoonlightVPlusConfig,
    onUpdateHost: (String) -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onLaunchRdpClient: (String) -> Unit,
    onOpenRdpStore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var rdpHostDraft by remember(sunshineHost, vPlusConfig.activeHostId) { mutableStateOf(sunshineHost) }
    var rdpTailnetDraft by remember(vPlusConfig.tailnetHost, vPlusConfig.activeHostId) {
        mutableStateOf(vPlusConfig.tailnetHost)
    }
    var editingRdpHost by rememberSaveable { mutableStateOf(false) }
    var editingRdpTailnet by rememberSaveable { mutableStateOf(false) }
    val activeRdpHost = vPlusConfig.hostRoute.resolveEndpoint(
        lanHost = rdpHostDraft,
        tailnetHost = rdpTailnetDraft,
        preferTailnetOnAuto = true
    )

    MachinedCard(
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = true,
                onClick = { onLaunchRdpClient(activeRdpHost) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.rdp_open_app_btn),
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rdp_open_windows_app_btn")
            )
            MoonlightHostRoute.entries.forEach { route ->
                val isEditingRoute = (route == MoonlightHostRoute.LAN && editingRdpHost) ||
                    (route == MoonlightHostRoute.TAILNET && editingRdpTailnet)
                val labelText = when (route) {
                    MoonlightHostRoute.AUTO_DUAL -> route.label
                    MoonlightHostRoute.LAN -> if (rdpHostDraft.isNotBlank()) "LAN · $rdpHostDraft" else "LAN"
                    MoonlightHostRoute.TAILNET -> if (rdpTailnetDraft.isNotBlank()) "Tailnet · $rdpTailnetDraft" else "Tailnet"
                }
                FilterChip(
                    selected = vPlusConfig.hostRoute == route || isEditingRoute,
                    onClick = {
                        when (route) {
                            MoonlightHostRoute.AUTO_DUAL -> {
                                onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                editingRdpHost = false
                                editingRdpTailnet = false
                            }
                            MoonlightHostRoute.LAN -> {
                                val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.LAN
                                onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                editingRdpHost = if (wasSelected || rdpHostDraft.isBlank()) !editingRdpHost else false
                                if (editingRdpHost) editingRdpTailnet = false
                            }
                            MoonlightHostRoute.TAILNET -> {
                                val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET
                                onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                editingRdpTailnet = if (wasSelected || rdpTailnetDraft.isBlank()) !editingRdpTailnet else false
                                if (editingRdpTailnet) editingRdpHost = false
                            }
                        }
                    },
                    trailingIcon = if (route != MoonlightHostRoute.AUTO_DUAL) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    } else null,
                    label = {
                        Text(
                            text = labelText,
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rdp_route_${route.id}")
                )
            }
            FilterChip(
                selected = false,
                onClick = {
                    val h = activeRdpHost.ifBlank { "192.168.1.100" }
                    clipboard.setText(AnnotatedString("rdp://full%20address=s:$h"))
                },
                label = {
                    Text(
                        text = stringResource(R.string.rdp_copy_uri_btn),
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rdp_copy_uri_btn")
            )
            FilterChip(
                selected = false,
                onClick = onOpenRdpStore,
                label = {
                    Text(
                        text = stringResource(R.string.rdp_open_rd_store_btn),
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rdp_get_app_btn")
            )
        }
        AnimatedVisibility(
            visible = editingRdpHost,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = rdpHostDraft,
                    onValueChange = { raw ->
                        rdpHostDraft = raw
                        onUpdateHost(raw)
                        val clean = raw.trim()
                        val activeId = vPlusConfig.activeSavedHost()?.id
                        if (activeId != null) {
                            onUpdateVPlusConfig { cfg ->
                                val updated = cfg.savedHosts.map { host ->
                                    if (host.id == activeId) host.copy(lanHost = clean) else host
                                }
                                cfg.copy(savedHosts = updated)
                            }
                        }
                    },
                    label = { Text("LAN Host", maxLines = 1) },
                    placeholder = { Text("192.168.1.100:3389") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rdp_host_input")
                )
                IconButton(onClick = { editingRdpHost = false }) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_done),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = editingRdpTailnet,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = rdpTailnetDraft,
                    onValueChange = { raw ->
                        rdpTailnetDraft = raw
                        val clean = raw.trim()
                        onUpdateVPlusConfig { cfg ->
                            val activeId = cfg.activeSavedHost()?.id
                            val updated = if (activeId != null) {
                                cfg.savedHosts.map { host ->
                                    if (host.id == activeId) host.copy(tailnetHost = clean) else host
                                }
                            } else {
                                cfg.savedHosts
                            }
                            cfg.copy(tailnetHost = clean, savedHosts = updated)
                        }
                    },
                    label = { Text(stringResource(R.string.moonlight_tailnet_host_short), maxLines = 1) },
                    placeholder = { Text("100.x.y.z or pc.tailnet.ts.net:3389") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rdp_tailnet_input")
                )
                IconButton(onClick = { editingRdpTailnet = false }) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_done),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Slim Chrome RD card sitting directly in the middle control slot.
 */
@Composable
fun ChromeRdSetupCard(
    onLaunchChromeRemote: () -> Unit,
    onOpenChromeRemoteInBrowser: () -> Unit,
    onOpenChromeRemoteStore: () -> Unit,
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
        }
    }
}

/**
 * Compact Moonlight client setup rows (Routing, Merged LAN/Tailnet Hosts, Actions, Multi-Host Switcher)
 * housed in the middle control slot above the Pipeline card.
 */
@Composable
fun MoonlightSetupSection(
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
    onEnterPipMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var hostDraft by remember(sunshineHost, vPlusConfig.activeHostId) { mutableStateOf(sunshineHost) }
    var tailnetDraft by remember(vPlusConfig.tailnetHost, vPlusConfig.activeHostId) {
        mutableStateOf(vPlusConfig.tailnetHost)
    }
    var showHostEditor by rememberSaveable { mutableStateOf(false) }
    var showTailnetEditor by rememberSaveable { mutableStateOf(false) }
    var showAddHostEditor by rememberSaveable { mutableStateOf(false) }
    var newHostNameDraft by rememberSaveable { mutableStateOf("") }
    var newHostLanDraft by rememberSaveable { mutableStateOf("") }
    var newHostTailnetDraft by rememberSaveable { mutableStateOf("") }

    val activeEndpointDraft = vPlusConfig.hostRoute.resolveEndpoint(hostDraft, tailnetDraft)
    val preferInstalledApp = moonlightAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED
    val showEmbeddedControls = moduleState.isReady || routingPreference == ClientRoutingPreference.EMBEDDED

    val activeSavedHost = vPlusConfig.activeSavedHost()
    val probeMatchesCurrentHost = sessionState.hostInfo?.let { info ->
        val h = info.host.trim()
        h.equals(hostDraft.trim(), ignoreCase = true) ||
            h.equals(tailnetDraft.trim(), ignoreCase = true)
    } == true
    val isConnectedOrPaired = sessionState.isStreaming ||
        (sessionState.hostInfo?.isPaired == true && probeMatchesCurrentHost) ||
        (activeSavedHost?.isPaired == true && !(probeMatchesCurrentHost && sessionState.hostInfo?.isPaired == false))

    fun updateActiveLanHost(raw: String) {
        hostDraft = raw
        onUpdateHost(raw)
        val clean = raw.trim()
        val activeId = vPlusConfig.activeSavedHost()?.id ?: return
        onUpdateVPlusConfig { cfg ->
            val updated = cfg.savedHosts.map { host ->
                if (host.id == activeId && host.lanHost.trim() != clean) {
                    host.copy(lanHost = clean, isPaired = false)
                } else {
                    host
                }
            }
            cfg.copy(savedHosts = updated)
        }
    }

    fun updateActiveTailnetHost(raw: String) {
        tailnetDraft = raw
        val clean = raw.trim()
        onUpdateVPlusConfig { cfg ->
            val activeId = cfg.activeSavedHost()?.id
            val updated = if (activeId != null) {
                cfg.savedHosts.map { host ->
                    if (host.id == activeId && host.tailnetHost.trim() != clean) {
                        host.copy(tailnetHost = clean, isPaired = false)
                    } else {
                        host
                    }
                }
            } else {
                cfg.savedHosts
            }
            cfg.copy(tailnetHost = clean, savedHosts = updated)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Rows 1–2: Client routing + merged LAN/Tailnet route chips + actions + multi-host switcher
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-10).dp)
        ) {
            // Row 1: Client Routing Chips (Auto / Embedded / External) + Merged IP Route Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClientRoutingPreference.entries.forEach { pref ->
                    FilterChip(
                        selected = routingPreference == pref,
                        onClick = { onSetRoutingPreference(pref) },
                        label = {
                            Text(
                                text = when (pref) {
                                    ClientRoutingPreference.AUTO_PREFER_APP -> "Auto"
                                    ClientRoutingPreference.EMBEDDED -> "Embedded"
                                    ClientRoutingPreference.EXTERNAL_APP -> "External"
                                },
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_routing_${pref.id}")
                    )
                }
                if (showEmbeddedControls) {
                    MoonlightHostRoute.entries.forEach { route ->
                        val isEditingRoute = (route == MoonlightHostRoute.LAN && showHostEditor) ||
                            (route == MoonlightHostRoute.TAILNET && showTailnetEditor)
                        val labelText = when (route) {
                            MoonlightHostRoute.AUTO_DUAL -> route.label
                            MoonlightHostRoute.LAN -> if (hostDraft.isNotBlank()) "LAN · $hostDraft" else "LAN"
                            MoonlightHostRoute.TAILNET -> if (tailnetDraft.isNotBlank()) "Tailnet · $tailnetDraft" else "Tailnet"
                        }
                        FilterChip(
                            selected = vPlusConfig.hostRoute == route || isEditingRoute,
                            onClick = {
                                when (route) {
                                    MoonlightHostRoute.AUTO_DUAL -> {
                                        onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                        showHostEditor = false
                                        showTailnetEditor = false
                                        showAddHostEditor = false
                                    }
                                    MoonlightHostRoute.LAN -> {
                                        val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.LAN
                                        onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                        showHostEditor = if (wasSelected || hostDraft.isBlank()) !showHostEditor else false
                                        if (showHostEditor) {
                                            showTailnetEditor = false
                                            showAddHostEditor = false
                                        }
                                    }
                                    MoonlightHostRoute.TAILNET -> {
                                        val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET
                                        onUpdateVPlusConfig { it.copy(hostRoute = route) }
                                        showTailnetEditor = if (wasSelected || tailnetDraft.isBlank()) !showTailnetEditor else false
                                        if (showTailnetEditor) {
                                            showHostEditor = false
                                            showAddHostEditor = false
                                        }
                                    }
                                }
                            },
                            trailingIcon = if (route != MoonlightHostRoute.AUTO_DUAL) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = labelText,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_route_${route.id}")
                        )
                    }
                }
            }

            // Row 2: Client Action + Multi-Host Switcher + Conditional Pair PIN + Sunshine UI + Ping
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferInstalledApp) {
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_launch_app_btn),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        emphasized = true,
                        onClick = onLaunchInstalledApp,
                        testTag = "moonlight_pipeline_launch_app_btn"
                    )
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onInstallModule,
                            testTag = "moonlight_install_module_btn"
                        )
                    } else {
                        PipelineActionChip(
                            label = "Embedded",
                            icon = Icons.Filled.SportsEsports,
                            onClick = { onSetRoutingPreference(ClientRoutingPreference.EMBEDDED) },
                            testTag = "moonlight_switch_embedded_btn"
                        )
                    }
                } else if (!moduleState.isReady) {
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_install_vplus_module),
                        icon = Icons.Filled.Download,
                        emphasized = true,
                        enabled = !moduleState.isInstalling,
                        onClick = onInstallModule,
                        testTag = "moonlight_install_module_btn"
                    )
                    if (!moonlightAppInstalled) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_get_app),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = onLaunchInstalledApp,
                            testTag = "moonlight_get_external_app_btn"
                        )
                    }
                } else {
                    if (sessionState.isStreaming) {
                        PipelineActionChip(
                            label = stringResource(R.string.moonlight_disconnect_btn),
                            icon = Icons.Filled.LinkOff,
                            emphasized = true,
                            onClick = { onStopEmbeddedStream(false) },
                            testTag = "moonlight_disconnect_btn"
                        )
                        PipelineActionChip(
                            label = stringResource(R.string.moonlight_quit_app_btn),
                            icon = Icons.Filled.Stop,
                            emphasized = true,
                            destructive = true,
                            onClick = { onStopEmbeddedStream(true) },
                            testTag = "moonlight_quit_app_btn"
                        )
                    } else {
                        PipelineActionChip(
                            label = stringResource(R.string.moonlight_start_embedded_btn),
                            icon = Icons.Filled.PlayArrow,
                            emphasized = true,
                            onClick = onStartEmbeddedStream,
                            testTag = "moonlight_embedded_toggle_btn"
                        )
                    }
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_feat_pip),
                        icon = Icons.Filled.PictureInPictureAlt,
                        onClick = onEnterPipMode,
                        testTag = "moonlight_pip_btn"
                    )
                }

                if (showEmbeddedControls && activeEndpointDraft.isNotBlank() && !isConnectedOrPaired) {
                    PipelineActionChip(
                        label = sessionState.activePairPin?.let { "PIN $it" }
                            ?: stringResource(R.string.moonlight_pair_pin),
                        icon = Icons.Filled.Key,
                        enabled = !sessionState.isPairing,
                        emphasized = sessionState.activePairPin != null,
                        onClick = { onPairHost(activeEndpointDraft) },
                        testTag = "moonlight_pair_pin_btn"
                    )
                }

                if (showEmbeddedControls) {
                    vPlusConfig.savedHosts.forEach { host ->
                        val selected = host.id == (activeSavedHost?.id ?: "")
                        FilterChip(
                            selected = selected,
                            onClick = {
                                showHostEditor = false
                                showTailnetEditor = false
                                showAddHostEditor = false
                                onUpdateVPlusConfig { cfg ->
                                    cfg.copy(
                                        activeHostId = host.id,
                                        tailnetHost = host.tailnetHost
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (host.isPaired) Icons.Filled.Check else Icons.Filled.Computer,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = host.displayLabel(),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("sunshine_host_chip_${host.id}")
                        )
                    }

                    FilterChip(
                        selected = showAddHostEditor,
                        onClick = {
                            showAddHostEditor = !showAddHostEditor
                            if (showAddHostEditor) {
                                showHostEditor = false
                                showTailnetEditor = false
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.moonlight_host_short_label),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_add_host_chip")
                    )

                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_open_sunshine_ui),
                        icon = Icons.Filled.Language,
                        onClick = onOpenSunshineWebUi,
                        testTag = "moonlight_open_sunshine_browser_btn"
                    )

                    FilterChip(
                        selected = false,
                        enabled = !sessionState.isQueryingHost && activeEndpointDraft.isNotBlank(),
                        onClick = { onProbeHost(activeEndpointDraft) },
                        leadingIcon = {
                            if (sessionState.isQueryingHost) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = "Ping",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_probe_host_btn")
                    )
                }
            }
        }

        if (moduleState.isInstalling) {
            LinearProgressIndicator(
                progress = { moduleState.downloadProgress.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            )
            Text(
                text = moduleState.statusDetail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Expandable inline LAN Host input (+ delete saved host if multiple exist)
        AnimatedVisibility(
            visible = showEmbeddedControls && showHostEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hostDraft,
                    onValueChange = ::updateActiveLanHost,
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_host_short_label),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("192.168.1.100 or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("moonlight_host_input")
                )
                if (vPlusConfig.savedHosts.size > 1 && activeSavedHost != null) {
                    IconButton(
                        onClick = {
                            val remaining = vPlusConfig.savedHosts.filterNot { it.id == activeSavedHost.id }
                            val nextActive = remaining.firstOrNull()
                            onUpdateVPlusConfig { cfg ->
                                cfg.copy(
                                    savedHosts = remaining,
                                    activeHostId = nextActive?.id.orEmpty(),
                                    tailnetHost = nextActive?.tailnetHost.orEmpty()
                                )
                            }
                            if (nextActive != null) {
                                onUpdateHost(nextActive.lanHost)
                            }
                            showHostEditor = false
                        },
                        modifier = Modifier.testTag("moonlight_delete_host_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (hostDraft.isNotBlank()) onProbeHost(hostDraft)
                        showHostEditor = false
                    },
                    modifier = Modifier.testTag("moonlight_host_done_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Expandable inline Tailnet IP input
        AnimatedVisibility(
            visible = showEmbeddedControls && showTailnetEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tailnetDraft,
                    onValueChange = ::updateActiveTailnetHost,
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_tailnet_host_short),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("100.x.y.z or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("moonlight_tailnet_host_input")
                )
                IconButton(
                    onClick = {
                        if (tailnetDraft.isNotBlank()) onProbeHost(tailnetDraft)
                        showTailnetEditor = false
                    },
                    modifier = Modifier.testTag("moonlight_tailnet_host_done_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Expandable inline "+ Host" creator for adding additional Sunshine PCs
        AnimatedVisibility(
            visible = showEmbeddedControls && showAddHostEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newHostNameDraft,
                        onValueChange = { newHostNameDraft = it.take(24) },
                        label = { Text("Name (optional)", maxLines = 1) },
                        placeholder = { Text("Living Room PC") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_name_input")
                    )
                    OutlinedTextField(
                        value = newHostLanDraft,
                        onValueChange = { newHostLanDraft = it },
                        label = { Text("LAN IP", maxLines = 1) },
                        placeholder = { Text("192.168.1.50") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_lan_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newHostTailnetDraft,
                        onValueChange = { newHostTailnetDraft = it },
                        label = { Text("Tailnet IP", maxLines = 1) },
                        placeholder = { Text("100.x.y.z or *.ts.net") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_tailnet_input")
                    )
                    val canSaveNew = newHostLanDraft.isNotBlank() || newHostTailnetDraft.isNotBlank()
                    IconButton(
                        enabled = canSaveNew,
                        onClick = {
                            val cleanLan = newHostLanDraft.trim()
                            val cleanTailnet = newHostTailnetDraft.trim()
                            val created = SunshineHostProfile(
                                id = "host_${System.currentTimeMillis()}",
                                name = newHostNameDraft.trim(),
                                lanHost = cleanLan,
                                tailnetHost = cleanTailnet,
                                isPaired = false
                            )
                            val seededExisting = if (
                                vPlusConfig.savedHosts.isEmpty() &&
                                (hostDraft.isNotBlank() || tailnetDraft.isNotBlank())
                            ) {
                                listOf(
                                    SunshineHostProfile(
                                        id = "host_default",
                                        name = "",
                                        lanHost = hostDraft.trim(),
                                        tailnetHost = tailnetDraft.trim(),
                                        isPaired = isConnectedOrPaired
                                    )
                                )
                            } else {
                                vPlusConfig.savedHosts
                            }
                            onUpdateVPlusConfig { cfg ->
                                cfg.copy(
                                    savedHosts = seededExisting + created,
                                    activeHostId = created.id,
                                    tailnetHost = created.tailnetHost
                                )
                            }
                            onUpdateHost(created.lanHost)
                            newHostNameDraft = ""
                            newHostLanDraft = ""
                            newHostTailnetDraft = ""
                            showAddHostEditor = false
                        },
                        modifier = Modifier.testTag("moonlight_new_host_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.action_save),
                            tint = if (canSaveNew) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                    IconButton(
                        onClick = { showAddHostEditor = false },
                        modifier = Modifier.testTag("moonlight_new_host_cancel_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Show status/error line only when relevant (error, active pairing PIN, or querying)
        AnimatedVisibility(
            visible = showEmbeddedControls && (
                sessionState.error != null ||
                    sessionState.activePairPin != null ||
                    sessionState.isQueryingHost ||
                    showHostEditor ||
                    showTailnetEditor
                ),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Text(
                text = sessionState.error ?: sessionState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (sessionState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

/**
 * Moonlight stream, frame pacing, audio, touch, two-way DDC/CI brightness chips, and live HUD stats,
 * docked inside the Display settings section below resolution/FPS/bitrate/codec.
 */
@Composable
fun MoonlightDisplaySettingsSection(
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onSetSyncedBrightness: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val showEmbeddedControls = moduleState.isReady || routingPreference == ClientRoutingPreference.EMBEDDED
    AnimatedVisibility(
        visible = showEmbeddedControls,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((-8).dp)
            ) {
                // Frame Pacing + Stream Features (ABR & HDR/4:4:4 live in Display Bitrate/Codec rows above)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoonlightFramePacingMode.entries.forEach { pacing ->
                        FilterChip(
                            selected = vPlusConfig.framePacing == pacing,
                            onClick = { onUpdateVPlusConfig { it.copy(framePacing = pacing) } },
                            label = {
                                Text(
                                    text = pacing.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_pacing_${pacing.id}")
                        )
                    }
                    PipelineFeatureChip(
                        selected = vPlusConfig.virtualDisplayOnHost,
                        label = stringResource(R.string.moonlight_feat_virtual_display),
                        icon = Icons.Filled.Monitor,
                        onClick = { onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = !it.virtualDisplayOnHost) } },
                        testTag = "moonlight_vplus_vdisplay"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.backgroundPlay,
                        label = stringResource(R.string.moonlight_feat_background_play),
                        icon = Icons.Filled.Headphones,
                        onClick = { onUpdateVPlusConfig { it.copy(backgroundPlay = !it.backgroundPlay) } },
                        testTag = "moonlight_vplus_bg_play"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.showStatsOverlay,
                        label = stringResource(R.string.moonlight_feat_stats_hud),
                        icon = Icons.Filled.Tune,
                        onClick = { onUpdateVPlusConfig { it.copy(showStatsOverlay = !it.showStatsOverlay) } },
                        testTag = "moonlight_vplus_stats"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.rumbleEnabled,
                        label = stringResource(R.string.moonlight_feat_rumble),
                        icon = Icons.Filled.Vibration,
                        onClick = { onUpdateVPlusConfig { it.copy(rumbleEnabled = !it.rumbleEnabled) } },
                        testTag = "moonlight_vplus_rumble"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.gyroAimEnabled,
                        label = stringResource(R.string.moonlight_feat_gyro),
                        icon = Icons.Filled.SportsEsports,
                        onClick = { onUpdateVPlusConfig { it.copy(gyroAimEnabled = !it.gyroAimEnabled) } },
                        testTag = "moonlight_vplus_gyro"
                    )
                }

                // Audio Settings Chips (Channels, Bitrate, Buffer, Host Audio, Mute Client, Mic Pass)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoonlightAudioChannels.entries.forEach { ch ->
                        FilterChip(
                            selected = vPlusConfig.audioChannels == ch,
                            onClick = { onUpdateVPlusConfig { it.copy(audioChannels = ch) } },
                            label = {
                                Text(
                                    text = ch.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_audio_${ch.id}")
                        )
                    }
                    MoonlightAudioBitrate.entries.forEach { br ->
                        FilterChip(
                            selected = vPlusConfig.audioBitrate == br,
                            onClick = { onUpdateVPlusConfig { it.copy(audioBitrate = br) } },
                            label = {
                                Text(
                                    text = br.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_audio_br_${br.id}")
                        )
                    }
                    MoonlightAudioLatency.entries.forEach { lat ->
                        FilterChip(
                            selected = vPlusConfig.audioLatency == lat,
                            onClick = { onUpdateVPlusConfig { it.copy(audioLatency = lat) } },
                            label = {
                                Text(
                                    text = lat.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_audio_lat_${lat.id}")
                        )
                    }
                    FilterChip(
                        selected = vPlusConfig.playAudioOnHost,
                        onClick = { onUpdateVPlusConfig { it.copy(playAudioOnHost = !it.playAudioOnHost) } },
                        label = {
                            Text(
                                text = stringResource(R.string.moonlight_feat_host_audio),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_host_audio")
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.muteClientAudio,
                        label = stringResource(R.string.moonlight_feat_mute_client),
                        icon = Icons.AutoMirrored.Filled.VolumeOff,
                        onClick = { onUpdateVPlusConfig { it.copy(muteClientAudio = !it.muteClientAudio) } },
                        testTag = "moonlight_mute_client"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.micPassthrough,
                        label = stringResource(R.string.moonlight_feat_mic),
                        icon = Icons.Filled.Mic,
                        onClick = { onUpdateVPlusConfig { it.copy(micPassthrough = !it.micPassthrough) } },
                        testTag = "moonlight_mic_pass"
                    )
                }

                // Touch Mode + DDC/CI Monitor Brightness Sync Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoonlightTouchMode.entries.forEach { touch ->
                        FilterChip(
                            selected = vPlusConfig.touchMode == touch,
                            onClick = { onUpdateVPlusConfig { it.copy(touchMode = touch) } },
                            leadingIcon = if (vPlusConfig.touchMode == touch) {
                                { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = {
                                Text(
                                    text = touch.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_touch_${touch.id}")
                        )
                    }
                    MoonlightBrightnessSyncMode.entries.forEach { mode ->
                        FilterChip(
                            selected = vPlusConfig.brightnessSyncMode == mode,
                            onClick = { onUpdateVPlusConfig { it.copy(brightnessSyncMode = mode) } },
                            leadingIcon = if (mode != MoonlightBrightnessSyncMode.OFF) {
                                { Icon(Icons.Filled.Brightness6, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = {
                                Text(
                                    text = if (mode == MoonlightBrightnessSyncMode.OFF) {
                                        "${stringResource(R.string.moonlight_feat_ddc_brightness)}: Off"
                                    } else {
                                        "DDC/CI ${mode.label}"
                                    },
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_ddc_${mode.id}")
                        )
                    }
                }

                // DDC/CI Brightness preset & step chips — ONLY shown in Two-Way mode
                AnimatedVisibility(
                    visible = vPlusConfig.brightnessSyncMode == MoonlightBrightnessSyncMode.TWO_WAY,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    val displayPct = (sessionState.hostBrightnessPct ?: vPlusConfig.syncedBrightnessPct).coerceIn(1, 100)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = true,
                                onClick = { onSetSyncedBrightness(displayPct) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Brightness6,
                                        contentDescription = stringResource(R.string.moonlight_feat_ddc_brightness),
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "$displayPct%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_current")
                            )
                            FilterChip(
                                selected = false,
                                enabled = displayPct > 1,
                                onClick = { onSetSyncedBrightness((displayPct - 10).coerceIn(1, 100)) },
                                label = {
                                    Text(
                                        text = "-10%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_dec")
                            )
                            FilterChip(
                                selected = false,
                                enabled = displayPct < 100,
                                onClick = { onSetSyncedBrightness((displayPct + 10).coerceIn(1, 100)) },
                                label = {
                                    Text(
                                        text = "+10%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_inc")
                            )
                            listOf(25, 50, 75, 100).forEach { pct ->
                                FilterChip(
                                    selected = displayPct == pct,
                                    onClick = { onSetSyncedBrightness(pct) },
                                    label = {
                                        Text(
                                            text = "$pct%",
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("moonlight_ddc_pct_$pct")
                                )
                            }
                        }
                        if (sessionState.brightnessBridgeStatus.isNotBlank()) {
                            Text(
                                text = sessionState.brightnessBridgeStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            } // end chip stack

            // Expanded Live Telemetry Strip with Jitter, Loss, Drops & RTT Sparkline
            AnimatedVisibility(
                visible = sessionState.isStreaming && vPlusConfig.showStatsOverlay,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                val sparkBarColor = MaterialTheme.colorScheme.primary
                val sparkWarnColor = MaterialTheme.colorScheme.error
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("moonlight_vplus_live_stats")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${sessionState.activeCodec} · ${sessionState.fps.toInt()} FPS",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (sessionState.activeHostRouteLabel.isNotBlank()) {
                                Text(
                                    text = sessionState.activeHostRouteLabel,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Text(
                                text = "${"%.1f".format(sessionState.effectiveBitrateMbps)} Mbps${if (vPlusConfig.adaptiveBitrate) " (ABR)" else ""}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (sessionState.isBackgroundPlayActive) {
                                Text(
                                    text = "BG PLAY",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RTT ${"%.1f".format(sessionState.rttMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jit ${"%.1f".format(sessionState.jitterMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Loss ${"%.1f".format(sessionState.packetLossPct)}%",
                                style = MonoTextStyle,
                                color = if (sessionState.packetLossPct > 0.5f) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "Dec ${"%.1f".format(sessionState.decodeMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Drops N:${sessionState.droppedNetworkFrames} D:${sessionState.droppedDecodeFrames}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (sessionState.rttHistoryMs.isNotEmpty()) {
                            val samples = sessionState.rttHistoryMs
                            val maxVal = (samples.maxOrNull() ?: 20f).coerceAtLeast(10f)
                            Canvas(
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(16.dp)
                            ) {
                                val slotW = size.width / 24f
                                val barW = (slotW * 0.7f).coerceAtLeast(2f)
                                samples.forEachIndexed { idx, value ->
                                    val ratio = (value / maxVal).coerceIn(0.08f, 1f)
                                    val barH = size.height * ratio
                                    drawRect(
                                        color = if (value > 60f) sparkWarnColor else sparkBarColor,
                                        topLeft = Offset(idx * slotW, size.height - barH),
                                        size = Size(barW, barH)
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

private enum class MoonlightForkTab(val id: String, val label: String) {
    DISPLAY("display", "Display"),
    INPUT("input", "Input"),
    HOST("host", "Host")
}

private val STICK_DEADZONE_PRESETS = listOf(0, 5, 10, 15, 20)

/**
 * Compact tabbed inline panel exposing Moonlight fork parity controls
 * (Artemis / Noir / Apollo): video stretch/decode, controller deadzone & swaps, and Wake-on-LAN / host lifecycle.
 */
@Composable
fun QuickMoonlightForkPanel(
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onWakeHost: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(MoonlightForkTab.DISPLAY) }
    val discoveredMac = sessionState.hostInfo?.macAddress.orEmpty().trim()
    val savedHostMac = vPlusConfig.activeSavedHost()?.macAddress.orEmpty().trim()
    val initialMac = vPlusConfig.hostMacAddress.ifBlank { savedHostMac.ifBlank { discoveredMac } }
    var macDraft by remember(vPlusConfig.hostMacAddress, savedHostMac, discoveredMac) {
        mutableStateOf(initialMac)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("moonlight_fork_config_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoonlightForkTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("moonlight_fork_tab_${tab.id}")
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onUpdateVPlusConfig { cfg ->
                            cfg.copy(
                                lowLatencyDecode = true,
                                unlockFps = false,
                                fullColorRange = false,
                                sopsEnabled = true,
                                clipboardSync = true,
                                quitOnDisconnect = false,
                                swapFaceButtons = false,
                                invertScroll = false,
                                stickDeadzonePct = 5,
                                volumeKeysRemote = false,
                                videoStretchMode = MoonlightVideoStretchMode.FIT,
                                backButtonAction = MoonlightBackButtonAction.EXIT_FULLSCREEN
                            )
                        }
                    },
                    modifier = Modifier.testTag("moonlight_fork_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("moonlight_fork_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activeTab) {
                MoonlightForkTab.DISPLAY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoonlightVideoStretchMode.entries.forEach { stretch ->
                            FilterChip(
                                selected = vPlusConfig.videoStretchMode == stretch,
                                onClick = { onUpdateVPlusConfig { it.copy(videoStretchMode = stretch) } },
                                label = { Text(stretch.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("moonlight_fork_stretch_${stretch.id}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = vPlusConfig.lowLatencyDecode,
                            label = "Low-Lat Decode",
                            icon = Icons.Filled.Speed,
                            onClick = { onUpdateVPlusConfig { it.copy(lowLatencyDecode = !it.lowLatencyDecode) } },
                            testTag = "moonlight_fork_low_latency"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.unlockFps,
                            label = "Unlock FPS",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onUpdateVPlusConfig { it.copy(unlockFps = !it.unlockFps) } },
                            testTag = "moonlight_fork_unlock_fps"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.fullColorRange,
                            label = "Full Range",
                            icon = Icons.Filled.Tune,
                            onClick = { onUpdateVPlusConfig { it.copy(fullColorRange = !it.fullColorRange) } },
                            testTag = "moonlight_fork_full_range"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.sopsEnabled,
                            label = "SOPS",
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateVPlusConfig { it.copy(sopsEnabled = !it.sopsEnabled) } },
                            testTag = "moonlight_fork_sops"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.virtualDisplayOnHost,
                            label = stringResource(R.string.moonlight_feat_virtual_display),
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = !it.virtualDisplayOnHost) } },
                            testTag = "moonlight_fork_vdisplay"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.hdrEnabled,
                            label = stringResource(R.string.moonlight_feat_hdr),
                            icon = Icons.Filled.HdrOn,
                            onClick = { onUpdateVPlusConfig { it.copy(hdrEnabled = !it.hdrEnabled) } },
                            testTag = "moonlight_fork_hdr"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.chroma444,
                            label = stringResource(R.string.moonlight_feat_chroma444),
                            icon = Icons.Filled.Tune,
                            onClick = { onUpdateVPlusConfig { it.copy(chroma444 = !it.chroma444) } },
                            testTag = "moonlight_fork_chroma444"
                        )
                    }
                }

                MoonlightForkTab.INPUT -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoonlightBackButtonAction.entries.forEach { action ->
                            FilterChip(
                                selected = vPlusConfig.backButtonAction == action,
                                onClick = { onUpdateVPlusConfig { it.copy(backButtonAction = action) } },
                                label = { Text(action.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("moonlight_fork_back_${action.id}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        STICK_DEADZONE_PRESETS.forEach { pct ->
                            FilterChip(
                                selected = vPlusConfig.stickDeadzonePct == pct,
                                onClick = { onUpdateVPlusConfig { it.copy(stickDeadzonePct = pct) } },
                                label = { Text("DZ $pct%", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("moonlight_fork_dz_$pct")
                            )
                        }
                        PipelineFeatureChip(
                            selected = vPlusConfig.swapFaceButtons,
                            label = "Swap A/B·X/Y",
                            icon = Icons.Filled.SportsEsports,
                            onClick = { onUpdateVPlusConfig { it.copy(swapFaceButtons = !it.swapFaceButtons) } },
                            testTag = "moonlight_fork_swap_abxy"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.invertScroll,
                            label = "Invert Scroll",
                            icon = Icons.Filled.TouchApp,
                            onClick = { onUpdateVPlusConfig { it.copy(invertScroll = !it.invertScroll) } },
                            testTag = "moonlight_fork_invert_scroll"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.volumeKeysRemote,
                            label = "Vol → Host",
                            icon = Icons.Filled.Headphones,
                            onClick = { onUpdateVPlusConfig { it.copy(volumeKeysRemote = !it.volumeKeysRemote) } },
                            testTag = "moonlight_fork_vol_keys"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.rumbleEnabled,
                            label = stringResource(R.string.moonlight_feat_rumble),
                            icon = Icons.Filled.Vibration,
                            onClick = { onUpdateVPlusConfig { it.copy(rumbleEnabled = !it.rumbleEnabled) } },
                            testTag = "moonlight_fork_rumble"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.gyroAimEnabled,
                            label = stringResource(R.string.moonlight_feat_gyro),
                            icon = Icons.Filled.SportsEsports,
                            onClick = { onUpdateVPlusConfig { it.copy(gyroAimEnabled = !it.gyroAimEnabled) } },
                            testTag = "moonlight_fork_gyro"
                        )
                    }
                }

                MoonlightForkTab.HOST -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = vPlusConfig.wolEnabled,
                            label = "Wake-on-LAN",
                            icon = Icons.Filled.PowerSettingsNew,
                            onClick = { onUpdateVPlusConfig { it.copy(wolEnabled = !it.wolEnabled) } },
                            testTag = "moonlight_fork_wol"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.clipboardSync,
                            label = "Clipboard Sync",
                            icon = Icons.Filled.Tune,
                            onClick = { onUpdateVPlusConfig { it.copy(clipboardSync = !it.clipboardSync) } },
                            testTag = "moonlight_fork_clipboard"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.quitOnDisconnect,
                            label = "Quit on Exit",
                            icon = Icons.Filled.Stop,
                            onClick = { onUpdateVPlusConfig { it.copy(quitOnDisconnect = !it.quitOnDisconnect) } },
                            testTag = "moonlight_fork_quit_on_dc"
                        )
                        PipelineFeatureChip(
                            selected = vPlusConfig.backgroundPlay,
                            label = stringResource(R.string.moonlight_feat_background_play),
                            icon = Icons.Filled.Headphones,
                            onClick = { onUpdateVPlusConfig { it.copy(backgroundPlay = !it.backgroundPlay) } },
                            testTag = "moonlight_fork_bg_play"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = macDraft,
                            onValueChange = { raw ->
                                macDraft = raw.uppercase().take(17)
                                val clean = raw.trim().uppercase()
                                onUpdateVPlusConfig { cfg ->
                                    val activeId = cfg.activeSavedHost()?.id
                                    val updated = if (activeId != null) {
                                        cfg.savedHosts.map { host ->
                                            if (host.id == activeId) host.copy(macAddress = clean) else host
                                        }
                                    } else {
                                        cfg.savedHosts
                                    }
                                    cfg.copy(hostMacAddress = clean, savedHosts = updated)
                                }
                            },
                            label = { Text("Host MAC", maxLines = 1) },
                            placeholder = { Text("AA:BB:CC:DD:EE:FF", style = MonoTextStyle) },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("moonlight_fork_mac_input")
                        )
                        OutlinedButton(
                            onClick = { onWakeHost(macDraft) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_wake_pc_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Wake PC", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PipelineActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    FilterChip(
        selected = emphasized,
        enabled = enabled,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        colors = when {
            destructive -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
            )
            emphasized -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            else -> FilterChipDefaults.filterChipColors()
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
internal fun PipelineFeatureChip(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}
