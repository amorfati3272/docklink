package com.example.feature.moonlight

import androidx.annotation.Keep
import com.example.core.modules.MoonlightModuleContract

/**
 * Dynamic Feature entry point for `:feature_moonlight`.
 * Loaded dynamically via SplitCompat/ClassLoader once installed via Play Feature Delivery
 * or GitHub Feature Split APK (`MODE_INHERIT_EXISTING`).
 */
@Keep
class MoonlightDynamicProvider : MoonlightModuleContract {
    override val moduleVersion: String = "1.0.0-vplus"

    override val hasNativeMoonlightCore: Boolean = runCatching {
        System.loadLibrary("moonlight-core")
        true
    }.getOrDefault(false)

    override val supportedFeatures: List<String> = listOf(
        "background_play",
        "adaptive_bitrate",
        "frame_pacing",
        "hdr_10bit",
        "virtual_display",
        "surround_audio",
        "stats_overlay",
        "multi_touch_input"
    )
}
