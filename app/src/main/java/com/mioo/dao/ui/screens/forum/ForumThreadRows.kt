package com.mioo.dao.ui.screens.forum

import com.mioo.dao.data.model.Thread
import com.mioo.dao.ui.components.ThreadListItem
import com.mioo.dao.ui.components.prewarmReadingTimes
import com.mioo.dao.ui.components.toFilteredThreadListItem
import com.mioo.dao.utils.KeywordMatcher
import java.util.IdentityHashMap

/** Reuse projections for the same immutable threads while the board's block rules stay the same. */
internal class ForumThreadRows(
    private val blockedThreads: Set<String> = emptySet(),
    private val blockedUsers: Set<String> = emptySet(),
    private val keywordMatcher: KeywordMatcher = KeywordMatcher.EMPTY
) {
    // A cached null item records a blocked thread so pagination can skip that work too.
    private class Projection(val item: ThreadListItem?)

    @Volatile
    private var previous = IdentityHashMap<Thread, Projection>()

    /** Called on the background dispatcher. Retain only the most recently projected list. */
    fun build(threads: List<Thread>): List<ThreadListItem> {
        val reusable = previous
        val next = IdentityHashMap<Thread, Projection>(threads.size)
        val items = ArrayList<ThreadListItem>(threads.size)
        val newTimes = ArrayList<String>()
        for (thread in threads) {
            val projection = reusable[thread] ?: Projection(
                thread.toFilteredThreadListItem(blockedThreads, blockedUsers, keywordMatcher)
            ).also {
                it.item?.let { item -> newTimes.add(item.postData.createdAt) }
            }
            next[thread] = projection
            projection.item?.let(items::add)
        }
        previous = next
        prewarmReadingTimes(newTimes)
        return items
    }
}
