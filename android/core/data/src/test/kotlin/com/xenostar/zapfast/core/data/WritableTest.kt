package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Writable
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-14: who can write, in the plan's order. */
class WritableTest {
    private fun chat(kind: ChatKind = ChatKind.Group, readOnly: Boolean = false, left: Boolean = false) =
        ChatSummary(ChatId("g"), "Hiking Crew", kind, 0L, 0, false, null, null, false, null).copy(
            readOnly = readOnly,
            left = left
        )

    @Test
    fun eachKind() {
        assertEquals(Writable.Yes, writable(chat(), emptySet()))
        assertEquals(Writable.Yes, writable(null, setOf("g")))
        assertEquals(Writable.Blocked, writable(chat(left = true), setOf("g")))
        assertEquals(Writable.Left, writable(chat(readOnly = true, left = true), emptySet()))
        assertEquals(Writable.AdminsOnly, writable(chat(readOnly = true), emptySet()))
        assertEquals(Writable.Broadcast, writable(chat(ChatKind.Broadcast), emptySet()))
    }

    @Test
    fun anotherIdFormIsNotBlocked() {
        assertEquals(Writable.Yes, writable(chat(ChatKind.Direct), setOf("123@lid")))
    }
}
