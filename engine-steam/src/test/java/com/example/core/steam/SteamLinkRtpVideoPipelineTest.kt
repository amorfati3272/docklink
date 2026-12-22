package com.example.core.steam

import com.example.core.model.VideoCodecType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class SteamLinkRtpVideoPipelineTest {

    private fun buildRtpPacket(seq: Int, timestamp: Long, payload: ByteArray): ByteArray {
        val out = ByteArray(12 + payload.size)
        out[0] = 0x80.toByte() // V=2
        out[1] = 96.toByte()   // Dynamic video payload type
        out[2] = ((seq ushr 8) and 0xFF).toByte()
        out[3] = (seq and 0xFF).toByte()
        out[4] = ((timestamp ushr 24) and 0xFF).toByte()
        out[5] = ((timestamp ushr 16) and 0xFF).toByte()
        out[6] = ((timestamp ushr 8) and 0xFF).toByte()
        out[7] = (timestamp and 0xFF).toByte()
        System.arraycopy(payload, 0, out, 12, payload.size)
        return out
    }

    @Test
    fun h264Depacketizer_handlesSingleNalAndStapA() {
        val depacketizer = SteamRtpVideoDepacketizer(VideoCodecType.H264)

        // Single NAL SPS (type 7: 0x67)
        val spsRtp = buildRtpPacket(1, 9000L, byteArrayOf(0x67, 0x42, 0x00, 0x1F))
        val spsUnits = depacketizer.feedPacket(spsRtp, spsRtp.size)
        assertEquals(1, spsUnits.size)
        assertTrue(spsUnits[0].isConfig)
        assertFalse(spsUnits[0].isKeyFrame)
        assertArrayEquals(
            byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x67, 0x42, 0x00, 0x1F),
            spsUnits[0].data
        )

        // STAP-A (type 24: 0x78) containing SPS + PPS
        val stapPayload = ByteArrayOutputStream().apply {
            write(0x78) // STAP-A header
            write(0x00); write(0x03); write(byteArrayOf(0x67, 0x64, 0x00)) // SPS
            write(0x00); write(0x02); write(byteArrayOf(0x68, 0xEE.toByte())) // PPS
        }.toByteArray()
        val stapRtp = buildRtpPacket(2, 9000L, stapPayload)
        val stapUnits = depacketizer.feedPacket(stapRtp, stapRtp.size)
        assertEquals(2, stapUnits.size)
        assertTrue(stapUnits[0].isConfig)
        assertTrue(stapUnits[1].isConfig)
    }

    @Test
    fun h264Depacketizer_reassemblesFuAFragmentsAndTracksSequenceDrops() {
        val depacketizer = SteamRtpVideoDepacketizer(VideoCodecType.H264)

        // FU-A indicator = 0x7C (NRI=3, Type=28); origType = 5 (IDR -> reconstructed 0x65)
        val frag1 = buildRtpPacket(10, 18000L, byteArrayOf(0x7C, (0x80 or 5).toByte(), 0x11, 0x22))
        val frag2 = buildRtpPacket(11, 18000L, byteArrayOf(0x7C, 5.toByte(), 0x33, 0x44))
        val frag3 = buildRtpPacket(12, 18000L, byteArrayOf(0x7C, (0x40 or 5).toByte(), 0x55))

        assertTrue(depacketizer.feedPacket(frag1, frag1.size).isEmpty())
        assertTrue(depacketizer.feedPacket(frag2, frag2.size).isEmpty())
        val done = depacketizer.feedPacket(frag3, frag3.size)
        assertEquals(1, done.size)
        assertTrue(done[0].isKeyFrame)
        assertFalse(done[0].isConfig)
        assertArrayEquals(
            byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x65, 0x11, 0x22, 0x33, 0x44, 0x55),
            done[0].data
        )
        assertEquals(0, depacketizer.droppedCount())

        // Sequence jump 12 -> 16 drops 3 packets
        val afterGap = buildRtpPacket(16, 21000L, byteArrayOf(0x41, 0x01, 0x02))
        val slice = depacketizer.feedPacket(afterGap, afterGap.size)
        assertEquals(1, slice.size)
        assertEquals(3, depacketizer.droppedCount())
    }

    @Test
    fun hevcDepacketizer_handlesVpsIdrFuAndRawAnnexB() {
        val depacketizer = SteamRtpVideoDepacketizer(VideoCodecType.HEVC)

        // Single HEVC VPS (type 32 -> b0 = 32 << 1 = 0x40)
        val vpsRtp = buildRtpPacket(1, 3000L, byteArrayOf(0x40, 0x01, 0xAA.toByte()))
        val vpsUnits = depacketizer.feedPacket(vpsRtp, vpsRtp.size)
        assertEquals(1, vpsUnits.size)
        assertTrue(vpsUnits[0].isConfig)

        // HEVC FU (type 49 -> b0 = 49 << 1 = 0x62, b1 = 0x01) for IDR_W_RADL (type 19)
        val fuStart = buildRtpPacket(2, 6000L, byteArrayOf(0x62, 0x01, (0x80 or 19).toByte(), 0xDE.toByte()))
        val fuEnd = buildRtpPacket(3, 6000L, byteArrayOf(0x62, 0x01, (0x40 or 19).toByte(), 0xAD.toByte()))
        assertTrue(depacketizer.feedPacket(fuStart, fuStart.size).isEmpty())
        val hevcKey = depacketizer.feedPacket(fuEnd, fuEnd.size)
        assertEquals(1, hevcKey.size)
        assertTrue(hevcKey[0].isKeyFrame)
        // Reconstructed b0 = (19 << 1) = 0x26
        assertArrayEquals(
            byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x26, 0x01, 0xDE.toByte(), 0xAD.toByte()),
            hevcKey[0].data
        )

        // Raw Annex-B fast path without RTP header
        val rawAnnexB = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x26, 0x01, 0x77)
        val rawUnits = depacketizer.feedPacket(rawAnnexB, rawAnnexB.size)
        assertEquals(1, rawUnits.size)
        assertTrue(rawUnits[0].isKeyFrame)
    }

    @Test
    fun steamSessionDefaults_reportZeroFpsUntilRealFramesDecode() {
        val metrics = SteamVideoMetrics()
        assertEquals(0f, metrics.fps, 0.001f)
        assertEquals(0L, metrics.decodedFrames)
        assertFalse(metrics.isReceivingVideo)

        val session = SteamLinkSessionState()
        assertEquals(0f, session.fps, 0.001f)
        assertEquals(0L, session.decodedFrames)
        assertEquals(0L, session.receivedVideoPackets)
    }
}
