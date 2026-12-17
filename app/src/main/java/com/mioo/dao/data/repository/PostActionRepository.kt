package com.mioo.dao.data.repository

import android.content.Context
import com.mioo.dao.data.api.XdApiService
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.local.PostActionHistoryDao
import com.mioo.dao.data.local.PostActionHistoryEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages post-action history (new threads and replies) and resolves pending thread IDs.
 */
@Singleton
class PostActionRepository @Inject constructor(
    private val postActionHistoryDao: PostActionHistoryDao,
    private val historyDao: HistoryDao,
    private val cacheDao: CacheDao,
    private val apiService: XdApiService,
    private val forumNameResolver: ForumNameResolver,
    private val threadFetcher: ThreadPayloadFetcher,
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val actionResolveMutex = Mutex()

    internal suspend fun recordSuccessfulAction(record: PostActionHistoryEntity, image: File?) = withContext(NonCancellable) {
        // The server has already accepted the post. Local bookkeeping must never
        // turn that success into a send error (and invite a duplicate submission).
        try {
            val parent = record.threadId?.let { historyDao.getHistoryById(it) }
            val cachedParent = if (parent == null && record.type == HistoryType.REPLY.name) record.threadId?.let { id ->
                cacheDao.getLatestPage("thread_$id")?.jsonResponse?.let { runCatching { threadFetcher.parseThreadBody(it) }.getOrNull() }
            } else null
            val fid = record.forumId ?: parent?.fid ?: cachedParent?.fidStr
            val savedImage = image?.let { source -> runCatching {
                actionHistoryImageFile(context, record.id, source.extension).also { source.copyTo(it, overwrite = true) }.absolutePath
            }.getOrNull() }
            val saved = record.copy(forumId = fid,
                forumName = record.forumName.takeIf { it.isNotBlank() }
                    ?: parent?.forumName?.takeIf { it.isNotBlank() } ?: forumNameResolver.lookup(fid),
                threadTitle = parent?.title ?: cachedParent?.title,
                threadSummary = parent?.content ?: cachedParent?.content.orEmpty(), imagePath = savedImage)
            postActionHistoryDao.upsert(saved)
            if (saved.type == HistoryType.NEW_THREAD.name && saved.threadId == null) {
                scope.launch { resolvePostAction(saved.id) }
            }
        } catch (e: Exception) {
            android.util.Log.e("ActionHistory", "Unable to store successful post", e)
        }
    }

    fun observePostActions(type: HistoryType, query: String): Flow<List<PostActionHistoryEntity>> =
        postActionHistoryDao.observe(type.name, query)

    suspend fun deletePostAction(id: String) {
        val record = postActionHistoryDao.get(id)
        postActionHistoryDao.delete(id)
        deleteActionHistoryImage(context, record?.imagePath)
    }

    suspend fun clearPostActions(type: HistoryType) {
        if (type == HistoryType.BROWSE) return
        val records = postActionHistoryDao.observe(type.name).first()
        postActionHistoryDao.clear(type.name)
        records.forEach { deleteActionHistoryImage(context, it.imagePath) }
    }

    suspend fun resolvePostAction(id: String): String? = actionResolveMutex.withLock {
        var record = postActionHistoryDao.get(id) ?: return@withLock null
        record.threadId?.let { return@withLock it }
        if (record.type != HistoryType.NEW_THREAD.name) return@withLock null
        val fid = record.forumId ?: return@withLock null
        repeat(3) { attempt ->
            if (attempt > 0) delay(1200L * attempt)
            record = postActionHistoryDao.get(id) ?: return@withLock null
            val candidates = try { apiService.showf(fid, 1) } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            val matched = matchCreatedThread(record, candidates)
            if (matched != null) {
                postActionHistoryDao.resolve(id, matched.idStr, matched.userHash, matched.imageUrl)
                return@withLock matched.idStr
            }
        }
        null
    }

    suspend fun resolvePendingPostActions() {
        postActionHistoryDao.pendingThreads().forEach { resolvePostAction(it.id) }
    }
}
