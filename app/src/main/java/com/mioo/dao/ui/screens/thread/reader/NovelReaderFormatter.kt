package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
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
    val isMainPost: Boolean
)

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
): List<Pair<Int, AnnotatedString>> {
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

    val result = ArrayList<Pair<Int, AnnotatedString>>(lastContentIdx - firstContentIdx + 1)
    var previousWasBlank = false
    for (i in firstContentIdx..lastContentIdx) {
        val (start, end) = rawLines[i]
        if (isRangeBlank(rawText, start, end)) {
            if (!previousWasBlank) {
                result.add(start to AnnotatedString(""))
                previousWasBlank = true
            }
            continue
        }
        previousWasBlank = false
        val rawLine = rawText.substring(start, end)
        val slice = annotated.subSequence(start, end)
        val paragraph = if (indentFirstLine && shouldIndentNovelParagraph(rawLine)) {
            buildAnnotatedString {
                append(FULL_WIDTH_INDENT)
                append(slice)
            }
        } else {
            slice
        }
        result.add(start to paragraph)
    }
    return result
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
    dicePreset: DiceRulePreset? = DiceRulePreset.NEUTRAL_DEFAULT
): List<NovelBlock> {
    if (posts.isEmpty()) return emptyList()
    val blocks = ArrayList<NovelBlock>(posts.size * 3)
    for (sourcePost in posts) {
        val post = sourcePost.post
        if (sourcePost.isMainPost) {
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
            blocks.add(
                NovelCoverHeader(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    title = title,
                    metaLine = metaLine
                )
            )
        } else if (showFloorMeta) {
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
            blocks.add(
                NovelFloorDivider(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    label = label,
                    isPo = post.isPo
                )
            )
        }

        val parsed = parseHtmlToAnnotatedString(
            html = post.content,
            quoteLinkColor = quoteLinkColor,
            defaultGreenColor = greenTextColor,
            darkTheme = darkTheme,
            dicePreset = dicePreset
        ).annotated.withBareThreadLinks(quoteLinkColor)

        val paragraphs = splitAnnotatedIntoParagraphs(parsed, indentFirstLine = indentFirstLine)
        for ((charOffset, paragraphText) in paragraphs) {
            val rawEnd = parsed.text.indexOf('\n', charOffset).let { if (it < 0) parsed.text.length else it }
            val rawLine = if (charOffset <= rawEnd) parsed.text.substring(charOffset, rawEnd) else ""
            val isQuote = rawLine.trimStart().startsWith('>')
            val preserveLeading = rawLine.isNotEmpty() &&
                (hasAuthoredLeadingSpace(rawLine) || ASCII_ART_RUN_REGEX.containsMatchIn(rawLine))
            blocks.add(
                NovelParagraph(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    charOffsetInPost = charOffset,
                    text = paragraphText,
                    isQuoteLine = isQuote,
                    preserveLeadingSpaces = preserveLeading
                )
            )
        }

        val imageUrl = post.imageUrl
        if (!imageUrl.isNullOrBlank()) {
            blocks.add(
                NovelImagePlate(
                    postId = post.id,
                    floorIndex = sourcePost.floorIndex,
                    pageNumber = sourcePost.pageNumber,
                    imageUrl = imageUrl,
                    caption = "附图 · No.${post.id}"
                )
            )
        }
    }
    return blocks
}
