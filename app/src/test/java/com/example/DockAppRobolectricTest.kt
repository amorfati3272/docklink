package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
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
import com.example.core.model.DeviceTelemetry
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.vnc.VncSessionState
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockLayoutProfileConfig
import com.example.data.DockSettings
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck
import com.example.data.LinkQuickToggleOption
import com.example.ui.DockUiState
import com.example.ui.components.DockAddWidgetTileCard
import com.example.ui.components.DockWidgetStoreDialog
import com.example.ui.components.FreeformDeckBanner
import com.example.ui.components.LinkDeckBanner
import com.example.ui.components.LinkGridDeckTile
import com.example.ui.screens.ControlConnectionDrawer
import com.example.ui.screens.ControlTransport
import com.example.ui.screens.DockScreen
import com.example.ui.screens.LinkScreen
import com.example.ui.screens.StreamTuningCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals("Devices", context.getString(R.string.section_device_profiles))
        assertEquals("Connection", context.getString(R.string.section_wireless_devices))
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
                        onSavePeerAsProfile = {},
                        onSaveDiscoveredPeerAsProfile = { savedPeerFromClick = it }
                    )
                }
            }
        }

        // Merged total: 1 saved profile + 1 unsaved telemetry peer + 1 unsaved discovered Link peer = 3
        composeRule.onNodeWithText("DEVICES (3)").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_device_profile_phone-1").assertIsDisplayed()
        composeRule.onNodeWithTag("link_fleet_refresh_all_btn").assertIsDisplayed()
        // Removed chips must be absent in Saved Devices
        assertEquals(0, composeRule.onAllNodesWithTag("devices_search_all_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("devices_direct_ip_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("devices_pair_adb_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("devices_add_ip_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("link_fleet_share_toggle").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("link_fleet_bg_toggle").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("fleet_save_profile_${unsavedTelemetry.deviceKey}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dock_discovered_peer_${unsavedLinkPeer.id}").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("dock_peer_save_${unsavedLinkPeer.id}").performScrollTo().performClick()
        assertEquals(unsavedLinkPeer, savedPeerFromClick)

        // When collapsed, quick device switcher strip appears for 1-tap switching without duplicate rows
        composeRule.onNodeWithTag("toggle_device_profiles_card").performScrollTo().performClick()
        composeRule.onNodeWithTag("saved_devices_quick_switch_prof_phone-1").assertIsDisplayed()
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
    fun `dockAmbientHeader hides disconnected devices and opens link on tap`() {
        var openedConnected = false
        var openedLocal = false
        val headerDevices = listOf(
            DockHeaderDeviceItem(
                key = "watch-live",
                displayName = "Galaxy Watch",
                role = DeviceRole.WATCH,
                isOnline = true,
                isActiveConnected = true,
                batteryPercent = 82,
                onConnect = { openedConnected = true }
            ),
            DockHeaderDeviceItem(
                key = "tablet-offline",
                displayName = "Offline Tablet",
                role = DeviceRole.TABLET,
                isOnline = false,
                isActiveConnected = false,
                error = "Failed to connect",
                onConnect = {}
            )
        )
        val localTele = PeerDeviceTelemetry(
            deviceKey = "local",
            deviceName = "SM-S901E",
            batteryPercent = 82
        )

        composeRule.setContent {
            MaterialTheme {
                DockAmbientHeader(
                    subtitle = "Ready",
                    isAdbConnected = true,
                    isConnected = true,
                    headerDevices = headerDevices,
                    localTelemetry = localTele,
                    onOpenThisDeviceLink = { openedLocal = true },
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("dock_header_expand_toggle").performClick()
        composeRule.onNodeWithTag("dock_header_device_watch-live").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_header_this_device_card").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("dock_header_device_tablet-offline").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("dock_header_device_watch-live").performClick()
        assertTrue(openedConnected)

        composeRule.onNodeWithTag("dock_header_expand_toggle").performClick()
        composeRule.onNodeWithTag("dock_header_this_device_card").performClick()
        assertTrue(openedLocal)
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
                    onRefreshHosts = {},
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

        // Under ALL, merged solutions cards and Share Input header button are present
        composeRule.onNodeWithTag("merged_solution_card_bt").assertIsDisplayed()
        composeRule.onNodeWithTag("merged_solution_card_scp").assertIsDisplayed()
        composeRule.onNodeWithTag("control_scrcpy_connect_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("merged_solution_card_rd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_open_share_input_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("control_open_terminal_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dockTileCustomConfig and freeformDockDeck codecs preserve orientations widgets and flags`() {
        val tileConfigs = mapOf(
            "link" to DockTileCustomConfig(
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.MEDIA_CONTROLS,
                quickToggleIds = listOf(
                    LinkQuickToggleOption.MUTE.id,
                    LinkQuickToggleOption.WIFI.id,
                    LinkQuickToggleOption.BLUETOOTH.id
                )
            ),
            "control" to DockTileCustomConfig(
                orientation = DockTileOrientation.VERTICAL,
                widgetStyle = DockTileWidgetStyle.HARDWARE_MONITOR
            )
        )
        val decodedTiles = DockTileCustomConfig.decodeMap(DockTileCustomConfig.encodeMap(tileConfigs))
        assertEquals(DockTileOrientation.HORIZONTAL, decodedTiles["link"]?.orientation)
        assertEquals(DockTileWidgetStyle.MEDIA_CONTROLS, decodedTiles["link"]?.widgetStyle)
        assertEquals(listOf("mute", "wifi", "bt"), decodedTiles["link"]?.quickToggleIds)
        assertEquals(DockTileOrientation.VERTICAL, decodedTiles["control"]?.orientation)
        assertEquals(DockTileWidgetStyle.HARDWARE_MONITOR, decodedTiles["control"]?.widgetStyle)

        val freeformList = listOf(
            FreeformDockDeck(
                id = "ff_media",
                title = "Car Media",
                subtitle = "Spotify controls",
                feature = FreeformDeckFeature.MEDIA_DECK,
                actionKey = "next",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.VERTICAL,
                widgetStyle = DockTileWidgetStyle.QUICK_TOGGLES,
                quickToggleIds = listOf("dark_mode", "dnd"),
                accentKey = "tertiary",
                isVisible = true
            )
        )
        val decodedFreeform = FreeformDockDeck.decodeList(FreeformDockDeck.encodeList(freeformList))
        assertEquals(1, decodedFreeform.size)
        val item = decodedFreeform.first()
        assertEquals("ff_media", item.id)
        assertEquals(FreeformDeckFeature.MEDIA_DECK, item.feature)
        assertEquals("next", item.actionKey)
        assertTrue(item.tapToChangeEnabled)
        assertEquals(DockTileOrientation.VERTICAL, item.orientation)
        assertEquals(DockTileWidgetStyle.QUICK_TOGGLES, item.widgetStyle)
        assertEquals(listOf("dark_mode", "dnd"), item.quickToggleIds)
        assertEquals("tertiary", item.accentKey)
    }

    @Test
    fun `linkGridDeckTile omits tune button and renders widget media quick toggles and hardware monitor`() {
        var config by mutableStateOf(
            DockTileCustomConfig(
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.MEDIA_CONTROLS
            )
        )
        val recordedMedia = mutableListOf<String>()
        val recordedToggles = mutableListOf<String>()

        composeRule.setContent {
            MaterialTheme {
                LinkGridDeckTile(
                    tileConfig = config,
                    linkTransportState = LinkTransportState(isControllingLocalDevice = true),
                    linkDeviceState = DeviceLinkState(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    adbTelemetry = DeviceTelemetry(),
                    localTelemetry = PeerDeviceTelemetry(
                        deviceKey = "local",
                        deviceName = "Pixel",
                        role = DeviceRole.PHONE,
                        batteryPercent = 85,
                        batteryTempC = 34.5f,
                        ramUsedPercent = 50,
                        isOnline = true
                    ),
                    streamTelemetry = StreamTelemetry(),
                    activeDeviceName = "This Device",
                    fallbackBatteryPercent = 85,
                    fallbackIsCharging = false,
                    onOpenLink = {},
                    onLongClick = {},
                    onMediaAction = { recordedMedia += it },
                    onToggleMute = {},
                    onToggleQuickSettingById = { recordedToggles += it }
                )
            }
        }

        // Tune/options icon button must be removed from Touch Grid tiles
        assertEquals(0, composeRule.onAllNodesWithTag("link_deck_options_btn").fetchSemanticsNodes().size)

        // Media controls bar in Horizontal orientation
        composeRule.onNodeWithTag("link_deck_media_prev_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("link_deck_media_play_pause_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("link_deck_media_next_btn").assertIsDisplayed().performClick()
        assertEquals(listOf("previous", "play_pause", "next"), recordedMedia)

        // Switch to Vertical Quick Toggles
        config = DockTileCustomConfig(
            orientation = DockTileOrientation.VERTICAL,
            widgetStyle = DockTileWidgetStyle.QUICK_TOGGLES,
            quickToggleIds = listOf(
                LinkQuickToggleOption.MUTE.id,
                LinkQuickToggleOption.DARK_MODE.id,
                LinkQuickToggleOption.WIFI.id,
                LinkQuickToggleOption.BLUETOOTH.id
            )
        )
        composeRule.onNodeWithTag("link_deck_toggle_mute").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("link_deck_toggle_dark_mode").assertIsDisplayed().performClick()
        assertEquals(listOf("mute", "dark_mode"), recordedToggles)

        // Switch to Hardware Monitor
        config = DockTileCustomConfig(
            orientation = DockTileOrientation.HORIZONTAL,
            widgetStyle = DockTileWidgetStyle.HARDWARE_MONITOR
        )
        composeRule.onNodeWithTag("link_deck_hardware_monitor").assertIsDisplayed()
    }

    @Test
    fun `freeformDeckBanner executes direct action toggles optional tapToChange and supports full banner click`() {
        var deck by mutableStateOf(
            FreeformDockDeck(
                id = "ff_1",
                title = "Night Setup",
                feature = FreeformDeckFeature.QUICK_TOGGLE,
                actionKey = LinkQuickToggleOption.DARK_MODE.id,
                tapToChangeEnabled = false
            )
        )
        var actionClicks = 0
        var cycleClicks = 0
        var bannerEditClicks = 0

        composeRule.setContent {
            MaterialTheme {
                FreeformDeckBanner(
                    deck = deck,
                    linkDeviceState = DeviceLinkState(),
                    adbTelemetry = DeviceTelemetry(),
                    localTelemetry = null,
                    streamTelemetry = StreamTelemetry(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    heroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
                    customHeroBannerPath = "",
                    onExecuteAction = { actionClicks++ },
                    onCycleOption = { cycleClicks++ },
                    onEditDeck = { bannerEditClicks++ }
                )
            }
        }

        // Direct action button works without cycle pill when tapToChangeEnabled = false
        assertFalse(
            composeRule.onAllNodesWithTag("freeform_banner_cycle_ff_1").fetchSemanticsNodes().isNotEmpty()
        )
        composeRule.onNodeWithTag("freeform_banner_action_ff_1").assertIsDisplayed().performClick()
        assertEquals(1, actionClicks)

        // Enable tap-to-change pill
        deck = deck.copy(tapToChangeEnabled = true)
        composeRule.onNodeWithTag("freeform_banner_cycle_ff_1").assertIsDisplayed().performClick()
        assertEquals(1, cycleClicks)

        // Full banner surface click triggers edit
        composeRule.onNodeWithTag("freeform_deck_banner_ff_1").performClick()
        assertEquals(1, bannerEditClicks)
    }

    @Test
    fun `classic linkDeckBanner outer surface handles click cleanly alongside inner button`() {
        var expandClicks = 0
        var openClicks = 0

        composeRule.setContent {
            MaterialTheme {
                LinkDeckBanner(
                    linkTransportState = LinkTransportState(isControllingLocalDevice = true),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    activeDeviceName = "This Device",
                    onCycleTransport = {},
                    onOpenLink = { openClicks++ },
                    onExpandDeck = { expandClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("link_deck_open_button").performClick()
        assertEquals(1, openClicks)
        assertEquals(0, expandClicks)

        composeRule.onNodeWithTag("link_deck_banner").performClick()
        assertEquals(1, expandClicks)
    }

    @Test
    fun `dockLayoutProfileConfig keeps bannerProfile and gridProfile completely separate`() {
        val gridFreeform = FreeformDockDeck(
            id = "ff_grid_only",
            title = "Grid Media",
            feature = FreeformDeckFeature.MEDIA_DECK,
            orientation = DockTileOrientation.HORIZONTAL,
            widgetStyle = DockTileWidgetStyle.MEDIA_CONTROLS
        )
        val decodedGrid = DockLayoutProfileConfig.decode(
            DockLayoutProfileConfig.encode(
                DockLayoutProfileConfig(
                    showLinkDeck = true,
                    showControlDeck = false,
                    showStreamDeck = true,
                    showTerminalDeck = false,
                    deckOrder = listOf(DockDeckId.STREAM, DockDeckId.LINK, DockDeckId.CONTROL, DockDeckId.TERMINAL),
                    freeformDecks = listOf(gridFreeform)
                )
            )
        )
        val settings = DockSettings(
            showLinkDeck = true,
            showControlDeck = true,
            showStreamDeck = true,
            showTerminalDeck = true,
            dockDeckOrder = DockDeckId.DEFAULT_ORDER,
            gridProfile = decodedGrid
        )
        val bannerProfile = settings.profileFor(DockDeckLayoutStyle.CLASSIC_BANNERS)
        val gridProfile = settings.profileFor(DockDeckLayoutStyle.COMPACT_GRID)

        assertTrue(bannerProfile.showControlDeck)
        assertTrue(bannerProfile.showTerminalDeck)
        assertTrue(bannerProfile.freeformDecks.isEmpty())
        assertEquals(DockDeckId.LINK, bannerProfile.deckOrder.first())

        assertFalse(gridProfile.showControlDeck)
        assertFalse(gridProfile.showTerminalDeck)
        assertEquals(1, gridProfile.freeformDecks.size)
        assertEquals("ff_grid_only", gridProfile.freeformDecks.first().id)
        assertEquals(DockDeckId.STREAM, gridProfile.deckOrder.first())
    }

    @Test
    fun `dockAmbientHeader settings button does not expand header drawer`() {
        var settingsClicks = 0
        composeRule.setContent {
            MaterialTheme {
                DockAmbientHeader(
                    subtitle = "Ready",
                    isAdbConnected = false,
                    isConnected = false,
                    localTelemetry = PeerDeviceTelemetry(deviceKey = "local", deviceName = "Pixel", batteryPercent = 80),
                    onOpenSettings = { settingsClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("open_settings_button").assertIsDisplayed().performClick()
        assertEquals(1, settingsClicks)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_header_this_device_card").fetchSemanticsNodes().size)
    }

    @Test
    fun `dockScreen hides restore and freeform add chips after Done when decks are removed and exposes Widget Store while editing`() {
        composeRule.setContent {
            MaterialTheme {
                var showStream by remember { mutableStateOf(false) }
                var freeforms by remember { mutableStateOf(emptyList<FreeformDockDeck>()) }
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    showStreamDeck = showStream,
                    onSetShowStreamDeck = { showStream = it },
                    deckLayoutStyle = DockDeckLayoutStyle.COMPACT_GRID,
                    freeformDecks = freeforms,
                    onUpsertFreeformDeck = { deck ->
                        freeforms = freeforms.filterNot { it.id == deck.id } + deck
                    },
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Not editing: even though Stream Deck is removed, NO restore/add chips should show
        assertEquals(0, composeRule.onAllNodesWithTag("restore_stream_deck_chip").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_add_freeform_deck_chip").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_grid_add_widget_tile").fetchSemanticsNodes().size)

        // Long-press a tile -> enters edit mode with + Add Widget tile & Widget Store
        composeRule.onNodeWithTag("link_deck_banner").performTouchInput { longClick() }
        composeRule.onNodeWithTag("dock_grid_add_widget_tile").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("widget_store_builtin_stream").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("widget_store_template_media_remote").performScrollTo().assertIsDisplayed().performClick()

        // Scroll back to top header and click Done -> exits edit mode and still hides add chips
        composeRule.onNodeWithTag("dock_devices_pull_refresh").performTouchInput { swipeDown() }
        composeRule.onNodeWithTag("dock_deck_edit_done_btn").assertIsDisplayed().performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("dock_grid_add_widget_tile").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_deck_edit_toolbar").fetchSemanticsNodes().size)
    }

    @Test
    fun `dockWidgetStoreDialog adds widget preset deck`() {
        var addedDeck: FreeformDockDeck? = null
        composeRule.setContent {
            MaterialTheme {
                DockWidgetStoreDialog(
                    profileLabel = "Touch Grid",
                    layoutStyle = DockDeckLayoutStyle.COMPACT_GRID,
                    hiddenDecks = listOf(DockDeckId.TERMINAL),
                    hiddenFreeformDecks = emptyList(),
                    onAddBuiltInDeck = {},
                    onRestoreFreeformDeck = {},
                    onAddTemplateDeck = { addedDeck = it },
                    onOpenCustomBuilder = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("widget_store_template_quick_toggles").performScrollTo().performClick()
        assertEquals(FreeformDeckFeature.QUICK_TOGGLE, addedDeck?.feature)
        assertEquals(DockTileWidgetStyle.QUICK_TOGGLES, addedDeck?.widgetStyle)
    }

    @Test
    fun `classic banners do not enter edit mode on long press`() {
        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.CONNECTED,
                    connectedEndpoint = "192.168.1.50:5555",
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    deckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("link_deck_banner").performTouchInput { longClick() }
        assertEquals(0, composeRule.onAllNodesWithTag("dock_deck_edit_done_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_banner_add_widget_tile").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("dock_deck_edit_toolbar").fetchSemanticsNodes().size)
    }

    @Test
    fun `appsDeck supports up to 4 pinned apps and opens fullscreen overlay`() {
        val sampleApps = (1..5).map { idx ->
            com.example.core.model.PinnedRemoteApp(
                packageName = "com.example.app$idx",
                label = "App $idx",
                deviceName = "Tablet",
                deviceHost = "192.168.1.50",
                adbPort = 5555
            )
        }
        var launchedApp: com.example.core.model.PinnedRemoteApp? = null

        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    pinnedRemoteApps = sampleApps,
                    onLaunchPinnedApp = { launchedApp = it },
                    deckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Scroll LazyColumn to Apps Deck; only first 4 slots fit on the left, 5th stays in fullscreen menu
        composeRule.onNodeWithTag("dock_lazy_column").performScrollToKey("dock_deck_apps")
        composeRule.onNodeWithTag("apps_deck_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("apps_deck_slot_0").assertIsDisplayed()
        composeRule.onNodeWithTag("apps_deck_slot_3").assertIsDisplayed().performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("apps_deck_slot_4").fetchSemanticsNodes().size)

        // Launch button launches selected 4th app and reads "Launch"
        composeRule.onNodeWithTag("apps_deck_open_button").assertTextEquals("Launch").performClick()
        assertEquals("com.example.app4", launchedApp?.packageName)

        // Clicking deck banner opens fullscreen Apps menu showing all 5 apps
        composeRule.onNodeWithTag("apps_deck_banner").performClick()
        composeRule.onNodeWithTag("expanded_apps_deck_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("pinned_launch_com.example.app1").assertIsDisplayed()
    }

    @Test
    fun `dockScreen devices section uses unified search all and inline expandable pair add ip form`() {
        var searchedAll = false
        val btPeer = DiscoveredLinkPeer(
            id = "rfcomm:AA:BB:CC:DD:EE:FF",
            name = "Galaxy Buds Live",
            transport = LinkTransportType.BT_RFCOMM,
            address = "AA:BB:CC:DD:EE:FF",
            detail = "Nearby BT"
        )

        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    linkTransportState = LinkTransportState(discoveredPeers = listOf(btPeer)),
                    onSearchAllDevices = { searchedAll = true },
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Scroll LazyColumn to Devices section
        composeRule.onNodeWithTag("dock_lazy_column").performScrollToKey("dock_devices_section")

        // Search button lives in Devices section, reads "Search", and triggers multi-transport scan
        composeRule.onNodeWithTag("devices_search_all_btn")
            .assertIsDisplayed()
            .assertTextEquals("Search")
            .performClick()
        assertTrue(searchedAll)

        // Discovered Bluetooth peer appears under Devices scanning section
        composeRule.onNodeWithTag("dock_lazy_column").performScrollToNode(hasTestTag("dock_discovered_peer_${btPeer.id}"))
        composeRule.onNodeWithTag("dock_discovered_peer_${btPeer.id}").assertIsDisplayed()

        // Scroll back to Devices header controls and expand inline Pair / Add IP panel
        composeRule.onNodeWithTag("dock_lazy_column").performScrollToKey("dock_devices_section")
        assertEquals(0, composeRule.onAllNodesWithTag("devices_inline_pair_add_panel").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("devices_toggle_pair_add_btn").performClick()
        composeRule.onNodeWithTag("devices_inline_pair_add_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("device_host_input").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("devices_inline_mode_pair").performScrollTo().performClick()
        composeRule.onNodeWithTag("pair_code_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `appsDeck auto-hides when empty and linkDeck auto-hides only in classic banners without non-watch device`() {
        val watchPeer = DiscoveredLinkPeer(
            id = "wear:watch-node-1",
            name = "Galaxy Watch 7",
            transport = LinkTransportType.WEAR_DATA_LAYER,
            address = "watch-node-1",
            detail = "Wear"
        )
        val phonePeer = DiscoveredLinkPeer(
            id = "wifi:192.168.1.77:8765",
            name = "Galaxy Tab S9",
            transport = LinkTransportType.WIFI_MDNS,
            address = "192.168.1.77:8765",
            detail = "LAN"
        )
        var style by mutableStateOf(DockDeckLayoutStyle.CLASSIC_BANNERS)
        var connectedPeer by mutableStateOf<DiscoveredLinkPeer?>(null)
        var adbState by mutableStateOf(AdbConnectionState.DISCONNECTED)
        var endpoint by mutableStateOf<String?>(null)

        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = adbState,
                    connectedEndpoint = endpoint,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    pinnedRemoteApps = emptyList(),
                    linkTransportState = LinkTransportState(connectedPeer = connectedPeer),
                    deckLayoutStyle = style,
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Classic Banners + disconnected + no pinned apps -> both Link & Apps decks auto-hidden
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("link_deck_banner").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("apps_deck_banner").fetchSemanticsNodes().size)

        // Watch device connected -> Link deck stays hidden in Classic Banners
        composeRule.runOnIdle { connectedPeer = watchPeer }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("link_deck_banner").fetchSemanticsNodes().size)

        // Localhost ADB ("this device") -> Link deck stays hidden in Classic Banners
        composeRule.runOnIdle {
            connectedPeer = null
            adbState = AdbConnectionState.CONNECTED
            endpoint = "127.0.0.1:5555"
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("link_deck_banner").fetchSemanticsNodes().size)

        // Non-watch peer connected -> Link deck appears in Classic Banners
        composeRule.runOnIdle {
            adbState = AdbConnectionState.DISCONNECTED
            endpoint = null
            connectedPeer = phonePeer
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_deck_banner").assertIsDisplayed()

        // Touch Grid + disconnected + no pinned apps -> Link deck stays visible, Apps deck still auto-hidden
        composeRule.runOnIdle {
            connectedPeer = null
            style = DockDeckLayoutStyle.COMPACT_GRID
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_deck_banner").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("apps_deck_banner").fetchSemanticsNodes().size)
    }

    @Test
    fun `dockScreen scrollToTopNonce scrolls back to top and consumes signal`() {
        var scrollNonce by mutableStateOf(0)
        var consumed = 0
        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    scrollToTopNonce = scrollNonce,
                    onConsumeScrollToTop = {
                        consumed += 1
                        scrollNonce = 0
                    },
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Scroll down to Devices section
        composeRule.onNodeWithTag("dock_lazy_column").performScrollToKey("dock_devices_section")
        composeRule.onNodeWithTag("devices_search_all_btn").assertIsDisplayed()

        // Re-tap Dock tab -> scrollToTopNonce increments -> scrolls to top & consumes
        composeRule.runOnIdle { scrollNonce = 1 }
        composeRule.waitForIdle()
        assertEquals(1, consumed)
        assertEquals(0, scrollNonce)
        composeRule.onNodeWithTag("dock_header_expand_toggle").assertIsDisplayed()
    }

    @Test
    fun `linkScreen hides Disconnect and Clipboard on This Device, removes Terminal chip, keeps Open URL in Quick, and updates Orientation chips`() {
        var lastOrientation: com.example.core.link.ForcedOrientation? = null
        var lastAutoRotation: Boolean? = null
        composeRule.setContent {
            MaterialTheme {
                LinkScreen(
                    state = DeviceLinkState(
                        quickToggles = com.example.core.link.QuickTogglesState(
                            wifiEnabled = true,
                            bluetoothEnabled = true
                        ),
                        display = com.example.core.link.DisplayControlState(
                            autoRotation = false,
                            forcedOrientation = com.example.core.link.ForcedOrientation.PORTRAIT
                        )
                    ),
                    transportState = LinkTransportState(
                        isControllingLocalDevice = true,
                        connectedPeer = null
                    ),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    activeDeviceName = "This Device",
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
                    onSetAutoRotation = { lastAutoRotation = it },
                    onSetForcedOrientation = { lastOrientation = it },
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

        // Open header dropdown on This Device -> no Disconnect, no Terminal
        composeRule.onNodeWithTag("link_connection_drawer_toggle").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("link_disconnect_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("link_header_terminal_btn").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("link_connection_drawer_toggle").performClick()

        // Quick Toggles card is collapsible, Clipboard is hidden on This Device, Open URL lives in Quick
        composeRule.onNodeWithTag("link_quick_card_toggles_toggle").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("link_card_clipboard").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasText("2/5 ON")).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("link_card_open_url_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("link_quick_url_input").assertIsDisplayed()

        // Display -> Orientation chips: Auto, -90°, +90°, Flip, Reset
        composeRule.onNodeWithTag("link_category_display").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_orient_plus_90").performScrollTo().performClick()
        assertEquals(com.example.core.link.ForcedOrientation.LANDSCAPE, lastOrientation)
        composeRule.onNodeWithTag("link_orient_minus_90").performScrollTo().performClick()
        assertEquals(com.example.core.link.ForcedOrientation.REVERSE_LANDSCAPE, lastOrientation)
        composeRule.onNodeWithTag("link_orient_flip").performScrollTo().performClick()
        assertEquals(com.example.core.link.ForcedOrientation.REVERSE_PORTRAIT, lastOrientation)
        composeRule.onNodeWithTag("link_orient_reset").performScrollTo().performClick()
        assertEquals(com.example.core.link.ForcedOrientation.PORTRAIT, lastOrientation)
        composeRule.onNodeWithTag("link_auto_rotation_switch").performScrollTo().performClick()
        assertEquals(true, lastAutoRotation)

        // System -> Clipboard and Open URL no longer duplicated here
        composeRule.onNodeWithTag("link_category_power_system").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("link_card_open_url").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("link_card_clipboard").fetchSemanticsNodes().size)
    }

    @Test
    fun `linkScreen wires Sync All, Recycle Devices, Quick permission prompt, sleep timer, pinned media apps, and per-app volumes`() {
        var syncedAll = false
        var recycledDevice = false
        var sleepMinutes = 0
        var toggledPinPkg = ""
        var mutedPkg = ""

        composeRule.setContent {
            MaterialTheme {
                LinkScreen(
                    state = DeviceLinkState(
                        soundMedia = com.example.core.link.SoundMediaState(
                            availableMediaApps = listOf("com.spotify.music" to "Spotify"),
                            appVolumes = listOf(
                                com.example.core.link.AppAudioState(
                                    packageName = "com.spotify.music",
                                    label = "Spotify",
                                    volumePercent = 100,
                                    isMuted = false,
                                    isPlaying = true
                                )
                            ),
                            perAppVolumeSupported = true
                        )
                    ),
                    transportState = LinkTransportState(isControllingLocalDevice = true),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    activeDeviceName = "This Device",
                    savedDevices = emptyList(),
                    canModifyLocalSettings = { false },
                    onConnectPeer = {},
                    onConnectDevice = {},
                    onDisconnectLink = {},
                    onRefreshCategory = { _, _ -> },
                    onSyncAll = { syncedAll = true },
                    onCycleDevice = { recycledDevice = true },
                    onSetVolume = { _, _ -> },
                    onSetRingerMode = {},
                    onSetDndMode = {},
                    onMediaAction = {},
                    onSeekMedia = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onSelectMediaApp = {},
                    pinnedMediaApps = listOf("com.spotify.music" to "Spotify"),
                    onTogglePinMediaApp = { pkg, _ -> toggledPinPkg = pkg },
                    onStartSleepTimer = { sleepMinutes = it },
                    onCancelSleepTimer = {},
                    isPrivilegedShellActive = true,
                    onSetAppVolume = { _, _ -> },
                    onToggleAppMute = { pkg, _ -> mutedPkg = pkg },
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

        // Top bar Sync All & Recycle Devices
        composeRule.onNodeWithTag("link_header_quick_action_btn").performClick()
        assertTrue(syncedAll)
        composeRule.onNodeWithTag("link_recycle_devices_btn").performClick()
        assertTrue(recycledDevice)

        // Allow system changes card is shown at the top of Quick
        composeRule.onNodeWithTag("link_quick_write_settings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("link_quick_write_settings_chip").assertIsDisplayed()

        // Sound tab: Sleep Timer, Pinned Media Apps, Per-App Volume
        composeRule.onNodeWithTag("link_category_sound_media").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_media_pin_mode_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("link_media_app_com.spotify.music").performScrollTo().performClick()
        assertEquals("com.spotify.music", toggledPinPkg)

        composeRule.onNodeWithTag("link_sleep_timer_15m").performScrollTo().performClick()
        assertEquals(15, sleepMinutes)

        composeRule.onNodeWithTag("link_app_mute_com.spotify.music").performScrollTo().performClick()
        assertEquals("com.spotify.music", mutedPkg)
    }

    @Test
    fun `castControl widget and live strip encode decode and dispatch actions cleanly`() {
        val castDeck = FreeformDockDeck(
            id = "ff_cast",
            title = "Cast Deck",
            feature = FreeformDeckFeature.CAST_CONTROL,
            actionKey = "open_stage",
            orientation = DockTileOrientation.HORIZONTAL,
            widgetStyle = DockTileWidgetStyle.CAST_CONTROLS,
            accentKey = "secondary",
            isVisible = true
        )
        val roundTripped = FreeformDockDeck.decodeList(FreeformDockDeck.encodeList(listOf(castDeck))).first()
        assertEquals(FreeformDeckFeature.CAST_CONTROL, roundTripped.feature)
        assertEquals(DockTileWidgetStyle.CAST_CONTROLS, roundTripped.widgetStyle)

        val recorded = mutableListOf<String>()
        var receiverState by mutableStateOf(
            com.example.core.cast.CastReceiverState(
                running = true,
                activeMedia = com.example.core.cast.IncomingCastMedia(
                    protocol = com.example.core.cast.CastProtocol.AIRPLAY,
                    type = com.example.core.cast.CastMediaType.VIDEO,
                    title = "Sample Stream",
                    isPlaying = true
                )
            )
        )

        composeRule.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.components.DockCastControlWidget(
                        castReceiverState = receiverState,
                        orientation = DockTileOrientation.HORIZONTAL,
                        accent = MaterialTheme.colorScheme.secondary,
                        onCastAction = { recorded += it },
                        testTagPrefix = "test_tile"
                    )
                    com.example.ui.components.DockCastLiveStrip(
                        castReceiverState = receiverState,
                        onCastAction = { recorded += "strip_$it" }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_tile_cast_controls").assertIsDisplayed()
        composeRule.onNodeWithTag("test_tile_cast_play_pause_btn").performClick()
        composeRule.onNodeWithTag("test_tile_cast_stage_btn").performClick()
        composeRule.onNodeWithTag("test_tile_cast_web_caster_btn").performClick()
        composeRule.onNodeWithTag("dock_cast_live_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_cast_strip_stop_btn").performClick()
        assertEquals(listOf("play_pause", "open_stage", "web_caster", "strip_stop_cast"), recorded)

        // When media stops but receiver remains on, toggle/start controls remain available
        receiverState = com.example.core.cast.CastReceiverState(running = false, activeMedia = null)
        composeRule.onNodeWithTag("test_tile_cast_toggle_btn").performClick()
        assertEquals("toggle_receiver", recorded.last())
    }

    @Test
    fun `dockScreen renders live cast strip when running and updates active preset dynamically`() {
        var castRunning by mutableStateOf(true)
        var appliedCount = 0

        composeRule.setContent {
            MaterialTheme {
                DockScreen(
                    uiState = DockUiState(),
                    savedDevices = emptyList(),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    adbLastError = null,
                    streamTelemetry = StreamTelemetry(),
                    isMdnsScanning = false,
                    discoveredServices = emptyList(),
                    dirtyDisplaySession = false,
                    castReceiverState = com.example.core.cast.CastReceiverState(
                        running = castRunning,
                        lanIp = "192.168.1.25"
                    ),
                    onApplyUseCasePreset = { appliedCount++ },
                    onSelectMode = {},
                    onOpenStream = {},
                    onToggleMdnsScan = {},
                    onPairDevice = { _, _, _ -> },
                    onClearPairingFeedback = {},
                    onAddDevice = { _, _, _, _ -> },
                    onImportDiscovered = { _, _ -> },
                    onConnectDevice = {},
                    onDisconnectAdb = {},
                    onDeleteDevice = {},
                    onResetTargetDisplay = {},
                    onOpenSettings = {}
                )
            }
        }

        // Live Cast Strip appears automatically on DockScreen when Cast Receiver is running
        composeRule.onNodeWithTag("dock_lazy_column")
            .performScrollToNode(hasTestTag("dock_cast_live_strip"))
        composeRule.onNodeWithTag("dock_cast_live_strip").assertIsDisplayed()

        // Scroll UseCases row horizontally to Cast Receiver TV preset and tap it
        composeRule.onNodeWithTag("dock_lazy_column")
            .performScrollToNode(hasTestTag("use_cases_row"))
        composeRule.onNodeWithTag("use_cases_row")
            .performScrollToNode(hasTestTag("use_case_preset_cast_receiver_tv"))
        composeRule.onNodeWithTag("use_case_preset_cast_receiver_tv").performClick()
        assertEquals(1, appliedCount)

        // Stopping receiver removes the live cast strip cleanly
        castRunning = false
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("dock_cast_live_strip").fetchSemanticsNodes().size)
    }

    @Test
    fun `linkAndroidSupportMatrix shows green ready count matching granted capabilities`() {
        val grantedReport = com.example.core.link.LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = false,
            canWriteSettings = true,
            hasDndPolicyAccess = true,
            hasBluetoothConnect = true
        )

        composeRule.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.components.link.LinkAndroidSupportMatrixCard(report = grantedReport)
                }
            }
        }

        composeRule.onNodeWithTag("link_quick_card_os_matrix").assertIsDisplayed()
        composeRule.onNodeWithText("${grantedReport.grantedReadyCount}/${grantedReport.features.size} Ready").assertIsDisplayed()
        composeRule.onNodeWithTag("link_quick_card_os_matrix_toggle").performClick()
        composeRule.onNodeWithTag("link_os_matrix_row_brightness_display").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `linkScreen remote target supports Live Sync toggle, Quick Clipboard, Screenshot preview actions, TV presets, and safe self service row`() {
        var liveSync = true
        var savedShot = false
        var sharedShot = false
        var dismissedShot = false
        var previewState by mutableStateOf<com.example.core.link.LinkScreenshotPreview?>(
            com.example.core.link.LinkScreenshotPreview(
                fileName = "remote_cap.png",
                bytes = byteArrayOf(1, 2, 3, 4)
            )
        )
        val selfPkg = ApplicationProvider.getApplicationContext<android.content.Context>().packageName

        composeRule.setContent {
            MaterialTheme {
                LinkScreen(
                    state = DeviceLinkState(
                        targetSdkInt = 34,
                        display = com.example.core.link.DisplayControlState(
                            physicalResolution = "1920x1080"
                        ),
                        powerSystem = com.example.core.link.PowerSystemState(
                            runningServices = listOf(
                                com.example.core.link.RunningServiceInfo(
                                    packageName = selfPkg,
                                    serviceClass = "LinkHostService",
                                    processName = selfPkg,
                                    pid = 1234,
                                    isForeground = true
                                )
                            )
                        )
                    ),
                    transportState = LinkTransportState(
                        activeTransport = com.example.core.link.transports.LinkTransportType.WEAR_DATA_LAYER,
                        connectedPeer = com.example.core.link.transports.DiscoveredLinkPeer(
                            id = "wear:pixelwatch",
                            name = "Pixel Watch",
                            transport = com.example.core.link.transports.LinkTransportType.WEAR_DATA_LAYER,
                            address = "AA:BB:CC:DD:EE:FF",
                            detail = "Wear"
                        ),
                        status = com.example.core.link.transports.TransportLinkStatus.CONNECTED
                    ),
                    adbState = AdbConnectionState.DISCONNECTED,
                    connectedEndpoint = null,
                    activeDeviceName = "Pixel Watch",
                    savedDevices = emptyList(),
                    liveAutoSyncEnabled = liveSync,
                    onSetLiveAutoSyncEnabled = { liveSync = it },
                    latestScreenshot = previewState,
                    onDismissScreenshot = {
                        dismissedShot = true
                        previewState = null
                    },
                    onSaveScreenshot = { savedShot = true },
                    onShareScreenshot = { sharedShot = true },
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

        // Screenshot Preview dialog shows Save, Share, Close
        composeRule.onNodeWithTag("link_screenshot_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("screenshot_preview_save_btn").performClick()
        composeRule.onNodeWithTag("screenshot_preview_share_btn").performClick()
        assertTrue(savedShot)
        assertTrue(sharedShot)
        composeRule.onNodeWithTag("screenshot_preview_close_btn").performClick()
        assertTrue(dismissedShot)
        composeRule.waitForIdle()

        // Header drawer + Settings -> Live Sync toggle works
        composeRule.onNodeWithTag("link_connection_drawer_toggle").performClick()
        composeRule.onNodeWithTag("link_open_settings_btn").performClick()
        composeRule.onNodeWithTag("settings_link_live_sync_switch").performClick()
        assertFalse(liveSync)
        composeRule.onNodeWithTag("link_connection_drawer_toggle").performClick()

        // Remote peer shows Clipboard card in Quick
        composeRule.onNodeWithTag("link_card_clipboard").performScrollTo().assertIsDisplayed()

        // Sound tab -> Wear peer hides sndcpy section
        composeRule.onNodeWithTag("link_category_sound_media").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("wifi_audio_sndcpy_section").fetchSemanticsNodes().size)

        // Display tab -> Watch peer hides phone presets
        composeRule.onNodeWithTag("link_category_display").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_card_geometry_refresh_toggle").performScrollTo().performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("link_res_1080x2400").fetchSemanticsNodes().size)

        // System tab -> Running Services shows "This App" badge instead of Force Stop on self package
        composeRule.onNodeWithTag("link_category_power_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_card_running_services_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("link_service_self_badge").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `linkDisplaySection shows TV landscape presets and WifiAudioCard auto-fills mDNS IP cleanly`() {
        var appliedRes: String? = null
        composeRule.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.components.link.LinkDisplaySection(
                        state = com.example.core.link.DisplayControlState(
                            physicalResolution = "1920x1080"
                        ),
                        isTvTarget = true,
                        onSetBrightness = {},
                        onSetAutoBrightness = {},
                        onSetScreenTimeout = {},
                        onSetAutoRotation = {},
                        onSetForcedOrientation = {},
                        onSetDarkMode = {},
                        onSetNightLight = {},
                        onSetResolution = { appliedRes = it },
                        onSetDensity = {},
                        onSetRefreshRate = {},
                        onSetScreenAwake = {},
                        onSetKeepScreenAwake = {},
                        onSetExtraDim = { _, _ -> },
                        onSetAlwaysOnDisplay = {}
                    )
                    com.example.ui.components.link.WifiAudioCard(
                        state = com.example.core.link.WifiAudioState(),
                        suggestedPeerIp = "192.168.1.77",
                        showSndcpySection = true,
                        onStartReceiver = {},
                        onStartSender = {},
                        onStop = {},
                        onSetMuted = {},
                        onSetGainPct = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("link_card_geometry_refresh_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("link_res_3840x2160").performScrollTo().performClick()
        assertEquals("3840x2160", appliedRes)
        composeRule.onNodeWithTag("wifi_audio_role_send").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_audio_target_ip_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("192.168.1.77").assertExists()
    }
}
