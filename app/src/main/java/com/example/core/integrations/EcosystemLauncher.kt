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

    data class InstalledStatus(
        val moonlightInstalled: Boolean,
        val moonlightPackage: String,
        val moonlightForks: List<MoonlightFork>,
        val tailscaleInstalled: Boolean,
        val termuxInstalled: Boolean
    )

    fun queryInstalledStatus(preferredMoonlightPackage: String = ""): InstalledStatus {
        val knownForks = KNOWN_MOONLIGHT_FORKS.map { (id, name, pkg) ->
            MoonlightFork(
                id = id,
                name = name,
                packageName = pkg,
                isInstalled = isPackageInstalled(pkg)
            )
        }.toMutableList()

        val cleanCustom = preferredMoonlightPackage.trim()
        if (cleanCustom.isNotBlank() && knownForks.none { it.packageName == cleanCustom }) {
            knownForks.add(
                0,
                MoonlightFork(
                    id = "custom",
                    name = "Custom Fork",
                    packageName = cleanCustom,
                    isInstalled = isPackageInstalled(cleanCustom)
                )
            )
        }

        val resolvedPackage = when {
            cleanCustom.isNotBlank() && isPackageInstalled(cleanCustom) -> cleanCustom
            else -> knownForks.firstOrNull { it.isInstalled }?.packageName
                ?: cleanCustom.ifBlank { PKG_MOONLIGHT }
        }

        return InstalledStatus(
            moonlightInstalled = knownForks.any { it.isInstalled },
            moonlightPackage = resolvedPackage,
            moonlightForks = knownForks,
            tailscaleInstalled = isPackageInstalled(PKG_TAILSCALE),
            termuxInstalled = isPackageInstalled(PKG_TERMUX)
        )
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

    companion object {
        const val PKG_MOONLIGHT = "com.limelight"
        const val PKG_MOONLIGHT_VPLUS = "com.limelight.vplus"
        const val PKG_MOONLIGHT_VPLUSR = "com.limelight.vplusr"
        const val PKG_MOONLIGHT_NOIR = "com.limelight.noir"
        const val PKG_MOONLIGHT_NOIR_DEBUG = "com.limelight.noirdebug"
        const val PKG_MOONLIGHT_ZWM = "com.limelight.zwm"
        const val PKG_MOONLIGHT_TCL = "com.limelight.tcl"
        const val PKG_MOONLIGHT_ROOT = "com.limelight.root"
        const val PKG_MOONLIGHT_DEBUG = "com.limelight.debug"
        const val PKG_TAILSCALE = "com.tailscale.ipn"
        const val PKG_TERMUX = "com.termux"

        val KNOWN_MOONLIGHT_FORKS: List<Triple<String, String, String>> = listOf(
            Triple("vplus", "Moonlight V+", PKG_MOONLIGHT_VPLUS),
            Triple("vplusr", "Moonlight V+ (R)", PKG_MOONLIGHT_VPLUSR),
            Triple("artemis", "Artemis (Noir)", PKG_MOONLIGHT_NOIR),
            Triple("artemis_dbg", "Artemis Debug", PKG_MOONLIGHT_NOIR_DEBUG),
            Triple("official", "Moonlight Official", PKG_MOONLIGHT),
            Triple("zwm", "Moonlight ZWM", PKG_MOONLIGHT_ZWM),
            Triple("tcl", "Moonlight TV/TCL", PKG_MOONLIGHT_TCL),
            Triple("root", "Moonlight Root", PKG_MOONLIGHT_ROOT),
            Triple("debug", "Moonlight Debug", PKG_MOONLIGHT_DEBUG)
        )

        const val URL_MOONLIGHT_STORE = "https://play.google.com/store/apps/details?id=com.limelight"
        const val URL_TAILSCALE_STORE = "https://play.google.com/store/apps/details?id=com.tailscale.ipn"
        const val URL_SUNSHINE_DOCS = "https://docs.lizardbyte.dev/projects/sunshine"
    }
}
