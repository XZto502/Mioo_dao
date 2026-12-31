package com.mioo.dao.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.*
import org.junit.Test

class HtmlPreviewTest {
    @Test fun inlineReferenceKeepsOneOverflowLineWithoutLayingOutTheRest() {
        val source = buildAnnotatedString {
            pushStringAnnotation("QUOTE_CLICK", "123")
            append(">>No.123")
            pop()
            append("\n第二行\n第三行\n第四行\n")
            append("后续正文".repeat(500))
        }
        val preview = limitQuotePreviewLines(source, maxLines = 3)
        assertEquals(">>No.123\n第二行\n第三行\n第四行", preview.text)
        assertEquals("123", preview.getStringAnnotations("QUOTE_CLICK", 0, preview.length).single().item)
        val short = AnnotatedString("只有一行")
        assertSame(short, limitQuotePreviewLines(short, maxLines = 3))
    }

    @Test fun longReferencePreservesParagraphsAndFormattingAcrossBlocks() {
        val source = buildAnnotatedString {
            append("第一段".repeat(180))
            pushStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color.Red))
            append("甲\n乙")
            pop()
            append("第二段".repeat(220))
            append("\n尾段")
        }
        val blocks = referenceTextBlocks(source)
        assertEquals(3, blocks.size)
        assertEquals(source.text, blocks.joinToString("\n") { it.text })
        assertEquals(blocks[0].length - 1, blocks[0].spanStyles.single().start)
        assertEquals(1, blocks[1].spanStyles.single().end)
        val unbroken = AnnotatedString("长段落".repeat(500))
        assertEquals(listOf(unbroken), referenceTextBlocks(unbroken))
    }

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

    @Test fun htmlParseCachePrewarmBatchesEntriesAndMatchesCustomQuoteColor() {
        val webClassicQuoteColor = androidx.compose.ui.graphics.Color(0xFF608018)
        val primaryColor = androidx.compose.ui.graphics.Color(0xFF6750A4)
        val samples = (0 until 20).map { "  batched-$it<br><br><br>&gt;&gt;No.9000$it  " }
        HtmlParseCache.prewarm(
            htmlList = samples + listOf(samples.first(), "   "),
            quoteLinkColor = webClassicQuoteColor,
            darkTheme = false,
            compactBlankLines = true,
            trimOuterWhitespace = true
        )
        for (i in samples.indices) {
            val html = samples[i]
            assertTrue(HtmlParseCache.isCachedForTest(html, webClassicQuoteColor, darkTheme = false))
            assertFalse(HtmlParseCache.isCachedForTest(html, primaryColor, darkTheme = false))
            val compactTrimmed = HtmlParseCache.displayText(
                html,
                webClassicQuoteColor,
                darkTheme = false,
                dicePreset = null,
                compact = true,
                trim = true
            )
            assertEquals("batched-$i\n>>No.9000$i", compactTrimmed.text)
            val quoteSpanColor = compactTrimmed.spanStyles
                .firstOrNull { it.item.color == webClassicQuoteColor }
            assertNotNull(quoteSpanColor)
        }

        // Prewarming a variant for an already-cached base entry populates the variant cleanly.
        val existingHtml = "variant-only-unique<br><br><br>tail"
        HtmlParseCache.getOrParse(existingHtml, webClassicQuoteColor, darkTheme = true)
        HtmlParseCache.prewarm(
            htmlList = listOf(existingHtml),
            quoteLinkColor = webClassicQuoteColor,
            darkTheme = true,
            compactBlankLines = true
        )
        val variant = HtmlParseCache.displayText(
            existingHtml,
            webClassicQuoteColor,
            darkTheme = true,
            dicePreset = null,
            compact = true,
            trim = false
        )
        assertEquals("variant-only-unique\ntail", variant.text)
    }

    @Test fun prewarmThreadWindowSkipsQuotedRepliesOnlyWhenInlineQuotesEnabled() {
        val quoteColor = androidx.compose.ui.graphics.Color(0xFF608018)
        HtmlPrewarmBridge.updateTheme(quoteLinkColor = quoteColor, darkTheme = false)

        val mainEnabled = "主楼内容-skip-quoted-unique-1"
        val unquotedEnabled = ReplyDisplayItem(
            id = 101L,
            idStr = "101",
            userHash = "u1",
            postData = PostData(id = "101", userId = "u1", createdAt = "", content = "普通回复-unquoted-unique-1"),
            quoteIds = emptyList(),
            hasImage = false,
            rawContent = "普通回复-unquoted-unique-1"
        )
        val quotedEnabled = ReplyDisplayItem(
            id = 102L,
            idStr = "102",
            userHash = "u2",
            postData = PostData(id = "102", userId = "u2", createdAt = "", content = ">>No.999001<br>引用回复-quoted-unique-1"),
            quoteIds = listOf("999001"),
            hasImage = false,
            rawContent = ">>No.999001<br>引用回复-quoted-unique-1"
        )

        HtmlPrewarmBridge.prewarmThreadWindow(
            mainContent = mainEnabled,
            items = listOf(unquotedEnabled, quotedEnabled),
            anchorIndex = 0,
            dicePreset = null,
            windowSize = 10,
            quoteAutoDisplayEnabled = true
        )
        assertTrue(HtmlParseCache.isCachedForTest(mainEnabled, quoteColor, darkTheme = false))
        assertTrue(HtmlParseCache.isCachedForTest(unquotedEnabled.postData.content, quoteColor, darkTheme = false))
        assertFalse(HtmlParseCache.isCachedForTest(quotedEnabled.postData.content, quoteColor, darkTheme = false))

        val unquotedDisabled = ReplyDisplayItem(
            id = 201L,
            idStr = "201",
            userHash = "u3",
            postData = PostData(id = "201", userId = "u3", createdAt = "", content = "普通回复-unquoted-unique-2"),
            quoteIds = emptyList(),
            hasImage = false,
            rawContent = "普通回复-unquoted-unique-2"
        )
        val quotedDisabled = ReplyDisplayItem(
            id = 202L,
            idStr = "202",
            userHash = "u4",
            postData = PostData(id = "202", userId = "u4", createdAt = "", content = ">>No.999002<br>引用回复-quoted-unique-2"),
            quoteIds = listOf("999002"),
            hasImage = false,
            rawContent = ">>No.999002<br>引用回复-quoted-unique-2"
        )

        HtmlPrewarmBridge.prewarmThreadWindow(
            mainContent = null,
            items = listOf(unquotedDisabled, quotedDisabled),
            anchorIndex = 0,
            dicePreset = null,
            windowSize = 10,
            quoteAutoDisplayEnabled = false
        )
        assertTrue(HtmlParseCache.isCachedForTest(unquotedDisabled.postData.content, quoteColor, darkTheme = false))
        assertTrue(HtmlParseCache.isCachedForTest(quotedDisabled.postData.content, quoteColor, darkTheme = false))
    }
}
