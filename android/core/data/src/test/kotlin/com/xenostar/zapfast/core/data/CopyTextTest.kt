package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-7 (spec 022): what one message and several put on the clipboard (PRD F-ACT-3). */
class CopyTextTest {
    private val ada = "15550001111@s.whatsapp.net"
    private val nina = "15550002222@s.whatsapp.net"
    private val me = "15550009999@s.whatsapp.net"
    private val names = Names(
        mapOf(ada to Contact(ada, "Ada Lovelace", "Ada", null), nina to Contact(nina, "Nina", "Nina", null)),
        setOf(me),
        you = "Sam",
        unknown = "Unknown"
    ) { "+$it" }
    private val time = Instant.parse("2026-08-18T09:05:30Z").toEpochMilli()

    private fun message(
        content: MessageContent,
        fromMe: Boolean = false,
        marker: String? = null,
        sender: String = if (fromMe) me else ada
    ) = ChatMessage("1", ChatId("a"), sender, null, fromMe, time, content, Receipt.Sent, marker = marker)

    private fun line(message: ChatMessage) = copiedLines(listOf(message), names, "Sam", ZoneOffset.UTC)

    private fun photo(caption: String) =
        message(MessageContent.Labelled(ContentKind.Photo, "Photo", caption, false), marker = "[photo]")

    private val mention = MentionRef("15550002222", nina)

    @Test
    fun oneMessageKeepsItsMarksAndNamesMentions() {
        val text = message(MessageContent.Text("*Hi* @15550002222, see _this_")).copy(mentions = listOf(mention))
        assertEquals("*Hi* @Nina, see _this_", copiedWords(text, names))
    }

    @Test
    fun oneMessageWithACaption() {
        val photo = photo("The *view*")
        assertEquals("The *view*", copiedWords(photo, names))
    }

    @Test
    fun aLineIsStampedWithoutLeadingZeros() {
        assertEquals("[9:05, 8/18/2026] Ada Lovelace: hello", line(message(MessageContent.Text("*hello*"))))
        assertEquals("[9:05, 8/18/2026] Sam: hello", line(message(MessageContent.Text("hello"), fromMe = true)))
    }

    @Test
    fun aLineWithEverything() {
        val photo = photo("for @15550002222")
            .copy(
                mentions = listOf(mention),
                quote = Quote("q", me, null, "@15550002222 are you in?", null, listOf(mention)),
                reactions = listOf(Reaction(ada, false, "❤️"), Reaction(me, true, "👍"))
            )
        assertEquals(
            "[9:05, 8/18/2026] Ada Lovelace: (replying to Sam: \"@Nina are you in?\") [photo] for @Nina " +
                "(❤️ Ada Lovelace, 👍 Sam)",
            line(photo)
        )
    }

    @Test
    fun aLongQuoteIsCutAt48Characters() {
        val long = message(MessageContent.Text("ok")).copy(quote = Quote("q", nina, null, "😀".repeat(49), null))
        assertEquals(
            "[9:05, 8/18/2026] Ada Lovelace: (replying to Nina: \"${"😀".repeat(48)}…\") ok",
            line(long)
        )
        val fits = message(MessageContent.Text("ok")).copy(quote = Quote("q", nina, null, "x".repeat(48), null))
        assertEquals("[9:05, 8/18/2026] Ada Lovelace: (replying to Nina: \"${"x".repeat(48)}\") ok", line(fits))
    }

    @Test
    fun aMarkerAloneAndALabelWithoutMarker() {
        val voice = message(
            MessageContent.Media(
                MediaKind.Voice,
                Attachment("audio/ogg", 1L, null, null, 12, null, null, null, null),
                null
            ),
            marker = "[voice message, 0:12]"
        )
        assertEquals("[9:05, 8/18/2026] Ada Lovelace: [voice message, 0:12]", line(voice))
        val once = message(MessageContent.Labelled(ContentKind.ViewOnce, "View once message", null, true))
        assertEquals("[9:05, 8/18/2026] Ada Lovelace: View once message", line(once))
    }

    @Test
    fun severalKeepTheOrderGiven() {
        val lines = copiedLines(
            listOf(message(MessageContent.Text("one")), message(MessageContent.Text("two"), fromMe = true)),
            names,
            "Sam",
            ZoneOffset.ofHoursMinutes(5, 30)
        )
        assertEquals("[14:35, 8/18/2026] Ada Lovelace: one\n[14:35, 8/18/2026] Sam: two", lines)
    }
}
