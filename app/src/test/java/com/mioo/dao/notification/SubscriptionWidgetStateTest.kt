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
            bookmarkPreviewByThread = emptyMap(),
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
            // Local bookmark muted by folder switch (no manual override) -> hidden
            SubscriptionWatchEntity(
                threadId = "1001",
                title = "本地未覆盖",
                source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                manualOverride = false,
                lastReadReplyCount = 0,
                lastKnownReplyCount = 3
            ),
            // Cloud folder muted (no manual override) -> hidden
            SubscriptionWatchEntity(
                threadId = "1002",
                title = "云端静音夹",
                source = SubscriptionWatchSource.CLOUD_FEED,
                folderUuid = "folder-off",
                manualOverride = false,
                lastReadReplyCount = 0,
                lastKnownReplyCount = 4
            ),
            // Local bookmark with manual PO_ONLY override -> shown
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
            // Cloud enabled folder but manual MUTE -> hidden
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
            // Cloud enabled folder -> shown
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
            bookmarkPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 4
        )

        assertEquals(WidgetDisplayMode.CONTENT, snapshot.mode)
        assertEquals(2, snapshot.watchedCount)
        assertEquals(listOf("1003", "1005"), snapshot.items.map { it.threadId })
        assertTrue(snapshot.items[0].isPoOnly)
        assertFalse(snapshot.items[1].isPoOnly)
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
            bookmarkPreviewByThread = emptyMap(),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 2
        )

        assertEquals(listOf("2003", "2004"), snapshot.items.map { it.threadId })
        assertEquals("+2", snapshot.items[0].unreadBadgeText)
        assertEquals("+99+", snapshot.items[1].unreadBadgeText)
        assertEquals(3, snapshot.totalUnreadThreads)
        assertEquals(124, snapshot.totalUnreadReplies)
        assertEquals(1, snapshot.extraUnreadThreads)
        assertEquals("3 串更新", snapshot.statusBadgeText)
    }

    @Test
    fun `falls back from placeholder title to bookmark preview then thread id`() {
        val watches = listOf(
            SubscriptionWatchEntity(
                threadId = "3001",
                title = "无标题",
                lastReadReplyCount = 0,
                lastKnownReplyCount = 1,
                lastActivityAt = nowMs - 120_000L
            ),
            SubscriptionWatchEntity(
                threadId = "3002",
                title = "无标题串",
                lastReadReplyCount = 0,
                lastKnownReplyCount = 1,
                lastActivityAt = nowMs - 240_000L
            )
        )

        val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
            notificationsEnabled = true,
            watches = watches,
            localBookmarksNotifyEnabled = true,
            enabledCloudFolderUuids = emptySet(),
            cloudFoldersByThread = emptyMap(),
            bookmarkPreviewByThread = mapOf("3001" to "今天在楼下看到一只三花猫"),
            lastCheckAt = nowMs,
            nowMs = nowMs,
            maxRows = 2
        )

        assertEquals("今天在楼下看到一只三花猫", snapshot.items[0].title)
        assertEquals("No.3002", snapshot.items[1].title)
    }

    @Test
    fun `refreshing state and height mapping behave as expected`() {
        assertEquals(2, SubscriptionWidgetStateBuilder.maxRowsForMinHeightDp(110))
        assertEquals(3, SubscriptionWidgetStateBuilder.maxRowsForMinHeightDp(160))
        assertEquals(4, SubscriptionWidgetStateBuilder.maxRowsForMinHeightDp(240))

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
            bookmarkPreviewByThread = emptyMap(),
            lastCheckAt = 1_700_000_000_000L,
            nowMs = nowMs,
            isRefreshing = true,
            timeZone = TimeZone.getTimeZone("UTC")
        )

        assertEquals("检查中", refreshingSnapshot.statusBadgeText)
        assertEquals("正在检查…", refreshingSnapshot.timeText)
        assertEquals("", refreshingSnapshot.items[0].unreadBadgeText)
    }
}
