package com.mioo.dao.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OfflineDownloadResultTest {
    @Test
    fun reportsFailedImagesAndKeepsSuccessfulDownloads() {
        val completed = mutableListOf<String>()
        val batch = runBlocking {
            collectOfflineImages(
                urls = linkedSetOf("cover", "unavailable", "reply"),
                maximum = 10,
                download = { name ->
                    completed.add(name)
                    if (name == "unavailable") null else name to 5L
                },
                onProcessed = { completed.add("progress") },
            )
        }
        assertEquals(listOf("cover", "progress", "unavailable", "progress", "reply", "progress"), completed)
        assertEquals(setOf("cover", "reply"), batch.files)
        assertEquals(10L, batch.bytes)
        assertEquals(OfflineDownloadResult(failedImages = 1), batch.result)
        assertEquals("正文已离线，1 张图片下载失败，可重试", batch.result.completionMessage())
    }

    @Test
    fun reportsTheLimitSeparatelyFromFailures() {
        val batch = runBlocking {
            collectOfflineImages(
                urls = linkedSetOf("primary", "over-limit"),
                maximum = 1,
                download = { name ->
                    assertEquals("primary", name)
                    null
                },
                onProcessed = {},
            )
        }
        assertEquals(emptySet<String>(), batch.files)
        assertEquals(OfflineDownloadResult(failedImages = 1, skippedImages = 1), batch.result)
        assertEquals("正文已离线，1 张图片下载失败，可重试；1 张图片超出离线数量上限", batch.result.completionMessage())
    }

    @Test
    fun reportsFullSuccessOnlyWhenNoImagesAreMissing() {
        val batch = runBlocking {
            collectOfflineImages(emptySet(), 10, download = { error("No image to download") }, onProcessed = {})
        }
        assertEquals("离线缓存已更新", batch.result.completionMessage())
    }

    @Test
    fun doesNotConvertCancellationIntoAPartialSuccess() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                collectOfflineImages(
                    urls = setOf("image"),
                    maximum = 1,
                    download = { throw CancellationException("stopped") },
                    onProcessed = { error("Cancelled download should not count as processed") },
                )
            }
        }
    }
}
