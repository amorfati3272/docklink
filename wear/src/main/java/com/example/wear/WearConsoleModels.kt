package com.example.wear

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.example.core.link.DeviceLinkState
import com.example.core.link.DisplayControlState
import com.example.core.link.PowerSystemState
import com.example.core.link.QuickTogglesState
import com.example.core.link.SoundMediaState

internal enum class WearPaneTab(val label: String) {
    DOCK("Dock"),
    LINK("Link"),
    SETTINGS("Settings")
}

internal enum class WearDockSurface {
    PICKER,
    TOUCHPAD,
    AIR_MOUSE,
    MEDIA,
    SLIDES
}

internal enum class WearPhoneLinkCategory(val id: String, val label: String) {
    ALL("all", "All"),
    SOUND("sound", "Sound"),
    DISPLAY("display", "Display"),
    POWER("power", "Power")
}

internal enum class WearSettingsSection(val id: String, val label: String) {
    TILE("tile", "Tile"),
    WAKE_PC("wake", "Wake PC"),
    SETTINGS("settings", "Settings")
}

internal object WearConsolePalette {
    val SignalCyan = Color(0xFF38E8FF)
    val MeshEmerald = Color(0xFF4ADE80)
    val TelemetryAmber = Color(0xFFFBBF24)
    val AlertCoral = Color(0xFFFB7185)
    val SlidesPink = Color(0xFFF472B6)
    val ObsidianBg = Color(0xFF090B10)
    val CardBg = Color(0xFF14171F)
    val CardElevated = Color(0xFF1E222D)
    val CardBorder = Color(0xFF2D3342)
    val SubText = Color(0xFFA2B0C4)
    val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace)

    fun accentFor(tab: WearPaneTab, surface: WearDockSurface): Color = when (tab) {
        WearPaneTab.LINK -> MeshEmerald
        WearPaneTab.SETTINGS -> TelemetryAmber
        WearPaneTab.DOCK -> when (surface) {
            WearDockSurface.AIR_MOUSE -> MeshEmerald
            WearDockSurface.MEDIA -> TelemetryAmber
            WearDockSurface.SLIDES -> SlidesPink
            WearDockSurface.TOUCHPAD, WearDockSurface.PICKER -> SignalCyan
        }
    }
}

internal fun resolveInitialWearTab(surfaceExtra: String?): WearPaneTab {
    return when (surfaceExtra?.trim()?.lowercase()) {
        "link" -> WearPaneTab.LINK
        "settings", "tile", "shortcuts", "wake_pc" -> WearPaneTab.SETTINGS
        else -> WearPaneTab.DOCK
    }
}

internal fun resolveInitialDockSurface(surfaceExtra: String?): WearDockSurface {
    return when (surfaceExtra?.trim()?.lowercase()) {
        "touchpad" -> WearDockSurface.TOUCHPAD
        "air_mouse" -> WearDockSurface.AIR_MOUSE
        "media" -> WearDockSurface.MEDIA
        "slides" -> WearDockSurface.SLIDES
        else -> WearDockSurface.PICKER
    }
}

internal fun resolveInitialSettingsSection(surfaceExtra: String?): WearSettingsSection {
    return when (surfaceExtra?.trim()?.lowercase()) {
        "wake_pc" -> WearSettingsSection.WAKE_PC
        "tile", "shortcuts" -> WearSettingsSection.TILE
        "settings" -> WearSettingsSection.SETTINGS
        else -> WearSettingsSection.TILE
    }
}

internal fun formatWatchSyncStatus(
    powerOk: Boolean,
    soundOk: Boolean,
    powerError: String?,
    soundError: String?,
    connectedPeerName: String?
): String = when {
    powerOk && soundOk -> "Synced with phone"
    powerOk && !soundOk -> "Partial sync (sound failed${soundError?.let { ": $it" } ?: ""})"
    !powerOk && soundOk -> "Partial sync (power failed${powerError?.let { ": $it" } ?: ""})"
    else -> {
        val reason = powerError ?: soundError
        if (connectedPeerName != null) {
            if (!reason.isNullOrBlank()) "Sync failed ($connectedPeerName): $reason" else "Linked: $connectedPeerName (sync failed)"
        } else {
            reason?.let { "Sync failed: $it" } ?: "Wear Data Layer standby"
        }
    }
}

internal fun summarizeFullWatchSync(
    previous: DeviceLinkState,
    powerRes: Result<PowerSystemState>,
    soundRes: Result<SoundMediaState>,
    displayRes: Result<DisplayControlState>,
    togglesRes: Result<QuickTogglesState>
): DeviceLinkState {
    val results = listOf(powerRes, soundRes, displayRes, togglesRes)
    val okCount = results.count { it.isSuccess }
    val total = results.size
    val allOk = okCount == total
    val partial = okCount in 1 until total
    val err = results.firstOrNull { it.isFailure }?.exceptionOrNull()?.message
    return previous.copy(
        lastSyncedAtMs = if (allOk) System.currentTimeMillis() else previous.lastSyncedAtMs,
        isPartialSync = partial,
        syncSummary = when {
            allOk -> "Synced ($total/$total)"
            partial -> "Partial sync ($okCount/$total)"
            else -> "Sync failed"
        },
        lastError = if (allOk) null else (err ?: "Sync failed"),
        powerSystem = powerRes.getOrElse { previous.powerSystem },
        soundMedia = soundRes.getOrElse { previous.soundMedia },
        display = displayRes.getOrElse { previous.display },
        quickToggles = togglesRes.getOrElse { previous.quickToggles },
        isRefreshing = false
    )
}

internal fun formatWearBytesGb(bytes: Long): String {
    if (bytes <= 0L) return "--"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 10.0) "${gb.toInt()}GB" else String.format(java.util.Locale.US, "%.1fGB", gb)
}
