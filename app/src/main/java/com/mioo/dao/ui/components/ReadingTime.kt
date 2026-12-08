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

private val readingTimeCacheLock = Any()
private val parsedReadingTimeCache =
    object : LinkedHashMap<String, ParsedReadingTime>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedReadingTime>?): Boolean =
            size > 512
    }

private fun parseServerReadingTime(trimmed: String): LocalDateTime? {
    synchronized(readingTimeCacheLock) {
        parsedReadingTimeCache[trimmed]?.let { return it.value }
    }
    val match = serverReadingTime.matchEntire(trimmed)
    val parsed = if (match != null) {
        runCatching {
            LocalDateTime.parse("${match.groupValues[1]} ${match.groupValues[2]}", readingTimeParser)
        }.getOrNull()
    } else null
    synchronized(readingTimeCacheLock) {
        parsedReadingTimeCache[trimmed] = ParsedReadingTime(parsed)
    }
    return parsed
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

private fun currentNowSnapshot(): LocalDateTime {
    val nowMs = System.currentTimeMillis()
    val prev = cachedNowDateTime
    if (nowMs - cachedNowMs < 30_000L && prev !== LocalDateTime.MIN) {
        return prev
    }
    val fresh = LocalDateTime.now()
    if (prev !== LocalDateTime.MIN && (fresh.toLocalDate() != prev.toLocalDate() || fresh.minute != prev.minute)) {
        headerTimeCache.clear()
    }
    cachedNowDateTime = fresh
    cachedNowMs = nowMs
    return fresh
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
