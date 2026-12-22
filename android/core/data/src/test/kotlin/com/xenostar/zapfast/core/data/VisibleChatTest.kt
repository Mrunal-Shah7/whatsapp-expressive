package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VisibleChatTest {
    @Test
    fun aLeavingChatNeverHidesItsReplacement() {
        val visible = VisibleChat()
        visible.show(ChatId("a"))
        visible.show(ChatId("b"))
        visible.hide(ChatId("a"))
        assertEquals(ChatId("b"), visible.chat.value)
        visible.hide(ChatId("b"))
        assertNull(visible.chat.value)
    }

    /** AC-14: the viewer keeps its chat visible while the conversation under it is disposed. */
    @Test
    fun ownersOverlap() {
        val visible = VisibleChat()
        visible.show(ChatId("a"))
        visible.show(ChatId("a"), VisibleChat.VIEWER)
        visible.hide(ChatId("a"))
        assertEquals(ChatId("a"), visible.chat.value)
        visible.show(ChatId("a"))
        visible.hide(ChatId("a"), VisibleChat.VIEWER)
        assertEquals(ChatId("a"), visible.chat.value)
        visible.hide(ChatId("a"))
        assertNull(visible.chat.value)
    }
}
