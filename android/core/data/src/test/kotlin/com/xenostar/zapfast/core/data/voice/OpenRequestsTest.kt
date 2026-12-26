package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-8 and AC-9 (spec 029). */
class OpenRequestsTest {
    private val requests = OpenRequests()
    private val ref = MessageRef(ChatId("a"), "m")

    @Test
    fun anotherChatsRequestStays() {
        requests.ask(ref)
        assertNull(requests.take(ChatId("b")))
        assertEquals(ref, requests.take(ChatId("a")))
        assertNull("once", requests.take(ChatId("a")))
    }

    @Test
    fun aDroppedOneIsGone() {
        requests.ask(ref)
        requests.drop()
        assertNull(requests.take(ChatId("a")))
    }
}
