package com.mioo.dao.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.mioo.dao.utils.DiceRulePreset
import org.junit.Assert.*
import org.junit.Test

class ReadingContentTest {
    private fun post(id: String) = PostData(id = id, userId = "cookie", createdAt = "", content = "quote $id")
    private fun parse(html: String) = parseHtmlToAnnotatedString(html, Color.Blue).annotated

    @Test fun bareThreadLinksPreserveTextAndExistingAnnotations() {
        val original = parse("12345678\n<a href=\"https://example.com/87654321\">87654321</a> >>No.23456789")
        val result = original.withBareThreadLinks(Color.Red)
        assertEquals(original.text, result.text)
        val bare = result.getStringAnnotations("BARE_THREAD", 0, result.length).single()
        assertEquals("12345678", bare.item)
        assertEquals("12345678", result.text.substring(bare.start, bare.end))
        assertEquals(original.getStringAnnotations(0, original.length),
            result.getStringAnnotations(0, result.length).filter { it.tag != "BARE_THREAD" })
    }

    @Test fun ordinaryTextAndAlreadyLinkedNumbersReuseOriginalRichText() {
        listOf("普通正文\n下一行", ">>No.12345678", "<a href=\"https://example.com\">12345678</a>",
            "A12345678 123456789").forEach { html ->
            val original = parse(html)
            assertSame(original, original.withBareThreadLinks(Color.Red))
        }
    }

    @Test fun bareNumbersInsideDiceDoNotBecomeThreadLinks() {
        val original = androidx.compose.ui.text.buildAnnotatedString {
            pushStringAnnotation("DICE_CLICK", "dice")
            append("12345678")
            pop()
        }
        assertSame(original, original.withBareThreadLinks(Color.Red))
    }

    @Test fun resolvedReferencesFollowSourceOrderWithoutDuplicateLabels() {
        val blocks = ContentBlockSplitter.split(
            "<font color=\"blue\">&gt;&gt;No.22</font><br><br>正文<br>>>No.11",
            listOf(post("11"), post("22")))
        assertEquals(listOf(PostContentBlock.Quote(post("22")), PostContentBlock.Text("正文"),
            PostContentBlock.Quote(post("11"))), blocks)
    }

    @Test fun missingQuotesStayClickableAndCachedUnrelatedQuotesAreNotInserted() {
        val html = ">>No.12345<br>正文"
        assertEquals(listOf(PostContentBlock.Text(html)), ContentBlockSplitter.split(html, listOf(post("123"))))
        val annotated = parse(html)
        assertEquals("12345", annotated.getStringAnnotations("QUOTE_CLICK", 0, annotated.length).single().item)
    }

    @Test fun anchorWrappedQuotePreservesSurroundingContentAndUnresolvedReferences() {
        val blocks = ContentBlockSplitter.split(
            "before<br><a href=\"/t/22\">&gt;&gt;No.22</a><br>>>No.99<br>after", listOf(post("22")))
        assertEquals(listOf(PostContentBlock.Text("before"), PostContentBlock.Quote(post("22")),
            PostContentBlock.Text(">>No.99<br>after")), blocks)
    }

    @Test fun repeatedBreaksBecomeTwelveSpGapsWithoutMovingLinkAnnotations() {
        val annotated = parse("甲<br><br><br>乙\n\n\n<a href=\"https://example.com\">链接</a>")
            .withReadingParagraphGaps(1f)
        assertEquals("甲\n\n\n乙   链接", annotated.text)
        assertTrue(annotated.paragraphStyles.isEmpty())
        val link = annotated.getStringAnnotations("LINK_CLICK", 0, annotated.length).single()
        assertEquals("链接", annotated.text.substring(link.start, link.end))
        assertEquals(8, link.start)
    }

    @Test fun paragraphGapsRespectReadingScaleAndSingleBreaksStaySingle() {
        val annotated = parse("甲\n乙\n\n丙").withReadingParagraphGaps(1.25f)
        assertEquals("甲\n乙\n\n丙", annotated.text)
        assertTrue(annotated.paragraphStyles.isEmpty())
    }

    @Test fun singleBreakContentRetainsLinkQuoteAndStyleAnnotations() {
        val original = parse("甲\n<a href=\"https://example.com\">链接</a> >>No.22")
        val result = original.withReadingParagraphGaps(1.25f)
        assertSame(original, result)
        assertEquals("22", result.getStringAnnotations("QUOTE_CLICK", 0, result.length).single().item)
        assertEquals("https://example.com", result.getStringAnnotations("LINK_CLICK", 0, result.length).single().item)
        assertEquals(original.spanStyles, result.spanStyles)
        assertTrue(result.paragraphStyles.isEmpty())
    }

    @Test fun facesProtectSpacesAndPunctuationButOrdinaryParenthesesStayUnchanged() {
        listOf("( ﾟ∀。)", "(;´ヮ`)", "|∀ﾟ)", "( ´_ゝ`)").forEach { face ->
            val protected = protectReadingKaomoji(face)
            assertFalse(protected.contains(' '))
            assertTrue(protected.contains('\u2060'))
            assertEquals(face.replace(' ', '\u00A0'), protected.replace("\u2060", ""))
        }
        assertEquals("(hello world)", protectReadingKaomoji("(hello world)"))
        assertEquals("(这是正常说明。)", protectReadingKaomoji("(这是正常说明。)"))
    }

    @Test fun protectingFacesDoesNotInvalidateSubsequentQuoteOrDiceOffsets() {
        val parsed = parseHtmlToAnnotatedString("( ﾟ∀。) 2[0,9]<br><br>>>No.22", Color.Blue,
            dicePreset = DiceRulePreset.ANKO_HIGH_GOOD)
        val annotated = parsed.annotated.withReadingParagraphGaps(1f)
        assertEquals(1, parsed.diceBadges.size)
        val quote = annotated.getStringAnnotations("QUOTE_CLICK", 0, annotated.length).single()
        assertEquals(">>No.22", annotated.text.substring(quote.start, quote.end))
        assertEquals("22", quote.item)
        assertTrue(annotated.paragraphStyles.isEmpty())
    }
    @Test fun serverHtmlSourceNewlinesDoNotDoubleSubmittedLineBreaks() {
        assertEquals("甲\n乙", parse("甲<br />\r\n乙").text)
        assertEquals("甲\n乙", parse("甲<br>\n乙").text)
        assertEquals("甲\n\n乙", parse("甲<br>\n<br>\n乙").text)
        assertEquals("甲\n乙", parse("甲\n乙").text)
    }

    @Test fun spoilerRangesKeepRichContentAndSeparateMultipleSections() {
        val text = parse("开头 [h]秘密<br>>>No.22[/h] 中间 [H]结局[/H] 尾部")
        assertEquals("开头 秘密\n>>No.22 中间 结局 尾部", text.text)
        val spoilers = text.getStringAnnotations("SPOILER", 0, text.length)
        assertEquals(listOf("秘密\n>>No.22", "结局"), spoilers.map { text.text.substring(it.start, it.end) })
        assertEquals("22", text.getStringAnnotations("QUOTE_CLICK", 0, text.length).single().item)
        assertEquals("未闭合 [h]原文", parse("未闭合 [h]原文").text)
    }

    @Test fun resolvedQuotesInsideSpoilersAreNotExpanded() {
        val html = "[h]>>No.22[/h] 正文 >>No.11"
        val blocks = ContentBlockSplitter.split(html, listOf(post("22"), post("11")))
        assertEquals(listOf(PostContentBlock.Text("[h]>>No.22[/h] 正文"), PostContentBlock.Quote(post("11"))), blocks)
    }

    @Test fun eightDigitNumbersInsideDiceExpressionsDoNotBecomeBareThreadLinksWhenDiceBadgesDisabled() {
        val parsed = parseHtmlToAnnotatedString(
            "还有50132962[1,67676767]小时，看69869985",
            Color.Blue,
            dicePreset = null
        ).annotated.withBareThreadLinks(Color.Red)
        val bare = parsed.getStringAnnotations("BARE_THREAD", 0, parsed.length)
        assertEquals(listOf("69869985"), bare.map { it.item })
    }

    @Test fun hiddenSpoilerBlocksInnerQuotesAndLinksUntilRevealed() {
        val text = parse("[h]剧透 >>No.22 12345678 https://example.com[/h]")
            .withBareThreadLinks(Color.Red)
        val spoilers = text.getStringAnnotations("SPOILER", 0, text.length)
        val spoiler = spoilers.single()
        val quoteOffset = text.text.indexOf(">>No.22") + 2
        val bareOffset = text.text.indexOf("12345678") + 2
        val linkOffset = text.text.indexOf("https://example.com") + 3
        val plainOffset = text.text.indexOf("剧透")

        listOf(quoteOffset, bareOffset, linkOffset, plainOffset).forEach { offset ->
            assertEquals(
                HtmlTapAction.ToggleSpoiler("0"),
                resolveHtmlTapAction(text, offset, spoiler, spoilers, emptySet())
            )
        }
    }

    @Test fun revealedSpoilerAllowsInnerQuotesAndLinksWhilePlainTextStillToggles() {
        val text = parse("[h]剧透 >>No.22 12345678 https://example.com[/h]")
            .withBareThreadLinks(Color.Red)
        val spoilers = text.getStringAnnotations("SPOILER", 0, text.length)
        val spoiler = spoilers.single()
        val revealed = setOf("0")

        assertEquals(
            HtmlTapAction.Quote("22"),
            resolveHtmlTapAction(text, text.text.indexOf(">>No.22") + 2, spoiler, spoilers, revealed)
        )
        assertEquals(
            HtmlTapAction.Quote("12345678"),
            resolveHtmlTapAction(text, text.text.indexOf("12345678") + 2, spoiler, spoilers, revealed)
        )
        assertEquals(
            HtmlTapAction.Link("https://example.com"),
            resolveHtmlTapAction(text, text.text.indexOf("https://example.com") + 3, spoiler, spoilers, revealed)
        )
        assertEquals(
            HtmlTapAction.ToggleSpoiler("0"),
            resolveHtmlTapAction(text, text.text.indexOf("剧透"), spoiler, spoilers, revealed)
        )
    }

    @Test fun outsideQuoteAdjacentToHiddenSpoilerIsNotHijackedByHitSlop() {
        val text = parse(">>No.11 [h]剧透[/h]")
        val spoilers = text.getStringAnnotations("SPOILER", 0, text.length)
        val spoiler = spoilers.single()
        val quoteOffset = text.text.indexOf(">>No.11") + 2

        assertEquals(
            HtmlTapAction.Quote("11"),
            resolveHtmlTapAction(text, quoteOffset, spoiler, spoilers, emptySet())
        )
    }

    @Test fun multilineKaomojiDoNotStartWithAsciiWhitespace() {
        KAOMOJI_LIST.filter { it.contains('\n') }.forEach { kaomoji ->
            val firstChar = kaomoji.firstOrNull()
            assertFalse(
                "Multi-line kaomoji must not start with ASCII whitespace (trimmed by server): $kaomoji",
                firstChar == ' ' || firstChar == '\t'
            )
        }
    }

    @Test fun parseHtmlPreservesFirstLineIndentOnMultilineAsciiArt() {
        val multi = parse("\n      _∧＿∧_\n  /⌒  /").text
        assertEquals("      _∧＿∧_\n  /⌒  /", multi)

        val single = parse("  普通文本  ").text
        assertEquals("普通文本", single)
    }

    @Test fun sevenOrEightDigitDiceRollsRouteToQuotePopupWithoutBareThreadDuplication() {
        val text = parseHtmlToAnnotatedString(
            "占卜 61426597[60000000,69000000]",
            Color.Blue,
            dicePreset = DiceRulePreset.NEUTRAL_DEFAULT
        ).annotated.withBareThreadLinks(Color.Red)

        val dicePost = text.getStringAnnotations("DICE_POST_CLICK", 0, text.length).single()
        assertEquals("61426597", dicePost.item)
        assertTrue(text.getStringAnnotations("BARE_THREAD", 0, text.length).isEmpty())
        assertEquals(
            HtmlTapAction.Quote("61426597"),
            resolveHtmlTapAction(text, dicePost.start, null, emptyList(), emptySet())
        )
    }

    @Test fun smallDiceRollsStillOpenDiceRuleMenu() {
        val text = parseHtmlToAnnotatedString(
            "骰点 2[0,9]",
            Color.Blue,
            dicePreset = DiceRulePreset.NEUTRAL_DEFAULT
        ).annotated

        val dice = text.getStringAnnotations("DICE_CLICK", 0, text.length).single()
        assertEquals(
            HtmlTapAction.DiceRule,
            resolveHtmlTapAction(text, dice.start, null, emptyList(), emptySet())
        )
    }

    @Test fun dicePostClickInsideSpoilerRespectsRevealState() {
        val text = androidx.compose.ui.text.buildAnnotatedString {
            pushStringAnnotation("SPOILER", "0")
            pushStringAnnotation("DICE_POST_CLICK", "61426597")
            append("61426597")
            pop()
            pop()
        }

        val spoilers = text.getStringAnnotations("SPOILER", 0, text.length)
        val spoiler = spoilers.single()
        val dicePost = text.getStringAnnotations("DICE_POST_CLICK", 0, text.length).single()

        assertEquals(
            HtmlTapAction.ToggleSpoiler("0"),
            resolveHtmlTapAction(text, dicePost.start, spoiler, spoilers, emptySet())
        )
        assertEquals(
            HtmlTapAction.Quote("61426597"),
            resolveHtmlTapAction(text, dicePost.start, spoiler, spoilers, setOf("0"))
        )
    }
}
