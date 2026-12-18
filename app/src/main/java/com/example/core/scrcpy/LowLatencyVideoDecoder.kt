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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Hardware-accelerated low-latency H.264 / HEVC / AV1 video decoder rendering zero-copy
 * directly onto a Compose SurfaceView Surface using MediaCodec realtime flags.
 */
class LowLatencyVideoDecoder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var codec: MediaCodec? = null
    private var drainJob: Job? = null

    private val frameCount = AtomicLong(0)
    private val bytesWindow = AtomicLong(0)
    @Volatile private var windowStartNs = System.nanoTime()
    @Volatile private var windowFrames = 0
    @Volatile private var lastDecodeLatencyMs = 0f
    @Volatile private var currentFps = 0f
    @Volatile private var currentBitrateMbps = 0f
    @Volatile private var activeCodecName = "None"
    @Volatile private var configured = false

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
        lowLatency: Boolean
    ): Result<String> {
        stop()
        return runCatching {
            val mime = codecType.mimeType
            val decoder = MediaCodec.createDecoderByType(mime)
            val format = MediaFormat.createVideoFormat(mime, width.coerceAtLeast(320), height.coerceAtLeast(240))
            if (lowLatency) {
                format.setInteger(MediaFormat.KEY_PRIORITY, 0) // Realtime priority
                format.setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE.toInt())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    format.setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                }
            }
            decoder.configure(format, surface, null, 0)
            decoder.start()

            codec = decoder
            activeCodecName = decoder.name
            configured = true
            frameCount.set(0)
            bytesWindow.set(0)
            windowStartNs = System.nanoTime()
            windowFrames = 0

            drainJob = scope.launch {
                val info = MediaCodec.BufferInfo()
                while (isActive && configured) {
                    try {
                        val outIdx = decoder.dequeueOutputBuffer(info, 12_000L)
                        if (outIdx >= 0) {
                            val nowUs = System.nanoTime() / 1_000L
                            if (info.presentationTimeUs > 0) {
                                val deltaMs = ((nowUs - info.presentationTimeUs) / 1000f).coerceIn(0.4f, 120f)
                                lastDecodeLatencyMs = if (lastDecodeLatencyMs == 0f) deltaMs else (lastDecodeLatencyMs * 0.8f + deltaMs * 0.2f)
                            }
                            decoder.releaseOutputBuffer(outIdx, true)
                            frameCount.incrementAndGet()
                            windowFrames++
                            updateRollingMetrics()
                        }
                    } catch (_: IllegalStateException) {
                        break
                    } catch (_: Exception) {
                        // Continue draining
                    }
                }
            }
            activeCodecName
        }
    }

    fun queueAccessUnit(data: ByteArray, isConfig: Boolean = false) {
        val decoder = codec ?: return
        if (!configured || data.isEmpty()) return
        try {
            val inIdx = decoder.dequeueInputBuffer(8_000L)
            if (inIdx >= 0) {
                val inputBuffer = decoder.getInputBuffer(inIdx) ?: return
                inputBuffer.clear()
                val sizeToCopy = minOf(data.size, inputBuffer.remaining())
                inputBuffer.put(data, 0, sizeToCopy)
                val ptsUs = System.nanoTime() / 1_000L
                val flags = if (isConfig) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0
                decoder.queueInputBuffer(inIdx, 0, sizeToCopy, ptsUs, flags)
                bytesWindow.addAndGet(sizeToCopy.toLong())
            }
        } catch (_: Exception) {
            // Drop corrupted or late frame to preserve low latency
        }
    }

    fun currentMetrics(): DecoderMetrics = DecoderMetrics(
        fps = currentFps,
        decodeLatencyMs = lastDecodeLatencyMs,
        bitrateMbps = currentBitrateMbps,
        totalFrames = frameCount.get(),
        codecName = activeCodecName
    )

    fun stop() {
        configured = false
        drainJob?.cancel()
        drainJob = null
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
        currentFps = 0f
        currentBitrateMbps = 0f
        lastDecodeLatencyMs = 0f
        activeCodecName = "None"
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
    }
}
