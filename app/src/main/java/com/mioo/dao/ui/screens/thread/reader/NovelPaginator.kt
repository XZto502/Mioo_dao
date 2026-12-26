package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints

internal data class MeasuredLine(
    val startOffset: Int,
    val endOffset: Int,
    val bottomPx: Float
)

internal data class MeasuredText(
    val lines: List<MeasuredLine>,
    val totalHeightPx: Float
)

internal fun interface NovelTextMeasurer {
    fun measure(
        text: AnnotatedString,
        maxWidthPx: Int,
        isCoverTitle: Boolean,
        isQuoteLine: Boolean
    ): MeasuredText
}

internal fun composeNovelTextMeasurer(
    textMeasurer: TextMeasurer,
    bodyStyle: TextStyle,
    coverTitleStyle: TextStyle,
    quoteStyle: TextStyle
): NovelTextMeasurer = NovelTextMeasurer { text, maxWidthPx, isCoverTitle, isQuoteLine ->
    val style = when {
        isCoverTitle -> coverTitleStyle
        isQuoteLine -> quoteStyle
        else -> bodyStyle
    }
    val result = textMeasurer.measure(
        text = text,
        style = style,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
    )
    val lineCount = result.lineCount
    val lines = ArrayList<MeasuredLine>(lineCount)
    for (i in 0 until lineCount) {
        lines.add(
            MeasuredLine(
                startOffset = result.getLineStart(i),
                endOffset = result.getLineEnd(i, visibleEnd = true),
                bottomPx = result.getLineBottom(i)
            )
        )
    }
    MeasuredText(
        lines = lines,
        totalHeightPx = result.size.height.toFloat()
    )
}

@Immutable
sealed interface NovelPageItem {
    val postId: String
    val floorIndex: Int
    val pageNumber: Int
}

@Immutable
data class PageCoverHeader(
    val header: NovelCoverHeader,
    val heightPx: Float
) : NovelPageItem {
    override val postId: String get() = header.postId
    override val floorIndex: Int get() = header.floorIndex
    override val pageNumber: Int get() = header.pageNumber
}

@Immutable
data class PageFloorDivider(
    val divider: NovelFloorDivider,
    val heightPx: Float
) : NovelPageItem {
    override val postId: String get() = divider.postId
    override val floorIndex: Int get() = divider.floorIndex
    override val pageNumber: Int get() = divider.pageNumber
}

@Immutable
data class PageTextSlice(
    override val postId: String,
    override val floorIndex: Int,
    override val pageNumber: Int,
    val charOffsetInPost: Int,
    val text: AnnotatedString,
    val isQuoteLine: Boolean,
    val isContinuation: Boolean,
    val spaceAfterPx: Float
) : NovelPageItem

@Immutable
data class PageImagePlate(
    val plate: NovelImagePlate,
    val heightPx: Float
) : NovelPageItem {
    override val postId: String get() = plate.postId
    override val floorIndex: Int get() = plate.floorIndex
    override val pageNumber: Int get() = plate.pageNumber
}

@Immutable
data class NovelPage(
    val index: Int,
    val items: List<NovelPageItem>,
    val anchorPostId: String,
    val anchorFloorIndex: Int,
    val anchorCharOffset: Int,
    val serverPageNumber: Int
)

internal data class NovelPaginationSpec(
    val contentWidthPx: Int,
    val contentHeightPx: Int,
    val paragraphSpacingPx: Float,
    val coverHeaderHeightPx: Float,
    val floorDividerHeightPx: Float,
    val imagePlateHeightPx: Float
)

internal fun paginateNovelBlocks(
    blocks: List<NovelBlock>,
    spec: NovelPaginationSpec,
    measurer: NovelTextMeasurer
): List<NovelPage> {
    if (blocks.isEmpty()) return emptyList()

    val maxWidthPx = spec.contentWidthPx.coerceAtLeast(1)
    val maxHeightPx = spec.contentHeightPx.coerceAtLeast(1).toFloat()
    val paragraphSpacing = spec.paragraphSpacingPx.coerceAtLeast(0f)

    val pages = mutableListOf<NovelPage>()
    val currentItems = mutableListOf<NovelPageItem>()
    var usedHeightPx = 0f

    var cachedParagraphIdx = -1
    var cachedMeasured: MeasuredText? = null

    fun measureParagraph(idx: Int, block: NovelParagraph): MeasuredText {
        if (cachedParagraphIdx == idx && cachedMeasured != null) {
            return cachedMeasured!!
        }
        val measured = measurer.measure(
            text = block.text,
            maxWidthPx = maxWidthPx,
            isCoverTitle = false,
            isQuoteLine = block.isQuoteLine
        )
        cachedParagraphIdx = idx
        cachedMeasured = measured
        return measured
    }

    fun flushPage() {
        if (currentItems.isEmpty()) return
        if (usedHeightPx > maxHeightPx) {
            val lastIdx = currentItems.lastIndex
            val lastItem = currentItems[lastIdx]
            if (lastItem is PageTextSlice && lastItem.spaceAfterPx > 0f) {
                val overflow = usedHeightPx - maxHeightPx
                val trimmedSpace = (lastItem.spaceAfterPx - overflow).coerceAtLeast(0f)
                currentItems[lastIdx] = lastItem.copy(spaceAfterPx = trimmedSpace)
            }
        }
        val first = currentItems.first()
        val anchorCharOffset = when (first) {
            is PageTextSlice -> first.charOffsetInPost
            is PageCoverHeader,
            is PageFloorDivider -> 0
            is PageImagePlate -> Int.MAX_VALUE
        }
        pages.add(
            NovelPage(
                index = pages.size,
                items = currentItems.toList(),
                anchorPostId = first.postId,
                anchorFloorIndex = first.floorIndex,
                anchorCharOffset = anchorCharOffset,
                serverPageNumber = first.pageNumber
            )
        )
        currentItems.clear()
        usedHeightPx = 0f
    }

    fun minFollowingHeightForHeader(headerIndex: Int, postId: String): Float {
        var lookahead = headerIndex + 1
        while (lookahead < blocks.size) {
            val next = blocks[lookahead]
            if (next.postId != postId) return 0f
            when (next) {
                is NovelParagraph -> {
                    if (next.text.isEmpty()) {
                        lookahead++
                        continue
                    }
                    val m = measureParagraph(lookahead, next)
                    return m.lines.firstOrNull()?.bottomPx ?: m.totalHeightPx
                }
                is NovelImagePlate -> return spec.imagePlateHeightPx
                is NovelCoverHeader,
                is NovelFloorDivider -> return 0f
            }
        }
        return 0f
    }

    for (idx in blocks.indices) {
        when (val block = blocks[idx]) {
            is NovelCoverHeader -> {
                val titleMeasured = measurer.measure(
                    text = AnnotatedString(block.title),
                    maxWidthPx = maxWidthPx,
                    isCoverTitle = true,
                    isQuoteLine = false
                )
                val firstTitleLine = titleMeasured.lines.firstOrNull()?.bottomPx ?: titleMeasured.totalHeightPx
                val extraTitleHeight = (titleMeasured.totalHeightPx - firstTitleLine).coerceAtLeast(0f)
                val headerHeight = spec.coverHeaderHeightPx + extraTitleHeight
                val minFollowing = minFollowingHeightForHeader(idx, block.postId)
                val remaining = maxHeightPx - usedHeightPx
                if (currentItems.isNotEmpty() && headerHeight + minFollowing > remaining) {
                    flushPage()
                }
                currentItems.add(PageCoverHeader(header = block, heightPx = headerHeight))
                usedHeightPx += headerHeight
            }

            is NovelFloorDivider -> {
                val dividerHeight = spec.floorDividerHeightPx
                val minFollowing = minFollowingHeightForHeader(idx, block.postId)
                val remaining = maxHeightPx - usedHeightPx
                if (currentItems.isNotEmpty() && dividerHeight + minFollowing > remaining) {
                    flushPage()
                }
                currentItems.add(PageFloorDivider(divider = block, heightPx = dividerHeight))
                usedHeightPx += dividerHeight
            }

            is NovelImagePlate -> {
                val plateHeight = spec.imagePlateHeightPx
                val remaining = maxHeightPx - usedHeightPx
                if (currentItems.isNotEmpty() && plateHeight > remaining) {
                    flushPage()
                }
                currentItems.add(PageImagePlate(plate = block, heightPx = plateHeight))
                usedHeightPx += plateHeight
            }

            is NovelParagraph -> {
                if (block.text.isEmpty()) {
                    // Suppress blank visual breaks at the very top of a page.
                    if (currentItems.isEmpty()) continue
                    val measured = measureParagraph(idx, block)
                    val breakHeight = if (measured.totalHeightPx > 0f) {
                        measured.totalHeightPx
                    } else {
                        paragraphSpacing
                    }
                    val remaining = maxHeightPx - usedHeightPx
                    if (breakHeight > remaining) {
                        flushPage()
                        continue
                    }
                    currentItems.add(
                        PageTextSlice(
                            postId = block.postId,
                            floorIndex = block.floorIndex,
                            pageNumber = block.pageNumber,
                            charOffsetInPost = block.charOffsetInPost,
                            text = AnnotatedString(""),
                            isQuoteLine = false,
                            isContinuation = false,
                            spaceAfterPx = if (measured.totalHeightPx > 0f) 0f else paragraphSpacing
                        )
                    )
                    usedHeightPx += breakHeight
                    continue
                }

                val measured = measureParagraph(idx, block)
                val lines = measured.lines
                if (lines.isEmpty()) {
                    val remaining = maxHeightPx - usedHeightPx
                    if (currentItems.isNotEmpty() && measured.totalHeightPx > remaining) {
                        flushPage()
                    }
                    currentItems.add(
                        PageTextSlice(
                            postId = block.postId,
                            floorIndex = block.floorIndex,
                            pageNumber = block.pageNumber,
                            charOffsetInPost = block.charOffsetInPost,
                            text = block.text,
                            isQuoteLine = block.isQuoteLine,
                            isContinuation = false,
                            spaceAfterPx = paragraphSpacing
                        )
                    )
                    usedHeightPx += measured.totalHeightPx + paragraphSpacing
                    continue
                }

                var startLine = 0
                var baseBottomPx = 0f
                val lastLineIdx = lines.lastIndex

                while (startLine <= lastLineIdx) {
                    val remaining = maxHeightPx - usedHeightPx
                    var fitIdx = startLine - 1
                    for (i in startLine..lastLineIdx) {
                        val sliceBottom = if (i == lastLineIdx) {
                            maxOf(lines[i].bottomPx, measured.totalHeightPx)
                        } else {
                            lines[i].bottomPx
                        }
                        if (sliceBottom - baseBottomPx <= remaining) {
                            fitIdx = i
                        } else {
                            break
                        }
                    }

                    if (fitIdx < startLine) {
                        if (currentItems.isNotEmpty()) {
                            flushPage()
                            continue
                        }
                        // Single line exceeds maxHeightPx on an empty page: place it to guarantee progress.
                        fitIdx = startLine
                    }

                    val isFinalSlice = fitIdx == lastLineIdx
                    val sliceStart = if (startLine == 0) {
                        0
                    } else {
                        lines[startLine].startOffset.coerceIn(0, block.text.length)
                    }
                    val sliceEnd = if (isFinalSlice) {
                        block.text.length
                    } else {
                        lines[fitIdx].endOffset.coerceIn(sliceStart, block.text.length)
                    }
                    val sliceText = block.text.subSequence(sliceStart, sliceEnd)
                    val sliceHeight = if (isFinalSlice) {
                        (measured.totalHeightPx - baseBottomPx)
                            .coerceAtLeast(lines[fitIdx].bottomPx - baseBottomPx)
                    } else {
                        lines[fitIdx].bottomPx - baseBottomPx
                    }

                    currentItems.add(
                        PageTextSlice(
                            postId = block.postId,
                            floorIndex = block.floorIndex,
                            pageNumber = block.pageNumber,
                            charOffsetInPost = block.charOffsetInPost + sliceStart,
                            text = sliceText,
                            isQuoteLine = block.isQuoteLine,
                            isContinuation = startLine > 0,
                            spaceAfterPx = if (isFinalSlice) paragraphSpacing else 0f
                        )
                    )
                    usedHeightPx += sliceHeight + if (isFinalSlice) paragraphSpacing else 0f

                    if (!isFinalSlice) {
                        flushPage()
                        baseBottomPx = lines[fitIdx].bottomPx
                    }
                    startLine = fitIdx + 1
                }
            }
        }
    }

    flushPage()
    return pages
}

internal fun findPageIndexForAnchor(
    pages: List<NovelPage>,
    postId: String?,
    charOffset: Int = 0
): Int {
    if (pages.isEmpty() || postId.isNullOrBlank()) return 0

    var firstMatchIdx = -1
    var bestMatchIdx = -1
    var bestOffset = Int.MIN_VALUE

    for (pageIdx in pages.indices) {
        val page = pages[pageIdx]
        var hasPost = false
        var hasHeaderOrDivider = false
        var minSliceOffset = Int.MAX_VALUE

        for (item in page.items) {
            if (item.postId != postId) continue
            hasPost = true
            when (item) {
                is PageCoverHeader,
                is PageFloorDivider -> hasHeaderOrDivider = true
                is PageTextSlice -> {
                    if (item.charOffsetInPost < minSliceOffset) {
                        minSliceOffset = item.charOffsetInPost
                    }
                }
                is PageImagePlate -> Unit
            }
        }

        if (!hasPost) continue
        if (firstMatchIdx < 0) firstMatchIdx = pageIdx

        val pagePostStartOffset = when {
            hasHeaderOrDivider -> 0
            minSliceOffset != Int.MAX_VALUE -> minSliceOffset
            else -> Int.MAX_VALUE
        }

        if (pagePostStartOffset <= charOffset && pagePostStartOffset >= bestOffset) {
            bestOffset = pagePostStartOffset
            bestMatchIdx = pageIdx
        }
    }

    return when {
        bestMatchIdx >= 0 -> bestMatchIdx
        firstMatchIdx >= 0 -> firstMatchIdx
        else -> 0
    }
}
