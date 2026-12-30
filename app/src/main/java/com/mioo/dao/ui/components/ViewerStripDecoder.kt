package com.mioo.dao.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.DecodeUtils
import coil.decode.Decoder
import coil.decode.ImageSource
import coil.decode.isAnimatedWebP
import coil.fetch.SourceResult
import coil.request.Options
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

private const val TileEdge = 2048
private const val MaxStripPixels = 8L * 1024 * 1024 // 32 MiB of ARGB_8888 per image.

// Keep the original width whenever possible. Bound both texture dimensions
// and total allocations, including rounding on the last, partial tile.
internal fun viewerStripSampleSize(width: Int, height: Int, maxPx: Int): Int? {
    if (height <= maxPx || !isViewerStrip(width, height)) return null
    var sample = 1
    while (true) {
        val w = (width - 1) / sample + 1
        val h = (height - 1) / sample + 1
        if (w <= TileEdge && h <= TileEdge * 32 && w.toLong() * h <= MaxStripPixels) return sample
        sample *= 2
    }
}

/** Viewer only. Coil owns the encoded source, including offline files and cached downloads. */
internal class ViewerStripDecoder(private val maxPx: Int) : Decoder.Factory {
    override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader) = Decoder {
        try {
            decodeStrip(result.source)
        } catch (_: IOException) {
            null // Let the normal Coil decoder handle unsupported or malformed images.
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private suspend fun decodeStrip(source: ImageSource): DecodeResult? {
        // Peek so returning null leaves the next decoder at byte zero.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(source.source().peek().inputStream(), null, bounds)
        val sample = viewerStripSampleSize(bounds.outWidth, bounds.outHeight, maxPx) ?: return null
        when (bounds.outMimeType) {
            "image/png", "image/jpeg" -> Unit
            "image/webp" -> if (DecodeUtils.isAnimatedWebP(source.source())) return null
            else -> return null
        }
        val path = source.file().toString()
        // Region decoding uses raw pixel coordinates. Leave EXIF transforms to Coil.
        val exif = ExifInterface(path)
        if (exif.isFlipped || exif.rotationDegrees != 0) return null
        val decoder = if (Build.VERSION.SDK_INT >= 31) {
            BitmapRegionDecoder.newInstance(path)
        } else {
            @Suppress("DEPRECATION")
            BitmapRegionDecoder.newInstance(path, false)
        } ?: return null
        val tiles = mutableListOf<Bitmap>()
        var complete = false
        try {
            val width = decoder.width
            val height = decoder.height
            val tileHeight = TileEdge * sample
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            for (top in 0 until height step tileHeight) {
                currentCoroutineContext().ensureActive()
                val bottom = top + minOf(height - top, tileHeight)
                tiles += decoder.decodeRegion(Rect(0, top, width, bottom), options) ?: return null
            }
            complete = true
            return DecodeResult(StripDrawable(width, height, tileHeight, tiles), isSampled = sample > 1)
        } finally {
            decoder.recycle()
            if (!complete) tiles.forEach { it.recycle() }
        }
    }
}

/** Preserve source proportions for Fit and gestures even when the last tile was rounded. */
private class StripDrawable(
    private val width: Int,
    private val height: Int,
    private val tileHeight: Int,
    private val tiles: List<Bitmap>
) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height

    override fun draw(canvas: Canvas) {
        dst.set(bounds)
        val scale = bounds.height().toFloat() / height
        tiles.forEachIndexed { index, tile ->
            dst.bottom = if (index == tiles.lastIndex) bounds.bottom.toFloat()
            else bounds.top + (index + 1) * tileHeight * scale
            canvas.drawBitmap(tile, null, dst, paint)
            dst.top = dst.bottom
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
