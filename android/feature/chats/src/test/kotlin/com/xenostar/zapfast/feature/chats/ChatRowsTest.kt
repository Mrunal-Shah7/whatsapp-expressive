package com.xenostar.zapfast.feature.chats

import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.Receipt
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-9 to AC-11 (spec 015): previews, badges, mute, timer and pin. */
class ChatRowsTest {
    private val zone = ZoneId.of("UTC")
    private val now = 1_000_000_000L

    private fun chat(kind: ChatKind = ChatKind.Direct, last: LastMessage? = null) = ChatSummary(
        id = ChatId("c"),
        name = "Maya Rodriguez",
        kind = kind,
        lastActivityMs = now,
        unread = 0,
        markedUnread = false,
        pinnedAtMs = null,
        mutedUntilMs = null,
        disappearing = false,
        last = last
    )

    private fun message(
        fromMe: Boolean,
        sender: String? = null,
        receipt: Receipt = Receipt.None,
        content: ContentKind? = null
    ) = LastMessage(fromMe, sender, "Photo", content, receipt)

    private fun preview(summary: ChatSummary, activity: ChatActivity? = null) =
        toRow(summary, activity, now, zone).preview

    /** AC-10 (change 018): a stored draft shows in place of the last message, its first line, trimmed. */
    @Test
    fun draftRow() {
        val row =
            toRow(chat(last = message(true, receipt = Receipt.Read)), null, now, zone, "  See you at 7\nsecond line")
        assertEquals(Preview.Draft("See you at 7"), row.preview)
        assertEquals(Preview.Typing, toRow(chat(), ChatActivity.Typing, now, zone, "Draft").preview)
        assertEquals(Preview.Empty, toRow(chat(), null, now, zone, "   ").preview)
    }

    @Test
    fun noDraftWhenNotWritable() {
        val left = chat(ChatKind.Group).copy(readOnly = true, left = true)
        assertEquals(Preview.Empty, toRow(left, null, now, zone, "Draft").preview)
        assertEquals(Preview.Empty, toRow(chat(), null, now, zone, "Draft", blocked = setOf("c")).preview)
    }

    @Test
    fun groupFromSomeoneHasTheSender() = assertEquals(
        Preview.Text(null, ContentKind.Photo, Prefix.Sender("Jonas"), "Photo"),
        preview(chat(ChatKind.Group, message(false, "Jonas", content = ContentKind.Photo)))
    )

    @Test
    fun groupFromTheOwnerHasYouAndTheReceipt() = assertEquals(
        Preview.Text(Receipt.Delivered, null, Prefix.You, "Photo"),
        preview(chat(ChatKind.Group, message(true, receipt = Receipt.Delivered)))
    )

    @Test
    fun groupWithoutAKnownSenderHasNoPrefix() =
        assertEquals(Preview.Text(null, null, null, "Photo"), preview(chat(ChatKind.Group, message(false))))

    @Test
    fun oneToOneHasNoPrefix() {
        for (receipt in Receipt.entries.filter { it != Receipt.None }) {
            assertEquals(
                Preview.Text(receipt, null, null, "Photo"),
                preview(chat(last = message(true, receipt = receipt)))
            )
        }
        assertEquals(Preview.Text(null, null, null, "Photo"), preview(chat(last = message(false, "Maya"))))
    }

    @Test
    fun receivedMessagesShowNoReceipt() = assertEquals(
        Preview.Text(null, null, null, "Photo"),
        preview(chat(last = message(false, receipt = Receipt.Read)))
    )

    @Test
    fun noLastMessageIsEmpty() = assertEquals(Preview.Empty, preview(chat()))

    @Test
    fun typingAndRecordingReplaceThePreview() {
        assertEquals(Preview.Typing, preview(chat(last = message(false)), ChatActivity.Typing))
        assertEquals(Preview.Recording, preview(chat(), ChatActivity.Recording))
    }

    @Test
    fun badges() {
        assertEquals(Badge.Count(3), toRow(chat().copy(unread = 3), null, now, zone).unread)
        assertEquals(Badge.Count(120), toRow(chat().copy(unread = 120), null, now, zone).unread)
        assertEquals(Badge.Dot, toRow(chat().copy(markedUnread = true), null, now, zone).unread)
        assertEquals(Badge.Count(2), toRow(chat().copy(unread = 2, markedUnread = true), null, now, zone).unread)
        assertNull(toRow(chat(), null, now, zone).unread)
    }

    @Test
    fun mutedNoEndLaterAndExpired() {
        assertTrue(toRow(chat().copy(mutedUntilMs = 0), null, now, zone).muted)
        assertTrue(toRow(chat().copy(mutedUntilMs = now + 1), null, now, zone).muted)
        assertFalse(toRow(chat().copy(mutedUntilMs = now), null, now, zone).muted)
        assertFalse(toRow(chat(), null, now, zone).muted)
    }

    @Test
    fun timerAndPin() {
        val row = toRow(chat().copy(disappearing = true, pinnedAtMs = 0), null, now, zone)
        assertTrue(row.disappearing)
        assertTrue(row.pinned)
        assertFalse(toRow(chat(), null, now, zone).pinned)
    }
}
