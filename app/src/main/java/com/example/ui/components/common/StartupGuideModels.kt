package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.TouchApp

internal data class StartupGuideChoice(
    val id: String,
    val label: String,
    val isDesktopBound: Boolean = false
)

internal val STARTUP_DEVICE_OPTIONS: List<StartupGuideChoice> = listOf(
    StartupGuideChoice("phone", "Android Phone"),
    StartupGuideChoice("tablet", "Android Tablet"),
    StartupGuideChoice("wear_watch", "Wear OS Watch"),
    StartupGuideChoice("windows_pc", "Windows PC", isDesktopBound = true),
    StartupGuideChoice("linux_pc", "Linux PC", isDesktopBound = true),
    StartupGuideChoice("mac_steamos", "Mac / SteamOS", isDesktopBound = true),
    StartupGuideChoice("android_tv", "Android TV / Console")
)

internal val STARTUP_SERVICE_OPTIONS: List<StartupGuideChoice> = listOf(
    StartupGuideChoice("scrcpy_mirror", "scrcpy Display"),
    StartupGuideChoice("wear_sync", "Wear OS Sync"),
    StartupGuideChoice("phone_link", "Phone Link & Clip"),
    StartupGuideChoice("bt_hid", "Bluetooth HID"),
    StartupGuideChoice("web_hub", "Web Hub"),
    StartupGuideChoice("home_pc_wol", "Home PC & WoL", isDesktopBound = true),
    StartupGuideChoice("moonlight", "Moonlight / Sunshine", isDesktopBound = true),
    StartupGuideChoice("steam_link", "Steam Link", isDesktopBound = true),
    StartupGuideChoice("windows_rdp", "Windows RDP", isDesktopBound = true),
    StartupGuideChoice("vnc_desktop", "VNC Desktop", isDesktopBound = true),
    StartupGuideChoice("rustdesk_extra", "RustDesk & Extra", isDesktopBound = true),
    StartupGuideChoice("terminal_ssh", "Terminal & SSH"),
    StartupGuideChoice("tailscale_wg", "Tailscale / WireGuard"),
    StartupGuideChoice("syncthing", "Syncthing")
)

internal val DESKTOP_DEVICE_IDS: Set<String> =
    STARTUP_DEVICE_OPTIONS.filter { it.isDesktopBound }.map { it.id }.toSet()

internal val DESKTOP_SERVICE_IDS: Set<String> =
    STARTUP_SERVICE_OPTIONS.filter { it.isDesktopBound }.map { it.id }.toSet()

internal fun hasDesktopSelection(
    selectedDevices: Set<String>,
    selectedServices: Set<String>
): Boolean = selectedDevices.any { it in DESKTOP_DEVICE_IDS } ||
    selectedServices.any { it in DESKTOP_SERVICE_IDS }

internal data class StartupGuideStep(
    val id: String,
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val summary: String,
    val bullets: List<String>,
    val isInteractiveSetup: Boolean = false
)

internal val STARTUP_GUIDE_STEPS: List<StartupGuideStep> = listOf(
    StartupGuideStep(
        id = "setup",
        icon = Icons.Filled.AutoAwesome,
        badge = "PERSONALIZE",
        title = "1 · Tailor Your Devices & Services",
        summary = "Tell DockLink what other devices and services you use so it can automatically enable what you need and hide unused desktop clutter.",
        bullets = emptyList(),
        isInteractiveSetup = true
    ),
    StartupGuideStep(
        id = "dock",
        icon = Icons.Filled.Dashboard,
        badge = "DOCK TAB",
        title = "2 · Dock, Decks & Touch Grid",
        summary = "Your home command deck for live device status, quick launches, and customizable widgets.",
        bullets = listOf(
            "Classic Banners vs Touch Grid: Switch layouts in Settings → Dock Decks, or long-press any deck/tile on Dock to reorder, resize, or customize widgets.",
            "5 Built-in Decks + Freeform: Link, Control, Stream, Terminal, and Apps each open full-screen drawers with inline mode switchers; add Power, Display, Media, or Hardware widgets from the Widget Store.",
            "Saved Device Profiles & Quick Connect: Pair Wireless ADB once, save device roles (Phone, Tablet, TV, PC), and jump straight into pinned remote apps or terminal shells."
        )
    ),
    StartupGuideStep(
        id = "link",
        icon = Icons.Filled.Link,
        badge = "LINK TAB",
        title = "3 · Link, Fleet & Wear OS",
        summary = "Two-way cross-device controls across Wi-Fi LAN, Wireless ADB, Bluetooth, and Wear OS.",
        bullets = listOf(
            "Live Controls & Quick Tools: Adjust remote volume streams, brightness, media transport, Wi-Fi/BT/DND toggles, screenshots, URL push, and two-way clipboard sync.",
            "Fleet Telemetry & Permissions: View peer battery and network status at a glance; toggle per-device telemetry and clipboard permissions anytime.",
            "Wear OS Companion: Mirror quick shortcuts, battery readouts, clock header, and media/display controls directly to your Wear OS watch."
        )
    ),
    StartupGuideStep(
        id = "control",
        icon = Icons.Filled.TouchApp,
        badge = "CONTROL TAB",
        title = "4 · Control, Input Tunes & Share Input",
        summary = "Turn your phone into a Bluetooth HID, scrcpy, or remote desktop Trackpad, Air Mouse, Keyboard, Gamepad, or Media Remote.",
        bullets = listOf(
            "Trackpad & Air Mouse Tune: Tap the top Tune icon to adjust sensitivity, acceleration curve, natural scroll, volume-button mouse clicks, modifier rails, and numpad overlay.",
            "Keyboard & Mechanical Deck: Switch between Live, Mechanical, and T9 predictive keyboards; open Tune to toggle the OS/Ctrl/Alt bar, switch sounds, and keycap themes.",
            "Gamepads & Share Input: Spoof Xbox, DualSense, Switch, Wheel, Flight HOTAS, or Button Box with 6-axis gyro/DSU UDP (26760), or forward physical USB/BT controllers via Share Input."
        )
    ),
    StartupGuideStep(
        id = "stream",
        icon = Icons.Filled.LiveTv,
        badge = "STREAM TAB",
        title = "5 · Stream & Remote Desktop",
        summary = "Low-latency Android display streaming via scrcpy alongside native PC remote desktop engines.",
        bullets = listOf(
            "Android scrcpy Modes: Launch Virtual Display, Mirror, App Launch, Game Mode, or Audio-Only with custom resolution, DPI, FPS, bitrate, scrcpy port, and auto display recovery.",
            "PC Remote Desktop: Connect to Moonlight/Sunshine (PIN pairing + ENet input), Steam Link, Windows RDP (FreeRDP/External), VNC (RFB auth), or Extra Web/App protocols (RustDesk, Xpra, Selkies, NoMachine, Deskflow).",
            "Quick Presets & Orientation: Save per-device and per-mode display profiles, switch between internal ($) and external app (#) clients, and use pinch-zoom or touch-passthrough."
        )
    ),
    StartupGuideStep(
        id = "hub_settings",
        icon = Icons.Filled.Hub,
        badge = "HUB & SETTINGS",
        title = "6 · Hub, Self-Hosted & Settings",
        summary = "Manage your LAN Web Hub, VPN tunnels, Wake-on-LAN, power budgets, privacy gates, and profile backups.",
        bullets = listOf(
            "Web Hub & Self-Hosted: Start the PIN-protected LAN/Tailscale Web Hub (with port & QR code right in Hub), wake PCs via WoL, monitor Home Server telemetry, and manage Tailnet, WireGuard, Syncthing, and SSH.",
            "Power & Privacy Controls: Pick Eco, Balanced, or Performance power profiles, fine-tune per-subsystem polling intervals, and control Remote ADB Shell & Destructive Link safety gates.",
            "5 Deck Photos & Backup: Theme Classic Banners with up to 5 phone photos, export/restore full JSON profile backups, or re-open this 6-step guide anytime from Settings → System & Backup."
        )
    )
)
