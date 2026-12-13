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
}
