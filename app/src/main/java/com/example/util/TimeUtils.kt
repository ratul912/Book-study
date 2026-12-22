package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeUtils {
    private val bengaliMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )

    /** Formats milliseconds as HH:MM:SS or MM:SS using Western digits (0-9). */
    fun formatClock(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) + 999L) / 1000L
        return formatSeconds(totalSeconds)
    }

    /** Formats exact elapsed milliseconds without ceiling rounding (used for stopwatch). */
    fun formatStopwatch(ms: Long): String {
        val totalSeconds = ms.coerceAtLeast(0L) / 1000L
        return formatSeconds(totalSeconds)
    }

    private fun formatSeconds(totalSeconds: Long): String {
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /** Formats duration in natural Bengali wording with English digits, e.g. "1 ঘণ্টা 15 মিনিট". */
    fun formatDurationBengali(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L && minutes > 0L -> "$hours ঘণ্টা $minutes মিনিট"
            hours > 0L -> "$hours ঘণ্টা"
            minutes > 0L && seconds > 0L -> "$minutes মিনিট $seconds সেকেন্ড"
            minutes > 0L -> "$minutes মিনিট"
            else -> "$seconds সেকেন্ড"
        }
    }

    /** Formats duration cleanly in hours and minutes, e.g. "3 ঘণ্টা 12 মিনিট", "1 ঘণ্টা 2 মিনিট", "15 মিনিট", "0 মিনিট". */
    fun formatHoursMinutesBengali(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "$hours ঘণ্টা $minutes মিনিট"
            hours > 0L -> "$hours ঘণ্টা"
            else -> "$minutes মিনিট"
        }
    }

    fun formatMinutesBengali(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "$h ঘণ্টা $m মিনিট"
            h > 0 -> "$h ঘণ্টা"
            else -> "$m মিনিট"
        }
    }

    /** Returns local calendar date key in YYYY-MM-DD format. */
    fun localDateKey(epochMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    /** Formats a YYYY-MM-DD local date key into a friendly Bengali label with English digits. */
    fun formatDateLabel(dateKey: String): String {
        val todayKey = localDateKey()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = localDateKey(cal.timeInMillis)

        if (dateKey == todayKey) return "আজ"
        if (dateKey == yesterdayKey) return "গতকাল"

        val parts = dateKey.split("-")
        if (parts.size == 3) {
            val year = parts[0]
            val monthIndex = parts[1].toIntOrNull()?.minus(1) ?: return dateKey
            val day = parts[2].toIntOrNull() ?: return dateKey
            if (monthIndex in bengaliMonths.indices) {
                return "$day ${bengaliMonths[monthIndex]} $year"
            }
        }
        return dateKey
    }

    /** Formats local wall-clock time as e.g. "07:15 AM". */
    fun formatLocalTime(epochMillis: Long): String {
        val fmt = SimpleDateFormat("hh:mm a", Locale.US)
        return fmt.format(Date(epochMillis))
    }
}
