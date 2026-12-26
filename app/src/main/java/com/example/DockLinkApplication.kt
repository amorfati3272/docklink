package com.example

import android.app.Application
import com.example.core.adb.AdbKeyManager
import com.example.core.adb.AdbPairingClient
import com.example.core.adb.AdbTcpClient
import com.example.core.adb.MdnsDeviceDiscovery
import com.example.core.adb.ShizukuBridge
import com.example.core.hid.BluetoothHidController
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.WifiAudioBridge
import com.example.core.link.transports.LinkTransportHost
import com.example.core.link.transports.LinkTransportRouter
import com.example.core.modules.FeatureModuleManager
import com.example.core.moonlight.MoonlightHostServer
import com.example.core.moonlight.MoonlightSessionClient
import com.example.core.network.NetworkInspector
import com.example.core.power.PowerBudgetManager
import com.example.core.rdp.FreeRdpSessionClient
import com.example.core.remotedesktop.ExtraRemoteClient
import com.example.core.remotetools.RemoteToolsClient
import com.example.core.scrcpy.ScrcpySessionClient
import com.example.core.steam.SteamLinkClient
import com.example.core.syncthing.SyncthingClient
import com.example.core.tailnet.EmbeddedTailnetManager
import com.example.core.vnc.VncSessionClient
import com.example.core.wireguard.EmbeddedWireGuardManager
import com.example.data.DockPreferences
import com.example.data.DockRepository
import com.example.data.local.DockDatabase

/**
 * Application container holding persistent hardware/network engine singletons so active
 * ADB sessions, Bluetooth HID peripherals, scrcpy decoders, and Web Hub servers survive recreation.
 */
class DockLinkApplication : Application(), LinkTransportHost {

    lateinit var database: DockDatabase
        private set
    lateinit var repository: DockRepository
        private set
    lateinit var preferences: DockPreferences
        private set
    lateinit var powerBudgetManager: PowerBudgetManager
        private set
    lateinit var adbKeyManager: AdbKeyManager
        private set
    lateinit var adbPairingClient: AdbPairingClient
        private set
    lateinit var adbClient: AdbTcpClient
        private set
    lateinit var mdnsDiscovery: MdnsDeviceDiscovery
        private set
    lateinit var scrcpyClient: ScrcpySessionClient
        private set
    lateinit var networkInspector: NetworkInspector
        private set
    lateinit var ecosystemLauncher: EcosystemLauncher
        private set
    lateinit var bluetoothHidController: BluetoothHidController
        private set
    override lateinit var linkTransportRouter: LinkTransportRouter
        private set
    lateinit var featureModuleManager: FeatureModuleManager
        private set
    lateinit var embeddedTailnetManager: EmbeddedTailnetManager
        private set
    lateinit var embeddedWireGuardManager: EmbeddedWireGuardManager
        private set
    lateinit var moonlightSessionClient: MoonlightSessionClient
        private set
    lateinit var vncSessionClient: VncSessionClient
        private set
    lateinit var freeRdpSessionClient: FreeRdpSessionClient
        private set
    lateinit var syncthingClient: SyncthingClient
        private set
    lateinit var remoteToolsClient: RemoteToolsClient
        private set
    lateinit var extraRemoteClient: ExtraRemoteClient
        private set
    lateinit var steamLinkClient: SteamLinkClient
        private set
    lateinit var shizukuBridge: ShizukuBridge
        private set
    lateinit var moonlightHostServer: MoonlightHostServer
        private set
    lateinit var wifiAudioBridge: WifiAudioBridge
        private set
    lateinit var castReceiverEngine: com.example.core.cast.CastReceiverEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = DockDatabase.getInstance(this)
        repository = DockRepository(
            deviceDao = database.targetDeviceDao(),
            shortcutDao = database.appShortcutDao(),
            logDao = database.sessionLogDao()
        )
        preferences = DockPreferences(this)
        powerBudgetManager = PowerBudgetManager(this)
        adbKeyManager = AdbKeyManager(this)
        adbPairingClient = AdbPairingClient(adbKeyManager)
        adbClient = AdbTcpClient(adbKeyManager).apply {
            setPowerBudgetManager(powerBudgetManager)
        }
        mdnsDiscovery = MdnsDeviceDiscovery(this)
        scrcpyClient = ScrcpySessionClient(adbClient, this)
        networkInspector = NetworkInspector(this)
        ecosystemLauncher = EcosystemLauncher(this)
        bluetoothHidController = BluetoothHidController(this)
        shizukuBridge = ShizukuBridge(this, adbKeyManager)
        linkTransportRouter = LinkTransportRouter(this, adbClient, networkInspector, shizukuBridge).apply {
            setPowerBudgetManager(powerBudgetManager)
        }
        featureModuleManager = FeatureModuleManager(this)
        embeddedTailnetManager = EmbeddedTailnetManager(this, featureModuleManager)
        embeddedWireGuardManager = EmbeddedWireGuardManager(this, featureModuleManager)
        moonlightSessionClient = MoonlightSessionClient(this, featureModuleManager).apply {
            setPowerBudgetManager(powerBudgetManager)
        }
        vncSessionClient = VncSessionClient()
        freeRdpSessionClient = FreeRdpSessionClient(this)
        syncthingClient = SyncthingClient()
        remoteToolsClient = RemoteToolsClient(knownHostsFile = java.io.File(filesDir, "ssh_known_hosts.txt"))
        extraRemoteClient = ExtraRemoteClient()
        steamLinkClient = SteamLinkClient()
        moonlightHostServer = MoonlightHostServer(this, shizukuBridge)
        wifiAudioBridge = WifiAudioBridge(this)
        castReceiverEngine = com.example.core.cast.CastReceiverEngine(this)
    }
}
