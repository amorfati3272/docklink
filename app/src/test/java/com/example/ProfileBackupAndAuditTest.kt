package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.adb.AdbKeyManager
import com.example.core.adb.AdbTcpClient
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidControllerProfile
import com.example.core.integrations.SelfHostedAltIpsConfig
import com.example.core.link.transports.LinkTransportRouter
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.NetworkInspector
import com.example.core.network.RemoteHostDiscovery
import com.example.core.steam.SteamGameShortcut
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockLayoutProfileConfig
import com.example.data.DockSettings
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck
import com.example.data.ProfileBackupCodec
import com.example.data.SyncedWatchShortcut
import com.example.data.local.DockDatabase
import com.example.data.local.SessionLogEntity
import com.example.data.local.TargetDeviceEntity
import com.example.ui.ShareInputSessionState
import com.example.ui.ShareInputTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ProfileBackupAndAuditTest {

    @Test
    fun profileBackupCodec_roundTripsProfilesDecksAndRedactsSecrets() {
        val original = DockSettings(
            savedDeviceProfiles = listOf(
                SavedDeviceProfile(
                    profileId = "prof-1",
                    displayName = "Living Room PC",
                    role = DeviceRole.PC_WINDOWS,
                    adbHost = "192.168.1.120",
                    adbPort = 5555
                )
            ),
            customDockModes = listOf(
                CustomDockMode(
                    id = "custom_16_10",
                    name = "Tablet 16:10",
                    width = 2560,
                    height = 1600,
                    dpi = 320,
                    maxFps = 90,
                    bitrateMbps = 18f
                )
            ),
            syncedWatchShortcuts = listOf(
                SyncedWatchShortcut(slug = "vlc", title = "VLC Media", category = "APP")
            ),
            freeformDockDecks = listOf(
                FreeformDockDeck(
                    id = "ff_steam",
                    title = "Steam Launcher",
                    feature = FreeformDeckFeature.STREAM_SHORTCUT,
                    actionKey = "steam_remote",
                    orientation = DockTileOrientation.HORIZONTAL,
                    widgetStyle = DockTileWidgetStyle.ACTIONS_PAD
                )
            ),
            gridProfile = DockLayoutProfileConfig(
                showLinkDeck = true,
                showControlDeck = false,
                showStreamDeck = true,
                showTerminalDeck = false,
                deckOrder = listOf(DockDeckId.STREAM, DockDeckId.LINK)
            ),
            dockDeckLayoutStyle = DockDeckLayoutStyle.COMPACT_GRID,
            themeMode = AppThemeMode.AMOLED,
            accentPreset = AppAccentPreset.EMERALD,
            sunshineHost = "100.64.0.15",
            selfHostedAltIps = SelfHostedAltIpsConfig(
                lanIp = "192.168.1.15",
                tailnetIp = "100.64.0.15",
                wireguardIp = "10.8.0.2"
            ),
            gamepadHidProfile = HidControllerProfile.RACING_WHEEL
        )

        val json = ProfileBackupCodec.encode(original, exportedAtMs = 1_700_000_000_000L)
        assertTrue(json.contains("\"secretsRedacted\": true"))
        assertFalse(json.contains("wireguardPrivateKey"))
        assertFalse(json.contains("tailnetAuthKey"))
        assertFalse(json.contains("sshPassword"))
        assertFalse(json.contains("vncPassword"))

        val decoded = ProfileBackupCodec.decode(json).getOrThrow()
        assertEquals(ProfileBackupCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(1, decoded.savedDeviceProfiles.size)
        assertEquals("Living Room PC", decoded.savedDeviceProfiles.first().displayName)
        assertEquals(1, decoded.customDockModes.size)
        assertEquals("Tablet 16:10", decoded.customDockModes.first().name)
        assertEquals(1, decoded.syncedWatchShortcuts.size)
        assertEquals("vlc", decoded.syncedWatchShortcuts.first().slug)
        assertEquals("steam_remote", decoded.freeformDockDecks.first().actionKey)
        assertEquals(DockDeckLayoutStyle.COMPACT_GRID, decoded.dockDeckLayoutStyle)
        assertEquals(AppThemeMode.AMOLED, decoded.themeMode)
        assertEquals(AppAccentPreset.EMERALD, decoded.accentPreset)
        assertEquals("10.8.0.2", decoded.selfHostedAltIps.wireguardIp)
        assertEquals(HidControllerProfile.RACING_WHEEL, decoded.gamepadHidProfile)
    }

    @Test
    fun freeformStreamShortcut_includesVncRdpAndSteamRemoteOptions() {
        val keys = FreeformDockDeck.optionsForFeature(FreeformDeckFeature.STREAM_SHORTCUT).map { it.key }
        assertTrue("vnc" in keys)
        assertTrue("rdp" in keys)
        assertTrue("steam_remote" in keys)
        assertTrue("moonlight" in keys)
        assertTrue("virtual_display" in keys)

        val shortcuts = listOf(
            SteamGameShortcut(appId = "620", title = "Portal 2"),
            SteamGameShortcut(appId = "C:\\Games\\App.exe", title = "")
        )
        val decoded = SteamGameShortcut.decodeList(SteamGameShortcut.encodeList(shortcuts))
        assertEquals(2, decoded.size)
        assertEquals("Portal 2", decoded[0].displayLabel())
        assertEquals("App.exe", decoded[1].displayLabel())
    }

    @Test
    fun shareInputSessionState_defaultsAndTargetsAreWellDefined() {
        val st = ShareInputSessionState()
        assertEquals(ShareInputTarget.ADB_UHID, st.target)
        assertFalse(st.isRoutingActive)
        assertEquals(3, ShareInputTarget.entries.size)
    }

    @Test
    fun featureModuleManager_enablesVncByDefaultAndReportsFreeRdpJniSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = FeatureModuleManager(context)
        val state = manager.state.value
        assertTrue(state.vnc.isReady)
        assertTrue(state.moonlight.isReady)
        // FreeRDP native .so is intentionally optional external ABI build; must report false without crashing
        assertFalse(state.freerdp.hasNativeCore)
        assertFalse(com.freerdp.freerdpcore.services.LibFreeRDP.isNativeAvailable())
        assertTrue(com.freerdp.freerdpcore.services.LibFreeRDP.getNativeLoadError()?.contains("FreeRDP") == true)

        manager.setModuleEnabled(DynamicModuleIds.FEATURE_VNC, false)
        assertFalse(manager.state.value.vnc.isReady)
        manager.setModuleEnabled(DynamicModuleIds.FEATURE_VNC, true)
        assertTrue(manager.state.value.vnc.isReady)
    }

    @Test
    fun localNetworkPermissionChecks_allowLanBeforeAndroid17Api37() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val discovery = RemoteHostDiscovery(context)
        assertTrue(discovery.hasLocalNetworkPermission())

        val keyManager = AdbKeyManager(context)
        val adbClient = AdbTcpClient(keyManager)
        val router = LinkTransportRouter(context, adbClient, NetworkInspector(context))
        try {
            assertTrue(router.hasLocalNetworkPermission())
            assertFalse(android.Manifest.permission.ACCESS_LOCAL_NETWORK in router.requiredNearbyPermissions())
        } finally {
            router.release()
        }
    }

    @Test
    fun dockDatabase_opensWritesAndReadsInMemory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DockDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.targetDeviceDao().upsertDevice(
                TargetDeviceEntity(
                    name = "Studio TV",
                    host = "192.168.1.90",
                    adbPort = 5555,
                    lastConnectedAt = 100L
                )
            )
            db.sessionLogDao().insertLog(
                SessionLogEntity(
                    timestampMs = 200L,
                    category = "TEST",
                    message = "Room verified"
                )
            )
            val devices = db.targetDeviceDao().observeAllDevices().first()
            val logs = db.sessionLogDao().observeRecentLogs().first()
            assertEquals(1, devices.size)
            assertEquals("Studio TV", devices.first().name)
            assertEquals(1, logs.size)
            assertEquals("Room verified", logs.first().message)
        } finally {
            db.close()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class BluetoothHidApi24StartupTest {

    @Test
    fun bluetoothHidController_initializesAndUnregistersSafelyOnAndroid7Api24() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = BluetoothHidController(context)
        try {
            controller.startMonitoring()
            val st = controller.state.value
            assertFalse("Bluetooth HID Device API requires API 28+", st.isSupported)
            val reg = controller.registerHidProfile()
            assertTrue(reg.isFailure)
            assertNotNull(controller.state.value.statusDetail)
            controller.stopMonitoring()
            controller.unregister()
        } finally {
            controller.unregister()
        }
    }
}
