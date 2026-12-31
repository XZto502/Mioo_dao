package com.mioo.dao.data.repository

import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.utils.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** readCount >= 0 requests the successor of postId. Page hints always use normal pagination. */
data class FloorDestination(
    val threadId: String,
    val postId: Long,
    val page: Int = 0,
    val readCount: Int = -1,
    val offline: Boolean = false
) {
    val unread get() = readCount >= 0
}

internal data class LocatedFloor(val page: Int, val thread: Thread, val postId: String)

internal const val REPLIES_PER_PAGE = 19
private const val MAX_REMOTE_PAGES = 8

internal fun Thread.realReplies(): List<Reply> =
    replies.orEmpty().filter { it.id > 0L && it.id != 9999999L && (it.resto == null || it.resto == 0L || it.resto == id) }

/**
 * A floor ID is global, never an offset. Require an exact ID match for bookmarks and references.
 * Unread jumps use the successor on the same or next page, even if the previous reply was deleted.
 */
internal suspend fun findFloorPage(
    target: FloorDestination,
    knownPages: Int?,
    fetch: suspend (Int) -> Thread?
): LocatedFloor? {
    val visited = mutableMapOf<Int, Thread>()
    suspend fun page(n: Int): Thread? {
        if (n < 1) return null
        visited[n]?.let { return it }
        if (visited.size >= MAX_REMOTE_PAGES) return null
        val data = fetch(n)?.takeIf { it.idStr == target.threadId } ?: return null
        visited[n] = data
        return data
    }
    fun hit(n: Int, data: Thread, id: Long) = LocatedFloor(n, data, id.toString())
    if (!target.unread && target.postId.toString() == target.threadId) {
        return page(1)?.let { hit(1, it, it.id) }
    }
    if (target.unread && target.postId <= 0L) {
        val n = target.readCount / REPLIES_PER_PAGE + 1
        val data = page(n) ?: return null
        val reply = data.realReplies().getOrNull(target.readCount % REPLIES_PER_PAGE) ?: return null
        return hit(n, data, reply.id)
    }
    if (target.postId <= 0L || target.postId == 9999999L) return null
    var low = 1
    var high = knownPages?.takeIf { it > 0 } ?: 0
    var n = target.page.takeIf { it > 0 } ?: if (high > 0) 1 + (high - 1) / 2 else 1
    var upper: LocatedFloor? = null
    var lowerId = 0L
    var upperId = Long.MAX_VALUE
    fun nextUnvisited(): Int? {
        if (low > high) return null
        val start = low + (high - low) / 2
        for (distance in 0..visited.size) {
            val left = start - distance
            if (left >= low && left !in visited) return left
            val right = start + distance
            if (distance > 0 && right <= high && right !in visited) return right
        }
        return null
    }
    while (true) {
        val data = page(n) ?: return null
        if (high == 0) high = ((data.replyCount ?: 0) - 1) / REPLIES_PER_PAGE + 1
        val rows = data.realReplies()
        if (rows.isEmpty()) {
            // A stale page hint can land on a page that has since become empty.
            // It gives no ID range, so probe another page in the current search interval.
            n = nextUnvisited() ?: return null
            continue
        }
        val exact = rows.indexOfFirst { it.id == target.postId }
        if (rows.zipWithNext().any { (a, b) -> a.id >= b.id } ||
            rows.first().id <= lowerId || rows.last().id >= upperId
        ) return null
        if (!target.unread && exact >= 0) return hit(n, data, target.postId)
        if (target.unread && exact >= 0) {
            rows.getOrNull(exact + 1)?.let { return hit(n, data, it.id) }
            val next = page(n + 1) ?: return null
            val successor = next.realReplies().firstOrNull()?.takeIf { it.id > target.postId } ?: return null
            return hit(n + 1, next, successor.id)
        }
        when {
            rows.last().id < target.postId -> {
                low = n + 1
                lowerId = rows.last().id
            }
            rows.first().id > target.postId -> {
                high = minOf(high, n - 1)
                upperId = rows.first().id
                if (target.unread) upper = hit(n, data, upperId)
            }
            else -> return if (target.unread) hit(n, data, rows.first { it.id > target.postId }.id) else null
        }
        if (low > high) return upper
        n = nextUnvisited() ?: return null
    }
}

/** Independent read path so a cancelled lookup cannot mark a subscription read or move progress. */
@Singleton
class FloorLocator @Inject constructor(
    private val cache: CacheDao,
    private val fetcher: ThreadPayloadFetcher
) {
    internal suspend fun cached(threadId: String, page: Int): Thread? = withContext(Dispatchers.IO) {
        val raw = cache.getCache("thread_$threadId", page)?.jsonResponse ?: return@withContext null
        suspendRunCatching { fetcher.parseThreadBody(raw) }.getOrNull()?.takeIf { it.idStr == threadId }
    }

    internal suspend fun locate(target: FloorDestination, knownPages: Int? = null): LocatedFloor? =
        withContext(Dispatchers.IO) {
            val tid = target.threadId
            val post = target.postId.toString()
            if (!target.unread) {
                suspend fun local(n: Int): LocatedFloor? {
                    val data = cached(tid, n) ?: return null
                    if (post == tid && n == 1 || data.realReplies().any { it.id == target.postId }) {
                        return LocatedFloor(n, data, post)
                    }
                    return null
                }
                val hint = if (post == tid) 1 else target.page
                if (hint > 0) local(hint)?.let { return@withContext it }
                if (post != tid) {
                    for (n in cache.candidateFloorPages("thread_$tid", post)) {
                        currentCoroutineContext().ensureActive()
                        if (n != hint) local(n)?.let { return@withContext it }
                    }
                }
                if (target.offline) return@withContext null
            }
            var requests = 0
            findFloorPage(target, knownPages) { n ->
                if (target.offline) cached(tid, n) else {
                    if (requests++ > 0) delay(250)
                    fetcher.fetchThread(tid, n)
                }
            }
        }
}
