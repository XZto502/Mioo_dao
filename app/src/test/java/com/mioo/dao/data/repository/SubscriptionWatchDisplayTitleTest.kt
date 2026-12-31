package com.mioo.dao.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionWatchDisplayTitleTest {

    @Test
    fun prefersEffectiveTitleOverContentAndExistingPlaceholder() {
        assertEquals(
            "正经标题",
            resolveWatchDisplayTitle(
                rawTitle = "正经标题",
                openingContent = "正文内容",
                existingTitle = "旧标题",
                threadId = "123"
            )
        )
    }

    @Test
    fun fallsBackToOpeningPreviewAndFiltersPlaceholders() {
        assertEquals(
            "正文第一行",
            resolveWatchDisplayTitle(
                rawTitle = "无标题",
                openingContent = "<p>正文第一行</p>",
                existingTitle = "No.123",
                threadId = "123"
            )
        )
        assertNull(
            resolveWatchDisplayTitle(
                rawTitle = "无标题",
                openingContent = "",
                existingTitle = "No.123",
                threadId = "123"
            )
        )
        assertNull(
            resolveWatchDisplayTitle(
                rawTitle = null,
                openingContent = null,
                existingTitle = "无标题串",
                threadId = "123"
            )
        )
        assertEquals(
            "保留的旧标题",
            resolveWatchDisplayTitle(
                rawTitle = null,
                openingContent = null,
                existingTitle = "保留的旧标题",
                threadId = "123"
            )
        )
    }
}
