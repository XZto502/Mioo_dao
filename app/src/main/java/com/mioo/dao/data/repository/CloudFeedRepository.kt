package com.mioo.dao.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.mioo.dao.data.api.XdApiService
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CacheEntity
import com.mioo.dao.data.local.CachePostPreview
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.CloudFeedSyncEntity
import com.mioo.dao.data.local.CloudFeedThreadEntity
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.OfflineThreadDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.utils.suspendRunCatching
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

internal data class IndexedFeedPage(val threads: List<Thread>, val inserted: Int?)

/**
 * Manages cloud subscription folders, local index caching/repair, and feed mutations.
 */
@Singleton
class CloudFeedRepository @Inject constructor(
    private val apiService: XdApiService,
    private val cloudFeedDao: CloudFeedDao,
    private val cacheDao: CacheDao,
    private val historyDao: HistoryDao,
    private val offlineThreadDao: OfflineThreadDao,
    private val database: AppDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val postIndexBackfiller: PostIndexBackfiller,
    private val subscriptionWatchRepository: SubscriptionWatchRepository,
    @ApplicationContext private val context: Context,
    moshi: Moshi
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val threadListAdapter = moshi.adapter<List<Thread>>(
        Types.newParameterizedType(List::class.java, Thread::class.java)
    )

    private val cloudFolders = ConcurrentHashMap<String, CloudFolderState>()

    private class CloudFolderState {
        val lock = Mutex()
        var generation = 0L
        val pending = linkedMapOf<String, CloudFeedThreadEntity?>()
        var retryJob: Job? = null
    }

    private fun cloudFolder(uuid: String) = cloudFolders.computeIfAbsent(uuid) { CloudFolderState() }

    private fun List<Thread>.toCloudIndexEntries(uuid: String, page: Int) =
        distinctBy { it.id }.mapIndexed { index, thread ->
            CloudFeedThreadEntity(
                feedUuid = uuid,
                threadId = thread.idStr,
                title = thread.title.effectiveTitle(),
                position = (page - 1) * 1000 + index
            )
        }

    internal suspend fun updateThreadMetadata(threadId: String, title: String?, replyCount: Int) {
        cloudFeedDao.updateThreadMetadata(threadId, title, replyCount)
    }

    internal suspend fun fetchIndexedFeedPage(
        uuid: String,
        page: Int,
        verifyConfigured: Boolean = true,
        shouldCache: (List<Thread>) -> Boolean = { false }
    ): IndexedFeedPage? {
        val folder = cloudFolder(uuid)
        val generation = folder.lock.withLock {
            if (verifyConfigured && !isConfiguredCloudFolder(uuid)) return null
            folder.generation
        }
        val threads = apiService.feed(uuid, page)
        val pageJson = if (shouldCache(threads)) threadListAdapter.toJson(threads) else null
        val inserted = folder.lock.withLock {
            // A slow background fetch must not block a save or revive a just-removed item.
            if (generation == folder.generation) {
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

    suspend fun clearRemovedCloudFolder(uuid: String) {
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
        suspendRunCatching { subscriptionWatchRepository.reconcileAllSubscriptionWatches() }
    }

    fun observeCloudFeedIndex(uuids: List<String>) =
        cloudFeedDao.observeIndex(uuids).distinctUntilChanged()

    fun observeFullyIndexedCloudFolders() =
        cloudFeedDao.observeFullyIndexedFolders().distinctUntilChanged()

    suspend fun syncCloudFeedIndex(uuid: String) = withContext(Dispatchers.IO) {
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
        val pending = ArrayList<CloudFeedThreadEntity>()
        var mayRemoveMissing = true
        var page = 1
        while (true) {
            if (settingsDataStore.dataSaverEnabledFlow.first()) return@withContext

            val (threads, inserted) = if (fullScan) {
                val threads = apiService.feed(uuid, page)
                pending.addAll(threads.toCloudIndexEntries(uuid, page))
                // Group background writes so Room does not reload every folder
                // once per page; foreground saves and first-page loads still commit immediately.
                if (page % 5 == 0 || threads.isEmpty()) {
                    folder.lock.withLock {
                        if (generation != folder.generation) return@withContext
                        cloudFeedDao.indexPage(uuid, pending.distinctBy { it.threadId })
                        pending.clear()
                    }
                }
                IndexedFeedPage(threads, null)
            } else fetchIndexedFeedPage(uuid, page, verifyConfigured = false) ?: return@withContext
            if (threads.isEmpty()) {
                val state = CloudFeedSyncEntity(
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
                        suspendRunCatching { subscriptionWatchRepository.reconcileAllSubscriptionWatches() }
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

    suspend fun getCachedFeedPage(uuid: String, page: Int = 1): List<Thread> =
        withContext(Dispatchers.IO) {
            if (cloudFeedRepairMarker(context, uuid).exists()) return@withContext emptyList()
            val cached = cacheDao.getCache("feed_$uuid", page) ?: return@withContext emptyList()
            runCatching { threadListAdapter.fromJson(cached.jsonResponse) }.getOrNull().orEmpty()
        }

    fun getFeed(uuid: String, page: Int): Flow<XdResponse<List<Thread>>> = flow {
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
    val cloudFeedChanges: Flow<CloudFeedChange> = _cloudFeedChanges.asSharedFlow()

    fun addFeed(uuid: String, thread: Thread): Flow<XdResponse<String>> =
        flow { emit(writeCloudFeed(uuid, thread.idStr, thread.copy(replies = emptyList()))) }.flowOn(Dispatchers.IO)

    fun delFeed(uuid: String, tid: String): Flow<XdResponse<String>> = flow {
        val result = writeCloudFeed(uuid, tid, null)
        emit(
            if (result is XdResponse.Error && result.throwable == null && isAbsentSubscription(result.message))
                XdResponse.Success(result.message) else result
        )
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
                            subscriptionWatchRepository.upsertWatchOnSubscribe(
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
                            subscriptionWatchRepository.reconcileWatchForThread(tid, excludedCloudFolderUuid = uuid)
                        }
                    }
                    _cloudFeedChanges.emit(CloudFeedChange(uuid, tid, added))
                }
            } else if (newMarker && result is XdResponse.Error && result.throwable == null) marker.delete()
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
        folder.retryJob = scope.launch {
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

    fun isInCloudFeed(tid: String): Flow<Boolean> =
        observeCloudFolderUuids(tid).map { it.isNotEmpty() }.distinctUntilChanged()

    fun observeCloudFolderUuids(tid: String): Flow<Set<String>> =
        combine(cloudFeedDao.observeFeedUuidsFor(tid), settingsDataStore.feedFoldersFlow) { indexed, folders ->
            folders.mapNotNullTo(mutableSetOf()) { it.uuid.takeIf(indexed::contains) }
        }.distinctUntilChanged()

    fun removeCloudSubscriptions(tid: String, retryFolders: Set<String>? = null): Flow<XdResponse<CloudRemovalResult>> = flow {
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

    suspend fun getCloudFeedReplyCounts(uuid: String): Map<String, Int> =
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

    suspend fun resolveThreadForumIds(threadIds: List<String>): Map<String, Long> {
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

    fun observeCachedFeedPosts(feedUuids: List<String>): Flow<Map<String, CachePostPreview>> =
        cacheDao.observeFeedPostPreviews(feedUuids, feedUuids.map { "feed_$it" })
            .onStart { postIndexBackfiller.start() }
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
}
