package com.mioo.dao.ui.components

import java.time.LocalDateTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val serverReadingTime = Regex("""^(\d{4}-\d{1,2}-\d{1,2})(?:\([^)]*\)|（[^）]*）)?[ T]?(\d{1,2}:\d{2}(?::\d{2})?)$""")
private val readingTimeParser = DateTimeFormatter.ofPattern("uuuu-M-d H:mm[:ss]", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val readingClockSeconds = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
private val readingClockMinutes = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val readingMonthDaySeconds = DateTimeFormatter.ofPattern("MM/dd HH:mm:ss", Locale.ROOT)
private val readingMonthDayMinutes = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
private val readingYearDaySeconds = DateTimeFormatter.ofPattern("yy-MM-dd HH:mm:ss", Locale.ROOT)
private val readingYearDayMinutes = DateTimeFormatter.ofPattern("yy-MM-dd HH:mm", Locale.ROOT)

private class ParsedReadingTime(val value: LocalDateTime?)

private val INVALID_READING_TIME = ParsedReadingTime(null)
private val parsedReadingTimeFastRead = ConcurrentHashMap<String, ParsedReadingTime>(256)
private val readingTimeCacheLock = Any()
private val parsedReadingTimeCache =
    object : LinkedHashMap<String, ParsedReadingTime>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedReadingTime>?): Boolean {
            val shouldRemove = size > 512
            if (shouldRemove && eldest != null) {
                parsedReadingTimeFastRead.remove(eldest.key)
            }
            return shouldRemove
        }
    }

private fun parseServerReadingTimeFast(trimmed: String): ParsedReadingTime? {
    val len = trimmed.length
    if (len < 12) return INVALID_READING_TIME
    val d0 = trimmed[0] - '0'
    val d1 = trimmed[1] - '0'
    val d2 = trimmed[2] - '0'
    val d3 = trimmed[3] - '0'
    if (d0 !in 0..9 || d1 !in 0..9 || d2 !in 0..9 || d3 !in 0..9 || trimmed[4] != '-') {
        return INVALID_READING_TIME
    }
    val year = d0 * 1000 + d1 * 100 + d2 * 10 + d3
    var pos = 5
    if (pos >= len) return INVALID_READING_TIME
    val m0 = trimmed[pos] - '0'
    if (m0 !in 0..9) return INVALID_READING_TIME
    pos++
    var month = m0
    if (pos < len) {
        val m1 = trimmed[pos] - '0'
        if (m1 in 0..9) {
            month = month * 10 + m1
            pos++
        }
    }
    if (pos >= len || trimmed[pos] != '-') return INVALID_READING_TIME
    pos++
    if (pos >= len) return INVALID_READING_TIME
    val day0 = trimmed[pos] - '0'
    if (day0 !in 0..9) return INVALID_READING_TIME
    pos++
    var day = day0
    if (pos < len) {
        val day1 = trimmed[pos] - '0'
        if (day1 in 0..9) {
            day = day * 10 + day1
            pos++
        }
    }
    var hasDelimiter = false
    if (pos < len) {
        val ch = trimmed[pos]
        if (ch == '(' || ch == '（') {
            val closeChar = if (ch == '(') ')' else '）'
            val closeIndex = trimmed.indexOf(closeChar, pos + 1)
            if (closeIndex < 0) return INVALID_READING_TIME
            pos = closeIndex + 1
            hasDelimiter = true
        }
    }
    if (pos < len && (trimmed[pos] == ' ' || trimmed[pos] == 'T')) {
        pos++
        hasDelimiter = true
    }
    if (!hasDelimiter) return null
    if (pos >= len) return null
    val h0 = trimmed[pos] - '0'
    if (h0 !in 0..9) return null
    pos++
    var hour = h0
    if (pos < len) {
        val h1 = trimmed[pos] - '0'
        if (h1 in 0..9) {
            hour = hour * 10 + h1
            pos++
        }
    }
    if (pos + 3 > len || trimmed[pos] != ':') return null
    pos++
    val min0 = trimmed[pos] - '0'
    val min1 = trimmed[pos + 1] - '0'
    if (min0 !in 0..9 || min1 !in 0..9) return null
    val minute = min0 * 10 + min1
    pos += 2
    var second = 0
    if (pos < len) {
        if (pos + 3 != len || trimmed[pos] != ':') return null
        val s0 = trimmed[pos + 1] - '0'
        val s1 = trimmed[pos + 2] - '0'
        if (s0 !in 0..9 || s1 !in 0..9) return null
        second = s0 * 10 + s1
    }
    if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) {
        return INVALID_READING_TIME
    }
    val parsed = runCatching { LocalDateTime.of(year, month, day, hour, minute, second) }.getOrNull()
    return if (parsed != null) ParsedReadingTime(parsed) else INVALID_READING_TIME
}

private fun parseServerReadingTime(trimmed: String): LocalDateTime? {
    parsedReadingTimeFastRead[trimmed]?.let { return it.value }
    synchronized(readingTimeCacheLock) {
        parsedReadingTimeCache[trimmed]?.let { existing ->
            parsedReadingTimeFastRead[trimmed] = existing
            return existing.value
        }
    }
    val result = parseServerReadingTimeFast(trimmed) ?: run {
        val match = serverReadingTime.matchEntire(trimmed)
        val parsed = if (match != null) {
            runCatching {
                LocalDateTime.parse("${match.groupValues[1]} ${match.groupValues[2]}", readingTimeParser)
            }.getOrNull()
        } else null
        if (parsed != null) ParsedReadingTime(parsed) else INVALID_READING_TIME
    }
    synchronized(readingTimeCacheLock) {
        parsedReadingTimeCache[trimmed] = result
        parsedReadingTimeFastRead[trimmed] = result
    }
    return result.value
}

internal fun prewarmReadingTimes(rawTimes: Collection<String>) {
    for (raw in rawTimes) {
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) parseServerReadingTime(trimmed)
    }
}

internal fun formatReadingTime(raw: String, now: LocalDateTime = LocalDateTime.now()): String {
    val time = parseServerReadingTime(raw.trim()) ?: return raw
    return formatReadingDateTime(time, now)
}

@Volatile
private var cachedNowMs: Long = 0L
@Volatile
private var cachedNowDateTime: LocalDateTime = LocalDateTime.MIN
private val headerTimeCache = ConcurrentHashMap<String, String>(256)
private val readingTimeCache = ConcurrentHashMap<String, String>(256)

private fun currentNowSnapshot(): LocalDateTime {
    val nowMs = System.currentTimeMillis()
    val prev = cachedNowDateTime
    if (nowMs - cachedNowMs < 30_000L && prev !== LocalDateTime.MIN) {
        return prev
    }
    val fresh = LocalDateTime.now()
    if (prev !== LocalDateTime.MIN && (fresh.toLocalDate() != prev.toLocalDate() || fresh.minute != prev.minute)) {
        headerTimeCache.clear()
        readingTimeCache.clear()
    }
    cachedNowDateTime = fresh
    cachedNowMs = nowMs
    return fresh
}

/** Pre-populates [readingTimeCache] off the main thread for visible list rows. */
internal fun prewarmFormattedReadingTimes(rawTimes: Iterable<String>) {
    val now = currentNowSnapshot()
    for (raw in rawTimes) {
        if (raw.isBlank() || readingTimeCache.containsKey(raw)) continue
        val formatted = formatReadingTime(raw, now)
        if (readingTimeCache.size > 512) {
            readingTimeCache.clear()
        }
        readingTimeCache[raw] = formatted
    }
}

/** Cached formatted reading time label; lock-free on hit. */
internal fun formatReadingTimeCached(raw: String): String {
    if (raw.isBlank()) return raw
    readingTimeCache[raw]?.let { return it }
    val formatted = formatReadingTime(raw, currentNowSnapshot())
    if (readingTimeCache.size > 512) {
        readingTimeCache.clear()
    }
    readingTimeCache[raw] = formatted
    return formatted
}

/** Cached `" · <time>"` label for reading headers; lock-free on hit. */
internal fun formatReadingHeaderTime(raw: String): String {
    headerTimeCache[raw]?.let { return it }
    val formatted = " · ${formatReadingTime(raw, currentNowSnapshot())}"
    if (headerTimeCache.size > 512) {
        headerTimeCache.clear()
    }
    headerTimeCache[raw] = formatted
    return formatted
}

internal fun formatReadingTimestamp(timestamp: Long, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault(), includeSeconds: Boolean = true): String =
    formatReadingDateTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), zone), now, includeSeconds)

private fun formatReadingDateTime(time: LocalDateTime, now: LocalDateTime, includeSeconds: Boolean = true): String {
    val postDate = time.toLocalDate()
    val today = now.toLocalDate()
    val daysAgo = if (postDate == today) 0L else today.toEpochDay() - postDate.toEpochDay()
    // Seven calendar days are exact here because both values are local date-times.
    val recent = includeSeconds && (daysAgo < 7L ||
        (daysAgo == 7L && now.toLocalTime().isBefore(time.toLocalTime())))
    val clock = if (recent) readingClockSeconds else readingClockMinutes
    return when (daysAgo) {
        0L, 1L -> buildString(12) {
            append(if (daysAgo == 0L) "今天 " else "昨天 ")
            clock.formatTo(time, this)
        }
        else -> time.format(if (time.year == now.year) {
            if (recent) readingMonthDaySeconds else readingMonthDayMinutes
        } else {
            if (recent) readingYearDaySeconds else readingYearDayMinutes
        })
    }
}
