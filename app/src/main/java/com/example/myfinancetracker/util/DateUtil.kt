package com.example.myfinancetracker.util

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtil {
    private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault())

    fun formatDate(millis: Long): String = fmt("d MMM yyyy").format(Date(millis))
    fun formatDateTime(millis: Long): String = fmt("d MMM yyyy, h:mm a").format(Date(millis))

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun startOfMonth(reference: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = reference
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return startOfDay(cal.timeInMillis)
    }

    fun now(): Long = System.currentTimeMillis()

    fun daysAgo(days: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return startOfDay(cal.timeInMillis)
    }

    /** Start of the month [monthsBack] months before the current one (0 = this month). */
    fun startOfMonthsAgo(monthsBack: Int, reference: Long = now()): Long =
        localDate(reference).withDayOfMonth(1).minusMonths(monthsBack.toLong()).toLocalMillis()

    /** Calendar day number in the phone's time zone; subtract two of these to get days between. */
    fun epochDay(millis: Long): Long = localDate(millis).toEpochDay()

    /**
     * Material's date picker works in UTC midnights. Handing it a local timestamp directly shows
     * the previous day anywhere east of Greenwich (Nepal is UTC+5:45), so convert both ways.
     */
    fun toPickerMillis(localMillis: Long): Long =
        localDate(localMillis).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun fromPickerMillis(pickerMillis: Long): Long =
        Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate().toLocalMillis()

    private fun localDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun LocalDate.toLocalMillis(): Long =
        atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
