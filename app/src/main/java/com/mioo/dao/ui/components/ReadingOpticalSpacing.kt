package com.mioo.dao.ui.components

private const val OPTICAL_KIND_OTHER = 0
private const val OPTICAL_KIND_ASCII_ALNUM = 1
private const val OPTICAL_KIND_HAN = 2

// HTML anchors and quote annotations bypass this function. Protect unlinked URLs and
// parenthesized faces too; never change a destination, identifier, or face internally.
internal fun withReadingOpticalSpacing(text: String): String {
    if (text.length < 2) return text
    // A Han/ASCII boundary always has one non-ASCII UTF-16 unit next to an ASCII
    // letter or digit. Skip the full scanner whenever no candidate pair exists.
    for (index in 1 until text.length) {
        val previous = text[index - 1]
        val current = text[index]
        if ((previous > '\u007F' && current.isAsciiLetterOrDigit()) ||
            (current > '\u007F' && previous.isAsciiLetterOrDigit())
        ) {
            return spaceMixedReadingText(text)
        }
    }
    return text
}

private fun Char.isAsciiLetterOrDigit(): Boolean =
    this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9'

private fun isRegexWhitespace(ch: Char): Boolean =
    ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u000B' || ch == '\u000C'

private fun isHanCodePoint(cp: Int): Boolean =
    if (cp in 0x4E00..0x9FFF) true
    else if (cp < 0x2E80) false
    else Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN

private fun matchOpticalProtectedEnd(text: String, start: Int): Int {
    val n = text.length
    val c = text[start]
    when (c) {
        'h', 'H' -> {
            val prefixLen = when {
                text.regionMatches(start, "https://", 0, 8, ignoreCase = true) -> 8
                text.regionMatches(start, "http://", 0, 7, ignoreCase = true) -> 7
                else -> 0
            }
            if (prefixLen > 0) {
                var j = start + prefixLen
                while (j < n && !isRegexWhitespace(text[j]) && text[j] != '<' && text[j] != '>') j++
                return if (j > start + prefixLen) j else -1
            }
            return -1
        }
        'f', 'F' -> {
            if (text.regionMatches(start, "ftp://", 0, 6, ignoreCase = true)) {
                var j = start + 6
                while (j < n && !isRegexWhitespace(text[j]) && text[j] != '<' && text[j] != '>') j++
                return if (j > start + 6) j else -1
            }
            return -1
        }
        'w', 'W' -> {
            if (text.regionMatches(start, "www.", 0, 4, ignoreCase = true)) {
                var j = start + 4
                while (j < n && !isRegexWhitespace(text[j]) && text[j] != '<' && text[j] != '>') j++
                return if (j > start + 4) j else -1
            }
            return -1
        }
        '>' -> {
            if (start + 2 < n && text[start + 1] == '>' && text[start + 2] in '0'..'9') {
                var j = start + 3
                while (j < n && text[j] in '0'..'9') j++
                return j
            }
            return -1
        }
        'n', 'N' -> {
            if (start + 3 < n &&
                (text[start + 1] == 'o' || text[start + 1] == 'O') &&
                text[start + 2] == '.' &&
                text[start + 3] in '0'..'9'
            ) {
                var j = start + 4
                while (j < n && text[j] in '0'..'9') j++
                return j
            }
            return -1
        }
        '(' -> {
            val limit = minOf(n - 1, start + 65)
            var j = start + 1
            while (j <= limit) {
                val ch = text[j]
                if (ch == '(' || ch == '\n') return -1
                if (ch == ')') return if (j >= start + 2) j + 1 else -1
                j++
            }
            return -1
        }
        '|' -> {
            val limit = minOf(n - 1, start + 33)
            var lastClose = -1
            var j = start + 1
            while (j <= limit) {
                val ch = text[j]
                if (ch == '|' || ch == '\n') break
                if (j >= start + 2 && ch == ')') lastClose = j
                j++
            }
            return if (lastClose >= 0) lastClose + 1 else -1
        }
        else -> return -1
    }
}

private fun spaceMixedReadingText(text: String): String {
    val n = text.length
    var sb: StringBuilder? = null
    var copiedUntil = 0
    var prevKind = OPTICAL_KIND_OTHER
    var i = 0
    while (i < n) {
        val protectedEnd = matchOpticalProtectedEnd(text, i)
        if (protectedEnd > 0) {
            i = protectedEnd
            prevKind = OPTICAL_KIND_OTHER
            continue
        }
        val c = text[i]
        val step: Int
        val cp: Int
        if (Character.isHighSurrogate(c) && i + 1 < n && Character.isLowSurrogate(text[i + 1])) {
            cp = Character.toCodePoint(c, text[i + 1])
            step = 2
        } else {
            cp = c.code
            step = 1
        }
        val kind = if (step == 1 && c.isAsciiLetterOrDigit()) {
            OPTICAL_KIND_ASCII_ALNUM
        } else if (isHanCodePoint(cp)) {
            OPTICAL_KIND_HAN
        } else {
            OPTICAL_KIND_OTHER
        }
        if ((prevKind == OPTICAL_KIND_HAN && kind == OPTICAL_KIND_ASCII_ALNUM) ||
            (prevKind == OPTICAL_KIND_ASCII_ALNUM && kind == OPTICAL_KIND_HAN)
        ) {
            val out = sb ?: StringBuilder(n + 8).also { sb = it }
            out.append(text, copiedUntil, i)
            out.append('\u2009')
            copiedUntil = i
        }
        prevKind = kind
        i += step
    }
    return sb?.append(text, copiedUntil, n)?.toString() ?: text
}
