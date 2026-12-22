package com.example.ui

import com.example.core.adb.AdbTcpClient
import com.example.core.hid.BluetoothHidController
import com.example.core.integrations.EcosystemLauncher
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.network.NetworkInspector
import com.example.core.wear.WatchSyncPayload
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockPreferences
import com.example.data.DockRepository
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Manages ecosystem shortcuts (Moonlight, Sunshine, Tailscale, custom), TCP reachability probes,
 * media remote macros, and Wear OS theme/shortcut sync.
 */
class ShortcutsAndMediaDelegate(
    private val scope: CoroutineScope,
    private val repository: DockRepository,
    private val preferences: DockPreferences,
    private val adbClient: AdbTcpClient,
    private val bluetoothHidController: BluetoothHidController,
    private val ecosystemLauncher: EcosystemLauncher,
    private val networkInspector: NetworkInspector,
    private val settingsProvider: () -> DockSettings,
    private val shortcutsProvider: () -> List<AppShortcutEntity>,
    private val installedStatusProvider: () -> EcosystemLauncher.InstalledStatus,
    private val onInstalledStatusUpdated: (EcosystemLauncher.InstalledStatus) -> Unit,
    private val onProbeStateUpdated: (shortcutId: Long, probing: Boolean, rttMs: Long?) -> Unit,
    private val resolveHomeServerHost: () -> String,
    private val openWebHubInBrowser: () -> Unit,
    private val wakeHomePc: () -> Unit,
    private val sendRemoteKey: (Int) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    fun selectMoonlightFork(packageName: String) {
        scope.launch(Dispatchers.IO) {
            preferences.setPreferredMoonlightPackage(packageName)
            val installed = ecosystemLauncher.queryInstalledStatus(packageName)
            onInstalledStatusUpdated(installed)
            logEvent("SHORTCUT", "Preferred Moonlight client -> ${packageName.ifBlank { "Auto" }}")
            showBanner("Moonlight fork updated")
        }
    }

    fun launchShortcutBySlug(slug: String) {
        when (slug) {
            "web_hub" -> {
                openWebHubInBrowser()
                return
            }
            "wake_pc" -> {
                wakeHomePc()
                return
            }
        }
        val match = shortcutsProvider().firstOrNull { it.slug == slug } ?: return
        launchShortcut(match)
    }

    fun updateSunshineEndpoint(host: String, port: Int) {
        val cleanHost = host.trim()
        val safePort = port.coerceIn(1, 65535)
        scope.launch(Dispatchers.IO) {
            preferences.setSunshineEndpoint(cleanHost, safePort)
            if (cleanHost.isNotBlank()) {
                val existing = shortcutsProvider().firstOrNull { it.slug == "sunshine" }
                if (existing != null) {
                    repository.updateShortcut(
                        existing.copy(
                            launchUrl = "https://$cleanHost:$safePort",
                            probeHost = cleanHost,
                            probePort = safePort,
                            subtitle = "Host $cleanHost:$safePort"
                        )
                    )
                }
                logEvent("SHORTCUT", "Updated Sunshine host -> $cleanHost:$safePort")
            }
        }
    }

    fun addCustomShortcut(title: String, subtitle: String, urlOrPackage: String) {
        val cleanTitle = title.trim()
        val rawTarget = urlOrPackage.trim()
        if (cleanTitle.isBlank() || rawTarget.isBlank()) return
        val resolved = normalizeShortcutTarget(rawTarget) ?: run {
            showBanner("Enter a valid http(s) URL or Android package ID")
            return
        }
        scope.launch(Dispatchers.IO) {
            repository.addShortcut(
                AppShortcutEntity(
                    slug = "custom_${System.currentTimeMillis()}",
                    title = cleanTitle,
                    subtitle = subtitle.trim().ifBlank { resolved.second },
                    category = "CUSTOM",
                    packageName = if (!resolved.first) resolved.second else "",
                    launchUrl = if (resolved.first) resolved.second else "",
                    isBuiltIn = false
                )
            )
            logEvent("SHORTCUT", "Added custom shortcut: $cleanTitle")
        }
    }

    fun updateCustomShortcut(shortcut: AppShortcutEntity, title: String, subtitle: String, urlOrPackage: String) {
        val cleanTitle = title.trim()
        val rawTarget = urlOrPackage.trim()
        if (cleanTitle.isBlank() || rawTarget.isBlank()) return
        val resolved = normalizeShortcutTarget(rawTarget) ?: run {
            showBanner("Enter a valid http(s) URL or Android package ID")
            return
        }
        scope.launch(Dispatchers.IO) {
            repository.updateShortcut(
                shortcut.copy(
                    title = cleanTitle,
                    subtitle = subtitle.trim().ifBlank { resolved.second },
                    packageName = if (!resolved.first) resolved.second else "",
                    launchUrl = if (resolved.first) resolved.second else ""
                )
            )
            logEvent("SHORTCUT", "Updated custom shortcut: $cleanTitle")
            showBanner("Saved $cleanTitle")
        }
    }

    /**
     * Classifies and validates a custom Hub shortcut target as `(isUrl, normalizedValue)`.
     * Rejects unsafe URI schemes (e.g. javascript:, data:, file:) and auto-prefixes https://
     * for bare Tailscale MagicDNS (*.ts.net) hostnames.
     */
    private fun normalizeShortcutTarget(raw: String): Pair<Boolean, String>? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        // Reject explicitly dangerous schemes
        if (lower.contains("://") && !lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null
        }
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("content:")) {
            return null
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return true to trimmed
        }
        val hostPart = lower.substringBefore('/').substringBefore('?').substringBefore(':')
        val looksLikeUrl = hostPart.endsWith(".ts.net") ||
            trimmed.contains('/') ||
            trimmed.contains(':') ||
            trimmed.contains("{host}")
        if (looksLikeUrl) {
            val scheme = if (hostPart.endsWith(".ts.net")) "https" else "http"
            return true to "$scheme://$trimmed"
        }
        val pkgRegex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
        return if (pkgRegex.matches(trimmed)) false to trimmed else null
    }

    fun deleteCustomShortcut(id: Long) {
        scope.launch(Dispatchers.IO) {
            repository.deleteCustomShortcut(id)
        }
    }

    fun launchShortcut(shortcut: AppShortcutEntity) {
        val launched = when {
            shortcut.category == "MOONLIGHT" -> {
                val pkg = settingsProvider().preferredMoonlightPackage
                    .ifBlank { installedStatusProvider().moonlightPackage }
                ecosystemLauncher.launchPackageOrFallback(pkg, EcosystemLauncher.URL_MOONLIGHT_STORE)
            }
            shortcut.category == "TAILSCALE" -> {
                ecosystemLauncher.launchPackageOrFallback(
                    EcosystemLauncher.PKG_TAILSCALE,
                    EcosystemLauncher.URL_TAILSCALE_STORE
                )
            }
            shortcut.packageName.isNotBlank() -> {
                ecosystemLauncher.launchPackageOrFallback(
                    shortcut.packageName,
                    shortcut.launchUrl.ifBlank { "https://play.google.com/store/apps/details?id=${shortcut.packageName}" }
                )
            }
            else -> {
                val dynamicHost = resolveHomeServerHost()
                val resolvedUrl = if (dynamicHost.isNotBlank()) {
                    shortcut.launchUrl.replace("{host}", dynamicHost)
                } else {
                    shortcut.launchUrl
                }
                ecosystemLauncher.openSafeUrl(resolvedUrl)
            }
        }
        logEvent("SHORTCUT", if (launched) "Launched ${shortcut.title}" else "Unable to open ${shortcut.title}")
        if (!launched) showBanner("Could not open ${shortcut.title}")
    }

    fun openExternalUrl(url: String, label: String = "link") {
        val opened = ecosystemLauncher.openSafeUrl(url)
        if (!opened) showBanner("Unable to open $label")
    }

    fun probeShortcutHost(shortcut: AppShortcutEntity) {
        val host = shortcut.probeHost.ifBlank { return }
        val port = shortcut.probePort.takeIf { it > 0 } ?: return
        scope.launch(Dispatchers.IO) {
            onProbeStateUpdated(shortcut.id, true, null)
            val rtt = networkInspector.probeTcpPort(host, port)
            onProbeStateUpdated(shortcut.id, false, rtt)
            logEvent(
                "SHORTCUT",
                if (rtt != null) "${shortcut.title} ($host:$port) reachable in ${rtt}ms"
                else "${shortcut.title} ($host:$port) unreachable"
            )
        }
    }

    fun addMediaMacro(label: String, actionType: MediaMacroActionType, payload: String) {
        val cleanLabel = label.trim().take(18)
        val cleanPayload = payload.trim().take(180)
        if (cleanLabel.isBlank() || cleanPayload.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().mediaMacros + MediaRemoteMacro(
                id = "media_${System.currentTimeMillis()}",
                label = cleanLabel,
                actionType = actionType,
                payload = cleanPayload
            )
            preferences.setMediaMacros(next)
            showBanner("Saved media macro $cleanLabel")
        }
    }

    fun updateMediaMacro(macro: MediaRemoteMacro) {
        val cleanLabel = macro.label.trim().take(18)
        val cleanPayload = macro.payload.trim().take(180)
        if (cleanLabel.isBlank() || cleanPayload.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().mediaMacros.map { existing ->
                if (existing.id == macro.id) {
                    existing.copy(label = cleanLabel, actionType = macro.actionType, payload = cleanPayload)
                } else {
                    existing
                }
            }
            preferences.setMediaMacros(next)
            showBanner("Updated $cleanLabel")
        }
    }

    fun deleteMediaMacro(id: String) {
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().mediaMacros.filterNot { it.id == id }
            preferences.setMediaMacros(next)
        }
    }

    fun resetMediaMacros() {
        scope.launch(Dispatchers.IO) {
            preferences.resetMediaMacros()
            showBanner("Media macros restored to defaults")
        }
    }

    fun executeMediaMacro(macro: MediaRemoteMacro, useBluetoothHid: Boolean) {
        when (macro.actionType) {
            MediaMacroActionType.MEDIA_KEY -> {
                val keyId = macro.payload.trim().uppercase()
                when (keyId) {
                    "CAPTIONS" -> {
                        if (useBluetoothHid) bluetoothHidController.sendKeyTap(0x06.toByte(), 0.toByte())
                        else sendRemoteKey(175)
                    }
                    "REWIND" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B4)
                        else sendRemoteKey(89)
                    }
                    "FAST_FORWARD" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B3)
                        else sendRemoteKey(90)
                    }
                    "STOP" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B7)
                        else sendRemoteKey(86)
                    }
                    "TV_INPUT" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B8)
                        else sendRemoteKey(178)
                    }
                    "MENU" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0040)
                        else sendRemoteKey(82)
                    }
                    "SEARCH" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0221)
                        else sendRemoteKey(84)
                    }
                    "FULLSCREEN" -> {
                        if (useBluetoothHid) bluetoothHidController.sendKeyTap(0x09.toByte(), 0.toByte())
                        else sendRemoteKey(141)
                    }
                    "POWER" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0030)
                        else sendRemoteKey(26)
                    }
                    else -> {
                        val numericKey = keyId.toIntOrNull()
                        if (numericKey != null && !useBluetoothHid) {
                            sendRemoteKey(numericKey)
                        }
                    }
                }
                logEvent("MEDIA", "Triggered ${macro.label} ($keyId)")
            }
            MediaMacroActionType.LAUNCH_APP -> {
                val pkgRegex = Regex("^[a-zA-Z0-9._]+$")
                val candidates = macro.payload.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && pkgRegex.matches(it) }
                if (candidates.isEmpty()) {
                    showBanner("Invalid package ID for ${macro.label}")
                    return
                }
                if (!adbClient.isConnected()) {
                    showBanner("Connect Wireless ADB to launch ${macro.label} on TV/target")
                    return
                }
                scope.launch(Dispatchers.IO) {
                    val launchChain = candidates.joinToString(" || ") { pkg ->
                        "monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1 || monkey -p $pkg -c android.intent.category.LAUNCHER 1"
                    }
                    adbClient.shell(launchChain)
                        .onSuccess {
                            logEvent("MEDIA", "Launched ${macro.label} (${candidates.first()})")
                            showBanner("Opening ${macro.label}")
                        }
                        .onFailure {
                            showBanner("Could not launch ${macro.label}")
                        }
                }
            }
            MediaMacroActionType.OPEN_URL -> {
                val url = macro.payload.trim()
                val hasUnsafeChars = url.any { it in listOf('\'', '"', ';', '|', '&', '`', '$', '\n', '\r', ' ') }
                val validScheme = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
                if (!validScheme || hasUnsafeChars) {
                    showBanner("Enter a valid http(s) URL for ${macro.label}")
                    return
                }
                if (adbClient.isConnected()) {
                    scope.launch(Dispatchers.IO) {
                        adbClient.shell("am start -a android.intent.action.VIEW -d '$url'")
                            .onSuccess {
                                logEvent("MEDIA", "Opened URL macro ${macro.label}")
                                showBanner("Opening ${macro.label}")
                            }
                            .onFailure {
                                showBanner("Could not open ${macro.label}")
                            }
                    }
                } else {
                    showBanner("Connect Wireless ADB to open ${macro.label} on target")
                }
            }
        }
    }

    suspend fun applyWatchSync(payload: WatchSyncPayload): Result<String> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        runCatching {
            preferences.setThemeMode(AppThemeMode.fromId(payload.themeModeId))
            preferences.setAccentPreset(AppAccentPreset.fromId(payload.accentPresetId))
            preferences.setSyncedWatchShortcuts(payload.shortcuts)
            if (payload.isPartial) {
                val msg = "Partial sync (${payload.shortcuts.size} links, ${payload.skippedShortcutCount} skipped)"
                logEvent("WATCH", msg)
                msg
            } else {
                val msg = "Synced (${payload.shortcuts.size} links)"
                logEvent("WATCH", "Synced theme & ${payload.shortcuts.size} custom shortcuts from Hub")
                msg
            }
        }
    }
}
