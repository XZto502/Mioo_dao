package com.mioo.dao.data.repository

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A completed text download can still have missing or capped attachments. */
data class OfflineDownloadResult(
    val failedImages: Int = 0,
    val skippedImages: Int = 0,
) {
    fun completionMessage(): String {
        if (failedImages == 0 && skippedImages == 0) return "离线缓存已更新"
        val details = buildList {
            if (failedImages > 0) add("${failedImages} 张图片下载失败，可重试")
            if (skippedImages > 0) add("${skippedImages} 张图片超出离线数量上限")
        }
        return "正文已离线，" + details.joinToString("；")
    }
}

internal data class OfflineImageBatch(
    val files: Set<String>,
    val bytes: Long,
    val result: OfflineDownloadResult,
)

internal suspend fun collectOfflineImages(
    urls: Set<String>,
    maximum: Int,
    download: suspend (String) -> Pair<String, Long>?,
    onProcessed: suspend () -> Unit,
): OfflineImageBatch {
    val files = LinkedHashSet<String>()
    var bytes = 0L
    var failed = 0
    var attempted = 0
    for (url in urls) {
        currentCoroutineContext().ensureActive()
        if (attempted >= maximum) break
        attempted++
        val saved = download(url)
        if (saved == null) {
            failed++
        } else {
            files.add(saved.first)
            bytes += saved.second
        }
        onProcessed()
    }
    return OfflineImageBatch(files, bytes, OfflineDownloadResult(failed, urls.size - attempted))
}
