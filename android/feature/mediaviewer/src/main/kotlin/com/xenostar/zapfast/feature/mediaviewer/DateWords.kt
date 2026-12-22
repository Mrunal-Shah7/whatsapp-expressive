package com.xenostar.zapfast.feature.mediaviewer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The words of the viewer's date line: "Today, %s" and "Yesterday, %s" from its strings, the [locale] and the system
 * clock's [time] format.
 */
data class DateWords(val today: String, val yesterday: String, val locale: Locale, val time: DateTimeFormatter)

/**
 * The viewer's date line (spec 019, "Viewer"): "Today, 12:41", "Yesterday, 18:12", "3 December, 09:15", or with the
 * year when it is not this year.
 */
fun viewerDate(timeMs: Long, now: LocalDate, zone: ZoneId, words: DateWords): String {
    val at = Instant.ofEpochMilli(timeMs).atZone(zone)
    val clock = words.time.format(at)
    val day = at.toLocalDate()
    return when {
        day == now -> words.today.format(clock)
        day == now.minusDays(1) -> words.yesterday.format(clock)
        day.year == now.year -> DateTimeFormatter.ofPattern("d MMMM", words.locale).format(day) + ", " + clock
        else -> DateTimeFormatter.ofPattern("d MMMM yyyy", words.locale).format(day) + ", " + clock
    }
}
