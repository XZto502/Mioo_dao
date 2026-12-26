package com.mioo.dao.data.model

import androidx.compose.runtime.Immutable

enum class NovelPaperTheme(val label: String) {
    AUTO("跟随应用"),
    WARM_PAPER("羊皮暖纸"),
    PURE_PAPER("素白纸"),
    EYE_GREEN("护眼青"),
    NIGHT_INK("墨夜黑"),
    AMOLED_BLACK("纯黑");

    companion object {
        fun fromStored(raw: String?): NovelPaperTheme =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class NovelPageTurnMode(val label: String) {
    SLIDE("左右滑动"),
    FADE("柔和淡入"),
    NONE("无动画");

    companion object {
        fun fromStored(raw: String?): NovelPageTurnMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SLIDE
    }
}

@Immutable
data class NovelReaderSettings(
    val paperTheme: NovelPaperTheme = NovelPaperTheme.AUTO,
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val lineHeightMultiplier: Float = DEFAULT_LINE_HEIGHT_MULTIPLIER,
    val horizontalPaddingDp: Int = DEFAULT_HORIZONTAL_PADDING_DP,
    val paragraphSpacingDp: Int = DEFAULT_PARAGRAPH_SPACING_DP,
    val indentFirstLine: Boolean = true,
    val useSerifFont: Boolean = false,
    val volumeKeyPagingEnabled: Boolean = true,
    val volumeKeyReversed: Boolean = false,
    val pageTurnMode: NovelPageTurnMode = NovelPageTurnMode.SLIDE,
    val showFloorMeta: Boolean = true
) {
    fun normalized(): NovelReaderSettings = copy(
        fontSizeSp = (if (fontSizeSp.isFinite()) fontSizeSp else DEFAULT_FONT_SIZE_SP)
            .coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP),
        lineHeightMultiplier = (if (lineHeightMultiplier.isFinite()) lineHeightMultiplier else DEFAULT_LINE_HEIGHT_MULTIPLIER)
            .coerceIn(MIN_LINE_HEIGHT_MULTIPLIER, MAX_LINE_HEIGHT_MULTIPLIER),
        horizontalPaddingDp = horizontalPaddingDp.coerceIn(MIN_HORIZONTAL_PADDING_DP, MAX_HORIZONTAL_PADDING_DP),
        paragraphSpacingDp = paragraphSpacingDp.coerceIn(MIN_PARAGRAPH_SPACING_DP, MAX_PARAGRAPH_SPACING_DP)
    )

    fun toJsonString(): String {
        val n = normalized()
        return buildString {
            append('{')
            append("\"paperTheme\":\"").append(escapeJsonString(n.paperTheme.name)).append("\",")
            append("\"fontSizeSp\":").append(n.fontSizeSp).append(',')
            append("\"lineHeightMultiplier\":").append(n.lineHeightMultiplier).append(',')
            append("\"horizontalPaddingDp\":").append(n.horizontalPaddingDp).append(',')
            append("\"paragraphSpacingDp\":").append(n.paragraphSpacingDp).append(',')
            append("\"indentFirstLine\":").append(n.indentFirstLine).append(',')
            append("\"useSerifFont\":").append(n.useSerifFont).append(',')
            append("\"volumeKeyPagingEnabled\":").append(n.volumeKeyPagingEnabled).append(',')
            append("\"volumeKeyReversed\":").append(n.volumeKeyReversed).append(',')
            append("\"pageTurnMode\":\"").append(escapeJsonString(n.pageTurnMode.name)).append("\",")
            append("\"showFloorMeta\":").append(n.showFloorMeta)
            append('}')
        }
    }

    companion object {
        const val DEFAULT_FONT_SIZE_SP = 18.5f
        const val MIN_FONT_SIZE_SP = 14f
        const val MAX_FONT_SIZE_SP = 26f

        const val DEFAULT_LINE_HEIGHT_MULTIPLIER = 1.65f
        const val MIN_LINE_HEIGHT_MULTIPLIER = 1.35f
        const val MAX_LINE_HEIGHT_MULTIPLIER = 2.15f

        const val DEFAULT_HORIZONTAL_PADDING_DP = 22
        const val MIN_HORIZONTAL_PADDING_DP = 14
        const val MAX_HORIZONTAL_PADDING_DP = 32

        const val DEFAULT_PARAGRAPH_SPACING_DP = 10
        const val MIN_PARAGRAPH_SPACING_DP = 4
        const val MAX_PARAGRAPH_SPACING_DP = 24

        fun fromJsonString(raw: String?): NovelReaderSettings {
            if (raw.isNullOrBlank()) return NovelReaderSettings()
            val fields = PureJsonObjectParser(raw).parseObject() ?: return NovelReaderSettings()
            val defaults = NovelReaderSettings()
            return NovelReaderSettings(
                paperTheme = NovelPaperTheme.fromStored(fields["paperTheme"] as? String),
                fontSizeSp = (fields["fontSizeSp"] as? Number)?.toFloat() ?: defaults.fontSizeSp,
                lineHeightMultiplier = (fields["lineHeightMultiplier"] as? Number)?.toFloat()
                    ?: defaults.lineHeightMultiplier,
                horizontalPaddingDp = (fields["horizontalPaddingDp"] as? Number)
                    ?.toDouble()
                    ?.takeIf { it.isFinite() }
                    ?.toInt()
                    ?: defaults.horizontalPaddingDp,
                paragraphSpacingDp = (fields["paragraphSpacingDp"] as? Number)
                    ?.toDouble()
                    ?.takeIf { it.isFinite() }
                    ?.toInt()
                    ?: defaults.paragraphSpacingDp,
                indentFirstLine = (fields["indentFirstLine"] as? Boolean) ?: defaults.indentFirstLine,
                useSerifFont = (fields["useSerifFont"] as? Boolean) ?: defaults.useSerifFont,
                volumeKeyPagingEnabled = (fields["volumeKeyPagingEnabled"] as? Boolean)
                    ?: defaults.volumeKeyPagingEnabled,
                volumeKeyReversed = (fields["volumeKeyReversed"] as? Boolean) ?: defaults.volumeKeyReversed,
                pageTurnMode = NovelPageTurnMode.fromStored(fields["pageTurnMode"] as? String),
                showFloorMeta = (fields["showFloorMeta"] as? Boolean) ?: defaults.showFloorMeta
            ).normalized()
        }
    }
}

private fun escapeJsonString(value: String): String {
    val sb = StringBuilder(value.length)
    for (ch in value) {
        when (ch) {
            '\\' -> sb.append("\\\\")
            '"' -> sb.append("\\\"")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private class PureJsonObjectParser(private val input: String) {
    private var pos = 0

    fun parseObject(): Map<String, Any?>? {
        skipWhitespace()
        if (!consume('{')) return null
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            skipWhitespace()
            return if (pos == input.length) map else null
        }
        while (pos < input.length) {
            skipWhitespace()
            val key = readString() ?: return null
            skipWhitespace()
            if (!consume(':')) return null
            skipWhitespace()
            val value = readValue()
            if (value === PARSE_ERROR) return null
            map[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    skipWhitespace()
                    return if (pos == input.length) map else null
                }
                else -> return null
            }
        }
        return null
    }

    private fun readValue(): Any? = when (peek()) {
        '"' -> readString() ?: PARSE_ERROR
        't' -> if (consumeLiteral("true")) true else PARSE_ERROR
        'f' -> if (consumeLiteral("false")) false else PARSE_ERROR
        'n' -> if (consumeLiteral("null")) null else PARSE_ERROR
        '{' -> if (skipNested('{', '}')) SKIPPED_CONTAINER else PARSE_ERROR
        '[' -> if (skipNested('[', ']')) SKIPPED_CONTAINER else PARSE_ERROR
        '-', in '0'..'9' -> readNumber() ?: PARSE_ERROR
        else -> PARSE_ERROR
    }

    private fun readString(): String? {
        if (!consume('"')) return null
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) return null
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) return null
                            val hex = input.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> return null
                    }
                }
                else -> {
                    if (ch < ' ') return null
                    sb.append(ch)
                }
            }
        }
        return null
    }

    private fun readNumber(): Number? {
        val start = pos
        if (peek() == '-') pos++
        if (pos >= input.length) return null
        if (input[pos] == '0') {
            pos++
        } else if (input[pos] in '1'..'9') {
            while (pos < input.length && input[pos] in '0'..'9') pos++
        } else {
            return null
        }
        if (pos < input.length && input[pos] == '.') {
            pos++
            if (pos >= input.length || input[pos] !in '0'..'9') return null
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
            if (pos >= input.length || input[pos] !in '0'..'9') return null
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        val token = input.substring(start, pos)
        return token.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun skipNested(open: Char, close: Char): Boolean {
        if (!consume(open)) return false
        var depth = 1
        while (pos < input.length && depth > 0) {
            when (input[pos]) {
                '"' -> if (readString() == null) return false
                open -> {
                    depth++
                    pos++
                }
                close -> {
                    depth--
                    pos++
                }
                else -> pos++
            }
        }
        return depth == 0
    }

    private fun consumeLiteral(literal: String): Boolean {
        if (!input.startsWith(literal, pos)) return false
        pos += literal.length
        return true
    }

    private fun consume(expected: Char): Boolean {
        if (pos >= input.length || input[pos] != expected) return false
        pos++
        return true
    }

    private fun peek(): Char? = if (pos < input.length) input[pos] else null

    private fun skipWhitespace() {
        while (pos < input.length) {
            when (input[pos]) {
                ' ', '\t', '\r', '\n' -> pos++
                else -> return
            }
        }
    }

    private companion object {
        val PARSE_ERROR = Any()
        val SKIPPED_CONTAINER = Any()
    }
}
