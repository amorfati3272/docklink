package com.example.core.integrations

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * Integrates DockLink with installed streaming & mesh networking companions:
 * Moonlight (com.limelight / com.limelight.noir), Sunshine Web UI, Tailscale (com.tailscale.ipn),
 * and custom user shortcuts — using Play-compliant <queries> declarations.
 */
class EcosystemLauncher(private val context: Context) {

    data class InstalledStatus(
        val moonlightInstalled: Boolean,
        val moonlightPackage: String,
        val tailscaleInstalled: Boolean,
        val termuxInstalled: Boolean
    )

    fun queryInstalledStatus(): InstalledStatus {
        val moonlightPkg = when {
            isPackageInstalled(PKG_MOONLIGHT) -> PKG_MOONLIGHT
            isPackageInstalled(PKG_MOONLIGHT_NOIR) -> PKG_MOONLIGHT_NOIR
            else -> PKG_MOONLIGHT
        }
        return InstalledStatus(
            moonlightInstalled = isPackageInstalled(PKG_MOONLIGHT) || isPackageInstalled(PKG_MOONLIGHT_NOIR),
            moonlightPackage = moonlightPkg,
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
        const val PKG_MOONLIGHT_NOIR = "com.limelight.noir"
        const val PKG_TAILSCALE = "com.tailscale.ipn"
        const val PKG_TERMUX = "com.termux"

        const val URL_MOONLIGHT_STORE = "https://play.google.com/store/apps/details?id=com.limelight"
        const val URL_TAILSCALE_STORE = "https://play.google.com/store/apps/details?id=com.tailscale.ipn"
        const val URL_SUNSHINE_DOCS = "https://docs.lizardbyte.dev/projects/sunshine"
    }
}
