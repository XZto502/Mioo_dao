package com.mioo.dao.utils

import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class ImageDownloaderTest {

    @Test
    fun sniffImageHeaderRecognizesSupportedFormatsAndRejectsUnknown() {
        assertEquals(
            SniffedImage("gif", "image/gif", isAnimated = true),
            ImageDownloader.sniffImageHeader("GIF87a".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("gif", "image/gif", isAnimated = true),
            ImageDownloader.sniffImageHeader("GIF89a".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("png", "image/png"),
            ImageDownloader.sniffImageHeader(
                byteArrayOf(
                    0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
                    0x0D, 0x0A, 0x1A, 0x0A
                )
            )
        )

        val staticWebp = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII)
        assertEquals(
            SniffedImage("webp", "image/webp", isAnimated = false),
            ImageDownloader.sniffImageHeader(staticWebp)
        )

        val animatedWebp = ByteArray(21)
        "RIFF\u0000\u0000\u0000\u0000WEBPVP8X".toByteArray(Charsets.US_ASCII).copyInto(animatedWebp)
        animatedWebp[20] = 0x02
        assertEquals(
            SniffedImage("webp", "image/webp", isAnimated = true),
            ImageDownloader.sniffImageHeader(animatedWebp)
        )

        assertEquals(
            SniffedImage("jpg", "image/jpeg"),
            ImageDownloader.sniffImageHeader(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
        )
        assertEquals(
            SniffedImage("bmp", "image/bmp"),
            ImageDownloader.sniffImageHeader("BM\u0000\u0000".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("heic", "image/heic"),
            ImageDownloader.sniffImageHeader("\u0000\u0000\u0000\u0018ftypheic".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("heif", "image/heif"),
            ImageDownloader.sniffImageHeader("\u0000\u0000\u0000\u0018ftypmif1".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("avif", "image/avif"),
            ImageDownloader.sniffImageHeader("\u0000\u0000\u0000\u0018ftypavif".toByteArray(Charsets.US_ASCII))
        )
        assertEquals(
            SniffedImage("avif", "image/avif", isAnimated = true),
            ImageDownloader.sniffImageHeader("\u0000\u0000\u0000\u0018ftypavis".toByteArray(Charsets.US_ASCII))
        )

        assertNull(ImageDownloader.sniffImageHeader(byteArrayOf(0xFF.toByte(), 0xD8.toByte())))
        assertNull(ImageDownloader.sniffImageHeader("<!DOCTYPE html>".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun parseExifOrientationMapsAllCases() {
        assertEquals(ExifTransform(0, false, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(ExifTransform(0, true, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_FLIP_HORIZONTAL))
        assertEquals(ExifTransform(180, false, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(ExifTransform(0, false, true), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_FLIP_VERTICAL))
        assertEquals(ExifTransform(270, true, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_TRANSPOSE))
        assertEquals(ExifTransform(90, false, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(ExifTransform(90, true, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_TRANSVERSE))
        assertEquals(ExifTransform(270, false, false), ImageDownloader.parseExifOrientation(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(ExifTransform(0, false, false), ImageDownloader.parseExifOrientation(0))
        assertEquals(ExifTransform(0, false, false), ImageDownloader.parseExifOrientation(99))
    }

    @Test
    fun computeDecodeSampleSizePreservesLongStripsAndBoundsLargeImages() {
        assertEquals(1, ImageDownloader.computeDecodeSampleSize(1000, 800))
        assertEquals(1, ImageDownloader.computeDecodeSampleSize(1000, 16000))
        assertEquals(2, ImageDownloader.computeDecodeSampleSize(1000, 20000))
        assertEquals(2, ImageDownloader.computeDecodeSampleSize(8000, 8000))
        assertEquals(1, ImageDownloader.computeDecodeSampleSize(0, 0))
    }

    @Test
    fun buildUniqueFilenameDisambiguatesSameMillisecondAndSanitizesExtension() {
        val a = ImageDownloader.buildUniqueFilename("mioo_image", ".PNG", nowMs = 1700000000000L, seq = 1L)
        val b = ImageDownloader.buildUniqueFilename("mioo_image", "  ", nowMs = 1700000000000L, seq = 2L)
        assertEquals("mioo_image_1700000000000_1.png", a)
        assertEquals("mioo_image_1700000000000_2.jpg", b)
        assertTrue(a != b)
    }

    @Test
    fun copyCappedEnforcesMaxBytesAndHandlesEmptyStream() {
        val exact = ByteArray(100) { 1 }
        val outExact = ByteArrayOutputStream()
        assertEquals(100L, ImageDownloader.copyCapped(ByteArrayInputStream(exact), outExact, 100L))
        assertEquals(100, outExact.size())

        val over = ByteArray(101) { 1 }
        assertEquals(-1L, ImageDownloader.copyCapped(ByteArrayInputStream(over), ByteArrayOutputStream(), 100L))

        assertEquals(0L, ImageDownloader.copyCapped(ByteArrayInputStream(ByteArray(0)), ByteArrayOutputStream(), 100L))
    }

    @Test
    fun isPathWithinRootPreventsSiblingPrefixAndTraversalEscape() {
        val tempBase = Files.createTempDirectory("mioo_root_test_").toFile()
        try {
            val root = File(tempBase, "app").apply { mkdirs() }
            val nested = File(root, "sub/image.jpg").apply { parentFile?.mkdirs(); writeText("x") }
            val siblingPrefix = File(tempBase, "app2/image.jpg").apply { parentFile?.mkdirs(); writeText("x") }
            val traversal = File(root, "../app2/image.jpg")

            assertTrue(ImageDownloader.isPathWithinRoot(nested, root))
            assertFalse(ImageDownloader.isPathWithinRoot(siblingPrefix, root))
            assertFalse(ImageDownloader.isPathWithinRoot(traversal, root))
        } finally {
            tempBase.deleteRecursively()
        }
    }

    @Test
    fun normalizeRotationDegreesHandlesNegativeAndFullTurns() {
        assertEquals(270, ImageDownloader.normalizeRotationDegrees(-90))
        assertEquals(0, ImageDownloader.normalizeRotationDegrees(0))
        assertEquals(0, ImageDownloader.normalizeRotationDegrees(360))
        assertEquals(90, ImageDownloader.normalizeRotationDegrees(450))
    }
}
