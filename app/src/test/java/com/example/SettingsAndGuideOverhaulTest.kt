package com.example

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.power.PowerSubsystemOverrides
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockSettings
import com.example.data.ProfileBackupCodec
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.DockUiState
import com.example.ui.components.STARTUP_GUIDE_STEPS
import com.example.ui.components.StartupGuideDeckBanner
import com.example.ui.components.hasDesktopSelection
import com.example.ui.screens.ControlTrackpadPane
import com.example.ui.screens.ControlTransport
import com.example.ui.screens.SettingsScreen
import com.example.core.model.RemoteMode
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
class SettingsAndGuideOverhaulTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun heroBannerPathForDeck_mapsFivePhotosAndCyclesShorterLists() {
        val five = DockSettings(
            customHeroBannerPaths = listOf("/a.jpg", "/b.jpg", "/c.jpg", "/d.jpg", "/e.jpg")
        )
        assertEquals("/a.jpg", five.heroBannerPathForDeck(0))
        assertEquals("/b.jpg", five.heroBannerPathForDeck(1))
        assertEquals("/c.jpg", five.heroBannerPathForDeck(2))
        assertEquals("/d.jpg", five.heroBannerPathForDeck(3))
        assertEquals("/e.jpg", five.heroBannerPathForDeck(4))

        val two = DockSettings(customHeroBannerPaths = listOf("/one.jpg", "/two.jpg"))
        assertEquals("/one.jpg", two.heroBannerPathForDeck(0))
        assertEquals("/two.jpg", two.heroBannerPathForDeck(1))
        assertEquals("/one.jpg", two.heroBannerPathForDeck(2))
    }

    @Test
    fun powerSubsystemOverrides_roundTripAndOverridePowerBudgetState() {
        val raw = PowerSubsystemOverrides(
            adbTelemetrySec = 15,
            networkRefreshSec = 120,
            homePerfPollSec = 6,
            discoveryTimeoutSec = 30,
            wearHubPollSec = 25,
            moonlightAbrSec = 2
        )
        val encoded = PowerSubsystemOverrides.encode(raw)
        val decoded = PowerSubsystemOverrides.decode(encoded)
        assertEquals(raw, decoded)
        assertTrue(decoded.hasCustomOverrides)

        val state = PowerBudgetState(
            userMode = BatteryPowerMode.BALANCED,
            subsystemOverrides = decoded
        )
        assertEquals(15_000L, state.adbTelemetryIntervalMs)
        assertEquals(120_000L, state.networkRefreshIntervalMs)
        assertEquals(6_000L, state.homePerfPollIntervalMs)
        assertEquals(30_000L, state.discoveryTimeoutMs)
        assertEquals(25_000L, state.wearHubPollIntervalMs)
        assertEquals(2_000L, state.moonlightAbrIntervalMs)

        val backupJson = ProfileBackupCodec.encode(DockSettings(powerSubsystemOverrides = decoded))
        val backup = ProfileBackupCodec.decode(backupJson).getOrThrow()
        assertEquals(decoded, backup.powerSubsystemOverrides)
    }

    @Test
    fun settingsScreen_hidesHeroBannerInTouchGridAndRemovesRedundantCards() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreen(
                    uiState = DockUiState(),
                    settings = DockSettings(
                        dockDeckLayoutStyle = DockDeckLayoutStyle.COMPACT_GRID,
                        backgroundTelemetryIntervalMinutes = 5
                    ),
                    logCount = 0,
                    onSetThemeMode = {},
                    onSetAccentPreset = {},
                    onSetUseDynamicColor = {},
                    onSetKeepScreenOn = {},
                    onSetAutoReconnectAdb = {},
                    onSetAutoReconnectHid = {},
                    onSetLowLatencyDecoder = {},
                    onSetDefaultResolutionTier = {},
                    onSetResolutionLabelStyle = {},
                    onSetDefaultMaxFps = {},
                    onClearLogs = {},
                    onResetAllSettings = {},
                    onNavigateBack = {}
                )
            }
        }

        // Switch to Dock Decks tab: Hero Banner selector must be hidden when Touch Grid is active
        composeRule.onNodeWithTag("settings_tab_decks").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("hero_banner_style_custom_image").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_toggle_artworks_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_pick_hero_banner_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_stream_deck_scope_all").fetchSemanticsNodes().size)

        // Stream Defaults tab: scrcpy port & control input card must be absent
        composeRule.onNodeWithTag("settings_tab_defaults").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_scrcpy_port_input").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_vol_click_up_left").fetchSemanticsNodes().size)

        // Privacy tab: Background Sync label omits "(5m)" and Remote Access explanations are shown
        composeRule.onNodeWithTag("settings_tab_privacy").performClick()
        composeRule.onNodeWithText("Background Sync").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_allow_remote_adb_shell").assertIsDisplayed()

        // System tab: Web Hub card must be absent
        composeRule.onNodeWithTag("settings_tab_system").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_webhub_port_input").fetchSemanticsNodes().size)
    }

    @Test
    fun settingsScreen_classicBannersShowsFivePhotosAndCollapsedArtworks() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreen(
                    uiState = DockUiState(),
                    settings = DockSettings(
                        dockDeckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
                        deckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT
                    ),
                    logCount = 0,
                    onSetThemeMode = {},
                    onSetAccentPreset = {},
                    onSetUseDynamicColor = {},
                    onSetKeepScreenOn = {},
                    onSetAutoReconnectAdb = {},
                    onSetAutoReconnectHid = {},
                    onSetLowLatencyDecoder = {},
                    onSetDefaultResolutionTier = {},
                    onSetResolutionLabelStyle = {},
                    onSetDefaultMaxFps = {},
                    onClearLogs = {},
                    onResetAllSettings = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_tab_decks").performClick()
        composeRule.onNodeWithTag("hero_banner_style_custom_image").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_toggle_artworks_btn").assertIsDisplayed()
        // Artworks start collapsed
        assertEquals(0, composeRule.onAllNodesWithTag("hero_banner_style_studio_default").fetchSemanticsNodes().size)
        // Expanding reveals studio artwork rows
        composeRule.onNodeWithTag("settings_toggle_artworks_btn").performClick()
        composeRule.onNodeWithTag("hero_banner_style_studio_default").assertIsDisplayed()
    }

    @Test
    fun startupGuide_hasSixStepsAndAppliesMobileOnlyAutomation() {
        assertEquals(6, STARTUP_GUIDE_STEPS.size)
        assertTrue(STARTUP_GUIDE_STEPS.last().isInteractiveSetup)
        assertEquals("setup", STARTUP_GUIDE_STEPS.last().id)
        assertFalse(hasDesktopSelection(setOf("phone", "wear_watch"), setOf("scrcpy_mirror", "wear_sync")))
        assertTrue(hasDesktopSelection(setOf("windows_pc"), emptySet()))
        assertTrue(hasDesktopSelection(setOf("phone"), setOf("moonlight")))

        var appliedDevices: Set<String>? = null
        var appliedServices: Set<String>? = null
        var dismissed = false

        composeRule.setContent {
            MaterialTheme {
                StartupGuideDeckBanner(
                    onDismiss = { dismissed = true },
                    onApplySetup = { devices, services, onResult ->
                        appliedDevices = devices
                        appliedServices = services
                        onResult("Applied")
                    }
                )
            }
        }

        composeRule.onNodeWithText("STEP 1/6").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_guide_scroll_body").assertIsDisplayed()

        // Advance through Steps 1 -> 6 (Setup is now the final step)
        repeat(5) {
            composeRule.onNodeWithTag("startup_guide_next_btn").performClick()
        }
        composeRule.onNodeWithText("STEP 6/6").assertIsDisplayed()

        composeRule.onNodeWithTag("startup_guide_device_phone").performClick()
        composeRule.onNodeWithTag("startup_guide_service_wear_sync").performClick()
        composeRule.onNodeWithTag("startup_guide_done_btn").performClick()

        assertEquals(setOf("phone"), appliedDevices)
        assertEquals(setOf("wear_sync"), appliedServices)
        assertTrue(dismissed)
    }

    @Test
    fun controlTrackpadTuneDrawer_exposesVolumeClicksAndAccelCurve() {
        var selectedCurve: TrackpadAccelCurve? = null
        var selectedVolMode: VolumeKeyClickMode? = null

        composeRule.setContent {
            MaterialTheme {
                ControlTrackpadPane(
                    airMouseMode = false,
                    onToggleAirMouseMode = {},
                    airMouseSensitivity = 1.6f,
                    onAirMouseSensitivityChange = {},
                    trackpadSensitivity = 1.4f,
                    onTrackpadSensitivityChange = {},
                    speedPanelExpanded = true,
                    onToggleSpeedPanel = {},
                    showPhysicalButtons = true,
                    onTogglePhysicalButtons = {},
                    settings = DockSettings(),
                    onSetNaturalScroll = {},
                    onSetVolumeKeyClickMode = { selectedVolMode = it },
                    onSetTrackpadAccelCurve = { selectedCurve = it },
                    onRecenterAirMouse = {},
                    dragLocked = false,
                    onUnlockDrag = {},
                    longPressHeld = false,
                    onLongPressHeldChange = {},
                    touchpadLeftHeld = false,
                    onTouchpadLeftHeldChange = {},
                    airMouseLeftHeld = false,
                    onAirMouseLeftHeldChange = {},
                    volumeLeftPressed = false,
                    volumeRightPressed = false,
                    showRecenteredBadge = false,
                    useRelativeMouse = true,
                    transport = ControlTransport.BLUETOOTH_HID,
                    activeRdMode = RemoteMode.MOONLIGHT,
                    onHidMove = { _, _, _ -> },
                    onScrcpyMove = { _, _, _ -> },
                    onDispatchRdInput = { _, _ -> },
                    effectiveMouseMove = { _, _, _ -> },
                    effectiveMouseClick = {},
                    effectiveSetMouseButton = { _, _ -> },
                    effectiveZoomWheel = {},
                    onAdbTap = { _, _ -> },
                    onAdbSwipe = { _, _, _, _ -> },
                    onAdbKey = {}
                )
            }
        }

        composeRule.onNodeWithText("Trackpad Acceleration Curve").assertIsDisplayed()
        composeRule.onNodeWithText("Volume Button Mouse Clicks").assertIsDisplayed()
        composeRule.onNodeWithText("Fast Curve").performClick()
        composeRule.onNodeWithText("Off — adjust volume").performClick()
        assertEquals(TrackpadAccelCurve.FAST, selectedCurve)
        assertEquals(VolumeKeyClickMode.OFF, selectedVolMode)
    }
}
