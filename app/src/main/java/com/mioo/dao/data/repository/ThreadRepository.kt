package com.mioo.dao.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mioo.dao.data.api.CookieInterceptor
import com.mioo.dao.data.api.XdApiService
import com.mioo.dao.data.api.extractQuotedJsonString
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CacheEntity
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.local.PostActionHistoryEntity
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.LocalSearchHit
import com.mioo.dao.data.model.LocalSearchResult
import com.mioo.dao.data.model.LocalSearchSource
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.utils.suspendRunCatching
import com.squareup.moshi.Types
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private fun extractTimelineErrorMessage(
    trimmed: String,
    blankErrorFallback: String = "需要登录饼干后才可以访问"
): String? {
    val buffer = okio.Buffer().writeUtf8(trimmed)
    val reader = com.squareup.moshi.JsonReader.of(buffer)
    return try {
        var success = true
        var hasSuccess = false
        var hasError = false
        var error: String? = null
        var msg: String? = null
        var message: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "success" -> {
                    hasSuccess = true
                    success = if (reader.peek() == com.squareup.moshi.JsonReader.Token.BOOLEAN) {
                        reader.nextBoolean()
                    } else {
                        reader.skipValue()
                        true
                    }
                }
                "error" -> {
                    hasError = true
                    error = if (reader.peek() == com.squareup.moshi.JsonReader.Token.STRING) {
                        reader.nextString()
                    } else {
                        reader.skipValue()
                        null
                    }
                }
                "msg" -> {
                    msg = if (reader.peek() == com.squareup.moshi.JsonReader.Token.STRING) {
                        reader.nextString()
                    } else {
                        reader.skipValue()
                        null
                    }
                }
                "message" -> {
                    message = if (reader.peek() == com.squareup.moshi.JsonReader.Token.STRING) {
                        reader.nextString()
                    } else {
                        reader.skipValue()
                        null
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if ((hasSuccess && !success) || hasError) {
            sequenceOf(error, msg, message)
                .firstOrNull { !it.isNullOrBlank() }
                ?: blankErrorFallback
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        reader.close()
    }
}

internal class DefinitiveMissingRefException(message: String) : Exception(message)

internal fun isDefinitiveMissingRefMessage(message: String): Boolean {
    return message.contains("不存在") ||
        message.contains("已删除") ||
        message.contains("被删") ||
        message.contains("找不到")
}

internal fun parseRefPostErrorMessage(raw: String): String? {
    val trimmed = raw.trim().removePrefix("\uFEFF").trim()
    if (trimmed.isEmpty()) return "该引用不存在或已被删除"
    extractQuotedJsonString(trimmed)?.let { msg ->
        return msg.ifBlank { "该引用不存在或已被删除" }
    }
    if (trimmed.startsWith("{")) {
        extractTimelineErrorMessage(
            trimmed = trimmed,
            blankErrorFallback = "该引用不存在或已被删除"
        )?.let { return it }
    }
    return null
}

internal fun parseTimelineBody(
    raw: String,
    adapter: com.squareup.moshi.JsonAdapter<List<Thread>>
): List<Thread> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) throw ApiBusinessException("空响应")
    extractQuotedJsonString(trimmed)?.let { msg ->
        throw ApiBusinessException(msg.ifBlank { "该时间线暂不可用" })
    }
    if (trimmed.startsWith("{")) {
        extractTimelineErrorMessage(trimmed)?.let { throw ApiBusinessException(it) }
    }
    return adapter.fromJson(trimmed) ?: throw ApiBusinessException("解析时间线失败")
}

interface ThreadRepository {
    suspend fun shareForumName(fid: String?): String
    fun getThreads(fid: String, page: Int): Flow<XdResponse<List<Thread>>>
    fun getTimeline(id: String, page: Int): Flow<XdResponse<List<Thread>>>
    fun getThreadDetail(tid: String, page: Int, preferOffline: Boolean = false): Flow<XdResponse<Thread>>
    fun getPoDetail(tid: String, page: Int): Flow<XdResponse<Thread>>
    fun getRefPost(id: String): Flow<XdResponse<Reply>>
    fun getCachedRefPost(id: String): Reply? = null
    fun getCachedRefError(id: String): String? = null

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

    /** Local-only search (no server search API). */
    suspend fun searchLocal(query: String): LocalSearchResult

    // Cache management & preloading
    fun clearCache(): Flow<XdResponse<Unit>>
    fun getCacheSize(): Flow<String>
    fun smartPreloadThreads(threads: List<Thread>)
}

@Singleton
class ThreadRepositoryImpl @Inject constructor(
    private val apiService: XdApiService,
    private val historyDao: HistoryDao,
    private val postActionRepository: PostActionRepository,
    private val cacheDao: CacheDao,
    private val cloudFeedRepository: CloudFeedRepository,
    private val offlineThreadRepository: OfflineThreadRepository,
    private val subscriptionWatchRepository: SubscriptionWatchRepository,
    private val threadFetcher: ThreadPayloadFetcher,
    private val forumNameResolver: ForumNameResolver,
    private val postIndexBackfiller: PostIndexBackfiller,
    private val historyRepository: HistoryRepository,
    private val settingsDataStore: SettingsDataStore,
    @ApplicationContext private val context: Context,
    private val moshi: com.squareup.moshi.Moshi
) : ThreadRepository {

    companion object {
        private val HTML_OR_NEWLINE = Regex("<.*?>|\\n")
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
    private val cacheSearchAdapter = moshi.adapter(CachedThreadSearchPreview::class.java)
    private val replyAdapter = moshi.adapter(Reply::class.java)
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refPostCache = RefPostMemoryCache<Reply>(
        scope = preloadScope,
        flowContext = Dispatchers.IO,
        shouldCacheError = { it.throwable is DefinitiveMissingRefException }
    )
    init {
        preloadScope.launch {
            try {
                // Defer periodic expiry/trim past cold-start first paint & initial scroll.
                delay(20_000L)
                postIndexBackfiller.start()
                while (true) {
                    cacheDao.deleteExpiredNonOfflineCache(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000)
                    cacheDao.trimNonOfflineBytes(200L * 1024 * 1024)
                    delay(30L * 60 * 1000)
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { android.util.Log.w("ThreadRepository", "Cache expiry cleanup failed", e) }
        }
    }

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
            subscriptionWatchRepository.schedulePassiveWatchSync(response)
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
            val raw = apiService.timeline(id, page).string()
            val response = parseTimelineBody(raw, threadListAdapter)
            subscriptionWatchRepository.schedulePassiveWatchSync(response)
            val networkJson = threadListAdapter.toJson(response)
            if (!(emittedCache && cachedJson == networkJson)) {
                cacheDao.insertCache(CacheEntity(cacheKey, page, networkJson))
                emit(XdResponse.Success(response))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                val msg = when (e) {
                    is ApiBusinessException -> e.message ?: "请求失败"
                    is com.squareup.moshi.JsonDataException -> if (e.message?.contains("Expected BEGIN_") == true) {
                        "该时间线暂不可用或需要登录饼干"
                    } else {
                        e.localizedMessage ?: "解析失败"
                    }
                    else -> e.localizedMessage ?: "Network error"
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
                val decoded = runCatching { threadFetcher.parseThreadBody(cached.jsonResponse) }.getOrNull()
                if (decoded != null) {
                    cachedThread = decoded
                    emit(XdResponse.Success(decoded))
                    emittedCache = true
                    if (preferOffline && offlineThreadRepository.isOfflineOrDownloading(tid)) return@flow
                }
            }
            val fetched = threadFetcher.fetchThreadWithRaw(tid, page)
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
                        historyRepository.saveToHistory(fetched.thread)
                        cloudFeedRepository.updateThreadMetadata(tid, fetched.thread.title.effectiveTitle(), fetched.thread.replyCount ?: 0)
                        subscriptionWatchRepository.schedulePassiveWatchSync(listOf(fetched.thread))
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
                emit(XdResponse.Error(message = threadFetcher.mapThreadException(e), throwable = e))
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
                val decoded = runCatching { threadFetcher.parseThreadBody(cached.jsonResponse) }.getOrNull()
                if (decoded != null) {
                    cachedThread = decoded
                    emit(XdResponse.Success(decoded))
                    emittedCache = true
                }
            }
            val fetched = threadFetcher.fetchPoWithRaw(tid, page)
            if (!(emittedCache && cachedThread == fetched.thread)) {
                cacheDao.insertCache(CacheEntity(cacheKey, page, fetched.rawJson))
                emit(XdResponse.Success(fetched.thread))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!emittedCache) {
                emit(XdResponse.Error(message = threadFetcher.mapThreadException(e), throwable = e))
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun getRefPost(id: String): Flow<XdResponse<Reply>> =
        refPostCache.getOrFetch(id) { fetchRefPostNetwork(it) }

    override fun getCachedRefPost(id: String): Reply? = refPostCache.peek(id)

    override fun getCachedRefError(id: String): String? = refPostCache.peekError(id)

    private suspend fun fetchRefPostNetwork(id: String): XdResponse<Reply> {
        return try {
            val responseString = apiService.ref(id).string()
            parseRefPostErrorMessage(responseString)?.let { msg ->
                return XdResponse.Error(
                    message = msg,
                    throwable = if (isDefinitiveMissingRefMessage(msg)) {
                        DefinitiveMissingRefException(msg)
                    } else {
                        null
                    }
                )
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
                XdResponse.Error(
                    message = errorMsg,
                    throwable = if (isDefinitiveMissingRefMessage(errorMsg)) {
                        DefinitiveMissingRefException(errorMsg)
                    } else {
                        null
                    }
                )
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
            if (result is XdResponse.Success) {
                if (recordHistory) postActionRepository.recordSuccessfulAction(PostActionHistoryEntity(
                    type = HistoryType.NEW_THREAD.name, threadId = createdThreadId(raw), forumId = fid, forumName = forumName.orEmpty(),
                    cookieHash = historyCookieIdentity(usedCookie), title = title, authorName = name,
                    content = content, minimumThreadId = previousMaxId
                ), imageFile)
                if (result.data != "已提交") imageFile?.delete()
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
            if (result is XdResponse.Success) {
                postActionRepository.recordSuccessfulAction(PostActionHistoryEntity(
                    type = HistoryType.REPLY.name, threadId = parent,
                    cookieHash = historyCookieIdentity(usedCookie), title = title, authorName = name, content = content
                ), imageFile)
                if (result.data != "已提交") imageFile?.delete()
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

    private suspend fun selectedWritingCookie(override: String?): String? {
        if (!override.isNullOrBlank()) return override
        val cookies = settingsDataStore.cookiesListFlow.first()
        return cookies.getOrNull(settingsDataStore.selectedCookieIndexFlow.first())
            ?: settingsDataStore.userHashFlow.first()?.takeIf { it.isNotBlank() }
    }

    override suspend fun searchLocal(query: String): LocalSearchResult = withContext(Dispatchers.Default) {
        val q = query.trim()
        if (q.isEmpty()) {
            return@withContext LocalSearchResult(query = q)
        }

        val digitsOnly = q.removePrefix("No.").removePrefix("no.").removePrefix(">>").trim()
        val directThreadId = digitsOnly.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

        val (historyEntities, bookmarkEntities, indexedCaches, unindexedCaches) = coroutineScope {
            val historyDeferred = async { historyDao.searchHistory(q) }
            val bookmarkDeferred = async { historyDao.searchBookmarks(q) }
            val indexedDeferred = async {
                try {
                    cacheDao.searchIndexedThreadCache(q)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val unindexedDeferred = async {
                try {
                    cacheDao.searchUnindexedThreadCache(q)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }
            Quad(
                historyDeferred.await(),
                bookmarkDeferred.await(),
                indexedDeferred.await(),
                unindexedDeferred.await()
            )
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
        val indexedCacheHits = indexedCaches.map { row ->
            LocalSearchHit(
                threadId = row.threadId,
                title = row.title,
                snippet = row.content,
                userId = row.userHash,
                source = LocalSearchSource.CACHE,
                timestamp = row.cachedAt
            )
        }
        val unindexedCacheHits = unindexedCaches.mapNotNull { cache ->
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
        val cacheHits = (indexedCacheHits + unindexedCacheHits).sortedByDescending { it.timestamp }.take(30)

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
                        val fetched = threadFetcher.fetchThreadWithRaw(tid, 1)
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

    override suspend fun shareForumName(fid: String?): String = forumNameResolver.lookup(fid)
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
