package com.example.core.rdp

/**
 * Pure-Kotlin RDP Bitmap RLE & raw pixel decoder (MS-RDPBCGR §2.2.9.1.1.3.1.2.4 & §3.1.9).
 * Blits decoded ARGB_8888 rectangles directly into the persistent desktop pixel buffer.
 */
internal class RdpFramebuffer(initialWidth: Int, initialHeight: Int) {
    var width: Int = initialWidth.coerceIn(320, 3840)
        private set
    var height: Int = initialHeight.coerceIn(240, 2160)
        private set

    private var pixels: IntArray = IntArray(width * height) { 0xFF101418.toInt() }

    @Synchronized
    fun resize(newWidth: Int, newHeight: Int) {
        val w = newWidth.coerceIn(320, 3840)
        val h = newHeight.coerceIn(240, 2160)
        if (w == width && h == height) return
        width = w
        height = h
        pixels = IntArray(w * h) { 0xFF101418.toInt() }
    }

    @Synchronized
    fun snapshot(): IntArray = pixels.copyOf()

    @Synchronized
    fun applyBitmapUpdateRect(
        destLeft: Int,
        destTop: Int,
        destRight: Int,
        destBottom: Int,
        bitmapWidth: Int,
        bitmapHeight: Int,
        bpp: Int,
        flags: Int,
        data: ByteArray,
        offset: Int,
        length: Int
    ) {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || length <= 0 || offset + length > data.size) return
        val compressed = (flags and 0x0001) != 0
        val noCompressionHeader = (flags and 0x0400) != 0
        var srcOffset = offset
        var srcLen = length

        if (compressed && !noCompressionHeader && srcLen >= 8) {
            // Skip 8-byte TS_CD_HEADER (cbCompFirstRowSize, cbCompMainBodySize, cbScanWidth, cbUncompressedSize)
            srcOffset += 8
            srcLen -= 8
        }

        val rectPixels = when {
            !compressed -> decodeUncompressed(bitmapWidth, bitmapHeight, bpp, data, srcOffset, srcLen)
            bpp <= 16 -> RdpRleDecoder.decompress16(bitmapWidth, bitmapHeight, data, srcOffset, srcLen, isRgb555 = bpp == 15)
            bpp == 24 -> RdpRleDecoder.decompress24(bitmapWidth, bitmapHeight, data, srcOffset, srcLen)
            else -> RdpRleDecoder.decompress32(bitmapWidth, bitmapHeight, data, srcOffset, srcLen)
        } ?: return

        val rectW = (destRight - destLeft + 1).coerceAtLeast(1)
        val rectH = (destBottom - destTop + 1).coerceAtLeast(1)
        val copyW = minOf(rectW, bitmapWidth, (width - destLeft).coerceAtLeast(0))
        val copyH = minOf(rectH, bitmapHeight, (height - destTop).coerceAtLeast(0))
        if (copyW <= 0 || copyH <= 0 || destLeft < 0 || destTop < 0) return

        for (y in 0 until copyH) {
            val srcRow = y * bitmapWidth
            val dstRow = (destTop + y) * width + destLeft
            System.arraycopy(rectPixels, srcRow, pixels, dstRow, copyW)
        }
    }

    private fun decodeUncompressed(
        w: Int,
        h: Int,
        bpp: Int,
        data: ByteArray,
        offset: Int,
        length: Int
    ): IntArray? {
        val bytesPerPx = when (bpp) {
            15, 16 -> 2
            24 -> 3
            32 -> 4
            else -> return null
        }
        val stride = w * bytesPerPx
        if (length < stride * h) return null
        val out = IntArray(w * h)
        // Standard uncompressed RDP bitmaps are bottom-up unless explicitly top-down.
        for (y in 0 until h) {
            val srcRow = offset + (h - 1 - y) * stride
            val dstRow = y * w
            for (x in 0 until w) {
                val p = srcRow + x * bytesPerPx
                out[dstRow + x] = when (bpp) {
                    15 -> {
                        val v = (data[p].toInt() and 0xFF) or ((data[p + 1].toInt() and 0xFF) shl 8)
                        RdpRleDecoder.rgb555ToArgb(v)
                    }
                    16 -> {
                        val v = (data[p].toInt() and 0xFF) or ((data[p + 1].toInt() and 0xFF) shl 8)
                        RdpRleDecoder.rgb565ToArgb(v)
                    }
                    24 -> {
                        val b = data[p].toInt() and 0xFF
                        val g = data[p + 1].toInt() and 0xFF
                        val r = data[p + 2].toInt() and 0xFF
                        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    else -> {
                        val b = data[p].toInt() and 0xFF
                        val g = data[p + 1].toInt() and 0xFF
                        val r = data[p + 2].toInt() and 0xFF
                        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
            }
        }
        return out
    }
}

internal object RdpRleDecoder {
    fun rgb555ToArgb(v: Int): Int {
        val r = ((v ushr 10) and 0x1F) * 255 / 31
        val g = ((v ushr 5) and 0x1F) * 255 / 31
        val b = (v and 0x1F) * 255 / 31
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun rgb565ToArgb(v: Int): Int {
        val r = ((v ushr 11) and 0x1F) * 255 / 31
        val g = ((v ushr 5) and 0x3F) * 255 / 63
        val b = (v and 0x1F) * 255 / 31
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun decompress16(w: Int, h: Int, data: ByteArray, offset: Int, length: Int, isRgb555: Boolean = false): IntArray? {
        val raw = IntArray(w * h)
        var pos = offset
        val end = offset + length
        var row = 0
        var col = 0
        var fgColor = 0xFFFF
        var insertFg = false

        fun readU16(): Int {
            if (pos + 2 > end) return 0
            val v = (data[pos].toInt() and 0xFF) or ((data[pos + 1].toInt() and 0xFF) shl 8)
            pos += 2
            return v
        }

        fun writePx(v: Int) {
            if (row < h && col < w) {
                raw[row * w + col] = v
            }
            col++
            if (col >= w) {
                col = 0
                row++
            }
        }

        while (pos < end && row < h) {
            val header = data[pos++].toInt() and 0xFF
            val code = header ushr 5
            val runLen: Int
            when (code) {
                0 -> { // REGULAR_BG_RUN
                    val count = header and 0x1F
                    runLen = if (count == 0) (data[pos++].toInt() and 0xFF) + 32 else count
                    if (insertFg) {
                        val up = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                        writePx(up xor fgColor)
                        repeat((runLen - 1).coerceAtLeast(0)) {
                            val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                            writePx(p)
                        }
                    } else {
                        repeat(runLen) {
                            val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                            writePx(p)
                        }
                    }
                    insertFg = true
                }
                1 -> { // REGULAR_FG_RUN
                    val count = header and 0x1F
                    runLen = if (count == 0) (data[pos++].toInt() and 0xFF) + 32 else count
                    insertFg = false
                    repeat(runLen) {
                        val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                        writePx(p xor fgColor)
                    }
                }
                2 -> { // REGULAR_FGBG_IMAGE
                    val count = header and 0x1F
                    val total = if (count == 0) ((data[pos++].toInt() and 0xFF) + 1) * 8 else count * 8
                    insertFg = false
                    var left = total
                    while (left > 0 && pos < end && row < h) {
                        val mask = data[pos++].toInt() and 0xFF
                        val bits = minOf(8, left)
                        for (b in 0 until bits) {
                            val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                            writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                        }
                        left -= bits
                    }
                }
                3 -> { // REGULAR_COLOR_RUN
                    val count = header and 0x1F
                    runLen = if (count == 0) (data[pos++].toInt() and 0xFF) + 32 else count
                    insertFg = false
                    val c = readU16()
                    repeat(runLen) { writePx(c) }
                }
                4 -> { // REGULAR_COLOR_IMAGE
                    val count = header and 0x1F
                    runLen = if (count == 0) (data[pos++].toInt() and 0xFF) + 32 else count
                    insertFg = false
                    repeat(runLen) { writePx(readU16()) }
                }
                5 -> { // MEGA_MEGA / special 5-bit forms (101xxxxx or 0xF*)
                    insertFg = false
                    val low = header and 0x1F
                    if (low == 0x1C) { // LITE_SET_FG_FGBG_IMAGE
                        val c = data[pos++].toInt() and 0xFF
                        val total = if (c == 0) ((data[pos++].toInt() and 0xFF) + 1) * 8 else c * 8
                        fgColor = readU16()
                        var left = total
                        while (left > 0 && pos < end && row < h) {
                            val mask = data[pos++].toInt() and 0xFF
                            val bits = minOf(8, left)
                            for (b in 0 until bits) {
                                val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                                writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                            }
                            left -= bits
                        }
                    } else {
                        fgColor = readU16()
                        val cnt = if (low == 0) (data[pos++].toInt() and 0xFF) + 16 else low
                        repeat(cnt) {
                            val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                            writePx(p xor fgColor)
                        }
                    }
                }
                6 -> { // LITE_SET_FG_FGBG / DITHERED
                    val low = header and 0x0F
                    insertFg = false
                    if ((header and 0x10) == 0) {
                        val cnt = if (low == 0) (data[pos++].toInt() and 0xFF) + 16 else low
                        val c1 = readU16(); val c2 = readU16()
                        repeat(cnt) { writePx(c1); writePx(c2) }
                    } else {
                        val cnt = if (low == 0) ((data[pos++].toInt() and 0xFF) + 1) * 8 else low * 8
                        fgColor = readU16()
                        var left = cnt
                        while (left > 0 && pos < end && row < h) {
                            val mask = data[pos++].toInt() and 0xFF
                            val bits = minOf(8, left)
                            for (b in 0 until bits) {
                                val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                                writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                            }
                            left -= bits
                        }
                    }
                }
                else -> { // Extended codes (header 0xE0..0xFF)
                    insertFg = false
                    when (header) {
                        0xF0 -> { // MEGA_MEGA_BG_RUN
                            val cnt = readU16()
                            repeat(cnt) { writePx(if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) }
                        }
                        0xF1 -> { // MEGA_MEGA_FG_RUN
                            val cnt = readU16()
                            repeat(cnt) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) }
                        }
                        0xF2 -> { // MEGA_MEGA_FGBG_IMAGE
                            var left = readU16()
                            while (left > 0 && pos < end && row < h) {
                                val mask = data[pos++].toInt() and 0xFF
                                val bits = minOf(8, left)
                                for (b in 0 until bits) {
                                    val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                                    writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                                }
                                left -= bits
                            }
                        }
                        0xF3 -> { // MEGA_MEGA_COLOR_RUN
                            val cnt = readU16(); val c = readU16()
                            repeat(cnt) { writePx(c) }
                        }
                        0xF4 -> { // MEGA_MEGA_COLOR_IMAGE
                            val cnt = readU16()
                            repeat(cnt) { writePx(readU16()) }
                        }
                        0xF6 -> { // MEGA_MEGA_SET_FG_RUN
                            val cnt = readU16(); fgColor = readU16()
                            repeat(cnt) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) }
                        }
                        0xF7 -> { // MEGA_MEGA_SET_FGBG_IMAGE
                            var left = readU16(); fgColor = readU16()
                            while (left > 0 && pos < end && row < h) {
                                val mask = data[pos++].toInt() and 0xFF
                                val bits = minOf(8, left)
                                for (b in 0 until bits) {
                                    val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                                    writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                                }
                                left -= bits
                            }
                        }
                        0xF8 -> { // MEGA_MEGA_DITHERED_RUN
                            val cnt = readU16(); val c1 = readU16(); val c2 = readU16()
                            repeat(cnt) { writePx(c1); writePx(c2) }
                        }
                        0xF9 -> writePx(0x0000) // SPECIAL_FGBG_1 (black)
                        0xFA -> writePx(0xFFFF) // SPECIAL_FGBG_2 (white)
                        0xFD -> writePx(0xFFFF) // WHITE
                        0xFE -> writePx(0x0000) // BLACK
                        else -> break
                    }
                }
            }
        }

        // Convert bottom-up RGB555/565 into top-down ARGB_8888
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val srcRow = (h - 1 - y) * w
            val dstRow = y * w
            for (x in 0 until w) {
                val px = raw[srcRow + x]
                out[dstRow + x] = if (isRgb555) rgb555ToArgb(px) else rgb565ToArgb(px)
            }
        }
        return out
    }

    fun decompress24(w: Int, h: Int, data: ByteArray, offset: Int, length: Int): IntArray? {
        val raw = IntArray(w * h)
        var pos = offset
        val end = offset + length
        var row = 0
        var col = 0
        var fgColor = 0xFFFFFF
        var insertFg = false

        fun readU16(): Int {
            if (pos + 2 > end) return 0
            val v = (data[pos].toInt() and 0xFF) or ((data[pos + 1].toInt() and 0xFF) shl 8)
            pos += 2
            return v
        }

        fun readRgb24(): Int {
            if (pos + 3 > end) return 0
            val b = data[pos].toInt() and 0xFF
            val g = data[pos + 1].toInt() and 0xFF
            val r = data[pos + 2].toInt() and 0xFF
            pos += 3
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        fun writePx(v: Int) {
            if (row < h && col < w) raw[row * w + col] = v or (0xFF shl 24)
            col++
            if (col >= w) {
                col = 0; row++
            }
        }

        while (pos < end && row < h) {
            val header = data[pos++].toInt() and 0xFF
            val code = header ushr 5
            when (code) {
                0 -> {
                    val c = header and 0x1F
                    val runLen = if (c == 0) (data[pos++].toInt() and 0xFF) + 32 else c
                    if (insertFg) {
                        val up = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                        writePx(up xor fgColor)
                        repeat((runLen - 1).coerceAtLeast(0)) { writePx(if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) }
                    } else {
                        repeat(runLen) { writePx(if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) }
                    }
                    insertFg = true
                }
                1 -> {
                    val c = header and 0x1F
                    val runLen = if (c == 0) (data[pos++].toInt() and 0xFF) + 32 else c
                    insertFg = false
                    repeat(runLen) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) }
                }
                2 -> {
                    val c = header and 0x1F
                    var left = if (c == 0) ((data[pos++].toInt() and 0xFF) + 1) * 8 else c * 8
                    insertFg = false
                    while (left > 0 && pos < end && row < h) {
                        val mask = data[pos++].toInt() and 0xFF
                        val bits = minOf(8, left)
                        for (b in 0 until bits) {
                            val p = if (row > 0 && col < w) raw[(row - 1) * w + col] else 0
                            writePx(if (((mask ushr b) and 1) != 0) p xor fgColor else p)
                        }
                        left -= bits
                    }
                }
                3 -> {
                    val c = header and 0x1F
                    val runLen = if (c == 0) (data[pos++].toInt() and 0xFF) + 32 else c
                    insertFg = false
                    val rgb = readRgb24()
                    repeat(runLen) { writePx(rgb) }
                }
                4 -> {
                    val c = header and 0x1F
                    val runLen = if (c == 0) (data[pos++].toInt() and 0xFF) + 32 else c
                    insertFg = false
                    repeat(runLen) { writePx(readRgb24()) }
                }
                5, 6 -> {
                    insertFg = false
                    val low = header and 0x0F
                    if (code == 6 && (header and 0x10) == 0) {
                        val cnt = if (low == 0) (data[pos++].toInt() and 0xFF) + 16 else low
                        val c1 = readRgb24(); val c2 = readRgb24()
                        repeat(cnt) { writePx(c1); writePx(c2) }
                    } else {
                        val cnt = if (low == 0) (data[pos++].toInt() and 0xFF) + 16 else low
                        fgColor = readRgb24()
                        repeat(cnt) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) }
                    }
                }
                else -> {
                    insertFg = false
                    when (header) {
                        0xF0 -> repeat(readU16()) { writePx(if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) }
                        0xF1 -> repeat(readU16()) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) }
                        0xF3 -> { val cnt = readU16(); val rgb = readRgb24(); repeat(cnt) { writePx(rgb) } }
                        0xF4 -> repeat(readU16()) { writePx(readRgb24()) }
                        0xF6 -> { val cnt = readU16(); fgColor = readRgb24(); repeat(cnt) { writePx((if (row > 0 && col < w) raw[(row - 1) * w + col] else 0) xor fgColor) } }
                        0xFD -> writePx(0xFFFFFFFF.toInt())
                        0xFE -> writePx(0xFF000000.toInt())
                        else -> break
                    }
                }
            }
        }
        val out = IntArray(w * h)
        for (y in 0 until h) {
            System.arraycopy(raw, (h - 1 - y) * w, out, y * w, w)
        }
        return out
    }

    /**
     * Decodes MS-RDPBCGR 32bpp compressed bitmap (RDP 6.0 planar RLE4 format header byte 0x10 / 0x00).
     */
    fun decompress32(w: Int, h: Int, data: ByteArray, offset: Int, length: Int): IntArray? {
        if (length < 2) return null
        val formatHdr = data[offset].toInt() and 0xFF
        val useRle = (formatHdr and 0x10) != 0
        val useCl = (formatHdr and 0x20) != 0
        val posStart = offset + 1
        val planeSize = w * h
        val end = offset + length

        val planes = Array(4) { IntArray(planeSize) } // A, R/Y, G/Co, B/Cg
        var pos = posStart

        for (p in 0 until 4) {
            val dst = planes[p]
            if (!useRle) {
                var idx = 0
                while (idx < planeSize && pos < end) {
                    dst[idx++] = data[pos++].toInt() and 0xFF
                }
            } else {
                var y = 0
                while (y < h && pos < end) {
                    var x = 0
                    var lastPx = 0
                    while (x < w && pos < end) {
                        val ctrl = data[pos++].toInt() and 0xFF
                        val rawLen = ctrl and 0x0F
                        val runOrRaw = ctrl ushr 4
                        if (rawLen == 0) {
                            // Special run: runOrRaw is repeat count + 16, or 1 if 0
                            val rCount = if (runOrRaw == 0) 16 else runOrRaw
                            val pxVal = if (y == 0) lastPx else dst[(y - 1) * w + x]
                            repeat(rCount.coerceAtMost(w - x)) {
                                dst[y * w + x] = pxVal
                                lastPx = pxVal
                                x++
                            }
                        } else {
                            // First emit rawLen raw deltas/bytes, then runOrRaw repeats
                            var idxRaw = 0
                            while (idxRaw < rawLen && x < w && pos < end) {
                                val delta = data[pos++].toInt() and 0xFF
                                val pxVal = if (y == 0) delta else ((dst[(y - 1) * w + x] + signedDelta(delta)) and 0xFF)
                                dst[y * w + x] = pxVal
                                lastPx = pxVal
                                x++
                                idxRaw++
                            }
                            if (runOrRaw > 0 && x < w) {
                                repeat(runOrRaw.coerceAtMost(w - x)) {
                                    val pxVal = if (y == 0) lastPx else dst[(y - 1) * w + x]
                                    dst[y * w + x] = pxVal
                                    x++
                                }
                            }
                        }
                    }
                    y++
                }
            }
        }

        val out = IntArray(planeSize)
        for (i in 0 until planeSize) {
            val r: Int
            val g: Int
            val b: Int
            if (useCl) {
                val yy = planes[1][i]
                val co = (planes[2][i].toByte()).toInt()
                val cg = (planes[3][i].toByte()).toInt()
                val tmp = yy - (cg shr 1)
                g = (tmp + cg).coerceIn(0, 255)
                b = (tmp - (co shr 1)).coerceIn(0, 255)
                r = (b + co).coerceIn(0, 255)
            } else {
                r = planes[1][i] and 0xFF
                g = planes[2][i] and 0xFF
                b = planes[3][i] and 0xFF
            }
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun signedDelta(encoded: Int): Int {
        val v = encoded and 0xFF
        return if ((v and 0x01) != 0) -(v ushr 1) - 1 else (v ushr 1)
    }
}
