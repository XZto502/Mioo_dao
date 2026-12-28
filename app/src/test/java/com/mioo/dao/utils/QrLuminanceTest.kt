package com.mioo.dao.utils

import com.google.zxing.BinaryBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

class QrLuminanceTest {
    @Test fun reusesOneRowAndMatchesZxingOnColorAndAlpha() {
        val random = Random(739)
        val width = 257
        val height = 101
        val pixels = IntArray(width * height) { random.nextInt() }
        var buffer: IntArray? = null
        val actual = qrLuminance(width, height) { y, row ->
            if (y == 0) buffer = row
            assertSame(buffer, row)
            pixels.copyInto(row, 0, y * width, (y + 1) * width)
        }
        assertArrayEquals(RGBLuminanceSource(width, height, pixels).matrix, actual)
    }

    @Test fun decodesQrCodeFromTheSingleChannelBuffer() {
        val data = "mioo-qr-test-2026"
        val bits = QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, 229, 175)
        val w = bits.width
        val h = bits.height
        val bytes = qrLuminance(w, h) { y, row ->
            for (x in row.indices) row[x] = if (bits[x, y]) 0xff000000.toInt() else -1
        }
        val source = PlanarYUVLuminanceSource(bytes, w, h, 0, 0, w, h, false)
        assertEquals(data, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
    }
}
