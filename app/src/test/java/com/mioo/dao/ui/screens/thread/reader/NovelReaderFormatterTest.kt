package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.parseHtmlToAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelReaderFormatterTest {

    @Test
    fun shouldIndentNovelParagraphHandlesProseAndExclusions() {
        assertTrue(shouldIndentNovelParagraph("他推开了那扇吱呀作响的木门。"))
        assertTrue(shouldIndentNovelParagraph("“你终于来了。”"))
        assertTrue(shouldIndentNovelParagraph("「早上好，博格。」"))

        assertFalse(shouldIndentNovelParagraph(""))
        assertFalse(shouldIndentNovelParagraph("   \t "))
        assertFalse(shouldIndentNovelParagraph("\u3000\u3000已经缩进的正文"))
        assertFalse(shouldIndentNovelParagraph("  双空格开头"))
        assertFalse(shouldIndentNovelParagraph("\u00A0\u00A0不换行空格开头"))
        assertFalse(shouldIndentNovelParagraph(">绿字引用"))
        assertFalse(shouldIndentNovelParagraph(">>No.123456"))
        assertFalse(shouldIndentNovelParagraph("[1,100] 判定"))
        assertFalse(shouldIndentNovelParagraph("【系统提示】"))
        assertFalse(shouldIndentNovelParagraph("- 列表第一项"))
        assertFalse(shouldIndentNovelParagraph("• 项目符号"))
        assertFalse(shouldIndentNovelParagraph("· 要点"))
        assertFalse(shouldIndentNovelParagraph("——破折号对白"))
        assertFalse(shouldIndentNovelParagraph("※ 注意事项"))
        assertFalse(shouldIndentNovelParagraph("───────────"))
        assertFalse(shouldIndentNovelParagraph("==========="))
        assertFalse(shouldIndentNovelParagraph("***"))
        assertFalse(shouldIndentNovelParagraph("___"))
        assertFalse(shouldIndentNovelParagraph("┌───┐"))
    }

    @Test
    fun splitAnnotatedIntoParagraphsCollapsesBlankLinesAndPreservesAnnotations() {
        val raw = buildAnnotatedString {
            append("\n\n")
            append("第一段")
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            pushStringAnnotation("QUOTE_CLICK", "998877")
            append(">>No.998877")
            pop()
            pop()
            append("\n\n\n\n")
            pushStringAnnotation("SPOILER", "0")
            append("剧透")
            pushStringAnnotation("LINK_CLICK", "https://example.com")
            append("链接")
            pop()
            pop()
            append("\n   \n")
        }

        val paragraphs = splitAnnotatedIntoParagraphs(raw, indentFirstLine = true)
        assertEquals(3, paragraphs.size)

        val (offset0, para0) = paragraphs[0]
        assertEquals(2, offset0)
        assertEquals("\u3000\u3000第一段>>No.998877", para0.text)
        val quote = para0.getStringAnnotations("QUOTE_CLICK", 0, para0.length).single()
        assertEquals("998877", quote.item)
        assertEquals(">>No.998877", para0.text.substring(quote.start, quote.end))
        assertTrue(para0.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == quote.start && it.end == quote.end })

        val (_, breakPara) = paragraphs[1]
        assertEquals("", breakPara.text)

        val (offset2, para2) = paragraphs[2]
        assertTrue(offset2 > offset0)
        assertEquals("\u3000\u3000剧透链接", para2.text)
        val spoiler = para2.getStringAnnotations("SPOILER", 0, para2.length).single()
        assertEquals("剧透链接", para2.text.substring(spoiler.start, spoiler.end))
        val link = para2.getStringAnnotations("LINK_CLICK", 0, para2.length).single()
        assertEquals("https://example.com", link.item)
        assertEquals("链接", para2.text.substring(link.start, link.end))
    }

    @Test
    fun splitAnnotatedIntoParagraphsHandlesBlankInputAndUnindentedQuotes() {
        assertTrue(splitAnnotatedIntoParagraphs(AnnotatedString(""), indentFirstLine = true).isEmpty())
        assertTrue(splitAnnotatedIntoParagraphs(AnnotatedString(" \n\n \t "), indentFirstLine = true).isEmpty())

        val parsed = parseHtmlToAnnotatedString(
            html = "&gt;&gt;No.12345<br>&gt;这是绿字<br>这是正文",
            quoteLinkColor = Color.Blue
        ).annotated
        val paragraphs = splitAnnotatedIntoParagraphs(parsed, indentFirstLine = true)
        assertEquals(3, paragraphs.size)
        assertEquals(">>No.12345", paragraphs[0].second.text)
        assertEquals(">这是绿字", paragraphs[1].second.text)
        assertEquals("\u3000\u3000这是正文", paragraphs[2].second.text)
    }

    @Test
    fun buildNovelBlocksEmitsCoverDividersParagraphsAndImagePlates() {
        val op = PostData(
            id = "10001",
            title = "长篇连载标题",
            userId = "poCookie",
            createdAt = "2026-01-01 12:00:00",
            content = "第一章正文<br>&gt;引用台词<br>&nbsp;&nbsp;╭──╮",
            imageUrl = "https://img.example.com/cover.jpg",
            isPo = true
        )
        val replyPo = PostData(
            id = "10002",
            title = null,
            userId = "poCookie",
            createdAt = "2026-01-01 12:05:00",
            content = "第二段续写",
            imageUrl = null,
            isPo = true
        )
        val replyOther = PostData(
            id = "10003",
            title = "插楼标题",
            userId = "reader01",
            createdAt = "2026-01-01 12:06:00",
            content = ">>No.10001<br>催更",
            imageUrl = null,
            isPo = false
        )

        val sourcePosts = listOf(
            NovelSourcePost(post = op, floorIndex = 0, pageNumber = 1, isMainPost = true),
            NovelSourcePost(post = replyPo, floorIndex = 1, pageNumber = 1, isMainPost = false),
            NovelSourcePost(post = replyOther, floorIndex = 2, pageNumber = 2, isMainPost = false)
        )

        val blocksWithMeta = buildNovelBlocks(
            posts = sourcePosts,
            quoteLinkColor = Color.Blue,
            greenTextColor = Color(0xFF789922),
            darkTheme = false,
            indentFirstLine = true,
            showFloorMeta = true
        )

        val cover = blocksWithMeta[0] as NovelCoverHeader
        assertEquals("10001", cover.postId)
        assertEquals("长篇连载标题", cover.title)
        assertEquals("No.10001 · poCookie · 2026-01-01 12:00:00", cover.metaLine)

        val opPara0 = blocksWithMeta[1] as NovelParagraph
        assertEquals("\u3000\u3000第一章正文", opPara0.text.text)
        assertFalse(opPara0.isQuoteLine)
        assertFalse(opPara0.preserveLeadingSpaces)

        val opPara1 = blocksWithMeta[2] as NovelParagraph
        assertEquals(">引用台词", opPara1.text.text)
        assertTrue(opPara1.isQuoteLine)

        val opPara2 = blocksWithMeta[3] as NovelParagraph
        assertEquals("  ╭──╮", opPara2.text.text)
        assertTrue(opPara2.preserveLeadingSpaces)

        val plate = blocksWithMeta[4] as NovelImagePlate
        assertEquals("https://img.example.com/cover.jpg", plate.imageUrl)
        assertEquals("附图 · No.10001", plate.caption)

        val poDivider = blocksWithMeta[5] as NovelFloorDivider
        assertEquals("No.10002 · PO", poDivider.label)
        assertTrue(poDivider.isPo)

        val otherDivider = blocksWithMeta[7] as NovelFloorDivider
        assertEquals("No.10003 · reader01 · 插楼标题", otherDivider.label)
        assertFalse(otherDivider.isPo)

        val quotePara = blocksWithMeta[8] as NovelParagraph
        assertTrue(quotePara.isQuoteLine)
        assertEquals("10001", quotePara.text.getStringAnnotations("QUOTE_CLICK", 0, quotePara.text.length).single().item)

        val blocksWithoutMeta = buildNovelBlocks(
            posts = sourcePosts,
            quoteLinkColor = Color.Blue,
            greenTextColor = Color(0xFF789922),
            darkTheme = false,
            indentFirstLine = true,
            showFloorMeta = false
        )
        assertTrue(blocksWithoutMeta.any { it is NovelCoverHeader })
        assertTrue(blocksWithoutMeta.none { it is NovelFloorDivider })
    }

    @Test
    fun buildNovelBlocksHandlesEmptyPostsAndBlankTitleFallback() {
        assertTrue(
            buildNovelBlocks(
                posts = emptyList(),
                quoteLinkColor = Color.Blue,
                greenTextColor = Color.Green,
                darkTheme = false,
                indentFirstLine = true,
                showFloorMeta = true
            ).isEmpty()
        )

        val op = PostData(
            id = "55555",
            title = "无标题",
            userId = "abc",
            createdAt = "",
            content = "内容"
        )
        val blocks = buildNovelBlocks(
            posts = listOf(NovelSourcePost(op, floorIndex = 0, pageNumber = 1, isMainPost = true)),
            quoteLinkColor = Color.Blue,
            greenTextColor = Color.Green,
            darkTheme = false,
            indentFirstLine = false,
            showFloorMeta = true
        )
        val cover = blocks.first() as NovelCoverHeader
        assertEquals("No.55555", cover.title)
        assertEquals("No.55555 · abc", cover.metaLine)
    }

    @Test
    fun extractFloorPreviewSnippetFormatsHtmlImagesBlankAndTruncation() {
        val htmlPost = PostData(
            id = "1",
            userId = "u1",
            createdAt = "",
            content = "<font color=\"#789922\">&gt;&gt;No.100</font><br/>\u3000\u3000第一段&nbsp;&amp;&nbsp;第二段\n\t第三段",
            imageUrl = null
        )
        assertEquals(">>No.100 第一段 & 第二段 第三段", extractFloorPreviewSnippet(htmlPost, maxChars = 64))

        val imageOnlyPost = PostData(
            id = "2",
            userId = "u2",
            createdAt = "",
            content = "  <br> \u3000 ",
            imageUrl = "https://img.example.com/a.jpg"
        )
        assertEquals("[附图]", extractFloorPreviewSnippet(imageOnlyPost))

        val imageWithTextPost = PostData(
            id = "3",
            userId = "u3",
            createdAt = "",
            content = "配图说明文字",
            imageUrl = "https://img.example.com/b.jpg"
        )
        assertEquals("[图] 配图说明文字", extractFloorPreviewSnippet(imageWithTextPost))

        val blankPost = PostData(
            id = "4",
            userId = "u4",
            createdAt = "",
            content = "<br/>\n\t&nbsp;\u3000",
            imageUrl = null
        )
        assertEquals("（无正文）", extractFloorPreviewSnippet(blankPost))

        val longPost = PostData(
            id = "5",
            userId = "u5",
            createdAt = "",
            content = "一二三四五六七八九十甲乙丙丁戊己",
            imageUrl = null
        )
        assertEquals("一二三四五六七八九十…", extractFloorPreviewSnippet(longPost, maxChars = 10))
        assertEquals("一二三四五六七八九十甲乙丙丁戊己", extractFloorPreviewSnippet(longPost, maxChars = 16))
    }
}
