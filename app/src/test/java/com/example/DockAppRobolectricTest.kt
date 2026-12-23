package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceRole
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.ui.components.DockAmbientHeader
import com.example.ui.components.DockHeaderDeviceItem
import com.example.ui.components.SavedDeviceProfilesCard
import com.example.ui.components.StreamTransportFamily
import com.example.ui.components.StreamTransportHeader
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.vnc.VncSessionState
import com.example.data.DockSettings
import com.example.ui.screens.ControlConnectionDrawer
import com.example.ui.screens.ControlTransport
import com.example.ui.screens.LinkScreen
import com.example.ui.screens.StreamTuningCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h915dp")
@ConscryptMode(ConscryptMode.Mode.OFF)
class DockAppRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string resources from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.getString(R.string.app_name).isNotEmpty())
        assertEquals("Saved Devices", context.getString(R.string.section_device_profiles))
    }

    @Test
    fun `savedDeviceProfilesCard merges link peers telemetry and renames section to Devices`() {
        val savedProfile = SavedDeviceProfile(
            profileId = "phone-1",
            displayName = "Pixel Tablet",
            role = DeviceRole.TABLET,
            adbHost = "192.168.1.40"
        )
        val localTelemetry = PeerDeviceTelemetry(
            deviceKey = "local-device",
            deviceName = "Pixel Phone",
            role = DeviceRole.PHONE,
            batteryPercent = 82,
            isCharging = true,
            networkType = "Wi-Fi",
            isOnline = true,
            source = "http"
        )
        val matchedTelemetry = PeerDeviceTelemetry(
            deviceKey = "phone-1",
            deviceName = "Pixel Tablet",
            role = DeviceRole.TABLET,
            ipAddress = "192.168.1.40",
            batteryPercent = 65,
            isOnline = true,
            source = "http"
        )
        val unsavedTelemetry = PeerDeviceTelemetry(
            deviceKey = "unsaved-watch",
            deviceName = "Galaxy Watch",
            role = DeviceRole.WATCH,
            ipAddress = "192.168.1.77",
            batteryPercent = 90,
            isOnline = true,
            source = "http"
        )
        val unsavedLinkPeer = DiscoveredLinkPeer(
            id = "peer-steam-deck",
            name = "Steam Deck",
            transport = LinkTransportType.WIFI_MDNS,
            address = "192.168.1.99",
            detail = "LAN"
        )

        var searchAllClicked = false
        var savedPeerFromClick: DiscoveredLinkPeer? = null

        composeRule.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SavedDeviceProfilesCard(
                        profiles = listOf(savedProfile),
                        activeProfileIds = setOf("phone-1"),
                        onApplyProfile = {},
                        onSaveCurrentToProfile = {},
                        onRenameProfile = { _, _ -> },
                        onSetRole = { _, _ -> },
                        onResetSettings = {},
                        onDeleteProfile = {},
                        onMergeProfiles = { _, _ -> },
                        peerTelemetryByKey = mapOf(
                            matchedTelemetry.deviceKey to matchedTelemetry,
                            unsavedTelemetry.deviceKey to unsavedTelemetry
                        ),
                        localTelemetry = localTelemetry,
                        linkTransportState = LinkTransportState(
                            discoveredPeers = listOf(unsavedLinkPeer)
                        ),
                        onRefreshFleetTelemetry = {},
                        onSetShareTelemetryEnabled = {},
                        onSetBackgroundTelemetryEnabled = {},
                        onSearchAllDevices = { searchAllClicked = true },
                        onStopSearchAllDevices = {},
                        onSavePeerAsProfile = {},
                        onSaveDiscoveredPeerAsProfile = { savedPeerFromClick = it }
                    )
                }
            }
        }

        // Merged total: 1 saved profile + 1 unsaved telemetry peer + 1 unsaved discovered Link peer = 3
        composeRule.onNodeWithText("SAVED DEVICES (3)").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_devices_quick_switch_prof_phone-1").assertIsDisplayed()
        composeRule.onNodeWithTag("link_fleet_refresh_all_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("devices_search_all_btn").assertIsDisplayed().performClick()
        assertTrue(searchAllClicked)
        composeRule.onNodeWithTag("fleet_save_profile_${unsavedTelemetry.deviceKey}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_discovered_peer_${unsavedLinkPeer.id}").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("dock_peer_save_${unsavedLinkPeer.id}").performScrollTo().performClick()
        assertEquals(unsavedLinkPeer, savedPeerFromClick)
    }

    @Test
    fun `dockAmbientHeader stays collapsed with multiple online devices until user expands`() {
        val headerDevices = listOf(
            DockHeaderDeviceItem(
                key = "watch-1",
                displayName = "Galaxy Watch",
                role = DeviceRole.WATCH,
                isOnline = true,
                isActiveConnected = true,
                batteryPercent = 88
            ),
            DockHeaderDeviceItem(
                key = "tablet-1",
                displayName = "Pixel Tablet",
                role = DeviceRole.TABLET,
                isOnline = true,
                isActiveConnected = true,
                batteryPercent = 72
            )
        )

        composeRule.setContent {
            MaterialTheme {
                DockAmbientHeader(
                    subtitle = "Ready",
                    isAdbConnected = true,
                    isConnected = true,
                    headerDevices = headerDevices,
                    onOpenSettings = {}
                )
            }
        }

        // Must NOT auto-expand when multiple online/connected devices exist
        assertEquals(0, composeRule.onAllNodesWithTag("dock_header_device_watch-1").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_header_device_tablet-1").fetchSemanticsNodes().size)

        // Expands only when tapped by the user
        composeRule.onNodeWithTag("dock_header_expand_toggle").performClick()
        composeRule.onNodeWithTag("dock_header_device_watch-1").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_header_device_tablet-1").assertIsDisplayed()
    }

    @Test
    fun `linkScreen no longer renders moved fleet devices card`() {
        composeRule.setContent {
            MaterialTheme {
                LinkScreen(
                    state = DeviceLinkState(),
                    transportState = LinkTransportState(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    activeDeviceName = null,
                    savedDevices = emptyList(),
                    onConnectPeer = {},
                    onConnectDevice = {},
                    onDisconnectLink = {},
                    onRefreshCategory = { _, _ -> },
                    onSetVolume = { _, _ -> },
                    onSetRingerMode = {},
                    onSetDndMode = {},
                    onMediaAction = {},
                    onSeekMedia = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onSelectMediaApp = {},
                    onSelectAudioOutput = {},
                    onOpenAudioOutputSwitcher = {},
                    onToggleFindDevice = {},
                    onSetBrightness = {},
                    onSetAutoBrightness = {},
                    onSetScreenTimeout = {},
                    onSetAutoRotation = {},
                    onSetForcedOrientation = {},
                    onSetDarkMode = {},
                    onSetNightLight = {},
                    onSetResolution = {},
                    onSetDensity = {},
                    onSetRefreshRate = {},
                    onSetScreenAwake = {},
                    onSetKeepScreenAwake = {},
                    onSetExtraDim = { _, _ -> },
                    onSetAlwaysOnDisplay = {},
                    onSetBatterySaver = {},
                    onReboot = {},
                    onShutdown = {},
                    onLoadManagedApps = {},
                    onLaunchApp = {},
                    onForceStopApp = {},
                    onClearAppData = {},
                    onToggleAppEnabled = { _, _ -> },
                    onUninstallApp = {},
                    onLoadRunningServices = {}
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithTag("link_fleet_refresh_all_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("link_fleet_share_toggle").fetchSemanticsNodes().size)
    }

    @Test
    fun `streamTransportHeader and streamTuningCard support All Transports option`() {
        composeRule.setContent {
            MaterialTheme {
                var activeFamily by remember { mutableStateOf(StreamTransportFamily.SCRCPY) }
                var config by remember { mutableStateOf(StreamConfig(mode = RemoteMode.VIRTUAL_DISPLAY)) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StreamTransportHeader(
                        activeFamily = activeFamily,
                        activeMode = config.mode,
                        isStreaming = false,
                        statusTitle = config.mode.title,
                        statusSubtitle = "${config.mode.shortLabel} · Ready",
                        onSelectFamily = { activeFamily = it },
                        onCycleFamily = {
                            val entries = StreamTransportFamily.entries
                            activeFamily = entries[(entries.indexOf(activeFamily) + 1) % entries.size]
                        },
                        onOpenTerminal = {}
                    )
                    StreamTuningCard(
                        config = config,
                        activeCustomModeId = null,
                        customDockModes = emptyList(),
                        hiddenModeIds = emptySet(),
                        aspectRatioOptions = emptyList(),
                        resolutionLabelStyle = ResolutionLabelStyle.STANDARD,
                        activeDeviceName = "Pixel",
                        hasSavedDeviceProfile = false,
                        lastCustomWidth = 1920,
                        lastCustomHeight = 1080,
                        lastCustomRatioW = 16f,
                        lastCustomRatioH = 9f,
                        serial = "192.168.1.42:5555",
                        autoRotateCamera = false,
                        manualRotationOffsetDeg = 0,
                        onToggleAutoRotateCamera = {},
                        onRotateCamera90 = {},
                        onSelectMode = { config = config.copy(mode = it) },
                        onApplyCustomDockMode = {},
                        onSaveCustomDockMode = {},
                        onDeleteCustomDockMode = {},
                        onRemoveMode = { _, _, _ -> },
                        onRestoreHiddenModes = {},
                        onUpdateConfig = { updater -> config = updater(config) },
                        onResetDeviceProfile = {},
                        transportFamily = activeFamily
                    )
                }
            }
        }

        // In SCP family initially: scrcpy modes shown, Remote Desktop modes hidden
        composeRule.onNodeWithTag("stream_mode_virtual_display").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("stream_mode_moonlight").fetchSemanticsNodes().size)

        // Expand header drawer and select All Transports (ALL)
        composeRule.onNodeWithTag("stream_connection_drawer_toggle").performClick()
        composeRule.onNodeWithTag("stream_family_chip_all").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_family_chip_scrcpy").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_family_chip_rd").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_family_chip_all").performClick()

        // Both Screen Copy and Remote Desktop modes are now visible together
        composeRule.onNodeWithTag("stream_mode_virtual_display").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_mode_moonlight").assertIsDisplayed()
    }

    @Test
    fun `controlConnectionDrawer merges BT, scrcpy, RD, and share input solutions under ALL transport`() {
        var selectedTransport by mutableStateOf(ControlTransport.ALL)

        composeRule.setContent {
            MaterialTheme {
                ControlConnectionDrawer(
                    visible = true,
                    transport = selectedTransport,
                    availableTransports = ControlTransport.entries,
                    onSelectTransport = { selectedTransport = it },
                    onCollapseDrawer = {},
                    availableRdModes = listOf(RemoteMode.VNC, RemoteMode.MOONLIGHT),
                    activeRdMode = RemoteMode.VNC,
                    onSelectRdModeId = {},
                    onOpenRemoteDesktopTab = {},
                    moonlightVPlusConfig = MoonlightVPlusConfig(),
                    moonlightSessionState = MoonlightSessionState(),
                    vncSessionState = VncSessionState(),
                    dsuServerStatus = DsuServerStatus(),
                    settings = DockSettings(),
                    hidState = BluetoothHidState(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    cycleGamepadStyle = {},
                    onUpdateMoonlightVPlusConfig = {},
                    onDispatchRemoteDesktopInput = { _, _ -> },
                    onEnableHid = {},
                    onDisconnectHost = {},
                    onMakeDiscoverable = {},
                    onRefreshHosts = {},
                    onOpenBluetoothSettings = {},
                    onConnectHost = {},
                    onConnectScrcpyControl = {},
                    onScrcpyExpandNotifs = {},
                    onScrcpyRotate = {},
                    onScrcpyBackOrWake = {}
                )
            }
        }

        // Transport chips should all be available
        composeRule.onNodeWithTag("control_input_chip_all").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_input_chip_bt").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_input_chip_scrcpy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_input_chip_rd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_input_chip_sh").performScrollTo().assertIsDisplayed()

        // Under ALL, merged solutions cards are present
        composeRule.onNodeWithTag("merged_solution_card_bt").assertIsDisplayed()
        composeRule.onNodeWithTag("merged_solution_card_scp").assertIsDisplayed()
        composeRule.onNodeWithTag("control_scrcpy_connect_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("merged_solution_card_rd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("merged_solution_card_sh").performScrollTo().assertIsDisplayed()
    }
}

