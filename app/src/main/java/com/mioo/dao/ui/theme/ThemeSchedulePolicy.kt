package com.mioo.dao.ui.theme

import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.ThemeSchedule
import java.util.Calendar
import java.util.TimeZone

enum class ThemeScheduleField {
    START_HOUR,
    START_MINUTE,
    END_HOUR,
    END_MINUTE,
    RANGE
}

data class ThemeScheduleValidation(
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val error: String? = null,
    val invalidFields: Set<ThemeScheduleField> = emptySet()
)

object ThemeSchedulePolicy {

    fun isDarkAt(schedule: ThemeSchedule, nowMinutesOfDay: Int): Boolean {
        val start = schedule.darkStartHour.coerceIn(0, 23) * 60 + schedule.darkStartMinute.coerceIn(0, 59)
        val end = schedule.darkEndHour.coerceIn(0, 23) * 60 + schedule.darkEndMinute.coerceIn(0, 59)
        if (start == end) return false
        return if (start > end) {
            nowMinutesOfDay >= start || nowMinutesOfDay < end
        } else {
            nowMinutesOfDay in start until end
        }
    }

    fun isDarkNow(
        schedule: ThemeSchedule,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val minutesOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return isDarkAt(schedule, minutesOfDay)
    }

    fun resolveEffectiveDarkTheme(
        themeMode: ThemeMode,
        systemDark: Boolean,
        schedule: ThemeSchedule,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean = if (schedule.enabled) {
        isDarkNow(schedule, nowMillis, timeZone)
    } else {
        when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    }

    fun millisUntilNextBoundary(
        schedule: ThemeSchedule,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val startHour = schedule.darkStartHour.coerceIn(0, 23)
        val startMinute = schedule.darkStartMinute.coerceIn(0, 59)
        val endHour = schedule.darkEndHour.coerceIn(0, 23)
        val endMinute = schedule.darkEndMinute.coerceIn(0, 59)

        val candidates = listOf(startHour to startMinute, endHour to endMinute)
        var minDelay = Long.MAX_VALUE

        for ((hour, minute) in candidates) {
            val next = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val diff = next.timeInMillis - nowMillis
            if (diff < minDelay) {
                minDelay = diff
            }
        }
        return minDelay.coerceAtLeast(1_000L)
    }

    fun validateInput(
        startHourRaw: String,
        startMinuteRaw: String,
        endHourRaw: String,
        endMinuteRaw: String
    ): ThemeScheduleValidation {
        val invalid = linkedSetOf<ThemeScheduleField>()
        val sh = startHourRaw.trim().toIntOrNull()?.takeIf { it in 0..23 }
            ?: run { invalid.add(ThemeScheduleField.START_HOUR); null }
        val sm = startMinuteRaw.trim().toIntOrNull()?.takeIf { it in 0..59 }
            ?: run { invalid.add(ThemeScheduleField.START_MINUTE); null }
        val eh = endHourRaw.trim().toIntOrNull()?.takeIf { it in 0..23 }
            ?: run { invalid.add(ThemeScheduleField.END_HOUR); null }
        val em = endMinuteRaw.trim().toIntOrNull()?.takeIf { it in 0..59 }
            ?: run { invalid.add(ThemeScheduleField.END_MINUTE); null }

        if (sh == null || sm == null || eh == null || em == null) {
            return ThemeScheduleValidation(
                startHour = sh,
                startMinute = sm,
                endHour = eh,
                endMinute = em,
                error = "请输入有效的 24 小时制时间（00–23:00–59）",
                invalidFields = invalid
            )
        }

        if (sh == eh && sm == em) {
            invalid.add(ThemeScheduleField.RANGE)
            return ThemeScheduleValidation(
                startHour = sh,
                startMinute = sm,
                endHour = eh,
                endMinute = em,
                error = "开始与恢复时间不能相同",
                invalidFields = invalid
            )
        }

        return ThemeScheduleValidation(
            startHour = sh,
            startMinute = sm,
            endHour = eh,
            endMinute = em
        )
    }
}
