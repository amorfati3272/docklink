package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightHostInfo
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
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

        // Top-level LAN chip is merged inside Auto
        assertEquals(0, composeRule.onAllNodesWithTag("moonlight_auto_lan_ip_chip").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("moonlight_route_auto").performClick()

        composeRule.onNodeWithTag("moonlight_auto_lan_ip_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("moonlight_route_lan").assertIsDisplayed()
        composeRule.onNodeWithTag("moonlight_auto_lan_ip_chip").performClick()
        composeRule.onNodeWithTag("moonlight_host_input").assertIsDisplayed()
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
}
