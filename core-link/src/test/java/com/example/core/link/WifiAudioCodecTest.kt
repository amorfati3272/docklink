package com.example.core.link

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.abs

class WifiAudioCodecTest {

    private fun pcm16FromSamples(samples: ShortArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun samplesFromPcm16(pcm: ByteArray): ShortArray {
        val out = ShortArray(pcm.size / 2)
        for (i in out.indices) {
            val lo = pcm[i * 2].toInt() and 0xFF
            val hi = pcm[i * 2 + 1].toInt()
            out[i] = ((hi shl 8) or lo).toShort()
        }
        return out
    }

    @Test
    fun frameBytesFor5Ms_staysBelowSafeWifiMtu() {
        val bytes48kStereo = WifiAudioPacketCodec.frameBytesFor5Ms(48_000, stereo = true)
        val bytes48kMono = WifiAudioPacketCodec.frameBytesFor5Ms(48_000, stereo = false)
        val bytes24kStereo = WifiAudioPacketCodec.frameBytesFor5Ms(24_000, stereo = true)
        val bytes96kStereo = WifiAudioPacketCodec.frameBytesFor5Ms(96_000, stereo = true)

        assertEquals(960, bytes48kStereo)
        assertEquals(480, bytes48kMono)
        assertEquals(480, bytes24kStereo)
        assertTrue(bytes48kStereo <= 1360)
        assertTrue(bytes96kStereo <= 1360)
    }

    @Test
    fun encodeDecode_roundTripsHeaderAndPcm_for48kStereoSystemAnd24kMonoMic() {
        val pcm48 = pcm16FromSamples(shortArrayOf(0, 1200, -1200, 16384, -16384, 32767, -32768, 42))
        val packet48 = WifiAudioPacketCodec.encode(
            sequence = 987_654,
            sampleRateHz = 48_000,
            stereo = true,
            isSystemAudio = true,
            lowLatency = true,
            pcmData = pcm48
        )
        val decoded48 = WifiAudioPacketCodec.decode(packet48)
        assertNotNull(decoded48)
        decoded48!!
        assertEquals(987_654, decoded48.sequence)
        assertEquals(48_000, decoded48.sampleRateHz)
        assertEquals(2, decoded48.channels)
        assertTrue(decoded48.isSystemAudio)
        assertTrue(decoded48.isLowLatency)
        assertArrayEquals(pcm48, decoded48.pcmBytes)

        val pcm24 = pcm16FromSamples(shortArrayOf(500, -500, 2500, -2500))
        val packet24 = WifiAudioPacketCodec.encode(
            sequence = 7,
            sampleRateHz = 24_000,
            stereo = false,
            isSystemAudio = false,
            lowLatency = false,
            pcmData = pcm24
        )
        val decoded24 = WifiAudioPacketCodec.decode(packet24)
        assertNotNull(decoded24)
        decoded24!!
        assertEquals(7, decoded24.sequence)
        assertEquals(24_000, decoded24.sampleRateHz)
        assertEquals(1, decoded24.channels)
        assertEquals(false, decoded24.isSystemAudio)
        assertEquals(false, decoded24.isLowLatency)
        assertArrayEquals(pcm24, decoded24.pcmBytes)
    }

    @Test
    fun decode_rejectsMalformedPackets() {
        val valid = WifiAudioPacketCodec.encode(
            sequence = 1,
            sampleRateHz = 48_000,
            stereo = true,
            isSystemAudio = true,
            lowLatency = true,
            pcmData = ByteArray(16)
        )

        // Wrong magic
        val badMagic = valid.copyOf().apply { this[0] = 'X'.code.toByte() }
        assertNull(WifiAudioPacketCodec.decode(badMagic))

        // Wrong version
        val badVersion = valid.copyOf().apply { this[4] = 99 }
        assertNull(WifiAudioPacketCodec.decode(badVersion))

        // Truncated packet
        assertNull(WifiAudioPacketCodec.decode(valid, length = 12))
        assertNull(WifiAudioPacketCodec.decode(valid, length = valid.size - 1))

        // Zero-length payload
        val zeroPayload = WifiAudioPacketCodec.encode(
            sequence = 2,
            sampleRateHz = 48_000,
            stereo = true,
            isSystemAudio = false,
            lowLatency = true,
            pcmData = ByteArray(0)
        )
        assertNull(WifiAudioPacketCodec.decode(zeroPayload))
    }

    @Test
    fun computeRmsLevel_and_applyGainPcm16_behaveAccurately() {
        val silence = ByteArray(32)
        assertEquals(0f, WifiAudioPacketCodec.computeRmsLevel(silence), 0.0001f)

        val fullSquare = pcm16FromSamples(ShortArray(64) { if (it % 2 == 0) 30000 else -30000 })
        assertTrue(WifiAudioPacketCodec.computeRmsLevel(fullSquare) > 0.8f)

        val gainSample = pcm16FromSamples(shortArrayOf(1000, -1000, 20000, -20000))
        val half = gainSample.copyOf()
        WifiAudioPacketCodec.applyGainPcm16(half, half.size, gainPct = 50, muted = false)
        assertArrayEquals(shortArrayOf(500, -500, 10000, -10000), samplesFromPcm16(half))

        val boosted = gainSample.copyOf()
        WifiAudioPacketCodec.applyGainPcm16(boosted, boosted.size, gainPct = 200, muted = false)
        val boostedSamples = samplesFromPcm16(boosted)
        assertEquals(2000, boostedSamples[0].toInt())
        assertEquals(-2000, boostedSamples[1].toInt())
        assertEquals(32767, boostedSamples[2].toInt())
        assertEquals(-32768, boostedSamples[3].toInt())

        val muted = gainSample.copyOf()
        WifiAudioPacketCodec.applyGainPcm16(muted, muted.size, gainPct = 150, muted = true)
        assertTrue(muted.all { it == 0.toByte() })
        assertEquals(0f, WifiAudioPacketCodec.computeRmsLevel(muted), 0.0001f)
    }

    @Test
    fun udpLoopback_transfersEncodedAudioPacketIntact() {
        val loopback = InetAddress.getByName("127.0.0.1")
        DatagramSocket(0, loopback).use { receiver ->
            receiver.soTimeout = 2_000
            DatagramSocket(0, loopback).use { sender ->
                val pcm = pcm16FromSamples(ShortArray(480) { ((it * 137) % 16000 - 8000).toShort() })
                val encoded = WifiAudioPacketCodec.encode(
                    sequence = 42,
                    sampleRateHz = 48_000,
                    stereo = true,
                    isSystemAudio = true,
                    lowLatency = true,
                    pcmData = pcm
                )
                sender.send(DatagramPacket(encoded, encoded.size, loopback, receiver.localPort))

                val rxBuf = ByteArray(2048)
                val rxPacket = DatagramPacket(rxBuf, rxBuf.size)
                receiver.receive(rxPacket)

                val decoded = WifiAudioPacketCodec.decode(rxPacket.data, rxPacket.length)
                assertNotNull(decoded)
                decoded!!
                assertEquals(42, decoded.sequence)
                assertEquals(48_000, decoded.sampleRateHz)
                assertEquals(2, decoded.channels)
                assertTrue(decoded.isSystemAudio)
                assertArrayEquals(pcm, decoded.pcmBytes)
                assertTrue(abs(WifiAudioPacketCodec.computeRmsLevel(decoded.pcmBytes)) > 0.1f)
            }
        }
    }

    @Test
    fun delayMs_clampingAndPresetsAreWithinSupportedBounds() {
        assertEquals(WifiAudioPacketCodec.MIN_DELAY_MS, WifiAudioPacketCodec.clampDelayMs(-10))
        assertEquals(WifiAudioPacketCodec.MIN_DELAY_MS, WifiAudioPacketCodec.clampDelayMs(0))
        assertEquals(120, WifiAudioPacketCodec.clampDelayMs(120))
        assertEquals(WifiAudioPacketCodec.MAX_DELAY_MS, WifiAudioPacketCodec.clampDelayMs(2000))
        assertTrue(WifiAudioPacketCodec.DELAY_PRESETS_MS.all {
            it in WifiAudioPacketCodec.MIN_DELAY_MS..WifiAudioPacketCodec.MAX_DELAY_MS
        })
        assertEquals(WifiAudioPacketCodec.DEFAULT_DELAY_MS, WifiAudioConfig().delayMs)
    }

    @Test
    fun encodeDecode_preservesAacCodecFlag() {
        val fakeAac = byteArrayOf(0x21, 0x10, 0x05, 0x60, 0x7F.toByte(), 0x12)
        val packet = WifiAudioPacketCodec.encode(
            sequence = 321,
            sampleRateHz = 48_000,
            stereo = true,
            isSystemAudio = true,
            lowLatency = true,
            pcmData = fakeAac,
            codec = WifiAudioCodec.AAC
        )
        val decoded = WifiAudioPacketCodec.decode(packet)
        assertNotNull(decoded)
        decoded!!
        assertEquals(WifiAudioCodec.AAC, decoded.codec)
        assertEquals(321, decoded.sequence)
        assertArrayEquals(fakeAac, decoded.pcmBytes)
    }
}
