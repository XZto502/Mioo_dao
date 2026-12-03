package com.mioo.dao.ui.components

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GifUploadEncoderTest {
    @Test
    fun recognizesBothGifSignaturesButNotShortOrNonGifData() {
        for (signature in listOf("GIF87a", "GIF89a")) {
            // Exercise streams that return fewer bytes than requested per read.
            val stream = object : ByteArrayInputStream(signature.toByteArray()) {
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    super.read(buffer, offset, minOf(1, length))
            }
            assertTrue(hasGifHeader(stream))
        }
        assertFalse(hasGifHeader("GIF89".byteInputStream()))
        assertFalse(hasGifHeader("GIF00a".byteInputStream()))
        assertFalse(hasGifHeader("notGIF".byteInputStream()))
    }

    @Test
    fun writesAllFramesWithTheirDelaysTransparencyAndLoopCount() {
        val output = ByteArrayOutputStream()
        val red = 0xffff0000.toInt()
        val blue = 0xff0000ff.toInt()
        GifUploadEncoder(output, 2, 1, 3).apply {
            addFrame(intArrayOf(red, 0), 70)
            addFrame(intArrayOf(0, blue), 130)
            finish()
        }
        val parsed = TestGifReader(output.toByteArray()).read()
        assertEquals(3, parsed.loopCount)
        assertEquals(listOf(7, 13), parsed.frames.map { it.delay })
        assertEquals(listOf(2, 2), parsed.frames.map { it.disposal })
        assertTrue(parsed.frames[0].pixels.contentEquals(intArrayOf(red, 0)))
        assertTrue(parsed.frames[1].pixels.contentEquals(intArrayOf(0, blue)))
    }

    @Test
    fun roundTripsPixelsAcrossLzwCodeSizeChangesAndDictionaryResets() {
        val width = 200
        val height = 100
        val random = Random(118)
        val pixels = IntArray(width * height) {
            (0xff shl 24) or (random.nextInt(6) * 51 shl 16) or
                (random.nextInt(6) * 51 shl 8) or (random.nextInt(6) * 51)
        }
        val output = ByteArrayOutputStream()
        GifUploadEncoder(output, width, height, -1).apply {
            addFrame(pixels, 100)
            finish()
        }
        val parsed = TestGifReader(output.toByteArray()).read()
        assertEquals(null, parsed.loopCount)
        assertTrue(pixels.contentEquals(parsed.frames.single().pixels))
    }

    // Read the GIF stream independently of the encoder and without Java Desktop APIs,
    // which are not on the Android Gradle plugin's test compilation classpath.
    private class TestGifReader(private val bytes: ByteArray) {
        data class Animation(val loopCount: Int?, val frames: List<Frame>)
        data class Frame(val delay: Int, val disposal: Int, val pixels: IntArray)

        private var position = 0
        private fun byte(): Int = bytes[position++].toInt() and 255
        private fun word(): Int = byte() or (byte() shl 8)
        private fun text(length: Int) = ByteArray(length) { byte().toByte() }.toString(Charsets.US_ASCII)
        private fun blocks(): ByteArray {
            val output = ByteArrayOutputStream()
            while (true) {
                val size = byte()
                if (size == 0) return output.toByteArray()
                output.write(bytes, position, size)
                position += size
            }
        }

        fun read(): Animation {
            check(text(6) == "GIF89a")
            val width = word()
            val height = word()
            val flags = byte()
            check(flags and 0x80 != 0)
            byte() // Background index
            byte() // Pixel aspect ratio
            val palette = IntArray(1 shl ((flags and 7) + 1)) {
                (0xff shl 24) or (byte() shl 16) or (byte() shl 8) or byte()
            }
            var loop: Int? = null
            var delay = 0
            var disposal = 0
            var transparent = -1
            val frames = mutableListOf<Frame>()
            while (true) {
                when (byte()) {
                    0x21 -> when (byte()) {
                        0xf9 -> {
                            check(byte() == 4)
                            val control = byte()
                            delay = word()
                            val index = byte()
                            transparent = if (control and 1 != 0) index else -1
                            disposal = (control shr 2) and 7
                            check(byte() == 0)
                        }
                        0xff -> {
                            val id = text(byte())
                            val data = blocks()
                            if (id == "NETSCAPE2.0") {
                                check(data.size == 3 && data[0] == 1.toByte())
                                loop = (data[1].toInt() and 255) or ((data[2].toInt() and 255) shl 8)
                            }
                        }
                        else -> blocks()
                    }
                    0x2c -> {
                        check(word() == 0 && word() == 0 && word() == width && word() == height)
                        check(byte() == 0) // This encoder writes whole, non-interlaced frames.
                        val minimumCodeSize = byte()
                        val indexes = decodeLzw(blocks(), minimumCodeSize)
                        check(indexes.size == width * height)
                        val pixels = IntArray(indexes.size) {
                            val index = indexes[it].toInt() and 255
                            if (index == transparent) 0 else palette[index]
                        }
                        frames += Frame(delay, disposal, pixels)
                    }
                    0x3b -> {
                        check(position == bytes.size)
                        return Animation(loop, frames)
                    }
                    else -> error("Unexpected GIF block")
                }
            }
        }

        private fun decodeLzw(data: ByteArray, minimumSize: Int): ByteArray {
            val clear = 1 shl minimumSize
            val end = clear + 1
            val table = arrayOfNulls<ByteArray>(4096)
            repeat(clear) { table[it] = byteArrayOf(it.toByte()) }
            val output = ByteArrayOutputStream()
            var bitPosition = 0
            var codeSize = minimumSize + 1
            var next = end + 1
            var previous: ByteArray? = null
            while (true) {
                var code = 0
                repeat(codeSize) { shift ->
                    val bit = (data[bitPosition / 8].toInt() ushr (bitPosition % 8)) and 1
                    code = code or (bit shl shift)
                    bitPosition++
                }
                if (code == end) return output.toByteArray()
                if (code == clear) {
                    codeSize = minimumSize + 1
                    next = end + 1
                    previous = null
                    continue
                }
                val prior = previous
                val decoded = if (code < next) checkNotNull(table[code]) else {
                    check(code == next && prior != null)
                    prior + prior[0]
                }
                output.write(decoded)
                if (prior != null && next < table.size) {
                    table[next++] = prior + decoded[0]
                    if (next == (1 shl codeSize) && codeSize < 12) codeSize++
                }
                previous = decoded
            }
        }
    }
}
