package com.mioo.dao.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.DecodeHintType
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 看图器的静默二维码检测优先复用本地图片，只尝试 QR 格式。
 * 无码/失败一律返回 null（不打扰）。命中结果交给 [openResult] 处理。
 */
object QrDetector {

    private const val MAX_BYTES = 20 * 1024 * 1024

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** Use the same encoded source as the viewer. Keep the snapshot pinned until decode finishes. */
    @OptIn(ExperimentalCoilApi::class)
    suspend fun detect(context: Context, imageUrl: String, maxDim: Int = 1280): String? =
        withContext(Dispatchers.IO) {
            if (maxDim <= 0) return@withContext null
            try {
                if (OfflineImageStore.isIslandImageUrl(imageUrl)) {
                    OfflineImageStore.resolveLocalFile(OfflineImageStore.dir(context), imageUrl)?.let {
                        return@withContext scanFile(it, maxDim)
                    }
                }
                val snapshot = try {
                    context.imageLoader.diskCache?.openSnapshot(imageUrl)
                } catch (_: java.io.IOException) {
                    null
                }
                snapshot?.use { return@withContext scanFile(it.data.toFile(), maxDim) }

                // A memory hit can outlive the corresponding disk entry.
                ensureActive()
                val request = Request.Builder().url(imageUrl).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    if (body.contentLength() > MAX_BYTES) return@withContext null
                    val bytes = readCapped(body.byteStream(), MAX_BYTES) ?: return@withContext null
                    scan(maxDim) { options -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    private suspend fun scanFile(file: java.io.File, maxDim: Int): String? {
        if (file.length() !in 1L..MAX_BYTES.toLong()) return null
        return scan(maxDim) { BitmapFactory.decodeFile(file.path, it) }
    }

    private suspend fun scan(maxDim: Int, decode: (BitmapFactory.Options) -> Bitmap?): String? {
        val ctx = currentCoroutineContext()
        ctx.ensureActive()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        ctx.ensureActive()
        val bitmap = decode(BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }) ?: return null
        val w = bitmap.width
        val h = bitmap.height
        val luminance = try {
            qrLuminance(w, h) { y, row ->
                ctx.ensureActive()
                bitmap.getPixels(row, 0, w, 0, y, w, 1)
            }
        } finally {
            bitmap.recycle()
        }
        ctx.ensureActive()
        val source = PlanarYUVLuminanceSource(luminance, w, h, 0, 0, w, h, false)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
    }

    /** 命中后处理：URL 直接打开，其他内容复制到剪贴板。 */
    fun openResult(context: Context, text: String) {
        val trimmed = text.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } else {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                as? android.content.ClipboardManager
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("qr", trimmed))
            Toast.makeText(context, "二维码内容已复制", Toast.LENGTH_SHORT).show()
        }
    }

    private fun readCapped(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        stream.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                total += n
                if (total > maxBytes) return null
                buffer.write(chunk, 0, n)
            }
            return buffer.toByteArray()
        }
    }
}
