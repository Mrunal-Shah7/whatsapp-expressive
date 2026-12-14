package com.xenostar.zapfast.feature.chats

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.Receipt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** AC-25 (spec 015): a row read as one item, and the times in 12 and 24 hours (AC-12). */
@RunWith(AndroidJUnit4::class)
class RowDescriptionTest {
    private val res = ApplicationProvider.getApplicationContext<Context>().resources

    private val maya =
        ChatRowUi(
            id = ChatId("maya"),
            name = "Maya Rodriguez",
            time = TimeLabel.TimeOfDay(LocalTime.of(12, 48)),
            unread = Badge.Count(2),
            muted = false,
            pinned = true,
            disappearing = false,
            preview = Preview.Text(null, null, null, "Sounds great, see you at 7 at the trailhead")
        )

    @Test
    fun theMocksExample() = assertEquals(
        "Maya Rodriguez, 2 unread messages, pinned, Sounds great, see you at 7 at the trailhead, 12:48",
        rowDescription(maya, "12:48", res)
    )

    /** Change 018: a draft is read as a draft. */
    @Test
    fun draftIsRead() = assertEquals(
        "Maya Rodriguez, 2 unread messages, pinned, Draft: See you at 7, 12:48",
        rowDescription(maya.copy(preview = Preview.Draft("See you at 7")), "12:48", res)
    )

    @Test
    fun everyPart() {
        val row =
            maya.copy(
                name = "Weekend hiking crew",
                unread = Badge.Count(1),
                muted = true,
                disappearing = true,
                pinned = false,
                preview = Preview.Text(Receipt.Read, null, Prefix.Sender("Jonas"), "Photo")
            )
        assertEquals(
            "Weekend hiking crew, 1 unread message, muted, disappearing messages, Jonas: Photo, Yesterday",
            rowDescription(row, "Yesterday", res)
        )
    }

    @Test
    fun dotTypingRecordingAndEmpty() {
        assertEquals(
            "Dad, unread, typing",
            rowDescription(
                maya.copy(name = "Dad", unread = Badge.Dot, pinned = false, preview = Preview.Typing),
                null,
                res
            )
        )
        assertEquals(
            "Dad, recording audio",
            rowDescription(
                maya.copy(name = "Dad", unread = null, pinned = false, preview = Preview.Recording),
                null,
                res
            )
        )
        assertEquals(
            "Dad",
            rowDescription(maya.copy(name = "Dad", unread = null, pinned = false, preview = Preview.Empty), null, res)
        )
        assertEquals(
            "Design Club, You: Poll",
            rowDescription(
                maya.copy(
                    name = "Design Club",
                    unread = null,
                    pinned = false,
                    preview = Preview.Text(Receipt.Read, null, Prefix.You, "Poll")
                ),
                null,
                res
            )
        )
    }

    @Test
    fun timesFollowTheSetting() {
        val yesterday = res.getString(R.string.chats_yesterday)
        val h12 = TimeFormats(Locale.US, false, yesterday)
        val h24 = TimeFormats(Locale.US, true, yesterday)
        assertEquals("12:48 PM", h12.format(TimeLabel.TimeOfDay(LocalTime.of(12, 48))).replace('\u202f', ' '))
        assertEquals("12:48", h24.format(TimeLabel.TimeOfDay(LocalTime.of(12, 48))))
        assertEquals("Yesterday", h24.format(TimeLabel.Yesterday))
        assertEquals("Mon", h24.format(TimeLabel.Weekday(DayOfWeek.MONDAY)))
        assertEquals("12/3/26", h24.format(TimeLabel.Date(LocalDate.of(2026, 12, 3))))
    }
}
