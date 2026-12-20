package com.example.core.modules

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ClientRoutingPreference(val id: String, val label: String) {
    AUTO_PREFER_APP("auto", "Auto (App)"),
    EMBEDDED("embedded", "Embedded"),
    EXTERNAL_APP("app", "External");

    companion object {
        fun fromId(id: String?): ClientRoutingPreference =
            entries.firstOrNull { it.id == id } ?: AUTO_PREFER_APP
    }
}

data class ModuleInstallState(
    val moduleId: String,
    val isSplitInstalled: Boolean = true,
    val isEmbeddedEnabled: Boolean = true,
    val isInstalling: Boolean = false,
    val downloadProgress: Float = 1f,
    val hasNativeCore: Boolean = false,
    val statusDetail: String = "Built-in · Ready",
    val error: String? = null
) {
    val isReady: Boolean get() = isSplitInstalled || isEmbeddedEnabled
}

data class FeatureModulesState(
    val moonlight: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_MOONLIGHT),
    val tailnet: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_TAILNET)
)

/**
 * Embedded provider contract for the built-in Moonlight client.
 * Previously lived in the `:feature_moonlight` dynamic feature module.
 */
private class EmbeddedMoonlightProvider : MoonlightModuleContract {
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

/**
 * Embedded provider contract for the built-in Tailnet engine.
 * Previously lived in the `:feature_tailnet` dynamic feature module.
 */
private class EmbeddedTailnetProvider : TailnetModuleContract {
    override val moduleVersion: String = "1.0.0-tsnet"

    override val hasNativeTsnetCore: Boolean = runCatching {
        System.loadLibrary("tailscale")
        true
    }.getOrDefault(false)

    override val defaultLocalProxyPort: Int = 1055
}

/**
 * Manages the built-in Moonlight and Embedded Tailnet engines directly inside `:app`
 * (no Play Feature Delivery / dynamic split installation required).
 */
class FeatureModuleManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("docklink_feature_modules", Context.MODE_PRIVATE)

    private val moonlightContract: MoonlightModuleContract by lazy { EmbeddedMoonlightProvider() }
    private val tailnetContract: TailnetModuleContract by lazy { EmbeddedTailnetProvider() }

    private val _state = MutableStateFlow(FeatureModulesState())
    val state: StateFlow<FeatureModulesState> = _state.asStateFlow()

    init {
        refreshInstalledStates()
    }

    fun refreshInstalledStates() {
        _state.value = FeatureModulesState(
            moonlight = probeModule(DynamicModuleIds.FEATURE_MOONLIGHT),
            tailnet = probeModule(DynamicModuleIds.FEATURE_TAILNET)
        )
    }

    fun installModule(
        moduleId: String,
        onResult: (installed: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        setEmbeddedEnabledFlag(moduleId, true)
        refreshInstalledStates()
        onResult(true, "${friendlyName(moduleId)} built-in engine ready")
    }

    fun uninstallModule(
        moduleId: String,
        onResult: (String) -> Unit = {}
    ) {
        setEmbeddedEnabledFlag(moduleId, false)
        refreshInstalledStates()
        onResult("${friendlyName(moduleId)} embedded engine disabled")
    }

    fun resolveMoonlightContract(): MoonlightModuleContract = moonlightContract

    fun resolveTailnetContract(): TailnetModuleContract = tailnetContract

    private fun probeModule(moduleId: String): ModuleInstallState {
        val enabled = isEmbeddedEnabledFlag(moduleId)
        val hasNative = when (moduleId) {
            DynamicModuleIds.FEATURE_MOONLIGHT -> moonlightContract.hasNativeMoonlightCore
            DynamicModuleIds.FEATURE_TAILNET -> tailnetContract.hasNativeTsnetCore
            else -> false
        }
        val status = when {
            enabled && hasNative -> "Built-in + native core"
            enabled -> "Built-in · Ready"
            else -> "Disabled (tap to enable)"
        }
        return ModuleInstallState(
            moduleId = moduleId,
            isSplitInstalled = enabled,
            isEmbeddedEnabled = enabled,
            downloadProgress = if (enabled) 1f else 0f,
            hasNativeCore = hasNative,
            statusDetail = status
        )
    }

    private fun isEmbeddedEnabledFlag(moduleId: String): Boolean =
        prefs.getBoolean("embedded_enabled_$moduleId", true)

    private fun setEmbeddedEnabledFlag(moduleId: String, enabled: Boolean) {
        prefs.edit().putBoolean("embedded_enabled_$moduleId", enabled).apply()
    }

    private fun updateModule(
        moduleId: String,
        transform: (ModuleInstallState) -> ModuleInstallState
    ) {
        _state.update { state ->
            when (moduleId) {
                DynamicModuleIds.FEATURE_MOONLIGHT -> state.copy(moonlight = transform(state.moonlight))
                DynamicModuleIds.FEATURE_TAILNET -> state.copy(tailnet = transform(state.tailnet))
                else -> state
            }
        }
    }

    private fun friendlyName(moduleId: String): String = when (moduleId) {
        DynamicModuleIds.FEATURE_MOONLIGHT -> "Moonlight"
        DynamicModuleIds.FEATURE_TAILNET -> "Embedded Tailnet"
        else -> moduleId
    }

    fun close() = Unit
}
