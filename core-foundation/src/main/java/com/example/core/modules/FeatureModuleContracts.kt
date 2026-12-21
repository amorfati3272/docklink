package com.example.core.modules

/**
 * Embedded feature module identifiers and contracts inside `:app`.
 * Every embedded module can be independently enabled or disabled in Hub → Add-ons.
 */
object DynamicModuleIds {
    const val FEATURE_MOONLIGHT = "feature_moonlight"
    const val FEATURE_VNC = "feature_vnc"
    const val FEATURE_FREERDP = "feature_freerdp"
    const val FEATURE_TAILNET = "feature_tailnet"
    const val FEATURE_WIREGUARD = "feature_wireguard"
    const val FEATURE_SYNCTHING = "feature_syncthing"
    const val FEATURE_REMOTE_TOOLS = "feature_remote_tools"
    const val FEATURE_EXTRA_REMOTE = "feature_extra_remote"

    const val MOONLIGHT_PROVIDER_CLASS =
        "com.example.feature.moonlight.MoonlightDynamicProvider"
    const val TAILNET_PROVIDER_CLASS =
        "com.example.feature.tailnet.TailnetDynamicProvider"

    val ALL: List<String> = listOf(
        FEATURE_MOONLIGHT,
        FEATURE_VNC,
        FEATURE_FREERDP,
        FEATURE_TAILNET,
        FEATURE_WIREGUARD,
        FEATURE_SYNCTHING,
        FEATURE_REMOTE_TOOLS,
        FEATURE_EXTRA_REMOTE
    )
}

interface MoonlightModuleContract {
    val moduleVersion: String
    val hasNativeMoonlightCore: Boolean
    val supportedFeatures: List<String>
}

interface TailnetModuleContract {
    val moduleVersion: String
    val hasNativeTsnetCore: Boolean
    val defaultLocalProxyPort: Int
}
