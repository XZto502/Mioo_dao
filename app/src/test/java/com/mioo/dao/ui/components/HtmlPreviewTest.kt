package com.mioo.dao.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.*
import org.junit.Test

class HtmlPreviewTest {
    @Test fun compactPreviewRetainsLinkAndSpoilerRangesAfterTrimming() {
        val source = buildAnnotatedString {
            append("  \n甲\n\n\n")
            pushStringAnnotation("LINK_CLICK", "https://example.com")
            append("链接")
            pop()
            append("\n\n")
            pushStringAnnotation("SPOILER", "0")
            append("隐藏")
            pop()
            append("\n  ")
        }
        val result = prepareHtmlPreview(source, compact = true, trim = true)
        assertEquals("甲\n链接\n隐藏", result.text)
        for ((tag, expected) in listOf("LINK_CLICK" to "链接", "SPOILER" to "隐藏")) {
            val annotation = result.getStringAnnotations(tag, 0, result.length).single()
            assertEquals(expected, result.text.substring(annotation.start, annotation.end))
        }
        assertEquals(source, prepareHtmlPreview(source, compact = false, trim = false))
    }

    @Test fun singleBreakPreviewReusesTextAndEmptyPreviewStaysEmpty() {
        val source = AnnotatedString("甲\n乙")
        assertSame(source, prepareHtmlPreview(source, compact = true, trim = false))
        assertEquals("", prepareHtmlPreview(AnnotatedString(" \n\t"), true, true).text)
    }

    @Test fun htmlParseCachePrewarmSupportsConcurrentReadsAndVariants() {
        val color = androidx.compose.ui.graphics.Color(0xFF336699)
        val samples = (0 until 40).map { "line1-$it<br><br><br>line2-$it &gt;&gt;123456" }
        HtmlParseCache.prewarm(samples, color, darkTheme = false, compactBlankLines = true)
        for (i in samples.indices) {
            val parsed = HtmlParseCache.getOrParse(samples[i], color, darkTheme = false)
            assertTrue(parsed.annotated.text.contains("line1-$i"))
            val compact = HtmlParseCache.displayText(
                samples[i], color, darkTheme = false, dicePreset = null, compact = true, trim = false
            )
            assertEquals("line1-$i\nline2-$i >>123456", compact.text)
        }
    }

    @Test fun parseHtmlDetectsPlainUrlsAndMarksHasLinks() {
        val color = androidx.compose.ui.graphics.Color(0xFF336699)
        val parsed = parseHtmlToAnnotatedString(
            "看这里 https://example.com/a_(b)，还有 <a href=\"https://x.com/test\">链接</a>。",
            color
        )
        assertTrue(parsed.hasLinks)
        val links = parsed.annotated.getStringAnnotations("LINK_CLICK", 0, parsed.annotated.length)
        assertEquals(listOf("https://example.com/a_(b)", "https://x.com/test"), links.map { it.item })

        val plain = parseHtmlToAnnotatedString("没有链接的普通文本 >>123456", color)
        assertFalse(plain.hasLinks)
    }

    @Test fun parseHtmlTracksInteractiveSpansForFastPathEligibility() {
        val color = androidx.compose.ui.graphics.Color(0xFF336699)

        val plain = parseHtmlToAnnotatedString("<font color=\"#789922\">&gt;绿字</font><br>( ﾟ∀。) 普通内容", color)
        assertFalse(plain.hasLinks)
        assertFalse(plain.hasSpoilers)
        assertFalse(plain.hasInteractiveSpans)

        val quoted = parseHtmlToAnnotatedString("回复 >>No.123456", color)
        assertFalse(quoted.hasLinks)
        assertFalse(quoted.hasSpoilers)
        assertTrue(quoted.hasInteractiveSpans)

        val bareThread = HtmlParseCache.getOrParse("看下 12345678 这串", color)
        assertTrue(bareThread.hasInteractiveSpans)

        val linked = parseHtmlToAnnotatedString("参考 https://example.com/test", color)
        assertTrue(linked.hasLinks)
        assertTrue(linked.hasInteractiveSpans)

        val spoiler = parseHtmlToAnnotatedString("[h]剧透内容[/h]", color)
        assertTrue(spoiler.hasSpoilers)
        assertTrue(spoiler.hasInteractiveSpans)

        val dice = parseHtmlToAnnotatedString("测试 2[0,9]", color, dicePreset = com.mioo.dao.utils.DiceRulePreset.ANKO_HIGH_GOOD)
        assertTrue(dice.diceBadges.isNotEmpty())
        assertTrue(dice.hasInteractiveSpans)
    }

    @Test fun normalizeLaunchUrlHandlesWhitespaceAndProtocolRelative() {
        assertEquals("https://example.com/path", com.mioo.dao.utils.normalizeLaunchUrl("  https://example.com/path "))
        assertEquals("https://example.com/cdn", com.mioo.dao.utils.normalizeLaunchUrl("//example.com/cdn"))
        assertNull(com.mioo.dao.utils.normalizeLaunchUrl("   "))
    }
}
