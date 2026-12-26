package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.exp
import kotlin.math.sin

/**
 * Shared zero-permission synthesized mechanical switch click/thock audio engine.
 * Reuses a small round-robin pool of [AudioTrack] instances per sound profile so
 * rapid typing inside both the Control tab and the Android IME has minimal latency
 * and never leaks native audio buffers.
 */
object MechanicalSoundEngine {
    private const val SAMPLE_RATE = 22050
    private const val POOL_SIZE = 3

    private val pcmCache = ConcurrentHashMap<MechSwitchSound, ShortArray>()
    private val poolLock = Any()
    private val pools = mutableMapOf<MechSwitchSound, List<AudioTrack>>()
    private val cursor = ConcurrentHashMap<MechSwitchSound, AtomicInteger>()

    private fun synth(sound: MechSwitchSound): ShortArray {
        pcmCache[sound]?.let { return it }
        val durationMs = if (sound.clicky) 26 else 22
        val count = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * (if (sound.clicky) 170.0 else 210.0))
            val body = sin(2.0 * Math.PI * sound.freqHz * t) * env
            val click = if (sound.clicky && i < count / 5) {
                sin(2.0 * Math.PI * 3400.0 * t) * exp(-t * 950.0) * 0.75
            } else {
                0.0
            }
            val thock = if (sound.heavy) {
                sin(2.0 * Math.PI * 140.0 * t) * exp(-t * 140.0) * 0.45
            } else {
                0.0
            }
            val sample = ((body * 0.65 + click + thock) * 16000.0)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = sample.toShort()
        }
        pcmCache[sound] = pcm
        return pcm
    }

    private fun getOrCreatePool(sound: MechSwitchSound): List<AudioTrack> {
        synchronized(poolLock) {
            pools[sound]?.let { return it }
            val pcm = synth(sound)
            val created = buildList {
                repeat(POOL_SIZE) {
                    val track = runCatching {
                        AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(SAMPLE_RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build()
                            )
                            .setBufferSizeInBytes(pcm.size * 2)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build()
                            .also { it.write(pcm, 0, pcm.size) }
                    }.getOrNull()
                    if (track != null) add(track)
                }
            }
            if (created.isNotEmpty()) {
                pools[sound] = created
            }
            return created
        }
    }

    fun play(sound: MechSwitchSound) {
        if (sound == MechSwitchSound.OFF) return
        runCatching {
            val pool = getOrCreatePool(sound)
            if (pool.isEmpty()) return
            val idx = cursor.computeIfAbsent(sound) { AtomicInteger(0) }
                .getAndIncrement()
                .let { Math.floorMod(it, pool.size) }
            val track = pool[idx]
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        }
    }

    fun releaseAll() {
        synchronized(poolLock) {
            pools.values.flatten().forEach { track ->
                runCatching {
                    track.stop()
                    track.release()
                }
            }
            pools.clear()
        }
        cursor.clear()
        pcmCache.clear()
    }
}
