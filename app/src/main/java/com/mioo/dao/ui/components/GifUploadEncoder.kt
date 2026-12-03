package com.mioo.dao.ui.components

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

internal fun hasGifHeader(input: InputStream): Boolean {
    val header = ByteArray(6)
    try {
        DataInputStream(input).readFully(header)
    } catch (_: EOFException) {
        return false
    }
    return header.toString(Charsets.US_ASCII) in listOf("GIF87a", "GIF89a")
}

/** Writes complete, composited frames as GIF89a, reserving index zero for transparency. */
internal class GifUploadEncoder(
    private val output: OutputStream,
    private val width: Int,
    private val height: Int,
    repeatCount: Int,
) {
    init {
        output.write("GIF89a".toByteArray(Charsets.US_ASCII))
        output.word(width)
        output.word(height)
        output.write(byteArrayOf(0xf7.toByte(), 0, 0)) // Global 256-color table, background index 0.
        output.write(PALETTE)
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
        // Restore to transparent background before drawing the next full-canvas frame.
        output.write(byteArrayOf(0x21, 0xf9.toByte(), 4, 9))
        output.word((delayMillis / 10).coerceIn(0, 0xffff))
        output.write(byteArrayOf(0, 0, 0x2c))
        output.word(0)
        output.word(0)
        output.word(width)
        output.word(height)
        output.write(0) // No local table or interlace.
        output.write(8) // Minimum LZW code size.

        val blocks = GifLzwBlocks(output)
        val dictionary = IntArray(8192)
        val keys = IntArray(dictionary.size)
        var codeSize = 9
        var nextCode = 258
        blocks.code(256, codeSize) // Clear code.
        var prefix = paletteIndex(argb[0])
        for (i in 1 until argb.size) {
            val color = paletteIndex(argb[i])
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

    fun finish() {
        output.write(0x3b)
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

    private companion object {
        val PALETTE = ByteArray(256 * 3).apply {
            for (i in 0 until 216) {
                val start = (i + 1) * 3
                this[start] = (i / 36 * 51).toByte()
                this[start + 1] = (i / 6 % 6 * 51).toByte()
                this[start + 2] = (i % 6 * 51).toByte()
            }
            for (i in 0 until 39) {
                val start = (217 + i) * 3
                val gray = ((i * 255 + 19) / 38).toByte()
                for (channel in 0..2) this[start + channel] = gray
            }
        }

        fun paletteIndex(argb: Int): Int {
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

private fun OutputStream.word(value: Int) {
    write(value and 255)
    write(value ushr 8 and 255)
}
