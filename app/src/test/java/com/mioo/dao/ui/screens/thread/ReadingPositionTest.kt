package com.mioo.dao.ui.screens.thread

import androidx.compose.ui.text.AnnotatedString
import com.mioo.dao.ui.screens.thread.reader.NovelFloorDivider
import com.mioo.dao.ui.screens.thread.reader.NovelPage
import com.mioo.dao.ui.screens.thread.reader.PageFloorDivider
import com.mioo.dao.ui.screens.thread.reader.PageTextSlice
import com.mioo.dao.ui.screens.thread.reader.resolveStableAnchorPostId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPositionTest {

    @Test
    fun savedIndexForPostIdAndReadingLazyIndexRoundTrip() {
        val page1Replies = listOf("101", "102", "103")
        // OP on page 1
        val opSaved = savedIndexForPostId("100", mainPostId = "100", startPage = 1, replyIds = page1Replies)
        assertEquals(0, opSaved)
        assertEquals(0, readingLazyIndex(opSaved!!, hasMainPost = true))

        // Reply on page 1
        val replyPage1Saved = savedIndexForPostId("102", mainPostId = "100", startPage = 1, replyIds = page1Replies)
        assertEquals(2, replyPage1Saved)
        assertEquals(2, readingLazyIndex(replyPage1Saved!!, hasMainPost = true))

        // Reply on page 2+ (OP not shown in LazyColumn)
        val page2Replies = listOf("201", "202", "203")
        val replyPage2Saved = savedIndexForPostId("202", mainPostId = "100", startPage = 2, replyIds = page2Replies)
        assertEquals(2, replyPage2Saved)
        assertEquals(1, readingLazyIndex(replyPage2Saved!!, hasMainPost = false))

        // OP id when startPage > 1 and OP not in replyIds returns null
        assertNull(savedIndexForPostId("100", mainPostId = "100", startPage = 2, replyIds = page2Replies))
    }

    @Test
    fun savedIndexForPostIdRejectsPromoAdAndUnknownOrBlankIds() {
        val replies = listOf("9999999", "101", "102")
        assertNull(savedIndexForPostId("9999999", mainPostId = "100", startPage = 1, replyIds = replies))
        assertNull(savedIndexForPostId("9999999", mainPostId = "9999999", startPage = 1, replyIds = replies))
        assertNull(savedIndexForPostId("999", mainPostId = "100", startPage = 1, replyIds = replies))
        assertNull(savedIndexForPostId("", mainPostId = "100", startPage = 1, replyIds = replies))
        assertNull(savedIndexForPostId("   ", mainPostId = "100", startPage = 1, replyIds = replies))
        assertNull(savedIndexForPostId(null, mainPostId = "100", startPage = 1, replyIds = replies))
    }

    @Test
    fun resolveStableAnchorPostIdSkipsAdPostForNextRealItem() {
        val adDivider = PageFloorDivider(
            divider = NovelFloorDivider(
                postId = "9999999",
                floorIndex = 0,
                pageNumber = 1,
                label = "Ad",
                isPo = false
            ),
            heightPx = 30f
        )
        val adSlice = PageTextSlice(
            postId = "9999999",
            floorIndex = 0,
            pageNumber = 1,
            charOffsetInPost = 0,
            text = AnnotatedString("promo"),
            isQuoteLine = false,
            isContinuation = false,
            spaceAfterPx = 0f
        )
        val realSlice = PageTextSlice(
            postId = "555",
            floorIndex = 1,
            pageNumber = 1,
            charOffsetInPost = 0,
            text = AnnotatedString("real content"),
            isQuoteLine = false,
            isContinuation = false,
            spaceAfterPx = 0f
        )

        val pageWithAdFirst = NovelPage(
            index = 0,
            items = listOf(adDivider, adSlice, realSlice),
            anchorPostId = "9999999",
            anchorFloorIndex = 0,
            anchorCharOffset = 0,
            serverPageNumber = 1
        )
        assertEquals("555", resolveStableAnchorPostId(pageWithAdFirst, fallbackPostId = "444"))

        val pageWithOnlyAd = NovelPage(
            index = 0,
            items = listOf(adDivider, adSlice),
            anchorPostId = "9999999",
            anchorFloorIndex = 0,
            anchorCharOffset = 0,
            serverPageNumber = 1
        )
        assertEquals("444", resolveStableAnchorPostId(pageWithOnlyAd, fallbackPostId = "444"))
        assertNull(resolveStableAnchorPostId(pageWithOnlyAd, fallbackPostId = "9999999"))
        assertNull(resolveStableAnchorPostId(null, fallbackPostId = "9999999"))
        assertEquals("333", resolveStableAnchorPostId(null, fallbackPostId = "333"))
    }
}
