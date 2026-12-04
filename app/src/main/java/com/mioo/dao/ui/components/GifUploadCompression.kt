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
import kotlin.math.sqrt
import kotlinx.coroutines.ensureActive

internal data class SelectedFrame(val sourceIndex: Int, val delayMillis: Int)

internal fun selectFramesForStep(delays: IntArray, frameStep: Int): List<SelectedFrame> {
    if (delays.isEmpty()) return emptyList()
    val step = frameStep.coerceAtLeast(1)
    if (step == 1) {
        return List(delays.size) { index -> SelectedFrame(index, delays[index]) }
    }
    val selected = ArrayList<SelectedFrame>((delays.size + step - 1) / step)
    var i = 0
    while (i < delays.size) {
        val end = minOf(i + step, delays.size)
        var totalDelay = 0
        for (j in i until end) {
            totalDelay += delays[j]
        }
        selected.add(SelectedFrame(i, totalDelay))
        i = end
    }
    return selected
}

internal fun estimateNextGifEdge(
    currentEdge: Int,
    framesWritten: Int,
    totalFrames: Int,
    maxBytes: Long,
    minEdge: Int = 32,
): Int {
    val estimatedBytes = maxBytes.toDouble() * totalFrames.coerceAtLeast(1) / framesWritten.coerceAtLeast(1)
    val targetBytes = maxBytes * 0.94
    val scale = sqrt(targetBytes / estimatedBytes).coerceIn(0.60, 0.90)
    return (currentEdge * scale).toInt().coerceIn(minEdge, (currentEdge - 1).coerceAtLeast(minEdge))
}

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
    var bestFile: File? = null
    var returnedFile: File? = null
    try {
        val delays = IntArray(header.numFrames) { decoder.getDelay(it).coerceAtLeast(0) }
        val avgDelayMs = delays.sumOf { if (it > 0) it else 20 }.toDouble() / header.numFrames

        // Pass 1: sample pixels across all frames to build an adaptive 255-color palette.
        val sampleStride = maxOf(1, (canvasPixels * header.numFrames / 180_000L).toInt())
        val rawPixels = IntArray(width * height)
        val sampler = GifPaletteSampler()
        decoder.resetFrameIndex()
        repeat(header.numFrames) {
            coroutineContext.ensureActive()
            decoder.advance()
            val frame = decoder.nextFrame ?: throw IOException("无法解码 GIF 帧")
            try {
                if (decoder.status != GifDecoder.STATUS_OK) throw IOException("GIF 动图数据不完整")
                frame.getPixels(rawPixels, 0, width, 0, 0, width, height)
                sampler.addPixels(rawPixels, stride = sampleStride)
            } finally {
                frame.recycle()
            }
        }
        val adaptivePalette = sampler.build()

        // Pass 2+: encode with delta sub-rect compression, adaptive resolution search, and FPS decimation.
        val longest = maxOf(width, height)
        var frameStep = 1
        var edge = longest.coerceAtMost(1080)
        var failedEdge = Int.MAX_VALUE
        var bestEdge = 0
        var refinements = 0

        while (true) {
            coroutineContext.ensureActive()
            val selectedFrames = selectFramesForStep(delays, frameStep)
            val delayBySourceIndex = IntArray(header.numFrames) { -1 }
            selectedFrames.forEach { delayBySourceIndex[it.sourceIndex] = it.delayMillis }

            val outputWidth = (width * edge / longest).coerceAtLeast(1)
            val outputHeight = (height * edge / longest).coerceAtLeast(1)
            val pixels = IntArray(outputWidth * outputHeight)
            val attemptFile = File.createTempFile("temp_upload_", ".gif", source.parentFile)
            var framesWritten = 0
            decoder.resetFrameIndex()

            try {
                attemptFile.outputStream().buffered().use { stream ->
                    val encoder = GifUploadEncoder(
                        output = LimitedGifOutput(stream, maxBytes),
                        width = outputWidth,
                        height = outputHeight,
                        repeatCount = decoder.netscapeLoopCount,
                        palette = adaptivePalette,
                        deltaToleranceSq = 24,
                    )
                    for (frameIndex in 0 until header.numFrames) {
                        coroutineContext.ensureActive()
                        decoder.advance()
                        val frame = decoder.nextFrame ?: throw IOException("无法解码 GIF 帧")
                        try {
                            if (decoder.status != GifDecoder.STATUS_OK) throw IOException("GIF 动图数据不完整")
                            val keptDelay = delayBySourceIndex[frameIndex]
                            if (keptDelay < 0) continue
                            val scaled = if (outputWidth == width && outputHeight == height) {
                                frame
                            } else {
                                Bitmap.createScaledBitmap(frame, outputWidth, outputHeight, true)
                            }
                            try {
                                scaled.getPixels(pixels, 0, outputWidth, 0, 0, outputWidth, outputHeight)
                                encoder.addFrame(pixels, keptDelay)
                                framesWritten++
                            } finally {
                                if (scaled !== frame) scaled.recycle()
                            }
                        } finally {
                            frame.recycle()
                        }
                    }
                    encoder.finish()
                }

                if (failedEdge != Int.MAX_VALUE &&
                    attemptFile.length() < (maxBytes * 0.80).toLong() &&
                    failedEdge - edge >= 40 &&
                    refinements < 2
                ) {
                    bestFile?.delete()
                    bestFile = attemptFile
                    bestEdge = edge
                    refinements++
                    edge = (edge + failedEdge) / 2
                    continue
                }

                bestFile?.delete()
                bestFile = null
                returnedFile = attemptFile
                return attemptFile
            } catch (_: GifSizeLimitExceeded) {
                attemptFile.delete()
                if (bestFile != null) {
                    if (edge - bestEdge >= 40 && refinements < 2) {
                        refinements++
                        edge = (bestEdge + edge) / 2
                        continue
                    }
                    returnedFile = bestFile
                    bestFile = null
                    return returnedFile
                }

                failedEdge = minOf(failedEdge, edge)
                val nextEdge = estimateNextGifEdge(edge, framesWritten, selectedFrames.size, maxBytes)
                if (frameStep == 1 && nextEdge < minOf(longest, 480) && header.numFrames >= 24 && avgDelayMs <= 65.0) {
                    frameStep = 2
                    edge = minOf(longest, 800)
                    failedEdge = Int.MAX_VALUE
                    continue
                }
                if (frameStep == 2 && nextEdge < minOf(longest, 320) && header.numFrames >= 48 && avgDelayMs <= 45.0) {
                    frameStep = 3
                    edge = minOf(longest, 600)
                    failedEdge = Int.MAX_VALUE
                    continue
                }
                if (edge <= 32) throw gifTooLarge()
                edge = nextEdge
            } catch (t: Throwable) {
                attemptFile.delete()
                throw t
            }
        }
    } finally {
        decoder.clear()
        if (bestFile != null && bestFile !== returnedFile) {
            bestFile.delete()
        }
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
