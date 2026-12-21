package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "target_devices")
data class TargetDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val host: String,
    val adbPort: Int = 5555,
    val scrcpyPort: Int = 27183,
    val preferredMode: String = "virtual_display",
    val isTailscale: Boolean = false,
    val lastConnectedAt: Long = 0L
)

@Entity(tableName = "app_shortcuts")
data class AppShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slug: String,
    val title: String,
    val subtitle: String,
    val category: String, // MOONLIGHT, SUNSHINE, TAILSCALE, CUSTOM
    val packageName: String = "",
    val launchUrl: String = "",
    val probeHost: String = "",
    val probePort: Int = 0,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "session_logs")
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis(),
    val category: String, // ADB, SCRCPY, HUB, SHORTCUT
    val message: String
)
