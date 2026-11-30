package com.mioo.dao.notification

import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class WidgetDisplayMode {
    DISABLED,
    EMPTY,
    CONTENT
}

data class SubscriptionWidgetItem(
    val threadId: String,
    val title: String,
    val metaText: String,
    val unreadCount: Int,
    val unreadBadgeText: String,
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
    val timeText: String
)

object SubscriptionWidgetStateBuilder {
    const val MAX_SLOTS = 4

    private val PLACEHOLDER_TITLES = setOf("无标题", "无标题串")

    fun maxRowsForMinHeightDp(minHeightDp: Int): Int = when {
        minHeightDp >= 230 -> 4
        minHeightDp >= 150 -> 3
        else -> 2
    }

    fun formatUnreadBadge(unreadCount: Int): String = when {
        unreadCount <= 0 -> ""
        unreadCount > 99 -> "+99+"
        else -> "+$unreadCount"
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long): String {
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        return when {
            diff < 60_000L -> "刚刚"
            diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
            diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
            diff < 30L * 86_400_000L -> "${diff / 86_400_000L} 天前"
            else -> "30 天前+"
        }
    }

    fun buildSnapshot(
        notificationsEnabled: Boolean,
        watches: List<SubscriptionWatchEntity>,
        localBookmarksNotifyEnabled: Boolean,
        enabledCloudFolderUuids: Set<String>,
        cloudFoldersByThread: Map<String, Set<String>>,
        bookmarkPreviewByThread: Map<String, String>,
        lastCheckAt: Long,
        nowMs: Long,
        maxRows: Int = 2,
        isRefreshing: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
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
                timeText = formattedTime
            )
        }

        val activeEntries = watches.mapNotNull { watch ->
            val threadFolders = buildSet {
                watch.folderUuid?.let(::add)
                cloudFoldersByThread[watch.threadId]?.let(::addAll)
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
                timeText = formattedTime
            )
        }

        val mapped = activeEntries.map { (watch, effectiveMode) ->
            val unreadCount = (watch.lastKnownReplyCount - watch.lastReadReplyCount).coerceAtLeast(0)
            val rawTitle = watch.title?.trim()
            val resolvedTitle = when {
                !rawTitle.isNullOrBlank() && rawTitle !in PLACEHOLDER_TITLES -> rawTitle
                else -> bookmarkPreviewByThread[watch.threadId]?.takeIf { it.isNotBlank() } ?: "No.${watch.threadId}"
            }
            val metaSuffix = when {
                watch.lastActivityAt > 0L -> " · ${formatRelativeTime(watch.lastActivityAt, nowMs)}"
                watch.lastKnownReplyCount > 0 -> " · 共 ${watch.lastKnownReplyCount} 回复"
                else -> ""
            }
            SubscriptionWidgetItem(
                threadId = watch.threadId,
                title = resolvedTitle,
                metaText = "No.${watch.threadId}$metaSuffix",
                unreadCount = unreadCount,
                unreadBadgeText = formatUnreadBadge(unreadCount),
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
            else -> "已同步"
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
            timeText = formattedTime
        )
    }
}
