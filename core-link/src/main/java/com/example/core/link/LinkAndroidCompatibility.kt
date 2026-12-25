package com.example.core.link

import android.os.Build

enum class LinkSupportTier(val badgeLabel: String) {
    DIRECT_API("Direct API"),
    PERMISSION_API("App Access"),
    SYSTEM_PANEL("System Panel"),
    PRIVILEGED_BRIDGE("Shizuku / ADB"),
    LIMITED("Limited")
}

data class LinkFeatureCompatibility(
    val id: String,
    val featureName: String,
    val category: String,
    val tier: LinkSupportTier,
    val currentBehavior: String,
    val versionMatrix: String
)

data class LinkDeviceCompatibilityReport(
    val sdkInt: Int,
    val releaseLabel: String,
    val privilegedShellActive: Boolean,
    val directCount: Int,
    val appAccessCount: Int,
    val panelCount: Int,
    val privilegedCount: Int,
    val features: List<LinkFeatureCompatibility>
)

/**
 * Resolves exact per-feature Android version compatibility (Android 7 / API 24 through Android 16+ / API 37)
 * and reflects what DockLink executes automatically on the current OS build and permission state.
 */
object LinkAndroidCompatibilityResolver {

    fun resolveForDevice(
        sdkInt: Int = Build.VERSION.SDK_INT,
        releaseLabel: String = Build.VERSION.RELEASE ?: sdkInt.toString(),
        privilegedShellActive: Boolean = false,
        canWriteSettings: Boolean = false,
        hasDndPolicyAccess: Boolean = false,
        hasBluetoothConnect: Boolean = sdkInt < Build.VERSION_CODES.S
    ): LinkDeviceCompatibilityReport {
        val features = listOf(
            LinkFeatureCompatibility(
                id = "wifi",
                featureName = "Wi-Fi Toggle",
                category = "Quick Toggles",
                tier = when {
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    sdkInt < Build.VERSION_CODES.Q -> LinkSupportTier.DIRECT_API
                    else -> LinkSupportTier.SYSTEM_PANEL
                },
                currentBehavior = when {
                    privilegedShellActive -> "Toggles silently via Shizuku/ADB (`svc wifi`)"
                    sdkInt < Build.VERSION_CODES.Q -> "Toggles directly via WifiManager (Android < 10)"
                    else -> "Opens Android Wi-Fi quick panel automatically (Android 10+)"
                },
                versionMatrix = "Android 7–9: Direct toggle · Android 10+: Quick Panel or Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "bt",
                featureName = "Bluetooth Toggle",
                category = "Quick Toggles",
                tier = when {
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    sdkInt < Build.VERSION_CODES.S -> LinkSupportTier.DIRECT_API
                    sdkInt < Build.VERSION_CODES.TIRAMISU && hasBluetoothConnect -> LinkSupportTier.DIRECT_API
                    sdkInt < Build.VERSION_CODES.TIRAMISU -> LinkSupportTier.PERMISSION_API
                    else -> LinkSupportTier.SYSTEM_PANEL
                },
                currentBehavior = when {
                    privilegedShellActive -> "Toggles silently via Shizuku/ADB (`svc bluetooth`)"
                    sdkInt < Build.VERSION_CODES.S -> "Toggles directly via BluetoothAdapter (Android 7–11)"
                    sdkInt < Build.VERSION_CODES.TIRAMISU && hasBluetoothConnect -> "Toggles directly with Nearby Devices permission (Android 12)"
                    sdkInt < Build.VERSION_CODES.TIRAMISU -> "Needs Nearby Devices permission, else opens Bluetooth Settings"
                    else -> "Opens Bluetooth Settings on Android 13+ (or Shizuku/ADB)"
                },
                versionMatrix = "7–11: Direct · 12: Direct (with Nearby perm) · 13+: Settings or Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "mobile_data",
                featureName = "Mobile Data Toggle",
                category = "Quick Toggles",
                tier = when {
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    sdkInt >= Build.VERSION_CODES.Q -> LinkSupportTier.SYSTEM_PANEL
                    else -> LinkSupportTier.SYSTEM_PANEL
                },
                currentBehavior = when {
                    privilegedShellActive -> "Toggles silently via Shizuku/ADB (`svc data`)"
                    sdkInt >= Build.VERSION_CODES.Q -> "Opens Internet Connectivity quick panel (Android 10+)"
                    else -> "Opens Mobile Network Settings (Android 7–9)"
                },
                versionMatrix = "7–9: Network Settings · 10+: Connectivity Panel · All: Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "flashlight",
                featureName = "Flashlight Torch",
                category = "Quick Toggles",
                tier = LinkSupportTier.DIRECT_API,
                currentBehavior = "Toggles directly via CameraManager on all supported Android versions",
                versionMatrix = "Android 7–16+ (API 24+): Direct hardware torch API"
            ),
            LinkFeatureCompatibility(
                id = "tether",
                featureName = "Wi-Fi Hotspot",
                category = "Quick Toggles",
                tier = when {
                    privilegedShellActive && sdkInt >= Build.VERSION_CODES.R -> LinkSupportTier.PRIVILEGED_BRIDGE
                    else -> LinkSupportTier.SYSTEM_PANEL
                },
                currentBehavior = when {
                    privilegedShellActive && sdkInt >= Build.VERSION_CODES.R ->
                        "Starts SoftAP via Shizuku/ADB on Android 11+ (falls back to Tether Settings if OEM blocks)"
                    else -> "Opens Hotspot / Tethering Settings automatically"
                },
                versionMatrix = "7–10: Tether Settings · 11+: Shizuku/ADB `start-softap` or Settings"
            ),
            LinkFeatureCompatibility(
                id = "volume_media",
                featureName = "Volume & Media Transport",
                category = "Sound & Media",
                tier = LinkSupportTier.DIRECT_API,
                currentBehavior = "Adjusts all streams & sends Play/Pause/Next/Prev via AudioManager",
                versionMatrix = "Android 7–16+ (API 24+): Direct native AudioManager API"
            ),
            LinkFeatureCompatibility(
                id = "audio_output",
                featureName = "Audio Output Switcher",
                category = "Sound & Media",
                tier = when {
                    sdkInt >= Build.VERSION_CODES.S -> LinkSupportTier.DIRECT_API
                    sdkInt >= Build.VERSION_CODES.Q -> LinkSupportTier.SYSTEM_PANEL
                    else -> LinkSupportTier.SYSTEM_PANEL
                },
                currentBehavior = when {
                    sdkInt >= Build.VERSION_CODES.S -> "Switches Speaker/BT communication device directly + System Output sheet"
                    sdkInt >= Build.VERSION_CODES.Q -> "Opens Android Volume / Output Panel"
                    else -> "Opens Android Sound Settings"
                },
                versionMatrix = "7–11: Volume/Sound Panel · 12+ (API 31+): Direct output route API"
            ),
            LinkFeatureCompatibility(
                id = "ringer_dnd",
                featureName = "Ringer & Do Not Disturb",
                category = "Sound & Media",
                tier = when {
                    hasDndPolicyAccess -> LinkSupportTier.DIRECT_API
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    else -> LinkSupportTier.PERMISSION_API
                },
                currentBehavior = when {
                    hasDndPolicyAccess -> "Normal/Vibrate/Silent & DND Filter active via Notification Policy access"
                    privilegedShellActive -> "Normal/Vibrate direct; Silent & DND active via Shizuku/ADB"
                    else -> "Normal & Vibrate direct; grant DND Access for Silent & DND modes"
                },
                versionMatrix = "Android 7–16+ (API 24+): Grant DND Policy Access or Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "brightness_display",
                featureName = "Brightness, Timeout & Rotation",
                category = "Display",
                tier = when {
                    canWriteSettings -> LinkSupportTier.DIRECT_API
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    else -> LinkSupportTier.PERMISSION_API
                },
                currentBehavior = when {
                    canWriteSettings -> "Writes brightness, auto-brightness, timeout & rotation directly"
                    privilegedShellActive -> "Writes display settings via Shizuku/ADB (`settings put system`)"
                    else -> "Needs 'Modify system settings' permission or Shizuku/ADB"
                },
                versionMatrix = "Android 7–16+ (API 24+): Direct with Write Settings access or Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "dark_extra_dim",
                featureName = "Dark Mode, Night Light & Extra Dim",
                category = "Display",
                tier = when {
                    privilegedShellActive -> LinkSupportTier.PRIVILEGED_BRIDGE
                    sdkInt >= Build.VERSION_CODES.Q -> LinkSupportTier.PRIVILEGED_BRIDGE
                    else -> LinkSupportTier.LIMITED
                },
                currentBehavior = when {
                    privilegedShellActive && sdkInt >= Build.VERSION_CODES.S ->
                        "Dark Mode, Night Light & Extra Dim active via Shizuku/ADB"
                    privilegedShellActive ->
                        "Dark Mode & Night Light active via Shizuku/ADB (Extra Dim needs Android 12+)"
                    sdkInt >= Build.VERSION_CODES.Q ->
                        "Reads Dark Mode natively; toggling requires Shizuku or Wireless ADB"
                    else -> "Dark Mode scheduling & Extra Dim require Android 10+ / 12+"
                },
                versionMatrix = "10+: Dark Mode (Shizuku/ADB) · 12+: Extra Dim (Shizuku/ADB)"
            ),
            LinkFeatureCompatibility(
                id = "display_overrides",
                featureName = "Resolution, DPI & Refresh Rate",
                category = "Display",
                tier = if (privilegedShellActive) LinkSupportTier.PRIVILEGED_BRIDGE else LinkSupportTier.PRIVILEGED_BRIDGE,
                currentBehavior = if (privilegedShellActive) {
                    "Applies `wm size` / `wm density` & peak refresh rate via Shizuku/ADB"
                } else {
                    "Reads active display metrics locally; overrides require Shizuku/ADB"
                },
                versionMatrix = "Android 7–16+ (API 24+): Read metrics direct · Override via Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "clipboard",
                featureName = "Two-Way Clipboard Sync",
                category = "Power & System",
                tier = when {
                    privilegedShellActive || sdkInt < Build.VERSION_CODES.Q -> LinkSupportTier.DIRECT_API
                    else -> LinkSupportTier.PERMISSION_API
                },
                currentBehavior = when {
                    sdkInt < Build.VERSION_CODES.Q -> "Full foreground & background clipboard read/write (Android < 10)"
                    privilegedShellActive -> "Full sync active while open + Shizuku/ADB `cmd clipboard` support"
                    else -> "Android 10+ syncs clipboard while DockLink is open (background needs Shizuku)"
                },
                versionMatrix = "7–9: Always allowed · 10+: Foreground or Shizuku/ADB"
            ),
            LinkFeatureCompatibility(
                id = "screen_tools",
                featureName = "Remote Screenshot, Screen Lock & App Control",
                category = "Power & System",
                tier = LinkSupportTier.PRIVILEGED_BRIDGE,
                currentBehavior = if (privilegedShellActive) {
                    "Screenshot, Screen Lock, Force-Stop & Battery Saver active via Shizuku/ADB"
                } else {
                    "Connect Shizuku or Wireless ADB to enable Screenshot, Lock & App Control"
                },
                versionMatrix = "Android 7–16+ (API 24+): Requires Shizuku or Wireless ADB"
            )
        )

        return LinkDeviceCompatibilityReport(
            sdkInt = sdkInt,
            releaseLabel = releaseLabel,
            privilegedShellActive = privilegedShellActive,
            directCount = features.count { it.tier == LinkSupportTier.DIRECT_API },
            appAccessCount = features.count { it.tier == LinkSupportTier.PERMISSION_API },
            panelCount = features.count { it.tier == LinkSupportTier.SYSTEM_PANEL },
            privilegedCount = features.count { it.tier == LinkSupportTier.PRIVILEGED_BRIDGE },
            features = features
        )
    }
}
