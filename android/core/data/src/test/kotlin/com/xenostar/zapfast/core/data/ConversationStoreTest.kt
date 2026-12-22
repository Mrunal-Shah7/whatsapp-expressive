package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 016, "Store rules": pages, live messages, history outcomes and the window's cap (AC-8, AC-10, AC-13, AC-19). */
class ConversationStoreTest {
    private val chat = ChatId("a")

    private fun message(id: String, time: Long, fromMe: Boolean = false) =
        ChatMessage(id, chat, "s", null, fromMe, time, MessageContent.Text("t$id"), Receipt.None)

    private fun page(vararg messages: ChatMessage, older: Boolean = false, complete: Boolean = false) =
        ConversationEvent.Page(chat, messages.toList(), older, complete)

    private fun ConversationStore.ids() = snapshot().messages.map { it.id }

    @Test
    fun newestPageOfAnySize() {
        val empty = ConversationStore()
        empty.apply(page(complete = true))
        assertTrue(empty.snapshot().loaded)
        assertTrue(empty.snapshot().archiveComplete)

        val one = ConversationStore()
        one.apply(page(message("1", 1), complete = true))
        assertEquals(listOf("1"), one.ids())
        one.apply(page(message("2", 2)))
        assertEquals("a single live message after the newest page is appended", listOf("1", "2"), one.ids())
        assertEquals("2", one.snapshot().latestIncomingId)
    }

    /** AC-12: a saved file reaches its message, and only a media message. */
    @Test
    fun fileSaved() {
        val store = ConversationStore()
        val photo = MessageContent.Media(
            MediaKind.Photo,
            Attachment("image/jpeg", 1L, null, null, null, null, null, null, null),
            null
        )
        store.apply(page(message("1", 1).copy(content = photo), message("2", 2)))
        store.apply(ConversationEvent.FileSaved(chat, "1", "/m/1.jpg"))
        store.apply(ConversationEvent.FileSaved(chat, "2", "/m/2.jpg"))
        val (first, second) = store.snapshot().messages
        assertEquals("/m/1.jpg", (first.content as MessageContent.Media).attachment.path)
        assertEquals(message("2", 2), second)
    }

    @Test
    fun order() {
        val store = ConversationStore()
        store.apply(page(message("b", 5), message("a", 5), message("c", 1)))
        assertEquals("by time, the core's order kept for equal times", listOf("c", "b", "a"), store.ids())
    }

    @Test
    fun duplicates() {
        val store = ConversationStore()
        store.apply(page(message("2", 2), message("3", 3)))
        store.apply(page(message("1", 1), message("2", 2), older = true))
        assertEquals(listOf("1", "2", "3"), store.ids())
        store.apply(page(message("3", 3).copy(edited = true)))
        assertEquals(listOf("1", "2", "3"), store.ids())
        assertTrue(store.snapshot().messages.last().edited)
    }

    @Test
    fun updateRemoveClear() {
        val store = ConversationStore()
        store.apply(page(message("1", 1), message("2", 2), message("3", 3, fromMe = true)))
        store.apply(ConversationEvent.Updated(chat, message("2", 2).copy(content = MessageContent.Deleted)))
        assertEquals(MessageContent.Deleted, store.snapshot().messages[1].content)
        store.apply(ConversationEvent.Removed(chat, "2"))
        assertEquals(listOf("1", "3"), store.ids())
        assertEquals("1", store.snapshot().latestIncomingId)
        store.apply(ConversationEvent.Cleared(chat, throughMs = 1))
        assertEquals(listOf("3"), store.ids())
    }

    @Test
    fun outsideWindow() {
        val store = ConversationStore()
        store.apply(page(message("2", 2)))
        store.apply(ConversationEvent.Updated(chat, message("9", 9)))
        store.apply(ConversationEvent.Removed(chat, "8"))
        assertEquals(listOf("2"), store.ids())
    }

    @Test
    fun historyOutcomes() {
        val store = ConversationStore()
        store.apply(page(message("1", 1), complete = true))

        // An answer: its page, then "more".
        store.asked(connected = true)
        assertEquals(PhoneHistory.Loading, store.phoneState)
        store.apply(page(message("0", 0), older = true))
        store.apply(ConversationEvent.Older(chat, more = true, silent = false))
        assertEquals(PhoneHistory.Idle, store.phoneState)
        assertFalse(store.isArchiveComplete)

        // No more on the phone.
        store.apply(page(older = true, complete = true))
        store.asked(connected = true)
        store.apply(ConversationEvent.Older(chat, more = false, silent = false))
        assertEquals(PhoneHistory.NoMore, store.phoneState)

        // No answer in time, then a late one: the archive opens again, and its page clears the row.
        store.asked(connected = true)
        store.apply(ConversationEvent.Older(chat, more = true, silent = false))
        assertEquals(PhoneHistory.NoAnswer, store.phoneState)
        store.apply(ConversationEvent.Older(chat, more = true, silent = false))
        assertEquals(PhoneHistory.NoAnswer, store.phoneState)
        assertFalse(store.isArchiveComplete)
        store.apply(page(message("-1", -1), older = true))
        assertEquals(PhoneHistory.Idle, store.phoneState)

        // A silent outcome changes nothing on screen but the archive's end.
        store.apply(page(older = true, complete = true))
        store.apply(ConversationEvent.Older(chat, more = false, silent = true))
        assertEquals(PhoneHistory.Idle, store.phoneState)
        store.apply(ConversationEvent.Older(chat, more = true, silent = true))
        assertFalse(store.isArchiveComplete)
    }

    @Test
    fun offlineIsNotOverwritten() {
        val store = ConversationStore()
        store.apply(page(complete = true))
        store.asked(connected = false)
        store.apply(ConversationEvent.Older(chat, more = true, silent = false))
        assertEquals(PhoneHistory.Offline, store.phoneState)
    }

    @Test
    fun capTrimsAndReopens() {
        val store = ConversationStore(cap = 3)
        store.apply(page(message("3", 3), message("4", 4)))
        store.apply(page(message("1", 1), message("2", 2), older = true))
        assertEquals(listOf("1", "2", "3"), store.ids())
        assertTrue(store.snapshot().newestTrimmed)
        store.awaitNewest()
        store.apply(page(message("3", 3), message("4", 4)))
        assertEquals(listOf("3", "4"), store.ids())
        assertFalse(store.snapshot().newestTrimmed)
    }

    @Test
    fun liveWhileTrimmedIsCounted() {
        val store = ConversationStore(cap = 2)
        store.apply(page(message("3", 3)))
        store.apply(page(message("1", 1), message("2", 2), older = true))
        store.apply(page(message("5", 5)))
        assertEquals(listOf("1", "2"), store.ids())
        assertEquals(1, store.snapshot().arrivedWhileTrimmed)
        assertEquals("5", store.snapshot().latestIncomingId)
    }

    @Test
    fun appendPastTheCapDropsTheOldest() {
        val store = ConversationStore(cap = 2)
        store.apply(page(message("1", 1), message("2", 2), complete = true))
        store.apply(page(message("3", 3)))
        assertEquals(listOf("2", "3"), store.ids())
        assertFalse(store.isArchiveComplete)
    }

    @Test
    fun unreadStart() {
        val list = listOf(message("1", 1), message("2", 2, fromMe = true), message("3", 3), message("4", 4))
        assertEquals("4", ConversationStore.unreadStart(list, 1))
        assertEquals("1", ConversationStore.unreadStart(list, 3))
        assertNull(ConversationStore.unreadStart(list, 4))
        assertNull(ConversationStore.unreadStart(list, 0))
    }
}
