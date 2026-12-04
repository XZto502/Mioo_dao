package com.mioo.dao.ui.components

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test
    fun deltaEncodingShrinksStaticBackgroundAndPreservesCompositedFrames() {
        val width = 80
        val height = 60
        val bg = 0xff336699.toInt()
        val accent1 = 0xffffcc00.toInt()
        val accent2 = 0xffcc3300.toInt()

        val frame1 = IntArray(width * height) { bg }
        val frame2 = IntArray(width * height) { bg }
        val frame3 = IntArray(width * height) { bg }
        for (y in 20 until 26) {
            for (x in 30 until 38) {
                frame2[y * width + x] = accent1
                frame3[y * width + x] = accent2
            }
        }

        val deltaOut = ByteArrayOutputStream()
        GifUploadEncoder(deltaOut, width, height, 0).apply {
            addFrame(frame1, 60)
            addFrame(frame2, 60)
            addFrame(frame3, 60)
            finish()
        }
        val parsed = TestGifReader(deltaOut.toByteArray()).read()
        assertEquals(3, parsed.frames.size)
        assertTrue(frame1.contentEquals(parsed.frames[0].pixels))
        assertTrue(frame2.contentEquals(parsed.frames[1].pixels))
        assertTrue(frame3.contentEquals(parsed.frames[2].pixels))

        // Frame 2 and Frame 3 should be encoded as compact sub-rects rather than full 80x60 frames.
        assertEquals(1, parsed.frames[0].disposal)
        assertEquals(8, parsed.frames[1].frameWidth)
        assertEquals(6, parsed.frames[1].frameHeight)
        assertEquals(8, parsed.frames[2].frameWidth)
        assertEquals(6, parsed.frames[2].frameHeight)
        assertTrue(deltaOut.size() < 2000)
    }

    @Test
    fun mergesIdenticalConsecutiveFramesIntoCombinedDelay() {
        val width = 16
        val height = 16
        val color = 0xff336699.toInt()
        val frame = IntArray(width * height) { color }
        val other = IntArray(width * height) { 0xffcc3300.toInt() }

        val out = ByteArrayOutputStream()
        GifUploadEncoder(out, width, height, 0).apply {
            addFrame(frame, 40)
            addFrame(frame, 60)
            addFrame(other, 50)
            finish()
        }
        val parsed = TestGifReader(out.toByteArray()).read()
        assertEquals(2, parsed.frames.size)
        assertEquals(listOf(10, 5), parsed.frames.map { it.delay })
        assertTrue(frame.contentEquals(parsed.frames[0].pixels))
        assertTrue(other.contentEquals(parsed.frames[1].pixels))
    }

    @Test
    fun adaptivePalettePreservesSubtleColorsBetterThanWebSafe() {
        // Generate > 255 distinct subtle warm skin/pastel tones far from the 51-step web-safe cube.
        val pixels = IntArray(40 * 40) { i ->
            val r = 212 + (i % 20)
            val g = 168 + ((i / 20) % 20)
            val b = 136 + ((i / 40) % 20)
            (0xff shl 24) or (r shl 16) or (g shl 8) or b
        }
        val sampler = GifPaletteSampler().apply { addPixels(pixels) }
        val adaptive = sampler.build()

        var adaptiveMaxErr = 0
        var defaultMaxErr = 0
        for (px in pixels) {
            val aRgb = adaptive.rgbColors[adaptive.indexOf(px)]
            val dRgb = GifPalette.DEFAULT.rgbColors[GifPalette.DEFAULT.indexOf(px)]
            fun maxChannelErr(c: Int): Int = maxOf(
                abs((px ushr 16 and 255) - (c ushr 16 and 255)),
                maxOf(
                    abs((px ushr 8 and 255) - (c ushr 8 and 255)),
                    abs((px and 255) - (c and 255)),
                ),
            )
            adaptiveMaxErr = maxOf(adaptiveMaxErr, maxChannelErr(aRgb))
            defaultMaxErr = maxOf(defaultMaxErr, maxChannelErr(dRgb))
        }

        assertTrue("Expected adaptiveMaxErr ($adaptiveMaxErr) <= 6", adaptiveMaxErr <= 6)
        assertTrue(
            "Expected adaptiveMaxErr ($adaptiveMaxErr) < defaultMaxErr ($defaultMaxErr)",
            adaptiveMaxErr < defaultMaxErr
        )
    }

    @Test
    fun selectFramesForStepPreservesTotalDuration() {
        val delays = intArrayOf(30, 30, 30, 30, 40)
        val step2 = selectFramesForStep(delays, 2)
        assertEquals(listOf(SelectedFrame(0, 60), SelectedFrame(2, 60), SelectedFrame(4, 40)), step2)
        assertEquals(delays.sum(), step2.sumOf { it.delayMillis })
    }

    @Test
    fun estimateNextGifEdgeNudgesGentlyNearLimitAndJumpsWhenFar() {
        val nearLimit = estimateNextGifEdge(currentEdge = 720, framesWritten = 95, totalFrames = 100, maxBytes = 2_000_000L)
        assertTrue("Expected near-limit edge ($nearLimit) in 620..660", nearLimit in 620..660)

        val farOver = estimateNextGifEdge(currentEdge = 1080, framesWritten = 25, totalFrames = 100, maxBytes = 2_000_000L)
        assertTrue("Expected far-over edge ($farOver) <= 680", farOver <= 680)
    }

    // Read the GIF stream independently of the encoder and without Java Desktop APIs,
    // which are not on the Android Gradle plugin's test compilation classpath.
    private class TestGifReader(private val bytes: ByteArray) {
        data class Animation(val loopCount: Int?, val frames: List<Frame>)
        data class Frame(
            val left: Int,
            val top: Int,
            val frameWidth: Int,
            val frameHeight: Int,
            val delay: Int,
            val disposal: Int,
            val pixels: IntArray,
        )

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
            val canvas = IntArray(width * height)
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
                        val left = word()
                        val top = word()
                        val frameW = word()
                        val frameH = word()
                        check(byte() == 0) // This encoder writes non-interlaced frames.
                        val minimumCodeSize = byte()
                        val indexes = decodeLzw(blocks(), minimumCodeSize)
                        check(indexes.size == frameW * frameH)
                        for (ly in 0 until frameH) {
                            for (lx in 0 until frameW) {
                                val index = indexes[ly * frameW + lx].toInt() and 255
                                if (index != transparent) {
                                    canvas[(top + ly) * width + (left + lx)] = palette[index]
                                }
                            }
                        }
                        frames += Frame(left, top, frameW, frameH, delay, disposal, canvas.clone())
                        if (disposal == 2) {
                            for (ly in 0 until frameH) {
                                for (lx in 0 until frameW) {
                                    canvas[(top + ly) * width + (left + lx)] = 0
                                }
                            }
                        }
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
