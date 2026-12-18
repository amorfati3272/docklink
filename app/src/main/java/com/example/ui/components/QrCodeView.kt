package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Zero-dependency pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1–6).
 * Supports payloads up to 134 UTF-8 bytes (ideal for LAN/Tailscale Web Hub URLs with auto-PIN).
 */
object QrCodeEncoder {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray
    )

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 26, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 44, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 70, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 100, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 134, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 172, 136, 18, 2, intArrayOf(6, 34))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        // Byte mode header = 4-bit mode (0100) + 8-bit length (for V1..V6) = 12 bits -> 2 bytes overhead
        val spec = VERSIONS.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: return null

        val dataCodewords = buildDataCodewords(bytes, spec.dataCodewords)
        val finalCodewords = interleaveWithEcc(dataCodewords, spec)

        val size = spec.size
        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        drawFunctionPatterns(baseModules, isFunction, spec)
        placeCodewords(baseModules, isFunction, finalCodewords)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestMatrix = baseModules

        for (mask in 0..7) {
            val candidate = Array(size) { r -> baseModules[r].copyOf() }
            applyMask(candidate, isFunction, mask)
            drawFormatBits(candidate, mask)
            val penalty = computePenalty(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestMatrix = candidate
            }
        }
        // Keep bestMask referenced cleanly
        if (bestMask < 0) return null
        return bestMatrix
    }

    private fun buildDataCodewords(payload: ByteArray, capacity: Int): ByteArray {
        val bits = ArrayList<Boolean>(capacity * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }

        appendBits(0b0100, 4) // Byte mode indicator
        appendBits(payload.size, 8) // Character count indicator (Versions 1..9)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxBits = capacity * 8
        val terminatorLen = minOf(4, maxBits - bits.size)
        appendBits(0, terminatorLen)

        while (bits.size % 8 != 0) bits.add(false)

        val out = ByteArray(capacity)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or if (bits[i * 8 + b]) 1 else 0
            }
            out[i] = v.toByte()
        }
        var padIdx = 0
        for (i in byteCount until capacity) {
            out[i] = if (padIdx % 2 == 0) 0xEC.toByte() else 0x11.toByte()
            padIdx++
        }
        return out
    }

    private fun interleaveWithEcc(data: ByteArray, spec: VersionSpec): ByteArray {
        val blocks = spec.numBlocks
        val blockDataSize = spec.dataCodewords / blocks
        val gen = rsGeneratorPoly(spec.ecPerBlock)

        val dataBlocks = Array(blocks) { idx ->
            data.copyOfRange(idx * blockDataSize, (idx + 1) * blockDataSize)
        }
        val ecBlocks = Array(blocks) { idx ->
            rsComputeRemainder(dataBlocks[idx], gen)
        }

        val result = ByteArray(spec.totalCodewords)
        var pos = 0
        for (i in 0 until blockDataSize) {
            for (b in 0 until blocks) {
                result[pos++] = dataBlocks[b][i]
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (b in 0 until blocks) {
                result[pos++] = ecBlocks[b][i]
            }
        }
        return result
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeRemainder(data: ByteArray, gen: IntArray): ByteArray {
        val degree = gen.size - 1
        val rem = IntArray(degree)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, degree - 1)
            rem[degree - 1] = 0
            if (factor != 0) {
                for (j in 0 until degree) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return ByteArray(degree) { rem[it].toByte() }
    }

    private fun drawFunctionPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        spec: VersionSpec
    ) {
        val size = spec.size

        fun setFn(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        // Finder patterns + separators (top-left, top-right, bottom-left)
        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
                        )
                    setFn(r, c, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            setFn(6, i, dark)
            setFn(i, 6, dark)
        }

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                val overlapsFinder = (cy <= 8 && cx <= 8) ||
                    (cy <= 8 && cx >= size - 9) ||
                    (cy >= size - 9 && cx <= 8)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFn(cy + dr, cx + dc, dist != 1)
                    }
                }
            }
        }

        // Reserve format info areas (filled later per mask)
        for (i in 0..8) {
            if (i != 6) {
                setFn(8, i, false)
                setFn(i, 8, false)
            }
        }
        for (i in 0 until 8) {
            setFn(8, size - 1 - i, false)
        }
        for (i in 0 until 7) {
            setFn(size - 1 - i, 8, false)
        }

        // Dark module
        setFn(size - 8, 8, true)
    }

    private fun placeCodewords(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        codewords: ByteArray
    ) {
        val size = modules.size
        val totalBits = codewords.size * 8
        var bitIndex = 0
        var col = size - 1
        var upward = true

        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[row][c]) {
                        val dark = if (bitIndex < totalBits) {
                            val byteVal = codewords[bitIndex ushr 3].toInt() and 0xFF
                            ((byteVal ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[row][c] = dark
                        bitIndex++
                    }
                }
            }
            col -= 2
            upward = !upward
        }
    }

    private fun applyMask(modules: Array<BooleanArray>, isFunction: Array<BooleanArray>, mask: Int) {
        val size = modules.size
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (isFunction[r][c]) continue
                val invert = when (mask) {
                    0 -> (r + c) % 2 == 0
                    1 -> r % 2 == 0
                    2 -> c % 3 == 0
                    3 -> (r + c) % 3 == 0
                    4 -> (r / 2 + c / 3) % 2 == 0
                    5 -> (r * c) % 2 + (r * c) % 3 == 0
                    6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
                    7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
                    else -> false
                }
                if (invert) modules[r][c] = !modules[r][c]
            }
        }
    }

    private fun drawFormatBits(modules: Array<BooleanArray>, mask: Int) {
        val size = modules.size
        // ECC Level L = 0b01
        val data = (0b01 shl 3) or (mask and 0x07)
        var rem = data shl 10
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (0x537 shl (i - 10))
            }
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bitAt(idx: Int): Boolean = ((bits ushr idx) and 1) != 0

        // Copy 1: around top-left finder
        for (i in 0..5) modules[8][i] = bitAt(14 - i)
        modules[8][7] = bitAt(8)
        modules[8][8] = bitAt(7)
        modules[7][8] = bitAt(6)
        for (i in 0..5) modules[5 - i][8] = bitAt(5 - i)

        // Copy 2: bottom-left and top-right
        for (i in 0..6) modules[size - 1 - i][8] = bitAt(14 - i)
        for (i in 0..7) modules[8][size - 8 + i] = bitAt(7 - i)
    }

    private fun computePenalty(modules: Array<BooleanArray>): Int {
        val n = modules.size
        var score = 0

        // Rule 1: adjacent modules in same color (rows & cols)
        for (r in 0 until n) {
            var runColor = modules[r][0]
            var runLen = 1
            for (c in 1 until n) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (c in 0 until n) {
            var runColor = modules[0][c]
            var runLen = 1
            for (r in 1 until n) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks of same color
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val color = modules[r][c]
                if (modules[r][c + 1] == color && modules[r + 1][c] == color && modules[r + 1][c + 1] == color) {
                    score += 3
                }
            }
        }

        // Rule 4: dark/light balance
        var darkCount = 0
        for (r in 0 until n) for (c in 0 until n) if (modules[r][c]) darkCount++
        val total = n * n
        val k = kotlin.math.abs(darkCount * 20 - total * 10) / total
        score += k * 10

        return score
    }
}

@Composable
fun QrCodeCard(
    payload: String,
    caption: String,
    modifier: Modifier = Modifier,
    qrSize: Dp = 184.dp
) {
    val matrix = remember(payload) { QrCodeEncoder.encode(payload) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (matrix != null) {
            Box(
                modifier = Modifier
                    .size(qrSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(12.dp)
                    .semantics { contentDescription = "QR code for $caption" }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                ) {
                    val count = matrix.size
                    val cell = size.width / count.toFloat()
                    drawRect(color = Color.White, size = size)
                    for (r in 0 until count) {
                        for (c in 0 until count) {
                            if (matrix[r][c]) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell + 0.5f, cell + 0.5f)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
