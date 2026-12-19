package com.example.data

import com.example.core.integrations.EcosystemLauncher
import com.example.data.local.AppShortcutDao
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogDao
import com.example.data.local.SessionLogEntity
import com.example.data.local.TargetDeviceDao
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.flow.Flow

class DockRepository(
    private val deviceDao: TargetDeviceDao,
    private val shortcutDao: AppShortcutDao,
    private val logDao: SessionLogDao
) {
    val devices: Flow<List<TargetDeviceEntity>> = deviceDao.observeAllDevices()
    val shortcuts: Flow<List<AppShortcutEntity>> = shortcutDao.observeAllShortcuts()
    val logs: Flow<List<SessionLogEntity>> = logDao.observeRecentLogs()

    suspend fun seedBuiltInShortcutsIfNeeded() {
        if (shortcutDao.countShortcuts() > 0) return
        val defaults = listOf(
            AppShortcutEntity(
                slug = "moonlight",
                title = "Moonlight",
                subtitle = "Ultra-low-latency PC game & desktop client",
                category = "MOONLIGHT",
                packageName = EcosystemLauncher.PKG_MOONLIGHT,
                launchUrl = EcosystemLauncher.URL_MOONLIGHT_STORE,
                isBuiltIn = true
            ),
            AppShortcutEntity(
                slug = "sunshine",
                title = "Sunshine Host",
                subtitle = "Self-hosted game stream web dashboard",
                category = "SUNSHINE",
                launchUrl = "https://192.168.1.100:47990",
                probeHost = "192.168.1.100",
                probePort = 47990,
                isBuiltIn = true
            ),
            AppShortcutEntity(
                slug = "tailscale",
                title = "Tailscale Mesh",
                subtitle = "Zero-config WireGuard VPN for remote ADB & streaming",
                category = "TAILSCALE",
                packageName = EcosystemLauncher.PKG_TAILSCALE,
                launchUrl = EcosystemLauncher.URL_TAILSCALE_STORE,
                isBuiltIn = true
            )
        )
        defaults.forEach { shortcutDao.insertShortcut(it) }
    }

    suspend fun saveDevice(device: TargetDeviceEntity): Long = deviceDao.upsertDevice(device)

    suspend fun markDeviceConnected(id: Long) =
        deviceDao.touchLastConnected(id, System.currentTimeMillis())

    suspend fun renameDevice(id: Long, name: String) = deviceDao.renameDevice(id, name)

    suspend fun deleteDevice(id: Long) = deviceDao.deleteDeviceById(id)

    suspend fun addShortcut(shortcut: AppShortcutEntity): Long = shortcutDao.insertShortcut(shortcut)

    suspend fun updateShortcut(shortcut: AppShortcutEntity) = shortcutDao.updateShortcut(shortcut)

    suspend fun deleteCustomShortcut(id: Long) = shortcutDao.deleteCustomShortcut(id)

    suspend fun addLog(category: String, message: String) {
        logDao.insertLog(SessionLogEntity(category = category, message = message))
    }

    suspend fun clearLogs() = logDao.clearLogs()
}
