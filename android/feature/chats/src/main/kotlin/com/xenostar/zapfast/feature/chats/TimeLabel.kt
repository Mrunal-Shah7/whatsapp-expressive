package com.xenostar.zapfast.feature.chats

import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** A row's time (spec 015, "Time"): formatted in the row, in the phone's language and 12/24-hour setting. */
sealed interface TimeLabel {
    data class TimeOfDay(val time: LocalTime) : TimeLabel

    data object Yesterday : TimeLabel

    data class Weekday(val day: DayOfWeek) : TimeLabel

    data class Date(val date: LocalDate) : TimeLabel
}

private const val WEEK_DAYS = 6L

/** The label for [ms] seen at [nowMs] in [zone]; null when there is no time. */
fun timeLabel(ms: Long, nowMs: Long, zone: ZoneId): TimeLabel? {
    if (ms <= 0) return null
    val at = Instant.ofEpochMilli(ms).atZone(zone)
    val day = at.toLocalDate()
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return when {
        day == today -> TimeLabel.TimeOfDay(at.toLocalTime())
        day == today.minusDays(1) -> TimeLabel.Yesterday
        !day.isBefore(today.minusDays(WEEK_DAYS)) && day.isBefore(today) -> TimeLabel.Weekday(day.dayOfWeek)
        else -> TimeLabel.Date(day)
    }
}

/**
 * The formatters for a row's time in the phone's language and 12/24-hour setting (spec 015, "Time"), built once per
 * setting and shared by every row: building them looks up locale patterns, too slow to do for each row as it scrolls.
 */
class TimeFormats(val locale: Locale, is24Hour: Boolean, val yesterday: String) {
    private val timeOfDay =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
    private val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)

    fun format(label: TimeLabel): String = when (label) {
        is TimeLabel.TimeOfDay -> timeOfDay.format(label.time)
        TimeLabel.Yesterday -> yesterday
        is TimeLabel.Weekday -> label.day.getDisplayName(TextStyle.SHORT, locale)
        is TimeLabel.Date -> date.format(label.date)
    }
}
