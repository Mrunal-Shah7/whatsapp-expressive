package com.xenostar.zapfast.feature.conversation

import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The conversation's words for times and days (spec 016, "Date pills", "Top bar"), in the phone's language and
 * 12/24-hour setting. Built once per setting: building formatters looks up locale patterns.
 */
class ConvFormats(val locale: Locale, is24Hour: Boolean, private val today: String, private val yesterday: String) {
    private val timeOfDay =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)
    private val dayMonth = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale)
    private val dayMonthYear =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMMyyyy"), locale)
    private val shortDay = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)

    fun time(ms: Long, zone: ZoneId): String = timeOfDay.format(Instant.ofEpochMilli(ms).atZone(zone))

    /** A date pill: "Today", "Yesterday", the weekday for 2 to 6 days ago, then the date, with its year before this. */
    fun day(day: LocalDate, now: LocalDate): String = when {
        day == now -> today

        day == now.minusDays(1) -> yesterday

        day.isBefore(now) && !day.isBefore(now.minusDays(WEEK_DAYS)) ->
            day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)

        day.year == now.year -> dayMonth.format(day)

        else -> dayMonthYear.format(day)
    }

    /** When something happened (change 022): "9:41 PM" today, else the date pill's day and the time. */
    fun moment(ms: Long, nowMs: Long, zone: ZoneId): String {
        val day = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val now = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return if (day == now) time(ms, zone) else "${day(day, now)}, ${time(ms, zone)}"
    }

    /** "3 Dec": the day of a last-seen time before yesterday. */
    fun shortDay(day: LocalDate): String = shortDay.format(day)

    private companion object {
        const val WEEK_DAYS = 6L
    }
}

/** When someone was last seen, relative to [now]. */
sealed interface LastSeen {
    val time: String

    data class Today(override val time: String) : LastSeen

    data class Yesterday(override val time: String) : LastSeen

    data class On(val day: String, override val time: String) : LastSeen
}

fun lastSeen(ms: Long, nowMs: Long, zone: ZoneId, formats: ConvFormats): LastSeen {
    val day = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val time = formats.time(ms, zone)
    return when (day) {
        today -> LastSeen.Today(time)
        today.minusDays(1) -> LastSeen.Yesterday(time)
        else -> LastSeen.On(formats.shortDay(day), time)
    }
}

/** A timer change in the core's English (`util::disappearing_change`): [name] is "You" for the owner. */
fun timerWords(name: String, seconds: Int, duration: String): String = if (seconds == 0) {
    "$name turned off disappearing messages"
} else {
    "$name changed the disappearing messages setting to $duration"
}

/** A call row: "Missed voice call · 12:40", "Video call · 1 min · 12:40" (the core's English labels). */
fun callWords(video: Boolean, missed: Boolean, length: String?, time: String): String {
    val label = when {
        missed && video -> "Missed video call"
        missed -> "Missed voice call"
        video -> "Video call"
        else -> "Voice call"
    }
    return listOfNotNull(label, length, time).joinToString(" · ")
}
