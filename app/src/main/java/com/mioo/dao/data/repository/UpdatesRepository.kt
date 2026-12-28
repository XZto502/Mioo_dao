package com.mioo.dao.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionWatchDao
import com.mioo.dao.data.local.ThreadUpdateDao
import com.mioo.dao.data.local.ThreadUpdateEntity
import com.mioo.dao.data.model.Thread
import com.mioo.dao.notification.SubscriptionPollPolicy
import com.mioo.dao.notification.SubscriptionWidgetProvider
import com.mioo.dao.notification.SubscriptionNotifier
import com.mioo.dao.utils.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.CloudFeedThreadEntity
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.model.effectiveTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ThreadUpdate(
    val threadId: String,
    val title: String,
    val sources: List<String>,
    val knownCount: Int,
    val readCount: Int,
    val lastReadPostId: Long,
    val lastReadPage: Int,
    val hasPoUpdate: Boolean,
    val updatedAt: Long,
    val preview: String?
)

@Singleton
class UpdatesRepository @Inject constructor(
    private val updateDao: ThreadUpdateDao,
    private val historyDao: HistoryDao,
    private val cloudFeedDao: CloudFeedDao,
    private val subscriptionWatchDao: SubscriptionWatchDao,
    private val settingsDataStore: SettingsDataStore,
    private val threadFetcher: ThreadPayloadFetcher,
    private val database: AppDatabase,
    private val notifier: SubscriptionNotifier,
    @ApplicationContext private val context: Context
) {
    private val refreshMutex = Mutex()

    private data class Member(val row: ThreadUpdateEntity, val sources: List<String>)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val members: Flow<List<Member>> = settingsDataStore.feedFoldersFlow.flatMapLatest { folders ->
        val names = folders.associate { it.uuid to it.name }
        val memberships = if (names.isEmpty()) flowOf(emptyList()) else cloudFeedDao.observeIndex(names.keys.toList())
        combine(historyDao.getAllBookmarks(), memberships, subscriptionWatchDao.observeAll(), updateDao.observeAll()) {
            bookmarks, cloud, watches, rows ->
            val localById = bookmarks.associateBy { it.id }
            val cloudById = cloud.groupBy { it.threadId }
            val watchById = watches.associateBy { it.threadId }
            val rowById = rows.associateBy { it.threadId }
            (localById.keys + cloudById.keys).map { id ->
                val local = localById[id]
                val copies = cloudById[id].orEmpty()
                val sources = buildList {
                    if (local != null) add("本地收藏")
                    copies.forEach { entry -> names[entry.feedUuid]?.let { add("云端：$it") } }
                }.distinct()
                Member(mergeMember(id, rowById[id], local, copies, watchById[id]), sources)
            }
        }
    }.flowOn(Dispatchers.Default)

    val updates: Flow<List<ThreadUpdate>> = members.map { list ->
        list.mapNotNull { (row, sources) ->
            if (row.knownCount <= row.readCount) return@mapNotNull null
            ThreadUpdate(row.threadId, row.title, sources, row.knownCount, row.readCount,
                row.lastReadPostId, row.lastReadPage, row.latestPoIndex > row.readCount, row.updatedAt, row.preview)
        }.sortedWith(compareByDescending<ThreadUpdate> { it.updatedAt }.thenBy { it.threadId })
    }

    /** Called inside a transaction. Always merge newer read state before publishing a network result. */
    private suspend fun current(id: String): ThreadUpdateEntity? {
        val bookmark = historyDao.bookmarkById(id)
        val copies = cloudFeedDao.copiesOfThread(id)
        if (bookmark == null && copies.isEmpty()) return null
        return mergeMember(id, updateDao.get(id), bookmark, copies, subscriptionWatchDao.getById(id))
    }

    suspend fun markRead(items: List<ThreadUpdate>) {
        if (items.isEmpty()) return
        val cleared = database.withTransaction {
            items.distinctBy { it.threadId }.mapNotNull { item ->
                val row = current(item.threadId) ?: return@mapNotNull null
                val through = ThreadUpdatePolicy.cappedRead(item.knownCount, row.readCount, row.knownCount)
                if (through <= row.readCount) return@mapNotNull null
                // A count-only action has no verified floor ID. Never reuse a previous floor as its cursor.
                saveRead(row.copy(readCount = through, lastReadPostId = 0, lastReadPage = 1))
                item.threadId.takeIf { through == row.knownCount }
            }
        }
        cleared.forEach { notifier.cancelThreadNotification(it) }
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    private suspend fun saveRead(row: ThreadUpdateEntity) {
        updateDao.upsert(row)
        historyDao.markBookmarkRead(row.threadId, row.readCount)
        subscriptionWatchDao.markRead(row.threadId, row.readCount, row.lastReadPostId, System.currentTimeMillis())
    }

    suspend fun recordVisible(
        threadId: String, postId: Long, page: Int, readCount: Int, knownCount: Int, firstReadingPage: Int
    ) {
        val finished = database.withTransaction {
            val row = current(threadId) ?: return@withTransaction null
            if (!ThreadUpdatePolicy.reachesUnreadPage(row.readCount, firstReadingPage)) return@withTransaction null
            val known = maxOf(row.knownCount, knownCount)
            val through = ThreadUpdatePolicy.cappedRead(readCount, row.readCount, known)
            if (through <= row.readCount || postId <= row.lastReadPostId) return@withTransaction null
            saveRead(row.copy(knownCount = known, readCount = through, lastReadPostId = postId, lastReadPage = page))
            through == known
        } ?: return
        if (finished) notifier.cancelThreadNotification(threadId)
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    suspend fun observePage(thread: Thread, page: Int) {
        database.withTransaction {
            val row = current(thread.idStr) ?: return@withTransaction
            val observed = row.withObservedPage(thread, page, System.currentTimeMillis())
            if (observed != row || updateDao.get(row.threadId) == null) updateDao.upsert(observed)
        }
    }

    /** Refresh independently of notification settings. Rotate through members, including muted folders. */
    suspend fun refresh(): String = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val now = System.currentTimeMillis()
            if (settingsDataStore.getSubscriptionCooldownState().first > now) return@withLock "请求冷却中，请稍后再试"
            val candidates = members.first().map { it.row }.filter { now - it.checkedAt >= REFRESH_COOLDOWN_MS }
                .sortedBy { it.checkedAt }.take(MAX_REFRESH_THREADS)
            if (candidates.isEmpty()) return@withLock "暂无需要检查的收藏"
            var successful = 0
            var remaining = MAX_EXTRA_PAGES
            var started = false
            suspend fun fetch(id: String, page: Int): Thread {
                if (started) delay(400)
                started = true
                val thread = threadFetcher.fetchThread(id, page)
                check(thread.idStr == id)
                return thread
            }
            for (prior in candidates) {
                val pages = mutableListOf<Pair<Int, Thread>>()
                val id = prior.threadId
                val fetched = suspendRunCatching {
                    val first = fetch(id, 1)
                    pages += 1 to first
                    val count = first.replyCount ?: 0
                    // Only scan unseen normal pages. A partial check resumes at the first unchecked reply.
                    var page = maxOf(2, maxOf(prior.readCount, prior.poCheckedCount) / REPLIES_PER_PAGE + 1)
                    val lastPage = SubscriptionPollPolicy.calculateLastPage(count)
                    while (page <= lastPage && remaining > 0) {
                        remaining--
                        pages += page to fetch(id, page)
                        page++
                    }
                }
                database.withTransaction {
                    val latest = current(id) ?: return@withTransaction
                    val merged = pages.fold(latest) { row, (page, payload) -> row.withObservedPage(payload, page, now) }
                    updateDao.upsert(merged.copy(checkedAt = now))
                }
                val error = fetched.exceptionOrNull() as? retrofit2.HttpException
                if (error != null && (error.code() == 429 || error.code() in 500..599)) {
                    val (until, failures) = settingsDataStore.getSubscriptionCooldownState()
                    val next = failures + 1
                    val retryAt = System.currentTimeMillis() + SubscriptionPollPolicy.nextCooldownMs(next)
                    settingsDataStore.saveSubscriptionCooldownState(maxOf(until, retryAt), next)
                    return@withLock "接口暂时不可用，已暂停检查（${error.code()}）"
                }
                if (fetched.isSuccess) successful++
            }
            if (successful == candidates.size) "已检查 $successful 个收藏" else "已检查 $successful 个收藏，${candidates.size - successful} 个检查失败"
        }
    }

    companion object {
        private const val REFRESH_COOLDOWN_MS = 60_000L
        private const val MAX_REFRESH_THREADS = 6
        private const val MAX_EXTRA_PAGES = 3
    }
}

internal fun mergeMember(
    id: String, row: ThreadUpdateEntity?, local: BookmarkEntity?, cloud: List<CloudFeedThreadEntity>,
    watch: SubscriptionWatchEntity?
): ThreadUpdateEntity {
    val known = maxOf(row?.knownCount ?: 0, local?.lastKnownReplyCount ?: 0,
        watch?.lastKnownReplyCount ?: 0, cloud.maxOfOrNull { it.replyCount } ?: 0)
    val baseline = if (row == null && local == null && (watch?.lastCheckedAt ?: 0L) == 0L) known else 0
    val read = maxOf(baseline, row?.readCount ?: 0, local?.lastReadReplyCount ?: 0, watch?.lastReadReplyCount ?: 0)
    val title = local?.title.effectiveTitle() ?: cloud.firstNotNullOfOrNull { it.title.effectiveTitle() }
        ?: watch?.title.effectiveTitle() ?: row?.title ?: "No.$id"
    val previous = row ?: ThreadUpdateEntity(id, title, updatedAt = local?.timestamp ?: cloud.maxOfOrNull { it.savedAt } ?: 0)
    return previous.copy(title = title, knownCount = maxOf(known, read), readCount = read,
        lastReadPostId = if (read > previous.readCount) 0 else previous.lastReadPostId,
        updatedAt = maxOf(previous.updatedAt, watch?.lastActivityAt ?: 0L))
}

internal fun ThreadUpdateEntity.withObservedPage(thread: Thread, page: Int, now: Long): ThreadUpdateEntity {
    if (thread.idStr != threadId || page < 1) return this
    val replies = thread.realReplies()
    val start = (page - 1) * REPLIES_PER_PAGE
    val end = start + replies.size
    val count = maxOf(knownCount, thread.replyCount ?: 0, if (replies.isEmpty()) 0 else end)
    val latestPo = replies.indexOfLast { ThreadUpdatePolicy.isVerifiedPoReply(it.userHash, thread.userHash, it.id, lastReadPostId) }
    val poIndex = if (latestPo < 0) 0 else start + latestPo + 1
    val newPo = poIndex > maxOf(latestPoIndex, readCount)
    val snippet = when {
        newPo -> replies[latestPo]
        end >= count && end > readCount -> replies.lastOrNull()
        else -> null
    }
    val checked = maxOf(poCheckedCount, readCount)
    return copy(
        title = thread.title.effectiveTitle() ?: title,
        knownCount = count,
        latestPoIndex = maxOf(latestPoIndex, poIndex),
        updatedAt = if (count > knownCount || newPo) now else updatedAt,
        preview = snippet?.content?.let { SubscriptionPollPolicy.extractPlainPreview(it) } ?: preview,
        poCheckedCount = if (start <= checked) maxOf(checked, end) else checked
    )
}

internal object ThreadUpdatePolicy {
    fun reachesUnreadPage(readCount: Int, firstReadingPage: Int): Boolean =
        firstReadingPage <= readCount.coerceAtLeast(0) / REPLIES_PER_PAGE + 1

    fun cappedRead(requested: Int, current: Int, knownUpperBound: Int): Int =
        maxOf(current.coerceAtLeast(0), minOf(requested.coerceAtLeast(0), knownUpperBound.coerceAtLeast(0)))

    fun isVerifiedPoReply(replyUserHash: String, openingUserHash: String, replyId: Long, readPostId: Long): Boolean =
        openingUserHash.isNotBlank() && replyUserHash == openingUserHash && replyId > readPostId

    fun isNewPoReply(replyIndex: Int, baselineCount: Int, replyUserHash: String, openingUserHash: String, replyId: Long, readPostId: Long): Boolean =
        replyIndex > baselineCount && isVerifiedPoReply(replyUserHash, openingUserHash, replyId, readPostId)
}
