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
        val termuxInstalled: Boolean,
        val rdpInstalled: Boolean = false,
        val rdpPackage: String = PKG_WINDOWS_APP,
        val chromeRemoteInstalled: Boolean = false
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

        // Also check official Moonlight explicitly if visible via <package> query
        if (!byPackage.containsKey(PKG_MOONLIGHT) && isPackageInstalled(PKG_MOONLIGHT)) {
            byPackage[PKG_MOONLIGHT] = InstalledAppOption(
                packageName = PKG_MOONLIGHT,
                appName = getAppLabel(PKG_MOONLIGHT) ?: "Moonlight",
                isLimelightPrefix = true
            )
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

    fun queryInstalledStatus(preferredMoonlightPackage: String = ""): InstalledStatus {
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

        val rdpPkg = when {
            isPackageInstalled(PKG_WINDOWS_APP) -> PKG_WINDOWS_APP
            isPackageInstalled(PKG_MICROSOFT_RD) -> PKG_MICROSOFT_RD
            else -> PKG_MICROSOFT_RD
        }
        val rdpInstalled = isPackageInstalled(PKG_WINDOWS_APP) || isPackageInstalled(PKG_MICROSOFT_RD)

        return InstalledStatus(
            moonlightInstalled = resolvedInstalled,
            moonlightPackage = resolvedPackage,
            moonlightForks = listOf(singleMoonlightEntry),
            installedApps = installedApps,
            tailscaleInstalled = isPackageInstalled(PKG_TAILSCALE),
            termuxInstalled = isPackageInstalled(PKG_TERMUX),
            rdpInstalled = rdpInstalled,
            rdpPackage = rdpPkg,
            chromeRemoteInstalled = isPackageInstalled(PKG_CHROME_REMOTE_DESKTOP)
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

    fun openRdpClient(host: String): Boolean {
        val clean = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (clean.isNotBlank()) {
            val rdpIntent = Intent(Intent.ACTION_VIEW, Uri.parse("rdp://full%20address=s:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(rdpIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        val installedPkg = when {
            isPackageInstalled(PKG_WINDOWS_APP) -> PKG_WINDOWS_APP
            isPackageInstalled(PKG_MICROSOFT_RD) -> PKG_MICROSOFT_RD
            else -> null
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
        return openSafeUrl(URL_RDP_STORE)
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

    companion object {
        const val PKG_MOONLIGHT = "com.limelight"
        const val PKG_TAILSCALE = "com.tailscale.ipn"
        const val PKG_TERMUX = "com.termux"
        const val PKG_MICROSOFT_RD = "com.microsoft.rdc.androidx"
        const val PKG_WINDOWS_APP = "com.microsoft.windowsapp"
        const val PKG_CHROME_REMOTE_DESKTOP = "com.google.chromeremotedesktop"

        const val URL_MOONLIGHT_STORE = "https://play.google.com/store/apps/details?id=com.limelight"
        const val URL_TAILSCALE_STORE = "https://play.google.com/store/apps/details?id=com.tailscale.ipn"
        const val URL_RDP_STORE = "https://play.google.com/store/apps/details?id=com.microsoft.rdc.androidx"
        const val URL_CHROME_REMOTE_STORE = "https://play.google.com/store/apps/details?id=com.google.chromeremotedesktop"
        const val URL_CHROME_REMOTE_WEB = "https://remotedesktop.google.com/access"
        const val URL_SUNSHINE_DOCS = "https://docs.lizardbyte.dev/projects/sunshine"
    }
}
