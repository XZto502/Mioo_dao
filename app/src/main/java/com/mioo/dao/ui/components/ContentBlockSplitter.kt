package com.mioo.dao.ui.components

import com.mioo.dao.utils.DiceRoll
import java.util.concurrent.ConcurrentHashMap

/** Replace only resolved references, in source order; unresolved links remain clickable. */
object ContentBlockSplitter {
    private const val MAX_SPLIT_CACHE_ENTRIES = 512

    private data class SplitCacheKey(val rawHtml: String, val quotes: List<PostData>)

    private val splitFastRead = ConcurrentHashMap<SplitCacheKey, List<PostContentBlock>>(128)
    private val splitLruLock = Any()
    private val splitLru = LinkedHashMap<SplitCacheKey, List<PostContentBlock>>(128, 0.75f, true)
    private val reference = Regex(
        """(?:<(?:font|a)\b[^>]*>)*[ \t]*(?:&gt;&gt;|>>)(?:No\.)?(\d+)(?!\d)[ \t]*(?:</(?:font|a)>)*|(?<![A-Za-z0-9])(?<bare>\d{8})(?![A-Za-z0-9])""",
        RegexOption.IGNORE_CASE)
    private val edgeBreaks = Regex("""^(?:\s|<br\s*/?>)+|(?:\s|<br\s*/?>)+$""", RegexOption.IGNORE_CASE)
    private val spoilers = Regex(
        """\[h\][\s\S]*?\[/h\]|<span\b(?=[^>]*\bclass\s*=\s*["'][^"']*\bh(?:-hidden-text)?\b[^"']*["'])[^>]*>[\s\S]*?</span\s*>""",
        RegexOption.IGNORE_CASE
    )
    private val excluded = Regex(
        """<a\b[^>]*>[\s\S]*?</a\s*>|<[^>]*>|https?://[^\s<>"']+""",
        RegexOption.IGNORE_CASE
    )

    /** Regex matches and queried offsets both arrive in source order. */
    private class RangeCursor(ranges: Sequence<IntRange>) {
        private val iterator = ranges.iterator()
        private var current: IntRange? = null

        fun contains(offset: Int): Boolean {
            while (current == null || current!!.last < offset) {
                if (!iterator.hasNext()) return false
                current = iterator.next()
            }
            return offset in current!!
        }
    }

    private fun mayContainReference(html: String): Boolean =
        html.indexOf(">>") >= 0 ||
            html.indexOf("&gt;&gt;", ignoreCase = true) >= 0 ||
            hasEightConsecutiveDigits(html)

    private fun references(html: String): Sequence<Pair<IntRange, String>> = sequence {
        if (!mayContainReference(html)) return@sequence
        val hidden = if (html.indexOf("[h]", ignoreCase = true) >= 0 ||
            html.indexOf("<span", ignoreCase = true) >= 0
        ) {
            RangeCursor(spoilers.findAll(html).map { it.range })
        } else null
        var ignored: RangeCursor? = null
        var diceIgnored: RangeCursor? = null
        for (match in reference.findAll(html)) {
            val bare = match.groups["bare"]
            if (hidden != null && hidden.contains(match.range.first)) continue
            if (bare != null) {
                val ignoredCursor = ignored ?: RangeCursor(excluded.findAll(html).map { it.range }).also {
                    ignored = it
                }
                if (ignoredCursor.contains(bare.range.first)) continue
                val diceCursor = diceIgnored ?: RangeCursor(DiceRoll.findHtmlRanges(html).asSequence()).also {
                    diceIgnored = it
                }
                if (diceCursor.contains(bare.range.first)) continue
            }
            yield(match.range to (bare?.value ?: match.groupValues[1]))
        }
    }

    fun quoteIds(html: String): List<String> =
        if (!mayContainReference(html)) emptyList() else references(html).map { it.second }.toList()

    fun split(rawHtml: String, quotes: List<PostData>): List<PostContentBlock> {
        if (quotes.isEmpty()) {
            return listOf(PostContentBlock.Text(normalizePostHtmlSource(rawHtml)))
        }
        val key = SplitCacheKey(rawHtml, quotes)
        splitFastRead[key]?.let { return it }
        val result = computeSplit(rawHtml, quotes)
        synchronized(splitLruLock) {
            splitLru[key] = result
            splitFastRead[key] = result
            if (splitLru.size > MAX_SPLIT_CACHE_ENTRIES) {
                val it = splitLru.entries.iterator()
                while (it.hasNext() && splitLru.size > MAX_SPLIT_CACHE_ENTRIES) {
                    val eldest = it.next()
                    splitFastRead.remove(eldest.key)
                    it.remove()
                }
            }
        }
        return result
    }

    private fun computeSplit(rawHtml: String, quotes: List<PostData>): List<PostContentBlock> {
        val html = normalizePostHtmlSource(rawHtml)
        if (!mayContainReference(html)) return listOf(PostContentBlock.Text(html))
        val resolved = quotes.associateBy { it.id }
        val blocks = mutableListOf<PostContentBlock>()
        var cursor = 0
        fun addText(text: String) {
            val trimmed = text.replace(edgeBreaks, "")
            if (trimmed.isNotBlank()) blocks.add(PostContentBlock.Text(trimmed))
        }
        for ((range, id) in references(html)) {
            val quote = resolved[id] ?: continue
            addText(html.substring(cursor, range.first))
            blocks.add(PostContentBlock.Quote(quote))
            cursor = range.last + 1
        }
        if (cursor == 0) return listOf(PostContentBlock.Text(html))
        addText(html.substring(cursor))
        return blocks
    }
}
