package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CalendarDayItem(
    val dateKey: String,
    val dayOfWeekShort: String,
    val dayOfMonth: String,
    val isToday: Boolean
)

object DateKeyUtils {
    private val isoRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val timeRegex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")

    fun isValidDateKey(key: String): Boolean = isoRegex.matches(key)

    fun isValidDueTime(time: String): Boolean = timeRegex.matches(time)

    fun todayKey(): String = formatIso(Calendar.getInstance().time)

    fun addDays(dateKey: String, deltaDays: Int): String {
        val cal = parseCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return formatIso(cal.time)
    }

    fun formatFullDateHeader(dateKey: String): String {
        val date = parseCalendar(dateKey).time
        val formatter = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        return formatter.format(date)
    }

    fun formatShortMonthDay(dateKey: String): String {
        val date = parseCalendar(dateKey).time
        val formatter = SimpleDateFormat("MMM d", Locale.getDefault())
        return formatter.format(date)
    }

    fun buildSevenDayStrip(centerDateKey: String): List<CalendarDayItem> {
        val today = todayKey()
        val dowFormatter = SimpleDateFormat("EEE", Locale.getDefault())
        val dayFormatter = SimpleDateFormat("d", Locale.getDefault())
        return (-3..3).map { offset ->
            val key = addDays(centerDateKey, offset)
            val date = parseCalendar(key).time
            CalendarDayItem(
                dateKey = key,
                dayOfWeekShort = dowFormatter.format(date).uppercase(Locale.getDefault()),
                dayOfMonth = dayFormatter.format(date),
                isToday = key == today
            )
        }
    }

    fun buildLastSevenDays(endDateKey: String = todayKey()): List<CalendarDayItem> {
        val today = todayKey()
        val dowFormatter = SimpleDateFormat("EEE", Locale.getDefault())
        val dayFormatter = SimpleDateFormat("d", Locale.getDefault())
        return (-6..0).map { offset ->
            val key = addDays(endDateKey, offset)
            val date = parseCalendar(key).time
            CalendarDayItem(
                dateKey = key,
                dayOfWeekShort = dowFormatter.format(date).take(3),
                dayOfMonth = dayFormatter.format(date),
                isToday = key == today
            )
        }
    }

    fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun formatDuration(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val mins = safe % 60L
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatTimeDisplay(time24: String): String {
        if (!isValidDueTime(time24)) return time24
        val parts = time24.split(":")
        val hour = parts[0].toIntOrNull() ?: return time24
        val minute = parts[1]
        val amPm = if (hour < 12) "AM" else "PM"
        val hour12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$hour12:$minute $amPm"
    }

    private fun formatIso(date: Date): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(date)
    }

    private fun parseCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (isValidDateKey(dateKey)) {
            val parts = dateKey.split("-")
            val year = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (year != null && month != null && day != null) {
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month - 1)
                cal.set(Calendar.DAY_OF_MONTH, day)
            }
        }
        return cal
    }
}
