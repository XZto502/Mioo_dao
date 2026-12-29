package com.mioo.dao.data.repository

import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.CloudFeedThreadEntity
import com.mioo.dao.data.local.ThreadUpdateEntity
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateMergeTest {
    private val cloud = CloudFeedThreadEntity("folder", "77", replyCount = 19)
    private val row = ThreadUpdateEntity("77", "title", knownCount = 19, readCount = 19, lastReadPostId = 119)
    private val page = Thread(id = 77, userHash = "op", replyCount = 22, replies = listOf(
        Reply(9999999, userHash = "op"), Reply(120), Reply(121, userHash = "op"),
        Reply(122), Reply(123, resto = 80, userHash = "op")
    ))

    @Test fun openingOrPrefetchingAPageNeverConsumesItsUnreadPosts() {
        val updated = row.withObservedPage(page, 2, 900)
        assertEquals(19, updated.readCount)
        assertEquals(119L, updated.lastReadPostId)
        assertEquals(22, updated.knownCount)
        assertEquals(21, updated.latestPoIndex)
        assertEquals(22, updated.poCheckedCount)
        assertEquals(900L, updated.updatedAt)
        assertEquals(updated, updated.withObservedPage(page, 2, 901))
    }

    @Test fun missingIntermediatePagesRemainDueForPoChecks() {
        val later = row.withObservedPage(page, 5, 901)
        assertEquals(19, later.poCheckedCount)
        assertTrue(later.latestPoIndex > later.readCount)
        assertEquals(later, later.withObservedPage(page.copy(id = 78), 2, 902))
    }

    @Test fun cloudBaselineAndLocalCursorSurviveOverlappingMemberships() {
        val initial = mergeMember("77", null, null, listOf(cloud), null)
        assertEquals(19, initial.readCount)
        val changed = mergeMember("77", initial, null, listOf(cloud.copy(replyCount = 23), cloud), null)
        assertEquals(19, changed.readCount)
        assertEquals(23, changed.knownCount)
        val local = BookmarkEntity("77", null, "", "", "", null, null,
            lastReadReplyCount = 20, lastKnownReplyCount = 22)
        val readElsewhere = mergeMember("77", row, local, listOf(cloud), null)
        assertEquals(20, readElsewhere.readCount)
        assertEquals(0L, readElsewhere.lastReadPostId)
    }

    @Test fun loweringMembershipCountsNeverLowersKnownOrReadState() {
        val merged = mergeMember(
            "77",
            row.copy(knownCount = 24, readCount = 21, lastReadPostId = 121),
            BookmarkEntity("77", null, "", "", "", null, null,
                lastReadReplyCount = 19, lastKnownReplyCount = 20),
            listOf(cloud.copy(replyCount = 18)),
            null
        )

        assertEquals(24, merged.knownCount)
        assertEquals(21, merged.readCount)
        assertEquals(121L, merged.lastReadPostId)
    }

}
