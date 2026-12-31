package com.mioo.dao.ui.theme

import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.ThemeSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ThemeSchedulePolicyTest {

    @Test
    fun `overnight window evaluates boundary minutes accurately`() {
        val schedule = ThemeSchedule(darkStartHour = 22, darkStartMinute = 0, darkEndHour = 7, darkEndMinute = 0)
        assertFalse(ThemeSchedulePolicy.isDarkAt(schedule, 21 * 60 + 59))
        assertTrue(ThemeSchedulePolicy.isDarkAt(schedule, 22 * 60))
        assertTrue(ThemeSchedulePolicy.isDarkAt(schedule, 0))
        assertTrue(ThemeSchedulePolicy.isDarkAt(schedule, 6 * 60 + 59))
        assertFalse(ThemeSchedulePolicy.isDarkAt(schedule, 7 * 60))
        assertFalse(ThemeSchedulePolicy.isDarkAt(schedule, 12 * 60))
    }

    @Test
    fun `same-day window evaluates boundary minutes accurately`() {
        val schedule = ThemeSchedule(darkStartHour = 8, darkStartMinute = 0, darkEndHour = 18, darkEndMinute = 0)
        assertFalse(ThemeSchedulePolicy.isDarkAt(schedule, 7 * 60 + 59))
        assertTrue(ThemeSchedulePolicy.isDarkAt(schedule, 8 * 60))
        assertTrue(ThemeSchedulePolicy.isDarkAt(schedule, 17 * 60 + 59))
        assertFalse(ThemeSchedulePolicy.isDarkAt(schedule, 18 * 60))
    }

    @Test
    fun `millisUntilNextBoundary computes exact wait to next start or end`() {
        val schedule = ThemeSchedule(darkStartHour = 22, darkStartMinute = 0, darkEndHour = 7, darkEndMinute = 0)
        val tz = TimeZone.getTimeZone("UTC")

        fun utcMillis(day: Int, hour: Int, minute: Int, second: Int = 0): Long {
            return Calendar.getInstance(tz).apply {
                set(2026, Calendar.DECEMBER, day, hour, minute, second)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // 21:50 -> 10 minutes to 22:00
        assertEquals(10 * 60_000L, ThemeSchedulePolicy.millisUntilNextBoundary(schedule, utcMillis(18, 21, 50), tz))
        // 23:30 -> 7h30m to next day 07:00
        assertEquals((7 * 60 + 30) * 60_000L, ThemeSchedulePolicy.millisUntilNextBoundary(schedule, utcMillis(18, 23, 30), tz))
        // 06:45 -> 15 minutes to 07:00
        assertEquals(15 * 60_000L, ThemeSchedulePolicy.millisUntilNextBoundary(schedule, utcMillis(19, 6, 45), tz))
        // 08:00 -> 14 hours to 22:00
        assertEquals(14 * 60 * 60_000L, ThemeSchedulePolicy.millisUntilNextBoundary(schedule, utcMillis(19, 8, 0), tz))
    }

    @Test
    fun `resolveEffectiveDarkTheme respects all theme modes`() {
        val disabledSchedule = ThemeSchedule(enabled = false, darkStartHour = 22, darkStartMinute = 0, darkEndHour = 7, darkEndMinute = 0)
        val enabledSchedule = ThemeSchedule(enabled = true, darkStartHour = 22, darkStartMinute = 0, darkEndHour = 7, darkEndMinute = 0)
        val tz = TimeZone.getTimeZone("UTC")
        val nightMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 18, 23, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 18, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertTrue(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.SYSTEM, systemDark = true, schedule = disabledSchedule, nowMillis = dayMillis, timeZone = tz))
        assertFalse(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.SYSTEM, systemDark = false, schedule = disabledSchedule, nowMillis = nightMillis, timeZone = tz))
        assertFalse(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.LIGHT, systemDark = true, schedule = disabledSchedule, nowMillis = nightMillis, timeZone = tz))
        assertTrue(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.DARK, systemDark = false, schedule = disabledSchedule, nowMillis = dayMillis, timeZone = tz))
        assertTrue(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.LIGHT, systemDark = false, schedule = enabledSchedule, nowMillis = nightMillis, timeZone = tz))
        assertFalse(ThemeSchedulePolicy.resolveEffectiveDarkTheme(ThemeMode.DARK, systemDark = true, schedule = enabledSchedule, nowMillis = dayMillis, timeZone = tz))
    }

    @Test
    fun `validateInput checks range, empty input, and equal endpoints`() {
        val valid = ThemeSchedulePolicy.validateInput("22", "00", "07", "30")
        assertNull(valid.error)
        assertEquals(22, valid.startHour)
        assertEquals(0, valid.startMinute)
        assertEquals(7, valid.endHour)
        assertEquals(30, valid.endMinute)

        val outOfRange = ThemeSchedulePolicy.validateInput("24", "00", "07", "60")
        assertNotNull(outOfRange.error)
        assertTrue(ThemeScheduleField.START_HOUR in outOfRange.invalidFields)
        assertTrue(ThemeScheduleField.END_MINUTE in outOfRange.invalidFields)

        val empty = ThemeSchedulePolicy.validateInput("", "00", "07", "00")
        assertNotNull(empty.error)
        assertTrue(ThemeScheduleField.START_HOUR in empty.invalidFields)

        val same = ThemeSchedulePolicy.validateInput("22", "00", "22", "00")
        assertNotNull(same.error)
        assertTrue(ThemeScheduleField.RANGE in same.invalidFields)
    }
}
