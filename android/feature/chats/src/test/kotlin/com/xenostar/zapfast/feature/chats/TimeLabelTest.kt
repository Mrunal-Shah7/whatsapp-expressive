package com.xenostar.zapfast.feature.chats

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-12 (spec 015): today, yesterday, the last week, older and future dates, no time, and zones. */
class TimeLabelTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val now = ms(2026, 12, 10, 13, 0)

    /** Epoch ms of a time in Berlin. */
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(berlin).toInstant().toEpochMilli()

    @Test
    fun todayIsTheTimeOfDay() =
        assertEquals(TimeLabel.TimeOfDay(LocalTime.of(0, 1)), timeLabel(ms(2026, 12, 10, 0, 1), now, berlin))

    @Test
    fun laterTodayIsStillTheTimeOfDay() =
        assertEquals(TimeLabel.TimeOfDay(LocalTime.of(23, 59)), timeLabel(ms(2026, 12, 10, 23, 59), now, berlin))

    @Test
    fun yesterday() {
        assertEquals(TimeLabel.Yesterday, timeLabel(ms(2026, 12, 9, 23, 59), now, berlin))
        assertEquals(TimeLabel.Yesterday, timeLabel(ms(2026, 12, 9, 0, 0), now, berlin))
    }

    @Test
    fun theLastWeekIsTheWeekday() {
        assertEquals(TimeLabel.Weekday(DayOfWeek.TUESDAY), timeLabel(ms(2026, 12, 8, 10, 0), now, berlin))
        assertEquals(TimeLabel.Weekday(DayOfWeek.FRIDAY), timeLabel(ms(2026, 12, 4, 0, 0), now, berlin))
    }

    @Test
    fun olderIsTheDate() =
        assertEquals(TimeLabel.Date(LocalDate.of(2026, 12, 3)), timeLabel(ms(2026, 12, 3, 23, 59), now, berlin))

    @Test
    fun tomorrowIsTheDate() =
        assertEquals(TimeLabel.Date(LocalDate.of(2026, 12, 11)), timeLabel(ms(2026, 12, 11, 9, 0), now, berlin))

    @Test
    fun noTimeIsNoLabel() {
        assertNull(timeLabel(0, now, berlin))
        assertNull(timeLabel(-5, now, berlin))
    }

    @Test
    fun theZoneDecidesTheDay() {
        // 00:30 in Berlin on the 10th is still the 9th in New York.
        val at = ms(2026, 12, 10, 0, 30)
        val newYork = ZoneId.of("America/New_York")
        assertEquals(TimeLabel.TimeOfDay(LocalTime.of(0, 30)), timeLabel(at, now, berlin))
        assertEquals(TimeLabel.Yesterday, timeLabel(at, now, newYork))
    }
}
