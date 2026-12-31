package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelPaginatorTest {

    private fun readingWindow(range: IntRange, lineHeight: Float = 20f): List<NovelPage> =
        paginateNovelBlocks(
            range.mapIndexed { floor, page ->
                NovelParagraph("post-$page", floor, page, 0, AnnotatedString("楼内长文".repeat(39 + page)))
            },
            NovelPaginationSpec(300, 100, 0f, 50f, 24f, 80f),
            FakeNovelTextMeasurer(lineHeightPx = lineHeight)
        )

    @Test
    fun repeatedHistoryReopenKeepsTheSameTextAndContinuousNumberWithDifferentWindows() {
        val full = readingWindow(1..13)
        val original = full.last { it.serverPageNumber == 12 }
        val saved = requireNotNull(original.readerAnchor())
        assertTrue(saved.second > 0)
        var numbers = ReaderPageNumbers.measure(full, 42, "", 13)
        repeat(20) { iteration ->
            val window = readingWindow(listOf(12..12, 11..13, 10..12, 12..13)[iteration % 4])
            numbers = ReaderPageNumbers.measure(window, 42, numbers.encoded, 13)
            val landing = readerLanding(window, saved.first, saved.second, 12)
            val restored = window[landing.index]
            assertTrue(landing.preserveAnchor)
            assertEquals(saved, restored.readerAnchor())
            assertEquals(original.index, numbers.beforeLoaded + landing.index)
            assertEquals(full.size, numbers.total)
            assertEquals(ReaderPageTarget(1, 0), numbers.target(0))
            assertEquals(original.serverPageNumber, numbers.target(original.index)?.serverPage)
            assertEquals(13, numbers.target(full.lastIndex)?.serverPage)
        }
    }

    @Test
    fun passiveReflowKeepsExactCharacterEvenIfThePageNowStartsEarlier() {
        val small = readingWindow(4..4)
        val saved = requireNotNull(small[2].readerAnchor())
        val large = readingWindow(4..4, lineHeight = 30f)
        val page = large[readerLanding(large, saved.first, saved.second, 4).index]
        assertTrue(requireNotNull(page.readerAnchor()).second < saved.second)
        assertEquals(saved, page.restoredReaderAnchor(saved.first, saved.second))
        val old = ReaderPageNumbers.measure(readingWindow(1..5), 1, "", 5)
        val changed = ReaderPageNumbers.measure(large, 2, old.encoded, 5)
        assertEquals(0, changed.beforeLoaded)
        assertEquals(large.size, changed.total)
    }

    @Test
    fun sliderCanReturnToAnUnloadedScreenAndNewMeasurementsReplaceOldCounts() {
        val all = readingWindow(1..6)
        val old = ReaderPageNumbers.measure(all, 7, "", 6)
        val index = all.indexOfLast { it.serverPageNumber == 2 }
        val target = requireNotNull(old.target(index))
        val second = readingWindow(2..2)
        val landing = readerLanding(second, "post-5", 0, 5, jump = target)
        assertTrue(landing.consumedJump)
        assertEquals(second.lastIndex, landing.index)
        val fewer = ReaderPageNumbers.measure(second.take(1), 7, old.encoded, 6)
        assertEquals(all.size - second.size + 1, fewer.total)
        assertEquals(null, fewer.target(fewer.total))
        val distant = readingWindow(10..10)
        assertEquals(distant.size, ReaderPageNumbers.measure(distant, 7, old.encoded, 10).total)
    }

    @Test
    fun boundaryTurnWaitsForPaginationAndMovesJustOneScreen() {
        val one = readingWindow(2..2)
        val anchor = requireNotNull(one.last().readerAnchor())
        assertFalse(readerLanding(one, anchor.first, anchor.second, 2, turn = 1).consumedTurn)
        val appended = readingWindow(2..3)
        assertEquals(one.size, readerLanding(appended, anchor.first, anchor.second, 2, turn = 1).index)
        val prepended = readingWindow(1..2)
        val before = readerLanding(prepended, "post-2", 0, 2, turn = -1)
        assertTrue(before.consumedTurn)
        assertEquals(prepended.indexOfLast { it.serverPageNumber == 1 }, before.index)
    }

    @Test
    fun footerDistinguishesBookPagesFromServerPagesAndNeverShowsAnInvalidPage() {
        assertEquals("阅读页 —", readerPageLabel(0, 0, false))
        assertEquals("阅读页 19/19", readerPageLabel(18, 19, false))
        assertEquals("阅读页 19/19+", readerPageLabel(18, 19, true))
        assertEquals("阅读页 3/3", readerPageLabel(18, 3, false))
    }

    @Test
    fun restoredLongFloorMapsToTheSameScreenAndSkipsPromotionalAnchors() {
        val pages = paginateNovelBlocks(
            listOf(NovelParagraph("20", 1, 5, 0, AnnotatedString("一二三四五六七八九十".repeat(40)))),
            NovelPaginationSpec(300, 120, 8f, 50f, 24f, 100f),
            FakeNovelTextMeasurer()
        )
        assertTrue(pages.size >= 3)
        val page = pages[2]
        val position = requireNotNull(page.readerAnchor())
        assertTrue(position.second > 0)
        assertEquals(2, findPageIndexForAnchor(pages, position.first, position.second))
        val promo = (page.items.first() as PageTextSlice).copy(postId = "9999999", charOffsetInPost = 0)
        assertEquals(position, page.copy(items = listOf(promo) + page.items).readerAnchor())
        assertEquals(null, page.copy(items = listOf(promo)).readerAnchor())
        val earlier = page.copy(items = listOf(promo.copy(postId = "18", pageNumber = 4)))
        assertEquals(1, findPageIndexForAnchor(listOf(earlier, page), "deleted", 0, fallbackServerPage = 5))
    }

    private class FakeNovelTextMeasurer(
        private val charsPerLine: Int = 10,
        private val lineHeightPx: Float = 20f,
        private val coverCharsPerLine: Int = 10,
        private val coverLineHeightPx: Float = 24f
    ) : NovelTextMeasurer {
        override fun measure(
            text: AnnotatedString,
            maxWidthPx: Int,
            isCoverTitle: Boolean,
            isQuoteLine: Boolean
        ): MeasuredText {
            val cpl = (if (isCoverTitle) coverCharsPerLine else charsPerLine).coerceAtLeast(1)
            val lh = if (isCoverTitle) coverLineHeightPx else lineHeightPx
            val len = text.length
            if (len == 0) {
                return MeasuredText(
                    lines = listOf(MeasuredLine(0, 0, lh)),
                    totalHeightPx = lh
                )
            }
            val lines = mutableListOf<MeasuredLine>()
            var start = 0
            var idx = 1
            while (start < len) {
                val end = (start + cpl).coerceAtMost(len)
                lines.add(MeasuredLine(start, end, idx * lh))
                start = end
                idx++
            }
            return MeasuredText(lines = lines, totalHeightPx = lines.last().bottomPx)
        }
    }

    private fun pageUsedHeight(
        page: NovelPage,
        measurer: NovelTextMeasurer,
        spec: NovelPaginationSpec
    ): Float {
        var total = 0f
        for (item in page.items) {
            total += when (item) {
                is PageCoverHeader -> item.heightPx
                is PageFloorDivider -> item.heightPx
                is PageImagePlate -> item.heightPx
                is PageTextSlice -> {
                    val m = measurer.measure(item.text, spec.contentWidthPx, isCoverTitle = false, isQuoteLine = item.isQuoteLine)
                    m.totalHeightPx + item.spaceAfterPx
                }
            }
        }
        return total
    }

    @Test
    fun emptyBlocksProducesZeroPages() {
        val spec = NovelPaginationSpec(
            contentWidthPx = 400,
            contentHeightPx = 300,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 30f,
            imagePlateHeightPx = 120f
        )
        assertTrue(paginateNovelBlocks(emptyList(), spec, FakeNovelTextMeasurer()).isEmpty())
    }

    @Test
    fun longParagraphSplitsCleanlyAcrossPagesWithoutDroppingOrDuplicatingChars() {
        val original = buildAnnotatedString {
            append("甲乙丙丁戊己庚辛壬癸")
            pushStringAnnotation("QUOTE_CLICK", "42")
            append(">>No.42")
            pop()
            append("子丑寅卯辰巳午未申酉戌亥天地玄黄宇宙洪荒日月盈昃辰宿列张")
        }
        val block = NovelParagraph(
            postId = "100",
            floorIndex = 0,
            pageNumber = 1,
            charOffsetInPost = 0,
            text = original
        )
        // 10 chars/line, 20px/line. contentHeight=50 -> max 2 lines (40px) per page.
        val spec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 50,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 30f,
            imagePlateHeightPx = 120f
        )
        val measurer = FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 20f)
        val pages = paginateNovelBlocks(listOf(block), spec, measurer)

        assertTrue(pages.size >= 3)
        val allSlices = pages.flatMap { it.items }.filterIsInstance<PageTextSlice>()
        assertEquals(original.text, allSlices.joinToString("") { it.text.text })

        assertFalse(allSlices.first().isContinuation)
        assertEquals(0f, allSlices.first().spaceAfterPx)
        allSlices.drop(1).dropLast(1).forEach { slice ->
            assertTrue(slice.isContinuation)
            assertEquals(0f, slice.spaceAfterPx)
        }
        assertTrue(allSlices.last().isContinuation)

        // Annotation range stays intact inside the slice that contains ">>No.42".
        val quoteSlice = allSlices.first { it.text.getStringAnnotations("QUOTE_CLICK", 0, it.text.length).isNotEmpty() }
        val quoteAnn = quoteSlice.text.getStringAnnotations("QUOTE_CLICK", 0, quoteSlice.text.length).single()
        assertEquals("42", quoteAnn.item)
        assertEquals(">>No.42", quoteSlice.text.text.substring(quoteAnn.start, quoteAnn.end))

        for (page in pages) {
            assertTrue(
                "Page ${page.index} overflowed contentHeightPx",
                pageUsedHeight(page, measurer, spec) <= spec.contentHeightPx.toFloat()
            )
        }
    }

    @Test
    fun orphanFloorDividerIsPushedToNextPageWithFirstBodyLine() {
        // Page height = 100. First post consumes 70px (60px text + 10px spacing), leaving 30px.
        // Floor divider is 25px, first body line is 20px -> 25 + 20 = 45 > 30!
        // Divider MUST move to page 2 alongside its first body line.
        val blocks = listOf(
            NovelParagraph(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("012345678901234567890123456789") // 3 lines = 60px
            ),
            NovelFloorDivider(
                postId = "2",
                floorIndex = 1,
                pageNumber = 1,
                label = "No.2 · user",
                isPo = false
            ),
            NovelParagraph(
                postId = "2",
                floorIndex = 1,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("第二楼正文内容第一行和第二行内容")
            )
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 100,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 25f,
            imagePlateHeightPx = 120f
        )
        val measurer = FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 20f)
        val pages = paginateNovelBlocks(blocks, spec, measurer)

        assertEquals(2, pages.size)
        assertTrue(pages[0].items.none { it is PageFloorDivider })
        assertTrue(pages[1].items[0] is PageFloorDivider)
        assertTrue(pages[1].items[1] is PageTextSlice)
        assertEquals("2", pages[1].anchorPostId)
    }

    @Test
    fun imagePlateMovesToNextPageWhenRemainingHeightIsInsufficient() {
        val blocks = listOf(
            NovelParagraph(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("01234567890123456789") // 2 lines = 40px + 10px spacing = 50px
            ),
            NovelImagePlate(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                imageUrl = "https://img.example.com/1.png",
                caption = "附图 · No.1"
            )
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 100,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 30f,
            imagePlateHeightPx = 80f
        )
        val pages = paginateNovelBlocks(blocks, spec, FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 20f))

        assertEquals(2, pages.size)
        assertTrue(pages[0].items.none { it is PageImagePlate })
        assertTrue(pages[1].items.single() is PageImagePlate)
    }

    @Test
    fun findPageIndexForAnchorRestoresPositionAcrossFontSizeRepagination() {
        val longText = "一二三四五六七八九十".repeat(8) // 80 chars
        val blocks = listOf(
            NovelCoverHeader(
                postId = "10",
                floorIndex = 0,
                pageNumber = 1,
                title = "标题",
                metaLine = "No.10 · op"
            ),
            NovelParagraph(
                postId = "10",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("主楼简短内容")
            ),
            NovelFloorDivider(
                postId = "20",
                floorIndex = 1,
                pageNumber = 1,
                label = "No.20 · PO",
                isPo = true
            ),
            NovelParagraph(
                postId = "20",
                floorIndex = 1,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString(longText)
            ),
            NovelImagePlate(
                postId = "20",
                floorIndex = 1,
                pageNumber = 1,
                imageUrl = "https://img.example.com/20.png",
                caption = "附图 · No.20"
            )
        )

        val smallFontSpec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 120,
            paragraphSpacingPx = 8f,
            coverHeaderHeightPx = 50f,
            floorDividerHeightPx = 24f,
            imagePlateHeightPx = 100f
        )
        val smallPages = paginateNovelBlocks(
            blocks,
            smallFontSpec,
            FakeNovelTextMeasurer(charsPerLine = 20, lineHeightPx = 20f)
        )
        // Larger font: fewer chars per line and taller lines.
        val largePages = paginateNovelBlocks(
            blocks,
            smallFontSpec,
            FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 28f)
        )

        assertTrue(largePages.size > smallPages.size)

        // Anchor at offset 0 of post "20" should jump to the page containing post "20" start,
        // NOT the trailing PageImagePlate-only page.
        val startIdx = findPageIndexForAnchor(largePages, postId = "20", charOffset = 0)
        assertTrue(largePages[startIdx].items.any { it is PageFloorDivider && it.postId == "20" })

        // Anchor mid-way through post "20" (offset 45) lands on the page whose slice covers 45.
        val midIdx = findPageIndexForAnchor(largePages, postId = "20", charOffset = 45)
        val midSlices = largePages[midIdx].items.filterIsInstance<PageTextSlice>().filter { it.postId == "20" }
        assertTrue(midSlices.isNotEmpty())
        assertTrue(midSlices.any { it.charOffsetInPost <= 45 && 45 < it.charOffsetInPost + it.text.length })

        // Unknown / null postId falls back to 0.
        assertEquals(0, findPageIndexForAnchor(largePages, postId = null, charOffset = 10))
        assertEquals(0, findPageIndexForAnchor(largePages, postId = "9999", charOffset = 10))
    }

    @Test
    fun singleSuperTallLineOnEmptyPageMakesForwardProgressWithoutInfiniteLoop() {
        val tallMeasurer = NovelTextMeasurer { text, _, _, _ ->
            MeasuredText(
                lines = listOf(
                    MeasuredLine(0, 5, 150f),
                    MeasuredLine(5, text.length, 300f)
                ),
                totalHeightPx = 300f
            )
        }
        val blocks = listOf(
            NovelParagraph(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("0123456789")
            )
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 200,
            contentHeightPx = 80,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 60f,
            floorDividerHeightPx = 24f,
            imagePlateHeightPx = 80f
        )

        val pages = paginateNovelBlocks(blocks, spec, tallMeasurer)
        assertEquals(2, pages.size)
        val slices = pages.flatMap { it.items }.filterIsInstance<PageTextSlice>()
        assertEquals("0123456789", slices.joinToString("") { it.text.text })
        assertEquals(listOf("01234", "56789"), slices.map { it.text.text })
    }

    @Test
    fun wrappedTrailingSpaceExcludedByVisibleEndStartsNextSliceCleanlyAtLineStart() {
        // Simulate TextMeasurer.getLineEnd(0, visibleEnd = true) excluding the space at index 5,
        // while line 1 starts at index 6 ("world").
        val text = AnnotatedString("hello world")
        val wrapMeasurer = NovelTextMeasurer { _, _, _, _ ->
            MeasuredText(
                lines = listOf(
                    MeasuredLine(startOffset = 0, endOffset = 5, bottomPx = 20f),
                    MeasuredLine(startOffset = 6, endOffset = 11, bottomPx = 40f)
                ),
                totalHeightPx = 40f
            )
        }
        val block = NovelParagraph(
            postId = "1",
            floorIndex = 0,
            pageNumber = 1,
            charOffsetInPost = 0,
            text = text
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 100,
            contentHeightPx = 25,
            paragraphSpacingPx = 8f,
            coverHeaderHeightPx = 60f,
            floorDividerHeightPx = 24f,
            imagePlateHeightPx = 80f
        )

        val pages = paginateNovelBlocks(listOf(block), spec, wrapMeasurer)
        assertEquals(2, pages.size)
        val slice0 = pages[0].items.single() as PageTextSlice
        val slice1 = pages[1].items.single() as PageTextSlice
        assertEquals("hello", slice0.text.text)
        assertEquals("world", slice1.text.text)
        assertEquals(6, slice1.charOffsetInPost)
        assertTrue(slice1.isContinuation)
    }

    @Test
    fun imagePlateOnlyTrailingPageAnchorsToItselfOnRepagination() {
        val blocks = listOf(
            NovelParagraph(
                postId = "10",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("一二三四五六七八九十".repeat(3)) // 3 lines = 60px + 10px spacing = 70px
            ),
            NovelImagePlate(
                postId = "10",
                floorIndex = 0,
                pageNumber = 1,
                imageUrl = "https://img.example.com/10.png",
                caption = "附图 · No.10"
            )
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 100,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 30f,
            imagePlateHeightPx = 80f
        )

        val pages = paginateNovelBlocks(blocks, spec, FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 20f))
        assertEquals(2, pages.size)
        val imagePage = pages[1]
        assertTrue(imagePage.items.single() is PageImagePlate)
        assertEquals(Int.MAX_VALUE, imagePage.anchorCharOffset)
        assertEquals(
            imagePage.index,
            findPageIndexForAnchor(pages, imagePage.anchorPostId, imagePage.anchorCharOffset)
        )
    }

    @Test
    fun unsplitParagraphReusesOriginalAnnotatedStringWithoutCopying() {
        val original = buildAnnotatedString {
            append("短段落")
            pushStringAnnotation("LINK_CLICK", "https://example.com")
            append("链接")
            pop()
        }
        val block = NovelParagraph(
            postId = "1",
            floorIndex = 0,
            pageNumber = 1,
            charOffsetInPost = 0,
            text = original
        )
        val spec = NovelPaginationSpec(
            contentWidthPx = 400,
            contentHeightPx = 300,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 80f,
            floorDividerHeightPx = 30f,
            imagePlateHeightPx = 120f
        )
        val pages = paginateNovelBlocks(listOf(block), spec, FakeNovelTextMeasurer(charsPerLine = 20, lineHeightPx = 20f))
        val slice = pages.single().items.single() as PageTextSlice
        assertSame(original, slice.text)
    }

    @Test
    fun incrementalAppendPaginationMatchesFullPaginationIncludingContinuationAndImages() {
        val spec = NovelPaginationSpec(
            contentWidthPx = 300,
            contentHeightPx = 100,
            paragraphSpacingPx = 10f,
            coverHeaderHeightPx = 60f,
            floorDividerHeightPx = 25f,
            imagePlateHeightPx = 80f
        )
        val measurer = FakeNovelTextMeasurer(charsPerLine = 10, lineHeightPx = 20f)
        val initialBlocks = listOf(
            NovelCoverHeader(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                title = "标题",
                metaLine = "No.1"
            ),
            NovelParagraph(
                postId = "1",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("012345678901234567890123456789") // 3 lines = 60px
            ),
            NovelFloorDivider(
                postId = "2",
                floorIndex = 1,
                pageNumber = 1,
                label = "No.2",
                isPo = false
            ),
            NovelParagraph(
                postId = "2",
                floorIndex = 1,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("甲乙丙丁戊己庚辛壬癸".repeat(6)) // 6 lines, spans multiple pages
            ),
            NovelImagePlate(
                postId = "2",
                floorIndex = 1,
                pageNumber = 1,
                imageUrl = "https://img.example.com/2.png",
                caption = "附图 · No.2"
            )
        )
        val initialPages = paginateNovelBlocks(initialBlocks, spec, measurer)

        val appendedBlocks = initialBlocks + listOf(
            NovelFloorDivider(
                postId = "3",
                floorIndex = 2,
                pageNumber = 2,
                label = "No.3",
                isPo = true
            ),
            NovelParagraph(
                postId = "3",
                floorIndex = 2,
                pageNumber = 2,
                charOffsetInPost = 0,
                text = AnnotatedString("新增追加楼层内容一二三四五六七八九十")
            ),
            NovelImagePlate(
                postId = "3",
                floorIndex = 2,
                pageNumber = 2,
                imageUrl = "https://img.example.com/3.png",
                caption = "附图 · No.3"
            )
        )

        val incrementalPages = paginateNovelBlocksIncremental(
            blocks = appendedBlocks,
            spec = spec,
            measurer = measurer,
            previousBlocks = initialBlocks,
            previousPages = initialPages,
            previousSpec = spec,
            typographyUnchanged = true
        )
        val fullPages = paginateNovelBlocks(appendedBlocks, spec, measurer)
        assertEquals(fullPages, incrementalPages)
        assertSame(initialPages[0], incrementalPages[0])

        // PREPEND fallback produces exact full result.
        val prependedBlocks = listOf(
            NovelFloorDivider(
                postId = "0",
                floorIndex = 0,
                pageNumber = 1,
                label = "No.0",
                isPo = false
            ),
            NovelParagraph(
                postId = "0",
                floorIndex = 0,
                pageNumber = 1,
                charOffsetInPost = 0,
                text = AnnotatedString("前置楼层内容")
            )
        ) + appendedBlocks
        val prependResult = paginateNovelBlocksIncremental(
            blocks = prependedBlocks,
            spec = spec,
            measurer = measurer,
            previousBlocks = appendedBlocks,
            previousPages = incrementalPages,
            previousSpec = spec,
            typographyUnchanged = true
        )
        assertEquals(paginateNovelBlocks(prependedBlocks, spec, measurer), prependResult)

        // Typography change fallback produces exact full result.
        val smallerMeasurer = FakeNovelTextMeasurer(charsPerLine = 20, lineHeightPx = 18f)
        val typoChangedResult = paginateNovelBlocksIncremental(
            blocks = appendedBlocks,
            spec = spec,
            measurer = smallerMeasurer,
            previousBlocks = initialBlocks,
            previousPages = initialPages,
            previousSpec = spec,
            typographyUnchanged = false
        )
        assertEquals(paginateNovelBlocks(appendedBlocks, spec, smallerMeasurer), typoChangedResult)
    }

    @Test
    fun cachingNovelTextMeasurerHitsAcrossColorChangesAndMissesOnTypographyChange() {
        var delegateCalls = 0
        val delegate = NovelTextMeasurer { text, _, _, _ ->
            delegateCalls++
            MeasuredText(
                lines = listOf(MeasuredLine(0, text.length, 20f)),
                totalHeightPx = 20f
            )
        }
        val cache = NovelMeasuredTextCache(maxCapacity = 64)
        val typoA = NovelTypographyKey(fontSizeSp = 18.5f, lineHeightMultiplier = 1.65f, useSerifFont = false)
        val measurerA = CachingNovelTextMeasurer(delegate, typoA, cache)

        val lightAnnotated = buildAnnotatedString {
            pushStyle(SpanStyle(color = Color.Black))
            append("同一段正文文本")
            pop()
        }
        val darkAnnotated = buildAnnotatedString {
            pushStyle(SpanStyle(color = Color.White))
            append("同一段正文文本")
            pop()
        }

        measurerA.measure(lightAnnotated, maxWidthPx = 500, isCoverTitle = false, isQuoteLine = false)
        measurerA.measure(darkAnnotated, maxWidthPx = 500, isCoverTitle = false, isQuoteLine = false)
        assertEquals(1, delegateCalls)
        assertEquals(1, measurerA.uncachedMeasureCount)

        // Different typography misses cache.
        val typoB = NovelTypographyKey(fontSizeSp = 20f, lineHeightMultiplier = 1.65f, useSerifFont = false)
        val measurerB = CachingNovelTextMeasurer(delegate, typoB, cache)
        measurerB.measure(darkAnnotated, maxWidthPx = 500, isCoverTitle = false, isQuoteLine = false)
        assertEquals(2, delegateCalls)
    }

    @Test
    fun computeNovelPageKeysDeduplicatesCollisionsAndStaysStableOnAppendAndPrepend() {
        val pageA = NovelPage(
            index = 0,
            items = emptyList(),
            anchorPostId = "100",
            anchorFloorIndex = 0,
            anchorCharOffset = 0,
            serverPageNumber = 1
        )
        val pageADup = NovelPage(
            index = 1,
            items = emptyList(),
            anchorPostId = "100",
            anchorFloorIndex = 0,
            anchorCharOffset = 0,
            serverPageNumber = 1
        )
        val pageB = NovelPage(
            index = 2,
            items = emptyList(),
            anchorPostId = "101",
            anchorFloorIndex = 1,
            anchorCharOffset = 12,
            serverPageNumber = 1
        )
        val pageC = NovelPage(
            index = 3,
            items = emptyList(),
            anchorPostId = "102",
            anchorFloorIndex = 2,
            anchorCharOffset = 0,
            serverPageNumber = 2
        )

        val baseKeys = computeNovelPageKeys(listOf(pageA, pageADup, pageB))
        assertEquals(listOf("100:0", "100:0#1", "101:12"), baseKeys)
        assertEquals(baseKeys.size, baseKeys.toSet().size)

        // Append keeps existing keys identical.
        val appendedKeys = computeNovelPageKeys(listOf(pageA, pageADup, pageB, pageC))
        assertEquals(baseKeys, appendedKeys.take(3))
        assertEquals("102:0", appendedKeys[3])

        // Prepend a different post keeps existing post keys identical.
        val prepended = NovelPage(
            index = 0,
            items = emptyList(),
            anchorPostId = "99",
            anchorFloorIndex = 0,
            anchorCharOffset = 0,
            serverPageNumber = 1
        )
        val prependedKeys = computeNovelPageKeys(listOf(prepended, pageA, pageADup, pageB))
        assertEquals("99:0", prependedKeys[0])
        assertEquals(baseKeys, prependedKeys.drop(1))
    }
}
