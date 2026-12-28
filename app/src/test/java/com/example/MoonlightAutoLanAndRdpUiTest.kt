package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightAppEntry
import com.example.core.moonlight.MoonlightHostInfo
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.formatLaunchFailureMessage
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.steam.SteamLinkSessionState
import com.example.core.vnc.VncSessionState
import com.example.data.DockSettings
import com.example.ui.DockUiState
import com.example.ui.components.MoonlightSetupSection
import com.example.ui.components.RdpPipelinePanel
import com.example.ui.screens.StreamViewportCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MoonlightAutoLanAndRdpUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun moonlightAutoChipExpandsInlineLanSubChipsWithoutPopup() {
        var config = MoonlightVPlusConfig(hostRoute = MoonlightHostRoute.AUTO_DUAL)

        composeRule.setContent {
            MaterialTheme {
                MoonlightSetupSection(
                    sunshineHost = "192.168.1.40",
                    moonlightAppInstalled = false,
                    routingPreference = ClientRoutingPreference.EMBEDDED,
                    moduleState = ModuleInstallState(
                        moduleId = "feature_moonlight",
                        isSplitInstalled = true,
                        isEmbeddedEnabled = true,
                        downloadProgress = 1f
                    ),
                    vPlusConfig = config,
                    sessionState = MoonlightSessionState(),
                    onSetRoutingPreference = {},
                    onInstallModule = {},
                    onLaunchInstalledApp = {},
                    onUpdateHost = {},
                    onProbeHost = {},
                    onPairHost = {},
                    onOpenSunshineWebUi = {},
                    onUpdateVPlusConfig = { transform -> config = transform(config) },
                    onStartEmbeddedStream = {},
                    onStopEmbeddedStream = {}
                )
            }
        }

        // Auto, Tailnet, WireGuard, Disable, Remove, LAN IP, and Ping chips are removed from the strip
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_route_auto").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_route_tailnet").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_route_wireguard").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_disable_module_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_remove_mode_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_auto_lan_ip_chip").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_probe_host_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_add_host_chip").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("moonlight_find_host_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("moonlight_add_host_chip").assertIsDisplayed()
    }

    @Test
    fun moonlightStandbyLaunchButtonShowsCopyPinAndOpenHostWhenUnpaired() {
        var startTriggered = false

        composeRule.setContent {
            MaterialTheme {
                StreamViewportCard(
                    uiState = DockUiState(
                        streamConfig = StreamConfig(mode = RemoteMode.MOONLIGHT)
                    ),
                    telemetry = StreamTelemetry(activeMode = RemoteMode.MOONLIGHT),
                    connectedEndpoint = null,
                    resolutionLabelStyle = ResolutionLabelStyle.entries.first(),
                    targetScreenOn = true,
                    autoRotateCamera = true,
                    manualRotationOffsetDeg = 0,
                    onRotateCamera90 = {},
                    onToggleAutoRotateCamera = {},
                    onAttachSurface = {},
                    onStartStream = { startTriggered = true },
                    onStopStream = {},
                    onReconnectStream = {},
                    onApplyLiveConfigChange = {},
                    onTogglePower = {},
                    onSendTouch = { _, _, _ -> },
                    sunshineHost = "192.168.1.40",
                    moonlightVPlusConfig = MoonlightVPlusConfig(hostRoute = MoonlightHostRoute.AUTO_DUAL),
                    moonlightSessionState = MoonlightSessionState(
                        hostInfo = MoonlightHostInfo(
                            host = "192.168.1.40",
                            hostName = "GamingPC",
                            isPaired = false
                        )
                    ),
                    moonlightModuleReady = true,
                    moonlightRoutingPreference = ClientRoutingPreference.EMBEDDED
                )
            }
        }

        composeRule.onNodeWithTag("stream_toggle_button")
            .assertIsDisplayed()
            .assertTextContains("Copy PIN & Open Host")
            .performClick()
        assertTrue(startTriggered)
    }

    @Test
    fun rdpPipelinePanelUsesEmbeddedConnectInsteadOfProbeFallback() {
        var connected = false

        composeRule.setContent {
            MaterialTheme {
                RdpPipelinePanel(
                    rdpInstalled = false,
                    freeRdpAppInstalled = false,
                    routingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
                    moduleState = ModuleInstallState(
                        moduleId = "feature_freerdp",
                        isSplitInstalled = true,
                        isEmbeddedEnabled = true,
                        downloadProgress = 1f,
                        hasNativeCore = false
                    ),
                    rdpConfig = FreeRdpConfig(lanHost = "192.168.1.50"),
                    rdpState = FreeRdpSessionState(isNativeAvailable = false),
                    fallbackLanIp = "",
                    fallbackTailnetIp = "",
                    fallbackWireGuardIp = "",
                    onSetRoutingPreference = {},
                    onUpdateConfig = {},
                    onEnableModule = {},
                    onProbeHost = {},
                    onConnectEmbedded = { connected = true },
                    onDisconnectEmbedded = {},
                    onOpenExternalRdp = {}
                )
            }
        }

        composeRule.onNodeWithTag("rdp_connect_freerdp_btn")
            .assertIsDisplayed()
            .assertTextContains("RDP")
            .performClick()
        assertTrue(connected)
    }

    @Test
    fun standbyMoonlightTelemetryDoesNotShowBgPillWhenNotStreaming() {
        val telemetry = computeEffectiveStreamTelemetry(
            mode = RemoteMode.MOONLIGHT,
            streamTelemetry = StreamTelemetry(activeMode = RemoteMode.MOONLIGHT),
            moonlightSessionState = MoonlightSessionState(
                hostInfo = MoonlightHostInfo(host = "192.168.1.7", hostName = "DESKTOP-T114CU3", isPaired = true),
                isStreaming = false,
                isConnected = false,
                isBackgroundPlayActive = true
            ),
            vncSessionState = VncSessionState(),
            freeRdpSessionState = FreeRdpSessionState(),
            extraRemoteState = ExtraRemoteState(),
            steamLinkState = SteamLinkSessionState(),
            embeddedStreamWebSession = null,
            settings = DockSettings()
        )
        assertEquals("Moonlight", telemetry.transportLabel)

        val liveTelemetry = computeEffectiveStreamTelemetry(
            mode = RemoteMode.MOONLIGHT,
            streamTelemetry = StreamTelemetry(activeMode = RemoteMode.MOONLIGHT),
            moonlightSessionState = MoonlightSessionState(
                hostInfo = MoonlightHostInfo(host = "192.168.1.7", hostName = "DESKTOP-T114CU3", isPaired = true),
                isStreaming = true,
                isConnected = true,
                isBackgroundPlayActive = true
            ),
            vncSessionState = VncSessionState(),
            freeRdpSessionState = FreeRdpSessionState(),
            extraRemoteState = ExtraRemoteState(),
            steamLinkState = SteamLinkSessionState(),
            embeddedStreamWebSession = null,
            settings = DockSettings()
        )
        assertEquals("Moonlight • BG", liveTelemetry.transportLabel)
    }

    @Test
    fun moonlightPermissionErrorSurfacesOpenWebUiRecoveryInPanelAndViewport() {
        var panelOpenWebUi = false
        var viewportOpenWebUi = false
        val errMsg = formatLaunchFailureMessage(
            action = "launch",
            activeRoute = "LAN",
            rawDetail = "Permission denied: this device lacks the &quot;Launch applications&quot; permission",
            statusCode = 403
        )

        composeRule.setContent {
            MaterialTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    MoonlightSetupSection(
                        sunshineHost = "192.168.1.7",
                        moonlightAppInstalled = false,
                        routingPreference = ClientRoutingPreference.EMBEDDED,
                        moduleState = ModuleInstallState(
                            moduleId = "feature_moonlight",
                            isSplitInstalled = true,
                            isEmbeddedEnabled = true,
                            downloadProgress = 1f
                        ),
                        vPlusConfig = MoonlightVPlusConfig(hostRoute = MoonlightHostRoute.AUTO_DUAL),
                        sessionState = MoonlightSessionState(error = errMsg),
                        onSetRoutingPreference = {},
                        onInstallModule = {},
                        onLaunchInstalledApp = {},
                        onUpdateHost = {},
                        onProbeHost = {},
                        onPairHost = {},
                        onOpenSunshineWebUi = { panelOpenWebUi = true },
                        onUpdateVPlusConfig = {},
                        onStartEmbeddedStream = {},
                        onStopEmbeddedStream = {}
                    )
                    StreamViewportCard(
                        uiState = DockUiState(
                            streamConfig = StreamConfig(mode = RemoteMode.MOONLIGHT)
                        ),
                        telemetry = StreamTelemetry(activeMode = RemoteMode.MOONLIGHT),
                        connectedEndpoint = null,
                        resolutionLabelStyle = ResolutionLabelStyle.entries.first(),
                        targetScreenOn = true,
                        autoRotateCamera = true,
                        manualRotationOffsetDeg = 0,
                        onRotateCamera90 = {},
                        onToggleAutoRotateCamera = {},
                        onAttachSurface = {},
                        onStartStream = {},
                        onStopStream = {},
                        onReconnectStream = {},
                        onApplyLiveConfigChange = {},
                        onTogglePower = {},
                        onSendTouch = { _, _, _ -> },
                        fillViewportHeight = false,
                        sunshineHost = "192.168.1.7",
                        moonlightVPlusConfig = MoonlightVPlusConfig(hostRoute = MoonlightHostRoute.AUTO_DUAL),
                        moonlightSessionState = MoonlightSessionState(
                            hostInfo = MoonlightHostInfo(host = "192.168.1.7", hostName = "DESKTOP-T114CU3", isPaired = true),
                            apps = listOf(MoonlightAppEntry(id = 1, title = "Desktop")),
                            error = errMsg
                        ),
                        moonlightModuleReady = true,
                        moonlightRoutingPreference = ClientRoutingPreference.EMBEDDED,
                        onOpenSunshineWebUi = { viewportOpenWebUi = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("moonlight_pipeline_status_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Launch applications", substring = true)
        composeRule.onNodeWithTag("moonlight_permission_webui_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(panelOpenWebUi)

        composeRule.onNodeWithTag("preview_moonlight_error_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Launch applications", substring = true)
        composeRule.onNodeWithTag("preview_moonlight_open_webui_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(viewportOpenWebUi)
    }
}
