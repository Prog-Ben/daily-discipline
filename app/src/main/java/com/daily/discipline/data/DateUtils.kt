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

/**
 * The "app day" key for a moment, given the daily reset time.
 *
 * The app day that contains [nowMillis] starts at [resetHour]:[resetMinute]
 * on its key date and ends at the same time the next day. A moment before
 * the reset time belongs to the previous date's app day (e.g. 02:00 with a
 * 04:00 reset is still the previous day's app day). With the default reset
 * of 00:00 this is exactly the calendar day, so existing history is
 * unaffected.
 */
fun appDayKey(
    nowMillis: Long = System.currentTimeMillis(),
    resetHour: Int = 0,
    resetMinute: Int = 0
): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val beforeReset = cal.get(Calendar.HOUR_OF_DAY) < resetHour ||
        (cal.get(Calendar.HOUR_OF_DAY) == resetHour &&
            cal.get(Calendar.MINUTE) < resetMinute)
    if (beforeReset) cal.add(Calendar.DAY_OF_YEAR, -1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
}

/** Milliseconds from now until the next daily reset moment. */
fun millisUntilReset(resetHour: Int, resetMinute: Int): Long {
    val next = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, resetHour)
        set(Calendar.MINUTE, resetMinute)
        set(Calendar.SECOND, 1)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }
    return maxOf(1000L, next.timeInMillis - System.currentTimeMillis())
}

/** "12:00 AM" for a reset hour/minute, in the device locale. */
fun formatResetTime(hour: Int, minute: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
}

/** Epoch millis for a local day key ("yyyy-MM-dd") at the given hour/minute (device timezone). */
fun millisForDayAndTime(dayKey: String, hour: Int, minute: Int): Long {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { isLenient = false }
    val date = try {
        format.parse(dayKey)
    } catch (e: Exception) {
        null
    } ?: return System.currentTimeMillis()
    return Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

/** Hour (0-23) of an epoch-millis timestamp in the device timezone. */
fun hourOf(millis: Long): Int =
    Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)

/** Minute of an epoch-millis timestamp in the device timezone. */
fun minuteOf(millis: Long): Int =
    Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.MINUTE)

/**
 * UTC-midnight millis for a day key, for Material3 DatePicker state —
 * the picker works in UTC, so a local parse would shift the date in
 * timezones behind UTC. Null when the key is malformed.
 */
fun utcMillisForDayKey(dayKey: String): Long? {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
        isLenient = false
    }
    return try {
        format.parse(dayKey)?.time
    } catch (e: Exception) {
        null
    }
}

/** Day key for UTC-midnight millis, as returned by Material3 DatePicker. */
fun utcDateKey(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    return format.format(Date(millis))
}

/** "6 Dec 2026" — short date for picker buttons and dialog rows. */
fun formatShortDate(dayKey: String): String {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { isLenient = false }
    val date = try {
        parsed.parse(dayKey)
    } catch (e: Exception) {
        null
    } ?: return dayKey
    return SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(date)
}
