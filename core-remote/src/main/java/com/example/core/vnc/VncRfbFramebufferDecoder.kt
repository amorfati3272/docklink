package com.example.core.vnc

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.util.zip.Inflater

/**
 * Pure-Kotlin RFB 3.8 (RFC 6143) framebuffer decoder supporting 32-bit little-endian BGRX pixels
 * (`redShift=16, greenShift=8, blueShift=0`), decoding:
 * - Raw (0)
 * - CopyRect (1)
 * - RRE (2)
 * - Hextile (5)
 * - Zlib (6)
 * - DesktopSize pseudo-encoding (-223)
 *
 * Output pixel buffer is packed `ARGB_8888` ints (`0xFFRRGGBB`) ready for `Bitmap.setPixels(...)`.
 */
class VncRfbFramebufferDecoder(
    initialWidth: Int = 1280,
    initialHeight: Int = 720
) {
    var width: Int = initialWidth.coerceIn(1, MAX_DIM)
        private set
    var height: Int = initialHeight.coerceIn(1, MAX_DIM)
        private set

    private var pixels: IntArray = IntArray(width * height) { OPAQUE_BLACK }
    private val zlibInflater = Inflater()
    private var rowScratch = ByteArray(width * 4)

    fun resize(newWidth: Int, newHeight: Int) {
        val w = newWidth.coerceIn(1, MAX_DIM)
        val h = newHeight.coerceIn(1, MAX_DIM)
        if (w == width && h == height) return
        val next = IntArray(w * h) { OPAQUE_BLACK }
        val copyW = minOf(width, w)
        val copyH = minOf(height, h)
        for (row in 0 until copyH) {
            System.arraycopy(pixels, row * width, next, row * w, copyW)
        }
        width = w
        height = h
        pixels = next
        if (rowScratch.size < w * 4) {
            rowScratch = ByteArray(w * 4)
        }
    }

    fun snapshotPixels(): IntArray = pixels.copyOf()

    fun pixelAt(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height) return OPAQUE_BLACK
        return pixels[y * width + x]
    }

    /**
     * Reads and applies a single RFB `FramebufferUpdate` body (after the message-type byte `0`
     * has already been consumed). Returns the number of rectangles decoded.
     */
    fun decodeFramebufferUpdate(input: InputStream): Int {
        val data = if (input is DataInputStream) input else DataInputStream(input)
        data.readUnsignedByte() // padding
        val rectCount = data.readUnsignedShort()
        repeat(rectCount) {
            val rx = data.readUnsignedShort()
            val ry = data.readUnsignedShort()
            val rw = data.readUnsignedShort()
            val rh = data.readUnsignedShort()
            val encoding = data.readInt()
            when (encoding) {
                ENCODING_RAW -> decodeRawRect(data, rx, ry, rw, rh)
                ENCODING_COPYRECT -> decodeCopyRect(data, rx, ry, rw, rh)
                ENCODING_RRE -> decodeRreRect(data, rx, ry, rw, rh)
                ENCODING_HEXTILE -> decodeHextileRect(data, rx, ry, rw, rh)
                ENCODING_ZLIB -> decodeZlibRect(data, rx, ry, rw, rh)
                ENCODING_DESKTOP_SIZE -> resize(rw, rh)
                else -> throw IllegalStateException("Unsupported RFB encoding: $encoding")
            }
        }
        return rectCount
    }

    private fun decodeRawRect(data: DataInputStream, rx: Int, ry: Int, rw: Int, rh: Int) {
        if (rw <= 0 || rh <= 0) return
        val rowBytes = rw * 4
        if (rowScratch.size < rowBytes) {
            rowScratch = ByteArray(rowBytes)
        }
        for (dy in 0 until rh) {
            data.readFully(rowScratch, 0, rowBytes)
            val py = ry + dy
            if (py !in 0 until height) continue
            val rowOffset = py * width
            for (dx in 0 until rw) {
                val px = rx + dx
                if (px !in 0 until width) continue
                pixels[rowOffset + px] = bgrxToArgb(rowScratch, dx * 4)
            }
        }
    }

    private fun decodeCopyRect(data: DataInputStream, rx: Int, ry: Int, rw: Int, rh: Int) {
        val srcX = data.readUnsignedShort()
        val srcY = data.readUnsignedShort()
        if (rw <= 0 || rh <= 0) return
        val temp = IntArray(rw * rh)
        for (dy in 0 until rh) {
            val sy = srcY + dy
            if (sy !in 0 until height) continue
            val srcRow = sy * width
            for (dx in 0 until rw) {
                val sx = srcX + dx
                if (sx in 0 until width) {
                    temp[dy * rw + dx] = pixels[srcRow + sx]
                }
            }
        }
        for (dy in 0 until rh) {
            val py = ry + dy
            if (py !in 0 until height) continue
            val dstRow = py * width
            for (dx in 0 until rw) {
                val px = rx + dx
                if (px in 0 until width) {
                    pixels[dstRow + px] = temp[dy * rw + dx]
                }
            }
        }
    }

    private fun decodeRreRect(data: DataInputStream, rx: Int, ry: Int, rw: Int, rh: Int) {
        val subrectCount = data.readInt()
        val bg = readPixel(data)
        fillRect(rx, ry, rw, rh, bg)
        repeat(subrectCount.coerceAtLeast(0)) {
            val color = readPixel(data)
            val sx = data.readUnsignedShort()
            val sy = data.readUnsignedShort()
            val sw = data.readUnsignedShort()
            val sh = data.readUnsignedShort()
            fillRect(rx + sx, ry + sy, sw, sh, color)
        }
    }

    private fun decodeHextileRect(data: DataInputStream, rx: Int, ry: Int, rw: Int, rh: Int) {
        var bg = OPAQUE_BLACK
        var fg = OPAQUE_BLACK
        var ty = ry
        val endY = ry + rh
        val endX = rx + rw
        while (ty < endY) {
            val tileH = minOf(16, endY - ty)
            var tx = rx
            while (tx < endX) {
                val tileW = minOf(16, endX - tx)
                val subencoding = data.readUnsignedByte()
                if ((subencoding and HEXTILE_RAW) != 0) {
                    decodeRawRect(data, tx, ty, tileW, tileH)
                } else {
                    if ((subencoding and HEXTILE_BG_SPECIFIED) != 0) {
                        bg = readPixel(data)
                    }
                    fillRect(tx, ty, tileW, tileH, bg)
                    if ((subencoding and HEXTILE_FG_SPECIFIED) != 0) {
                        fg = readPixel(data)
                    }
                    if ((subencoding and HEXTILE_ANY_SUBRECTS) != 0) {
                        val nSub = data.readUnsignedByte()
                        val colored = (subencoding and HEXTILE_SUBRECTS_COLOURED) != 0
                        repeat(nSub) {
                            val color = if (colored) readPixel(data) else fg
                            val xy = data.readUnsignedByte()
                            val wh = data.readUnsignedByte()
                            val sx = (xy ushr 4) and 0x0F
                            val sy = xy and 0x0F
                            val sw = ((wh ushr 4) and 0x0F) + 1
                            val sh = (wh and 0x0F) + 1
                            fillRect(tx + sx, ty + sy, sw, sh, color)
                        }
                    }
                }
                tx += tileW
            }
            ty += tileH
        }
    }

    private fun decodeZlibRect(data: DataInputStream, rx: Int, ry: Int, rw: Int, rh: Int) {
        val compressedLen = data.readInt()
        if (compressedLen < 0 || compressedLen > MAX_ZLIB_BLOCK) {
            throw IllegalStateException("Invalid RFB Zlib block size: $compressedLen")
        }
        if (compressedLen == 0) return
        val compressed = ByteArray(compressedLen)
        data.readFully(compressed)
        if (rw <= 0 || rh <= 0) return
        val expectedRawBytes = rw * rh * 4
        if (expectedRawBytes <= 0) return
        val raw = ByteArray(expectedRawBytes)
        zlibInflater.setInput(compressed)
        var offset = 0
        while (offset < expectedRawBytes) {
            val produced = zlibInflater.inflate(raw, offset, expectedRawBytes - offset)
            if (produced <= 0) {
                if (zlibInflater.needsInput() || zlibInflater.finished()) break
                throw EOFException("Truncated RFB Zlib rectangle")
            }
            offset += produced
        }
        var srcIndex = 0
        for (dy in 0 until rh) {
            val py = ry + dy
            if (py !in 0 until height) {
                srcIndex += rw * 4
                continue
            }
            val rowOffset = py * width
            for (dx in 0 until rw) {
                val px = rx + dx
                if (px in 0 until width && srcIndex + 3 < offset) {
                    pixels[rowOffset + px] = bgrxToArgb(raw, srcIndex)
                }
                srcIndex += 4
            }
        }
    }

    private fun readPixel(data: DataInputStream): Int {
        val b = data.readUnsignedByte()
        val g = data.readUnsignedByte()
        val r = data.readUnsignedByte()
        data.readUnsignedByte() // padding
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun bgrxToArgb(buf: ByteArray, offset: Int): Int {
        val b = buf[offset].toInt() and 0xFF
        val g = buf[offset + 1].toInt() and 0xFF
        val r = buf[offset + 2].toInt() and 0xFF
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun fillRect(rx: Int, ry: Int, rw: Int, rh: Int, argb: Int) {
        val x0 = rx.coerceIn(0, width)
        val y0 = ry.coerceIn(0, height)
        val x1 = (rx + rw).coerceIn(0, width)
        val y1 = (ry + rh).coerceIn(0, height)
        if (x0 >= x1 || y0 >= y1) return
        for (y in y0 until y1) {
            pixels.fill(argb, y * width + x0, y * width + x1)
        }
    }

    fun reset() {
        zlibInflater.reset()
        pixels.fill(OPAQUE_BLACK)
    }

    fun release() {
        zlibInflater.end()
    }

    companion object {
        const val ENCODING_RAW = 0
        const val ENCODING_COPYRECT = 1
        const val ENCODING_RRE = 2
        const val ENCODING_HEXTILE = 5
        const val ENCODING_ZLIB = 6
        const val ENCODING_DESKTOP_SIZE = -223

        private const val HEXTILE_RAW = 1
        private const val HEXTILE_BG_SPECIFIED = 2
        private const val HEXTILE_FG_SPECIFIED = 4
        private const val HEXTILE_ANY_SUBRECTS = 8
        private const val HEXTILE_SUBRECTS_COLOURED = 16

        private const val OPAQUE_BLACK = 0xFF000000.toInt()
        private const val MAX_DIM = 8192
        private const val MAX_ZLIB_BLOCK = 16 * 1024 * 1024

        /**
         * Builds an RFB `SetPixelFormat` (msg 0) message requesting 32bpp, depth 24,
         * little-endian BGRX (`redShift=16, greenShift=8, blueShift=0`).
         */
        fun buildSetPixelFormat32Bpp(): ByteArray = byteArrayOf(
            0, 0, 0, 0, // msg type 0 + 3 padding bytes
            32, // bits-per-pixel
            24, // depth
            0,  // big-endian-flag = 0 (little-endian)
            1,  // true-colour-flag = 1
            0, 0xFF.toByte(), // red-max = 255
            0, 0xFF.toByte(), // green-max = 255
            0, 0xFF.toByte(), // blue-max = 255
            16, // red-shift
            8,  // green-shift
            0,  // blue-shift
            0, 0, 0 // padding
        )

        /** Builds an RFB `SetEncodings` (msg 2) message for the ordered list of encodings. */
        fun buildSetEncodings(encodings: IntArray): ByteArray {
            val out = ByteArray(4 + encodings.size * 4)
            out[0] = 2
            out[1] = 0
            out[2] = ((encodings.size ushr 8) and 0xFF).toByte()
            out[3] = (encodings.size and 0xFF).toByte()
            var idx = 4
            for (enc in encodings) {
                out[idx++] = ((enc ushr 24) and 0xFF).toByte()
                out[idx++] = ((enc ushr 16) and 0xFF).toByte()
                out[idx++] = ((enc ushr 8) and 0xFF).toByte()
                out[idx++] = (enc and 0xFF).toByte()
            }
            return out
        }

        /** Builds an RFB `FramebufferUpdateRequest` (msg 3). */
        fun buildFramebufferUpdateRequest(
            incremental: Boolean,
            x: Int,
            y: Int,
            width: Int,
            height: Int
        ): ByteArray = byteArrayOf(
            3,
            if (incremental) 1 else 0,
            ((x ushr 8) and 0xFF).toByte(),
            (x and 0xFF).toByte(),
            ((y ushr 8) and 0xFF).toByte(),
            (y and 0xFF).toByte(),
            ((width ushr 8) and 0xFF).toByte(),
            (width and 0xFF).toByte(),
            ((height ushr 8) and 0xFF).toByte(),
            (height and 0xFF).toByte()
        )
    }
}
