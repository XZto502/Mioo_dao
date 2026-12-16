package com.mioo.dao.notification

import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class SubscriptionWidgetStateTest {

    private val nowMs = 1_700_000_000_000L

    @Test
    fun `disabled notifications returns disabled mode`() {
        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = false,
            watches = listOf(
                SubscriptionWatchEntity(
                    threadId = "60000001",
                    title = "测试串",
                    lastReadReplyCount = 1,
                    lastKnownReplyCount = 5
                )
            ),
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs - 60_000L,
            nowMs = nowMs
        )

        assertEquals(WidgetDisplayMode.DISABLED, snapshot.mode)
        assertEquals("未开启", snapshot.statusBadgeText)
        assertTrue(snapshot.items.isEmpty())
    }

    @Test
    fun `respects folder switches and per-thread overrides`() {
        val watches = listOf(
            SubscriptionWatchEntity(
                threadId = "1001",
                title = "本地未覆盖",
                source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                manualOverride = false,
                lastReadReplyCount = 0,
                lastKnownReplyCount = 3
            ),
            SubscriptionWatchEntity(
                threadId = "1002",
                title = "云端静音夹",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-off",
                manualOverride = false,
                lastReadReplyCount = 0,
                lastKnownReplyCount = 4
            ),
            SubscriptionWatchEntity(
                threadId = "1003",
                title = "手动只看PO",
                source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                notifyMode = SubscriptionNotifyMode.PO_ONLY,
                manualOverride = true,
                lastReadReplyCount = 1,
                lastKnownReplyCount = 4,
                lastActivityAt = nowMs - 120_000L
            ),
            SubscriptionWatchEntity(
                threadId = "1004",
                title = "手动静音",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-on",
                notifyMode = SubscriptionNotifyMode.MUTE,
                manualOverride = true,
                lastReadReplyCount = 0,
                lastKnownReplyCount = 10
            ),
            SubscriptionWatchEntity(
                threadId = "1005",
                title = "云端开启夹",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-on",
                manualOverride = false,
                lastReadReplyCount = 5,
                lastKnownReplyCount = 5,
                lastActivityAt = nowMs - 60_000L
            )
        )

        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = false,
            enabledCloudFolderUuids = setOf("folder-on"),
            cloudFoldersByThread = mapOf("1005" to setOf("folder-on")),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 4,
            folderNameByUuid = mapOf("folder-on" to "追更夹")
        )

        assertEquals(WidgetDisplayMode.CONTENT, snapshot.mode)
        assertEquals(2, snapshot.watchedCount)
        assertEquals(listOf("1003", "1005"), snapshot.items.map { it.threadId })
        assertTrue(snapshot.items[0].isPoOnly)
        assertEquals("No.1003 · 本地收藏", snapshot.items[0].metaText)
        assertFalse(snapshot.items[1].isPoOnly)
        assertEquals("No.1005 · 追更夹", snapshot.items[1].metaText)
        assertEquals("5 回复", snapshot.items[1].rightMutedText)
    }

    @Test
    fun `sorts unread first by activity and tracks extra unread threads`() {
        val watches = listOf(
            SubscriptionWatchEntity(
                threadId = "2001",
                title = "已读最新",
                lastReadReplyCount = 10,
                lastKnownReplyCount = 10,
                lastActivityAt = nowMs - 10_000L
            ),
            SubscriptionWatchEntity(
                threadId = "2002",
                title = "未读较早",
                lastReadReplyCount = 1,
                lastKnownReplyCount = 5,
                lastActivityAt = nowMs - 600_000L
            ),
            SubscriptionWatchEntity(
                threadId = "2003",
                title = "未读最新",
                lastReadReplyCount = 1,
                lastKnownReplyCount = 3,
                lastActivityAt = nowMs - 30_000L
            ),
            SubscriptionWatchEntity(
                threadId = "2004",
                title = "未读居中",
                lastReadReplyCount = 2,
                lastKnownReplyCount = 120,
                lastActivityAt = nowMs - 120_000L
            )
        )

        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 2
        )

        assertEquals(listOf("2003", "2004"), snapshot.items.map { it.threadId })
        assertEquals("+2", snapshot.items[0].unreadBadgeText)
        assertEquals("99+", snapshot.items[1].unreadBadgeText)
        assertEquals(3, snapshot.totalUnreadThreads)
        assertEquals(124, snapshot.totalUnreadReplies)
        assertEquals(1, snapshot.extraUnreadThreads)
        assertEquals("3 串更新", snapshot.statusBadgeText)
        assertEquals("还有 1 串有新回复", snapshot.footerSummaryText)
    }

    @Test
    fun `treats legacy No id title as placeholder and avoids duplicating thread id`() {
        val watches = listOf(
            SubscriptionWatchEntity(
                threadId = "3001",
                title = "No.3001",
                lastReadReplyCount = 0,
                lastKnownReplyCount = 1,
                lastActivityAt = nowMs - 120_000L
            ),
            SubscriptionWatchEntity(
                threadId = "3002",
                title = "无标题串",
                lastReadReplyCount = 0,
                lastKnownReplyCount = 12,
                lastActivityAt = nowMs - 240_000L
            )
        )

        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = mapOf("3001" to "今天在楼下看到一只三花猫"),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 2
        )

        assertEquals("今天在楼下看到一只三花猫", snapshot.items[0].title)
        assertEquals("No.3001 · 本地收藏", snapshot.items[0].metaText)

        assertEquals("No.3002", snapshot.items[1].title)
        assertFalse(snapshot.items[1].metaText.contains("No.3002"))
        assertEquals("本地收藏 · 共 12 回复", snapshot.items[1].metaText)
    }

    @Test
    fun `scrollable snapshot preserves more than 4 threads without relative time`() {
        val watches = (1..6).map { idx ->
            SubscriptionWatchEntity(
                threadId = "500$idx",
                title = "串 $idx",
                lastReadReplyCount = 1,
                lastKnownReplyCount = 1 + idx,
                lastActivityAt = nowMs - idx * 60_000L
            )
        }
        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = SubscriptionWidgetStateBuilder.MAX_SLOTS
        )
        assertEquals(6, snapshot.items.size)
        assertEquals(0, snapshot.extraUnreadThreads)
        assertEquals("No.5001 · 本地收藏", snapshot.items.first().metaText)
    }

    @Test
    fun `synced read state hides header badge and shows calm footer`() {
        assertFalse(SubscriptionWidgetStateBuilder.shouldShowFooter(205))
        assertTrue(SubscriptionWidgetStateBuilder.shouldShowFooter(230))

        val syncedSnapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = listOf(
                SubscriptionWatchEntity(
                    threadId = "4001",
                    title = "测试",
                    lastReadReplyCount = 5,
                    lastKnownReplyCount = 5,
                    lastActivityAt = nowMs - 86_400_000L
                )
            ),
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = 1_700_000_000_000L,
            nowMs = nowMs,
            isRefreshing = false,
            timeZone = TimeZone.getTimeZone("UTC")
        )

        assertEquals("", syncedSnapshot.statusBadgeText)
        assertEquals("追踪 1 串 · 暂无新回复", syncedSnapshot.footerSummaryText)
        assertEquals("No.4001 · 本地收藏", syncedSnapshot.items[0].metaText)
        assertFalse(syncedSnapshot.items[0].metaText.contains("天前"))
        assertEquals("5 回复", syncedSnapshot.items[0].rightMutedText)
        assertEquals("", syncedSnapshot.items[0].unreadBadgeText)

        val refreshingSnapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = listOf(
                SubscriptionWatchEntity(
                    threadId = "4001",
                    title = "测试",
                    lastReadReplyCount = 5,
                    lastKnownReplyCount = 5
                )
            ),
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = 1_700_000_000_000L,
            nowMs = nowMs,
            isRefreshing = true,
            timeZone = TimeZone.getTimeZone("UTC")
        )

        assertEquals("检查中", refreshingSnapshot.statusBadgeText)
        assertEquals("正在检查…", refreshingSnapshot.timeText)
    }

    @Test
    fun `newly baselined subscription shows zero unread until new replies arrive`() {
        val baselinedWatch = SubscriptionWatchEntity(
            threadId = "5001",
            title = "新订阅的串",
            source = SubscriptionWatchSource.CLOUD_FEED,
            folderUuid = "folder-on",
            lastReadReplyCount = 88,
            lastNotifiedReplyCount = 88,
            lastKnownReplyCount = 88,
            lastActivityAt = nowMs - 60_000L,
            lastCheckedAt = nowMs - 60_000L
        )
        val initialSnapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = listOf(baselinedWatch),
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = setOf("folder-on"),
            cloudFoldersByThread = mapOf("5001" to setOf("folder-on")),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs
        )
        assertEquals(0, initialSnapshot.totalUnreadThreads)
        assertEquals("", initialSnapshot.statusBadgeText)
        assertEquals(0, initialSnapshot.items[0].unreadCount)
        assertEquals("", initialSnapshot.items[0].unreadBadgeText)

        val updatedSnapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = listOf(baselinedWatch.copy(lastKnownReplyCount = 90)),
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = setOf("folder-on"),
            cloudFoldersByThread = mapOf("5001" to setOf("folder-on")),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs
        )
        assertEquals(1, updatedSnapshot.totalUnreadThreads)
        assertEquals("1 串更新", updatedSnapshot.statusBadgeText)
        assertEquals(2, updatedSnapshot.items[0].unreadCount)
        assertEquals("+2", updatedSnapshot.items[0].unreadBadgeText)
    }

    @Test
    fun `unsubscribed local and cloud watches are excluded even with manual override or stale folder`() {
        val watches = listOf(
            SubscriptionWatchEntity(
                threadId = "6001",
                title = "已取消的云端串",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-on",
                manualOverride = true,
                notifyMode = SubscriptionNotifyMode.ALL,
                lastReadReplyCount = 1,
                lastKnownReplyCount = 5
            ),
            SubscriptionWatchEntity(
                threadId = "6002",
                title = "已取消的本地串",
                source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                manualOverride = true,
                notifyMode = SubscriptionNotifyMode.PO_ONLY,
                lastReadReplyCount = 1,
                lastKnownReplyCount = 5
            ),
            SubscriptionWatchEntity(
                threadId = "6003",
                title = "仍在订阅的串",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-on",
                lastReadReplyCount = 2,
                lastKnownReplyCount = 4
            )
        )

        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = setOf("folder-on"),
            cloudFoldersByThread = mapOf("6003" to setOf("folder-on")),
            contentPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            localBookmarkIds = emptySet()
        )

        assertEquals(WidgetDisplayMode.CONTENT, snapshot.mode)
        assertEquals(1, snapshot.watchedCount)
        assertEquals(listOf("6003"), snapshot.items.map { it.threadId })
    }

    @Test
    fun `shouldScrollWidgetToTop triggers on explicit refresh or increased unread counts`() {
        val emptyCounts = emptyMap<String, Int>()
        val initialCounts = mapOf("7001" to 2)
        val increasedCounts = mapOf("7001" to 3)
        val newThreadCounts = mapOf("7001" to 2, "7002" to 1)
        val decreasedCounts = mapOf("7001" to 1)

        assertTrue(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = true,
                previousUnreadCounts = null,
                currentUnreadCounts = emptyCounts
            )
        )
        assertTrue(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = true,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = initialCounts
            )
        )
        assertFalse(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = null,
                currentUnreadCounts = initialCounts
            )
        )
        assertFalse(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = initialCounts
            )
        )
        assertTrue(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = increasedCounts
            )
        )
        assertTrue(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = newThreadCounts
            )
        )
        assertFalse(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = decreasedCounts
            )
        )
        assertFalse(
            SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                explicitScrollToTop = false,
                previousUnreadCounts = initialCounts,
                currentUnreadCounts = emptyCounts
            )
        )
    }

    @Test
    fun `shouldShowTimestamp hides timestamp on narrow widget widths`() {
        assertFalse(SubscriptionWidgetStateBuilder.shouldShowTimestamp(180))
        assertFalse(SubscriptionWidgetStateBuilder.shouldShowTimestamp(239))
        assertTrue(SubscriptionWidgetStateBuilder.shouldShowTimestamp(240))
        assertTrue(SubscriptionWidgetStateBuilder.shouldShowTimestamp(320))
    }

    @Test
    fun `resolveRefreshDecision handles disabled offline throttled and poll states`() {
        assertEquals(
            WidgetRefreshDecision.None,
            SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                triggerCheck = false,
                notificationsEnabled = true,
                isNetworkConnected = true,
                lastRefreshElapsedMs = 0L,
                nowElapsedMs = 10_000L,
                throttleMs = 10_000L
            )
        )
        assertEquals(
            WidgetRefreshDecision.Disabled,
            SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                triggerCheck = true,
                notificationsEnabled = false,
                isNetworkConnected = true,
                lastRefreshElapsedMs = 0L,
                nowElapsedMs = 10_000L,
                throttleMs = 10_000L
            )
        )
        assertEquals(
            WidgetRefreshDecision.Offline,
            SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                triggerCheck = true,
                notificationsEnabled = true,
                isNetworkConnected = false,
                lastRefreshElapsedMs = 0L,
                nowElapsedMs = 10_000L,
                throttleMs = 10_000L
            )
        )
        assertEquals(
            WidgetRefreshDecision.Throttled,
            SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                triggerCheck = true,
                notificationsEnabled = true,
                isNetworkConnected = true,
                lastRefreshElapsedMs = 5_000L,
                nowElapsedMs = 10_000L,
                throttleMs = 10_000L
            )
        )
        assertEquals(
            WidgetRefreshDecision.StartPoll,
            SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                triggerCheck = true,
                notificationsEnabled = true,
                isNetworkConnected = true,
                lastRefreshElapsedMs = 0L,
                nowElapsedMs = 10_000L,
                throttleMs = 10_000L
            )
        )
    }

    @Test
    fun `stableItemId uses numeric threadId and falls back to hashCode`() {
        assertEquals(69913441L, SubscriptionWidgetStateBuilder.stableItemId("69913441"))
        assertEquals("abc-1".hashCode().toLong(), SubscriptionWidgetStateBuilder.stableItemId("abc-1"))
    }
}
