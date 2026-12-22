package com.example.core.moonlight

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
