package com.mioo.dao.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.memory.MemoryCache
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Prefetch thumbnail bitmaps just ahead of the visible window.
 * Waits for scroll settle to avoid competing with the first fling on cold start.
 */
@Composable
fun PrefetchListImages(
    imageUrls: List<String?>,
    listState: LazyListState,
    @Suppress("UNUSED_PARAMETER") sizePx: Int = ListThumbImage.SIZE_PX,
    ahead: Int = 6,
    /** Delay before first prefetch so cold-start first scroll isn't decoder-bound. */
    initialDelayMs: Long = 450,
    /**
     * When false (drawer open / board switch / page transition), do not enqueue decodes
     * so GPU/CPU stay free for the transition.
     */
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val imageLoader = context.imageLoader
    // These lists are lazy projections. Structural equality would read the entire
    // history when a same-size snapshot is refreshed, defeating windowed prefetch.
    val latestUrls by remember {
        mutableStateOf(imageUrls, referentialEqualityPolicy())
    }.apply { value = imageUrls }

    // Match the thumbnail request's original-size decode and cache keys.
    // Key without imageUrls list reference so paging appends don't tear down active batches or re-wait delay.
    LaunchedEffect(listState, ahead, enabled, initialDelayMs, imageLoader) {
        if (!enabled) return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ListThumbImage.warmSizeCache(context)
        }
        delay(initialDelayMs)
        if (!enabled) return@LaunchedEffect

        val memoryCache = imageLoader.memoryCache
        var lastSettledFirst = -1
        var directionBackward = false

        snapshotFlow {
            // Avoid observing layoutInfo during a fling: only the scroll state
            // needs to wake this flow until the list settles again.
            val urlsNow = latestUrls
            if (urlsNow.isEmpty() || listState.isScrollInProgress) return@snapshotFlow null
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val first = (visible.firstOrNull()?.index ?: listState.firstVisibleItemIndex).coerceAtLeast(0)
            val last = (visible.lastOrNull()?.index
                ?: (first + visible.size.coerceAtLeast(1) - 1)).coerceAtLeast(first)
            if (lastSettledFirst >= 0) {
                if (first < lastSettledFirst) {
                    directionBackward = true
                } else if (first > lastSettledFirst) {
                    directionBackward = false
                }
            }
            lastSettledFirst = first
            computePrefetchWindow(
                firstVisible = first,
                lastVisible = last,
                totalCount = urlsNow.size,
                ahead = ahead,
                scrollingBackward = directionBackward
            )
        }
            .distinctUntilChanged()
            .collectLatest { window ->
                if (window == null || window.isEmpty || !enabled) return@collectLatest
                val urlsNow = latestUrls
                val safeEnd = window.endExclusive.coerceAtMost(urlsNow.size)
                val safeStart = window.start.coerceAtLeast(0)
                if (safeStart >= safeEnd) return@collectLatest
                val safeWindow = window.copy(start = safeStart, endExclusive = safeEnd)
                val urls = safeWindow.indices().asSequence().mapNotNull { urlsNow.getOrNull(it) }
                    .filter { it.isNotBlank() }.map(IslandImage::listUrl)
                holdPrefetchBatch(
                    urls,
                    isCached = { memoryCache?.get(MemoryCache.Key(it)) != null },
                    enqueue = { url ->
                        val request = imageLoader.enqueue(
                            ListThumbImage.request(context, url) { w, h ->
                                ListThumbImage.recordSize(url, w, h)
                            }
                        )
                        val release: () -> Unit = { request.dispose() }
                        release
                    }
                )
            }
    }
}

internal data class PrefetchWindow(
    val start: Int,
    val endExclusive: Int,
    val reverseOrder: Boolean = false
) {
    val isEmpty: Boolean get() = start >= endExclusive

    fun indices(): IntProgression =
        if (reverseOrder) (endExclusive - 1) downTo start
        else start until endExclusive
}

internal fun computePrefetchWindow(
    firstVisible: Int,
    lastVisible: Int,
    totalCount: Int,
    ahead: Int,
    scrollingBackward: Boolean
): PrefetchWindow {
    if (totalCount <= 0 || ahead <= 0) return PrefetchWindow(0, 0, scrollingBackward)
    val safeFirst = firstVisible.coerceIn(0, totalCount - 1)
    val safeLast = lastVisible.coerceIn(safeFirst, totalCount - 1)
    return if (scrollingBackward) {
        val endExclusive = safeFirst
        val start = (safeFirst - ahead).coerceAtLeast(0)
        PrefetchWindow(start = start, endExclusive = endExclusive, reverseOrder = true)
    } else {
        val start = (safeLast + 1).coerceAtMost(totalCount)
        val endExclusive = (safeLast + 1 + ahead).coerceAtMost(totalCount)
        PrefetchWindow(start = start, endExclusive = endExclusive, reverseOrder = false)
    }
}

fun prefetchImageUrls(
    context: android.content.Context,
    urls: Collection<String?>,
    @Suppress("UNUSED_PARAMETER") sizePx: Int = ListThumbImage.SIZE_PX,
    limit: Int = 8
) {
    val loader = context.imageLoader
    val memoryCache = loader.memoryCache
    var count = 0
    for (url in urls) {
        if (url.isNullOrBlank()) continue
        val listUrl = IslandImage.listUrl(url)
        if (memoryCache?.get(MemoryCache.Key(listUrl)) != null) continue
        loader.enqueue(
            ListThumbImage.request(context, listUrl) { w, h ->
                ListThumbImage.recordSize(listUrl, w, h)
            }
        )
        count++
        if (count >= limit) break
    }
}
