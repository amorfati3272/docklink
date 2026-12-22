package com.example.core.vnc

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.Deflater

class VncRfbFramebufferDecoderTest {

    private fun writeBgrx(out: DataOutputStream, r: Int, g: Int, b: Int) {
        out.writeByte(b)
        out.writeByte(g)
        out.writeByte(r)
        out.writeByte(0)
    }

    @Test
    fun decodeRawAndCopyRect_updatesPixelsAccurately() {
        val decoder = VncRfbFramebufferDecoder(8, 8)
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        out.writeByte(0) // padding
        out.writeShort(2) // 2 rectangles

        // Rect 1: Raw 2x1 at (1, 2): red then green
        out.writeShort(1); out.writeShort(2); out.writeShort(2); out.writeShort(1)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_RAW)
        writeBgrx(out, 0xFF, 0x00, 0x00)
        writeBgrx(out, 0x00, 0xFF, 0x00)

        // Rect 2: CopyRect 2x1 from (1, 2) to (4, 5)
        out.writeShort(4); out.writeShort(5); out.writeShort(2); out.writeShort(1)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_COPYRECT)
        out.writeShort(1); out.writeShort(2)

        val count = decoder.decodeFramebufferUpdate(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, count)
        assertEquals(0xFFFF0000.toInt(), decoder.pixelAt(1, 2))
        assertEquals(0xFF00FF00.toInt(), decoder.pixelAt(2, 2))
        assertEquals(0xFFFF0000.toInt(), decoder.pixelAt(4, 5))
        assertEquals(0xFF00FF00.toInt(), decoder.pixelAt(5, 5))
    }

    @Test
    fun decodeRreHextileZlibAndDesktopSize() {
        val decoder = VncRfbFramebufferDecoder(16, 16)
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        out.writeByte(0)
        out.writeShort(4)

        // 1. RRE 4x4 at (0,0) blue background + 1x1 white subrect at (1,1)
        out.writeShort(0); out.writeShort(0); out.writeShort(4); out.writeShort(4)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_RRE)
        out.writeInt(1)
        writeBgrx(out, 0x00, 0x00, 0xFF)
        writeBgrx(out, 0xFF, 0xFF, 0xFF)
        out.writeShort(1); out.writeShort(1); out.writeShort(1); out.writeShort(1)

        // 2. Hextile 4x4 at (4,0): background yellow
        out.writeShort(4); out.writeShort(0); out.writeShort(4); out.writeShort(4)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_HEXTILE)
        out.writeByte(0x02) // BackgroundSpecified
        writeBgrx(out, 0xFF, 0xFF, 0x00)

        // 3. Zlib 1x1 at (8,0): cyan pixel
        val rawPixel = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00)
        val deflater = Deflater()
        deflater.setInput(rawPixel)
        deflater.finish()
        val compressed = ByteArray(64)
        val compLen = deflater.deflate(compressed)
        deflater.end()
        out.writeShort(8); out.writeShort(0); out.writeShort(1); out.writeShort(1)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_ZLIB)
        out.writeInt(compLen)
        out.write(compressed, 0, compLen)

        // 4. DesktopSize resize to 32x24
        out.writeShort(0); out.writeShort(0); out.writeShort(32); out.writeShort(24)
        out.writeInt(VncRfbFramebufferDecoder.ENCODING_DESKTOP_SIZE)

        val count = decoder.decodeFramebufferUpdate(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(4, count)
        assertEquals(32, decoder.width)
        assertEquals(24, decoder.height)
        assertEquals(0xFF0000FF.toInt(), decoder.pixelAt(0, 0))
        assertEquals(0xFFFFFFFF.toInt(), decoder.pixelAt(1, 1))
        assertEquals(0xFFFFFF00.toInt(), decoder.pixelAt(5, 1))
        assertEquals(0xFF00FFFF.toInt(), decoder.pixelAt(8, 0))
    }
}
