package com.blankscreen.ui

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object TimeFormat {
    fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

    fun clock(now: ZonedDateTime, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return now.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    fun date(now: ZonedDateTime, locale: Locale = Locale.getDefault()): String =
        now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))

    fun minutesLabel(minutes: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val safe = minutes.coerceIn(0, 23 * 60 + 59)
        val hour = safe / 60
        val minute = safe % 60
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return LocalTime.of(hour, minute)
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}
