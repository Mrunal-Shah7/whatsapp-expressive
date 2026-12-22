package com.xenostar.zapfast.feature.mediaviewer

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 019, "Viewer": the date line under the sender. */
class DateWordsTest {
    private val zone = ZoneId.of("Europe/Lisbon")
    private val words = DateWords("Today, %s", "Yesterday, %s", Locale.UK, DateTimeFormatter.ofPattern("HH:mm"))
    private val now = LocalDate.of(2026, 12, 14)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun todayYesterdayThisYearAndEarlier() {
        assertEquals("Today, 12:41", viewerDate(at(2026, 12, 14, 12, 41), now, zone, words))
        assertEquals("Yesterday, 18:12", viewerDate(at(2026, 12, 13, 18, 12), now, zone, words))
        assertEquals("3 December, 09:15", viewerDate(at(2026, 12, 3, 9, 15), now, zone, words))
        assertEquals("3 December 2025, 09:15", viewerDate(at(2025, 12, 3, 9, 15), now, zone, words))
    }

    @Test
    fun playerTimes() {
        assertEquals("0:42", playerTime(42_000))
        assertEquals("2:15", playerTime(135_400))
    }
}
