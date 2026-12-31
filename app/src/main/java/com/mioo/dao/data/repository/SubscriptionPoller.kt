package com.mioo.dao.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.BookmarkMetadataUpdate
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchDao
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.notification.SubscriptionNotifier
import com.mioo.dao.notification.SubscriptionPollPolicy
import com.mioo.dao.notification.SubscriptionWidgetProvider
import com.mioo.dao.notification.WatchTier
import com.mioo.dao.utils.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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

/**
 * Polls watched local bookmarks and cloud-feed threads for unread reply updates.
 */
@Singleton
class SubscriptionPoller @Inject constructor(
    private val subscriptionWatchDao: SubscriptionWatchDao,
    private val historyDao: HistoryDao,
    private val cloudFeedDao: CloudFeedDao,
    private val database: AppDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val subscriptionNotifier: SubscriptionNotifier,
    private val threadFetcher: ThreadPayloadFetcher,
    private val subscriptionWatchRepository: SubscriptionWatchRepository,
    private val cloudFeedRepository: CloudFeedRepository,
    @ApplicationContext private val context: Context
) {
    suspend fun pollSubscriptionUpdatesForNotification(force: Boolean = false): SubscriptionPollResult {
        val nowMs = System.currentTimeMillis()
        val baseInterval = settingsDataStore.notificationIntervalMinutesFlow.first()
        if (!force) {
            val quietConfig = settingsDataStore.subscriptionQuietHoursConfigFlow.first()
            val cal = java.util.Calendar.getInstance()
            if (SubscriptionPollPolicy.isInQuietHours(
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
            if (SubscriptionPollPolicy.shouldSkipDuplicatePeriodicCheck(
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
        if (enabledFolders.isNotEmpty() && (force || nowMs - lastFeedSync >= SubscriptionPollPolicy.CLOUD_FEED_DISCOVERY_INTERVAL_MS)) {
            for (folder in enabledFolders.take(5)) {
                try {
                    val feedThreads = cloudFeedRepository.fetchIndexedFeedPage(folder.uuid, 1)?.threads ?: continue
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
            cloudFeedDao.getThreadFolderPairs(folders.map { it.uuid })
                .groupBy({ it.threadId }, { it.feedUuid })
                .mapValues { it.value.toSet() }
        }

        val staleIds = ArrayList<String>()
        val normalizedWatches = ArrayList<SubscriptionWatchEntity>()
        for (watch in existingWatches.values.toList()) {
            val reconciled = SubscriptionPollPolicy.reconcileWatchMembership(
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
            SubscriptionWidgetProvider.requestUpdate(context)
        }
        subscriptionWatchRepository.updateWatchedThreadIdsCache(existingWatches.keys.toSet())

        val effectiveWatches = existingWatches.values.map { watch ->
            val threadFolders = cloudFoldersByThread[watch.threadId].orEmpty()
            val effectiveMode = SubscriptionPollPolicy.resolveEffectiveNotifyMode(
                watch = watch,
                localBookmarksNotifyEnabled = localBookmarksNotifyEnabled,
                enabledCloudFolderUuids = enabledCloudFolderUuids,
                threadCloudFolderUuids = threadFolders
            )
            watch.copy(notifyMode = effectiveMode)
        }
        val candidates = if (force) {
            SubscriptionPollPolicy.selectDueWatches(
                effectiveWatches.map { it.copy(nextCheckAt = 0L) },
                nowMs
            )
        } else {
            SubscriptionPollPolicy.selectDueWatches(effectiveWatches, nowMs)
        }

        if (candidates.isEmpty()) {
            settingsDataStore.saveSubscriptionCheckStatus(nowMs, "暂无到期订阅串")
            return SubscriptionPollResult(emptyList(), 0)
        }

        val updates = ArrayList<BookmarkNewReply>()
        val updatedWatches = ArrayList<SubscriptionWatchEntity>(minOf(candidates.size, 8))
        val bookmarkMetadataUpdates = ArrayList<BookmarkMetadataUpdate>(minOf(candidates.size, 8))
        var checkedCount = 0
        var previewFetchesUsed = 0
        var hitRateLimitOrServerError = false

        suspend fun flushCandidateUpdates() {
            if (updatedWatches.isEmpty() && bookmarkMetadataUpdates.isEmpty()) return
            database.withTransaction {
                if (updatedWatches.isNotEmpty()) {
                    // A foreground read can advance while this network request is in flight.
                    // Merge its cursors before replacing the watch snapshot.
                    val mergedWatches = updatedWatches.map { polled ->
                        val current = subscriptionWatchDao.getById(polled.threadId) ?: return@map polled
                        polled.copy(
                            lastReadReplyCount = maxOf(polled.lastReadReplyCount, current.lastReadReplyCount),
                            lastNotifiedReplyCount = maxOf(polled.lastNotifiedReplyCount, current.lastNotifiedReplyCount),
                            lastKnownReplyCount = maxOf(polled.lastKnownReplyCount, current.lastKnownReplyCount),
                            lastNotifiedReplyId = maxOf(polled.lastNotifiedReplyId, current.lastNotifiedReplyId)
                        )
                    }
                    subscriptionWatchDao.upsertAll(mergedWatches)
                }
                if (bookmarkMetadataUpdates.isNotEmpty()) {
                    historyDao.updateBookmarkMetadataBatch(bookmarkMetadataUpdates)
                }
            }
            updatedWatches.clear()
            bookmarkMetadataUpdates.clear()
        }

        for ((index, watch) in candidates.withIndex()) {
            if (index > 0) {
                delay(kotlin.random.Random.nextLong(400L, 801L))
            }
            try {
                val thread = threadFetcher.fetchThread(watch.threadId, 1)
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
                val isInitialBaseline = SubscriptionPollPolicy.isInitialBaselineCheck(watch)
                val wasDormant = SubscriptionPollPolicy.classifyTier(
                    watch.lastActivityAt,
                    nowMs
                ) == WatchTier.DORMANT

                var nextReadCount = watch.lastReadReplyCount
                var nextNotifiedCount = watch.lastNotifiedReplyCount
                var nextNotifiedReplyId = watch.lastNotifiedReplyId
                val hasCountIncrease = newCount > baseline

                if (isInitialBaseline) {
                    nextReadCount = newCount
                    nextNotifiedCount = newCount
                    if (SubscriptionPollPolicy.calculateLastPage(newCount) <= 1) {
                        val newestReplyId = thread.replies.orEmpty().maxOfOrNull { it.id } ?: 0L
                        nextNotifiedReplyId = maxOf(nextNotifiedReplyId, newestReplyId)
                    }
                } else if (hasCountIncrease && watch.notifyMode != SubscriptionNotifyMode.MUTE) {
                    val lastPage = SubscriptionPollPolicy.calculateLastPage(newCount)
                    val latestReplies = if (lastPage <= 1) {
                        thread.replies.orEmpty()
                    } else if (previewFetchesUsed < SubscriptionPollPolicy.MAX_PREVIEW_FETCHES_PER_RUN ||
                        watch.notifyMode == SubscriptionNotifyMode.PO_ONLY
                    ) {
                        previewFetchesUsed++
                        suspendRunCatching { threadFetcher.fetchThread(watch.threadId, lastPage).replies.orEmpty() }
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

                    if (SubscriptionPollPolicy.shouldNotifyUpdate(
                            watch = watch,
                            newReplyCount = newCount,
                            hasNewPoReply = hasNewPoReply
                        )
                    ) {
                        val previewTarget = if (hasNewPoReply) newPoReplies.lastOrNull() else newReplies.lastOrNull()
                        val previewText = SubscriptionPollPolicy.extractPlainPreview(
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
                val tier = SubscriptionPollPolicy.classifyTier(nextActivityAt, nowMs)
                val nextDelay = SubscriptionPollPolicy.nextCheckDelayMs(tier, baseInterval)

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
                updatedWatches.add(updatedWatch)
                bookmarkMetadataUpdates.add(
                    BookmarkMetadataUpdate(
                        id = watch.threadId,
                        content = thread.content,
                        title = thread.title,
                        now = thread.now,
                        knownCount = newCount
                    )
                )
                if (updatedWatches.size >= 8) {
                    flushCandidateUpdates()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 429 || e.code() >= 500) {
                    hitRateLimitOrServerError = true
                    val (_, prevErrors) = settingsDataStore.getSubscriptionCooldownState()
                    val nextErrors = prevErrors + 1
                    val cooldownMs = SubscriptionPollPolicy.nextCooldownMs(nextErrors)
                    settingsDataStore.saveSubscriptionCooldownState(nowMs + cooldownMs, nextErrors)
                    settingsDataStore.saveSubscriptionCheckStatus(nowMs, "接口限流/异常(${e.code()})，已进入冷却")
                    break
                }
            } catch (_: Exception) {
            }
        }

        flushCandidateUpdates()

        if (!hitRateLimitOrServerError) {
            settingsDataStore.saveSubscriptionCooldownState(0L, 0)
            settingsDataStore.saveSubscriptionCheckStatus(nowMs, "检查 $checkedCount 串 · ${updates.size} 条更新")
        }
        return SubscriptionPollResult(updates, checkedCount)
    }
}
