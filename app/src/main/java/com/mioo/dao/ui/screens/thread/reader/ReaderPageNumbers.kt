package com.mioo.dao.ui.screens.thread.reader

/** Offset is zero based within one server page, never a floor or character offset. */
internal data class ReaderPageTarget(val serverPage: Int, val offset: Int)

internal fun readerPageLabel(index: Int, total: Int, more: Boolean): String {
    if (total <= 0) return "阅读页 —"
    return "阅读页 ${index.coerceIn(0, total - 1) + 1}/$total" + if (more) "+" else ""
}

internal data class ReaderLanding(
    val index: Int,
    val consumedTurn: Boolean = false,
    val consumedJump: Boolean = false
) {
    val preserveAnchor get() = !consumedTurn && !consumedJump
}

internal fun readerLanding(
    pages: List<NovelPage>,
    postId: String?,
    offset: Int,
    serverPage: Int?,
    jump: ReaderPageTarget? = null,
    turn: Int = 0
): ReaderLanding {
    if (jump != null) {
        val first = pages.indexOfFirst { it.serverPageNumber == jump.serverPage }
        if (first >= 0) {
            val last = pages.indexOfLast { it.serverPageNumber == jump.serverPage }
            return ReaderLanding(first + jump.offset.coerceIn(0, last - first), consumedJump = true)
        }
    }
    val restored = findPageIndexForAnchor(pages, postId, offset, serverPage)
    val next = restored + turn
    return if (turn != 0 && next in pages.indices) ReaderLanding(next, consumedTurn = true)
    else ReaderLanding(restored)
}

/**
 * A thread can reopen with a much smaller loaded window. Keep the measured lengths of
 * adjacent server pages so that the footer and slider still refer to the same screens.
 * Counts are local layout hints only. They must never replace the saved text anchor.
 */
internal class ReaderPageNumbers private constructor(
    private val layout: Int,
    private val counts: Map<Int, Int>,
    val beforeLoaded: Int
) {
    val total = counts.values.sum()
    val lastServerPage = counts.keys.lastOrNull() ?: 0
    val encoded = counts.entries.joinToString(",", prefix = "$layout;") { "${it.key}:${it.value}" }

    fun target(index: Int): ReaderPageTarget? {
        if (index !in 0 until total) return null
        var remaining = index
        for ((page, count) in counts) {
            if (remaining < count) return ReaderPageTarget(page, remaining)
            remaining -= count
        }
        return null
    }

    companion object {
        fun measure(
            pages: List<NovelPage>,
            layout: Int,
            previous: String,
            totalServerPages: Int
        ): ReaderPageNumbers {
            val measured = pages.groupingBy { it.serverPageNumber }.eachCount()
            if (measured.isEmpty()) return ReaderPageNumbers(layout, emptyMap(), 0)
            val start = measured.keys.min()
            val end = measured.keys.max()
            val counts = sortedMapOf<Int, Int>()
            if (previous.substringBefore(';').toIntOrNull() == layout) {
                for (entry in previous.substringAfter(';', "").splitToSequence(',')) {
                    val page = entry.substringBefore(':').toIntOrNull() ?: continue
                    val size = entry.substringAfter(':', "").toIntOrNull() ?: continue
                    if (page in 1..totalServerPages && page !in start..end && size > 0) counts[page] = size
                }
                // A jump to a distant, unmeasured part of a thread starts a new range.
                if (start - 1 !in counts) counts.headMap(start).clear()
                if (end + 1 !in counts) counts.tailMap(end).clear()
            }
            counts.putAll(measured)
            return ReaderPageNumbers(layout, counts, counts.headMap(start).values.sum())
        }
    }
}

/** Keep the exact saved character across passive reflows, even if another floor now starts the page. */
internal fun NovelPage.restoredReaderAnchor(postId: String?, offset: Int): Pair<String, Int>? {
    if (!postId.isNullOrBlank() && postId != "9999999" && items.any { it.postId == postId }) {
        return postId to offset.coerceAtLeast(0)
    }
    return readerAnchor()
}
