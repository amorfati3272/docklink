package com.example.core.modules

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ClientRoutingPreference(val id: String, val label: String) {
    AUTO_PREFER_APP("auto", "Auto"),
    EMBEDDED("embedded", "Built-in"),
    EXTERNAL_APP("app", "App");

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
    val isReady: Boolean get() = isSplitInstalled && isEmbeddedEnabled
}

data class FeatureModulesState(
    val moonlight: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_MOONLIGHT),
    val vnc: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_VNC),
    val freerdp: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_FREERDP),
    val tailnet: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_TAILNET),
    val wireguard: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_WIREGUARD),
    val syncthing: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_SYNCTHING),
    val remoteTools: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_REMOTE_TOOLS),
    val extraRemote: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_EXTRA_REMOTE)
) {
    fun readyCount(): Int = all().count { it.isReady }
    fun totalCount(): Int = all().size
    fun all(): List<ModuleInstallState> = listOf(moonlight, vnc, freerdp, tailnet, wireguard, syncthing, remoteTools, extraRemote)
    fun byId(moduleId: String): ModuleInstallState = when (moduleId) {
        DynamicModuleIds.FEATURE_MOONLIGHT -> moonlight
        DynamicModuleIds.FEATURE_VNC -> vnc
        DynamicModuleIds.FEATURE_FREERDP -> freerdp
        DynamicModuleIds.FEATURE_TAILNET -> tailnet
        DynamicModuleIds.FEATURE_WIREGUARD -> wireguard
        DynamicModuleIds.FEATURE_SYNCTHING -> syncthing
        DynamicModuleIds.FEATURE_REMOTE_TOOLS -> remoteTools
        DynamicModuleIds.FEATURE_EXTRA_REMOTE -> extraRemote
        else -> ModuleInstallState(moduleId, isSplitInstalled = false, isEmbeddedEnabled = false)
    }
}

internal fun tryLoadBundledLibrary(libName: String, classLoader: ClassLoader?): Boolean {
    if (classLoader is dalvik.system.BaseDexClassLoader) {
        val found = runCatching { classLoader.findLibrary(libName) != null }.getOrDefault(false)
        if (!found) return false
    }
    return runCatching {
        System.loadLibrary(libName)
        true
    }.getOrDefault(false)
}

private class EmbeddedMoonlightProvider(classLoader: ClassLoader?) : MoonlightModuleContract {
    override val moduleVersion: String = "1.0.0-vplus"

    override val hasNativeMoonlightCore: Boolean =
        tryLoadBundledLibrary("moonlight-core", classLoader)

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

private class EmbeddedTailnetProvider(classLoader: ClassLoader?) : TailnetModuleContract {
    override val moduleVersion: String = "1.0.0-tsnet"

    override val hasNativeTsnetCore: Boolean =
        tryLoadBundledLibrary("tailscale", classLoader)

    override val defaultLocalProxyPort: Int = 1055
}

/**
 * Manages all bundled embedded engines inside `:app` so every embedded option
 * (Moonlight, VNC, FreeRDP, Tailnet, WireGuard, Syncthing, SSH/SFTP/FTP/WebDAV)
 * can be independently enabled or disabled by the user.
 */
class FeatureModuleManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("docklink_feature_modules", Context.MODE_PRIVATE)

    private val moonlightContract: MoonlightModuleContract by lazy { EmbeddedMoonlightProvider(context.classLoader) }
    private val tailnetContract: TailnetModuleContract by lazy { EmbeddedTailnetProvider(context.classLoader) }
    private val freeRdpNativeCoreAvailable: Boolean by lazy {
        runCatching {
            val cls = Class.forName("com.freerdp.freerdpcore.services.LibFreeRDP")
            (cls.getMethod("isNativeAvailable").invoke(null) as? Boolean) ?: false
        }.getOrElse {
            tryLoadBundledLibrary("freerdp-android", context.classLoader)
        }
    }

    private val _state = MutableStateFlow(FeatureModulesState())
    val state: StateFlow<FeatureModulesState> = _state.asStateFlow()

    init {
        refreshInstalledStates()
    }

    fun refreshInstalledStates() {
        _state.value = FeatureModulesState(
            moonlight = probeModule(DynamicModuleIds.FEATURE_MOONLIGHT),
            vnc = probeModule(DynamicModuleIds.FEATURE_VNC),
            freerdp = probeModule(DynamicModuleIds.FEATURE_FREERDP),
            tailnet = probeModule(DynamicModuleIds.FEATURE_TAILNET),
            wireguard = probeModule(DynamicModuleIds.FEATURE_WIREGUARD),
            syncthing = probeModule(DynamicModuleIds.FEATURE_SYNCTHING),
            remoteTools = probeModule(DynamicModuleIds.FEATURE_REMOTE_TOOLS),
            extraRemote = probeModule(DynamicModuleIds.FEATURE_EXTRA_REMOTE)
        )
    }

    fun installModule(
        moduleId: String,
        onResult: (installed: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        setEmbeddedEnabledFlag(moduleId, true)
        refreshInstalledStates()
        onResult(true, "${friendlyName(moduleId)} built-in engine enabled")
    }

    fun setModuleEnabled(
        moduleId: String,
        enabled: Boolean,
        onResult: (enabled: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        setEmbeddedEnabledFlag(moduleId, enabled)
        refreshInstalledStates()
        val label = friendlyName(moduleId)
        val msg = if (enabled) "$label enabled" else "$label disabled (re-enable anytime in Hub → Add-ons)"
        onResult(enabled, msg)
    }

    fun setAllModulesEnabled(
        enabled: Boolean,
        onResult: (String) -> Unit = {}
    ) {
        val editor = prefs.edit()
        DynamicModuleIds.ALL.forEach { editor.putBoolean("embedded_enabled_$it", enabled) }
        editor.apply()
        refreshInstalledStates()
        onResult(if (enabled) "All embedded engines enabled" else "All embedded engines disabled")
    }

    fun resolveMoonlightContract(): MoonlightModuleContract = moonlightContract

    fun resolveTailnetContract(): TailnetModuleContract = tailnetContract

    private fun probeModule(moduleId: String): ModuleInstallState {
        val enabled = isEmbeddedEnabledFlag(moduleId)
        val hasNative = when (moduleId) {
            DynamicModuleIds.FEATURE_MOONLIGHT -> moonlightContract.hasNativeMoonlightCore
            DynamicModuleIds.FEATURE_FREERDP -> freeRdpNativeCoreAvailable
            DynamicModuleIds.FEATURE_TAILNET -> tailnetContract.hasNativeTsnetCore
            else -> false
        }
        val status = when {
            enabled && hasNative -> "Built-in + native core"
            enabled && moduleId == DynamicModuleIds.FEATURE_FREERDP -> "X.224 probe · External RDP App"
            enabled -> "Built-in · Ready"
            else -> "Disabled (tap Enable)"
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

    private fun isEmbeddedEnabledFlag(moduleId: String): Boolean {
        return prefs.getBoolean("embedded_enabled_$moduleId", true)
    }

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
                DynamicModuleIds.FEATURE_VNC -> state.copy(vnc = transform(state.vnc))
                DynamicModuleIds.FEATURE_FREERDP -> state.copy(freerdp = transform(state.freerdp))
                DynamicModuleIds.FEATURE_TAILNET -> state.copy(tailnet = transform(state.tailnet))
                DynamicModuleIds.FEATURE_WIREGUARD -> state.copy(wireguard = transform(state.wireguard))
                DynamicModuleIds.FEATURE_SYNCTHING -> state.copy(syncthing = transform(state.syncthing))
                DynamicModuleIds.FEATURE_REMOTE_TOOLS -> state.copy(remoteTools = transform(state.remoteTools))
                DynamicModuleIds.FEATURE_EXTRA_REMOTE -> state.copy(extraRemote = transform(state.extraRemote))
                else -> state
            }
        }
    }

    private fun friendlyName(moduleId: String): String = when (moduleId) {
        DynamicModuleIds.FEATURE_MOONLIGHT -> "Embedded Moonlight"
        DynamicModuleIds.FEATURE_VNC -> "Embedded VNC"
        DynamicModuleIds.FEATURE_FREERDP -> "Embedded FreeRDP"
        DynamicModuleIds.FEATURE_TAILNET -> "Embedded Tailnet"
        DynamicModuleIds.FEATURE_WIREGUARD -> "Embedded WireGuard"
        DynamicModuleIds.FEATURE_SYNCTHING -> "Embedded Syncthing"
        DynamicModuleIds.FEATURE_REMOTE_TOOLS -> "Remote Tools (SSH/SFTP/FTP/WebDAV)"
        DynamicModuleIds.FEATURE_EXTRA_REMOTE -> "Extra Remote Protocols"
        else -> moduleId
    }

    fun close() = Unit
}
