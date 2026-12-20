package com.example.core.modules

import android.content.Context
import android.os.Build
import com.google.android.play.core.splitcompat.SplitCompat
import com.google.android.play.core.splitinstall.SplitInstallManager
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory
import com.google.android.play.core.splitinstall.SplitInstallRequest
import com.google.android.play.core.splitinstall.SplitInstallStateUpdatedListener
import com.google.android.play.core.splitinstall.model.SplitInstallErrorCode
import com.google.android.play.core.splitinstall.model.SplitInstallSessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ClientRoutingPreference(val id: String, val label: String) {
    AUTO_PREFER_APP("auto", "Auto (App)"),
    EMBEDDED("embedded", "Embedded"),
    EXTERNAL_APP("app", "App Only");

    companion object {
        fun fromId(id: String?): ClientRoutingPreference =
            entries.firstOrNull { it.id == id } ?: AUTO_PREFER_APP
    }
}

data class ModuleInstallState(
    val moduleId: String,
    val isSplitInstalled: Boolean = false,
    val isEmbeddedEnabled: Boolean = false,
    val isInstalling: Boolean = false,
    val downloadProgress: Float = 0f,
    val hasNativeCore: Boolean = false,
    val statusDetail: String = "Not installed",
    val error: String? = null
) {
    val isReady: Boolean get() = isSplitInstalled || isEmbeddedEnabled
}

data class FeatureModulesState(
    val moonlight: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_MOONLIGHT),
    val tailnet: ModuleInstallState = ModuleInstallState(DynamicModuleIds.FEATURE_TAILNET)
)

/**
 * Play-compliant Dynamic Feature Module manager powered by Play Feature Delivery (`SplitInstallManager`)
 * with automatic detection of fused / GitHub Feature Split APKs (`MODE_INHERIT_EXISTING`) and
 * pure-Kotlin embedded fallback when Play delivery is unavailable (e.g., sideloaded or local builds).
 */
class FeatureModuleManager(private val context: Context) {

    private val splitInstallManager: SplitInstallManager =
        SplitInstallManagerFactory.create(context.applicationContext)

    private val prefs = context.getSharedPreferences("docklink_feature_modules", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(FeatureModulesState())
    val state: StateFlow<FeatureModulesState> = _state.asStateFlow()

    private val activeSessionModule = mutableMapOf<Int, String>()

    private val listener = SplitInstallStateUpdatedListener { session ->
        val moduleId = activeSessionModule[session.sessionId()]
            ?: session.moduleNames().firstOrNull()
            ?: return@SplitInstallStateUpdatedListener

        when (session.status()) {
            SplitInstallSessionStatus.PENDING -> {
                updateModule(moduleId) {
                    it.copy(
                        isInstalling = true,
                        downloadProgress = 0.05f,
                        statusDetail = "Preparing module…",
                        error = null
                    )
                }
            }
            SplitInstallSessionStatus.DOWNLOADING -> {
                val total = session.totalBytesToDownload().coerceAtLeast(1L)
                val downloaded = session.bytesDownloaded().coerceAtLeast(0L)
                val pct = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                updateModule(moduleId) {
                    it.copy(
                        isInstalling = true,
                        downloadProgress = pct,
                        statusDetail = "Downloading ${(pct * 100).toInt()}%",
                        error = null
                    )
                }
            }
            SplitInstallSessionStatus.INSTALLING -> {
                updateModule(moduleId) {
                    it.copy(
                        isInstalling = true,
                        downloadProgress = 0.95f,
                        statusDetail = "Installing split module…",
                        error = null
                    )
                }
            }
            SplitInstallSessionStatus.INSTALLED -> {
                runCatching { SplitCompat.install(context.applicationContext) }
                setEmbeddedEnabledFlag(moduleId, true)
                activeSessionModule.remove(session.sessionId())
                refreshInstalledStates()
            }
            SplitInstallSessionStatus.CANCELED -> {
                activeSessionModule.remove(session.sessionId())
                updateModule(moduleId) {
                    it.copy(
                        isInstalling = false,
                        downloadProgress = 0f,
                        statusDetail = if (it.isReady) "Ready" else "Install canceled"
                    )
                }
            }
            SplitInstallSessionStatus.FAILED -> {
                activeSessionModule.remove(session.sessionId())
                handleSplitInstallUnavailableOrFailed(moduleId, session.errorCode())
            }
            else -> Unit
        }
    }

    init {
        runCatching { splitInstallManager.registerListener(listener) }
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
        val current = probeModule(moduleId)
        if (current.isSplitInstalled) {
            setEmbeddedEnabledFlag(moduleId, true)
            refreshInstalledStates()
            onResult(true, "${friendlyName(moduleId)} module already installed")
            return
        }

        updateModule(moduleId) {
            it.copy(
                isInstalling = true,
                downloadProgress = 0.1f,
                statusDetail = "Requesting Play Feature Delivery…",
                error = null
            )
        }

        val request = SplitInstallRequest.newBuilder()
            .addModule(moduleId)
            .build()

        splitInstallManager.startInstall(request)
            .addOnSuccessListener { sessionId ->
                if (sessionId == 0) {
                    // Already installed locally
                    setEmbeddedEnabledFlag(moduleId, true)
                    refreshInstalledStates()
                    onResult(true, "${friendlyName(moduleId)} module ready")
                } else {
                    activeSessionModule[sessionId] = moduleId
                }
            }
            .addOnFailureListener { exc ->
                val msg = activatePureKotlinFallback(moduleId, exc.message)
                onResult(true, msg)
            }
    }

    fun uninstallModule(
        moduleId: String,
        onResult: (String) -> Unit = {}
    ) {
        setEmbeddedEnabledFlag(moduleId, false)
        runCatching { splitInstallManager.deferredUninstall(listOf(moduleId)) }
        refreshInstalledStates()
        onResult("${friendlyName(moduleId)} embedded module disabled")
    }

    fun resolveMoonlightContract(): MoonlightModuleContract? = runCatching {
        val cls = Class.forName(DynamicModuleIds.MOONLIGHT_PROVIDER_CLASS)
        cls.getDeclaredConstructor().newInstance() as? MoonlightModuleContract
    }.getOrNull()

    fun resolveTailnetContract(): TailnetModuleContract? = runCatching {
        val cls = Class.forName(DynamicModuleIds.TAILNET_PROVIDER_CLASS)
        cls.getDeclaredConstructor().newInstance() as? TailnetModuleContract
    }.getOrNull()

    private fun handleSplitInstallUnavailableOrFailed(moduleId: String, errorCode: Int) {
        when (errorCode) {
            SplitInstallErrorCode.API_NOT_AVAILABLE,
            SplitInstallErrorCode.MODULE_UNAVAILABLE,
            SplitInstallErrorCode.APP_NOT_OWNED,
            SplitInstallErrorCode.SERVICE_DIED,
            SplitInstallErrorCode.INCOMPATIBLE_WITH_EXISTING_SESSION -> {
                activatePureKotlinFallback(moduleId, "Play delivery code $errorCode")
            }
            else -> {
                updateModule(moduleId) {
                    it.copy(
                        isInstalling = false,
                        downloadProgress = 0f,
                        statusDetail = "Install failed (code $errorCode)",
                        error = "Play Feature Delivery error $errorCode"
                    )
                }
            }
        }
    }

    /**
     * On sideloaded/debug/emulator builds where Play Store delivery is unavailable,
     * activates the built-in Kotlin engine cleanly so the feature works right away.
     */
    private fun activatePureKotlinFallback(moduleId: String, reason: String?): String {
        setEmbeddedEnabledFlag(moduleId, true)
        val updated = probeModule(moduleId).copy(
            isInstalling = false,
            downloadProgress = 1f,
            statusDetail = "Embedded Kotlin engine active",
            error = null
        )
        updateModule(moduleId) { updated }
        return "${friendlyName(moduleId)} embedded engine activated"
    }

    private fun probeModule(moduleId: String): ModuleInstallState {
        val splitInstalled = isSplitPresent(moduleId)
        val embeddedFlag = isEmbeddedEnabledFlag(moduleId)
        val hasNative = when (moduleId) {
            DynamicModuleIds.FEATURE_MOONLIGHT -> resolveMoonlightContract()?.hasNativeMoonlightCore == true
            DynamicModuleIds.FEATURE_TAILNET -> resolveTailnetContract()?.hasNativeTsnetCore == true
            else -> false
        }
        val status = when {
            splitInstalled && hasNative -> "Dynamic split + native core"
            splitInstalled -> "Dynamic split installed"
            embeddedFlag -> "Embedded engine ready"
            else -> "Optional module not installed"
        }
        return ModuleInstallState(
            moduleId = moduleId,
            isSplitInstalled = splitInstalled,
            isEmbeddedEnabled = embeddedFlag,
            hasNativeCore = hasNative,
            statusDetail = status
        )
    }

    private fun isSplitPresent(moduleId: String): Boolean {
        val inManager = runCatching {
            splitInstallManager.installedModules.contains(moduleId)
        }.getOrDefault(false)
        if (inManager) return true

        val inSplitNames = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.applicationInfo.splitNames?.any { it == moduleId || it.startsWith("$moduleId.") } == true
        } else {
            false
        }
        if (inSplitNames) return true

        val providerClass = when (moduleId) {
            DynamicModuleIds.FEATURE_MOONLIGHT -> DynamicModuleIds.MOONLIGHT_PROVIDER_CLASS
            DynamicModuleIds.FEATURE_TAILNET -> DynamicModuleIds.TAILNET_PROVIDER_CLASS
            else -> null
        } ?: return false

        return runCatching {
            Class.forName(providerClass)
            true
        }.getOrDefault(false)
    }

    private fun isEmbeddedEnabledFlag(moduleId: String): Boolean =
        prefs.getBoolean("embedded_enabled_$moduleId", false)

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
        DynamicModuleIds.FEATURE_MOONLIGHT -> "Moonlight V+"
        DynamicModuleIds.FEATURE_TAILNET -> "Embedded Tailnet"
        else -> moduleId
    }

    fun close() {
        runCatching { splitInstallManager.unregisterListener(listener) }
    }
}
