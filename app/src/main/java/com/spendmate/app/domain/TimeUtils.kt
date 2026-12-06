package com.spendmate.app.domain

import java.util.Calendar
import java.util.TimeZone

object TimeUtils {
    private fun cal(millis: Long = System.currentTimeMillis()): Calendar =
        Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = millis }

    /** Start of the day containing [millis], in the device timezone. */
    fun dayStart(millis: Long = System.currentTimeMillis()): Long =
        cal(millis).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun dayEnd(millis: Long = System.currentTimeMillis()): Long = dayStart(millis) + 86_400_000L - 1

    fun weekStart(millis: Long = System.currentTimeMillis()): Long {
        val c = cal(millis)
        val dow = c.get(Calendar.DAY_OF_WEEK)
        val shift = (dow - c.firstDayOfWeek + 7) % 7
        return dayStart(millis) - shift * 86_400_000L
    }

    fun monthStart(millis: Long = System.currentTimeMillis()): Long =
        cal(millis).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun monthEnd(millis: Long = System.currentTimeMillis()): Long {
        val c = cal(millis)
        val last = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        c.set(Calendar.DAY_OF_MONTH, last)
        return dayEnd(c.timeInMillis)
    }

    fun lastMonthRange(millis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val c = cal(millis).apply { add(Calendar.MONTH, -1) }
        return monthStart(c.timeInMillis) to monthEnd(c.timeInMillis)
    }

    fun todayDayOfMonth(): Int = cal().get(Calendar.DAY_OF_MONTH)
    fun daysInMonth(): Int = cal().getActualMaximum(Calendar.DAY_OF_MONTH)
    fun dateKey(millis: Long = System.currentTimeMillis()): String {
        val c = cal(millis)
        return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }
}
