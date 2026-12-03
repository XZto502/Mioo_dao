package com.mioo.dao.ui.screens.settings

import android.content.Context
import android.net.Uri
import com.squareup.moshi.Moshi

private val cookieJsonAdapter = Moshi.Builder().build().adapter(Any::class.java)

private fun parseCookieJsonObject(raw: String): Map<*, *>? =
    runCatching { cookieJsonAdapter.fromJson(raw) as? Map<*, *> }.getOrNull()

private fun Map<*, *>.optNonBlankString(key: String): String =
    when (val value = this[key]) {
        is String -> value
        is Number, is Boolean -> value.toString()
        else -> ""
    }.takeIf { it.isNotBlank() }.orEmpty()

/**
 * Accept a cookie QR. JSON must contain a non-blank cookie or userhash.
 * A raw userhash is stored only when it looks like a cookie, not a URL or sentence.
 * Returns the same string the app already saves (full JSON, or the raw hash).
 */
internal fun parseImportedCookie(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    if (text.startsWith("{")) {
        val obj = parseCookieJsonObject(text) ?: return null
        val value = obj.optNonBlankString("cookie").ifBlank { obj.optNonBlankString("userhash") }
        return if (value.isNotBlank()) text else null
    }
    if (text.length !in 8..512) return null
    if (text.any { it.isWhitespace() }) return null
    if (text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) {
        return null
    }
    return text
}

/** 饼干的岛方 ID：仅认 JSON 里的 userhash 字段，原样返回（X岛为 7 位随机 ID，不截断）。 */
internal fun cookieSixCharId(cookie: String): String {
    if (cookie.startsWith("{")) {
        val userhash = parseCookieJsonObject(cookie)?.optNonBlankString("userhash").orEmpty()
        if (userhash.isNotBlank()) return userhash
    }
    return ""
}

internal fun scanQrFromUri(context: Context, uri: Uri, onResult: (String?) -> Unit) {
    Thread {
        val text = try {
            decodeQrFromUri(context, uri)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onResult(text)
        }
    }.start()
}

private fun decodeQrFromUri(context: Context, uri: Uri): String? {
    val resolver = context.contentResolver
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
        android.graphics.BitmapFactory.decodeStream(stream, null, bounds)
    }
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (width <= 0 || height <= 0) return null
    var sample = 1
    while (width / sample > 1024 || height / sample > 1024) {
        sample *= 2
    }
    val opts = android.graphics.BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
    val bitmap = resolver.openInputStream(uri)?.use { stream ->
        android.graphics.BitmapFactory.decodeStream(stream, null, opts)
    } ?: return null
    return try {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = com.google.zxing.RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        val binaryBitmap = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
        com.google.zxing.qrcode.QRCodeReader().decode(binaryBitmap).text
    } finally {
        bitmap.recycle()
    }
}
