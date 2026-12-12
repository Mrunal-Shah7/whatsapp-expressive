package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 015, AC-8: pinned first by pin time, then newest first, ties by id. */
class ChatOrderTest {
    @Test
    fun pinsFirstThenActivityThenId() {
        val chats =
            listOf(
                chat("old", activity = 100),
                chat("pin-early", activity = 900, pinned = 10),
                chat("new", activity = 500),
                chat("pin-late", activity = 1, pinned = 20),
                chat("b-tie", activity = 300),
                chat("a-tie", activity = 300),
                chat("pin-zero-b", activity = 1, pinned = 0),
                chat("pin-zero-a", activity = 1, pinned = 0)
            )
        assertEquals(
            listOf("pin-late", "pin-early", "pin-zero-a", "pin-zero-b", "new", "a-tie", "b-tie", "old"),
            orderChats(chats).map { it.id.value }
        )
    }

    private fun chat(id: String, activity: Long, pinned: Long? = null) = ChatSummary(
        id = ChatId(id),
        name = id,
        kind = ChatKind.Direct,
        lastActivityMs = activity,
        unread = 0,
        markedUnread = false,
        pinnedAtMs = pinned,
        mutedUntilMs = null,
        disappearing = false,
        last = null
    )
}
