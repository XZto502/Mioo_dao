package com.mioo.dao.ui.components

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import javax.imageio.metadata.IIOMetadataNode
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
        readGif(output) { reader ->
            assertEquals(2, reader.getNumImages(true))
            assertEquals(red, reader.read(0).getRGB(0, 0))
            assertEquals(0, reader.read(0).getRGB(1, 0) ushr 24)
            assertEquals(0, reader.read(1).getRGB(0, 0) ushr 24)
            assertEquals(blue, reader.read(1).getRGB(1, 0))
            val tree = reader.getImageMetadata(0).getAsTree("javax_imageio_gif_image_1.0") as IIOMetadataNode
            val controls = tree.getElementsByTagName("GraphicControlExtension").item(0) as IIOMetadataNode
            assertEquals("7", controls.getAttribute("delayTime"))
            assertEquals("restoreToBackgroundColor", controls.getAttribute("disposalMethod"))
            val extension = tree.getElementsByTagName("ApplicationExtension").item(0) as IIOMetadataNode
            assertEquals("NETSCAPE", extension.getAttribute("applicationID"))
            assertTrue(byteArrayOf(1, 3, 0).contentEquals(extension.userObject as ByteArray))
            val secondTree = reader.getImageMetadata(1).getAsTree("javax_imageio_gif_image_1.0") as IIOMetadataNode
            val secondControls = secondTree.getElementsByTagName("GraphicControlExtension").item(0) as IIOMetadataNode
            assertEquals("13", secondControls.getAttribute("delayTime"))
        }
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
        readGif(output) { reader ->
            val image = reader.read(0)
            assertTrue(pixels.contentEquals(image.getRGB(0, 0, width, height, null, 0, width)))
            val tree = reader.getImageMetadata(0).getAsTree("javax_imageio_gif_image_1.0") as IIOMetadataNode
            assertEquals(0, tree.getElementsByTagName("ApplicationExtension").length)
        }
    }

    private fun readGif(output: ByteArrayOutputStream, check: (javax.imageio.ImageReader) -> Unit) {
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        val input = ImageIO.createImageInputStream(ByteArrayInputStream(output.toByteArray()))
            ?: error("Could not create an image input stream")
        try {
            reader.setInput(input)
            check(reader)
        } finally {
            reader.dispose()
            input.close()
        }
    }
}
