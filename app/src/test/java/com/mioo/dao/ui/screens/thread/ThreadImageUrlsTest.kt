package com.mioo.dao.ui.screens.thread

import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.ReplyDisplayItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadImageUrlsTest {
    @Test fun lazyLookupMatchesOffsetsAndReadsOnlyTheRequestedRow() {
        var lookups = 0
        val header = PostData("1", userId = "", createdAt = "", content = "", imageUrl = "header")
        val rows = object : AbstractList<ReplyDisplayItem>() {
            override val size = 10_000
            override fun get(index: Int): ReplyDisplayItem {
                lookups++
                return ReplyDisplayItem(index.toLong(), "$index", "", header.copy(imageUrl = "url$index"), emptyList(), true, "")
            }
        }
        val first = ThreadImageUrls(header, rows, false)
        assertEquals(10_001, first.size)
        assertEquals("header", first[0])
        assertEquals("url9999", first[10_000])
        assertEquals("url0", ThreadImageUrls(null, rows, false)[0])
        val earlier = ThreadImageUrls(null, rows, true)
        assertEquals(null, earlier[0])
        assertEquals("url0", earlier[1])
        assertEquals(3, lookups)
    }
}
