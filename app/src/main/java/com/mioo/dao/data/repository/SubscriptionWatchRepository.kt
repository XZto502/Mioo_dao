package com.mioo.dao.data.repository

import android.content.Context
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.ObservedWatchUpdate
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchDao
import com.mioo.dao.data.local.ThreadUpdateDao
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.notification.SubscriptionNotifier
import com.mioo.dao.notification.SubscriptionPollPolicy
import com.mioo.dao.notification.SubscriptionWidgetProvider
import com.mioo.dao.notification.WatchTier
import com.mioo.dao.utils.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

internal fun resolveWatchDisplayTitle(
    rawTitle: String?,
    openingContent: String?,
    existingTitle: String? = null,
    threadId: String? = null
): String? {
    rawTitle.effectiveTitle()?.let { return it }
    SubscriptionPollPolicy.extractPlainPreview(openingContent, maxChars = 48)?.let { return it }
    return existingTitle?.trim()?.takeUnless { candidate ->
        candidate.isBlank() ||
            candidate == "无标题" ||
            candidate == "无标题串" ||
            (threadId != null && (candidate == "No.$threadId" || candidate == "No. $threadId"))
    }
}

/**
 * Manages subscription watch records, per-thread notification modes, and passive reply-count sync.
 */
@Singleton
class SubscriptionWatchRepository @Inject constructor(
    private val subscriptionWatchDao: SubscriptionWatchDao,
    private val threadUpdateDao: ThreadUpdateDao,
    private val historyDao: HistoryDao,
    private val cloudFeedDao: CloudFeedDao,
    private val settingsDataStore: SettingsDataStore,
    private val subscriptionNotifier: SubscriptionNotifier,
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var watchedThreadIdsCache: Set<String>? = null

    internal fun updateWatchedThreadIdsCache(ids: Set<String>?) {
        watchedThreadIdsCache = ids
    }

    internal suspend fun markWatchRead(threadId: String, replyCount: Int) {
        val readCount = replyCount.coerceAtLeast(0)
        threadUpdateDao.markReadCount(threadId, readCount)
        subscriptionWatchDao.markRead(
            threadId = threadId,
            replyCount = readCount,
            latestReplyId = 0L,
            nowMs = System.currentTimeMillis()
        )
        subscriptionNotifier.cancelThreadNotification(threadId)
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    internal fun schedulePassiveWatchSync(threads: List<Thread>) {
        if (threads.isEmpty()) return
        scope.launch {
            try {
                val watched = watchedThreadIdsCache ?: subscriptionWatchDao.getAllThreadIds().toHashSet().also {
                    watchedThreadIdsCache = it
                }
                if (watched.isEmpty()) return@launch
                val matched = threads.filter { it.idStr in watched && it.replyCount != null }
                if (matched.isEmpty()) return@launch
                val nowMs = System.currentTimeMillis()
                subscriptionWatchDao.updateObservedCounts(
                    matched.map { thread ->
                        ObservedWatchUpdate(
                            threadId = thread.idStr,
                            replyCount = thread.replyCount ?: 0,
                            title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
                            poUserHash = thread.userHash,
                            nowMs = nowMs
                        )
                    }
                )
                SubscriptionWidgetProvider.requestUpdate(context)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    internal suspend fun upsertWatchOnSubscribe(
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
                nextCheckAt = nowMs + SubscriptionPollPolicy.nextCheckDelayMs(
                    WatchTier.HOT,
                    SubscriptionPollPolicy.DEFAULT_BASE_INTERVAL_MINUTES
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
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    internal suspend fun reconcileWatchForThread(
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
        val reconciled = SubscriptionPollPolicy.reconcileWatchMembership(
            watch = existing,
            isLocallyBookmarked = isLocal,
            activeCloudFolderUuids = activeCloud
        )
        if (reconciled == null) {
            subscriptionWatchDao.deleteById(threadId)
            threadUpdateDao.delete(threadId)
            watchedThreadIdsCache = null
            subscriptionNotifier.cancelThreadNotification(threadId)
        } else if (reconciled != existing) {
            subscriptionWatchDao.upsert(reconciled)
            watchedThreadIdsCache = null
        }
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    internal suspend fun reconcileAllSubscriptionWatches() {
        val watches = subscriptionWatchDao.getAll()
        if (watches.isEmpty()) return
        val localIds = historyDao.observeBookmarkIds().first().toHashSet()
        val folders = suspendRunCatching { settingsDataStore.feedFoldersFlow.first() }
            .getOrDefault(emptyList())
        val cloudFoldersByThread: Map<String, Set<String>> = if (folders.isEmpty()) {
            emptyMap()
        } else {
            cloudFeedDao.getThreadFolderPairs(folders.map { it.uuid })
                .groupBy({ it.threadId }, { it.feedUuid })
                .mapValues { it.value.toSet() }
        }
        val toDelete = ArrayList<String>()
        val toUpdate = ArrayList<SubscriptionWatchEntity>()
        for (watch in watches) {
            val reconciled = SubscriptionPollPolicy.reconcileWatchMembership(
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
            SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    fun observeThreadNotifyMode(threadId: String): Flow<Int> =
        subscriptionWatchDao.observeWatchMode(threadId).map { row ->
            if (row == null || !row.manualOverride) SubscriptionNotifyMode.FOLLOW_FOLDER else row.notifyMode
        }

    fun observeManualNotifyOverrides(): Flow<Map<String, Int>> =
        subscriptionWatchDao.observeManualOverrides().map { rows ->
            rows.associate { it.threadId to it.notifyMode }
        }

    suspend fun setThreadNotifyMode(
        threadId: String,
        mode: Int,
        title: String? = null,
        poUserHash: String = "",
        replyCount: Int = 0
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
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    suspend fun markSubscriptionNotifiedRead(threadId: String) {
        val existing = subscriptionWatchDao.getById(threadId) ?: return
        val count = existing.lastKnownReplyCount
        historyDao.markBookmarkRead(threadId, count)
        threadUpdateDao.markReadCount(threadId, count)
        subscriptionWatchDao.markRead(
            threadId = threadId,
            replyCount = count,
            latestReplyId = existing.lastNotifiedReplyId,
            nowMs = System.currentTimeMillis()
        )
        subscriptionNotifier.cancelThreadNotification(threadId)
        SubscriptionWidgetProvider.requestUpdate(context)
    }

    suspend fun clampWatchNextCheckAt(intervalMinutes: Int) {
        val clamped = intervalMinutes.coerceIn(
            SubscriptionPollPolicy.MIN_INTERVAL_MINUTES,
            SubscriptionPollPolicy.MAX_INTERVAL_MINUTES
        )
        subscriptionWatchDao.clampNextCheckAt(System.currentTimeMillis() + clamped * 60_000L)
    }
}
