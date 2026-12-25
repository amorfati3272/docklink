package com.example.core.moonlight

import com.example.core.model.VideoCodecType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RtpH264PipelineTest {

    @Test
    fun packetizeAndDepacketize_singleNalAndFuaAndSpsPpsPrepend() {
        val packetizer = RtpH264Packetizer(ssrc = 0x12345678, payloadType = 96, maxPayloadSize = 120)
        val depacketizer = RtpH264Depacketizer()

        // 1. Feed SPS (NAL type 7) + PPS (NAL type 8)
        val sps = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x67, 0x42, 0x00, 0x1E)
        val pps = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x68, 0xCE.toByte(), 0x3C, 0x80.toByte())
        val configPackets = packetizer.packetizeAnnexB(sps + pps, ptsUs = 10_000L)
        assertEquals(2, configPackets.size)

        val decodedConfigs = configPackets.flatMap { depacketizer.feedRtpPacket(it, it.size) }
        assertEquals(2, decodedConfigs.size)
        assertTrue(decodedConfigs.all { it.isConfig })
        assertArrayEquals(sps, decodedConfigs[0].data)
        assertArrayEquals(pps, decodedConfigs[1].data)

        // 2. Feed a large IDR keyframe (> maxPayloadSize so FU-A fragmentation triggers)
        val idrBody = ByteArray(350) { idx -> ((idx * 7) and 0xFF).toByte() }
        idrBody[0] = 0x65 // IDR NAL header (type 5)
        val idrAnnexB = byteArrayOf(0x00, 0x00, 0x00, 0x01) + idrBody
        val idrPackets = packetizer.packetizeAnnexB(idrAnnexB, ptsUs = 26_666L)
        // Must include cached SPS + cached PPS + >= 3 FU-A fragments
        assertTrue(idrPackets.size >= 5)

        val decodedIdrUnits = idrPackets.flatMap { depacketizer.feedRtpPacket(it, it.size) }
        assertEquals(3, decodedIdrUnits.size)
        assertTrue(decodedIdrUnits[0].isConfig)
        assertTrue(decodedIdrUnits[1].isConfig)
        assertTrue(decodedIdrUnits[2].isKeyFrame)
        assertArrayEquals(idrAnnexB, decodedIdrUnits[2].data)
        assertEquals(0, depacketizer.droppedCount())
    }

    @Test
    fun moonlightVideoDepacketizer_reassemblesNvVideoPacketAndFiltersFecParityShards() {
        val depacketizer = MoonlightVideoDepacketizer(VideoCodecType.HEVC)

        // HEVC VPS (type 32 -> (32 shl 1)=0x40) + IDR_W_RADL (type 19 -> (19 shl 1)=0x26)
        val vps = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x40, 0x01, 0x0C, 0x01)
        val idr = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x26, 0x01, 0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte())
        val fullFrame = vps + idr

        val part1 = fullFrame.copyOfRange(0, 8)
        val part2 = fullFrame.copyOfRange(8, fullFrame.size)

        fun buildNvPacket(seq: Int, frameIdx: Int, flags: Int, fecShardIdx: Int, fecDataShards: Int, payload: ByteArray): ByteArray {
            val fecInfo = ((fecDataShards and 0x3FF) shl 22) or ((fecShardIdx and 0x3FF) shl 12)
            return ByteBuffer.allocate(12 + 16 + payload.size).apply {
                order(ByteOrder.BIG_ENDIAN)
                put(0x80.toByte()) // V=2
                put(0x00.toByte()) // PT=0 (Sunshine/Apollo NV_VIDEO_PACKET)
                putShort(seq.toShort())
                putInt(90_000)
                putInt(0x22334455)
                order(ByteOrder.LITTLE_ENDIAN)
                putInt(seq) // streamPacketIndex
                putInt(frameIdx)
                putInt(flags)
                putInt(fecInfo)
                put(payload)
            }.array()
        }

        val p1 = buildNvPacket(seq = 1, frameIdx = 42, flags = 0x01 or 0x04, fecShardIdx = 0, fecDataShards = 2, payload = part1) // SOF + PIC_DATA
        val p2 = buildNvPacket(seq = 2, frameIdx = 42, flags = 0x01 or 0x02, fecShardIdx = 1, fecDataShards = 2, payload = part2) // EOF + PIC_DATA
        val parity = buildNvPacket(seq = 3, frameIdx = 42, flags = 0x01 or 0x02, fecShardIdx = 2, fecDataShards = 2, payload = ByteArray(10) { 0x55 }) // RS parity shard

        assertTrue(depacketizer.feedRtpPacket(p1, p1.size).isEmpty())
        val out = depacketizer.feedRtpPacket(p2, p2.size)
        assertEquals(1, out.size)
        assertArrayEquals(fullFrame, out[0].data)
        assertTrue(out[0].isKeyFrame)
        assertFalse(out[0].isConfig)
        // Parity shard must be ignored cleanly
        assertTrue(depacketizer.feedRtpPacket(parity, parity.size).isEmpty())
        assertEquals(0, depacketizer.droppedCount())

        // Verify RFC 6184 PT 96 path still delegates cleanly via the same depacketizer
        val rfcPkt = RtpH264Packetizer(ssrc = 0x12345678, payloadType = 96, maxPayloadSize = 1200)
            .packetizeAnnexB(byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x65, 0x88.toByte(), 0x11), ptsUs = 5_000L)
        val rfcOut = rfcPkt.flatMap { depacketizer.feedRtpPacket(it, it.size) }
        assertEquals(1, rfcOut.size)
        assertTrue(rfcOut[0].isKeyFrame)
    }

    @Test
    fun moonlightAudioCrypto_roundTripsSunshineAes128CbcAndHandlesUnencryptedFallback() {
        val hexKey = "00112233445566778899aabbccddeeff"
        val keyBytes = MoonlightAudioCrypto.parseHexKey16(hexKey)
        assertNotNull(keyBytes)

        val opusSample = ByteArray(48) { idx -> (idx * 3 + 5).toByte() }
        val rikeyId = 0x01020304
        val rtpSeq = 77
        val encrypted = MoonlightAudioCrypto.encryptSunshineAudioPayload(opusSample, keyBytes!!, rikeyId, rtpSeq)
        assertTrue(encrypted.size >= opusSample.size)
        assertFalse(encrypted.contentEquals(opusSample))

        val decrypted = MoonlightAudioCrypto.decryptSunshineAudioPayload(
            data = encrypted,
            offset = 0,
            length = encrypted.size,
            rikey = keyBytes,
            rikeyId = rikeyId,
            rtpSeq = rtpSeq
        )
        assertArrayEquals(opusSample, decrypted)

        // Non-16-byte aligned plain audio passes through untouched
        val plainFrame = ByteArray(23) { (it + 9).toByte() }
        val passthrough = MoonlightAudioCrypto.decryptSunshineAudioPayload(
            data = plainFrame,
            offset = 0,
            length = plainFrame.size,
            rikey = keyBytes,
            rikeyId = rikeyId,
            rtpSeq = rtpSeq
        )
        assertArrayEquals(plainFrame, passthrough)
    }
}
