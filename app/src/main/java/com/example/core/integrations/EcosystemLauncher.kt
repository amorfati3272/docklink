package com.example.core.integrations

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.core.model.MoonlightFork

/**
 * Integrates DockLink with Moonlight & its community forks (Moonlight V+, Artemis/Noir,
 * ZWM, Root, Official), Sunshine Web UI, Tailscale, and custom user shortcuts — using
 * Play-compliant <queries> declarations.
 */
class EcosystemLauncher(private val context: Context) {

    data class InstalledAppOption(
        val packageName: String,
        val appName: String,
        val isLimelightPrefix: Boolean
    )

    data class InstalledStatus(
        val moonlightInstalled: Boolean,
        val moonlightPackage: String,
        val moonlightForks: List<MoonlightFork>,
        val installedApps: List<InstalledAppOption> = emptyList(),
        val tailscaleInstalled: Boolean,
        val wireguardInstalled: Boolean = false,
        val termuxInstalled: Boolean,
        val termuxApps: List<InstalledAppOption> = emptyList(),
        val rdpInstalled: Boolean = false,
        val rdpPackage: String = PKG_WINDOWS_APP,
        val freeRdpInstalled: Boolean = false,
        val vncInstalled: Boolean = false,
        val vncPackage: String = PKG_AVNC,
        val vncApps: List<InstalledAppOption> = emptyList(),
        val syncthingInstalled: Boolean = false,
        val syncthingPackage: String = PKG_SYNCTHING_FORK,
        val sshAppInstalled: Boolean = false,
        val sshPackage: String = PKG_TERMUX,
        val chromeRemoteInstalled: Boolean = false,
        val rustdeskInstalled: Boolean = false,
        val nomachineInstalled: Boolean = false,
        val steamLinkInstalled: Boolean = false
    )

    fun queryInstalledLauncherApps(): List<InstalledAppOption> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())

        val byPackage = LinkedHashMap<String, InstalledAppOption>()
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName?.trim().orEmpty()
            if (pkg.isBlank() || pkg == context.packageName) continue
            if (byPackage.containsKey(pkg)) continue
            val label = runCatching { info.loadLabel(pm)?.toString()?.trim() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: pkg
            byPackage[pkg] = InstalledAppOption(
                packageName = pkg,
                appName = label,
                isLimelightPrefix = pkg.startsWith("com.limelight", ignoreCase = true)
            )
        }

        // Also check known companion apps explicitly if visible via <package> query
        val explicitKnown = listOf(
            PKG_MOONLIGHT to "Moonlight",
            PKG_AVNC to "AVNC",
            PKG_BVNC to "bVNC Pro",
            PKG_BVNC_FREE to "bVNC Free",
            PKG_REALVNC to "RealVNC Viewer",
            PKG_MULTIVNC to "MultiVNC",
            PKG_AFREERDP to "aFreeRDP",
            PKG_WIREGUARD to "WireGuard",
            PKG_SYNCTHING_FORK to "Syncthing-Fork",
            PKG_SYNCTHING to "Syncthing",
            PKG_CONNECTBOT to "ConnectBot",
            PKG_JUICESSH to "JuiceSSH",
            PKG_RUSTDESK to "RustDesk",
            PKG_NOMACHINE to "NoMachine",
            PKG_STEAM_LINK to "Steam Link",
            PKG_TERMUX to "Termux",
            PKG_TERMUX_MONET to "Termux:Monet",
            PKG_ZEROTERMUX to "ZeroTermux",
            PKG_TERMUX_NIX to "Nix-on-Droid",
            PKG_TERMUX_X11 to "Termux:X11",
            PKG_TERMUX_WINDOW to "Termux:Float",
            PKG_TERMUX_NIGHTLY to "Termux Nightly"
        )
        for ((pkg, fallbackLabel) in explicitKnown) {
            if (!byPackage.containsKey(pkg) && isPackageInstalled(pkg)) {
                byPackage[pkg] = InstalledAppOption(
                    packageName = pkg,
                    appName = getAppLabel(pkg) ?: fallbackLabel,
                    isLimelightPrefix = pkg.startsWith("com.limelight", ignoreCase = true)
                )
            }
        }

        return byPackage.values.sortedWith(
            compareByDescending<InstalledAppOption> { it.isLimelightPrefix }
                .thenByDescending {
                    it.appName.contains("moonlight", ignoreCase = true) ||
                        it.packageName.contains("moonlight", ignoreCase = true)
                }
                .thenBy { it.appName.lowercase() }
        )
    }

    fun queryInstalledStatus(
        preferredMoonlightPackage: String = "",
        preferredVncPackage: String = "",
        preferredSyncthingPackage: String = ""
    ): InstalledStatus {
        val installedApps = queryInstalledLauncherApps()
        val cleanCustom = preferredMoonlightPackage.trim()

        val installedLimelight = installedApps.filter { it.isLimelightPrefix }
        val resolvedPackage = when {
            cleanCustom.isNotBlank() && isPackageInstalled(cleanCustom) -> cleanCustom
            isPackageInstalled(PKG_MOONLIGHT) -> PKG_MOONLIGHT
            installedLimelight.isNotEmpty() -> installedLimelight.first().packageName
            else -> cleanCustom.ifBlank { PKG_MOONLIGHT }
        }
        val resolvedInstalled = isPackageInstalled(resolvedPackage)
        val resolvedLabel = installedApps.firstOrNull { it.packageName == resolvedPackage }?.appName
            ?: getAppLabel(resolvedPackage)
            ?: "Moonlight"

        val singleMoonlightEntry = MoonlightFork(
            id = "moonlight",
            name = if (resolvedInstalled) resolvedLabel else "Moonlight",
            packageName = resolvedPackage,
            isInstalled = resolvedInstalled
        )

        val knownVncPkgs = listOf(PKG_AVNC, PKG_BVNC, PKG_BVNC_FREE, PKG_REALVNC, PKG_MULTIVNC)
        val vncApps = installedApps.filter {
            it.packageName in knownVncPkgs ||
                it.appName.contains("vnc", ignoreCase = true) ||
                it.packageName.contains("vnc", ignoreCase = true)
        }
        val cleanVncCustom = preferredVncPackage.trim()
        val resolvedVncPkg = when {
            cleanVncCustom.isNotBlank() && isPackageInstalled(cleanVncCustom) -> cleanVncCustom
            else -> knownVncPkgs.firstOrNull { isPackageInstalled(it) }
                ?: vncApps.firstOrNull()?.packageName
                ?: cleanVncCustom.ifBlank { PKG_AVNC }
        }
        val vncInstalled = isPackageInstalled(resolvedVncPkg) || vncApps.isNotEmpty()

        val freeRdpInstalled = isPackageInstalled(PKG_AFREERDP)
        val rdpPkg = when {
            freeRdpInstalled -> PKG_AFREERDP
            isPackageInstalled(PKG_WINDOWS_APP) -> PKG_WINDOWS_APP
            isPackageInstalled(PKG_MICROSOFT_RD) -> PKG_MICROSOFT_RD
            else -> PKG_WINDOWS_APP
        }
        val rdpInstalled = freeRdpInstalled ||
            isPackageInstalled(PKG_WINDOWS_APP) ||
            isPackageInstalled(PKG_MICROSOFT_RD)

        val cleanSyncPkg = preferredSyncthingPackage.trim()
        val resolvedSyncPkg = when {
            cleanSyncPkg.isNotBlank() && isPackageInstalled(cleanSyncPkg) -> cleanSyncPkg
            isPackageInstalled(PKG_SYNCTHING_FORK) -> PKG_SYNCTHING_FORK
            isPackageInstalled(PKG_SYNCTHING) -> PKG_SYNCTHING
            else -> cleanSyncPkg.ifBlank { PKG_SYNCTHING_FORK }
        }
        val syncthingInstalled = isPackageInstalled(resolvedSyncPkg)

        val knownTermuxForks = listOf(
            PKG_TERMUX,
            PKG_TERMUX_MONET,
            PKG_ZEROTERMUX,
            PKG_TERMUX_NIX,
            PKG_TERMUX_X11,
            PKG_TERMUX_WINDOW,
            PKG_TERMUX_NIGHTLY
        )
        val termuxAddonExclusions = setOf(
            "com.termux.api",
            "com.termux.boot",
            "com.termux.styling",
            "com.termux.widget",
            "com.termux.tasker"
        )
        val termuxApps = installedApps
            .filter { opt ->
                val pkgLower = opt.packageName.lowercase()
                if (pkgLower in termuxAddonExclusions) return@filter false
                val matchesKnown = opt.packageName in knownTermuxForks
                val matchesName = pkgLower.contains("termux") || opt.appName.contains("termux", ignoreCase = true)
                (matchesKnown || matchesName) && context.packageManager.getLaunchIntentForPackage(opt.packageName) != null
            }
            .sortedWith(
                compareByDescending<InstalledAppOption> { it.packageName == PKG_TERMUX }
                    .thenBy { it.appName.lowercase() }
            )
        val anyTermuxInstalled = termuxApps.isNotEmpty() || isPackageInstalled(PKG_TERMUX)

        val resolvedSshPkg = when {
            isPackageInstalled(PKG_TERMUX) -> PKG_TERMUX
            termuxApps.isNotEmpty() -> termuxApps.first().packageName
            isPackageInstalled(PKG_CONNECTBOT) -> PKG_CONNECTBOT
            isPackageInstalled(PKG_JUICESSH) -> PKG_JUICESSH
            else -> PKG_TERMUX
        }
        val sshInstalled = anyTermuxInstalled ||
            isPackageInstalled(PKG_CONNECTBOT) ||
            isPackageInstalled(PKG_JUICESSH)

        return InstalledStatus(
            moonlightInstalled = resolvedInstalled,
            moonlightPackage = resolvedPackage,
            moonlightForks = listOf(singleMoonlightEntry),
            installedApps = installedApps,
            tailscaleInstalled = isPackageInstalled(PKG_TAILSCALE),
            wireguardInstalled = isPackageInstalled(PKG_WIREGUARD),
            termuxInstalled = anyTermuxInstalled,
            termuxApps = termuxApps,
            rdpInstalled = rdpInstalled,
            rdpPackage = rdpPkg,
            freeRdpInstalled = freeRdpInstalled,
            vncInstalled = vncInstalled,
            vncPackage = resolvedVncPkg,
            vncApps = vncApps,
            syncthingInstalled = syncthingInstalled,
            syncthingPackage = resolvedSyncPkg,
            sshAppInstalled = sshInstalled,
            sshPackage = resolvedSshPkg,
            chromeRemoteInstalled = isPackageInstalled(PKG_CHROME_REMOTE_DESKTOP),
            rustdeskInstalled = isPackageInstalled(PKG_RUSTDESK),
            nomachineInstalled = isPackageInstalled(PKG_NOMACHINE),
            steamLinkInstalled = isPackageInstalled(PKG_STEAM_LINK)
        )
    }

    private fun getAppLabel(packageName: String): String? {
        return runCatching {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun isPackageInstalled(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun launchPackageOrFallback(packageName: String, fallbackUrl: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        return openSafeUrl(fallbackUrl)
    }

    fun openSafeUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openRdpClient(host: String, preferFreeRdp: Boolean = true): Boolean {
        val clean = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        val orderedPkgs = if (preferFreeRdp) {
            listOf(PKG_AFREERDP, PKG_WINDOWS_APP, PKG_MICROSOFT_RD)
        } else {
            listOf(PKG_WINDOWS_APP, PKG_MICROSOFT_RD, PKG_AFREERDP)
        }
        if (clean.isNotBlank()) {
            val rdpIntent = Intent(Intent.ACTION_VIEW, Uri.parse("rdp://full%20address=s:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val targetPkg = orderedPkgs.firstOrNull { isPackageInstalled(it) }
                if (targetPkg != null) setPackage(targetPkg)
            }
            if (runCatching { context.startActivity(rdpIntent); true }.getOrDefault(false)) {
                return true
            }
            val genericIntent = Intent(Intent.ACTION_VIEW, Uri.parse("rdp://full%20address=s:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(genericIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        val installedPkg = orderedPkgs.firstOrNull { isPackageInstalled(it) }
        if (installedPkg != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(installedPkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
                    return true
                }
            }
        }
        return openSafeUrl(if (preferFreeRdp) URL_AFREERDP_REPO else URL_RDP_STORE)
    }

    fun openVncClient(host: String, port: Int = 5900, preferredPackage: String = ""): Boolean {
        val clean = host.trim().removePrefix("vnc://").removePrefix("http://").removePrefix("https://")
            .substringBefore('/').substringBefore(':')
        val parsedPort = host.trim().substringAfter(':', "").toIntOrNull() ?: port.coerceIn(1, 65535)
        val candidates = buildList {
            if (preferredPackage.isNotBlank()) add(preferredPackage.trim())
            add(PKG_AVNC)
            add(PKG_BVNC)
            add(PKG_BVNC_FREE)
            add(PKG_REALVNC)
            add(PKG_MULTIVNC)
        }.distinct()
        val installedPkg = candidates.firstOrNull { isPackageInstalled(it) }

        if (clean.isNotBlank()) {
            val uri = Uri.parse("vnc://$clean:$parsedPort")
            val targeted = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (installedPkg != null) setPackage(installedPkg)
            }
            if (runCatching { context.startActivity(targeted); true }.getOrDefault(false)) {
                return true
            }
            val generic = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(generic); true }.getOrDefault(false)) {
                return true
            }
        }
        if (installedPkg != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(installedPkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
                    return true
                }
            }
        }
        return openSafeUrl(URL_AVNC_FDROID)
    }

    fun openWireGuardApp(): Boolean =
        launchPackageOrFallback(PKG_WIREGUARD, URL_WIREGUARD_STORE)

    fun openSyncthingApp(preferredPackage: String = ""): Boolean {
        val candidates = buildList {
            if (preferredPackage.isNotBlank()) add(preferredPackage.trim())
            add(PKG_SYNCTHING_FORK)
            add(PKG_SYNCTHING)
        }.distinct()
        val installed = candidates.firstOrNull { isPackageInstalled(it) }
        if (installed != null) {
            return launchPackageOrFallback(installed, URL_SYNCTHING_FDROID)
        }
        return openSafeUrl(URL_SYNCTHING_FDROID)
    }

    fun openSshClient(host: String, port: Int = 22, username: String = ""): Boolean {
        val clean = host.trim().substringBefore('/')
        val userPrefix = if (username.isNotBlank()) "${username.trim()}@" else ""
        if (clean.isNotBlank()) {
            val sshUri = Uri.parse("ssh://$userPrefix$clean:${port.coerceIn(1, 65535)}")
            val intent = Intent(Intent.ACTION_VIEW, sshUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        val pkg = listOf(PKG_CONNECTBOT, PKG_TERMUX, PKG_JUICESSH).firstOrNull { isPackageInstalled(it) }
        if (pkg != null) {
            return launchPackageOrFallback(pkg, URL_CONNECTBOT_FDROID)
        }
        return openSafeUrl(URL_CONNECTBOT_FDROID)
    }

    fun openChromeRemoteDesktopAppOnly(): Boolean {
        if (!isPackageInstalled(PKG_CHROME_REMOTE_DESKTOP)) return false
        val launch = context.packageManager.getLaunchIntentForPackage(PKG_CHROME_REMOTE_DESKTOP)
            ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun openRustDesk(idOrHost: String = ""): Boolean {
        val target = idOrHost.trim().removePrefix("rustdesk://")
        val installed = isPackageInstalled(PKG_RUSTDESK)
        if (target.isNotBlank() && installed) {
            val deepLink = Intent(Intent.ACTION_VIEW, Uri.parse("rustdesk://$target")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(PKG_RUSTDESK)
            }
            if (runCatching { context.startActivity(deepLink); true }.getOrDefault(false)) {
                return true
            }
        }
        return launchPackageOrFallback(PKG_RUSTDESK, URL_RUSTDESK_RELEASES)
    }

    fun openNoMachine(): Boolean =
        launchPackageOrFallback(PKG_NOMACHINE, URL_NOMACHINE_STORE)

    fun openSteamLink(): Boolean =
        launchPackageOrFallback(PKG_STEAM_LINK, URL_STEAM_LINK_STORE)

    fun openTermux(packageName: String? = null): Boolean {
        val targetPkg = packageName?.trim().takeIf { !it.isNullOrBlank() }
        if (targetPkg != null && isPackageInstalled(targetPkg)) {
            return launchPackageOrFallback(targetPkg, URL_TERMUX_FDROID)
        }
        val fallbackInstalled = listOf(
            PKG_TERMUX,
            PKG_TERMUX_MONET,
            PKG_ZEROTERMUX,
            PKG_TERMUX_NIX,
            PKG_TERMUX_X11,
            PKG_TERMUX_WINDOW,
            PKG_TERMUX_NIGHTLY
        ).firstOrNull { isPackageInstalled(it) }
        return launchPackageOrFallback(fallbackInstalled ?: PKG_TERMUX, URL_TERMUX_FDROID)
    }

    companion object {
        const val PKG_MOONLIGHT = "com.limelight"
        const val PKG_TAILSCALE = "com.tailscale.ipn"
        const val PKG_WIREGUARD = "com.wireguard.android"
        const val PKG_TERMUX = "com.termux"
        const val PKG_TERMUX_MONET = "com.termux.monet"
        const val PKG_ZEROTERMUX = "com.zp.zerotermux"
        const val PKG_TERMUX_NIX = "com.termux.nix"
        const val PKG_TERMUX_X11 = "com.termux.x11"
        const val PKG_TERMUX_WINDOW = "com.termux.window"
        const val PKG_TERMUX_NIGHTLY = "com.termux.nightly"
        const val PKG_MICROSOFT_RD = "com.microsoft.rdc.androidx"
        const val PKG_WINDOWS_APP = "com.microsoft.windowsapp"
        const val PKG_AFREERDP = "com.freerdp.afreerdp"
        const val PKG_AVNC = "com.gaurav.avnc"
        const val PKG_BVNC = "com.iiordanov.bVNC"
        const val PKG_BVNC_FREE = "com.iiordanov.freebVNC"
        const val PKG_REALVNC = "com.realvnc.viewer.android"
        const val PKG_MULTIVNC = "com.coboltforge.dontmind.multivnc"
        const val PKG_SYNCTHING_FORK = "com.github.catfriend1.syncthingandroid"
        const val PKG_SYNCTHING = "com.nutomic.syncthingandroid"
        const val PKG_CONNECTBOT = "org.connectbot"
        const val PKG_JUICESSH = "com.sonelli.juicessh"
        const val PKG_CHROME_REMOTE_DESKTOP = "com.google.chromeremotedesktop"
        const val PKG_RUSTDESK = "com.carriez.flutter_hbb"
        const val PKG_NOMACHINE = "com.nomachine.nxplayer"
        const val PKG_STEAM_LINK = "com.valvesoftware.steamlink"
        const val PKG_STEAM_MOBILE = "com.valvesoftware.android.steam.community"

        const val URL_MOONLIGHT_STORE = "https://play.google.com/store/apps/details?id=com.limelight"
        const val URL_TAILSCALE_STORE = "https://play.google.com/store/apps/details?id=com.tailscale.ipn"
        const val URL_WIREGUARD_STORE = "https://play.google.com/store/apps/details?id=com.wireguard.android"
        const val URL_RDP_STORE = "https://play.google.com/store/apps/details?id=com.microsoft.rdc.androidx"
        const val URL_AFREERDP_REPO = "https://github.com/FreeRDP/FreeRDP"
        const val URL_AVNC_FDROID = "https://f-droid.org/packages/com.gaurav.avnc/"
        const val URL_SYNCTHING_FDROID = "https://f-droid.org/packages/com.github.catfriend1.syncthingandroid/"
        const val URL_CONNECTBOT_FDROID = "https://f-droid.org/packages/org.connectbot/"
        const val URL_CHROME_REMOTE_STORE = "https://play.google.com/store/apps/details?id=com.google.chromeremotedesktop"
        const val URL_CHROME_REMOTE_WEB = "https://remotedesktop.google.com/access"
        const val URL_SUNSHINE_DOCS = "https://docs.lizardbyte.dev/projects/sunshine"
        const val URL_RUSTDESK_RELEASES = "https://github.com/rustdesk/rustdesk/releases"
        const val URL_NOMACHINE_STORE = "https://play.google.com/store/apps/details?id=com.nomachine.nxplayer"
        const val URL_STEAM_LINK_STORE = "https://play.google.com/store/apps/details?id=com.valvesoftware.steamlink"
        const val URL_TERMUX_FDROID = "https://f-droid.org/packages/com.termux/"
    }
}
