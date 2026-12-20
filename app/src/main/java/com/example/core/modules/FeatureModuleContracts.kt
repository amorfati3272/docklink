package com.example.core.modules

/**
 * Dynamic Feature Module identifiers and contracts shared between `:app` and the on-demand
 * `:feature_moonlight` and `:feature_tailnet` dynamic feature splits.
 */
object DynamicModuleIds {
    const val FEATURE_MOONLIGHT = "feature_moonlight"
    const val FEATURE_TAILNET = "feature_tailnet"

    const val MOONLIGHT_PROVIDER_CLASS =
        "com.example.feature.moonlight.MoonlightDynamicProvider"
    const val TAILNET_PROVIDER_CLASS =
        "com.example.feature.tailnet.TailnetDynamicProvider"
}

/**
 * Capability contract implemented by `:feature_moonlight` when installed via Play Feature
 * Delivery or GitHub Split APK.
 */
interface MoonlightModuleContract {
    val moduleVersion: String
    val hasNativeMoonlightCore: Boolean
    val supportedFeatures: List<String>
}

/**
 * Capability contract implemented by `:feature_tailnet` when installed via Play Feature
 * Delivery or GitHub Split APK.
 */
interface TailnetModuleContract {
    val moduleVersion: String
    val hasNativeTsnetCore: Boolean
    val defaultLocalProxyPort: Int
}
