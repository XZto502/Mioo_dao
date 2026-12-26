package com.mioo.dao.ui.components

import com.mioo.dao.utils.openUrlWithCustomTabs
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ParagraphStyle
import com.mioo.dao.ui.theme.readingBodyStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.utils.DiceBadgeSpec
import com.mioo.dao.utils.DiceLevel
import com.mioo.dao.utils.DiceRulePreset
import com.mioo.dao.utils.DiceRoll
import java.util.regex.Pattern

private val HTML_TAG_REGEX = Regex("<[^>]+>")
private val READING_PARAGRAPH_GAP_REGEX = Regex("\n\n")
private val COMPACT_PREVIEW_BREAKS_REGEX = Regex("(\\r?\\n\\s*){2,}")
private val BARE_THREAD_ID = Regex("(?<![A-Za-z0-9])\\d{8}(?![A-Za-z0-9])")
private val BR_TAG_REGEX = Regex("(?i)[ \\t]*<br\\s*/?>[ \\t]*")
private val PARAGRAPH_BREAKS = Regex("\\n[ \\t]*(?:\\n[ \\t]*)+")
private val KAOMOJI_PATTERN = Regex("""\([^()\n]{1,32}\)|\|[^|\n]{1,16}\)""")
private val KAOMOJI_FACE_MARKS = Regex("[ﾟ∀。´ヮゝωДдಠ益ಥ╥≧≦]")
private val KAOMOJI_PROSE = Regex("[\u3400-\u9fffA-Za-z0-9]")
private val PLAIN_URL_REGEX = Regex(
    """https?://[^\s<>"'\u3000-\u303F\uFF00-\uFFEF\u4E00-\u9FFF]+""",
    RegexOption.IGNORE_CASE
)
private val HTML_PATTERN = Pattern.compile(
    "(?:<font\\s+color=\"([^\"]+)\"[^>]*>(.*?)</font>)|" +
        "(?:<span\\s+style=\"[^\"]*color:\\s*([^;\"]+)[^\"]*\"[^>]*>(.*?)</span>)|" +
        "(?:<a\\s+href=\"([^\"]+)\"[^>]*>(.*?)</a>)|" +
        "(>>(?:No\\.)?(\\d+))",
    Pattern.CASE_INSENSITIVE or Pattern.DOTALL
)

fun String.decodeHtmlEntities(): String {
    if (indexOf('&') < 0) return this
    val once = decodeHtmlEntitiesOnce()
    return if (once != this && once.indexOf('&') >= 0) once.decodeHtmlEntitiesOnce() else once
}

private fun String.decodeHtmlEntitiesOnce(): String {
    val out = StringBuilder(length)
    var i = 0
    val n = length
    while (i < n) {
        val c = this[i]
        if (c != '&') {
            out.append(c)
            i++
            continue
        }
        val named = when {
            startsWith("&amp;", i) -> 5 to '&'
            startsWith("&gt;", i) -> 4 to '>'
            startsWith("&lt;", i) -> 4 to '<'
            startsWith("&quot;", i) -> 6 to '"'
            startsWith("&apos;", i) -> 6 to '\''
            startsWith("&nbsp;", i) -> 6 to ' '
            startsWith("&middot;", i) -> 8 to '·'
            startsWith("&bull;", i) -> 6 to '•'
            else -> null
        }
        if (named != null) {
            i += named.first
            out.append(named.second)
            continue
        }
        if (startsWith("&#", i)) {
            val semi = indexOf(';', i + 2)
            if (semi > i && semi - i <= 12) {
                val body = substring(i + 2, semi)
                val code = when {
                    body.startsWith("x") || body.startsWith("X") -> body.drop(1).toIntOrNull(16)
                    else -> body.toIntOrNull()
                }
                if (code != null && code in 1..0x10FFFF) {
                    i = semi + 1
                    if (code == 160) {
                        out.append(' ')
                    } else if (code <= 0xFFFF) {
                        out.append(code.toChar())
                    } else {
                        out.append(String(Character.toChars(code)))
                    }
                    continue
                }
            }
        }
        out.append(c)
        i++
    }
    return out.toString()
}

/**
 * Strips ALL remaining HTML tags that were not matched by the main regex.
 * This prevents any raw <xxx> tags from leaking into the displayed text.
 */
fun String.stripRemainingHtmlTags(): String {
    val lt = indexOf('<')
    if (lt < 0) return this
    // Fast path for short residual snippets without nested tags
    val gt = indexOf('>', lt)
    if (gt < 0) return this
    if (indexOf('<', gt + 1) < 0) {
        // Single tag only — avoid full regex
        return removeRange(lt, gt + 1)
    }
    return replace(HTML_TAG_REGEX, "")
}

/**
 * Parsed X-Island HTML comments into a styled Compose AnnotatedString.
 * [dicePreset] 非空时扫描正文骰点并生成内联胶囊。默认纯色；安科/CoC 才上金/红。
 */
internal fun hasEightConsecutiveDigits(text: CharSequence): Boolean {
    var run = 0
    for (i in 0 until text.length) {
        if (text[i] in '0'..'9') {
            run++
            if (run == 8) return true
        } else {
            run = 0
        }
    }
    return false
}

private fun hasHtmlTag(text: String): Boolean {
    var pos = text.indexOf('<')
    while (pos >= 0) {
        val gt = text.indexOf('>', pos + 1)
        if (gt < 0) return false
        if (gt > pos + 1) return true
        pos = text.indexOf('<', gt + 1)
    }
    return false
}

internal fun normalizePostHtmlSource(html: String): String {
    val hasTag = hasHtmlTag(html)
    return if (hasTag) {
        if (html.indexOf('\r') < 0 && html.indexOf('\n') < 0) html
        else html.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
    } else {
        if (html.indexOf('\r') < 0) html
        else html.replace("\r\n", "\n").replace('\r', '\n')
    }
}
fun parseHtmlToAnnotatedString(
    html: String,
    quoteLinkColor: Color,
    defaultGreenColor: Color = Color(0xFF789922),
    darkTheme: Boolean = false,
    dicePreset: DiceRulePreset? = null
): ParsedContent {
    val source = normalizePostHtmlSource(html)
    val step1 = if (source.indexOf('<') >= 0) source.replace(BR_TAG_REGEX, "\n") else source
    val cleaned = if (step1.indexOf('&') >= 0) step1.decodeHtmlEntities() else step1
    val ctx = dicePreset?.let { DiceParseCtx(preset = it) }
    val mayHaveSpoilers = cleaned.contains("[h]", ignoreCase = true) || cleaned.contains("<span", ignoreCase = true)
    val annotated = buildAnnotatedString {
        if (!mayHaveSpoilers) {
            appendHtmlFragment(cleaned, quoteLinkColor, defaultGreenColor, darkTheme, ctx)
        } else {
            var cursor = 0
            SPOILER_PATTERN.findAll(cleaned).forEachIndexed { index, match ->
                appendHtmlFragment(cleaned.substring(cursor, match.range.first), quoteLinkColor, defaultGreenColor, darkTheme, ctx)
                val start = length
                // Avoid inline dice exposing the hidden content before it is revealed.
                appendHtmlFragment(match.groups[1]?.value ?: match.groups[2]!!.value, quoteLinkColor, defaultGreenColor, darkTheme, null)
                if (length > start) addStringAnnotation("SPOILER", index.toString(), start, length)
                cursor = match.range.last + 1
            }
            appendHtmlFragment(cleaned.substring(cursor), quoteLinkColor, defaultGreenColor, darkTheme, ctx)
        }
    }
    val text = annotated.text
    val firstNonWs = text.indexOfFirst { it !in "\n\r \t" }
    val trimmed = if (firstNonWs < 0) {
        AnnotatedString("")
    } else {
        val lastNonWs = text.indexOfLast { it !in "\n\r \t" }
        val newlineAfterFirst = text.indexOf('\n', firstNonWs)
        val isMultiline = newlineAfterFirst in 0 until lastNonWs
        val first = if (isMultiline) {
            // Preserve leading horizontal indentation on the first non-blank line of multi-line ASCII art.
            text.lastIndexOf('\n', firstNonWs - 1) + 1
        } else {
            firstNonWs
        }
        annotated.subSequence(first, lastNonWs + 1)
    }
    val hasLinks = trimmed.hasStringAnnotations("LINK_CLICK", 0, trimmed.length)
    val hasSpoilers = trimmed.hasStringAnnotations("SPOILER", 0, trimmed.length)
    val badges = ctx?.badges ?: emptyList()
    val hasInteractive = hasLinks || hasSpoilers || badges.isNotEmpty() || trimmed.hasAnyInteractiveAnnotation()
    return ParsedContent(
        annotated = trimmed,
        diceBadges = badges,
        hasLinks = hasLinks,
        hasSpoilers = hasSpoilers,
        hasInteractiveSpans = hasInteractive
    )
}

private fun AnnotatedString.hasAnyInteractiveAnnotation(): Boolean =
    hasStringAnnotations("QUOTE_CLICK", 0, length) ||
        hasStringAnnotations("LINK_CLICK", 0, length) ||
        hasStringAnnotations("BARE_THREAD", 0, length) ||
        hasStringAnnotations("DICE_CLICK", 0, length) ||
        hasStringAnnotations("DICE_POST_CLICK", 0, length) ||
        hasStringAnnotations("SPOILER", 0, length)

private val SPOILER_PATTERN = Regex(
    """\[h\]([\s\S]*?)\[/h\]|<span\b(?=[^>]*\bclass\s*=\s*["'][^"']*\bh(?:-hidden-text)?\b[^"']*["'])[^>]*>([\s\S]*?)</span\s*>""",
    RegexOption.IGNORE_CASE
)

private fun AnnotatedString.Builder.appendHtmlFragment(
    fragment: String, quoteLinkColor: Color, defaultGreenColor: Color,
    darkTheme: Boolean, ctx: DiceParseCtx?
) {
        if (fragment.isEmpty()) return
        if (fragment.indexOf('<') < 0 && fragment.indexOf(">>") < 0) {
            appendPlain(fragment, null, quoteLinkColor, ctx)
            return
        }
        val matcher = HTML_PATTERN.matcher(fragment)

        var lastIndex = 0
        while (matcher.find()) {
            appendRichText(
                text = fragment.substring(lastIndex, matcher.start()),
                baseColor = null,
                quoteLinkColor = quoteLinkColor,
                ctx = ctx
            )

            val fontColorHex = matcher.group(1)
            val fontText = matcher.group(2)
            val spanColor = matcher.group(3)
            val spanText = matcher.group(4)
            val linkUrl = matcher.group(5)
            val linkText = matcher.group(6)
            val fullQuote = matcher.group(7)
            val postId = matcher.group(8)

            if (fontColorHex != null && fontText != null) {
                val color = runCatching {
                    Color(android.graphics.Color.parseColor(fontColorHex))
                }.getOrDefault(defaultGreenColor).forNight(darkTheme)
                appendRichText(fontText, color, quoteLinkColor, ctx)
            } else if (spanColor != null && spanText != null) {
                val color = when (spanColor.trim().lowercase()) {
                    "green" -> Color(0xFF789922)
                    "red" -> Color(0xFFE53935)
                    "blue" -> Color(0xFF1E88E5)
                    else -> runCatching {
                        Color(android.graphics.Color.parseColor(spanColor.trim()))
                    }.getOrDefault(defaultGreenColor)
                }.forNight(darkTheme)
                appendRichText(spanText, color, quoteLinkColor, ctx)
            } else if (linkUrl != null && linkText != null) {
                appendLink(linkText.stripRemainingHtmlTags(), linkUrl, quoteLinkColor)
            } else if (fullQuote != null && postId != null) {
                appendQuote(fullQuote, postId, quoteLinkColor)
            }

            lastIndex = matcher.end()
        }

        if (lastIndex < fragment.length) {
            appendRichText(fragment.substring(lastIndex), null, quoteLinkColor, ctx)
        }
}

/** 一次解析里的骰点判定上下文（仅 dicePreset 非空时创建）。 */
private class DiceParseCtx(
    val preset: DiceRulePreset
) {
    var nextId: Int = 0
    val badges: MutableList<DiceBadgeSpec> = mutableListOf()
}

/** 解析产物：样式化文本 + 骰点胶囊（无骰点时 badges 为空）。 */
data class ParsedContent(
    val annotated: AnnotatedString,
    val diceBadges: List<DiceBadgeSpec>,
    val hasLinks: Boolean = false,
    val hasSpoilers: Boolean = false,
    val hasInteractiveSpans: Boolean = false
)

private val INNER_PATTERN = Pattern.compile(
    "(?:<a\\s+href=\"([^\"]+)\"[^>]*>(.*?)</a>)|(>>(?:No\\.)?(\\d+))",
    Pattern.CASE_INSENSITIVE or Pattern.DOTALL
)

/** 过暗的 font 色在深色背景上提亮。#789922 一类绿字亮度够，保持原色。 */
private fun Color.forNight(darkTheme: Boolean): Color {
    if (!darkTheme) return this
    if (relativeLuminance() >= 0.22f) return this
    val mix = 0.58f
    return copy(
        red = red + (1f - red) * mix,
        green = green + (1f - green) * mix,
        blue = blue + (1f - blue) * mix
    )
}

private fun Color.relativeLuminance(): Float {
    fun channel(c: Float): Float {
        return if (c <= 0.03928f) c / 12.92f
        else Math.pow(((c + 0.055) / 1.055).toDouble(), 2.4).toFloat()
    }
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}

private fun AnnotatedString.Builder.appendRichText(
    text: String,
    baseColor: Color?,
    quoteLinkColor: Color,
    ctx: DiceParseCtx? = null
) {
    if (text.isEmpty()) return
    if (text.indexOf('<') < 0 && text.indexOf(">>") < 0) {
        appendPlain(text, baseColor, quoteLinkColor, ctx)
        return
    }
    val matcher = INNER_PATTERN.matcher(text)
    var last = 0
    while (matcher.find()) {
        appendPlain(text.substring(last, matcher.start()), baseColor, quoteLinkColor, ctx)
        val linkUrl = matcher.group(1)
        val linkText = matcher.group(2)
        val fullQuote = matcher.group(3)
        val postId = matcher.group(4)
        if (linkUrl != null && linkText != null) {
            appendLink(linkText.stripRemainingHtmlTags(), linkUrl, quoteLinkColor)
        } else if (fullQuote != null && postId != null) {
            appendQuote(fullQuote, postId, quoteLinkColor)
        }
        last = matcher.end()
    }
    appendPlain(text.substring(last), baseColor, quoteLinkColor, ctx)
}

// Join face punctuation as well as spaces: Unicode line breaking may split either.
internal fun protectReadingKaomoji(text: String): String {
    if (text.indexOf(')') < 0 || (text.indexOf('(') < 0 && text.indexOf('|') < 0)) return text
    return KAOMOJI_PATTERN.replace(text) { match ->
        val value = match.value
        if (KAOMOJI_FACE_MARKS.containsMatchIn(value) && !KAOMOJI_PROSE.containsMatchIn(value)) {
            joinKaomojiCodePoints(value)
        } else {
            value
        }
    }
}

private fun joinKaomojiCodePoints(value: String): String {
    val out = StringBuilder(value.length * 2)
    var i = 0
    val n = value.length
    var first = true
    while (i < n) {
        if (!first) out.append('\u2060')
        first = false
        val c = value[i]
        if (c == ' ') {
            out.append('\u00A0')
            i++
        } else if (Character.isHighSurrogate(c) && i + 1 < n && Character.isLowSurrogate(value[i + 1])) {
            out.append(c)
            out.append(value[i + 1])
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

internal fun AnnotatedString.withReadingParagraphGaps(scale: Float): AnnotatedString = this

internal fun AnnotatedString.withBareThreadLinks(linkColor: Color): AnnotatedString {
    if (!hasEightConsecutiveDigits(text)) return this
    var builder: AnnotatedString.Builder? = null
    var diceRanges: List<IntRange>? = null
    val mayContainDice = text.indexOf('[') >= 0 || text.indexOf('d', ignoreCase = true) >= 0
    for (match in BARE_THREAD_ID.findAll(text)) {
        val start = match.range.first
        val end = match.range.last + 1
        if (hasStringAnnotations("QUOTE_CLICK", start, end) ||
            hasStringAnnotations("LINK_CLICK", start, end) ||
            hasStringAnnotations("DICE_CLICK", start, end) ||
            hasStringAnnotations("DICE_POST_CLICK", start, end) ||
            hasStringAnnotations("BARE_THREAD", start, end)) continue
        if (mayContainDice) {
            val ranges = diceRanges ?: DiceRoll.findTokens(text).map { it.start until it.end }.also {
                diceRanges = it
            }
            if (ranges.any { start in it }) continue
        }
        val target = builder ?: AnnotatedString.Builder(this).also { builder = it }
        target.addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), start, end)
        target.addStringAnnotation("BARE_THREAD", match.value, start, end)
    }
    return builder?.toAnnotatedString() ?: this
}

private fun trimTrailingUrlPunctuation(url: String): String {
    var end = url.length
    while (end > 0) {
        val ch = url[end - 1]
        when (ch) {
            '.', ',', ';', ':', '!', '?' -> end--
            ')', ']', '}' -> {
                val open = when (ch) {
                    ')' -> '('
                    ']' -> '['
                    else -> '{'
                }
                val slice = url.substring(0, end)
                if (slice.count { it == ch } > slice.count { it == open }) end-- else return slice
            }
            else -> return url.substring(0, end)
        }
    }
    return ""
}

private fun AnnotatedString.Builder.appendPlain(
    raw: String,
    color: Color?,
    linkColor: Color,
    ctx: DiceParseCtx? = null
) {
    val plain = protectReadingKaomoji(raw.stripRemainingHtmlTags())
    if (plain.isEmpty()) return
    if (plain.indexOf("http://", ignoreCase = true) < 0 && plain.indexOf("https://", ignoreCase = true) < 0) {
        appendPlainNoLinks(plain, color, ctx)
        return
    }
    var last = 0
    for (match in PLAIN_URL_REGEX.findAll(plain)) {
        if (match.range.first > last) {
            appendPlainNoLinks(plain.substring(last, match.range.first), color, ctx)
        }
        val rawUrl = match.value
        val cleanUrl = trimTrailingUrlPunctuation(rawUrl)
        if (cleanUrl.isNotEmpty()) {
            appendLink(cleanUrl, cleanUrl, linkColor)
        }
        if (cleanUrl.length < rawUrl.length) {
            appendPlainNoLinks(rawUrl.substring(cleanUrl.length), color, ctx)
        }
        last = match.range.last + 1
    }
    if (last < plain.length) {
        appendPlainNoLinks(plain.substring(last), color, ctx)
    }
}

private fun AnnotatedString.Builder.appendPlainNoLinks(plain: String, color: Color?, ctx: DiceParseCtx? = null) {
    if (plain.isEmpty()) return
    if (ctx == null) {
        appendStyledPlain(plain, color)
        return
    }
    // 骰点扫描：`1[1,2]` / `1d100=57` → 内联胶囊占位 + 点击注解
    val matches = DiceRoll.findTokens(plain)
    if (matches.isEmpty()) {
        appendStyledPlain(plain, color)
        return
    }
    var last = 0
    for (m in matches) {
        if (m.start > last) appendStyledPlain(plain.substring(last, m.start), color)
        val level = DiceRoll.judge(ctx.preset, m.token)
        val id = "dice_${ctx.nextId++}"
        ctx.badges.add(DiceBadgeSpec(id = id, token = m.token, level = level))
        val start = length
        appendInlineContent(id, m.token.result.toString())
        val postId = m.token.clickablePostId
        if (postId != null) {
            addStringAnnotation(tag = "DICE_POST_CLICK", annotation = postId, start = start, end = length)
        } else {
            addStringAnnotation(tag = "DICE_CLICK", annotation = "dice", start = start, end = length)
        }
        last = m.end
    }
    if (last < plain.length) appendStyledPlain(plain.substring(last), color)
}

private fun AnnotatedString.Builder.appendStyledPlain(plain: String, color: Color?) {
    val start = length
    append(withReadingOpticalSpacing(plain))
    if (color != null) addStyle(SpanStyle(color = color), start, length)
}

private fun AnnotatedString.Builder.appendLink(label: String, url: String, linkColor: Color) {
    if (label.isEmpty()) return
    val start = length
    append(label)
    addStyle(
        SpanStyle(
            color = linkColor,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline
        ),
        start,
        length
    )
    addStringAnnotation(tag = "LINK_CLICK", annotation = url, start = start, end = length)
}

private fun AnnotatedString.Builder.appendQuote(
    label: String,
    postId: String,
    quoteLinkColor: Color
) {
    val start = length
    append(label)
    addStyle(
        SpanStyle(
            color = quoteLinkColor,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline
        ),
        start,
        length
    )
    addStringAnnotation(tag = "QUOTE_CLICK", annotation = postId, start = start, end = length)
}

/** Cache key includes night mode so lifted font colors do not stick across theme changes.
 *  骰点规则参与键：同一楼在不同规则下胶囊配色不同。 */
private fun Char.isQuoteEdgeWhitespace(): Boolean =
    isWhitespace() || this == '\u200B' || this == '\uFEFF'

private data class HtmlCacheKey(val html: String, val quoteColorArgb: Int, val darkTheme: Boolean, val dicePreset: String)

/**
 * Shared HTML → AnnotatedString cache. Safe for background pre-warm and UI lookup.
 * Synchronized put/get — prewarm runs on Default while composition reads on main.
 */
object HtmlParseCache {
    private const val MAX_BYTES = 8L * 1024L * 1024L
    private const val MAX_ENTRIES = 600
    private class Entry(val parsed: ParsedContent, val variants: Array<AnnotatedString?> = arrayOfNulls(4))
    private class SizedEntry(val entry: Entry, val bytes: Long)
    private fun textCost(text: AnnotatedString): Long = text.length * 2L +
        (text.spanStyles.size + text.paragraphStyles.size + text.getStringAnnotations(0, text.length).size) * 128L
    private fun entryCost(key: HtmlCacheKey, value: Entry): Long =
        (key.html.length * 2L + textCost(value.parsed.annotated) +
            value.variants.filterNotNull().sumOf { textCost(it) } + 256L).coerceAtLeast(1L)
    private var totalBytes = 0L
    private val cache = LinkedHashMap<HtmlCacheKey, SizedEntry>(128, 0.75f, true)
    private val fastRead = java.util.concurrent.ConcurrentHashMap<HtmlCacheKey, Entry>(128)
    private val lock = Any()
    private fun putEntry(key: HtmlCacheKey, entry: Entry) {
        cache.remove(key)?.let { totalBytes -= it.bytes }
        val cost = entryCost(key, entry)
        cache[key] = SizedEntry(entry, cost)
        fastRead[key] = entry
        totalBytes += cost
        val it = cache.entries.iterator()
        while (it.hasNext() && (cache.size > MAX_ENTRIES || totalBytes > MAX_BYTES)) {
            val eldest = it.next()
            totalBytes -= eldest.value.bytes
            fastRead.remove(eldest.key)
            it.remove()
        }
    }

    private fun finalizeParsed(raw: ParsedContent, quoteLinkColor: Color): ParsedContent {
        val linked = raw.annotated.withBareThreadLinks(quoteLinkColor)
        val hasBare = linked !== raw.annotated && linked.hasStringAnnotations("BARE_THREAD", 0, linked.length)
        return raw.copy(
            annotated = linked,
            hasInteractiveSpans = raw.hasInteractiveSpans || hasBare
        )
    }

    fun getOrParse(
        html: String,
        quoteLinkColor: Color,
        darkTheme: Boolean = false,
        dicePreset: DiceRulePreset? = null
    ): ParsedContent {
        val colorArgb = quoteLinkColor.toArgb()
        val key = HtmlCacheKey(html, colorArgb, darkTheme, dicePreset?.name ?: "")
        fastRead[key]?.let { return it.parsed }
        synchronized(lock) {
            cache[key]?.entry?.let { return it.parsed }
        }
        val raw = parseHtmlToAnnotatedString(html, quoteLinkColor, darkTheme = darkTheme, dicePreset = dicePreset)
        val parsed = finalizeParsed(raw, quoteLinkColor)
        synchronized(lock) {
            putEntry(key, Entry(parsed))
        }
        return parsed
    }

    fun displayText(
        html: String, color: Color, darkTheme: Boolean, dicePreset: DiceRulePreset?,
        compact: Boolean, trim: Boolean
    ): AnnotatedString {
        val parsed = getOrParse(html, color, darkTheme, dicePreset)
        if (!compact && !trim) return parsed.annotated
        val key = HtmlCacheKey(html, color.toArgb(), darkTheme, dicePreset?.name ?: "")
        val index = (if (compact) 1 else 0) + (if (trim) 2 else 0)
        fastRead[key]?.variants?.get(index)?.let { return it }
        synchronized(lock) {
            cache[key]?.entry?.variants?.get(index)?.let { return it }
        }
        val result = prepareHtmlPreview(parsed.annotated, compact, trim)
        synchronized(lock) {
            cache[key]?.entry?.let { current ->
                val variants = current.variants.copyOf()
                variants[index] = result
                putEntry(key, Entry(current.parsed, variants))
            }
        }
        return result
    }

    private const val PREWARM_BATCH_SIZE = 8
    private class PendingPrewarm(
        val key: HtmlCacheKey,
        val parsed: ParsedContent?,
        val variant: AnnotatedString?
    )

    internal fun isCachedForTest(
        html: String,
        quoteLinkColor: Color,
        darkTheme: Boolean = false,
        dicePreset: DiceRulePreset? = null
    ): Boolean {
        val key = HtmlCacheKey(html, quoteLinkColor.toArgb(), darkTheme, dicePreset?.name ?: "")
        return fastRead.containsKey(key) || synchronized(lock) { cache.containsKey(key) }
    }

    /**
     * Pre-parse HTML blobs on a background thread so first scroll frames hit the cache.
     * Call from [Dispatchers.Default] / [Dispatchers.IO].
     * Skips blanks and already-cached keys; no-op when list empty.
     */
    fun prewarm(
        htmlList: Collection<String>,
        quoteLinkColor: Color,
        darkTheme: Boolean = false,
        dicePreset: DiceRulePreset? = null,
        compactBlankLines: Boolean = false,
        trimOuterWhitespace: Boolean = false
    ) {
        if (htmlList.isEmpty()) return
        val colorArgb = quoteLinkColor.toArgb()
        val presetName = dicePreset?.name ?: ""
        val needVariant = compactBlankLines || trimOuterWhitespace
        val variantIndex = (if (compactBlankLines) 1 else 0) + (if (trimOuterWhitespace) 2 else 0)
        val pending = ArrayList<PendingPrewarm>(PREWARM_BATCH_SIZE)
        val seenKeys = HashSet<HtmlCacheKey>(minOf(htmlList.size, 64))

        fun flushBatch() {
            if (pending.isEmpty()) return
            synchronized(lock) {
                for (item in pending) {
                    val current = cache[item.key]?.entry
                    if (current != null) {
                        if (needVariant && item.variant != null && current.variants[variantIndex] == null) {
                            val variants = current.variants.copyOf()
                            variants[variantIndex] = item.variant
                            putEntry(item.key, Entry(current.parsed, variants))
                        }
                    } else if (item.parsed != null) {
                        val variants = arrayOfNulls<AnnotatedString>(4)
                        if (needVariant && item.variant != null) {
                            variants[variantIndex] = item.variant
                        }
                        putEntry(item.key, Entry(item.parsed, variants))
                    }
                }
            }
            pending.clear()
        }

        for (html in htmlList) {
            if (html.isBlank()) continue
            val key = HtmlCacheKey(html, colorArgb, darkTheme, presetName)
            if (!seenKeys.add(key)) continue
            val existingEntry = fastRead[key]
            if (existingEntry != null) {
                if (!needVariant || existingEntry.variants[variantIndex] != null) continue
                val variant = prepareHtmlPreview(existingEntry.parsed.annotated, compactBlankLines, trimOuterWhitespace)
                pending.add(PendingPrewarm(key = key, parsed = null, variant = variant))
            } else {
                val raw = parseHtmlToAnnotatedString(html, quoteLinkColor, darkTheme = darkTheme, dicePreset = dicePreset)
                val parsed = finalizeParsed(raw, quoteLinkColor)
                val variant = if (needVariant) {
                    prepareHtmlPreview(parsed.annotated, compactBlankLines, trimOuterWhitespace)
                } else {
                    null
                }
                pending.add(PendingPrewarm(key = key, parsed = parsed, variant = variant))
            }
            if (pending.size >= PREWARM_BATCH_SIZE) {
                flushBatch()
            }
        }
        flushBatch()
    }
}

/** Pure formatting shared by cached list and quote previews; annotations retain their offsets. */
internal fun prepareHtmlPreview(text: AnnotatedString, compact: Boolean, trim: Boolean): AnnotatedString {
    val source = if (trim) {
        val start = text.text.indexOfFirst { !it.isQuoteEdgeWhitespace() }
        if (start < 0) AnnotatedString("") else
            text.subSequence(start, text.text.indexOfLast { !it.isQuoteEdgeWhitespace() } + 1)
    } else text
    if (!compact) return source
    if (source.text.indexOf('\n') < 0 && source.text.indexOf('\r') < 0) return source
    val matches = COMPACT_PREVIEW_BREAKS_REGEX.findAll(source.text).iterator()
    if (!matches.hasNext()) return source
    return buildAnnotatedString {
        var start = 0
        while (matches.hasNext()) {
            val match = matches.next()
            append(source.subSequence(start, match.range.first))
            append("\n")
            start = match.range.last + 1
        }
        append(source.subSequence(start, source.length))
    }
}

/** Stable no-op — avoids allocating a new lambda every list-row composition. */
private val NoOpOnTextLayout: (TextLayoutResult) -> Unit = {}

private class TextLayoutRef(var value: TextLayoutResult? = null)

internal interface SpoilerTextMetrics {
    val lineCount: Int
    val textLength: Int
    fun getLineEnd(lineIndex: Int, visibleEnd: Boolean = false): Int
    fun getLineStart(lineIndex: Int): Int
    fun getLineForOffset(offset: Int): Int
    fun getLineTop(lineIndex: Int): Float
    fun getLineBottom(lineIndex: Int): Float
    fun getBoundingBox(offset: Int): Rect
}

private class TextLayoutResultMetrics(
    private val layout: TextLayoutResult
) : SpoilerTextMetrics {
    override val lineCount: Int get() = layout.lineCount
    override val textLength: Int get() = layout.layoutInput.text.length
    override fun getLineEnd(lineIndex: Int, visibleEnd: Boolean): Int = layout.getLineEnd(lineIndex, visibleEnd)
    override fun getLineStart(lineIndex: Int): Int = layout.getLineStart(lineIndex)
    override fun getLineForOffset(offset: Int): Int = layout.getLineForOffset(offset)
    override fun getLineTop(lineIndex: Int): Float = layout.getLineTop(lineIndex)
    override fun getLineBottom(lineIndex: Int): Float = layout.getLineBottom(lineIndex)
    override fun getBoundingBox(offset: Int): Rect = layout.getBoundingBox(offset)
}

internal fun computeSpoilerRects(
    metrics: SpoilerTextMetrics,
    spoilerRanges: List<AnnotatedString.Range<String>>,
    insetPx: Float
): List<List<Rect>> {
    if (metrics.lineCount == 0 || spoilerRanges.isEmpty()) return emptyList()
    val visibleEnd = metrics.getLineEnd(metrics.lineCount - 1, visibleEnd = false)
    val textLen = metrics.textLength
    return spoilerRanges.map { range ->
        val endOffset = minOf(range.end, visibleEnd, textLen)
        if (range.start < 0 || range.start >= endOffset) {
            emptyList()
        } else {
            val firstLine = metrics.getLineForOffset(range.start)
            val lastLine = metrics.getLineForOffset(endOffset - 1)
            buildList {
                for (line in firstLine..lastLine) {
                    val start = maxOf(range.start, metrics.getLineStart(line))
                    val end = minOf(endOffset, metrics.getLineEnd(line, visibleEnd = true))
                    if (start >= end) continue
                    var left = Float.POSITIVE_INFINITY
                    var right = Float.NEGATIVE_INFINITY
                    for (offset in start until end) {
                        val bounds = metrics.getBoundingBox(offset)
                        left = minOf(left, bounds.left)
                        right = maxOf(right, bounds.right)
                    }
                    val top = metrics.getLineTop(line) + insetPx
                    val bottom = metrics.getLineBottom(line) - insetPx
                    if (right > left && bottom > top) {
                        add(Rect(left, top, right, bottom))
                    }
                }
            }
        }
    }
}

internal class SpoilerLayoutCache {
    private var lastLayout: Any? = null
    private var lastRanges: List<AnnotatedString.Range<String>> = emptyList()
    private var lastInsetPx: Float = Float.NaN
    private var cachedRects: List<List<Rect>> = emptyList()

    fun getOrCompute(
        layout: TextLayoutResult?,
        ranges: List<AnnotatedString.Range<String>>,
        insetPx: Float
    ): List<List<Rect>> {
        if (layout == null || layout.lineCount == 0 || ranges.isEmpty()) {
            lastLayout = layout
            lastRanges = ranges
            lastInsetPx = insetPx
            cachedRects = emptyList()
            return emptyList()
        }
        return getOrComputeInternal(layout, ranges, insetPx) {
            computeSpoilerRects(TextLayoutResultMetrics(layout), ranges, insetPx)
        }
    }

    internal inline fun getOrComputeInternal(
        layoutKey: Any?,
        ranges: List<AnnotatedString.Range<String>>,
        insetPx: Float,
        compute: () -> List<List<Rect>>
    ): List<List<Rect>> {
        if (layoutKey == null || ranges.isEmpty()) {
            lastLayout = layoutKey
            lastRanges = ranges
            lastInsetPx = insetPx
            cachedRects = emptyList()
            return emptyList()
        }
        if (lastLayout === layoutKey && lastRanges === ranges && lastInsetPx == insetPx) {
            return cachedRects
        }
        val computed = compute()
        lastLayout = layoutKey
        lastRanges = ranges
        lastInsetPx = insetPx
        cachedRects = computed
        return computed
    }
}

private class HtmlGestureCallbacks(
    var onTextClick: (() -> Unit)? = null,
    var onLongClick: (() -> Unit)? = null,
    var onLinkClick: ((String) -> Unit)? = null,
    var onQuoteClick: ((String) -> Unit)? = null,
    var onDiceClick: (() -> Unit)? = null,
    var linkedText: AnnotatedString = AnnotatedString(""),
    var spoilerRanges: List<AnnotatedString.Range<String>> = emptyList(),
    var revealedSpoilersState: androidx.compose.runtime.MutableState<Set<String>>? = null,
    var layoutRef: TextLayoutRef? = null,
    var haptics: androidx.compose.ui.hapticfeedback.HapticFeedback? = null
)

internal sealed interface HtmlTapAction {
    data class ToggleSpoiler(val spoilerId: String) : HtmlTapAction
    data object DiceRule : HtmlTapAction
    data class Quote(val postId: String) : HtmlTapAction
    data class Link(val url: String) : HtmlTapAction
    data object PlainText : HtmlTapAction
}

internal fun resolveHtmlTapAction(
    text: AnnotatedString,
    offset: Int,
    hitSpoiler: AnnotatedString.Range<String>?,
    spoilerRanges: List<AnnotatedString.Range<String>>,
    revealedSpoilers: Set<String>
): HtmlTapAction {
    fun isHiddenBySpoiler(range: AnnotatedString.Range<String>): Boolean =
        spoilerRanges.any { spoiler ->
            spoiler.item !in revealedSpoilers &&
                range.start < spoiler.end && range.end > spoiler.start
        }

    val dicePostAnnotation = text.getStringAnnotations("DICE_POST_CLICK", offset, offset)
        .firstOrNull { !isHiddenBySpoiler(it) }
    val diceAnnotation = text.getStringAnnotations("DICE_CLICK", offset, offset)
        .firstOrNull { !isHiddenBySpoiler(it) }
    val quoteAnnotation = text.getStringAnnotations("QUOTE_CLICK", offset, offset)
        .firstOrNull { !isHiddenBySpoiler(it) }
    val linkAnnotation = text.getStringAnnotations("LINK_CLICK", offset, offset)
        .firstOrNull { !isHiddenBySpoiler(it) }
    val bareThread = text.getStringAnnotations("BARE_THREAD", offset, offset)
        .firstOrNull { !isHiddenBySpoiler(it) }

    return when {
        dicePostAnnotation != null -> HtmlTapAction.Quote(dicePostAnnotation.item)
        diceAnnotation != null -> HtmlTapAction.DiceRule
        quoteAnnotation != null -> HtmlTapAction.Quote(quoteAnnotation.item)
        linkAnnotation != null -> HtmlTapAction.Link(linkAnnotation.item)
        bareThread != null -> HtmlTapAction.Quote(bareThread.item)
        hitSpoiler != null -> HtmlTapAction.ToggleSpoiler(hitSpoiler.item)
        else -> HtmlTapAction.PlainText
    }
}

/** 串级骰点高亮规则：ThreadScreen 提供，其余界面为 null（不做骰点处理）。 */
val LocalDicePreset = compositionLocalOf<DiceRulePreset?> { null }

/** 点击任意骰子胶囊时回调（ThreadScreen 弹出规则切换微菜单）。 */
val LocalDiceRuleMenu = compositionLocalOf<(() -> Unit)?> { null }

/** 开启后，外层 [OptionalSelectionContainer] 支持跨卡片自由复制，正文与卡片手势让位给选区。 */
val LocalInlineFreeCopy = compositionLocalOf { false }

@Composable
fun OptionalSelectionContainer(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    if (enabled) {
        SelectionContainer { content() }
    } else {
        content()
    }
}

@Composable
fun InlineCopyBanner(
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current
    val currentOnExit by rememberUpdatedState(onExit)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .padding(start = 12.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "自由复制中 · 返回退出",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "退出",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (textToolbar.status == TextToolbarStatus.Shown) textToolbar.hide()
                    focusManager.clearFocus(force = true)
                    currentOnExit()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun InlineCopyClipboardExitEffect(
    active: Boolean,
    handleBack: Boolean = true,
    onExit: () -> Unit
) {
    val currentOnExit by rememberUpdatedState(onExit)
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current
    val exitNow = {
        if (textToolbar.status == TextToolbarStatus.Shown) textToolbar.hide()
        focusManager.clearFocus(force = true)
        currentOnExit()
    }
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = active)
    if (handleBack) {
        BackHandler(enabled = active) { exitNow() }
    }
    val context = LocalContext.current
    DisposableEffect(active, context) {
        if (!active) {
            onDispose { }
        } else {
            val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val listener = ClipboardManager.OnPrimaryClipChangedListener {
                val copied = clipboardManager?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
                if (!copied.isNullOrEmpty()) {
                    com.mioo.dao.MainActivity.markInternalClipboardCopy(copied)
                }
                exitNow()
            }
            clipboardManager?.addPrimaryClipChangedListener(listener)
            onDispose {
                clipboardManager?.removePrimaryClipChangedListener(listener)
            }
        }
    }
}

/**
 * 帖子正文渲染：HTML → AnnotatedString + 引用/链接/骰点胶囊交互。
 * 骰点胶囊仅在 [LocalDicePreset] 有值时启用；点击经 [LocalDiceRuleMenu] 上抛。
 */
@Composable
fun HtmlContent(
    html: String,
    onQuoteClick: (postId: String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextClick: (() -> Unit)? = null,
    onLinkClick: ((url: String) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    /**
     * When false, skip pointerInput gesture setup (parent Card already handles click/long-press).
     * Use for dense forum/timeline lists to cut cold-start scroll work.
     */
    enableGestures: Boolean = true,
    enableLinkClicksWhenGesturesDisabled: Boolean = false,
    parentHandlesPlainGestures: Boolean = false,
    compactBlankLines: Boolean = false,
    trimOuterWhitespace: Boolean = false,
    isReference: Boolean = false
) {
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val quoteLinkColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
    val quoteColorArgb = sharedStyles?.quoteColorArgb ?: quoteLinkColor.toArgb()
    val darkTheme = sharedStyles?.darkTheme ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val dicePreset = LocalDicePreset.current
    val parsed = remember(html, quoteColorArgb, darkTheme, dicePreset) {
        HtmlParseCache.getOrParse(html, quoteLinkColor, darkTheme, dicePreset)
    }
    val annotatedString = remember(parsed, compactBlankLines, trimOuterWhitespace) {
        if (!compactBlankLines && !trimOuterWhitespace) parsed.annotated else
            HtmlParseCache.displayText(html, quoteLinkColor, darkTheme, dicePreset, compactBlankLines, trimOuterWhitespace)
    }
    val linkedText = annotatedString
    val inlineFreeCopy = LocalInlineFreeCopy.current
    val needsLinkOnlyGestures = !inlineFreeCopy && !enableGestures && enableLinkClicksWhenGesturesDisabled && parsed.hasLinks
    val needsFullGestures = !inlineFreeCopy && enableGestures && (!parentHandlesPlainGestures || parsed.hasInteractiveSpans)
    val needsGestures = needsFullGestures || needsLinkOnlyGestures
    val spoilerRanges = if (!parsed.hasSpoilers) emptyList() else remember(linkedText) {
        linkedText.getStringAnnotations("SPOILER", 0, linkedText.length)
    }
    val hasSpoilers = spoilerRanges.isNotEmpty()
    // Only allocate layout holder when gestures or spoilers need hit-testing or rect caching.
    // Plain ref avoids SnapshotState writes and extra composition passes on layout.
    val layoutRef = if (needsGestures || hasSpoilers) remember { TextLayoutRef() } else null

    val mergedStyle = if (style.color != Color.Unspecified) {
        style
    } else {
        val fallbackColor = sharedStyles?.bodyTextColor ?: readingBodyStyle().color
        remember(style, fallbackColor) { style.copy(color = fallbackColor) }
    }
    if (!needsGestures && !hasSpoilers && parsed.diceBadges.isEmpty()) {
        val display = if (isReference && !inlineFreeCopy && linkedText.length > 1024) {
            if (maxLines == Int.MAX_VALUE) {
                LongReferenceText(linkedText, mergedStyle, modifier)
                return
            }
            remember(linkedText, maxLines) { limitQuotePreviewLines(linkedText, maxLines) }
        } else linkedText
        BasicText(
            text = display,
            modifier = modifier,
            style = mergedStyle,
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = NoOpOnTextLayout
        )
        return
    }
    val context = LocalContext.current

    val density = LocalDensity.current
    val inlineContent = if (parsed.diceBadges.isEmpty()) {
        emptyMap()
    } else {
        val sharedDiceMeasurer = com.mioo.dao.ui.theme.LocalDiceMeasurer.current
        val fallbackTextMeasurer = if (sharedDiceMeasurer == null) rememberTextMeasurer(cacheSize = 32) else null
        val diceScale = sharedStyles?.diceScale ?: (MaterialTheme.typography.bodyMedium.fontSize.value / 14f)
        val diceTextStyle = if (
            sharedStyles != null &&
            mergedStyle.fontStyle == sharedStyles.diceBadgeStyle.fontStyle &&
            mergedStyle.fontFamily == sharedStyles.diceBadgeStyle.fontFamily
        ) {
            sharedStyles.diceBadgeStyle
        } else {
            val localTextStyle = LocalTextStyle.current
            remember(localTextStyle, diceScale, mergedStyle.fontStyle, mergedStyle.fontFamily) {
                localTextStyle.merge(
                    TextStyle(
                        fontSize = (12.5f * diceScale).sp,
                        lineHeight = (12.5f * diceScale).sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        fontWeight = FontWeight.Medium,
                        fontStyle = mergedStyle.fontStyle,
                        fontFamily = mergedStyle.fontFamily
                    )
                )
            }
        }
        remember(parsed.diceBadges, sharedDiceMeasurer, fallbackTextMeasurer, density, diceTextStyle, diceScale, enableGestures) {
            parsed.diceBadges.associate { spec ->
                val displayText = spec.badgeText
                val textWidth = sharedDiceMeasurer?.measureBadgeWidthPx(displayText, diceTextStyle, density)
                    ?: fallbackTextMeasurer!!.measure(
                        text = AnnotatedString(displayText),
                        style = diceTextStyle,
                        maxLines = 1,
                        softWrap = false
                    ).size.width
                val placeholderWidth = with(density) {
                    (textWidth + (13.dp + 4.dp + 6.dp * 2 + 3.dp * 2 + 2.dp).toPx()).toSp()
                }
                val placeholderHeight = with(density) { (22.dp * diceScale.coerceAtLeast(1f)).toSp() }
                val showPostIdHint = enableGestures && spec.clickablePostId != null
                spec.id to InlineTextContent(
                    placeholder = Placeholder(
                        width = placeholderWidth,
                        height = placeholderHeight,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                    )
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        DiceBadge(spec, diceTextStyle, diceScale, showPostIdHint)
                    }
                }
            }
        }
    }

    val spoilerCache = if (hasSpoilers) remember { SpoilerLayoutCache() } else null
    val revealedSpoilersState = if (hasSpoilers) {
        remember(html) { mutableStateOf(emptySet<String>()) }
    } else null
    val spoilerProgress = if (!hasSpoilers) {
        emptyList()
    } else {
        val revealed = revealedSpoilersState!!.value
        val reducedMotion = isReducedMotionEnabled()
        spoilerRanges.map { range ->
            key(range.item) {
                animateFloatAsState(
                    targetValue = if (range.item in revealed) 1f else 0f,
                    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 240, easing = FastOutSlowInEasing), label = "spoilerReveal"
                )
            }
        }
    }
    val spoilerHiddenColor = if (!hasSpoilers) Color.Unspecified else {
        if (darkTheme) {
            Color(0xFF282C35)
        } else {
            val cardSurface = (sharedStyles?.cardColor ?: MaterialTheme.colorScheme.surface).copy(alpha = 1f)
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f).compositeOver(cardSurface)
        }
    }
    val spoilerRevealedColor = if (!hasSpoilers) Color.Unspecified else {
        if (darkTheme) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f)
    }
    val spoilerOutline = if (!hasSpoilers) Color.Unspecified else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val haptics = if (!hasSpoilers) null else LocalHapticFeedback.current

    val textModifier = if (!needsGestures) {
        modifier
    } else {
        val toolbarColorArgb = sharedStyles?.toolbarColorArgb ?: MaterialTheme.colorScheme.surface.toArgb()
        val defaultLinkClick = remember(context, toolbarColorArgb, darkTheme) {
            { url: String ->
                openUrlWithCustomTabs(context, url, toolbarColorArgb, darkTheme)
            }
        }
        val finalLinkClick = onLinkClick ?: defaultLinkClick
        val callbacks = remember { HtmlGestureCallbacks() }
        callbacks.onTextClick = onTextClick
        callbacks.onLongClick = onLongClick
        callbacks.onLinkClick = finalLinkClick
        callbacks.onQuoteClick = onQuoteClick
        callbacks.onDiceClick = LocalDiceRuleMenu.current
        callbacks.linkedText = linkedText
        callbacks.spoilerRanges = spoilerRanges
        callbacks.revealedSpoilersState = revealedSpoilersState
        callbacks.layoutRef = layoutRef
        callbacks.haptics = haptics

        if (needsLinkOnlyGestures) {
            modifier.pointerInput(true) {
                detectTapGestures(
                    onTap = { pos ->
                        val layout = callbacks.layoutRef?.value ?: return@detectTapGestures
                        val offset = layout.getOffsetForPosition(pos)
                        val text = callbacks.linkedText
                        val spoilers = callbacks.spoilerRanges
                        val linkAnnotation = text.getStringAnnotations(
                            tag = "LINK_CLICK", start = offset, end = offset
                        ).firstOrNull { range ->
                            spoilers.none { spoiler ->
                                range.start < spoiler.end && range.end > spoiler.start
                            }
                        }
                        if (linkAnnotation != null) {
                            callbacks.onLinkClick?.invoke(linkAnnotation.item)
                        } else {
                            callbacks.onTextClick?.invoke()
                        }
                    },
                    onLongPress = {
                        callbacks.onLongClick?.invoke()
                    }
                )
            }
        } else {
            modifier.pointerInput(false) {
                val hitSlopPx = 8.dp.toPx()
                detectTapGestures(
                    onTap = { pos ->
                        dispatchInteractiveHtmlTap(
                            pos = pos,
                            hitSlopPx = hitSlopPx,
                            callbacks = callbacks,
                            invokePlainText = true
                        )
                    },
                    onLongPress = {
                        callbacks.onLongClick?.invoke()
                    }
                )
            }
        }
    }

    val onTextLayoutCallback = if (needsGestures || hasSpoilers) {
        remember(layoutRef) {
            { result: TextLayoutResult ->
                layoutRef?.value = result
            }
        }
    } else {
        NoOpOnTextLayout
    }

    val spoilerInsetPx = if (!hasSpoilers) 0f else with(density) { 1.5.dp.toPx() }
    val drawModifier = if (!hasSpoilers) textModifier else textModifier.drawWithContent {
        val rectsByRange = spoilerCache!!.getOrCompute(layoutRef?.value, spoilerRanges, spoilerInsetPx)
        val radius = CornerRadius(6.dp.toPx())
        val stroke = Stroke(width = 0.5.dp.toPx())
        if (rectsByRange.isNotEmpty()) {
            rectsByRange.forEachIndexed { index, lineRects ->
                if (lineRects.isEmpty() || index >= spoilerProgress.size) return@forEachIndexed
                val progress = spoilerProgress[index].value
                if (progress > 0.005f) {
                    val fill = spoilerRevealedColor.copy(alpha = spoilerRevealedColor.alpha * progress)
                    lineRects.forEach { rect ->
                        drawRoundRect(fill, topLeft = rect.topLeft, size = rect.size, cornerRadius = radius)
                    }
                }
            }
        }
        drawContent()
        if (rectsByRange.isNotEmpty()) {
            rectsByRange.forEachIndexed { index, lineRects ->
                if (lineRects.isEmpty() || index >= spoilerProgress.size) return@forEachIndexed
                val progress = spoilerProgress[index].value
                val coverOpacity = 1f - progress
                if (coverOpacity > 0.005f) {
                    val cover = spoilerHiddenColor.copy(alpha = coverOpacity)
                    val outline = spoilerOutline.copy(alpha = spoilerOutline.alpha * coverOpacity)
                    lineRects.forEach { rect ->
                        drawRoundRect(cover, topLeft = rect.topLeft, size = rect.size, cornerRadius = radius)
                        drawRoundRect(
                            outline,
                            topLeft = rect.topLeft,
                            size = rect.size,
                            cornerRadius = radius,
                            style = stroke
                        )
                    }
                }
            }
        }
    }

    BasicText(
        text = linkedText,
        modifier = drawModifier,
        style = mergedStyle,
        maxLines = maxLines,
        overflow = overflow,
        inlineContent = inlineContent,
        // List mode: stable no-op (no layoutResult write → no per-measure recomposition).
        onTextLayout = onTextLayoutCallback
    )
}

private fun dispatchInteractiveHtmlTap(
    pos: Offset,
    hitSlopPx: Float,
    callbacks: HtmlGestureCallbacks,
    invokePlainText: Boolean
): Boolean {
    val layout = callbacks.layoutRef?.value ?: return false
    val offset = layout.getOffsetForPosition(pos)
    val visibleEnd = if (layout.lineCount > 0) layout.getLineEnd(layout.lineCount - 1) else 0
    val spoilers = callbacks.spoilerRanges
    val spoilerAnnotation = spoilers.firstOrNull { range ->
        val start = range.start.coerceAtLeast(0)
        val end = minOf(range.end, visibleEnd, layout.layoutInput.text.length)
        (start until end).any { index ->
            val bounds = layout.getBoundingBox(index)
            pos.x >= bounds.left - hitSlopPx && pos.x <= bounds.right + hitSlopPx &&
                pos.y >= bounds.top - hitSlopPx && pos.y <= bounds.bottom + hitSlopPx
        }
    }
    val state = callbacks.revealedSpoilersState
    val currentRevealed = state?.value ?: emptySet()
    return when (val action = resolveHtmlTapAction(
        text = callbacks.linkedText,
        offset = offset,
        hitSpoiler = spoilerAnnotation,
        spoilerRanges = spoilers,
        revealedSpoilers = currentRevealed
    )) {
        is HtmlTapAction.ToggleSpoiler -> {
            callbacks.haptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            state?.let { s ->
                s.value = if (action.spoilerId in currentRevealed) {
                    currentRevealed - action.spoilerId
                } else {
                    currentRevealed + action.spoilerId
                }
            }
            true
        }
        HtmlTapAction.DiceRule -> {
            callbacks.onDiceClick?.invoke()
            true
        }
        is HtmlTapAction.Quote -> {
            callbacks.onQuoteClick?.invoke(action.postId)
            true
        }
        is HtmlTapAction.Link -> {
            callbacks.onLinkClick?.invoke(action.url)
            true
        }
        HtmlTapAction.PlainText -> {
            if (invokePlainText) callbacks.onTextClick?.invoke()
            false
        }
    }
}

/** 骰点胶囊：13dp 矢量骰子 + 完整 `出目 [起,止]`。整枚可点，打开本串规则菜单。 */
@Composable
private fun DiceBadge(
    spec: DiceBadgeSpec,
    textStyle: TextStyle,
    scale: Float,
    showPostIdHint: Boolean = false
) {
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val darkTheme = sharedStyles?.darkTheme
        ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val normalBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    val normalFg = MaterialTheme.colorScheme.onSecondaryContainer
    val colors = diceBadgeColors(spec.level, darkTheme, normalBg, normalFg)
    val badgeTextStyle = textStyle.copy(color = colors.foreground)
    Row(
        modifier = Modifier
            .wrapContentWidth(unbounded = true)
            .height(20.dp * scale.coerceAtLeast(1f))
            .clip(RoundedCornerShape(6.dp))
            .background(colors.background)
            .then(
                if (colors.border != null) {
                    Modifier.border(1.dp, colors.border, RoundedCornerShape(6.dp))
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Casino,
            contentDescription = null,
            modifier = Modifier.requiredSize(13.dp),
            tint = colors.foreground
        )
        Spacer(modifier = Modifier.width(4.dp))
        if (showPostIdHint) {
            val postIdColor = if (spec.level == DiceLevel.NORMAL) {
                sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
            } else {
                colors.foreground
            }
            Text(
                text = spec.token.result.toString(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                style = badgeTextStyle.copy(
                    color = postIdColor,
                    textDecoration = TextDecoration.Underline
                )
            )
            Text(
                text = " [${spec.token.min},${spec.token.max}]",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                style = badgeTextStyle
            )
        } else {
            Text(
                text = spec.badgeText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                style = badgeTextStyle
            )
        }
    }
}

private data class DiceBadgeColors(
    val background: Color,
    val foreground: Color,
    val border: Color?
)

/** 普通档沿用现有 secondaryContainer；金/红只在用户选了安科或 CoC 且出目到极值时出现。 */
private fun diceBadgeColors(
    level: DiceLevel,
    darkTheme: Boolean,
    normalBg: Color,
    normalFg: Color
): DiceBadgeColors {
    return when (level) {
        DiceLevel.NORMAL -> DiceBadgeColors(
            background = normalBg,
            foreground = normalFg,
            border = null
        )
        DiceLevel.CRITICAL_GOOD -> if (darkTheme) {
            DiceBadgeColors(Color(0xFF423000), Color(0xFFFFD54F), Color(0xFFFFC107))
        } else {
            DiceBadgeColors(Color(0xFFFFF0C2), Color(0xFFB26A00), Color(0xFFFFC107))
        }
        DiceLevel.CRITICAL_BAD -> if (darkTheme) {
            DiceBadgeColors(Color(0xFF4A1218), Color(0xFFFF8A80), Color(0xFFFF5252))
        } else {
            DiceBadgeColors(Color(0xFFFFDAD6), Color(0xFFB3261E), Color(0xFFFF5252))
        }
    }
}
