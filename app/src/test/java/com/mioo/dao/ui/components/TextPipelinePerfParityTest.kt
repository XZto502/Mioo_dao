package com.mioo.dao.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDateTime

class TextPipelinePerfParityTest {

    private val refOpticalBoundary =
        Regex("""(?<=[\p{IsHan}])(?=[A-Za-z0-9])|(?<=[A-Za-z0-9])(?=[\p{IsHan}])""")
    private val refOpticalProtected = Regex(
        """(?:https?://|ftp://|www\.)[^\s<>]+|(?:>>|No\.)\d+|\([^()\n]{1,64}\)|\|[^|\n]{1,32}\)""",
        RegexOption.IGNORE_CASE
    )
    private val refKaomojiPattern = Regex("""\([^()\n]{1,32}\)|\|[^|\n]{1,16}\)""")
    private val refKaomojiFaceMarks = Regex("[ﾟ∀。´ヮゝωДдಠ益ಥ╥≧≦]")
    private val refKaomojiProse = Regex("[\u3400-\u9fffA-Za-z0-9]")

    private fun referenceOpticalSpacing(text: String): String = buildString(text.length) {
        var cursor = 0
        for (match in refOpticalProtected.findAll(text)) {
            append(text.substring(cursor, match.range.first).replace(refOpticalBoundary, "\u2009"))
            append(match.value)
            cursor = match.range.last + 1
        }
        append(text.substring(cursor).replace(refOpticalBoundary, "\u2009"))
    }

    private fun referenceProtectKaomoji(text: String): String = refKaomojiPattern.replace(text) { match ->
        val value = match.value
        if (refKaomojiFaceMarks.containsMatchIn(value) && !refKaomojiProse.containsMatchIn(value)) {
            value.replace(' ', '\u00A0').codePoints().toArray()
                .joinToString("\u2060") { String(Character.toChars(it)) }
        } else {
            value
        }
    }

    private fun post(id: String) =
        PostData(id = id, userId = "cookie", createdAt = "", content = "quote $id")

    @Test
    fun readingOpticalSpacingMatchesReferenceRegexesAcrossEdgeCases() {
        val cases = listOf(
            "",
            "a",
            "你好世界",
            "hello world 123",
            "测试：123",
            "测试abc123中文",
            "123测试456",
            "看https://a.com看",
            "中文http://",
            "看ftp://files.example/a1看",
            "看www.example.com/x看",
            "看https://a\u000B中文1",
            "看https://a\u000C中文1",
            "看>>123看",
            "看No.456看",
            "看no.789看",
            "中文No.a1",
            "中文>123",
            "看( ﾟ∀。)a",
            "看|∀ﾟ)a",
            "|a)b)看",
            "|a|b)看",
            "|a\n中文1)",
            "|)a)看",
            "((中文1))",
            "中文(${"a".repeat(64)})中文",
            "中文(${"a".repeat(65)})中文",
            "中文|${"a".repeat(32)})中文",
            "中文|${"a".repeat(33)})中文",
            "看|)中文1",
            "看()中文1",
            "a\uD840\uDC00",
            "看(\uD840\uDC00a)看"
        )
        for (input in cases) {
            assertEquals("Mismatch for input=<$input>", referenceOpticalSpacing(input), withReadingOpticalSpacing(input))
        }
        // JDK regex lookbehind `(?<=[\p{IsHan}])` mishandles supplementary surrogate-pair code points (U+20000).
        assertEquals("\uD840\uDC00\u2009a", withReadingOpticalSpacing("\uD840\uDC00a"))
        assertEquals("a\u2009\uD840\uDC00", withReadingOpticalSpacing("a\uD840\uDC00"))
    }

    @Test
    fun readingOpticalSpacingReturnsSameInstanceWhenUnchanged() {
        val noBoundary = listOf("", "a", "纯中文标点！", "plain ASCII 123", "测试：123", "看https://a.com看", "看(中文1)看")
        for (input in noBoundary) {
            assertSame("Expected same reference for <$input>", input, withReadingOpticalSpacing(input))
        }
    }

    @Test
    fun protectReadingKaomojiPreservesSurrogatePairsAndFastPathsPlainText() {
        val plain = listOf("", "纯中文文本", "plain (text", "pipe | without close", "close ) only")
        for (input in plain) {
            assertSame("Expected same reference for <$input>", input, protectReadingKaomoji(input))
        }

        val surrogateFace = "前( ﾟ∀\uD83D\uDE00)后"
        val expected = referenceProtectKaomoji(surrogateFace)
        assertEquals(expected, protectReadingKaomoji(surrogateFace))
        assertEquals(
            "前(\u2060\u00A0\u2060ﾟ\u2060∀\u2060\uD83D\uDE00\u2060)后",
            protectReadingKaomoji(surrogateFace)
        )

        val prose = listOf("(abc)", "(中文)", "(这是正常说明。)")
        for (input in prose) {
            assertEquals(referenceProtectKaomoji(input), protectReadingKaomoji(input))
        }
    }

    @Test
    fun normalizePostHtmlSourceMatchesTagDetectionEdgeCases() {
        assertEquals("a<>\nb", normalizePostHtmlSource("a<>\r\nb"))
        assertEquals("<> >\nline", normalizePostHtmlSource("<> >\r\nline"))
        assertEquals("<><>\nline", normalizePostHtmlSource("<><>\r\nline"))
        assertEquals("<><br> line", normalizePostHtmlSource("<><br>\r\nline"))
        assertEquals("<a<> line", normalizePostHtmlSource("<a<>\r\nline"))
        assertEquals("a\nb", normalizePostHtmlSource("a\r\nb"))
        assertEquals("<b>a b</b>", normalizePostHtmlSource("<b>a\r\nb</b>"))
    }

    @Test
    fun htmlHelpersShortCircuitWhenPatternsCannotMatch() {
        val shortDigits = AnnotatedString("1234567 1234567")
        assertSame(shortDigits, shortDigits.withBareThreadLinks(Color.Red))

        val singleLine = AnnotatedString("没有换行符的正文")
        assertSame(singleLine, prepareHtmlPreview(singleLine, compact = true, trim = false))
    }

    @Test
    fun contentBlockSplitterFastPathsAndExclusionsMatchExpectedBehavior() {
        assertEquals(emptyList<String>(), ContentBlockSplitter.quoteIds("普通文本 1234567"))
        assertEquals(
            listOf(PostContentBlock.Text("普通文本 1234567")),
            ContentBlockSplitter.split("普通文本 1234567", listOf(post("1234567")))
        )
        assertEquals(emptyList<String>(), ContentBlockSplitter.quoteIds("a >> b"))

        // Bare 8-digit exclusions: anchor, URL, spoilers, dice roll.
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("""<a href="/t/12345678">12345678</a>""")
        )
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("https://example.com/12345678")
        )
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("[h]12345678[/h]")
        )
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("""<span class="h-hidden-text">12345678</span>""")
        )
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("还有50132962[1,67676767]小时")
        )
        assertEquals(
            emptyList<String>(),
            ContentBlockSplitter.quoteIds("[h]>>123[/h]")
        )

        // Entity-escaped quote and valid bare 8-digit reference.
        assertEquals(listOf("123"), ContentBlockSplitter.quoteIds("前&gt;&gt;No.123后"))
        assertEquals(
            listOf(PostContentBlock.Text("前"), PostContentBlock.Quote(post("123")), PostContentBlock.Text("后")),
            ContentBlockSplitter.split("前&gt;&gt;No.123后", listOf(post("123")))
        )
        assertEquals(listOf("12345678"), ContentBlockSplitter.quoteIds("看 12345678 吧"))
        assertEquals(
            listOf(PostContentBlock.Text("看"), PostContentBlock.Quote(post("12345678")), PostContentBlock.Text("吧")),
            ContentBlockSplitter.split("看 12345678 吧", listOf(post("12345678")))
        )
    }

    @Test
    fun formatReadingTimeCoversFastPathFallbackAndValidationCases() {
        val now = LocalDateTime.of(2026, 11, 20, 14, 30, 0)

        assertEquals("今天 14:15:22", formatReadingTime("2026-11-20(五)14:15:22", now))
        assertEquals("今天 14:15:22", formatReadingTime("2026-11-20（五）14:15:22", now))
        assertEquals("今天 14:15:22", formatReadingTime("2026-11-20 14:15:22", now))
        assertEquals("今天 14:15:22", formatReadingTime("2026-11-20T14:15:22", now))
        assertEquals("今天 14:15:00", formatReadingTime("2026-11-20(五)14:15", now))
        assertEquals("01-05 09:05", formatReadingTime("2026-1-5 9:05", now))

        // Leap year & calendar bounds
        assertEquals("24-02-29 12:00", formatReadingTime("2024-02-29(四)12:00:00", now))
        assertEquals("2026-02-29(日)12:00:00", formatReadingTime("2026-02-29(日)12:00:00", now))
        assertEquals("2026-04-31 12:00:00", formatReadingTime("2026-04-31 12:00:00", now))
        assertEquals("2026-13-01 12:00:00", formatReadingTime("2026-13-01 12:00:00", now))
        assertEquals("2026-11-20 24:00:00", formatReadingTime("2026-11-20 24:00:00", now))
        assertEquals("2026-11-20 12:60:00", formatReadingTime("2026-11-20 12:60:00", now))
        assertEquals("2026-11-20 12:00:60", formatReadingTime("2026-11-20 12:00:60", now))

        // Delimiter-less regex fallback
        assertEquals("01-01 02:00", formatReadingTime("2026-1-12:00", now))

        // Malformed & short strings
        assertEquals("", formatReadingTime("", now))
        assertEquals("abc", formatReadingTime("abc", now))
        assertEquals("2026-1-1", formatReadingTime("2026-1-1", now))
        assertEquals("2026-11-20(五14:15:22", formatReadingTime("2026-11-20(五14:15:22", now))
        assertEquals("2026-11-20 14:15:22!", formatReadingTime("2026-11-20 14:15:22!", now))

        // Cached entry still reflects caller-supplied `now`
        val nextDay = LocalDateTime.of(2026, 11, 21, 8, 0, 0)
        assertEquals("昨天 14:15:22", formatReadingTime("2026-11-20(五)14:15:22", nextDay))
    }
}
