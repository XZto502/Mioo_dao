package com.mioo.dao.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mioo.dao.data.api.XdApiService
import com.mioo.dao.data.api.CookieInterceptor

import com.mioo.dao.data.api.extractQuotedJsonString
import com.mioo.dao.data.model.GithubRelease
import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CacheEntity
import com.mioo.dao.data.local.CachePostPreview
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.CloudFeedThreadEntity
import androidx.room.withTransaction
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.HistoryEntity
import com.mioo.dao.data.local.BrowseHistoryRecord
import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.local.PostActionHistoryDao
import com.mioo.dao.data.local.PostActionHistoryEntity
import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchDao
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.data.local.ThreadProgressEntity
import com.mioo.dao.data.model.LocalSearchHit
import com.mioo.dao.data.model.LocalSearchResult
import com.mioo.dao.data.model.LocalSearchSource
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.model.effectiveTitle
import com.squareup.moshi.Types
import com.mioo.dao.utils.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** One bookmarked/subscribed thread that has unread new replies after a poll. */
data class BookmarkNewReply(
    val threadId: String,
    val title: String?,
    val newReplyDelta: Int,
    val totalReplies: Int,
    val previewText: String? = null,
    val isPoUpdate: Boolean = false,
    val isRevivedDormant: Boolean = false
)

data class SubscriptionPollResult(
    val updates: List<BookmarkNewReply>,
    val checkedCount: Int,
    val skippedReason: String? = null
)

interface ThreadRepository {
    suspend fun shareForumName(fid: String?): String
    fun getThreads(fid: String, page: Int): Flow<XdResponse<List<Thread>>>
    fun getTimeline(id: String, page: Int): Flow<XdResponse<List<Thread>>>
    fun getThreadDetail(tid: String, page: Int, preferOffline: Boolean = false): Flow<XdResponse<Thread>>
    fun getPoDetail(tid: String, page: Int): Flow<XdResponse<Thread>>
    fun getRefPost(id: String): Flow<XdResponse<Reply>>
    fun getCachedRefPost(id: String): Reply? = null

    fun doPostThread(
        fid: String,
        title: String?,
        name: String?,
        email: String?,
        content: String,
        imageFile: File?,
        cookie: String? = null,
        forumName: String? = null,
        recordHistory: Boolean = true
    ): Flow<XdResponse<String>>

    fun doReplyThread(
        parent: String,
        title: String?,
        name: String?,
        email: String?,
        content: String,
        imageFile: File?,
        cookie: String? = null
    ): Flow<XdResponse<String>>

    // Local DB operations
    fun getHistory(): Flow<List<HistoryEntity>>
    fun observeBrowsingHistory(query: String): Flow<List<BrowseHistoryRecord>>
    fun observePostActions(type: HistoryType, query: String): Flow<List<PostActionHistoryEntity>>
    suspend fun deleteBrowsingHistory(id: String)
    suspend fun deletePostAction(id: String)
    suspend fun clearPostActions(type: HistoryType)
    suspend fun resolvePostAction(id: String): String?
    suspend fun resolvePendingPostActions()
    suspend fun saveToHistory(thread: Thread)
    suspend fun clearHistory()
    fun getBookmarks(): Flow<List<BookmarkEntity>>
    fun isBookmarked(id: String): Flow<Boolean>
    suspend fun addBookmark(thread: Thread)
    suspend fun removeBookmark(id: String)
    suspend fun insertBookmarks(threads: List<Thread>)
    suspend fun markBookmarkRead(threadId: String, replyCount: Int)
    suspend fun refreshBookmarkReplyCounts(limit: Int = 20)

    /**
     * Poll X-island subscription sources for new replies (background notification).
     * Uses cold/hot tiering, per-run request budget, and exponential cooldown.
     */
    suspend fun pollSubscriptionUpdatesForNotification(force: Boolean = false): SubscriptionPollResult

    fun observeThreadNotifyMode(threadId: String): Flow<Int>
    fun observeManualNotifyOverrides(): Flow<Map<String, Int>>
    suspend fun setThreadNotifyMode(
        threadId: String,
        mode: Int,
        title: String? = null,
        poUserHash: String = "",
        replyCount: Int = 0
    )
    suspend fun markSubscriptionNotifiedRead(threadId: String)
    suspend fun clampWatchNextCheckAt(intervalMinutes: Int)

    // Reading progress
    suspend fun saveThreadProgress(threadId: String, page: Int, firstVisibleIndex: Int, scrollOffset: Int = 0, anchorPostId: String? = null)
    suspend fun getThreadProgress(threadId: String): ThreadProgressEntity?
    suspend fun clearThreadProgress(threadId: String)

    /** Local-only search (no server search API). */
    suspend fun searchLocal(query: String): LocalSearchResult

    // Remote Feed operations
    fun getFeed(uuid: String, page: Int): Flow<XdResponse<List<Thread>>>
    fun addFeed(uuid: String, thread: Thread): Flow<XdResponse<String>>
    val cloudFeedChanges: Flow<CloudFeedChange>
    fun observeCloudFeedIndex(uuids: List<String>): Flow<List<com.mioo.dao.data.local.CloudFeedThreadEntity>>
    fun observeFullyIndexedCloudFolders(): Flow<List<String>>
    suspend fun syncCloudFeedIndex(uuid: String)
    suspend fun clearRemovedCloudFolder(uuid: String)
    fun delFeed(uuid: String, tid: String): Flow<XdResponse<String>>

    /** Cloud-feed membership cache: is this thread in any known 云端收藏夹? */
    fun isInCloudFeed(tid: String): Flow<Boolean>

    /** 该串已缓存所属的云端收藏夹 uuid 集合（收藏菜单按夹显示"已收藏进该夹"态）。 */
    fun observeCloudFolderUuids(tid: String): Flow<Set<String>>

    /** Remove [tid] from every cloud feed it is cached under. Emits removed count. */
    fun removeCloudSubscriptions(tid: String, retryFolders: Set<String>? = null): Flow<XdResponse<CloudRemovalResult>>

    /** 该夹内已缓存的回复数（threadId → count，仅含 >0 的已知值）。 */
    suspend fun getCloudFeedReplyCounts(uuid: String): Map<String, Int>

    /** 读取云端收藏夹本地缓存页（冷启动首屏立即展示，不触发网络请求）。 */
    suspend fun getCachedFeedPage(uuid: String, page: Int = 1): List<Thread>

    /** 从本地离线缓存与浏览历史兜底查询缺失的板块 ID（threadId → fid）。 */
    suspend fun resolveThreadForumIds(threadIds: List<String>): Map<String, Long>

    /** 从本地 api_cache 读取已缓存的云端收藏夹页与串详情首楼，用于收藏搜索正文与卡片展示。 */
    fun observeCachedFeedPosts(feedUuids: List<String>): Flow<Map<String, CachePostPreview>>

    /**
     * 补抓一个云端订阅串的回复总数并写入缓存。
     * feed 接口不返回回复数，只能按串抓第 1 页；失败返回 null。
     */

    // 发言草稿箱 (draft box): reply drafts keyed by thread, post drafts keyed by board.
    fun getDrafts(): Flow<List<com.mioo.dao.data.local.DraftEntity>>
    suspend fun getReplyDraftContent(threadId: String): String
    suspend fun getReplyDraft(threadId: String, draftId: Long?): com.mioo.dao.data.local.DraftEntity?
    suspend fun saveReplyDraft(threadId: String, threadTitle: String?, content: String, title: String? = null, name: String? = null, draftId: Long? = null): Long?
    suspend fun savePostDraft(boardId: String, boardName: String, name: String?, title: String?, content: String, draftId: Long = 0): Long
    suspend fun deleteDraft(id: Long)
    /** 删除某板块的全部发串草稿（发送成功后清理，防止草稿箱残留已发内容）。 */
    suspend fun deletePostDrafts(boardId: String)

    // Cache management & preloading
    fun clearCache(): Flow<XdResponse<Unit>>
    fun getCacheSize(): Flow<String>
    fun preloadBookmarks(onProgress: (Int, Int) -> Unit): Flow<XdResponse<Unit>>
    fun smartPreloadThreads(threads: List<Thread>)
    val offlineTransfers: StateFlow<Map<String, OfflineTransfer>>

    fun downloadFullThread(tid: String, conservative: Boolean = false): Flow<XdResponse<OfflineDownloadResult>>
    fun checkLatestRelease(): Flow<XdResponse<GithubRelease>>

    // 已离线串 (offline threads)
    /** 管理页列表：按下载时间倒序，体积含离线图片。 */
    fun getOfflineThreadSummaries(): Flow<List<com.mioo.dao.data.local.OfflineThreadSummary>>

    /** 串详情页三点菜单的「已离线」状态。 */
    fun isThreadDownloaded(threadId: String): Flow<Boolean>

    /** 删除单个离线串及其缓存，保留本地收藏。 */
    suspend fun deleteOfflineThread(threadId: String)

    /** 清空全部离线串及其缓存，保留本地收藏和其他串的普通缓存。 */
    suspend fun clearAllOfflineThreads()

    /**
     * 后台巡检：本地收藏 ⇒ 已离线。
     * 收藏页「已离线」标签直接展示离线串，星标新增的收藏由本巡检逐串补离线下载
     * （限速 2s/串），保证「收藏 = 已离线」同一批串。进程级单例循环。
     */
    fun startBookmarkOfflineSync()
}

@Singleton
class ThreadRepositoryImpl @Inject constructor(
    private val apiService: XdApiService,
    private val updateRepository: UpdateRepository,
    private val historyDao: HistoryDao,
    private val postActionHistoryDao: PostActionHistoryDao,
    private val cacheDao: CacheDao,
    private val progressDao: ProgressDao,
    private val cloudFeedDao: com.mioo.dao.data.local.CloudFeedDao,
    private val database: AppDatabase,
    private val draftStorage: DraftStorage,
    private val offlineThreadDao: com.mioo.dao.data.local.OfflineThreadDao,
    private val subscriptionWatchDao: SubscriptionWatchDao,
    private val subscriptionNotifier: com.mioo.dao.notification.SubscriptionNotifier,
    private val forumRepository: ForumRepository,
    private val settingsDataStore: SettingsDataStore,
    @ApplicationContext private val context: Context,
    private val moshi: com.squareup.moshi.Moshi
) : ThreadRepository {

    companion object {
        private val HTML_OR_NEWLINE = Regex("<.*?>|\\n")
        private val BR_TAG_REGEX = Regex("(?i)<br\\s*/?>")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
    }

    /** X-island business error (auth / deleted / rate limit) — not a transport failure. */
    private class ApiBusinessException(message: String) : Exception(message)

    private fun resolveWatchDisplayTitle(
        rawTitle: String?,
        openingContent: String?,
        existingTitle: String? = null,
        threadId: String? = null
    ): String? {
        rawTitle.effectiveTitle()?.let { return it }
        com.mioo.dao.notification.SubscriptionPollPolicy.extractPlainPreview(openingContent, maxChars = 48)?.let { return it }
        return existingTitle?.trim()?.takeUnless { candidate ->
            candidate.isBlank() ||
                candidate == "无标题" ||
                candidate == "无标题串" ||
                (threadId != null && (candidate == "No.$threadId" || candidate == "No. $threadId"))
        }
    }

    private fun File.asImagePart(): MultipartBody.Part {
        val mime = when (extension.lowercase()) {
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        return MultipartBody.Part.createFormData(
            "image",
            name,
            asRequestBody(mime.toMediaTypeOrNull())
        )
    }

    private val threadListType = Types.newParameterizedType(List::class.java, Thread::class.java)
    private val threadListAdapter = moshi.adapter<List<Thread>>(threadListType)
    private val threadAdapter = moshi.adapter(Thread::class.java)
    private val cacheSearchAdapter = moshi.adapter(CachedThreadSearchPreview::class.java)
    private val cacheSearchListAdapter = moshi.adapter<List<CachedThreadSearchPreview>>(
        Types.newParameterizedType(List::class.java, CachedThreadSearchPreview::class.java)
    )
    private val replyAdapter = moshi.adapter(Reply::class.java)
    private val stringListAdapter =
        moshi.adapter<List<String>>(Types.newParameterizedType(List::class.java, String::class.java))
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val postIndexBackfillLock = Mutex()
    private val refPostCache = RefPostMemoryCache<Reply>(scope = preloadScope, flowContext = Dispatchers.IO)
    init {
        preloadScope.launch {
            try {
                // Defer periodic expiry/trim past cold-start first paint & initial scroll.
                delay(20_000L)
                startPostIndexBackfill()
                while (true) {
                    cacheDao.deleteExpiredNonOfflineCache(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000)
                    cacheDao.trimNonOfflineBytes(200L * 1024 * 1024)
                    delay(30L * 60 * 1000)
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { android.util.Log.w("ThreadRepository", "Cache expiry cleanup failed", e) }
        }
    }

    private fun extractThreadErrorEnvelope(trimmed: String): String? {
        return try {
            val o = org.json.JSONObject(trimmed)
            val hasId = o.has("id")
            val successFalse = o.has("success") && !o.optBoolean("success", true)
            val errorOnly = o.has("error") && !hasId
            if (successFalse || errorOnly) {
                val msg = sequenceOf("error", "msg", "message")
                    .map { o.optString(it) }
                    .firstOrNull { it.isNotBlank() }
                msg ?: "访问被拒绝，请先在设置中添加饼干"
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parse raw `thread`/`po` body. Rejects `{success:false,error:...}` without parsing
     * large thread payloads twice via DOM JSONObject + Moshi.
     */
    private fun parseThreadBody(raw: String): Thread {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw ApiBusinessException("空响应")
        extractQuotedJsonString(trimmed)?.let { msg ->
            throw ApiBusinessException(msg.ifBlank { "该串不存在或已被删除" })
        }
        if (trimmed.startsWith("{") && trimmed.length <= 1024 &&
            (trimmed.contains("\"success\":false") || trimmed.contains("\"success\": false"))
        ) {
            extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
        }
        val parsed = try {
            threadAdapter.fromJson(trimmed)
        } catch (e: com.squareup.moshi.JsonDataException) {
            if (trimmed.startsWith("{")) {
                extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
            }
            throw e
        } catch (e: java.io.IOException) {
            if (trimmed.startsWith("{")) {
                extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
            }
            throw e
        }
        return parsed ?: throw ApiBusinessException("解析串失败")
    }

    private fun mapThreadException(e: Exception): String = when (e) {
        is ApiBusinessException -> e.message ?: "请求失败"
        is com.squareup.moshi.JsonDataException -> when {
            e.message?.contains("Expected BEGIN_") == true -> "该串不存在或已被删除"
            e.message?.contains("id", ignoreCase = true) == true ->
                "需要登录饼干后才能查看串详情"
            else -> e.localizedMessage ?: "解析失败"
        }
        else -> e.localizedMessage ?: "Network error"
    }

    private suspend fun fetchThreadWithRaw(tid: String, page: Int): FetchedThread {
        val raw = apiService.thread(tid, page).string()
        return FetchedThread(parseThreadBody(raw), raw)
    }

    private suspend fun fetchThread(tid: String, page: Int): Thread =
        fetchThreadWithRaw(tid, page).thread

    private suspend fun fetchPoWithRaw(tid: String, page: Int): FetchedThread {
        val raw = apiService.po(tid, page).string()
        return FetchedThread(parseThreadBody(raw), raw)
    }

    private suspend fun fetchPo(tid: String, page: Int): Thread =
        fetchPoWithRaw(tid, page).thread

    private suspend fun hasUserCookie(): Boolean {
        val list = suspendRunCatching { settingsDataStore.cookiesListFlow.first() }.getOrNull()
        if (list != null && list.any { it.isNotBlank() }) return true
        val hash = suspendRunCatching { settingsDataStore.userHashFlow.first() }.getOrNull()
        return !hash.isNullOrBlank()
    }

    override fun getThreads(fid: String, page: Int): Flow<XdResponse<List<Thread>>> = flow {
        val cacheKey = "showf_$fid"
        var emittedCache = false
        var cachedJson: String? = null
        try {
            val cached = cacheDao.getCache(cacheKey, page)
            if (cached != null) {
                cachedJson = cached.jsonResponse
                val cachedList = runCatching { threadListAdapter.fromJson(cached.jsonResponse) }.getOrNull()
                if (cachedList != null) {
                    emit(XdResponse.Success(cachedList))
                    emittedCache = true
                }
            }
            val response = apiService.showf(fid, page)
            schedulePassiveWatchSync(response)
            val networkJson = threadListAdapter.toJson(response)
            // SWR: skip identical network payload so UI does not rebuild twice
            if (!(emittedCache && cachedJson == networkJson)) {
                cacheDao.insertCache(CacheEntity(cacheKey, page, networkJson))
                emit(XdResponse.Success(response))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                val msg = if (e is com.squareup.moshi.JsonDataException && e.message?.contains("Expected BEGIN_") == true) {
                    "该板块或串不存在"
                } else {
                    e.localizedMessage ?: "Network error"
                }
                emit(XdResponse.Error(message = msg, throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun getTimeline(id: String, page: Int): Flow<XdResponse<List<Thread>>> = flow {
        val cacheKey = "timeline_$id"
        var emittedCache = false
        var cachedJson: String? = null
        try {
            val cached = cacheDao.getCache(cacheKey, page)
            if (cached != null) {
                cachedJson = cached.jsonResponse
                val cachedList = runCatching { threadListAdapter.fromJson(cached.jsonResponse) }.getOrNull()
                if (cachedList != null) {
                    emit(XdResponse.Success(cachedList))
                    emittedCache = true
                }
            }
            val response = apiService.timeline(id, page)
            schedulePassiveWatchSync(response)
            val networkJson = threadListAdapter.toJson(response)
            if (!(emittedCache && cachedJson == networkJson)) {
                cacheDao.insertCache(CacheEntity(cacheKey, page, networkJson))
                emit(XdResponse.Success(response))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                val msg = if (e is com.squareup.moshi.JsonDataException && e.message?.contains("Expected BEGIN_") == true) {
                    "该串不存在或已被删除"
                } else {
                    e.localizedMessage ?: "Network error"
                }
                emit(XdResponse.Error(message = msg, throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun getThreadDetail(tid: String, page: Int, preferOffline: Boolean): Flow<XdResponse<Thread>> = flow {
        val cacheKey = "thread_$tid"
        var emittedCache = false
        var cachedThread: Thread? = null
        try {
            val cached = cacheDao.getCache(cacheKey, page)
            if (cached != null) {
                // Never surface a cached error envelope as a thread
                val decoded = runCatching { parseThreadBody(cached.jsonResponse) }.getOrNull()
                if (decoded != null) {
                    cachedThread = decoded
                    emit(XdResponse.Success(decoded))
                    emittedCache = true
                    if (preferOffline && (tid in offlineTransfers.value || offlineThreadDao.get(tid) != null)) return@flow
                }
            }
            val fetched = fetchThreadWithRaw(tid, page)
            if (!(emittedCache && cachedThread == fetched.thread)) {
                val row = CacheEntity(cacheKey, page, fetched.rawJson)
                if (page == 1) cacheDao.insertIndexedCache(row, listOf(fetched.thread))
                else cacheDao.insertCache(row)
                emit(XdResponse.Success(fetched.thread))
            }
            // Content must reach the collector before history lookup or persistence.
            if (page <= 1) {
                preloadScope.launch {
                    try {
                        saveToHistory(fetched.thread)
                        cloudFeedDao.updateThreadMetadata(tid, fetched.thread.title.effectiveTitle(), fetched.thread.replyCount ?: 0)
                        schedulePassiveWatchSync(listOf(fetched.thread))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("ThreadRepository", "Failed to save browsing history", e)
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                emit(XdResponse.Error(message = mapThreadException(e), throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun getPoDetail(tid: String, page: Int): Flow<XdResponse<Thread>> = flow {
        val cacheKey = "po_$tid"
        var emittedCache = false
        var cachedThread: Thread? = null
        try {
            val cached = cacheDao.getCache(cacheKey, page)
            if (cached != null) {
                val decoded = runCatching { parseThreadBody(cached.jsonResponse) }.getOrNull()
                if (decoded != null) {
                    cachedThread = decoded
                    emit(XdResponse.Success(decoded))
                    emittedCache = true
                }
            }
            val fetched = fetchPoWithRaw(tid, page)
            if (!(emittedCache && cachedThread == fetched.thread)) {
                cacheDao.insertCache(CacheEntity(cacheKey, page, fetched.rawJson))
                emit(XdResponse.Success(fetched.thread))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                emit(XdResponse.Error(message = mapThreadException(e), throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun getRefPost(id: String): Flow<XdResponse<Reply>> =
        refPostCache.getOrFetch(id) { fetchRefPostNetwork(it) }

    override fun getCachedRefPost(id: String): Reply? = refPostCache.peek(id)

    private suspend fun fetchRefPostNetwork(id: String): XdResponse<Reply> {
        return try {
            val responseString = apiService.ref(id).string()
            extractQuotedJsonString(responseString)?.let { msg ->
                return XdResponse.Error(message = msg.ifBlank { "该引用不存在或已被删除" })
            }
            try {
                val reply = replyAdapter.fromJson(responseString)
                if (reply != null) {
                    XdResponse.Success(reply)
                } else {
                    XdResponse.Error(message = "引用的串解析失败")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Not a valid JSON reply, likely an HTML error string from the server
                val cleanError = responseString
                    .replace(HTML_OR_NEWLINE, "")
                    .replace("\"", "")
                    .trim()
                val errorMsg = cleanError.ifEmpty { "该引用不存在或已被删除" }
                XdResponse.Error(message = errorMsg)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            XdResponse.Error(message = e.localizedMessage ?: "Network error", throwable = e)
        }
    }

    override fun doPostThread(
        fid: String,
        title: String?,
        name: String?,
        email: String?,
        content: String,
        imageFile: File?,
        cookie: String?,
        forumName: String?,
        recordHistory: Boolean
    ): Flow<XdResponse<String>> = flow {
        try {
            val usedCookie = selectedWritingCookie(cookie)
            val previousMaxId = if (recordHistory) suspendRunCatching { apiService.showf(fid, 1).maxOfOrNull { it.id } ?: 0L }.getOrNull() else null
            val fidBody = fid.toRequestBody("text/plain".toMediaTypeOrNull())
            val titleBody = title?.toRequestBody("text/plain".toMediaTypeOrNull())
            val nameBody = name?.toRequestBody("text/plain".toMediaTypeOrNull())
            val emailBody = email?.toRequestBody("text/plain".toMediaTypeOrNull())
            val contentBody = content.toRequestBody("text/plain".toMediaTypeOrNull())

            val imagePart = imageFile?.asImagePart()

            val response = apiService.doPostThread(CookieInterceptor.extractHash(usedCookie), fidBody, titleBody, nameBody, emailBody, contentBody, imagePart)
            val raw = response.string()
            val result = interpretForumWriteResponse(raw)
            if (result is XdResponse.Success && result.data != "已提交") {
                if (recordHistory) recordSuccessfulAction(PostActionHistoryEntity(
                    type = HistoryType.NEW_THREAD.name, threadId = createdThreadId(raw), forumId = fid, forumName = forumName.orEmpty(),
                    cookieHash = historyCookieIdentity(usedCookie), title = title, authorName = name,
                    content = content, minimumThreadId = previousMaxId
                ), imageFile)
                imageFile?.delete()
            }
            emit(result)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(XdResponse.Error(message = forumWriteNetworkError(e), throwable = e))
        }
    }.flowOn(Dispatchers.IO)

    override fun doReplyThread(
        parent: String,
        title: String?,
        name: String?,
        email: String?,
        content: String,
        imageFile: File?,
        cookie: String?
    ): Flow<XdResponse<String>> = flow {
        try {
            val usedCookie = selectedWritingCookie(cookie)
            val response = if (imageFile != null) {
                // Use Multipart when there's an image
                val titleBody = title?.toRequestBody("text/plain".toMediaTypeOrNull())
                val nameBody = name?.toRequestBody("text/plain".toMediaTypeOrNull())
                val emailBody = email?.toRequestBody("text/plain".toMediaTypeOrNull())
                val contentBody = content.toRequestBody("text/plain".toMediaTypeOrNull())
                val parentBody = parent.toRequestBody("text/plain".toMediaTypeOrNull())
                val imagePart = imageFile.asImagePart()
                apiService.doReplyThread(CookieInterceptor.extractHash(usedCookie), null, titleBody, nameBody, emailBody, contentBody, parentBody, imagePart)
            } else {
                // Use FormUrlEncoded for text-only replies (more reliable)
                apiService.doReplyThreadText(
                    cookieOverride = CookieInterceptor.extractHash(usedCookie),
                    resto = parent,
                    content = content,
                    name = name,
                    title = title,
                    email = email
                )
            }
            val result = interpretForumWriteResponse(response.string())
            if (result is XdResponse.Success && result.data != "已提交") {
                recordSuccessfulAction(PostActionHistoryEntity(
                    type = HistoryType.REPLY.name, threadId = parent,
                    cookieHash = historyCookieIdentity(usedCookie), title = title, authorName = name, content = content
                ), imageFile)
                imageFile?.delete()
            }
            emit(result)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (com.mioo.dao.BuildConfig.DEBUG) {
                android.util.Log.e("ThreadRepo", "Reply failed", e)
            }
            emit(XdResponse.Error(message = forumWriteNetworkError(e), throwable = e))
        }
    }.flowOn(Dispatchers.IO)

    // --- History & Bookmarks ---

    private val actionResolveMutex = Mutex()

    private suspend fun selectedWritingCookie(override: String?): String? {
        if (!override.isNullOrBlank()) return override
        val cookies = settingsDataStore.cookiesListFlow.first()
        return cookies.getOrNull(settingsDataStore.selectedCookieIndexFlow.first())
            ?: settingsDataStore.userHashFlow.first()?.takeIf { it.isNotBlank() }
    }

    private suspend fun recordSuccessfulAction(record: PostActionHistoryEntity, image: File?) = withContext(NonCancellable) {
        // The server has already accepted the post. Local bookkeeping must never
        // turn that success into a send error (and invite a duplicate submission).
        try {
            val parent = record.threadId?.let { historyDao.getHistoryById(it) }
            val cachedParent = if (parent == null && record.type == HistoryType.REPLY.name) record.threadId?.let { id ->
                cacheDao.getLatestPage("thread_$id")?.jsonResponse?.let { runCatching { parseThreadBody(it) }.getOrNull() }
            } else null
            val fid = record.forumId ?: parent?.fid ?: cachedParent?.fidStr
            val savedImage = image?.let { source -> runCatching {
                actionHistoryImageFile(context, record.id, source.extension).also { source.copyTo(it, overwrite = true) }.absolutePath
            }.getOrNull() }
            val saved = record.copy(forumId = fid,
                forumName = record.forumName.takeIf { it.isNotBlank() }
                    ?: parent?.forumName?.takeIf { it.isNotBlank() } ?: lookupForumName(fid),
                threadTitle = parent?.title ?: cachedParent?.title,
                threadSummary = parent?.content ?: cachedParent?.content.orEmpty(), imagePath = savedImage)
            postActionHistoryDao.upsert(saved)
            if (saved.type == HistoryType.NEW_THREAD.name && saved.threadId == null) {
                preloadScope.launch { resolvePostAction(saved.id) }
            }
        } catch (e: Exception) {
            android.util.Log.e("ActionHistory", "Unable to store successful post", e)
        }
    }

    override fun observeBrowsingHistory(query: String): Flow<List<BrowseHistoryRecord>> = flow {
        historyDao.missingForumIds().forEach { fid -> historyDao.fillForumName(fid, lookupForumName(fid)) }
        backfillMissingHistoryImages()
        emitAll(historyDao.observeBrowsing(query))
    }.flowOn(Dispatchers.IO)

    private suspend fun backfillMissingHistoryImages() {
        val missingIds = historyDao.missingImageHistoryIds(150)
        if (missingIds.isEmpty()) return
        missingIds.chunked(100).forEach { chunk ->
            val keys = chunk.map { "thread_$it" }
            val cachedByKey = cacheDao.getFirstPageCacheByKeys(keys).associateBy { it.cacheKey }
            val updates = LinkedHashMap<String, String>(chunk.size)
            chunk.forEach { id ->
                val row = cachedByKey["thread_$id"]
                updates[id] = if (row != null) extractThreadImageFromCacheJson(row.jsonResponse) else ""
            }
            historyDao.updateHistoryImageUrls(updates)
        }
    }

    override fun observePostActions(type: HistoryType, query: String) = postActionHistoryDao.observe(type.name, query)

    override suspend fun deleteBrowsingHistory(id: String) = historyDao.deleteHistoryById(id)

    override suspend fun deletePostAction(id: String) {
        val record = postActionHistoryDao.get(id)
        postActionHistoryDao.delete(id)
        deleteActionHistoryImage(context, record?.imagePath)
    }

    override suspend fun clearPostActions(type: HistoryType) {
        if (type == HistoryType.BROWSE) return
        val records = postActionHistoryDao.observe(type.name).first()
        postActionHistoryDao.clear(type.name)
        records.forEach { deleteActionHistoryImage(context, it.imagePath) }
    }

    override suspend fun resolvePostAction(id: String): String? = actionResolveMutex.withLock {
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

    override suspend fun resolvePendingPostActions() {
        postActionHistoryDao.pendingThreads().forEach { resolvePostAction(it.id) }
    }

    override fun getHistory(): Flow<List<HistoryEntity>> = historyDao.getAllHistory()

    override suspend fun saveToHistory(thread: Thread) {
        val threadImage = thread.imageUrl.orEmpty()
        val existing = historyDao.getHistoryById(thread.idStr)
        if (existing != null) {
            // Keep the actual visit time even when the thread content is unchanged.
            val contentSame =
                existing.content == thread.content &&
                    existing.title == thread.title &&
                    existing.userid == thread.userHash && existing.forumName.isNotBlank() &&
                    existing.forumName != "板块 ${thread.fidStr}" &&
                    existing.imageUrl == threadImage
            if (contentSame) {
                historyDao.touchHistory(thread.idStr)
                return
            }
        }
        historyDao.insertHistory(
            HistoryEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                forumName = lookupForumName(thread.fidStr),
                imageUrl = threadImage
            )
        )
    }

    override suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    override fun getBookmarks(): Flow<List<BookmarkEntity>> = historyDao.getAllBookmarks()

    override fun isBookmarked(id: String): Flow<Boolean> = historyDao.isBookmarked(id)

    override suspend fun addBookmark(thread: Thread) {
        val count = thread.replyCount ?: 0
        historyDao.insertBookmark(
            BookmarkEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                lastReadReplyCount = count,
                lastKnownReplyCount = count
            )
        )
        upsertWatchOnSubscribe(
            threadId = thread.idStr,
            title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
            poUserHash = thread.userHash,
            replyCount = count,
            source = SubscriptionWatchSource.LOCAL_BOOKMARK
        )
    }

    override suspend fun removeBookmark(id: String) {
        historyDao.deleteBookmarkById(id)
        reconcileWatchForThread(id)
    }

    override suspend fun insertBookmarks(threads: List<Thread>) {
        if (threads.isEmpty()) return
        val entities = threads.map { thread ->
            val count = thread.replyCount ?: 0
            BookmarkEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                lastReadReplyCount = count,
                lastKnownReplyCount = count
            )
        }
        historyDao.insertBookmarks(entities)
        threads.forEach { thread ->
            upsertWatchOnSubscribe(
                threadId = thread.idStr,
                title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
                poUserHash = thread.userHash,
                replyCount = thread.replyCount ?: 0,
                source = SubscriptionWatchSource.LOCAL_BOOKMARK
            )
        }
    }

    override suspend fun markBookmarkRead(threadId: String, replyCount: Int) {
        historyDao.markBookmarkRead(threadId, replyCount)
        subscriptionWatchDao.markRead(
            threadId = threadId,
            replyCount = replyCount,
            latestReplyId = 0L,
            nowMs = System.currentTimeMillis()
        )
        subscriptionNotifier.cancelThreadNotification(threadId)
        com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
    }

    override suspend fun refreshBookmarkReplyCounts(limit: Int) {
        require(limit >= 0)
        val bookmarks = historyDao.getRecentBookmarks(limit)
        for (bookmark in bookmarks) {
            try {
                val thread = fetchThread(bookmark.id, 1)
                val count = thread.replyCount ?: 0
                // Skip Room write when badge count unchanged
                if (count != bookmark.lastKnownReplyCount) {
                    // 定向元数据更新：不覆盖 lastReadReplyCount，也不复活刚删除的收藏
                    historyDao.updateBookmarkMetadata(
                        id = bookmark.id,
                        content = thread.content,
                        title = thread.title,
                        now = thread.now,
                        knownCount = count
                    )
                }
                delay(200)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    @Volatile
    private var watchedThreadIdsCache: Set<String>? = null

    private fun schedulePassiveWatchSync(threads: List<Thread>) {
        if (threads.isEmpty()) return
        preloadScope.launch {
            try {
                val watched = watchedThreadIdsCache ?: subscriptionWatchDao.getAllThreadIds().toHashSet().also {
                    watchedThreadIdsCache = it
                }
                if (watched.isEmpty()) return@launch
                val matched = threads.filter { it.idStr in watched && it.replyCount != null }
                if (matched.isEmpty()) return@launch
                val nowMs = System.currentTimeMillis()
                for (thread in matched) {
                    subscriptionWatchDao.updateObservedCount(
                        threadId = thread.idStr,
                        replyCount = thread.replyCount ?: 0,
                        title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
                        poUserHash = thread.userHash,
                        nowMs = nowMs
                    )
                }
                com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun upsertWatchOnSubscribe(
        threadId: String,
        title: String?,
        poUserHash: String,
        replyCount: Int,
        source: String,
        folderUuid: String? = null
    ) {
        val nowMs = System.currentTimeMillis()
        val existing = subscriptionWatchDao.getById(threadId)
        val mergedSource = when {
            existing == null -> source
            existing.source == source || existing.source == SubscriptionWatchSource.BOTH -> existing.source
            else -> SubscriptionWatchSource.BOTH
        }
        val entity = if (existing == null) {
            SubscriptionWatchEntity(
                threadId = threadId,
                title = title,
                poUserHash = poUserHash,
                source = mergedSource,
                folderUuid = folderUuid,
                notifyMode = SubscriptionNotifyMode.ALL,
                lastReadReplyCount = replyCount,
                lastNotifiedReplyCount = replyCount,
                lastKnownReplyCount = replyCount,
                lastActivityAt = nowMs,
                lastCheckedAt = nowMs,
                nextCheckAt = nowMs + com.mioo.dao.notification.SubscriptionPollPolicy.nextCheckDelayMs(
                    com.mioo.dao.notification.WatchTier.HOT,
                    com.mioo.dao.notification.SubscriptionPollPolicy.DEFAULT_BASE_INTERVAL_MINUTES
                )
            )
        } else {
            existing.copy(
                title = title ?: existing.title,
                poUserHash = poUserHash.ifBlank { existing.poUserHash },
                source = mergedSource,
                folderUuid = existing.folderUuid ?: folderUuid,
                lastReadReplyCount = maxOf(existing.lastReadReplyCount, replyCount),
                lastNotifiedReplyCount = maxOf(existing.lastNotifiedReplyCount, replyCount),
                lastKnownReplyCount = maxOf(existing.lastKnownReplyCount, replyCount),
                lastCheckedAt = existing.lastCheckedAt.takeIf { it > 0L } ?: nowMs
            )
        }
        subscriptionWatchDao.upsert(entity)
        watchedThreadIdsCache = null
        com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
    }

    private suspend fun reconcileWatchForThread(
        threadId: String,
        excludedCloudFolderUuid: String? = null
    ) {
        val existing = subscriptionWatchDao.getById(threadId) ?: return
        val isLocal = historyDao.isBookmarked(threadId).first()
        val configuredUuids = suspendRunCatching { settingsDataStore.feedFoldersFlow.first() }
            .getOrDefault(emptyList())
            .mapTo(HashSet()) { it.uuid }
        val activeCloud = cloudFeedDao.feedUuidsFor(threadId)
            .filterTo(HashSet()) { it in configuredUuids && it != excludedCloudFolderUuid }
        val reconciled = com.mioo.dao.notification.SubscriptionPollPolicy.reconcileWatchMembership(
            watch = existing,
            isLocallyBookmarked = isLocal,
            activeCloudFolderUuids = activeCloud
        )
        if (reconciled == null) {
            subscriptionWatchDao.deleteById(threadId)
            watchedThreadIdsCache = null
            subscriptionNotifier.cancelThreadNotification(threadId)
        } else if (reconciled != existing) {
            subscriptionWatchDao.upsert(reconciled)
            watchedThreadIdsCache = null
        }
        com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
    }

    private suspend fun reconcileAllSubscriptionWatches() {
        val watches = subscriptionWatchDao.getAll()
        if (watches.isEmpty()) return
        val localIds = historyDao.observeBookmarkIds().first().toHashSet()
        val folders = suspendRunCatching { settingsDataStore.feedFoldersFlow.first() }
            .getOrDefault(emptyList())
        val cloudFoldersByThread: Map<String, Set<String>> = if (folders.isEmpty()) {
            emptyMap()
        } else {
            cloudFeedDao.observeIndex(folders.map { it.uuid }).first()
                .groupBy({ it.threadId }, { it.feedUuid })
                .mapValues { it.value.toSet() }
        }
        val toDelete = ArrayList<String>()
        val toUpdate = ArrayList<SubscriptionWatchEntity>()
        for (watch in watches) {
            val reconciled = com.mioo.dao.notification.SubscriptionPollPolicy.reconcileWatchMembership(
                watch = watch,
                isLocallyBookmarked = watch.threadId in localIds,
                activeCloudFolderUuids = cloudFoldersByThread[watch.threadId].orEmpty()
            )
            if (reconciled == null) {
                toDelete.add(watch.threadId)
            } else if (reconciled != watch) {
                toUpdate.add(reconciled)
            }
        }
        if (toDelete.isNotEmpty()) {
            toDelete.chunked(500).forEach { subscriptionWatchDao.deleteByIds(it) }
            toDelete.forEach { subscriptionNotifier.cancelThreadNotification(it) }
        }
        if (toUpdate.isNotEmpty()) {
            subscriptionWatchDao.upsertAll(toUpdate)
        }
        if (toDelete.isNotEmpty() || toUpdate.isNotEmpty()) {
            watchedThreadIdsCache = null
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    override fun observeThreadNotifyMode(threadId: String): Flow<Int> =
        subscriptionWatchDao.observeWatchMode(threadId).map { row ->
            if (row == null || !row.manualOverride) SubscriptionNotifyMode.FOLLOW_FOLDER else row.notifyMode
        }

    override fun observeManualNotifyOverrides(): Flow<Map<String, Int>> =
        subscriptionWatchDao.observeManualOverrides().map { rows ->
            rows.associate { it.threadId to it.notifyMode }
        }

    override suspend fun setThreadNotifyMode(
        threadId: String,
        mode: Int,
        title: String?,
        poUserHash: String,
        replyCount: Int
    ) {
        val existing = subscriptionWatchDao.getById(threadId)
        val isFollowFolder = mode == SubscriptionNotifyMode.FOLLOW_FOLDER
        val storedMode = if (isFollowFolder) SubscriptionNotifyMode.ALL else mode
        val manualOverride = !isFollowFolder
        if (existing == null) {
            if (isFollowFolder) return
            val isLocal = historyDao.isBookmarked(threadId).first()
            val configuredUuids = suspendRunCatching { settingsDataStore.feedFoldersFlow.first() }
                .getOrDefault(emptyList())
                .mapTo(HashSet()) { it.uuid }
            val activeCloud = cloudFeedDao.feedUuidsFor(threadId).filter { it in configuredUuids }
            if (!isLocal && activeCloud.isEmpty()) return
            val source = when {
                isLocal && activeCloud.isNotEmpty() -> SubscriptionWatchSource.BOTH
                activeCloud.isNotEmpty() -> SubscriptionWatchSource.CLOUD_FEED
                else -> SubscriptionWatchSource.LOCAL_BOOKMARK
            }
            val nowMs = System.currentTimeMillis()
            subscriptionWatchDao.upsert(
                SubscriptionWatchEntity(
                    threadId = threadId,
                    title = title,
                    poUserHash = poUserHash,
                    source = source,
                    folderUuid = activeCloud.firstOrNull(),
                    notifyMode = storedMode,
                    manualOverride = true,
                    lastReadReplyCount = replyCount,
                    lastNotifiedReplyCount = replyCount,
                    lastKnownReplyCount = replyCount,
                    lastActivityAt = nowMs
                )
            )
            watchedThreadIdsCache = null
        } else {
            subscriptionWatchDao.updateNotifyMode(threadId, storedMode, manualOverride)
        }
        com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
    }

    override suspend fun markSubscriptionNotifiedRead(threadId: String) {
        val existing = subscriptionWatchDao.getById(threadId) ?: return
        val count = existing.lastKnownReplyCount
        historyDao.markBookmarkRead(threadId, count)
        subscriptionWatchDao.markRead(
            threadId = threadId,
            replyCount = count,
            latestReplyId = existing.lastNotifiedReplyId,
            nowMs = System.currentTimeMillis()
        )
        subscriptionNotifier.cancelThreadNotification(threadId)
        com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
    }

    override suspend fun clampWatchNextCheckAt(intervalMinutes: Int) {
        val clamped = intervalMinutes.coerceIn(
            com.mioo.dao.notification.SubscriptionPollPolicy.MIN_INTERVAL_MINUTES,
            com.mioo.dao.notification.SubscriptionPollPolicy.MAX_INTERVAL_MINUTES
        )
        subscriptionWatchDao.clampNextCheckAt(System.currentTimeMillis() + clamped * 60_000L)
    }

    override suspend fun pollSubscriptionUpdatesForNotification(force: Boolean): SubscriptionPollResult {
        val nowMs = System.currentTimeMillis()
        val baseInterval = settingsDataStore.notificationIntervalMinutesFlow.first()
        if (!force) {
            val quietConfig = settingsDataStore.subscriptionQuietHoursConfigFlow.first()
            val cal = java.util.Calendar.getInstance()
            if (com.mioo.dao.notification.SubscriptionPollPolicy.isInQuietHours(
                    hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
                    minuteOfHour = cal.get(java.util.Calendar.MINUTE),
                    enabled = quietConfig.enabled,
                    startHour = quietConfig.startHour,
                    startMinute = quietConfig.startMinute,
                    endHour = quietConfig.endHour,
                    endMinute = quietConfig.endMinute
                )
            ) {
                settingsDataStore.saveSubscriptionCheckStatus(nowMs, "免打扰时段，已跳过本次检查")
                return SubscriptionPollResult(emptyList(), 0, skippedReason = "免打扰时段")
            }
            val (cooldownUntil, _) = settingsDataStore.getSubscriptionCooldownState()
            if (cooldownUntil > nowMs) {
                settingsDataStore.saveSubscriptionCheckStatus(nowMs, "接口冷却中，稍后再试")
                return SubscriptionPollResult(emptyList(), 0, skippedReason = "接口冷却中")
            }
            val lastCheckAt = settingsDataStore.subscriptionCheckStatusFlow.first().lastCheckAt
            if (com.mioo.dao.notification.SubscriptionPollPolicy.shouldSkipDuplicatePeriodicCheck(
                    lastCheckAt = lastCheckAt,
                    nowMs = nowMs,
                    intervalMinutes = baseInterval
                )
            ) {
                return SubscriptionPollResult(emptyList(), 0, skippedReason = "近期已检查")
            }
        }

        // Seed/merge watches from local bookmarks, legacy snapshot, and cloud-feed index.
        val legacySnapshot = settingsDataStore.getNotifiedReplySnapshot()
        val existingWatches = subscriptionWatchDao.getAll().associateBy { it.threadId }.toMutableMap()
        val toUpsert = ArrayList<SubscriptionWatchEntity>()

        val localBookmarksNotifyEnabled = settingsDataStore.localBookmarksNotifyEnabledFlow.first()
        val bookmarks = historyDao.getRecentBookmarks(100)
        for (bookmark in bookmarks) {
            val baseline = maxOf(
                bookmark.lastReadReplyCount,
                bookmark.lastKnownReplyCount,
                legacySnapshot[bookmark.id] ?: 0
            )
            val existing = existingWatches[bookmark.id]
            if (existing == null && localBookmarksNotifyEnabled) {
                val created = SubscriptionWatchEntity(
                    threadId = bookmark.id,
                    title = resolveWatchDisplayTitle(bookmark.title, bookmark.content, threadId = bookmark.id),
                    poUserHash = bookmark.userid,
                    source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                    lastReadReplyCount = bookmark.lastReadReplyCount,
                    lastNotifiedReplyCount = baseline,
                    lastKnownReplyCount = baseline,
                    lastActivityAt = bookmark.timestamp.takeIf { it > 0L } ?: nowMs
                )
                existingWatches[bookmark.id] = created
                toUpsert.add(created)
            } else if (existing != null && existing.lastReadReplyCount < bookmark.lastReadReplyCount) {
                val updated = existing.copy(
                    lastReadReplyCount = bookmark.lastReadReplyCount,
                    lastNotifiedReplyCount = maxOf(existing.lastNotifiedReplyCount, bookmark.lastReadReplyCount)
                )
                existingWatches[bookmark.id] = updated
                toUpsert.add(updated)
            }
        }

        // Low-frequency cloud feed discovery (only folders with notifyEnabled = true, at most once every 6h or forced).
        val lastFeedSync = settingsDataStore.getSubscriptionLastFeedSyncAt()
        val folders = suspendRunCatching { settingsDataStore.feedFoldersFlow.first() }.getOrDefault(emptyList())
        val enabledFolders = folders.filter { it.notifyEnabled }
        val enabledCloudFolderUuids = enabledFolders.mapTo(HashSet(enabledFolders.size)) { it.uuid }
        if (enabledFolders.isNotEmpty() && (force || nowMs - lastFeedSync >= com.mioo.dao.notification.SubscriptionPollPolicy.CLOUD_FEED_DISCOVERY_INTERVAL_MS)) {
            for (folder in enabledFolders.take(5)) {
                try {
                    val feedThreads = fetchIndexedFeedPage(folder.uuid, 1)?.threads ?: continue
                    for (thread in feedThreads.take(30)) {
                        val tid = thread.idStr
                        val existing = existingWatches[tid]
                        val legacyCount = legacySnapshot[tid] ?: 0
                        val seedCount = maxOf(thread.replyCount ?: 0, legacyCount)
                        if (existing == null) {
                            val created = SubscriptionWatchEntity(
                                threadId = tid,
                                title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = tid),
                                poUserHash = thread.userHash,
                                source = SubscriptionWatchSource.CLOUD_FEED,
                                folderUuid = folder.uuid,
                                lastReadReplyCount = seedCount,
                                lastNotifiedReplyCount = seedCount,
                                lastKnownReplyCount = seedCount,
                                lastActivityAt = nowMs
                            )
                            existingWatches[tid] = created
                            toUpsert.add(created)
                        } else if (existing.source == SubscriptionWatchSource.LOCAL_BOOKMARK || existing.folderUuid == null) {
                            val merged = existing.copy(
                                source = if (existing.source == SubscriptionWatchSource.LOCAL_BOOKMARK) SubscriptionWatchSource.BOTH else existing.source,
                                folderUuid = existing.folderUuid ?: folder.uuid
                            )
                            existingWatches[tid] = merged
                            toUpsert.add(merged)
                        }
                    }
                    delay(250)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            settingsDataStore.saveSubscriptionLastFeedSyncAt(nowMs)
        }

        if (toUpsert.isNotEmpty()) {
            subscriptionWatchDao.upsertAll(toUpsert)
        }

        val allLocalBookmarkIds = historyDao.observeBookmarkIds().first().toHashSet()
        val cloudFoldersByThread: Map<String, Set<String>> = if (folders.isEmpty()) {
            emptyMap()
        } else {
            val entries = cloudFeedDao.observeIndex(folders.map { it.uuid }).first()
            entries.groupBy({ it.threadId }, { it.feedUuid }).mapValues { it.value.toSet() }
        }

        val staleIds = ArrayList<String>()
        val normalizedWatches = ArrayList<SubscriptionWatchEntity>()
        for (watch in existingWatches.values.toList()) {
            val reconciled = com.mioo.dao.notification.SubscriptionPollPolicy.reconcileWatchMembership(
                watch = watch,
                isLocallyBookmarked = watch.threadId in allLocalBookmarkIds,
                activeCloudFolderUuids = cloudFoldersByThread[watch.threadId].orEmpty()
            )
            if (reconciled == null) {
                staleIds.add(watch.threadId)
                existingWatches.remove(watch.threadId)
            } else if (reconciled != watch) {
                existingWatches[watch.threadId] = reconciled
                normalizedWatches.add(reconciled)
            }
        }
        if (staleIds.isNotEmpty()) {
            staleIds.chunked(500).forEach { subscriptionWatchDao.deleteByIds(it) }
            staleIds.forEach { subscriptionNotifier.cancelThreadNotification(it) }
        }
        if (normalizedWatches.isNotEmpty()) {
            subscriptionWatchDao.upsertAll(normalizedWatches)
        }
        if (staleIds.isNotEmpty() || normalizedWatches.isNotEmpty()) {
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
        watchedThreadIdsCache = existingWatches.keys.toSet()

        val effectiveWatches = existingWatches.values.map { watch ->
            val threadFolders = cloudFoldersByThread[watch.threadId].orEmpty()
            val effectiveMode = com.mioo.dao.notification.SubscriptionPollPolicy.resolveEffectiveNotifyMode(
                watch = watch,
                localBookmarksNotifyEnabled = localBookmarksNotifyEnabled,
                enabledCloudFolderUuids = enabledCloudFolderUuids,
                threadCloudFolderUuids = threadFolders
            )
            watch.copy(notifyMode = effectiveMode)
        }
        val candidates = if (force) {
            com.mioo.dao.notification.SubscriptionPollPolicy.selectDueWatches(
                effectiveWatches.map { it.copy(nextCheckAt = 0L) },
                nowMs
            )
        } else {
            com.mioo.dao.notification.SubscriptionPollPolicy.selectDueWatches(effectiveWatches, nowMs)
        }

        if (candidates.isEmpty()) {
            settingsDataStore.saveSubscriptionCheckStatus(nowMs, "暂无到期订阅串")
            return SubscriptionPollResult(emptyList(), 0)
        }

        val updates = ArrayList<BookmarkNewReply>()
        var checkedCount = 0
        var previewFetchesUsed = 0
        var hitRateLimitOrServerError = false

        for ((index, watch) in candidates.withIndex()) {
            if (index > 0) {
                delay(kotlin.random.Random.nextLong(400L, 801L))
            }
            try {
                val thread = fetchThread(watch.threadId, 1)
                checkedCount++
                val newCount = thread.replyCount ?: 0
                val poHash = thread.userHash.ifBlank { watch.poUserHash }
                val watchTitle = resolveWatchDisplayTitle(
                    rawTitle = thread.title,
                    openingContent = thread.content,
                    existingTitle = watch.title,
                    threadId = watch.threadId
                )
                val effectiveTitle = watchTitle ?: "No.${watch.threadId}"
                val baseline = maxOf(watch.lastNotifiedReplyCount, watch.lastReadReplyCount)
                val isInitialBaseline = com.mioo.dao.notification.SubscriptionPollPolicy.isInitialBaselineCheck(watch)
                val wasDormant = com.mioo.dao.notification.SubscriptionPollPolicy.classifyTier(
                    watch.lastActivityAt,
                    nowMs
                ) == com.mioo.dao.notification.WatchTier.DORMANT

                var nextReadCount = watch.lastReadReplyCount
                var nextNotifiedCount = watch.lastNotifiedReplyCount
                var nextNotifiedReplyId = watch.lastNotifiedReplyId
                val hasCountIncrease = newCount > baseline

                if (isInitialBaseline) {
                    nextReadCount = newCount
                    nextNotifiedCount = newCount
                    if (com.mioo.dao.notification.SubscriptionPollPolicy.calculateLastPage(newCount) <= 1) {
                        val newestReplyId = thread.replies.orEmpty().maxOfOrNull { it.id } ?: 0L
                        nextNotifiedReplyId = maxOf(nextNotifiedReplyId, newestReplyId)
                    }
                } else if (hasCountIncrease && watch.notifyMode != SubscriptionNotifyMode.MUTE) {
                    val lastPage = com.mioo.dao.notification.SubscriptionPollPolicy.calculateLastPage(newCount)
                    val latestReplies = if (lastPage <= 1) {
                        thread.replies.orEmpty()
                    } else if (previewFetchesUsed < com.mioo.dao.notification.SubscriptionPollPolicy.MAX_PREVIEW_FETCHES_PER_RUN ||
                        watch.notifyMode == SubscriptionNotifyMode.PO_ONLY
                    ) {
                        previewFetchesUsed++
                        suspendRunCatching { fetchThread(watch.threadId, lastPage).replies.orEmpty() }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }

                    val newReplies = latestReplies.filter { it.id > watch.lastNotifiedReplyId }
                    val newPoReplies = if (poHash.isNotBlank()) {
                        newReplies.filter { it.userHash == poHash }
                    } else {
                        emptyList()
                    }
                    val hasNewPoReply = newPoReplies.isNotEmpty()
                    val newestReplyId = latestReplies.maxOfOrNull { it.id } ?: watch.lastNotifiedReplyId

                    if (com.mioo.dao.notification.SubscriptionPollPolicy.shouldNotifyUpdate(
                            watch = watch,
                            newReplyCount = newCount,
                            hasNewPoReply = hasNewPoReply
                        )
                    ) {
                        val previewTarget = if (hasNewPoReply) newPoReplies.lastOrNull() else newReplies.lastOrNull()
                        val previewText = com.mioo.dao.notification.SubscriptionPollPolicy.extractPlainPreview(
                            previewTarget?.content
                        )
                        val delta = (newCount - baseline).coerceAtLeast(1)
                        updates.add(
                            BookmarkNewReply(
                                threadId = watch.threadId,
                                title = effectiveTitle,
                                newReplyDelta = delta,
                                totalReplies = newCount,
                                previewText = previewText,
                                isPoUpdate = hasNewPoReply,
                                isRevivedDormant = wasDormant
                            )
                        )
                    }
                    nextNotifiedCount = maxOf(nextNotifiedCount, newCount)
                    nextNotifiedReplyId = maxOf(nextNotifiedReplyId, newestReplyId)
                }

                val hasAnyGrowth = !isInitialBaseline && newCount > watch.lastKnownReplyCount
                val nextActivityAt = if (hasAnyGrowth) nowMs else watch.lastActivityAt
                val nextIdleChecks = if (hasAnyGrowth || isInitialBaseline) 0 else watch.consecutiveIdleChecks + 1
                val tier = com.mioo.dao.notification.SubscriptionPollPolicy.classifyTier(nextActivityAt, nowMs)
                val nextDelay = com.mioo.dao.notification.SubscriptionPollPolicy.nextCheckDelayMs(tier, baseInterval)

                val updatedWatch = watch.copy(
                    title = watchTitle,
                    poUserHash = poHash,
                    lastReadReplyCount = nextReadCount,
                    lastKnownReplyCount = maxOf(watch.lastKnownReplyCount, newCount),
                    lastNotifiedReplyCount = nextNotifiedCount,
                    lastNotifiedReplyId = nextNotifiedReplyId,
                    lastActivityAt = nextActivityAt,
                    lastCheckedAt = nowMs,
                    nextCheckAt = nowMs + nextDelay,
                    consecutiveIdleChecks = nextIdleChecks
                )
                subscriptionWatchDao.upsert(updatedWatch)
                historyDao.updateBookmarkMetadata(
                    id = watch.threadId,
                    content = thread.content,
                    title = thread.title,
                    now = thread.now,
                    knownCount = newCount
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 429 || e.code() >= 500) {
                    hitRateLimitOrServerError = true
                    val (_, prevErrors) = settingsDataStore.getSubscriptionCooldownState()
                    val nextErrors = prevErrors + 1
                    val cooldownMs = com.mioo.dao.notification.SubscriptionPollPolicy.nextCooldownMs(nextErrors)
                    settingsDataStore.saveSubscriptionCooldownState(nowMs + cooldownMs, nextErrors)
                    settingsDataStore.saveSubscriptionCheckStatus(nowMs, "接口限流/异常(${e.code()})，已进入冷却")
                    break
                }
            } catch (_: Exception) {
            }
        }

        if (!hitRateLimitOrServerError) {
            settingsDataStore.saveSubscriptionCooldownState(0L, 0)
            settingsDataStore.saveSubscriptionCheckStatus(nowMs, "检查 $checkedCount 串 · ${updates.size} 条更新")
        }
        return SubscriptionPollResult(updates, checkedCount)
    }

    override suspend fun saveThreadProgress(threadId: String, page: Int, firstVisibleIndex: Int, scrollOffset: Int, anchorPostId: String?) {
        progressDao.upsert(
            ThreadProgressEntity(
                threadId = threadId,
                page = page.coerceAtLeast(1),
                firstVisibleIndex = firstVisibleIndex.coerceAtLeast(0),
                scrollOffset = scrollOffset.coerceAtLeast(0),
                anchorPostId = anchorPostId
            )
        )
    }

    override suspend fun getThreadProgress(threadId: String): ThreadProgressEntity? {
        return progressDao.get(threadId)
    }

    override suspend fun clearThreadProgress(threadId: String) {
        progressDao.delete(threadId)
    }

    override suspend fun searchLocal(query: String): LocalSearchResult = withContext(Dispatchers.Default) {
        val q = query.trim()
        if (q.isEmpty()) {
            return@withContext LocalSearchResult(query = q)
        }

        val digitsOnly = q.removePrefix("No.").removePrefix("no.").removePrefix(">>").trim()
        val directThreadId = digitsOnly.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

        val (historyEntities, bookmarkEntities, caches) = coroutineScope {
            val historyDeferred = async { historyDao.searchHistory(q) }
            val bookmarkDeferred = async { historyDao.searchBookmarks(q) }
            val cacheDeferred = async {
                try {
                    cacheDao.searchThreadCache(q)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }
            Triple(historyDeferred.await(), bookmarkDeferred.await(), cacheDeferred.await())
        }

        val historyHits = historyEntities.map { entity ->
            LocalSearchHit(
                threadId = entity.id,
                title = entity.title,
                snippet = entity.content,
                userId = entity.userid,
                source = LocalSearchSource.HISTORY,
                timestamp = entity.timestamp
            )
        }
        val bookmarkHits = bookmarkEntities.map { entity ->
            LocalSearchHit(
                threadId = entity.id,
                title = entity.title,
                snippet = entity.content,
                userId = entity.userid,
                source = LocalSearchSource.BOOKMARK,
                timestamp = entity.timestamp,
                newReplyCount = entity.newReplyCount
            )
        }
        val cacheHits = caches.mapNotNull { cache ->
            ensureActive()
            val thread = try {
                cacheSearchAdapter.fromJson(cache.jsonResponse)
            } catch (_: java.io.IOException) {
                null
            } catch (_: com.squareup.moshi.JsonDataException) {
                null
            } ?: return@mapNotNull null
            LocalSearchHit(
                threadId = thread.id.toString(),
                title = thread.title,
                snippet = thread.content,
                userId = thread.userHash,
                source = LocalSearchSource.CACHE,
                timestamp = cache.cachedAt
            )
        }

        // Deduplicate by threadId, prefer bookmark > history > cache
        val merged = LinkedHashMap<String, LocalSearchHit>()
        fun putPrefer(hit: LocalSearchHit) {
            val existing = merged[hit.threadId]
            if (existing == null || hit.source.priority < existing.source.priority) {
                merged[hit.threadId] = hit
            }
        }
        bookmarkHits.forEach(::putPrefer)
        historyHits.forEach(::putPrefer)
        cacheHits.forEach(::putPrefer)

        ensureActive()
        LocalSearchResult(
            query = q,
            directThreadId = directThreadId,
            hits = merged.values.sortedByDescending { it.timestamp }
        )
    }

    private val cloudFolders = java.util.concurrent.ConcurrentHashMap<String, CloudFolderState>()
    private class CloudFolderState {
        val lock = Mutex()
        var generation = 0L
        val pending = linkedMapOf<String, CloudFeedThreadEntity?>()
        var retryJob: Job? = null
    }

    private fun cloudFolder(uuid: String) = cloudFolders.computeIfAbsent(uuid) { CloudFolderState() }

    private data class IndexedFeedPage(val threads: List<Thread>, val inserted: Int?)

    private fun List<Thread>.toCloudIndexEntries(uuid: String, page: Int) =
        distinctBy { it.id }.mapIndexed { index, thread ->
            com.mioo.dao.data.local.CloudFeedThreadEntity(
                feedUuid = uuid, threadId = thread.idStr, title = thread.title.effectiveTitle(),
                position = (page - 1) * 1000 + index
            )
        }

    private suspend fun fetchIndexedFeedPage(
        uuid: String,
        page: Int,
        shouldCache: (List<Thread>) -> Boolean = { false }
    ): IndexedFeedPage? {
        val folder = cloudFolder(uuid)
        val generation = folder.lock.withLock { folder.generation }
        val threads = apiService.feed(uuid, page)
        val pageJson = if (shouldCache(threads)) threadListAdapter.toJson(threads) else null
        val inserted = folder.lock.withLock {
            // A slow background fetch must not block a save or revive a just-removed item.
            if (generation == folder.generation && isConfiguredCloudFolder(uuid)) {
                persistCloudFeedChanges(uuid, folder)
                if (pageJson != null) {
                    cacheDao.insertIndexedCache(CacheEntity("feed_$uuid", page, pageJson), threads)
                }
                cloudFeedDao.indexPage(uuid, threads.toCloudIndexEntries(uuid, page))
            } else null
        }
        return inserted?.let { IndexedFeedPage(threads, it) }
    }

    private suspend fun isConfiguredCloudFolder(uuid: String): Boolean =
        settingsDataStore.feedFoldersFlow.first().any { it.uuid == uuid }

    override suspend fun clearRemovedCloudFolder(uuid: String) {
        val folder = cloudFolder(uuid)
        folder.lock.withLock {
            if (isConfiguredCloudFolder(uuid)) return
            folder.generation++
            folder.pending.clear()
            database.withTransaction {
                cloudFeedDao.clearFolderIndex(uuid)
                cacheDao.deleteCacheByKey("feed_$uuid")
            }
            cloudFeedRepairMarker(context, uuid).delete()
        }
        suspendRunCatching { reconcileAllSubscriptionWatches() }
    }

    override fun observeCloudFeedIndex(uuids: List<String>) =
        cloudFeedDao.observeIndex(uuids).distinctUntilChanged()

    override fun observeFullyIndexedCloudFolders() = cloudFeedDao.observeFullyIndexedFolders().distinctUntilChanged()

    override suspend fun syncCloudFeedIndex(uuid: String) = withContext(Dispatchers.IO) {
        val folder = cloudFolder(uuid)
        val generation = folder.lock.withLock {
            if (!isConfiguredCloudFolder(uuid)) return@withContext
            persistCloudFeedChanges(uuid, folder)
            folder.generation
        }
        val startedAt = System.currentTimeMillis()
        val previous = cloudFeedDao.syncState(uuid)
        val marker = cloudFeedRepairMarker(context, uuid)
        val repairing = marker.exists()
        if (!repairing && previous != null && startedAt - previous.lastCheckedAt in 0 until 50L * 60 * 1000) {
            return@withContext
        }
        val fullScan = repairing || previous == null || startedAt - previous.lastFullScanAt !in 0 until 24L * 60 * 60 * 1000
        val seen = HashSet<String>()
        val pending = ArrayList<com.mioo.dao.data.local.CloudFeedThreadEntity>()
        var mayRemoveMissing = true
        var page = 1
        while (true) {
            if (settingsDataStore.dataSaverEnabledFlow.first() ||
                settingsDataStore.feedFoldersFlow.first().none { it.uuid == uuid }) return@withContext

            val (threads, inserted) = if (fullScan) {
                val threads = apiService.feed(uuid, page)
                pending.addAll(threads.toCloudIndexEntries(uuid, page))
                // Group background writes so Room does not reload every folder
                // once per page; foreground saves and first-page loads still commit immediately.
                if (page % 5 == 0 || threads.isEmpty()) {
                    folder.lock.withLock {
                        if (generation != folder.generation || !isConfiguredCloudFolder(uuid)) return@withContext
                        cloudFeedDao.indexPage(uuid, pending.distinctBy { it.threadId })
                        pending.clear()
                    }
                }
                IndexedFeedPage(threads, null)
            } else fetchIndexedFeedPage(uuid, page) ?: return@withContext
            if (threads.isEmpty()) {
                val state = com.mioo.dao.data.local.CloudFeedSyncEntity(
                    uuid, startedAt, if (fullScan && mayRemoveMissing) startedAt else previous?.lastFullScanAt ?: 0
                )
                if (fullScan && mayRemoveMissing) {
                    var completedFullScan = false
                    folder.lock.withLock {
                        if (generation == folder.generation) {
                            database.withTransaction {
                                cloudFeedDao.finishFullScan(state, seen, startedAt)
                                if (repairing) cacheDao.markFeedPagesStale("feed_$uuid")
                            }
                            if (repairing) marker.delete()
                            completedFullScan = true
                        }
                    }
                    if (completedFullScan) {
                        suspendRunCatching { reconcileAllSubscriptionWatches() }
                    }
                } else {
                    folder.lock.withLock {
                        if (generation == folder.generation) cloudFeedDao.saveSyncState(state)
                    }
                }
                break
            }
            val ids = threads.map { it.idStr }.distinct()
            val unseen = ids.count { seen.add(it) }
            // An overlapping snapshot cannot safely remove missing rows. A wholly
            // repeated page also means the server may have ignored the page number.
            if (unseen < ids.size) mayRemoveMissing = false
            if (unseen == 0) throw IllegalStateException("云端收藏分页重复")
            if (!fullScan && page >= 2 && inserted == 0) {
                folder.lock.withLock {
                    if (generation == folder.generation) {
                        cloudFeedDao.saveSyncState(requireNotNull(previous).copy(lastCheckedAt = startedAt))
                    }
                }
                break
            }
            page++
            delay(850)
        }
    }

    override suspend fun getCachedFeedPage(uuid: String, page: Int): List<Thread> =
        withContext(Dispatchers.IO) {
            if (cloudFeedRepairMarker(context, uuid).exists()) return@withContext emptyList()
            val cached = cacheDao.getCache("feed_$uuid", page) ?: return@withContext emptyList()
            runCatching { threadListAdapter.fromJson(cached.jsonResponse) }.getOrNull().orEmpty()
        }

    override fun getFeed(uuid: String, page: Int): Flow<XdResponse<List<Thread>>> = flow {
        val cacheKey = "feed_$uuid"
        var emittedCache = false
        var cachedList: List<Thread>? = null
        var cacheWasStale = false
        try {
            val cached = if (cloudFeedRepairMarker(context, uuid).exists()) null
            else cacheDao.getCache(cacheKey, page)
            if (cached != null) {
                cacheWasStale = cached.feedStale
                val decoded = runCatching { threadListAdapter.fromJson(cached.jsonResponse) }.getOrNull()
                if (!decoded.isNullOrEmpty()) {
                    cachedList = decoded
                    emit(XdResponse.Success(decoded))
                    emittedCache = true
                }
            }
            val accepted = fetchIndexedFeedPage(uuid, page) { cacheWasStale || it != cachedList }
                ?: fetchIndexedFeedPage(uuid, page) { cacheWasStale || it != cachedList }
                ?: throw java.io.IOException("收藏夹正在更新，请重试")
            val response = accepted.threads
            if (!(emittedCache && cachedList == response)) {
                emit(XdResponse.Success(response))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                val msg = e.localizedMessage ?: "Network error"
                emit(XdResponse.Error(message = msg, throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    private val _cloudFeedChanges = MutableSharedFlow<CloudFeedChange>(extraBufferCapacity = 32)
    override val cloudFeedChanges = _cloudFeedChanges.asSharedFlow()

    override fun addFeed(uuid: String, thread: Thread): Flow<XdResponse<String>> =
        flow { emit(writeCloudFeed(uuid, thread.idStr, thread.copy(replies = emptyList()))) }.flowOn(Dispatchers.IO)

    override fun delFeed(uuid: String, tid: String): Flow<XdResponse<String>> = flow {
        val result = writeCloudFeed(uuid, tid, null)
        emit(if (result is XdResponse.Error && result.throwable == null && isAbsentSubscription(result.message))
            XdResponse.Success(result.message) else result)
    }.flowOn(Dispatchers.IO)

    private suspend fun writeCloudFeed(
        uuid: String, tid: String, added: Thread?
    ): XdResponse<String> {
        val entry = added?.let {
            CloudFeedThreadEntity(uuid, tid, title = it.title.effectiveTitle(), replyCount = it.replyCount ?: 0, position = -1)
        }
        val folder = cloudFolder(uuid)
        return folder.lock.withLock {
            val marker = cloudFeedRepairMarker(context, uuid)
            var newMarker = false
            val result = try {
                if (!isConfiguredCloudFolder(uuid)) return@withLock XdResponse.Error(message = "订阅已移除")
                newMarker = marker.createNewFile()
                folder.generation++
                val response = if (entry == null) apiService.delFeed(uuid, tid) else apiService.addFeed(uuid, tid)
                parseCloudFeedWrite(response.string(), removing = entry == null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withLock XdResponse.Error(message = e.localizedMessage ?: "Network error", throwable = e)
            }
            val absent = entry == null && result is XdResponse.Error && isAbsentSubscription(result.message)
            if (result is XdResponse.Success || absent) {
                withContext(NonCancellable) {
                    folder.pending[tid] = entry
                    if (tryPersistCloudFeedChanges(uuid, folder)) {
                        if (newMarker) marker.delete()
                    } else scheduleCloudFeedRepair(uuid, folder)
                    if (added != null) {
                        suspendRunCatching {
                            upsertWatchOnSubscribe(
                                threadId = tid,
                                title = resolveWatchDisplayTitle(added.title, added.content, threadId = tid),
                                poUserHash = added.userHash,
                                replyCount = added.replyCount ?: 0,
                                source = SubscriptionWatchSource.CLOUD_FEED,
                                folderUuid = uuid
                            )
                        }
                    } else {
                        suspendRunCatching {
                            reconcileWatchForThread(tid, excludedCloudFolderUuid = uuid)
                        }
                    }
                    _cloudFeedChanges.emit(CloudFeedChange(uuid, tid, added))
                }
            }
            else if (newMarker && result is XdResponse.Error && result.throwable == null) marker.delete()
            result
        }
    }

    private suspend fun persistCloudFeedChanges(uuid: String, folder: CloudFolderState) {
        if (folder.pending.isEmpty()) return
        database.withTransaction {
            for ((tid, entry) in folder.pending) {
                if (entry == null) cloudFeedDao.removeFeedThread(uuid, tid)
                else cloudFeedDao.indexPage(uuid, listOf(entry))
            }
            cacheDao.markFeedPagesStale("feed_$uuid")
        }
        folder.pending.clear()
    }

    private suspend fun tryPersistCloudFeedChanges(uuid: String, folder: CloudFolderState): Boolean =
        try {
            persistCloudFeedChanges(uuid, folder)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("ThreadRepository", "Cloud feed local index update deferred", e)
            false
        }

    private fun scheduleCloudFeedRepair(uuid: String, folder: CloudFolderState) {
        if (folder.retryJob?.isActive == true) return
        folder.retryJob = preloadScope.launch {
            for (waitMillis in listOf(1_000L, 5_000L, 30_000L)) {
                delay(waitMillis)
                folder.lock.withLock {
                    if (!isConfiguredCloudFolder(uuid) || tryPersistCloudFeedChanges(uuid, folder)) {
                        folder.retryJob = null
                        return@launch
                    }
                }
            }
        }
    }

    override fun isInCloudFeed(tid: String): Flow<Boolean> =
        observeCloudFolderUuids(tid).map { it.isNotEmpty() }.distinctUntilChanged()

    override fun observeCloudFolderUuids(tid: String): Flow<Set<String>> =
        combine(cloudFeedDao.observeFeedUuidsFor(tid), settingsDataStore.feedFoldersFlow) { indexed, folders ->
            folders.mapNotNullTo(mutableSetOf()) { it.uuid.takeIf(indexed::contains) }
        }.distinctUntilChanged()

    // --- 发言草稿箱 ---

    override fun getDrafts() = draftStorage.getDrafts()

    override suspend fun getReplyDraftContent(threadId: String) = draftStorage.getReplyDraftContent(threadId)

    override suspend fun getReplyDraft(threadId: String, draftId: Long?) = draftStorage.getReplyDraft(threadId, draftId)

    override suspend fun saveReplyDraft(
        threadId: String, threadTitle: String?, content: String, title: String?, name: String?, draftId: Long?
    ) = draftStorage.saveReplyDraft(threadId, threadTitle, content, title, name, draftId)

    override suspend fun savePostDraft(boardId: String, boardName: String, name: String?, title: String?, content: String, draftId: Long) =
        draftStorage.savePostDraft(boardId, boardName, name, title, content, draftId)

    override suspend fun deleteDraft(id: Long) = draftStorage.deleteDraft(id)

    override suspend fun deletePostDrafts(boardId: String) = draftStorage.deletePostDrafts(boardId)

    override fun removeCloudSubscriptions(tid: String, retryFolders: Set<String>?): Flow<XdResponse<CloudRemovalResult>> = flow {
        try {
            val uuids = settingsDataStore.feedFoldersFlow.first().map { it.uuid }.distinct()
            var removed = 0
            var absent = 0
            val failed = mutableSetOf<String>()
            for (uuid in uuids) {
                if (retryFolders != null && uuid !in retryFolders) continue
                when (val response = writeCloudFeed(uuid, tid, null)) {
                    is XdResponse.Success -> removed++
                    is XdResponse.Error -> if (response.throwable == null && isAbsentSubscription(response.message)) absent++ else failed.add(uuid)
                }
            }
            emit(XdResponse.Success(CloudRemovalResult(removed, absent, failed)))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val msg = e.localizedMessage ?: "Network error"
            emit(XdResponse.Error(message = msg, throwable = e))
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun getCloudFeedReplyCounts(uuid: String): Map<String, Int> =
        withContext(Dispatchers.IO) {
            try {
                cloudFeedDao.getThreadsForFeed(uuid)
                    .mapNotNull { entity ->
                        entity.replyCount.takeIf { it > 0 }?.let { entity.threadId to it }
                    }
                    .toMap()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap()
            }
        }

    override suspend fun resolveThreadForumIds(threadIds: List<String>): Map<String, Long> {
        if (threadIds.isEmpty()) return emptyMap()
        return withContext(Dispatchers.IO) {
            try {
                val result = HashMap<String, Long>(threadIds.size)
                historyDao.getForumIdsForThreads(threadIds).forEach { row ->
                    row.fid.toLongOrNull()?.takeIf { it > 0L }?.let { result[row.threadId] = it }
                }
                offlineThreadDao.getForumIdsForThreads(threadIds).forEach { row ->
                    row.fid.toLongOrNull()?.takeIf { it > 0L }?.let { result[row.threadId] = it }
                }
                result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }

    override fun observeCachedFeedPosts(feedUuids: List<String>): Flow<Map<String, CachePostPreview>> =
        cacheDao.observeFeedPostPreviews(feedUuids, feedUuids.map { "feed_$it" })
            .onStart { startPostIndexBackfill() }
            .map { rows ->
                val result = HashMap<String, CachePostPreview>()
                rows.forEach { row ->
                    val existing = result[row.threadId]
                    if (existing == null || row.cacheKey.startsWith("thread_")) {
                        result[row.threadId] = row
                    }
                }
                result.toMap()
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private fun startPostIndexBackfill() {
        preloadScope.launch {
            if (!postIndexBackfillLock.tryLock()) return@launch
            try {
                var rowId = 0L
                val batch = ArrayList<Pair<CacheEntity, List<CachePostPreview>>>(16)
                while (true) {
                    val next = cacheDao.nextUnindexedPostCache(rowId) ?: break
                    val cache = next.cache
                    val posts = try {
                        if (cache.cacheKey.startsWith("feed_")) {
                            cacheSearchListAdapter.fromJson(cache.jsonResponse).orEmpty()
                        } else {
                            listOfNotNull(cacheSearchAdapter.fromJson(cache.jsonResponse))
                        }
                    } catch (_: java.io.IOException) {
                        emptyList()
                    } catch (_: com.squareup.moshi.JsonDataException) {
                        emptyList()
                    }
                    batch.add(cache to posts.map { it.toPreview(cache) })
                    rowId = next.rowId
                    if (batch.size == 16) {
                        cacheDao.indexExistingCaches(batch)
                        batch.clear()
                        delay(25)
                    }
                }
                if (batch.isNotEmpty()) cacheDao.indexExistingCaches(batch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ThreadRepository", "Failed to index existing post previews", e)
            } finally {
                postIndexBackfillLock.unlock()
            }
        }
    }

    override fun clearCache(): Flow<XdResponse<Unit>> = flow {
        try {
            cacheDao.clearNonOfflineCache()
            refPostCache.clear()
            emit(XdResponse.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(XdResponse.Error(message = e.localizedMessage ?: "Clear cache failed", throwable = e))
        }
    }.flowOn(Dispatchers.IO)

    override fun getCacheSize(): Flow<String> = flow {
        val sizeBytes = cacheDao.getTotalCacheSize() ?: 0L
        val sizeStr = when {
            sizeBytes <= 0 -> "0.0 KB"
            sizeBytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.2f KB", sizeBytes.toDouble() / 1024.0)
            else -> String.format(java.util.Locale.US, "%.2f MB", sizeBytes.toDouble() / (1024.0 * 1024.0))
        }
        emit(sizeStr)
    }.flowOn(Dispatchers.IO)

    override fun preloadBookmarks(onProgress: (Int, Int) -> Unit): Flow<XdResponse<Unit>> = flow {
        try {
            val bookmarks = historyDao.getAllBookmarks().first()
            if (bookmarks.isEmpty()) {
                emit(XdResponse.Success(Unit))
                return@flow
            }
            val total = bookmarks.size
            var current = 0
            for (bookmark in bookmarks) {
                val tid = bookmark.id
                try {
                    val fetched = fetchThreadWithRaw(tid, 1)
                    cacheDao.insertIndexedCache(CacheEntity("thread_$tid", 1, fetched.rawJson), listOf(fetched.thread))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
                current++
                onProgress(current, total)
            }
            emit(XdResponse.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(XdResponse.Error(message = e.localizedMessage ?: "Preloading failed", throwable = e))
        }
    }.flowOn(Dispatchers.IO)

    /** Single in-flight smart-preload job — newer schedule cancels older. */
    @Volatile
    private var smartPreloadJob: Job? = null

    override fun smartPreloadThreads(threads: List<Thread>) {
        smartPreloadJob?.cancel()
        if (threads.isEmpty()) return
        smartPreloadJob = preloadScope.launch {
            try {
                val mode = settingsDataStore.smartPreloadModeFlow.first()
                if (mode == "DISABLED") return@launch

                // Without cookie, thread API returns error envelope — skip entirely
                if (!hasUserCookie()) return@launch

                if (mode == "WIFI_ONLY") {
                    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    val activeNetwork = connectivityManager.activeNetwork
                    val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
                    val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                    if (!isWifi) return@launch
                }

                // Hard cap: settings preloadCount can be large; more than ~6 thrash mid-scroll.
                val preloadCount = settingsDataStore.preloadCountFlow.first().coerceIn(1, 6)
                val threadsToPreload = threads.take(preloadCount)

                for (thread in threadsToPreload) {
                    ensureActive()
                    val tid = thread.idStr
                    if (tid.isBlank()) continue
                    val cached = cacheDao.getCache("thread_$tid", 1)
                    val isRecentlyCached = cached != null &&
                        (System.currentTimeMillis() - cached.cachedAt < 15 * 60 * 1000)
                    if (isRecentlyCached) continue

                    try {
                        val fetched = fetchThreadWithRaw(tid, 1)
                        cacheDao.insertIndexedCache(CacheEntity("thread_$tid", 1, fetched.rawJson), listOf(fetched.thread))
                        // Longer gap so list fling / image decode keep the network slot
                        delay(750)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // Auth / deleted: stop the whole preload wave (no point hammering)
                        if (e is ApiBusinessException) return@launch
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (com.mioo.dao.BuildConfig.DEBUG) {
                    android.util.Log.e("ThreadRepo", "Error preloading threads", e)
                }
            }
        }
    }

    /**
     * 离线下载整串：逐页 JSON 落 api_cache（SWR 断网可直接渲染），
     * 配图落 filesDir/offline_images（Coil 渲染时本地优先），
     * 最后写 offline_threads 标记。重复调用即「更新离线」——
     * 已有页/图按 key 覆盖或跳过，只补新增。
     */
    private val offlineIoLock = Mutex()
    private val downloadJobs = mutableMapOf<String, Deferred<XdResponse<OfflineDownloadResult>>>()
    private val transferState = MutableStateFlow<Map<String, OfflineTransfer>>(emptyMap())
    override val offlineTransfers = transferState.asStateFlow()

    override fun downloadFullThread(tid: String, conservative: Boolean): Flow<XdResponse<OfflineDownloadResult>> = flow {
        val result = if (conservative) {
            val manual = synchronized(downloadJobs) { downloadJobs[tid] }
            manual?.await() ?: offlineIoLock.withLock {
                if (tid in settingsDataStore.offlineExcludedIds.first()) XdResponse.Success(OfflineDownloadResult())
                else downloadOffline(tid, true).first()
            }
        } else {
            getOrStartOfflineDownload(tid).await()
        }
        emit(result)
    }

    private fun getOrStartOfflineDownload(tid: String): Deferred<XdResponse<OfflineDownloadResult>> =
        synchronized(downloadJobs) {
            downloadJobs[tid]?.let { return@synchronized it }
            transferState.update { states ->
                val retained = states.filterValues { it.error == null }.toMutableMap()
                states.entries.filter { it.value.error != null }.takeLast(19).forEach {
                    retained[it.key] = it.value
                }
                retained + (tid to OfflineTransfer())
            }
            val job = preloadScope.async(start = CoroutineStart.LAZY) {
                try {
                    val result = offlineIoLock.withLock {
                        downloadOffline(tid, false) { progress ->
                            transferState.update { it + (tid to progress) }
                        }.first()
                    }
                    transferState.update {
                        when (result) {
                            is XdResponse.Success -> it - tid
                            is XdResponse.Error -> it + (tid to OfflineTransfer(error = result.message))
                        }
                    }
                    result
                } finally {
                    synchronized(downloadJobs) {
                        if (transferState.value[tid]?.error == null) transferState.update { it - tid }
                        downloadJobs.remove(tid)
                    }
                }
            }
            downloadJobs[tid] = job
            job.start()
            job
        }

    private fun downloadOffline(
        tid: String,
        conservative: Boolean,
        onProgress: (OfflineTransfer) -> Unit = {}
    ): Flow<XdResponse<OfflineDownloadResult>> =
        OfflineThreadDownloader(cacheDao, offlineThreadDao, context, stringListAdapter).download(
            tid, conservative, OfflineThreadDownloader.Dependencies(
                fetchThreadWithRaw = ::fetchThreadWithRaw,
                addBookmark = ::addBookmark,
                parseThreadBody = ::parseThreadBody,
                plainSummary = { plainSummary(it) },
                lookupForumName = { fid -> forumNameCache[fid] ?: fid?.let { "板块 $it" } ?: "板块" },
                mapThreadException = ::mapThreadException
            ),
            onProgress
        )

    // --- 已离线串 ---

    override fun getOfflineThreadSummaries(): Flow<List<com.mioo.dao.data.local.OfflineThreadSummary>> =
        offlineThreadDao.observeSummaryChanges()
            .map { count -> if (count == 0) emptyList() else offlineThreadDao.getSummaries() }
            .distinctUntilChanged()

    override fun isThreadDownloaded(threadId: String): Flow<Boolean> =
        offlineThreadDao.observeDownloaded(threadId)

    override suspend fun deleteOfflineThread(threadId: String) = withContext(Dispatchers.IO) {
        synchronized(downloadJobs) { downloadJobs[threadId] }?.cancelAndJoin()
        offlineIoLock.withLock {
            transferState.update { it - threadId }
            settingsDataStore.excludeAutomaticOffline(listOf(threadId))
            val entity = offlineThreadDao.get(threadId)
            offlineThreadDao.delete(threadId)
            cacheDao.deleteCacheByKey("thread_$threadId")
            if (entity != null) {
                val own = runCatching { stringListAdapter.fromJson(entity.imageFilesJson) }
                    .getOrNull().orEmpty().toSet()
                val stillReferenced = offlineThreadDao.getAllOnce()
                    .flatMap { other ->
                        runCatching { stringListAdapter.fromJson(other.imageFilesJson) }
                            .getOrNull().orEmpty()
                    }
                    .toSet()
                com.mioo.dao.utils.OfflineImageStore.deleteFiles(
                    com.mioo.dao.utils.OfflineImageStore.dir(context),
                    own - stillReferenced
                )
            }
        }
    }

    override suspend fun clearAllOfflineThreads() = withContext(Dispatchers.IO) {
        val pending = synchronized(downloadJobs) { downloadJobs.toMap() }
        pending.values.forEach { it.cancel() }
        pending.values.forEach { it.join() }
        offlineIoLock.withLock {
            transferState.update { states -> states.filterValues { it.error == null } }
            val offlineIds = offlineThreadDao.getAllOnce().map { it.threadId }
            settingsDataStore.excludeAutomaticOffline(offlineIds + pending.keys + historyDao.getAllBookmarks().first().map { it.id })
            offlineThreadDao.clear()
            offlineIds.forEach { cacheDao.deleteCacheByKey("thread_$it") }
            com.mioo.dao.utils.OfflineImageStore.deleteAll(
                com.mioo.dao.utils.OfflineImageStore.dir(context)
            )
        }
    }

    /** 收藏 ⇒ 离线巡检的失败退避：同串失败两次后本轮进程内跳过（已删除/风控串）。 */
    private val offlineSyncFailures = HashMap<String, Int>()

    @Volatile
    private var offlineSyncRunning = false

    override fun startBookmarkOfflineSync() {
        if (offlineSyncRunning) return
        offlineSyncRunning = true
        preloadScope.launch {
            try {
                combine(
                    historyDao.observeBookmarkIds().distinctUntilChanged(),
                    settingsDataStore.dataSaverEnabledFlow.distinctUntilChanged(),
                    offlineNetworkAllowed(context),
                    settingsDataStore.offlineExcludedIds.distinctUntilChanged(),
                    settingsDataStore.offlineUpdatePolicy.distinctUntilChanged()
                ) { ids, dataSaver, unmetered, excluded, policy ->
                    Triple(ids, excluded, policy.first && !dataSaver && unmetered)
                }.distinctUntilChanged().collectLatest { (ids, excluded, allowed) ->
                    if (!allowed) return@collectLatest
                    val offlineIds = offlineThreadDao.getAllOnce().mapTo(HashSet()) { it.threadId }
                    for (id in ids) {
                        if (id in offlineIds || id in excluded || (offlineSyncFailures[id] ?: 0) >= 2) continue
                        val response = try {
                            downloadFullThread(id, conservative = true).first()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            XdResponse.Error(message = "network")
                        }
                        if (response is XdResponse.Error) {
                            offlineSyncFailures[id] = (offlineSyncFailures[id] ?: 0) + 1
                        }
                        delay(10_000)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (com.mioo.dao.BuildConfig.DEBUG) {
                    android.util.Log.e("ThreadRepo", "bookmark offline sync stopped", e)
                }
            } finally {
                offlineSyncRunning = false
            }
        }
    }

    /** fid → 板块名。列表在线抓一次后内存缓存；离线/失败退化为「板块 <fid>」。 */
    private val forumNameCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    override suspend fun shareForumName(fid: String?): String = lookupForumName(fid)

    private suspend fun lookupForumName(fid: String?): String {
        if (fid.isNullOrBlank()) return "板块"
        forumNameCache[fid]?.let { return it }
        runCatching {
            forumRepository.getForumList().first().let { response ->
                if (response is XdResponse.Success) {
                    response.data.forEach { group ->
                        group.forums.forEach { forum -> forumNameCache[forum.id] = forum.name }
                    }
                }
            }
        }
        return forumNameCache[fid] ?: "板块 $fid"
    }

    /** 主楼正文纯文本摘要（去标签/实体、压空白、截断），离线列表与角标用。 */
    private fun plainSummary(html: String, maxLen: Int = 300): String {
        val plain = html
            .replace(BR_TAG_REGEX, " ")
            .replace(HTML_OR_NEWLINE, " ")
            .replace("&gt;", ">")
            .replace("&lt;", "<")
            .replace("&quot;", "\"")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        return if (plain.length > maxLen) plain.take(maxLen) + "…" else plain
    }

    override fun checkLatestRelease() = updateRepository.checkLatestRelease()
}

private val CACHE_IMG_REGEX = Regex(""""img"\s*:\s*"([^"]*)"""")
private val CACHE_EXT_REGEX = Regex(""""ext"\s*:\s*"([^"]*)"""")

internal fun extractThreadImageFromCacheJson(json: String): String {
    if (json.isBlank()) return ""
    val header = json.substringBefore("\"Replies\"")
    val img = CACHE_IMG_REGEX.find(header)?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim().orEmpty()
    val ext = CACHE_EXT_REGEX.find(header)?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim().orEmpty()
    return if (img.isNotEmpty() && ext.isNotEmpty()) "$img$ext" else ""
}
