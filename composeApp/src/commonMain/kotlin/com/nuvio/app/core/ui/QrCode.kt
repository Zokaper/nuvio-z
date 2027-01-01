package com.nuvio.app.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Nuvio Z: [text] as a QR code, dark on white whatever the theme. Draws nothing when it is too long. */
@Composable
internal fun NuvioQrCode(text: String, modifier: Modifier = Modifier) {
    val code = remember(text) { qrCodeOf(text) } ?: return
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(12.dp),
    ) {
        val cell = size.width / code.size
        code.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                // Whole pixels, or hairlines show between the squares.
                if (dark) {
                    val left = floor(x * cell)
                    val top = floor(y * cell)
                    drawRect(Color.Black, Offset(left, top), Size(ceil((x + 1) * cell) - left, ceil((y + 1) * cell) - top))
                }
            }
        }
    }
}

/**
 * The squares of a QR code for [text], true where dark, or null over 106 bytes. Only what a link needs:
 * byte mode, versions 1 to 5, error correction L - the sizes that are one block of data.
 */
internal fun qrCodeOf(text: String): List<BooleanArray>? {
    val bytes = text.encodeToByteArray()
    val version = (1..5).firstOrNull { bytes.size + 2 <= QR_DATA[it - 1] } ?: return null
    val size = 17 + 4 * version
    val dark = List(size) { BooleanArray(size) }
    val fixed = List(size) { BooleanArray(size) }

    fun set(x: Int, y: Int, value: Boolean) {
        if (x !in 0 until size || y !in 0 until size) return
        dark[y][x] = value
        fixed[y][x] = true
    }

    for (i in 0 until size) {
        set(6, i, i % 2 == 0)
        set(i, 6, i % 2 == 0)
    }
    listOf(3 to 3, size - 4 to 3, 3 to size - 4).forEach { (cx, cy) ->
        for (dy in -4..4) for (dx in -4..4) {
            val ring = maxOf(abs(dx), abs(dy))
            set(cx + dx, cy + dy, ring != 2 && ring != 4)
        }
    }
    if (version > 1) {
        for (dy in -2..2) for (dx in -2..2) set(size - 7 + dx, size - 7 + dy, maxOf(abs(dx), abs(dy)) != 1)
    }

    fun format(mask: Int) {
        val data = (1 shl 3) or mask // 01 = error correction L
        var rest = data
        repeat(10) { rest = (rest shl 1) xor ((rest ushr 9) * 0x537) }
        val bits = ((data shl 10) or rest) xor 0x5412
        fun bit(i: Int) = (bits ushr i) and 1 == 1
        for (i in 0..5) set(8, i, bit(i))
        set(8, 7, bit(6))
        set(8, 8, bit(7))
        set(7, 8, bit(8))
        for (i in 9..14) set(14 - i, 8, bit(i))
        for (i in 0..7) set(size - 1 - i, 8, bit(i))
        for (i in 8..14) set(8, size - 15 + i, bit(i))
        set(8, size - 8, true)
    }
    format(0) // marks the squares as taken

    val data = qrData(bytes, QR_DATA[version - 1])
    val words = data + qrCorrection(data, QR_CORRECTION[version - 1])
    var next = 0
    var right = size - 1
    while (right >= 1) {
        if (right == 6) right = 5
        for (step in 0 until size) {
            for (x in intArrayOf(right, right - 1)) {
                val y = if (((right + 1) and 2) == 0) size - 1 - step else step
                if (!fixed[y][x] && next < words.size * 8) {
                    dark[y][x] = (words[next ushr 3] ushr (7 - (next and 7))) and 1 == 1
                    next++
                }
            }
        }
        right -= 2
    }

    fun mask(pattern: Int) {
        for (y in 0 until size) for (x in 0 until size) if (!fixed[y][x] && qrMask(pattern, x, y)) dark[y][x] = !dark[y][x]
    }
    val best = (0..7).minBy { pattern ->
        mask(pattern)
        format(pattern)
        qrPenalty(dark).also { mask(pattern) }
    }
    mask(best)
    format(best)
    return dark
}

private val QR_DATA = intArrayOf(19, 34, 55, 80, 108)
private val QR_CORRECTION = intArrayOf(7, 10, 15, 20, 26)

private fun qrData(bytes: ByteArray, capacity: Int): IntArray {
    val bits = ArrayList<Boolean>(capacity * 8)
    fun put(value: Int, length: Int) {
        for (i in length - 1 downTo 0) bits += (value ushr i) and 1 == 1
    }
    put(4, 4) // byte mode
    put(bytes.size, 8)
    bytes.forEach { put(it.toInt() and 0xFF, 8) }
    repeat(minOf(4, capacity * 8 - bits.size)) { bits += false }
    while (bits.size % 8 != 0) bits += false
    var pad = 0xEC
    while (bits.size < capacity * 8) {
        put(pad, 8)
        pad = pad xor 0xEC xor 0x11
    }
    return IntArray(capacity) { word -> (0..7).fold(0) { sum, i -> (sum shl 1) or (if (bits[word * 8 + i]) 1 else 0) } }
}

/** Reed-Solomon over GF(256), polynomial 0x11D. */
private fun qrCorrection(data: IntArray, degree: Int): IntArray {
    fun multiply(a: Int, b: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((b ushr i) and 1) * a)
        }
        return z
    }
    val divisor = IntArray(degree).also { it[degree - 1] = 1 }
    var root = 1
    repeat(degree) {
        for (j in divisor.indices) {
            divisor[j] = multiply(divisor[j], root)
            if (j + 1 < degree) divisor[j] = divisor[j] xor divisor[j + 1]
        }
        root = multiply(root, 2)
    }
    val result = IntArray(degree)
    data.forEach { word ->
        val factor = word xor result[0]
        for (i in 0 until degree - 1) result[i] = result[i + 1]
        result[degree - 1] = 0
        for (i in 0 until degree) result[i] = result[i] xor multiply(divisor[i], factor)
    }
    return result
}

private fun qrMask(pattern: Int, x: Int, y: Int): Boolean = when (pattern) {
    0 -> (x + y) % 2
    1 -> y % 2
    2 -> x % 3
    3 -> (x + y) % 3
    4 -> (x / 3 + y / 2) % 2
    5 -> x * y % 2 + x * y % 3
    6 -> (x * y % 2 + x * y % 3) % 2
    else -> ((x + y) % 2 + x * y % 3) % 2
} == 0

/** Which mask scans best: long runs, blocks and an uneven balance count against it. */
private fun qrPenalty(dark: List<BooleanArray>): Int {
    val size = dark.size
    var penalty = 0
    fun runs(at: (Int, Int) -> Boolean) {
        for (a in 0 until size) {
            var run = 1
            for (b in 1 until size) {
                if (at(a, b) == at(a, b - 1)) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty++
                } else {
                    run = 1
                }
            }
        }
    }
    runs { a, b -> dark[a][b] }
    runs { a, b -> dark[b][a] }
    for (y in 0 until size - 1) for (x in 0 until size - 1) {
        val colour = dark[y][x]
        if (colour == dark[y][x + 1] && colour == dark[y + 1][x] && colour == dark[y + 1][x + 1]) penalty += 3
    }
    val share = dark.sumOf { row -> row.count { it } } * 100 / (size * size)
    return penalty + abs(share - 50) / 5 * 10
}
