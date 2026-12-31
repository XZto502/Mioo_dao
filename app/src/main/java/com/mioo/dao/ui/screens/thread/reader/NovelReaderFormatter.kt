package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.decodeHtmlEntities
import com.mioo.dao.ui.components.parseHtmlToAnnotatedString
import com.mioo.dao.ui.components.stripRemainingHtmlTags
import com.mioo.dao.ui.components.withBareThreadLinks
import com.mioo.dao.utils.DiceRulePreset

@Immutable
sealed interface NovelBlock {
    val postId: String
    val floorIndex: Int
    val pageNumber: Int
}

@Immutable
data class NovelCoverHeader(
    override val postId: String,
    override val floorIndex: Int,
    override val pageNumber: Int,
    val title: String,
    val metaLine: String
) : NovelBlock

@Immutable
data class NovelFloorDivider(
    override val postId: String,
    override val floorIndex: Int,
    override val pageNumber: Int,
    val label: String,
    val isPo: Boolean
) : NovelBlock

@Immutable
data class NovelParagraph(
    override val postId: String,
    override val floorIndex: Int,
    override val pageNumber: Int,
    val charOffsetInPost: Int,
    val text: AnnotatedString,
    val isQuoteLine: Boolean = false,
    val preserveLeadingSpaces: Boolean = false
) : NovelBlock

@Immutable
data class NovelImagePlate(
    override val postId: String,
    override val floorIndex: Int,
    override val pageNumber: Int,
    val imageUrl: String,
    val caption: String
) : NovelBlock

@Immutable
data class NovelSourcePost(
    val post: PostData,
    val floorIndex: Int,
    val pageNumber: Int,
    val isMainPost: Boolean,
    val previewSnippet: String = ""
)

internal data class NovelParagraphSegment(
    val charOffset: Int,
    val text: AnnotatedString,
    val isQuoteLine: Boolean,
    val preserveLeadingSpaces: Boolean
)

private data class NovelFloorPreviewCacheKey(
    val postId: String,
    val content: String,
    val imageUrl: String?,
    val maxChars: Int
)

internal class NovelFloorPreviewCache(private val maxCapacity: Int = 2048) {
    private val lock = Any()
    private val map = object : LinkedHashMap<NovelFloorPreviewCacheKey, String>(256, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<NovelFloorPreviewCacheKey, String>?
        ): Boolean = size > maxCapacity
    }

    fun getOrCompute(post: PostData, maxChars: Int = 34): String {
        val key = NovelFloorPreviewCacheKey(
            postId = post.id,
            content = post.content,
            imageUrl = post.imageUrl,
            maxChars = maxChars
        )
        synchronized(lock) {
            map[key]?.let { return it }
        }
        val computed = extractFloorPreviewSnippet(post, maxChars = maxChars)
        synchronized(lock) {
            map[key] = computed
        }
        return computed
    }

    fun clear() {
        synchronized(lock) { map.clear() }
    }
}

internal val DefaultNovelFloorPreviewCache = NovelFloorPreviewCache()

internal data class NovelPostBlockCacheKey(
    val postId: String,
    val content: String,
    val title: String?,
    val name: String?,
    val userHash: String,
    val createdAt: String,
    val imageUrl: String?,
    val isPo: Boolean,
    val isOp: Boolean,
    val indentFirstLine: Boolean,
    val accentColorArgb: Int,
    val greenTextColorArgb: Int,
    val isDark: Boolean,
    val dicePreset: DiceRulePreset?
)

internal data class CachedNovelPostBlocks(
    val floorIndex: Int,
    val pageNumber: Int,
    val coverHeader: NovelCoverHeader?,
    val floorDivider: NovelFloorDivider?,
    val paragraphs: List<NovelParagraph>,
    val imagePlate: NovelImagePlate?
)

internal class NovelPostBlockCache(private val maxCapacity: Int = 512) {
    private val lock = Any()
    private val map = object : LinkedHashMap<NovelPostBlockCacheKey, CachedNovelPostBlocks>(128, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<NovelPostBlockCacheKey, CachedNovelPostBlocks>?
        ): Boolean = size > maxCapacity
    }

    var hitCount: Long = 0L
        private set
    var missCount: Long = 0L
        private set

    fun get(key: NovelPostBlockCacheKey): CachedNovelPostBlocks? = synchronized(lock) {
        val entry = map[key]
        if (entry != null) {
            hitCount++
        } else {
            missCount++
        }
        entry
    }

    fun put(key: NovelPostBlockCacheKey, value: CachedNovelPostBlocks) {
        synchronized(lock) {
            map[key] = value
        }
    }

    fun size(): Int = synchronized(lock) { map.size }

    fun clear() {
        synchronized(lock) {
            map.clear()
            hitCount = 0L
            missCount = 0L
        }
    }
}

internal val DefaultNovelPostBlockCache = NovelPostBlockCache()

private val ASCII_ART_RUN_REGEX = Regex("""([-=*_─━═~#])\1{2,}|[\u2500-\u257F]{3,}""")
private val DIRECTORY_BR_REGEX = Regex("(?i)<br\\s*/?>")
private val DIRECTORY_WHITESPACE_REGEX = Regex("[\\s\\u3000\\u00A0]+")

private const val FULL_WIDTH_INDENT = "\u3000\u3000"

/**
 * Extracts a concise single-line floor preview snippet for the novel reader's directory list.
 */
internal fun extractFloorPreviewSnippet(post: PostData, maxChars: Int = 34): String {
    val withSpaces = if (post.content.indexOf('<') >= 0) {
        post.content.replace(DIRECTORY_BR_REGEX, " ").stripRemainingHtmlTags()
    } else {
        post.content
    }
    val decoded = withSpaces.decodeHtmlEntities()
    val cleaned = decoded.replace(DIRECTORY_WHITESPACE_REGEX, " ").trim()
    val hasImage = !post.imageUrl.isNullOrBlank()
    val preview = when {
        hasImage && cleaned.isEmpty() -> "[附图]"
        hasImage -> "[图] $cleaned"
        cleaned.isEmpty() -> "（无正文）"
        else -> cleaned
    }
    val limit = maxChars.coerceAtLeast(1)
    return if (preview.length > limit) {
        preview.take(limit) + "…"
    } else {
        preview
    }
}

/**
 * Returns true when a raw paragraph line represents normal prose that should receive
 * a standard two-em Chinese first-line indent.
 */
internal fun shouldIndentNovelParagraph(line: String): Boolean {
    if (line.isBlank()) return false
    if (line.startsWith('\u3000') || line.startsWith('\t')) return false
    var leadingSpaceCount = 0
    for (ch in line) {
        if (ch == ' ' || ch == '\u00A0') {
            leadingSpaceCount++
            if (leadingSpaceCount >= 2) return false
        } else {
            break
        }
    }
    val trimmed = line.trimStart()
    if (trimmed.startsWith('>')) return false
    if (trimmed.startsWith('[') || trimmed.startsWith('【')) return false
    if (trimmed.startsWith("- ") ||
        trimmed.startsWith('•') ||
        trimmed.startsWith('·') ||
        trimmed.startsWith('—') ||
        trimmed.startsWith('※')
    ) {
        return false
    }
    if (ASCII_ART_RUN_REGEX.containsMatchIn(trimmed)) return false
    return true
}

/**
 * Splits a parsed [AnnotatedString] by `\n`, collapsing consecutive blank lines down to a
 * single empty visual break and trimming leading/trailing empty paragraphs while keeping all
 * [SpanStyle] and string annotations aligned.
 */
internal fun splitAnnotatedIntoParagraphs(
    annotated: AnnotatedString,
    indentFirstLine: Boolean
): List<Pair<Int, AnnotatedString>> =
    splitAnnotatedIntoParagraphsWithMeta(annotated, indentFirstLine).map { it.charOffset to it.text }

/**
 * Single-pass paragraph splitter returning aligned [AnnotatedString] slices along with
 * quote/indentation metadata so callers do not re-slice lines or re-run regex checks.
 */
internal fun splitAnnotatedIntoParagraphsWithMeta(
    annotated: AnnotatedString,
    indentFirstLine: Boolean
): List<NovelParagraphSegment> {
    val rawText = annotated.text
    if (rawText.isEmpty()) return emptyList()

    val rawLines = mutableListOf<Pair<Int, Int>>()
    var lineStart = 0
    val len = rawText.length
    while (lineStart <= len) {
        val nl = rawText.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) len else nl
        rawLines.add(lineStart to lineEnd)
        if (nl < 0) break
        lineStart = nl + 1
    }

    val firstContentIdx = rawLines.indexOfFirst { (s, e) -> !isRangeBlank(rawText, s, e) }
    if (firstContentIdx < 0) return emptyList()
    val lastContentIdx = rawLines.indexOfLast { (s, e) -> !isRangeBlank(rawText, s, e) }

    val result = ArrayList<NovelParagraphSegment>(lastContentIdx - firstContentIdx + 1)
    var previousWasBlank = false
    for (i in firstContentIdx..lastContentIdx) {
        val (start, end) = rawLines[i]
        if (isRangeBlank(rawText, start, end)) {
            if (!previousWasBlank) {
                result.add(
                    NovelParagraphSegment(
                        charOffset = start,
                        text = AnnotatedString(""),
                        isQuoteLine = false,
                        preserveLeadingSpaces = false
                    )
                )
                previousWasBlank = true
            }
            continue
        }
        previousWasBlank = false
        val rawLine = rawText.substring(start, end)
        val trimmed = rawLine.trimStart()
        val isQuote = trimmed.startsWith('>')
        val hasLeading = hasAuthoredLeadingSpace(rawLine)
        var asciiArtMatch: Boolean? = null
        fun hasAsciiArt(): Boolean {
            val existing = asciiArtMatch
            if (existing != null) return existing
            return ASCII_ART_RUN_REGEX.containsMatchIn(trimmed).also { asciiArtMatch = it }
        }

        val shouldIndent = if (!indentFirstLine || isQuote || hasUnindentedLinePrefix(rawLine, trimmed)) {
            false
        } else {
            !hasAsciiArt()
        }
        val preserveLeading = hasLeading || hasAsciiArt()

        val slice = annotated.subSequence(start, end)
        val paragraph = if (shouldIndent) {
            buildAnnotatedString {
                append(FULL_WIDTH_INDENT)
                append(slice)
            }
        } else {
            slice
        }
        result.add(
            NovelParagraphSegment(
                charOffset = start,
                text = paragraph,
                isQuoteLine = isQuote,
                preserveLeadingSpaces = preserveLeading
            )
        )
    }
    return result
}

private fun hasUnindentedLinePrefix(rawLine: String, trimmed: String): Boolean {
    if (rawLine.startsWith('\u3000') || rawLine.startsWith('\t')) return true
    var leadingSpaceCount = 0
    for (ch in rawLine) {
        if (ch == ' ' || ch == '\u00A0') {
            leadingSpaceCount++
            if (leadingSpaceCount >= 2) return true
        } else {
            break
        }
    }
    if (trimmed.startsWith('[' ) || trimmed.startsWith('【')) return true
    return trimmed.startsWith("- ") ||
        trimmed.startsWith('•') ||
        trimmed.startsWith('·') ||
        trimmed.startsWith('—') ||
        trimmed.startsWith('※')
}

private fun isRangeBlank(text: String, start: Int, end: Int): Boolean {
    for (i in start until end) {
        if (!text[i].isWhitespace()) return false
    }
    return true
}

private fun hasAuthoredLeadingSpace(rawLine: String): Boolean {
    val first = rawLine.firstOrNull() ?: return false
    return first == ' ' || first == '\u00A0' || first == '\t' || first == '\u3000'
}

internal fun buildNovelBlocks(
    posts: List<NovelSourcePost>,
    quoteLinkColor: Color,
    greenTextColor: Color,
    darkTheme: Boolean,
    indentFirstLine: Boolean,
    showFloorMeta: Boolean,
    dicePreset: DiceRulePreset? = DiceRulePreset.NEUTRAL_DEFAULT,
    cache: NovelPostBlockCache = DefaultNovelPostBlockCache
): List<NovelBlock> {
    if (posts.isEmpty()) return emptyList()
    val accentArgb = quoteLinkColor.toArgb()
    val greenArgb = greenTextColor.toArgb()
    val blocks = ArrayList<NovelBlock>(posts.size * 3)
    for (sourcePost in posts) {
        val post = sourcePost.post
        val cacheKey = NovelPostBlockCacheKey(
            postId = post.id,
            content = post.content,
            title = post.title,
            name = post.userName,
            userHash = post.userId,
            createdAt = post.createdAt,
            imageUrl = post.imageUrl,
            isPo = post.isPo,
            isOp = sourcePost.isMainPost,
            indentFirstLine = indentFirstLine,
            accentColorArgb = accentArgb,
            greenTextColorArgb = greenArgb,
            isDark = darkTheme,
            dicePreset = dicePreset
        )

        val cached = cache.get(cacheKey) ?: run {
            val coverHeader = if (sourcePost.isMainPost) {
                val title = post.displayTitle.ifBlank { "No.${post.id}" }
                val metaLine = buildString {
                    append("No.").append(post.id)
                    if (post.userId.isNotBlank()) {
                        append(" · ").append(post.userId)
                    }
                    if (post.createdAt.isNotBlank()) {
                        append(" · ").append(post.createdAt)
                    }
                }
                NovelCoverHeader(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    title = title,
                    metaLine = metaLine
                )
            } else {
                null
            }

            val floorDivider = if (!sourcePost.isMainPost) {
                val baseLabel = when {
                    post.isPo -> "No.${post.id} · PO"
                    post.userId.isNotBlank() -> "No.${post.id} · ${post.userId}"
                    else -> "No.${post.id}"
                }
                val label = if (post.displayTitle.isNotEmpty()) {
                    "$baseLabel · ${post.displayTitle}"
                } else {
                    baseLabel
                }
                NovelFloorDivider(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    label = label,
                    isPo = post.isPo
                )
            } else {
                null
            }

            val parsed = parseHtmlToAnnotatedString(
                html = post.content,
                quoteLinkColor = quoteLinkColor,
                defaultGreenColor = greenTextColor,
                darkTheme = darkTheme,
                dicePreset = dicePreset
            ).annotated.withBareThreadLinks(quoteLinkColor)

            val segments = splitAnnotatedIntoParagraphsWithMeta(parsed, indentFirstLine = indentFirstLine)
            val paragraphs = ArrayList<NovelParagraph>(segments.size)
            for (segment in segments) {
                paragraphs.add(
                    NovelParagraph(
                        postId = post.id,
                        floorIndex = sourcePost.floorIndex,
                        pageNumber = sourcePost.pageNumber,
                        charOffsetInPost = segment.charOffset,
                        text = segment.text,
                        isQuoteLine = segment.isQuoteLine,
                        preserveLeadingSpaces = segment.preserveLeadingSpaces
                    )
                )
            }

            val imageUrl = post.imageUrl
            val imagePlate = if (!imageUrl.isNullOrBlank()) {
                NovelImagePlate(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    imageUrl = imageUrl,
                    caption = "附图 · No.${post.id}"
                )
            } else {
                null
            }

            CachedNovelPostBlocks(
                floorIndex = sourcePost.floorIndex,
                pageNumber = sourcePost.pageNumber,
                coverHeader = coverHeader,
                floorDivider = floorDivider,
                paragraphs = paragraphs,
                imagePlate = imagePlate
            ).also { cache.put(cacheKey, it) }
        }

        val samePosition = cached.floorIndex == sourcePost.floorIndex &&
            cached.pageNumber == sourcePost.pageNumber
        cached.coverHeader?.let { header ->
            blocks.add(
                if (samePosition) header
                else header.copy(floorIndex = sourcePost.floorIndex, pageNumber = sourcePost.pageNumber)
            )
        }
        if (showFloorMeta) {
            cached.floorDivider?.let { divider ->
                blocks.add(
                    if (samePosition) divider
                    else divider.copy(floorIndex = sourcePost.floorIndex, pageNumber = sourcePost.pageNumber)
                )
            }
        }
        if (samePosition) {
            blocks.addAll(cached.paragraphs)
        } else {
            for (para in cached.paragraphs) {
                blocks.add(para.copy(floorIndex = sourcePost.floorIndex, pageNumber = sourcePost.pageNumber))
            }
        }
        cached.imagePlate?.let { plate ->
            blocks.add(
                if (samePosition) plate
                else plate.copy(floorIndex = sourcePost.floorIndex, pageNumber = sourcePost.pageNumber)
            )
        }
    }
    return blocks
}
