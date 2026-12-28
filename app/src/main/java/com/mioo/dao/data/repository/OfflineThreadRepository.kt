package com.mioo.dao.data.repository

import android.content.Context
import com.mioo.dao.BuildConfig
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.OfflineThreadDao
import com.mioo.dao.data.local.OfflineThreadSummary
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.utils.OfflineImageStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages full-thread offline downloads, transfer state, cleanup, and bookmark-to-offline sync.
 */
@Singleton
class OfflineThreadRepository @Inject constructor(
    private val offlineThreadDao: OfflineThreadDao,
    private val cacheDao: CacheDao,
    private val historyDao: HistoryDao,
    private val settingsDataStore: SettingsDataStore,
    private val threadFetcher: ThreadPayloadFetcher,
    private val forumNameResolver: ForumNameResolver,
    private val bookmarkRepository: BookmarkRepository,
    @ApplicationContext private val context: Context,
    moshi: Moshi
) {
    companion object {
        private val HTML_OR_NEWLINE = Regex("<.*?>|\\n")
        private val BR_TAG_REGEX = Regex("(?i)<br\\s*/?>")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stringListAdapter =
        moshi.adapter<List<String>>(Types.newParameterizedType(List::class.java, String::class.java))

    /**
     * 离线下载整串：逐页 JSON 落 api_cache（SWR 断网可直接渲染），
     * 配图落 filesDir/offline_images（Coil 渲染时本地优先），
     * 最后写 offline_threads 标记。重复调用即「更新离线」——
     * 已有页/图按 key 覆盖或跳过，只补新增。
     */
    private val offlineIoLock = Mutex()
    private val downloadJobs = mutableMapOf<String, Deferred<XdResponse<OfflineDownloadResult>>>()
    private val transferState = MutableStateFlow<Map<String, OfflineTransfer>>(emptyMap())
    val offlineTransfers: StateFlow<Map<String, OfflineTransfer>> = transferState.asStateFlow()

    internal suspend fun isOfflineOrDownloading(tid: String): Boolean =
        tid in offlineTransfers.value || offlineThreadDao.get(tid) != null

    fun downloadFullThread(tid: String, conservative: Boolean = false): Flow<XdResponse<OfflineDownloadResult>> = flow {
        val result = if (conservative) {
            val manual = synchronized(downloadJobs) { downloadJobs[tid] }
            manual?.await() ?: downloadConservatively(tid, allowCreate = false)
        } else {
            getOrStartOfflineDownload(tid).await()
        }
        emit(result)
    }

    private suspend fun downloadConservatively(tid: String, allowCreate: Boolean): XdResponse<OfflineDownloadResult> =
        offlineIoLock.withLock {
            // A manual save or removal may have finished while bookmark sync waited for the lock.
            if (tid in settingsDataStore.offlineExcludedIds.first() ||
                (allowCreate && (offlineThreadDao.get(tid) != null || !historyDao.isBookmarked(tid).first()))
            ) {
                XdResponse.Success(OfflineDownloadResult())
            } else {
                downloadOffline(tid, conservative = true, allowConservativeCreate = allowCreate).first()
            }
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
            val job = scope.async(start = CoroutineStart.LAZY) {
                try {
                    val result = offlineIoLock.withLock {
                        val downloaded = downloadOffline(tid, false) { progress ->
                            transferState.update { it + (tid to progress) }
                        }.first()
                        if (downloaded is XdResponse.Success && offlineThreadDao.get(tid) != null) {
                            settingsDataStore.allowAutomaticOffline(listOf(tid))
                        }
                        downloaded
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
        allowConservativeCreate: Boolean = false,
        onProgress: (OfflineTransfer) -> Unit = {}
    ): Flow<XdResponse<OfflineDownloadResult>> =
        OfflineThreadDownloader(cacheDao, offlineThreadDao, context, stringListAdapter).download(
            tid,
            conservative,
            allowConservativeCreate,
            OfflineThreadDownloader.Dependencies(
                fetchThreadWithRaw = threadFetcher::fetchThreadWithRaw,
                addBookmark = bookmarkRepository::addBookmark,
                parseThreadBody = threadFetcher::parseThreadBody,
                plainSummary = { plainSummary(it) },
                lookupForumName = forumNameResolver::cachedOrFallback,
                mapThreadException = threadFetcher::mapThreadException
            ),
            onProgress
        )

    fun getOfflineThreadSummaries(): Flow<List<OfflineThreadSummary>> =
        offlineThreadDao.observeSummaryChanges()
            .map { count -> if (count == 0) emptyList() else offlineThreadDao.getSummaries() }
            .distinctUntilChanged()

    fun isThreadDownloaded(threadId: String): Flow<Boolean> =
        offlineThreadDao.observeDownloaded(threadId)

    suspend fun deleteOfflineThread(threadId: String) = withContext(Dispatchers.IO) {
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
                val stillReferenced = offlineThreadDao.getOtherImageFilesJson(threadId)
                    .flatMap { json ->
                        runCatching { stringListAdapter.fromJson(json) }
                            .getOrNull().orEmpty()
                    }
                    .toSet()
                OfflineImageStore.deleteFiles(
                    OfflineImageStore.dir(context),
                    own - stillReferenced
                )
            }
        }
    }

    suspend fun clearAllOfflineThreads() = withContext(Dispatchers.IO) {
        val pending = synchronized(downloadJobs) { downloadJobs.toMap() }
        pending.values.forEach { it.cancel() }
        pending.values.forEach { it.join() }
        offlineIoLock.withLock {
            transferState.update { states -> states.filterValues { it.error == null } }
            val offlineIds = offlineThreadDao.getAllThreadIds()
            settingsDataStore.excludeAutomaticOffline(offlineIds + pending.keys + historyDao.getAllBookmarks().first().map { it.id })
            offlineThreadDao.clear()
            offlineIds.forEach { cacheDao.deleteCacheByKey("thread_$it") }
            OfflineImageStore.deleteAll(
                OfflineImageStore.dir(context)
            )
        }
    }

    /** 收藏 ⇒ 离线巡检的失败退避：同串失败两次后本轮进程内跳过（已删除/风控串）。 */
    private val offlineSyncFailures = HashMap<String, Int>()

    @Volatile
    private var offlineSyncRunning = false

    fun startBookmarkOfflineSync() {
        if (offlineSyncRunning) return
        offlineSyncRunning = true
        scope.launch {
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
                    val offlineIds = offlineThreadDao.getAllThreadIds().toHashSet()
                    for (id in ids) {
                        if (id in offlineIds || id in excluded || (offlineSyncFailures[id] ?: 0) >= 2) continue
                        val response = try {
                            downloadConservatively(id, allowCreate = true)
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
                if (BuildConfig.DEBUG) {
                    android.util.Log.e("ThreadRepo", "bookmark offline sync stopped", e)
                }
            } finally {
                offlineSyncRunning = false
            }
        }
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
}
