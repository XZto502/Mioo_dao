package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.yield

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

internal data class NovelTypographyKey(
    val fontSizeSp: Float,
    val lineHeightMultiplier: Float,
    val useSerifFont: Boolean,
    val density: Float = 1f,
    val fontScale: Float = 1f
)

private data class MeasuredTextCacheKey(
    val text: String,
    val isCoverTitle: Boolean,
    val isQuoteLine: Boolean,
    val maxWidthPx: Int,
    val fontSizeSp: Float,
    val lineHeightMultiplier: Float,
    val useSerifFont: Boolean,
    val density: Float,
    val fontScale: Float
)

internal class NovelMeasuredTextCache(private val maxCapacity: Int = 2048) {
    private val lock = Any()
    private val map = object : LinkedHashMap<MeasuredTextCacheKey, MeasuredText>(256, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<MeasuredTextCacheKey, MeasuredText>?
        ): Boolean = size > maxCapacity
    }

    fun get(
        text: String,
        isCoverTitle: Boolean,
        isQuoteLine: Boolean,
        maxWidthPx: Int,
        typography: NovelTypographyKey
    ): MeasuredText? {
        val key = MeasuredTextCacheKey(
            text = text,
            isCoverTitle = isCoverTitle,
            isQuoteLine = isQuoteLine,
            maxWidthPx = maxWidthPx,
            fontSizeSp = typography.fontSizeSp,
            lineHeightMultiplier = typography.lineHeightMultiplier,
            useSerifFont = typography.useSerifFont,
            density = typography.density,
            fontScale = typography.fontScale
        )
        return synchronized(lock) { map[key] }
    }

    fun put(
        text: String,
        isCoverTitle: Boolean,
        isQuoteLine: Boolean,
        maxWidthPx: Int,
        typography: NovelTypographyKey,
        measured: MeasuredText
    ) {
        val key = MeasuredTextCacheKey(
            text = text,
            isCoverTitle = isCoverTitle,
            isQuoteLine = isQuoteLine,
            maxWidthPx = maxWidthPx,
            fontSizeSp = typography.fontSizeSp,
            lineHeightMultiplier = typography.lineHeightMultiplier,
            useSerifFont = typography.useSerifFont,
            density = typography.density,
            fontScale = typography.fontScale
        )
        synchronized(lock) { map[key] = measured }
    }

    fun clear() {
        synchronized(lock) { map.clear() }
    }

    internal fun size(): Int = synchronized(lock) { map.size }
}

internal val DefaultNovelMeasuredTextCache = NovelMeasuredTextCache()

internal class CachingNovelTextMeasurer(
    private val delegate: NovelTextMeasurer,
    private val typography: NovelTypographyKey,
    private val cache: NovelMeasuredTextCache = DefaultNovelMeasuredTextCache
) : NovelTextMeasurer {
    var uncachedMeasureCount: Int = 0
        private set

    override fun measure(
        text: AnnotatedString,
        maxWidthPx: Int,
        isCoverTitle: Boolean,
        isQuoteLine: Boolean
    ): MeasuredText {
        val rawText = text.text
        cache.get(
            text = rawText,
            isCoverTitle = isCoverTitle,
            isQuoteLine = isQuoteLine,
            maxWidthPx = maxWidthPx,
            typography = typography
        )?.let { return it }

        uncachedMeasureCount++
        val measured = delegate.measure(
            text = text,
            maxWidthPx = maxWidthPx,
            isCoverTitle = isCoverTitle,
            isQuoteLine = isQuoteLine
        )
        cache.put(
            text = rawText,
            isCoverTitle = isCoverTitle,
            isQuoteLine = isQuoteLine,
            maxWidthPx = maxWidthPx,
            typography = typography,
            measured = measured
        )
        return measured
    }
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
    val serverPageNumber: Int,
    val startBlockIndex: Int = 0
)

internal data class NovelPaginationSpec(
    val contentWidthPx: Int,
    val contentHeightPx: Int,
    val paragraphSpacingPx: Float,
    val coverHeaderHeightPx: Float,
    val floorDividerHeightPx: Float,
    val imagePlateHeightPx: Float
)

internal fun isStrictPrefixExtension(
    previousBlocks: List<NovelBlock>,
    currentBlocks: List<NovelBlock>
): Boolean {
    if (previousBlocks.isEmpty() || currentBlocks.size <= previousBlocks.size) return false
    for (i in previousBlocks.indices) {
        val prev = previousBlocks[i]
        val curr = currentBlocks[i]
        if (prev !== curr && prev != curr) return false
    }
    return true
}

private fun resolveIncrementalPaginationStart(
    blocks: List<NovelBlock>,
    spec: NovelPaginationSpec,
    previousBlocks: List<NovelBlock>?,
    previousPages: List<NovelPage>?,
    previousSpec: NovelPaginationSpec?,
    typographyUnchanged: Boolean
): Pair<List<NovelPage>, Int> {
    if (previousBlocks == null ||
        previousPages.isNullOrEmpty() ||
        previousSpec != spec ||
        !typographyUnchanged ||
        !isStrictPrefixExtension(previousBlocks, blocks)
    ) {
        return emptyList<NovelPage>() to 0
    }

    val appendedStartPostId = blocks[previousBlocks.size].postId
    var restartPageIdx = previousPages.lastIndex
    while (restartPageIdx > 0) {
        val candidate = previousPages[restartPageIdx]
        val firstItem = candidate.items.firstOrNull()
        val startsMidParagraph = firstItem is PageTextSlice && firstItem.isContinuation
        val prevPageHasMatchingHeader = previousPages[restartPageIdx - 1].items.any { item ->
            (item is PageCoverHeader || item is PageFloorDivider) && item.postId == appendedStartPostId
        }
        if (startsMidParagraph || prevPageHasMatchingHeader) {
            restartPageIdx--
        } else {
            break
        }
    }

    if (restartPageIdx <= 0) {
        return emptyList<NovelPage>() to 0
    }
    val startBlockIndex = previousPages[restartPageIdx].startBlockIndex.coerceIn(0, blocks.size)
    return previousPages.subList(0, restartPageIdx) to startBlockIndex
}

private class NovelPaginationEngine(
    private val blocks: List<NovelBlock>,
    private val spec: NovelPaginationSpec,
    private val measurer: NovelTextMeasurer,
    prefixPages: List<NovelPage> = emptyList(),
    private var blockIdx: Int = 0
) {
    private val maxWidthPx = spec.contentWidthPx.coerceAtLeast(1)
    private val maxHeightPx = spec.contentHeightPx.coerceAtLeast(1).toFloat()
    private val paragraphSpacing = spec.paragraphSpacingPx.coerceAtLeast(0f)

    private val pages = ArrayList<NovelPage>(prefixPages.size + 16).apply {
        addAll(prefixPages)
    }
    private val currentItems = mutableListOf<NovelPageItem>()
    private var currentPageStartBlockIndex = blockIdx
    private var usedHeightPx = 0f

    private var cachedParagraphIdx = -1
    private var cachedMeasured: MeasuredText? = null
    private var finished = false

    private fun measureParagraph(idx: Int, block: NovelParagraph): MeasuredText {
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

    private fun addItem(blockIndex: Int, item: NovelPageItem) {
        if (currentItems.isEmpty()) {
            currentPageStartBlockIndex = blockIndex
        }
        currentItems.add(item)
    }

    private fun flushPage() {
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
                serverPageNumber = first.pageNumber,
                startBlockIndex = currentPageStartBlockIndex
            )
        )
        currentItems.clear()
        usedHeightPx = 0f
    }

    private fun minFollowingHeightForHeader(headerIndex: Int, postId: String): Float {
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

    fun stepChunk(maxUncachedMeasurements: Int): Boolean {
        if (finished) return false
        val cachingMeasurer = measurer as? CachingNovelTextMeasurer
        val startUncached = cachingMeasurer?.uncachedMeasureCount ?: 0
        var fallbackMeasureCount = 0

        while (blockIdx < blocks.size) {
            val idx = blockIdx
            // A server page must wrap identically when opened alone and when surrounded
            // by other pages. Never let the preceding page consume its first few lines.
            if (currentItems.isNotEmpty() && currentItems.last().pageNumber != blocks[idx].pageNumber) {
                flushPage()
            }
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
                    addItem(idx, PageCoverHeader(header = block, heightPx = headerHeight))
                    usedHeightPx += headerHeight
                    fallbackMeasureCount++
                }

                is NovelFloorDivider -> {
                    val dividerHeight = spec.floorDividerHeightPx
                    val minFollowing = minFollowingHeightForHeader(idx, block.postId)
                    val remaining = maxHeightPx - usedHeightPx
                    if (currentItems.isNotEmpty() && dividerHeight + minFollowing > remaining) {
                        flushPage()
                    }
                    addItem(idx, PageFloorDivider(divider = block, heightPx = dividerHeight))
                    usedHeightPx += dividerHeight
                }

                is NovelImagePlate -> {
                    val plateHeight = spec.imagePlateHeightPx
                    val remaining = maxHeightPx - usedHeightPx
                    if (currentItems.isNotEmpty() && plateHeight > remaining) {
                        flushPage()
                    }
                    addItem(idx, PageImagePlate(plate = block, heightPx = plateHeight))
                    usedHeightPx += plateHeight
                }

                is NovelParagraph -> {
                    if (block.text.isEmpty()) {
                        // Suppress blank visual breaks at the very top of a page.
                        if (currentItems.isEmpty()) {
                            blockIdx++
                            continue
                        }
                        val measured = measureParagraph(idx, block)
                        val breakHeight = if (measured.totalHeightPx > 0f) {
                            measured.totalHeightPx
                        } else {
                            paragraphSpacing
                        }
                        val remaining = maxHeightPx - usedHeightPx
                        if (breakHeight > remaining) {
                            flushPage()
                            blockIdx++
                            continue
                        }
                        addItem(
                            idx,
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
                        blockIdx++
                        continue
                    }

                    val measured = measureParagraph(idx, block)
                    fallbackMeasureCount++
                    val lines = measured.lines
                    if (lines.isEmpty()) {
                        val remaining = maxHeightPx - usedHeightPx
                        if (currentItems.isNotEmpty() && measured.totalHeightPx > remaining) {
                            flushPage()
                        }
                        addItem(
                            idx,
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
                        blockIdx++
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
                        val sliceText = if (startLine == 0 && isFinalSlice) {
                            block.text
                        } else {
                            block.text.subSequence(sliceStart, sliceEnd)
                        }
                        val sliceHeight = if (isFinalSlice) {
                            (measured.totalHeightPx - baseBottomPx)
                                .coerceAtLeast(lines[fitIdx].bottomPx - baseBottomPx)
                        } else {
                            lines[fitIdx].bottomPx - baseBottomPx
                        }

                        addItem(
                            idx,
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

            blockIdx++
            val uncachedSoFar = if (cachingMeasurer != null) {
                cachingMeasurer.uncachedMeasureCount - startUncached
            } else {
                fallbackMeasureCount
            }
            if (uncachedSoFar >= maxUncachedMeasurements && blockIdx < blocks.size) {
                return true
            }
        }

        flushPage()
        finished = true
        return false
    }

    fun finish(): List<NovelPage> {
        if (!finished) {
            stepChunk(Int.MAX_VALUE)
        }
        return pages
    }
}

internal fun paginateNovelBlocks(
    blocks: List<NovelBlock>,
    spec: NovelPaginationSpec,
    measurer: NovelTextMeasurer
): List<NovelPage> {
    if (blocks.isEmpty()) return emptyList()
    return NovelPaginationEngine(blocks, spec, measurer).finish()
}

internal fun paginateNovelBlocksIncremental(
    blocks: List<NovelBlock>,
    spec: NovelPaginationSpec,
    measurer: NovelTextMeasurer,
    previousBlocks: List<NovelBlock>?,
    previousPages: List<NovelPage>?,
    previousSpec: NovelPaginationSpec?,
    typographyUnchanged: Boolean
): List<NovelPage> {
    if (blocks.isEmpty()) return emptyList()
    if (previousSpec == spec &&
        typographyUnchanged &&
        !previousPages.isNullOrEmpty() &&
        previousBlocks == blocks
    ) {
        return previousPages
    }
    val (prefixPages, startBlockIndex) = resolveIncrementalPaginationStart(
        blocks = blocks,
        spec = spec,
        previousBlocks = previousBlocks,
        previousPages = previousPages,
        previousSpec = previousSpec,
        typographyUnchanged = typographyUnchanged
    )
    return NovelPaginationEngine(
        blocks = blocks,
        spec = spec,
        measurer = measurer,
        prefixPages = prefixPages,
        blockIdx = startBlockIndex
    ).finish()
}

internal suspend fun paginateNovelBlocksCancellable(
    blocks: List<NovelBlock>,
    spec: NovelPaginationSpec,
    measurer: NovelTextMeasurer,
    previousBlocks: List<NovelBlock>? = null,
    previousPages: List<NovelPage>? = null,
    previousSpec: NovelPaginationSpec? = null,
    typographyUnchanged: Boolean = false,
    yieldEveryUncached: Int = 16
): List<NovelPage> {
    if (blocks.isEmpty()) return emptyList()
    if (previousSpec == spec &&
        typographyUnchanged &&
        !previousPages.isNullOrEmpty() &&
        previousBlocks == blocks
    ) {
        return previousPages
    }
    val (prefixPages, startBlockIndex) = resolveIncrementalPaginationStart(
        blocks = blocks,
        spec = spec,
        previousBlocks = previousBlocks,
        previousPages = previousPages,
        previousSpec = previousSpec,
        typographyUnchanged = typographyUnchanged
    )
    val engine = NovelPaginationEngine(
        blocks = blocks,
        spec = spec,
        measurer = measurer,
        prefixPages = prefixPages,
        blockIdx = startBlockIndex
    )
    val budget = yieldEveryUncached.coerceAtLeast(1)
    while (engine.stepChunk(budget)) {
        yield()
    }
    return engine.finish()
}

internal fun computeNovelPageKeys(pages: List<NovelPage>): List<String> {
    if (pages.isEmpty()) return emptyList()
    val seenCounts = HashMap<String, Int>(pages.size)
    val keys = ArrayList<String>(pages.size)
    for (page in pages) {
        val baseKey = "${page.anchorPostId}:${page.anchorCharOffset}"
        val occurrence = seenCounts[baseKey] ?: 0
        seenCounts[baseKey] = occurrence + 1
        keys.add(if (occurrence == 0) baseKey else "$baseKey#$occurrence")
    }
    return keys
}

/** Keep the character offset paired with the same real floor, even after a promo. */
internal fun NovelPage.readerAnchor(): Pair<String, Int>? {
    val first = items.firstOrNull { it.postId.isNotBlank() && it.postId != "9999999" } ?: return null
    val offset = when (first) {
        is PageTextSlice -> first.charOffsetInPost.coerceAtLeast(0)
        is PageImagePlate -> Int.MAX_VALUE
        is PageCoverHeader, is PageFloorDivider -> 0
    }
    return first.postId to offset
}

internal fun findPageIndexForAnchor(
    pages: List<NovelPage>,
    postId: String?,
    charOffset: Int = 0,
    fallbackServerPage: Int? = null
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
        fallbackServerPage != null -> pages.indexOfFirst { page ->
            page.items.any { it.pageNumber == fallbackServerPage && it.postId != "9999999" }
        }.coerceAtLeast(0)
        else -> 0
    }
}
