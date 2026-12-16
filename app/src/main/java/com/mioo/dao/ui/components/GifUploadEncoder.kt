package com.mioo.dao.ui.components

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.util.PriorityQueue

internal fun hasGifHeader(input: InputStream): Boolean {
    val header = ByteArray(6)
    try {
        DataInputStream(input).readFully(header)
    } catch (_: EOFException) {
        return false
    }
    return header.toString(Charsets.US_ASCII) in listOf("GIF87a", "GIF89a")
}

/**
 * 255-color GIF palette reserving index 0 for transparency.
 * Supports both the legacy fixed web-safe palette ([DEFAULT]) and adaptive median-cut palettes.
 */
internal class GifPalette private constructor(
    val tableBytes: ByteArray,
    val rgbColors: IntArray,
    val colorCount: Int,
    private val isDefault: Boolean,
) {
    private val lut = ByteArray(32_768)

    fun indexOf(argb: Int): Int {
        if (argb ushr 24 < 128) return 0
        if (isDefault) return defaultPaletteIndex(argb)
        val r = argb ushr 16 and 255
        val g = argb ushr 8 and 255
        val b = argb and 255
        val key = ((r and 0xF8) shl 7) or ((g and 0xF8) shl 2) or (b ushr 3)
        val cached = lut[key].toInt() and 0xFF
        if (cached != 0) return cached

        val cr = (r and 0xF8) + 4
        val cg = (g and 0xF8) + 4
        val cb = (b and 0xF8) + 4
        var bestIndex = 1
        var bestDist = Int.MAX_VALUE
        for (i in 1..colorCount) {
            val c = rgbColors[i]
            val dr = cr - (c ushr 16 and 255)
            val dg = cg - (c ushr 8 and 255)
            val db = cb - (c and 255)
            val dist = 2 * dr * dr + 4 * dg * dg + db * db
            if (dist < bestDist) {
                bestDist = dist
                bestIndex = i
                if (dist == 0) break
            }
        }
        lut[key] = bestIndex.toByte()
        return bestIndex
    }

    fun isWithinTolerance(argb: Int, paletteIndex: Int, toleranceSq: Int): Boolean {
        if (argb ushr 24 < 128 || paletteIndex <= 0 || paletteIndex > colorCount) return false
        val c = rgbColors[paletteIndex]
        val dr = (argb ushr 16 and 255) - (c ushr 16 and 255)
        val dg = (argb ushr 8 and 255) - (c ushr 8 and 255)
        val db = (argb and 255) - (c and 255)
        return 2 * dr * dr + 4 * dg * dg + db * db <= toleranceSq
    }

    companion object {
        val DEFAULT: GifPalette by lazy {
            val table = ByteArray(256 * 3)
            val rgb = IntArray(256)
            for (i in 0 until 216) {
                val r = i / 36 * 51
                val g = i / 6 % 6 * 51
                val b = i % 6 * 51
                val idx = i + 1
                val start = idx * 3
                table[start] = r.toByte()
                table[start + 1] = g.toByte()
                table[start + 2] = b.toByte()
                rgb[idx] = (r shl 16) or (g shl 8) or b
            }
            for (i in 0 until 39) {
                val gray = (i * 255 + 19) / 38
                val idx = 217 + i
                val start = idx * 3
                table[start] = gray.toByte()
                table[start + 1] = gray.toByte()
                table[start + 2] = gray.toByte()
                rgb[idx] = (gray shl 16) or (gray shl 8) or gray
            }
            GifPalette(tableBytes = table, rgbColors = rgb, colorCount = 255, isDefault = true)
        }

        internal fun fromRgbList(colors: List<Int>): GifPalette {
            if (colors.isEmpty()) return DEFAULT
            val table = ByteArray(256 * 3)
            val rgb = IntArray(256)
            val count = colors.size.coerceAtMost(255)
            for (i in 0 until count) {
                val c = colors[i] and 0x00FFFFFF
                val idx = i + 1
                val start = idx * 3
                table[start] = (c ushr 16 and 255).toByte()
                table[start + 1] = (c ushr 8 and 255).toByte()
                table[start + 2] = (c and 255).toByte()
                rgb[idx] = c
            }
            return GifPalette(tableBytes = table, rgbColors = rgb, colorCount = count, isDefault = false)
        }

        private fun defaultPaletteIndex(argb: Int): Int {
            if (argb ushr 24 < 128) return 0
            val r = argb ushr 16 and 255
            val g = argb ushr 8 and 255
            val b = argb and 255
            val qr = (r + 25) / 51
            val qg = (g + 25) / 51
            val qb = (b + 25) / 51
            val grayIndex = ((r + g + b) * 38 + 382) / 765
            val gray = (grayIndex * 255 + 19) / 38
            fun square(x: Int) = x * x
            val colorError = square(r - qr * 51) + square(g - qg * 51) + square(b - qb * 51)
            val grayError = square(r - gray) + square(g - gray) + square(b - gray)
            return if (grayError < colorError) 217 + grayIndex else 1 + qr * 36 + qg * 6 + qb
        }
    }
}

/** Collects frame pixel samples across a GIF and builds a 255-color adaptive [GifPalette]. */
internal class GifPaletteSampler {
    private val exactColors = LinkedHashSet<Int>(256)
    private var exactTooMany = false
    private val hist = IntArray(32_768)
    private val sumR = IntArray(32_768)
    private val sumG = IntArray(32_768)
    private val sumB = IntArray(32_768)

    fun addPixels(argb: IntArray, stride: Int = 1) {
        val step = stride.coerceAtLeast(1)
        var i = 0
        while (i < argb.size) {
            val px = argb[i]
            i += step
            if (px ushr 24 < 128) continue
            if (!exactTooMany) {
                exactColors.add(px and 0x00FFFFFF)
                if (exactColors.size > 255) exactTooMany = true
            }
            val r = px ushr 16 and 255
            val g = px ushr 8 and 255
            val b = px and 255
            val bin = ((r and 0xF8) shl 7) or ((g and 0xF8) shl 2) or (b ushr 3)
            if (hist[bin] < 65_535) {
                hist[bin]++
                sumR[bin] += r
                sumG[bin] += g
                sumB[bin] += b
            }
        }
    }

    fun build(): GifPalette {
        if (!exactTooMany && exactColors.isNotEmpty()) {
            return GifPalette.fromRgbList(exactColors.toList())
        }
        var nonZeroCount = 0
        for (bin in hist.indices) {
            if (hist[bin] > 0) nonZeroCount++
        }
        if (nonZeroCount == 0) return GifPalette.DEFAULT

        val bins = IntArray(nonZeroCount)
        var writeIdx = 0
        for (bin in hist.indices) {
            if (hist[bin] > 0) bins[writeIdx++] = bin
        }

        val queue = PriorityQueue<ColorBox>(256) { a, b -> b.priority.compareTo(a.priority) }
        queue.add(createBox(bins, 0, bins.size))

        while (queue.size < 255) {
            val top = queue.peek() ?: break
            if (top.end - top.start <= 1 || top.priority <= 0L) break
            queue.poll()
            val mid = splitBox(bins, top)
            if (mid <= top.start || mid >= top.end) {
                queue.add(top)
                break
            }
            queue.add(createBox(bins, top.start, mid))
            queue.add(createBox(bins, mid, top.end))
        }

        val colors = ArrayList<Int>(queue.size)
        for (box in queue) {
            var total = 0L
            var rAcc = 0L
            var gAcc = 0L
            var bAcc = 0L
            for (i in box.start until box.end) {
                val bin = bins[i]
                total += hist[bin]
                rAcc += sumR[bin]
                gAcc += sumG[bin]
                bAcc += sumB[bin]
            }
            if (total > 0L) {
                val r = ((rAcc + total / 2) / total).toInt().coerceIn(0, 255)
                val g = ((gAcc + total / 2) / total).toInt().coerceIn(0, 255)
                val b = ((bAcc + total / 2) / total).toInt().coerceIn(0, 255)
                colors.add((r shl 16) or (g shl 8) or b)
            }
        }
        return GifPalette.fromRgbList(colors)
    }

    private class ColorBox(
        val start: Int,
        val end: Int,
        val count: Long,
        val splitAxis: Int,
        val priority: Long,
    )

    private fun createBox(bins: IntArray, start: Int, end: Int): ColorBox {
        var minR = 31; var maxR = 0
        var minG = 31; var maxG = 0
        var minB = 31; var maxB = 0
        var count = 0L
        for (i in start until end) {
            val bin = bins[i]
            val r = (bin ushr 10) and 31
            val g = (bin ushr 5) and 31
            val b = bin and 31
            if (r < minR) minR = r; if (r > maxR) maxR = r
            if (g < minG) minG = g; if (g > maxG) maxG = g
            if (b < minB) minB = b; if (b > maxB) maxB = b
            count += hist[bin]
        }
        val rRange = (maxR - minR) * 2
        val gRange = (maxG - minG) * 4
        val bRange = (maxB - minB)
        val axis = when {
            gRange >= rRange && gRange >= bRange -> 1
            rRange >= bRange -> 0
            else -> 2
        }
        val maxWeightedRange = maxOf(rRange, maxOf(gRange, bRange)).toLong()
        val priority = if (end - start <= 1) 0L else maxWeightedRange * count
        return ColorBox(start, end, count, axis, priority)
    }

    private fun splitBox(bins: IntArray, box: ColorBox): Int {
        val slice = bins.copyOfRange(box.start, box.end)
        val shift = when (box.splitAxis) {
            0 -> 10
            1 -> 5
            else -> 0
        }
        // Sort by 5-bit channel value using simple counting sort (32 buckets) for speed and stability.
        val bucketCounts = IntArray(32)
        for (bin in slice) {
            bucketCounts[(bin ushr shift) and 31]++
        }
        val offsets = IntArray(32)
        var running = 0
        for (b in 0 until 32) {
            offsets[b] = running
            running += bucketCounts[b]
        }
        for (bin in slice) {
            val ch = (bin ushr shift) and 31
            bins[box.start + offsets[ch]++] = bin
        }

        val half = box.count / 2
        var acc = 0L
        var mid = box.start + 1
        for (i in box.start until box.end - 1) {
            acc += hist[bins[i]]
            mid = i + 1
            if (acc >= half) break
        }
        return mid
    }
}

/**
 * Writes composited frames as GIF89a, reserving index zero for transparency.
 * Supports adaptive palettes, identical-frame deduplication, and inter-frame delta sub-rect encoding.
 */
internal class GifUploadEncoder(
    private val output: OutputStream,
    private val width: Int,
    private val height: Int,
    repeatCount: Int,
    private val palette: GifPalette = GifPalette.DEFAULT,
    private val deltaToleranceSq: Int = 0,
) {
    private var pendingCanvas: ByteArray? = null
    private var pendingPrevCanvas: ByteArray? = null
    private var pendingDelayMs: Int = 0
    private var pendingCanDelta: Boolean = false
    private var firstFrameHasTransparency: Boolean = false

    init {
        output.write("GIF89a".toByteArray(Charsets.US_ASCII))
        output.word(width)
        output.word(height)
        output.write(byteArrayOf(0xf7.toByte(), 0, 0)) // Global 256-color table, background index 0.
        output.write(palette.tableBytes)
        if (repeatCount >= 0) {
            output.write(byteArrayOf(0x21, 0xff.toByte(), 11))
            output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            output.write(byteArrayOf(3, 1))
            output.word(repeatCount)
            output.write(0)
        }
    }

    fun addFrame(argb: IntArray, delayMillis: Int) {
        require(argb.size == width * height)
        val prev = pendingCanvas
        val nextCanvas = ByteArray(argb.size)
        if (prev != null && deltaToleranceSq > 0) {
            for (i in argb.indices) {
                val px = argb[i]
                val prevIdx = prev[i].toInt() and 0xFF
                nextCanvas[i] = if (prevIdx != 0 && palette.isWithinTolerance(px, prevIdx, deltaToleranceSq)) {
                    prevIdx.toByte()
                } else {
                    palette.indexOf(px).toByte()
                }
            }
        } else {
            for (i in argb.indices) {
                nextCanvas[i] = palette.indexOf(argb[i]).toByte()
            }
        }

        if (prev == null) {
            pendingCanvas = nextCanvas
            pendingDelayMs = delayMillis
            pendingCanDelta = false
            firstFrameHasTransparency = nextCanvas.any { it.toInt() == 0 }
            return
        }

        if (nextCanvas.contentEquals(prev) && (pendingDelayMs + delayMillis) / 10 <= 0xffff) {
            pendingDelayMs += delayMillis
            return
        }

        var nextCanDelta = true
        for (i in nextCanvas.indices) {
            if (prev[i].toInt() != 0 && nextCanvas[i].toInt() == 0) {
                nextCanDelta = false
                break
            }
        }

        flushPending(disposal = if (nextCanDelta) 1 else 2, allowDelta = pendingCanDelta)
        pendingPrevCanvas = if (nextCanDelta) prev else null
        pendingCanvas = nextCanvas
        pendingDelayMs = delayMillis
        pendingCanDelta = nextCanDelta
    }

    fun finish() {
        if (pendingCanvas != null) {
            flushPending(disposal = 2, allowDelta = pendingCanDelta && !firstFrameHasTransparency)
            pendingCanvas = null
            pendingPrevCanvas = null
        }
        output.write(0x3b)
    }

    private fun flushPending(disposal: Int, allowDelta: Boolean) {
        val canvas = pendingCanvas ?: return
        val prev = pendingPrevCanvas
        if (allowDelta && prev != null) {
            var minX = width
            var minY = height
            var maxX = -1
            var maxY = -1
            var idx = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    if (canvas[idx] != prev[idx]) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                    idx++
                }
            }
            if (maxX < minX || maxY < minY) {
                writeFrameImage(
                    left = 0, top = 0, frameW = 1, frameH = 1,
                    disposal = disposal, delayMillis = pendingDelayMs
                ) { 0 }
                return
            }
            val subW = maxX - minX + 1
            val subH = maxY - minY + 1
            writeFrameImage(
                left = minX, top = minY, frameW = subW, frameH = subH,
                disposal = disposal, delayMillis = pendingDelayMs
            ) { localIndex ->
                val lx = localIndex % subW
                val ly = localIndex / subW
                val canvasIndex = (minY + ly) * width + (minX + lx)
                val c = canvas[canvasIndex]
                if (c == prev[canvasIndex]) 0 else (c.toInt() and 0xFF)
            }
        } else {
            writeFrameImage(
                left = 0, top = 0, frameW = width, frameH = height,
                disposal = disposal, delayMillis = pendingDelayMs
            ) { canvas[it].toInt() and 0xFF }
        }
    }

    private inline fun writeFrameImage(
        left: Int,
        top: Int,
        frameW: Int,
        frameH: Int,
        disposal: Int,
        delayMillis: Int,
        pixelAt: (Int) -> Int,
    ) {
        val gceFlags = ((disposal and 7) shl 2) or 1 // Transparent color flag = 1 (index 0)
        output.write(byteArrayOf(0x21, 0xf9.toByte(), 4, gceFlags.toByte()))
        output.word((delayMillis / 10).coerceIn(0, 0xffff))
        output.write(byteArrayOf(0, 0, 0x2c))
        output.word(left)
        output.word(top)
        output.word(frameW)
        output.word(frameH)
        output.write(0) // No local table or interlace.
        output.write(8) // Minimum LZW code size.

        val blocks = GifLzwBlocks(output)
        val dictionary = IntArray(8192)
        val keys = IntArray(dictionary.size)
        var codeSize = 9
        var nextCode = 258
        blocks.code(256, codeSize) // Clear code.
        val totalPixels = frameW * frameH
        var prefix = pixelAt(0)
        for (i in 1 until totalPixels) {
            val color = pixelAt(i)
            val key = (prefix shl 8) or color
            var slot = (key * -1640531527).ushr(19)
            while (dictionary[slot] != 0 && keys[slot] != key) {
                slot = (slot + 1) and (dictionary.size - 1)
            }
            val match = dictionary[slot]
            if (match != 0) {
                prefix = match
            } else {
                blocks.code(prefix, codeSize)
                // The decoder adds each dictionary entry one code later than the encoder.
                if (nextCode == (1 shl codeSize) && codeSize < 12) codeSize++
                if (nextCode == 4096) {
                    blocks.code(256, codeSize)
                    dictionary.fill(0)
                    codeSize = 9
                    nextCode = 258
                } else {
                    keys[slot] = key
                    dictionary[slot] = nextCode++
                }
                prefix = color
            }
        }
        blocks.code(prefix, codeSize)
        if (nextCode == (1 shl codeSize) && codeSize < 12) codeSize++
        blocks.code(257, codeSize) // End-of-information code.
        blocks.finish()
    }

    private class GifLzwBlocks(private val output: OutputStream) {
        private val block = ByteArray(255)
        private var count = 0
        private var pending = 0
        private var bits = 0

        fun code(value: Int, size: Int) {
            pending = pending or (value shl bits)
            bits += size
            while (bits >= 8) {
                byte(pending)
                pending = pending ushr 8
                bits -= 8
            }
        }

        private fun byte(value: Int) {
            block[count++] = value.toByte()
            if (count == block.size) flush()
        }

        private fun flush() {
            if (count == 0) return
            output.write(count)
            output.write(block, 0, count)
            count = 0
        }

        fun finish() {
            if (bits != 0) byte(pending)
            flush()
            output.write(0)
        }
    }
}

private fun OutputStream.word(value: Int) {
    write(value and 255)
    write(value ushr 8 and 255)
}
