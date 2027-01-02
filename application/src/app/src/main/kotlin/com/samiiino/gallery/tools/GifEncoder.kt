package com.samiiino.gallery.tools

import java.io.OutputStream

private const val COLORS = 256

/** Writes an endlessly repeating GIF, with a palette chosen afresh for every frame. */
internal class GifEncoder(private val out: OutputStream, private val width: Int, private val height: Int) {
    init {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        word(width)
        word(height)
        out.write(byteArrayOf(0, 0, 0))
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 11))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(3, 1, 0, 0, 0))
    }

    /** [pixels] is width times height ARGB values; [hundredths] is how long the frame stays. */
    fun frame(pixels: IntArray, hundredths: Int) {
        val palette = palette(pixels)
        val nearest = ShortArray(1 shl 15) { -1 }
        val indexed = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val color = pixels[i]
            val key = (color shr 9 and 0x7C00) or (color shr 6 and 0x3E0) or (color shr 3 and 0x1F)
            var found = nearest[key].toInt()
            if (found < 0) {
                found = closest(palette, color)
                nearest[key] = found.toShort()
            }
            indexed[i] = found.toByte()
        }
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0))
        word(hundredths)
        out.write(byteArrayOf(0, 0))
        out.write(0x2C)
        word(0)
        word(0)
        word(width)
        word(height)
        out.write(0x87)
        for (i in 0 until COLORS) {
            val color = if (i < palette.size) palette[i] else 0
            out.write(color shr 16 and 255)
            out.write(color shr 8 and 255)
            out.write(color and 255)
        }
        compress(indexed)
    }

    fun finish() {
        out.write(0x3B)
        out.flush()
    }

    private fun word(value: Int) {
        out.write(value and 255)
        out.write(value shr 8 and 255)
    }

    /** Median cut: keeps splitting the most varied group of sampled colours until there are 256. */
    private fun palette(pixels: IntArray): IntArray {
        val step = maxOf(1, pixels.size / 12_000)
        val sample = IntArray((pixels.size + step - 1) / step) { pixels[it * step] }
        val boxes = mutableListOf(box(sample, 0, sample.size))
        while (boxes.size < COLORS) {
            val widest = boxes.indices.maxByOrNull { boxes[it].score } ?: break
            val split = boxes[widest]
            if (split.score == 0L) break
            val sorted = sample.copyOfRange(split.from, split.to).sortedBy { it shr split.shift and 255 }
            sorted.forEachIndexed { index, color -> sample[split.from + index] = color }
            val middle = (split.from + split.to) / 2
            boxes[widest] = box(sample, split.from, middle)
            boxes += box(sample, middle, split.to)
        }
        return IntArray(boxes.size) { index ->
            val group = boxes[index]
            var r = 0L
            var g = 0L
            var b = 0L
            for (i in group.from until group.to) {
                r += sample[i] shr 16 and 255
                g += sample[i] shr 8 and 255
                b += sample[i] and 255
            }
            val count = (group.to - group.from).coerceAtLeast(1)
            ((r / count).toInt() shl 16) or ((g / count).toInt() shl 8) or (b / count).toInt()
        }
    }

    private class Box(val from: Int, val to: Int, val shift: Int, val score: Long)

    private fun box(sample: IntArray, from: Int, to: Int): Box {
        var shift = 0
        var range = 0
        for (channel in intArrayOf(16, 8, 0)) {
            var low = 255
            var high = 0
            for (i in from until to) {
                val value = sample[i] shr channel and 255
                if (value < low) low = value
                if (value > high) high = value
            }
            if (high - low > range) {
                range = high - low
                shift = channel
            }
        }
        return Box(from, to, shift, range.toLong() * (to - from))
    }

    private fun closest(palette: IntArray, color: Int): Int {
        val r = color shr 16 and 255
        val g = color shr 8 and 255
        val b = color and 255
        var best = 0
        var distance = Int.MAX_VALUE
        for (i in palette.indices) {
            val dr = r - (palette[i] shr 16 and 255)
            val dg = g - (palette[i] shr 8 and 255)
            val db = b - (palette[i] and 255)
            val d = dr * dr + dg * dg + db * db
            if (d < distance) {
                distance = d
                best = i
            }
        }
        return best
    }

    /** GIF's variable-width LZW, cut into blocks of at most 255 bytes. */
    private fun compress(indexed: ByteArray) {
        val clear = 256
        val end = 257
        val block = ByteArray(255)
        var used = 0
        var bits = 0
        var held = 0
        var size = 9
        var next = 258
        val table = HashMap<Int, Int>(8192)

        fun byte(value: Int) {
            block[used++] = value.toByte()
            if (used == block.size) {
                out.write(used)
                out.write(block, 0, used)
                used = 0
            }
        }

        fun emit(code: Int) {
            bits = bits or (code shl held)
            held += size
            while (held >= 8) {
                byte(bits and 255)
                bits = bits ushr 8
                held -= 8
            }
        }

        out.write(8)
        emit(clear)
        var prefix = indexed[0].toInt() and 255
        for (i in 1 until indexed.size) {
            val value = indexed[i].toInt() and 255
            val key = (prefix shl 8) or value
            val known = table[key]
            if (known != null) {
                prefix = known
                continue
            }
            emit(prefix)
            if (next < 4096) {
                table[key] = next++
                if (next > (1 shl size) && size < 12) size++
            } else {
                emit(clear)
                table.clear()
                size = 9
                next = 258
            }
            prefix = value
        }
        emit(prefix)
        if (next == (1 shl size) && size < 12) size++
        emit(end)
        if (held > 0) byte(bits and 255)
        if (used > 0) {
            out.write(used)
            out.write(block, 0, used)
        }
        out.write(0)
    }
}
