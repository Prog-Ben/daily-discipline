package com.daily.discipline.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Local-day key used for rollover and history, e.g. "2026-12-06". */
fun todayKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

/** "Sunday, 6 December 2026" — shown under the progress header. */
fun formatFullDate(date: Date = Date()): String =
    SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(date)

/** "9:41 AM" — shown next to completed tasks. */
fun formatTime(millis: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

/** Milliseconds from now until 00:00:01 local time tomorrow. */
fun millisUntilMidnight(): Long {
    val next = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 1)
        set(Calendar.MILLISECOND, 0)
    }
    return maxOf(1000L, next.timeInMillis - System.currentTimeMillis())
}
