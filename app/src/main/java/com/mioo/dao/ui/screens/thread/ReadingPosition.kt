package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.local.ThreadProgressEntity
import com.mioo.dao.data.local.ReaderProgressEntity

/** Keep page turns out of the screen's observable list state. The reader can switch
 * between the independently paginated PO and full views without losing either anchor.
 */
internal class ReaderPositions {
    var latest: ReaderProgressEntity? = null
        private set
    private var normal: ReaderProgressEntity? = null
    private var po: ReaderProgressEntity? = null

    fun forMode(poOnly: Boolean) = if (poOnly) po else normal

    fun record(position: ReaderProgressEntity) {
        latest = position
        if (position.poOnly) po = position else normal = position
    }

    fun clear() {
        latest = null
        normal = null
        po = null
    }
}

/** The PO endpoint paginates independently. Only the normal position belongs in thread_progress. */
internal class ThreadReadingPositions {
    private var normal: ThreadProgressEntity? = null
    private var po: ThreadProgressEntity? = null

    fun forMode(poOnly: Boolean) = if (poOnly) po else normal

    suspend fun forOpening(
        poOnly: Boolean,
        jumpToLatest: Boolean,
        readNormal: suspend () -> ThreadProgressEntity?
    ): ThreadProgressEntity? {
        if (jumpToLatest) return null
        if (poOnly) return po
        return normal ?: readNormal()?.also { normal = it }
    }

    fun record(poOnly: Boolean, position: ThreadProgressEntity): ThreadProgressEntity? {
        if (poOnly) {
            po = position
            return null
        }
        normal = position
        return position
    }

    fun clear() {
        normal = null
        po = null
    }
}

/** Main-thread fallback for saving progress after the lazy list has already left layout. */
internal class LastVisibleReadingPosition {
    private var key: Any? = null
    private var offset = 0

    fun record(visibleKey: Any?, visibleOffset: Int) {
        if (visibleKey == null) return
        key = visibleKey
        offset = visibleOffset
    }

    fun resolve(visibleKey: Any?, visibleOffset: Int): Pair<Any, Int>? =
        if (visibleKey != null) visibleKey to visibleOffset else key?.let { it to offset }
}

/** Preserve a visible real floor, not the promotional floor repeated on every API page. */
internal fun resolvePrependReadingAnchor(
    visible: List<Pair<String, Int>>, newIds: List<String>, threadId: String, hasMain: Boolean
): Pair<Int, Int>? {
    for ((key, offset) in visible) {
        if (key == "9999999") continue
        if (hasMain && key == "main_$threadId") return 0 to -offset
        val index = newIds.indexOf(key)
        if (index >= 0) return (index + 1) to -offset
    }
    return null
}

/** Existing rows can be targeted during append/refresh, but not during replacement. */
internal inline fun loadedPageJumpIndex(
    page: Int, startPage: Int, isReplacing: Boolean, findFirstReplyIndex: () -> Int
): Int? {
    if (isReplacing) return null
    if (page == 1 && startPage == 1) return 0
    val index = findFirstReplyIndex()
    return if (index >= 0) index + 1 else null
}

/** 存储索引保留 0=主楼，后续页的 LazyColumn 则不含主楼。 */
internal fun readingLazyIndex(savedIndex: Int, hasMainPost: Boolean): Int =
    (savedIndex - if (hasMainPost) 0 else 1).coerceAtLeast(0)

internal fun savedIndexForPostId(
    postId: String?,
    mainPostId: String?,
    startPage: Int,
    replyIds: List<String>
): Int? {
    val normalized = postId?.takeIf { it.isNotBlank() && it != "9999999" } ?: return null
    if (startPage <= 1 && mainPostId != null && normalized == mainPostId) return 0
    val replyIdx = replyIds.indexOf(normalized)
    return if (replyIdx >= 0) replyIdx + 1 else null
}

internal fun shouldLoadPreviousAtEdge(
    dragY: Float,
    isDrag: Boolean,
    canScrollBackward: Boolean,
    startPage: Int,
    isLoading: Boolean,
    isRestoring: Boolean
): Boolean = isDrag && dragY > 0f && !canScrollBackward && startPage > 1 &&
    !isLoading && !isRestoring

internal fun resolveReadingIndex(postId: String?, threadId: String, visibleIds: List<String>, fallback: Int): Int {
    if (postId == threadId) return 0
    val index = visibleIds.indexOf(postId)
    return if (index >= 0) index + 1 else fallback.coerceAtLeast(0)
}

/** Convert page-local legacy positions into a window containing adjacent pages. */
internal fun resolveWindowReadingIndex(
    postId: String?, threadId: String, targetPageIds: List<String>,
    windowIds: List<String>, localIndex: Int, targetPage: Int
): Int {
    if (postId == threadId || (postId == null && localIndex == 0 && targetPage == 1)) return 0
    val anchor = postId?.takeIf { it != "9999999" && it in windowIds }
        ?: targetPageIds.getOrNull((localIndex - 1).coerceAtLeast(0))?.takeUnless { it == "9999999" }
        ?: targetPageIds.firstOrNull { it != "9999999" }
        ?: targetPageIds.lastOrNull()
    return resolveReadingIndex(anchor, threadId, windowIds, 0)
}

/** Tracks vertical drag intent for the thread creator button, including short non-scrollable pages. */
internal class CreatorButtonScrollTracker(
    private val hideDistancePx: Float,
    private val showDistancePx: Float
) {
    private var directionDistance = 0f

    fun onDrag(
        deltaY: Float,
        currentVisible: Boolean,
        atTop: Boolean = false,
        atBottom: Boolean = false
    ): Boolean {
        if (deltaY == 0f) return currentVisible
        if (atTop && deltaY > 0f) {
            directionDistance = 0f
            return true
        }
        if (atBottom && deltaY < 0f) {
            directionDistance = 0f
            return currentVisible
        }
        if (directionDistance * deltaY < 0f) {
            directionDistance = 0f
        }
        directionDistance += deltaY
        return when {
            directionDistance <= -hideDistancePx -> {
                directionDistance = 0f
                false
            }
            directionDistance >= showDistancePx -> {
                directionDistance = 0f
                true
            }
            else -> currentVisible
        }
    }

    fun reset() {
        directionDistance = 0f
    }
}

/**
 * When the reply bar floats back up near the thread tail, compute how many pixels
 * the list should scroll forward so the last reply card / tail stays cleanly above it.
 */
internal fun computeTailClearanceScrollPx(
    lastVisibleIndex: Int,
    totalItemsCount: Int,
    lastItemBottomPx: Int,
    viewportEndOffsetPx: Int,
    replyBarHeightPx: Int,
    clearanceGapPx: Int,
    isLastPage: Boolean,
    canScrollForward: Boolean
): Float {
    if (!isLastPage || !canScrollForward || totalItemsCount <= 0 || replyBarHeightPx <= 0) return 0f
    if (lastVisibleIndex < totalItemsCount - 2) return 0f
    val safeBottom = viewportEndOffsetPx - replyBarHeightPx - clearanceGapPx
    return (lastItemBottomPx - safeBottom).coerceAtLeast(0).toFloat()
}

/**
 * True when the user is in the thread tail zone where hiding the reply bar on upward drags
 * would immediately bounce back or fight the tail auto-restore.
 */
internal fun isInReplyBarTailZone(
    isLastPage: Boolean,
    canScrollForward: Boolean,
    tailItemVisible: Boolean
): Boolean = !canScrollForward || (isLastPage && tailItemVisible)

/**
 * Proportional duration so mid-flight up/down reversals keep consistent velocity.
 */
internal fun replyBarSlideDurationMs(
    current: Float,
    target: Float,
    showDurationMs: Int = 440,
    hideDurationMs: Int = 420,
    minDurationMs: Int = 120
): Int {
    val distance = kotlin.math.abs(target - current).coerceIn(0f, 1f)
    if (distance < 0.001f) return 0
    val baseMs = if (target < current) showDurationMs else hideDurationMs
    return kotlin.math.round(baseMs * distance).toInt().coerceAtLeast(minDurationMs)
}
