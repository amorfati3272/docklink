package com.example.wear

import android.app.Application
import com.example.core.adb.AdbKeyManager
import com.example.core.adb.AdbTcpClient
import com.example.core.hid.BluetoothHidController
import com.example.core.link.DeviceLinkController
import com.example.core.link.transports.LinkTransportHost
import com.example.core.link.transports.LinkTransportRouter
import com.example.core.network.NetworkInspector
import com.example.core.power.PowerBudgetManager
import com.example.data.DockPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Lightweight standalone Wear OS Application container. Excludes phone-only streaming engines
 * while owning Wear Data Layer sync, Watch Tiles, adaptive power budgeting, and Bluetooth HID remote input.
 */
class DockLinkWearApplication : Application(), LinkTransportHost {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val preferences: DockPreferences by lazy { DockPreferences(applicationContext) }
    val powerBudgetManager: PowerBudgetManager by lazy { PowerBudgetManager(applicationContext) }
    val adbKeyManager: AdbKeyManager by lazy { AdbKeyManager(applicationContext) }
    val adbClient: AdbTcpClient by lazy { AdbTcpClient(adbKeyManager) }
    val networkInspector: NetworkInspector by lazy { NetworkInspector(applicationContext) }
    override val linkTransportRouter: LinkTransportRouter by lazy {
        LinkTransportRouter(applicationContext, adbClient, networkInspector).apply {
            setPowerBudgetManager(powerBudgetManager)
        }
    }
    val deviceLinkController: DeviceLinkController by lazy {
        DeviceLinkController(adbClient, linkTransportRouter)
    }
    val bluetoothHid: BluetoothHidController by lazy {
        BluetoothHidController(applicationContext)
    }
}
