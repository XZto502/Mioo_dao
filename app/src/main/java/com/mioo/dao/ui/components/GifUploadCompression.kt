package com.mioo.dao.ui.components

import android.graphics.Bitmap
import com.bumptech.glide.gifdecoder.GifDecoder
import com.bumptech.glide.gifdecoder.GifHeaderParser
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun compressGifForUpload(source: File, maxBytes: Long): File {
    // Bound work on user-supplied animations before allocating decoder buffers.
    if (source.length() > 32L * 1024 * 1024) throw gifTooLarge()
    val data = ByteBuffer.wrap(source.readBytes())
    val header = GifHeaderParser().setData(data).parseHeader()
    val width = header.width
    val height = header.height
    val canvasPixels = width.toLong() * height
    if (header.status != GifDecoder.STATUS_OK || width <= 0 || height <= 0 || header.numFrames <= 0) {
        throw IOException("无法读取 GIF 动图")
    }
    if (canvasPixels > 8_000_000 || header.numFrames > 1000 || canvasPixels * header.numFrames > 200_000_000) {
        throw gifTooLarge()
    }
    val decoder = StandardGifDecoder(UploadBitmapProvider, header, data)
    val result = File.createTempFile("temp_upload_", ".gif", source.parentFile)
    var keepResult = false
    try {
        val longest = maxOf(width, height)
        var edge = longest.coerceAtMost(720)
        while (true) {
            coroutineContext.ensureActive()
            val outputWidth = (width * edge / longest).coerceAtLeast(1)
            val outputHeight = (height * edge / longest).coerceAtLeast(1)
            val pixels = IntArray(outputWidth * outputHeight)
            decoder.resetFrameIndex()
            try {
                result.outputStream().buffered().use { stream ->
                    val encoder = GifUploadEncoder(
                        LimitedGifOutput(stream, maxBytes), outputWidth, outputHeight, decoder.netscapeLoopCount,
                    )
                    repeat(header.numFrames) {
                        coroutineContext.ensureActive()
                        decoder.advance()
                        val frame = decoder.nextFrame ?: throw IOException("无法解码 GIF 帧")
                        try {
                            if (decoder.status != GifDecoder.STATUS_OK) throw IOException("GIF 动图数据不完整")
                            val scaled = Bitmap.createScaledBitmap(frame, outputWidth, outputHeight, true)
                            try {
                                scaled.getPixels(pixels, 0, outputWidth, 0, 0, outputWidth, outputHeight)
                                encoder.addFrame(pixels, decoder.nextDelay)
                            } finally {
                                if (scaled !== frame) scaled.recycle()
                            }
                        } finally {
                            frame.recycle()
                        }
                    }
                    encoder.finish()
                }
                keepResult = true
                return result
            } catch (_: GifSizeLimitExceeded) {
                if (edge <= 32) throw gifTooLarge()
                edge = (edge * 3 / 4).coerceAtLeast(32)
            }
        }
    } finally {
        decoder.clear()
        if (!keepResult) result.delete()
    }
}

private fun gifTooLarge() = IOException("GIF 动图太大，无法压缩到 2 MB，请缩小后重试")

private object UploadBitmapProvider : GifDecoder.BitmapProvider {
    override fun obtain(width: Int, height: Int, config: Bitmap.Config): Bitmap =
        Bitmap.createBitmap(width, height, config)
    override fun release(bitmap: Bitmap) = bitmap.recycle()
    override fun obtainByteArray(size: Int) = ByteArray(size)
    override fun release(bytes: ByteArray) = Unit
    override fun obtainIntArray(size: Int) = IntArray(size)
    override fun release(array: IntArray) = Unit
}

private class GifSizeLimitExceeded : IOException()

private class LimitedGifOutput(output: OutputStream, private var remaining: Long) : FilterOutputStream(output) {
    override fun write(value: Int) {
        checkSize(1)
        out.write(value)
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        checkSize(length)
        out.write(bytes, offset, length)
    }

    private fun checkSize(length: Int) {
        remaining -= length
        if (remaining < 0) throw GifSizeLimitExceeded()
    }
}
