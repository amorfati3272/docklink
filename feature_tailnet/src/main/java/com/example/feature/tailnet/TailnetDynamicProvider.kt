package com.example.feature.tailnet

import androidx.annotation.Keep
import com.example.core.modules.TailnetModuleContract

/**
 * Dynamic Feature entry point for `:feature_tailnet`.
 * Loaded dynamically via SplitCompat/ClassLoader once installed via Play Feature Delivery
 * or GitHub Feature Split APK (`MODE_INHERIT_EXISTING`).
 */
@Keep
class TailnetDynamicProvider : TailnetModuleContract {
    override val moduleVersion: String = "1.0.0-tsnet"

    override val hasNativeTsnetCore: Boolean = runCatching {
        val loader = TailnetDynamicProvider::class.java.classLoader
        if (loader is dalvik.system.BaseDexClassLoader && loader.findLibrary("tailscale") == null) {
            return@runCatching false
        }
        System.loadLibrary("tailscale")
        true
    }.getOrDefault(false)

    override val defaultLocalProxyPort: Int = 1055
}
