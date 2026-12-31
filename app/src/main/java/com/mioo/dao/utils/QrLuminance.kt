package com.mioo.dao.utils

/** Same green-weighted luminance as ZXing RGBLuminanceSource, using just one ARGB row. */
internal inline fun qrLuminance(width: Int, height: Int, read: (Int, IntArray) -> Unit): ByteArray {
    val result = ByteArray(width * height)
    val row = IntArray(width)
    var index = 0
    for (y in 0 until height) {
        read(y, row)
        for (pixel in row) {
            val red = (pixel ushr 16) and 255
            val green = (pixel ushr 8) and 255
            val blue = pixel and 255
            result[index++] = ((red + 2 * green + blue) ushr 2).toByte()
        }
    }
    return result
}
