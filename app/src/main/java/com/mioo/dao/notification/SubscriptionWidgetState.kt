package com.mioo.dao.notification

import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class WidgetDisplayMode {
    DISABLED,
    EMPTY,
    CONTENT
}

enum class WidgetRefreshDecision {
    None,
    StartPoll,
    Disabled,
    Offline,
    Throttled
}

data class SubscriptionWidgetItem(
    val threadId: String,
    val title: String,
    val metaText: String,
    val unreadCount: Int,
    val unreadBadgeText: String,
    val replyCount: Int,
    val rightMutedText: String,
    val isPoOnly: Boolean,
    val lastActivityAt: Long
)

data class SubscriptionWidgetSnapshot(
    val mode: WidgetDisplayMode,
    val items: List<SubscriptionWidgetItem>,
    val totalUnreadThreads: Int,
    val totalUnreadReplies: Int,
    val extraUnreadThreads: Int,
    val watchedCount: Int,
    val lastCheckAt: Long,
    val isRefreshing: Boolean,
    val statusBadgeText: String,
    val timeText: String,
    val footerSummaryText: String
)

object SubscriptionWidgetStateBuilder {
    const val MAX_SLOTS = 20

    private val PLACEHOLDER_TITLES = setOf("无标题", "无标题串")

    fun shouldShowFooter(effectiveHeightDp: Int): Boolean = effectiveHeightDp >= 220

    fun shouldShowTimestamp(effectiveWidthDp: Int): Boolean = effectiveWidthDp >= 240

    fun formatUnreadBadge(unreadCount: Int): String = when {
        unreadCount <= 0 -> ""
        unreadCount > 99 -> "99+"
        else -> "+$unreadCount"
    }

    private fun isPlaceholderTitle(raw: String?, threadId: String): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        if (trimmed in PLACEHOLDER_TITLES) return true
        return trimmed == "No.$threadId" || trimmed == "No. $threadId"
    }

    fun buildSnapshot(
        notificationsEnabled: Boolean,
        watches: List<SubscriptionWatchEntity>,
        localBookmarksNotifyEnabled: Boolean,
        enabledCloudFolderUuids: Set<String>,
        cloudFoldersByThread: Map<String, Set<String>>,
        contentPreviewByThread: Map<String, String>,
        lastCheckAt: Long,
        nowMs: Long,
        maxRows: Int = 2,
        isRefreshing: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault(),
        folderNameByUuid: Map<String, String> = emptyMap(),
        localBookmarkIds: Set<String>? = null
    ): SubscriptionWidgetSnapshot {
        val formattedTime = when {
            isRefreshing -> "正在检查…"
            lastCheckAt > 0L -> SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                this.timeZone = timeZone
            }.format(Date(lastCheckAt))
            else -> "待检查"
        }

        if (!notificationsEnabled) {
            return SubscriptionWidgetSnapshot(
                mode = WidgetDisplayMode.DISABLED,
                items = emptyList(),
                totalUnreadThreads = 0,
                totalUnreadReplies = 0,
                extraUnreadThreads = 0,
                watchedCount = 0,
                lastCheckAt = lastCheckAt,
                isRefreshing = isRefreshing,
                statusBadgeText = "未开启",
                timeText = formattedTime,
                footerSummaryText = ""
            )
        }

        val activeEntries = watches.mapNotNull { rawWatch ->
            val currentCloudFolders = cloudFoldersByThread[rawWatch.threadId].orEmpty()
            val watch = if (localBookmarkIds != null) {
                SubscriptionPollPolicy.reconcileWatchMembership(
                    watch = rawWatch,
                    isLocallyBookmarked = rawWatch.threadId in localBookmarkIds,
                    activeCloudFolderUuids = currentCloudFolders
                ) ?: return@mapNotNull null
            } else {
                rawWatch
            }
            val threadFolders = if (localBookmarkIds != null) {
                currentCloudFolders
            } else {
                buildSet {
                    watch.folderUuid?.let(::add)
                    currentCloudFolders.let(::addAll)
                }
            }
            val effectiveMode = SubscriptionPollPolicy.resolveEffectiveNotifyMode(
                watch = watch,
                localBookmarksNotifyEnabled = localBookmarksNotifyEnabled,
                enabledCloudFolderUuids = enabledCloudFolderUuids,
                threadCloudFolderUuids = threadFolders
            )
            if (effectiveMode == SubscriptionNotifyMode.MUTE) {
                null
            } else {
                watch to effectiveMode
            }
        }

        if (activeEntries.isEmpty()) {
            return SubscriptionWidgetSnapshot(
                mode = WidgetDisplayMode.EMPTY,
                items = emptyList(),
                totalUnreadThreads = 0,
                totalUnreadReplies = 0,
                extraUnreadThreads = 0,
                watchedCount = 0,
                lastCheckAt = lastCheckAt,
                isRefreshing = isRefreshing,
                statusBadgeText = if (isRefreshing) "检查中" else "待配置",
                timeText = formattedTime,
                footerSummaryText = ""
            )
        }

        val mapped = activeEntries.map { (watch, effectiveMode) ->
            val unreadCount = (watch.lastKnownReplyCount - watch.lastReadReplyCount).coerceAtLeast(0)
            val rawTitle = watch.title?.trim()
            val fallbackIdTitle = "No.${watch.threadId}"
            val resolvedTitle = when {
                rawTitle != null && !isPlaceholderTitle(rawTitle, watch.threadId) -> rawTitle
                else -> contentPreviewByThread[watch.threadId]?.takeIf { it.isNotBlank() } ?: fallbackIdTitle
            }
            val isIdFallbackTitle = resolvedTitle == fallbackIdTitle
            val replyCount = watch.lastKnownReplyCount.coerceAtLeast(0)
            val threadFolders = if (localBookmarkIds != null) {
                cloudFoldersByThread[watch.threadId].orEmpty()
            } else {
                buildSet {
                    watch.folderUuid?.let(::add)
                    cloudFoldersByThread[watch.threadId]?.let(::addAll)
                }
            }
            val cloudFolderName = threadFolders.firstOrNull { it in enabledCloudFolderUuids }
                ?.let { folderNameByUuid[it]?.takeIf { name -> name.isNotBlank() } }
                ?: threadFolders.firstNotNullOfOrNull { folderNameByUuid[it]?.takeIf { name -> name.isNotBlank() } }
            val sourceLabel = when {
                cloudFolderName != null -> cloudFolderName
                watch.source == SubscriptionWatchSource.LOCAL_BOOKMARK ||
                    watch.source == SubscriptionWatchSource.BOTH -> "本地收藏"
                watch.source == SubscriptionWatchSource.CLOUD_FEED -> "云端收藏"
                else -> "订阅追踪"
            }
            val metaText = if (isIdFallbackTitle) {
                if (unreadCount > 0 && replyCount > 0) {
                    "$sourceLabel · 共 $replyCount 回复"
                } else {
                    sourceLabel
                }
            } else {
                "$fallbackIdTitle · $sourceLabel"
            }
            val rightMutedText = if (replyCount > 0) "$replyCount 回复" else "已读"
            SubscriptionWidgetItem(
                threadId = watch.threadId,
                title = resolvedTitle,
                metaText = metaText,
                unreadCount = unreadCount,
                unreadBadgeText = formatUnreadBadge(unreadCount),
                replyCount = replyCount,
                rightMutedText = rightMutedText,
                isPoOnly = effectiveMode == SubscriptionNotifyMode.PO_ONLY,
                lastActivityAt = watch.lastActivityAt
            )
        }

        val sorted = mapped.sortedWith(
            compareByDescending<SubscriptionWidgetItem> { it.unreadCount > 0 }
                .thenByDescending { it.lastActivityAt }
                .thenByDescending { it.unreadCount }
                .thenByDescending { it.threadId }
        )

        val visibleItems = sorted.take(maxRows.coerceIn(1, MAX_SLOTS))
        val totalUnreadThreads = sorted.count { it.unreadCount > 0 }
        val totalUnreadReplies = sorted.sumOf { it.unreadCount }
        val visibleUnreadThreads = visibleItems.count { it.unreadCount > 0 }
        val extraUnreadThreads = (totalUnreadThreads - visibleUnreadThreads).coerceAtLeast(0)

        val statusBadgeText = when {
            isRefreshing -> "检查中"
            totalUnreadThreads > 0 -> "$totalUnreadThreads 串更新"
            else -> ""
        }

        val footerSummaryText = when {
            extraUnreadThreads > 0 -> "还有 $extraUnreadThreads 串有新回复"
            totalUnreadThreads > 0 -> "追踪 ${activeEntries.size} 串 · 共 $totalUnreadReplies 条未读"
            else -> "追踪 ${activeEntries.size} 串 · 暂无新回复"
        }

        return SubscriptionWidgetSnapshot(
            mode = WidgetDisplayMode.CONTENT,
            items = visibleItems,
            totalUnreadThreads = totalUnreadThreads,
            totalUnreadReplies = totalUnreadReplies,
            extraUnreadThreads = extraUnreadThreads,
            watchedCount = activeEntries.size,
            lastCheckAt = lastCheckAt,
            isRefreshing = isRefreshing,
            statusBadgeText = statusBadgeText,
            timeText = formattedTime,
            footerSummaryText = footerSummaryText
        )
    }

    fun extractUnreadCounts(snapshot: SubscriptionWidgetSnapshot): Map<String, Int> =
        snapshot.items.asSequence()
            .filter { it.unreadCount > 0 }
            .associate { it.threadId to it.unreadCount }

    fun hasNewUnreadContent(
        previousUnreadCounts: Map<String, Int>?,
        currentUnreadCounts: Map<String, Int>
    ): Boolean {
        if (previousUnreadCounts == null) return false
        return currentUnreadCounts.any { (threadId, count) ->
            count > (previousUnreadCounts[threadId] ?: 0)
        }
    }

    fun shouldScrollWidgetToTop(
        explicitScrollToTop: Boolean,
        previousUnreadCounts: Map<String, Int>?,
        currentUnreadCounts: Map<String, Int>
    ): Boolean = explicitScrollToTop || hasNewUnreadContent(previousUnreadCounts, currentUnreadCounts)

    fun resolveRefreshDecision(
        triggerCheck: Boolean,
        notificationsEnabled: Boolean,
        isNetworkConnected: Boolean,
        lastRefreshElapsedMs: Long,
        nowElapsedMs: Long,
        throttleMs: Long
    ): WidgetRefreshDecision {
        if (!triggerCheck) return WidgetRefreshDecision.None
        if (!notificationsEnabled) return WidgetRefreshDecision.Disabled
        if (!isNetworkConnected) return WidgetRefreshDecision.Offline
        if (lastRefreshElapsedMs != 0L && nowElapsedMs - lastRefreshElapsedMs < throttleMs) {
            return WidgetRefreshDecision.Throttled
        }
        return WidgetRefreshDecision.StartPoll
    }

    fun stableItemId(threadId: String): Long =
        threadId.toLongOrNull() ?: threadId.hashCode().toLong()
}
