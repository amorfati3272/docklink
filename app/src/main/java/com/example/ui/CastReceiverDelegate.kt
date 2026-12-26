package com.example.ui

import android.content.Context
import com.example.core.cast.CastProtocol
import com.example.core.cast.CastReceiverConfig
import com.example.core.cast.CastReceiverEngine
import com.example.core.cast.CastReceiverState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Coordinates DockLink's multi-protocol Cast Receiver engine with the Compose UI,
 * including auto-opening the full-screen receiver stage whenever incoming cast media arrives.
 */
class CastReceiverDelegate(
    context: Context,
    scope: CoroutineScope,
    private val onBanner: (String) -> Unit,
    private val onLog: (String, String) -> Unit
) {
    private val appContext = context.applicationContext
    private val engine: CastReceiverEngine =
        (appContext as? com.example.DockLinkApplication)?.castReceiverEngine
            ?: CastReceiverEngine(appContext)
    val state: StateFlow<CastReceiverState> = engine.state

    private val _showStageOverlay = MutableStateFlow(false)
    val showStageOverlay: StateFlow<Boolean> = _showStageOverlay.asStateFlow()

    private var lastAutoOpenedMediaId: Long = -1L

    init {
        scope.launch {
            engine.state.collectLatest { st ->
                val incoming = st.activeMedia
                if (incoming != null &&
                    incoming.id != lastAutoOpenedMediaId &&
                    st.config.autoOpenIncomingMedia
                ) {
                    lastAutoOpenedMediaId = incoming.id
                    _showStageOverlay.value = true
                }
            }
        }
    }

    fun start(overrideConfig: CastReceiverConfig? = null, openStage: Boolean = false) {
        engine.start(overrideConfig)
        com.example.core.cast.CastReceiverForegroundService.start(appContext)
        val st = engine.state.value
        onLog("CAST", st.statusSummary)
        if (st.running) {
            onBanner(st.statusSummary)
            if (openStage) {
                _showStageOverlay.value = true
            }
        } else {
            onBanner(st.statusSummary)
        }
    }

    fun stop() {
        com.example.core.cast.CastReceiverForegroundService.stop(appContext)
        engine.stop()
        _showStageOverlay.value = false
        onLog("CAST", "Cast Receiver stopped")
        onBanner("Cast Receiver stopped")
    }

    fun toggle() {
        if (state.value.running) stop() else start()
    }

    fun updateConfig(transform: (CastReceiverConfig) -> CastReceiverConfig) {
        engine.updateConfig(transform)
    }

    fun openStage(autoStartIfStopped: Boolean = false) {
        if (autoStartIfStopped && !state.value.running) {
            start(openStage = true)
        } else {
            _showStageOverlay.value = true
        }
    }

    fun closeStage() {
        _showStageOverlay.value = false
    }

    fun castManualUrl(
        url: String,
        title: String? = null,
        protocol: CastProtocol = CastProtocol.GOOGLE_CAST,
        mimeType: String? = null,
        referer: String? = null,
        openStage: Boolean = true
    ) {
        if (!state.value.running) {
            engine.start()
            com.example.core.cast.CastReceiverForegroundService.start(appContext)
        }
        engine.castManualUrl(
            url = url,
            title = title,
            protocol = protocol,
            mimeType = mimeType,
            referer = referer
        )
        if (openStage) {
            _showStageOverlay.value = true
        }
        onLog("CAST", "Casting URL: ${title ?: url}")
    }

    fun togglePlayPause() = engine.togglePlayPause()
    fun setPlaying(playing: Boolean) = engine.setPlaying(playing)
    fun seekTo(seconds: Float) = engine.seekTo(seconds)
    fun updatePlaybackTelemetry(positionSeconds: Float, durationSeconds: Float) =
        engine.updatePlaybackTelemetry(positionSeconds, durationSeconds)
    fun setVolume(volume: Float) = engine.setVolume(volume)
    fun stopActiveMedia() = engine.stopActiveMedia()
    fun clearHistory() = engine.clearHistory()

    fun release() {
        // Shared application engine stays alive if started by Quick Settings tile or background service.
    }
}
