package com.example.core.scrcpy

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.view.Surface
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.VideoCodecType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Hardware-accelerated low-latency H.264 / HEVC / AV1 video decoder rendering zero-copy
 * directly onto a Compose SurfaceView Surface using MediaCodec realtime flags.
 *
 * Resource & concurrency guarantees:
 * - All MediaCodec calls are serialized under [codecLock] with generation checks so
 *   drain/input paths never touch a stopped or released codec instance.
 * - Non-blocking output dequeue (0 us timeout + short yield) prevents stop/rebind stalls.
 * - Handles [MediaCodec.INFO_OUTPUT_FORMAT_CHANGED] for live remote rotation/resize.
 * - Recovers automatically from transient/fatal [MediaCodec.CodecException] by recreating
 *   the codec and replaying cached SPS/PPS/VPS configuration NALs.
 */
class LowLatencyVideoDecoder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val codecLock = Any()
    private val generation = AtomicLong(0L)
    private val recovering = AtomicBoolean(false)
    private val consecutiveErrors = AtomicInteger(0)

    private var codec: MediaCodec? = null
    private var drainJob: Job? = null
    private var recoveryJob: Job? = null

    private val frameCount = AtomicLong(0)
    private val bytesWindow = AtomicLong(0)
    private val cachedConfigUnits = CopyOnWriteArrayList<ByteArray>()
    private val ptsSubmitWallUs = java.util.concurrent.ConcurrentHashMap<Long, Long>()

    @Volatile private var windowStartNs = System.nanoTime()
    @Volatile private var windowFrames = 0
    @Volatile private var lastDecodeLatencyMs = 0f
    @Volatile private var currentFps = 0f
    @Volatile private var currentBitrateMbps = 0f
    @Volatile private var activeCodecName = "None"
    @Volatile private var configured = false
    @Volatile private var surfaceReady = false
    @Volatile private var released = false
    @Volatile private var lastSurface: Surface? = null
    @Volatile private var lastCodecType: VideoCodecType = VideoCodecType.H264
    @Volatile private var lastWidth: Int = 1920
    @Volatile private var lastHeight: Int = 1080
    @Volatile private var lastLowLatency: Boolean = true

    /** Invoked when MediaCodec reports a dynamic output resolution/crop change (e.g. remote rotation). */
    @Volatile var onVideoSizeChanged: ((width: Int, height: Int) -> Unit)? = null

    data class DecoderMetrics(
        val fps: Float,
        val decodeLatencyMs: Float,
        val bitrateMbps: Float,
        val totalFrames: Long,
        val codecName: String
    )

    fun start(
        surface: Surface,
        codecType: VideoCodecType,
        width: Int,
        height: Int,
        lowLatency: Boolean,
        preserveConfigCache: Boolean = false
    ): Result<String> {
        if (released) return Result.failure(IllegalStateException("Decoder already released"))
        stop(clearConfigCache = !preserveConfigCache)
        return runCatching {
            val effectiveCodec = if (codecType == VideoCodecType.AUTO) pickBestAutoCodec() else codecType
            val safeW = width.coerceAtLeast(320)
            val safeH = height.coerceAtLeast(240)
            lastSurface = surface
            lastCodecType = effectiveCodec
            lastWidth = safeW
            lastHeight = safeH
            lastLowLatency = lowLatency

            val decoder = configureDecoderWithFallback(
                mime = effectiveCodec.mimeType,
                surface = surface,
                width = safeW,
                height = safeH,
                lowLatency = lowLatency
            )
            try {
                decoder.start()
            } catch (e: Exception) {
                runCatching { decoder.release() }
                throw e
            }

            val myGen = generation.incrementAndGet()
            synchronized(codecLock) {
                codec = decoder
                activeCodecName = decoder.name
                configured = true
                surfaceReady = surface.isValid
            }
            frameCount.set(0)
            bytesWindow.set(0)
            ptsSubmitWallUs.clear()
            windowStartNs = System.nanoTime()
            windowFrames = 0

            drainJob = scope.launch {
                val info = MediaCodec.BufferInfo()
                while (isActive && configured && generation.get() == myGen) {
                    var renderedFrame = false
                    var codecFault: MediaCodec.CodecException? = null
                    var illegalStop = false

                    synchronized(codecLock) {
                        val active = codec
                        if (active == null || !configured || generation.get() != myGen) {
                            illegalStop = true
                        } else {
                            try {
                                val outIdx = active.dequeueOutputBuffer(info, 0L)
                                when {
                                    outIdx >= 0 -> {
                                        val nowUs = System.nanoTime() / 1_000L
                                        val submitUs = ptsSubmitWallUs.remove(info.presentationTimeUs)
                                            ?: info.presentationTimeUs.takeIf { it > 0L && nowUs > it && (nowUs - it) < 500_000L }
                                        if (submitUs != null) {
                                            val deltaMs = ((nowUs - submitUs) / 1000f).coerceIn(0.4f, 150f)
                                            lastDecodeLatencyMs = if (lastDecodeLatencyMs == 0f) {
                                                deltaMs
                                            } else {
                                                lastDecodeLatencyMs * 0.8f + deltaMs * 0.2f
                                            }
                                        }
                                        val canRender = surfaceReady && (lastSurface?.isValid != false)
                                        active.releaseOutputBuffer(outIdx, canRender)
                                        frameCount.incrementAndGet()
                                        windowFrames++
                                        consecutiveErrors.set(0)
                                        updateRollingMetrics()
                                        renderedFrame = true
                                    }
                                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                        handleOutputFormatChanged(active.outputFormat)
                                        renderedFrame = true
                                    }
                                    else -> Unit
                                }
                            } catch (ce: MediaCodec.CodecException) {
                                codecFault = ce
                            } catch (_: IllegalStateException) {
                                illegalStop = true
                            } catch (_: Exception) {
                                // Ignore transient frame errors
                            }
                        }
                    }

                    if (codecFault != null) {
                        scheduleCodecRecovery()
                        break
                    }
                    if (illegalStop) break
                    if (!renderedFrame) {
                        delay(2L)
                    }
                }
            }

            // Replay cached SPS/PPS/VPS codec config units after a mid-stream surface rebind or recovery
            if (preserveConfigCache && cachedConfigUnits.isNotEmpty()) {
                for (cfg in cachedConfigUnits) {
                    queueAccessUnitInternal(cfg, isConfig = true, isKeyFrame = false, ptsUs = null)
                }
            }
            activeCodecName
        }
    }

    private fun handleOutputFormatChanged(format: MediaFormat) {
        val cropW = if (format.containsKey("crop-right") && format.containsKey("crop-left")) {
            format.getInteger("crop-right") - format.getInteger("crop-left") + 1
        } else {
            format.getInteger(MediaFormat.KEY_WIDTH)
        }
        val cropH = if (format.containsKey("crop-bottom") && format.containsKey("crop-top")) {
            format.getInteger("crop-bottom") - format.getInteger("crop-top") + 1
        } else {
            format.getInteger(MediaFormat.KEY_HEIGHT)
        }
        if (cropW in 128..7680 && cropH in 128..7680 && (cropW != lastWidth || cropH != lastHeight)) {
            lastWidth = cropW
            lastHeight = cropH
            onVideoSizeChanged?.invoke(cropW, cropH)
        }
    }

    private fun scheduleCodecRecovery() {
        if (released || !configured) return
        val attempts = consecutiveErrors.incrementAndGet()
        if (attempts > MAX_CONSECUTIVE_RECOVERIES) return
        if (!recovering.compareAndSet(false, true)) return
        recoveryJob?.cancel()
        recoveryJob = scope.launch {
            try {
                delay(80L * attempts)
                val targetSurface = lastSurface?.takeIf { it.isValid } ?: return@launch
                if (!released) {
                    start(
                        surface = targetSurface,
                        codecType = lastCodecType,
                        width = lastWidth,
                        height = lastHeight,
                        lowLatency = lastLowLatency,
                        preserveConfigCache = true
                    )
                }
            } finally {
                recovering.set(false)
            }
        }
    }

    /**
     * Seamlessly rebinds or restarts the hardware decoder when the Compose SurfaceView
     * is recreated during screen rotation, split-screen resize, or returning from background.
     */
    fun updateSurface(newSurface: Surface?): Boolean {
        if (released) return false
        if (newSurface == null || !newSurface.isValid) {
            surfaceReady = false
            lastSurface = null
            return false
        }
        lastSurface = newSurface
        if (!configured) return false

        // Fast path (API 23+): zero-drop live output surface swap
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val swapped = synchronized(codecLock) {
                val active = codec
                if (active != null && configured) {
                    runCatching {
                        active.setOutputSurface(newSurface)
                        surfaceReady = true
                        true
                    }.getOrDefault(false)
                } else {
                    false
                }
            }
            if (swapped) return true
        }

        // Fallback path: cleanly recreate decoder on the new Surface and replay cached SPS/PPS
        return start(
            surface = newSurface,
            codecType = lastCodecType,
            width = lastWidth,
            height = lastHeight,
            lowLatency = lastLowLatency,
            preserveConfigCache = true
        ).isSuccess
    }

    private fun configureDecoderWithFallback(
        mime: String,
        surface: Surface,
        width: Int,
        height: Int,
        lowLatency: Boolean
    ): MediaCodec {
        if (lowLatency) {
            val lowLatAttempt = runCatching {
                val dec = MediaCodec.createDecoderByType(mime)
                try {
                    val format = MediaFormat.createVideoFormat(mime, width, height)
                    format.setInteger(MediaFormat.KEY_PRIORITY, 0) // Realtime priority
                    format.setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE.toInt())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        format.setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                    }
                    dec.configure(format, surface, null, 0)
                    dec
                } catch (e: Exception) {
                    runCatching { dec.release() }
                    throw e
                }
            }
            if (lowLatAttempt.isSuccess) return lowLatAttempt.getOrThrow()
        }

        // Standard compatibility configure if vendor chipset rejected realtime/low-latency keys
        val fallbackDec = MediaCodec.createDecoderByType(mime)
        try {
            val standardFormat = MediaFormat.createVideoFormat(mime, width, height)
            fallbackDec.configure(standardFormat, surface, null, 0)
            return fallbackDec
        } catch (e: Exception) {
            runCatching { fallbackDec.release() }
            throw e
        }
    }

    fun queueAccessUnit(
        data: ByteArray,
        isConfig: Boolean = false,
        isKeyFrame: Boolean = false,
        ptsUs: Long? = null
    ) {
        if (released || data.isEmpty()) return
        if (isConfig) {
            if (cachedConfigUnits.size >= 4) {
                cachedConfigUnits.removeAt(0)
            }
            cachedConfigUnits.add(data.copyOf())
        }
        if (!configured || !surfaceReady) return
        queueAccessUnitInternal(data, isConfig, isKeyFrame, ptsUs)
    }

    private fun queueAccessUnitInternal(
        data: ByteArray,
        isConfig: Boolean,
        isKeyFrame: Boolean,
        ptsUs: Long?
    ) {
        if (released || !configured || data.isEmpty()) return
        var codecFault: MediaCodec.CodecException? = null
        synchronized(codecLock) {
            val decoder = codec ?: return
            if (!configured) return
            try {
                val inIdx = decoder.dequeueInputBuffer(4_000L)
                if (inIdx >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inIdx) ?: return
                    inputBuffer.clear()
                    if (data.size > inputBuffer.remaining()) {
                        // Drop oversized NAL rather than feeding a truncated frame that corrupts decoder state
                        decoder.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                        return
                    }
                    inputBuffer.put(data, 0, data.size)
                    val wallNowUs = System.nanoTime() / 1_000L
                    val effectivePtsUs = ptsUs?.takeIf { it > 0L } ?: wallNowUs
                    if (!isConfig) {
                        if (ptsSubmitWallUs.size > 64) {
                            ptsSubmitWallUs.clear()
                        }
                        ptsSubmitWallUs[effectivePtsUs] = wallNowUs
                    }
                    var flags = 0
                    if (isConfig) flags = flags or MediaCodec.BUFFER_FLAG_CODEC_CONFIG
                    if (isKeyFrame) flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                    decoder.queueInputBuffer(inIdx, 0, data.size, effectivePtsUs, flags)
                    bytesWindow.addAndGet(data.size.toLong())
                }
            } catch (ce: MediaCodec.CodecException) {
                codecFault = ce
            } catch (_: Exception) {
                // Drop late/corrupted frame to preserve low latency
            }
        }
        if (codecFault != null) {
            scheduleCodecRecovery()
        }
    }

    fun currentMetrics(): DecoderMetrics = DecoderMetrics(
        fps = currentFps,
        decodeLatencyMs = lastDecodeLatencyMs,
        bitrateMbps = currentBitrateMbps,
        totalFrames = frameCount.get(),
        codecName = activeCodecName
    )

    fun stop(clearConfigCache: Boolean = true) {
        generation.incrementAndGet()
        configured = false
        surfaceReady = false
        recoveryJob?.cancel()
        recoveryJob = null
        recovering.set(false)
        drainJob?.cancel()
        drainJob = null
        synchronized(codecLock) {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            codec = null
        }
        ptsSubmitWallUs.clear()
        if (clearConfigCache) {
            cachedConfigUnits.clear()
            consecutiveErrors.set(0)
        }
        currentFps = 0f
        currentBitrateMbps = 0f
        lastDecodeLatencyMs = 0f
        activeCodecName = "None"
    }

    fun release() {
        released = true
        onVideoSizeChanged = null
        lastSurface = null
        stop(clearConfigCache = true)
        scope.cancel()
    }

    private fun updateRollingMetrics() {
        val nowNs = System.nanoTime()
        val elapsedNs = nowNs - windowStartNs
        if (elapsedNs >= 500_000_000L) {
            val elapsedSec = elapsedNs / 1_000_000_000f
            currentFps = windowFrames / elapsedSec
            val bits = bytesWindow.getAndSet(0) * 8f
            currentBitrateMbps = (bits / elapsedSec) / 1_000_000f
            windowFrames = 0
            windowStartNs = nowNs
        }
    }

    companion object {
        private const val MAX_CONSECUTIVE_RECOVERIES = 3

        /**
         * Inspects real MediaCodecList hardware capabilities on this Android dock device.
         */
        fun queryHardwareDecoders(): List<HardwareCodecInfo> {
            val targetMimes = listOf("video/avc", "video/hevc", "video/av01")
            val results = mutableListOf<HardwareCodecInfo>()
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (mime in targetMimes) {
                val matching = codecList.codecInfos
                    .filter { !it.isEncoder && it.supportedTypes.any { t -> t.equals(mime, ignoreCase = true) } }
                val best = matching.firstOrNull { info ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.isHardwareAccelerated
                    else !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")
                } ?: matching.firstOrNull()

                if (best != null) {
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        best.isHardwareAccelerated
                    } else {
                        !best.name.startsWith("OMX.google.") && !best.name.startsWith("c2.android.")
                    }
                    val lowLat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            best.getCapabilitiesForType(mime)
                                .isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency)
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                    results += HardwareCodecInfo(
                        mimeType = mime,
                        codecName = best.name,
                        isHardwareAccelerated = isHw,
                        supportsLowLatency = lowLat
                    )
                }
            }
            return results
        }

        /**
         * Selects the best locally supported hardware decoder for Auto codec mode.
         * Prefers hardware low-latency HEVC or H.264, falling back cleanly to H.264.
         */
        fun pickBestAutoCodec(): VideoCodecType {
            val decoders = runCatching { queryHardwareDecoders() }.getOrDefault(emptyList())
            val bestHwLowLat = decoders.firstOrNull { it.isHardwareAccelerated && it.supportsLowLatency }
            val bestHw = bestHwLowLat ?: decoders.firstOrNull { it.isHardwareAccelerated }
            return when (bestHw?.mimeType?.lowercase()) {
                "video/hevc" -> VideoCodecType.HEVC
                "video/av01" -> VideoCodecType.AV1
                else -> VideoCodecType.H264
            }
        }
    }
}
