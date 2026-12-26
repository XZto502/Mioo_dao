package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReadingTimeTest {

    @Test
    fun formatsRecentAndHistoricServerTimestampsConsistentlyWithCache() {
        val now = LocalDateTime.of(2026, 11, 20, 14, 30, 0)
        val rawToday = "2026-11-20(五)14:15:22"
        val rawYesterday = "2026-11-19(四)09:05:10"
        val rawOlderSameYear = "2026-08-01(六)21:40:00"
        val rawPrevYear = "2025-12-31(三)23:59:59"

        prewarmReadingTimes(listOf(rawToday, rawYesterday, rawOlderSameYear, rawPrevYear))

        assertEquals("今天 14:15:22", formatReadingTime(rawToday, now))
        assertEquals("昨天 09:05:10", formatReadingTime(rawYesterday, now))
        assertEquals("08-01 21:40", formatReadingTime(rawOlderSameYear, now))
        assertEquals("25-12-31 23:59", formatReadingTime(rawPrevYear, now))
        // Re-evaluating with a different `now` still computes relative label accurately from cached LocalDateTime
        val nextDay = LocalDateTime.of(2026, 11, 21, 8, 0, 0)
        assertEquals("昨天 14:15:22", formatReadingTime(rawToday, nextDay))
    }

    @Test
    fun returnsInvalidTimestampsVerbatim() {
        val now = LocalDateTime.of(2026, 11, 20, 14, 30, 0)
        assertEquals("invalid-date", formatReadingTime("invalid-date", now))
        assertEquals("", formatReadingTime("", now))
    }

    @Test
    fun formatReadingTimeCached_matchesFormatReadingTimeAndHitsCache() {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        val now = LocalDateTime.now().withSecond(15).withNano(0)
        val samples = listOf(
            now.format(formatter),
            now.minusDays(1).format(formatter),
            "2024-03-15(五)08:09:10",
            "2020-01-02 03:04:05",
            "invalid-date",
            "",
            "   "
        )

        for (raw in samples) {
            val expected = formatReadingTime(raw)
            val first = formatReadingTimeCached(raw)
            val second = formatReadingTimeCached(raw)
            assertEquals(expected, first)
            assertSame(first, second)
        }
    }

    @Test
    fun prewarmFormattedReadingTimes_populatesCacheAndHandlesOverflow() {
        val base = LocalDateTime.of(2023, 6, 1, 10, 0, 0)
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        val batch = (0 until 600).map { offset ->
            base.plusMinutes(offset.toLong()).format(formatter)
        }

        prewarmFormattedReadingTimes(batch)

        val tail = batch.last()
        val cached = formatReadingTimeCached(tail)
        assertEquals(formatReadingTime(tail), cached)
        assertSame(cached, formatReadingTimeCached(tail))
    }
}
