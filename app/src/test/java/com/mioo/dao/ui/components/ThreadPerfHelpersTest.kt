package com.mioo.dao.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadPerfHelpersTest {

    @Test
    fun trimQuotePreviewHtml_stripsTrailingBreaksAndWhitespaceIdentically() {
        assertEquals("hello", trimQuotePreviewHtml("hello<br><br/> <br />&nbsp;\n"))
        assertEquals("hello", trimQuotePreviewHtml("hello<BR><BR />&NBSP;"))
        val clean = "plain text"
        assertSame(clean, trimQuotePreviewHtml(clean))
        assertEquals("", trimQuotePreviewHtml("  <br/>&nbsp; "))
    }

    @Test
    fun contentBlockSplitter_cachesByHtmlAndQuotesList() {
        val q1 = PostData(id = "123456", userId = "abc", createdAt = "2026-01-01 12:00:00", content = "hi")
        val q2 = q1.copy(content = "updated", isQuotePlaceholder = false)
        val html = ">>No.123456<br>reply body"

        val first = ContentBlockSplitter.split(html, listOf(q1))
        val second = ContentBlockSplitter.split(html, listOf(q1))
        assertSame(first, second)
        assertEquals(2, first.size)
        assertTrue(first[0] is PostContentBlock.Quote)

        val updated = ContentBlockSplitter.split(html, listOf(q2))
        assertEquals("updated", (updated[0] as PostContentBlock.Quote).quote.content)
    }

    @Test
    fun formatReadingHeaderTime_matchesFormatReadingTimePrefix() {
        val raw = "2020-01-02 03:04:05"
        val header = formatReadingHeaderTime(raw)
        assertTrue(header.startsWith(" · "))
        assertEquals(" · ${formatReadingTime(raw)}", header)
        assertSame(header, formatReadingHeaderTime(raw))
    }

    @Test
    fun normalizePostHtmlSource_fastPathsPreserveBehavior() {
        val plain = "hello world"
        assertSame(plain, normalizePostHtmlSource(plain))
        assertEquals("a\nb", normalizePostHtmlSource("a\r\nb"))
        assertEquals("a<br>b", normalizePostHtmlSource("a<br>b"))
        assertEquals("a <br>b", normalizePostHtmlSource("a\r\n<br>b"))
    }

    @Test
    fun parseHtmlToAnnotatedString_fastPathsHandlePlainAndSpoilers() {
        val linkColor = Color(0xFF0066CC)
        val plain = parseHtmlToAnnotatedString("plain text", linkColor)
        assertEquals("plain text", plain.annotated.text)
        assertFalse(plain.hasSpoilers)

        val brAndEntity = parseHtmlToAnnotatedString("a<br>&gt;b", linkColor)
        assertEquals("a\n>b", brAndEntity.annotated.text)

        val bracketSpoiler = parseHtmlToAnnotatedString("pre[h]secret[/h]post", linkColor)
        assertTrue(bracketSpoiler.hasSpoilers)
        assertEquals("presecretpost", bracketSpoiler.annotated.text)

        val spanSpoiler = parseHtmlToAnnotatedString("pre<span class=\"h\">secret</span>post", linkColor)
        assertTrue(spanSpoiler.hasSpoilers)
        assertEquals("presecretpost", spanSpoiler.annotated.text)
    }

    @Test
    fun hasReadingPostSubject_skipsDefaultsAndDetectsCustom() {
        assertFalse(hasReadingPostSubject(PostData(id = "1", userId = "u", createdAt = "", content = "", title = null, userName = null)))
        assertFalse(hasReadingPostSubject(PostData(id = "1", userId = "u", createdAt = "", content = "", title = "无标题", userName = "无名氏")))
        assertFalse(hasReadingPostSubject(PostData(id = "1", userId = "u", createdAt = "", content = "", title = " ", userName = "Anonymous")))
        assertTrue(hasReadingPostSubject(PostData(id = "1", userId = "u", createdAt = "", content = "", title = "标题", userName = "无名氏")))
        assertTrue(hasReadingPostSubject(PostData(id = "1", userId = "u", createdAt = "", content = "", title = "无标题", userName = "署名")))
    }

    @Test
    fun parseCachedIntSize_validatesFormat() {
        assertEquals(IntSize(288, 192), ListThumbImage.parseCachedIntSize("288x192"))
        assertNull(ListThumbImage.parseCachedIntSize(null))
        assertNull(ListThumbImage.parseCachedIntSize(""))
        assertNull(ListThumbImage.parseCachedIntSize("0x100"))
        assertNull(ListThumbImage.parseCachedIntSize("abc"))
    }
}
