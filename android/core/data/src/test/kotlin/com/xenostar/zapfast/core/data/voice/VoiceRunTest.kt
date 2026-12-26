package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AC-5 (spec 029): which voice note follows, and how the chat is held meanwhile. */
class VoiceRunTest {
    private val chat = ChatId("chat")

    private fun message(id: String, content: MessageContent, fromMe: Boolean = false, sender: String = "ann") =
        ChatMessage(id, chat, sender, null, fromMe, 1L, content, Receipt.None)

    private fun sound(id: String, played: Boolean = false, fromMe: Boolean = false, kind: MediaKind = MediaKind.Voice) =
        message(
            id,
            MessageContent.Media(
                kind,
                Attachment("audio/ogg", 1L, null, null, 5, null, null, null, null),
                null,
                VoiceFacts(ByteArray(0), played)
            ),
            fromMe
        )

    private fun after(id: String, vararg messages: ChatMessage): String? =
        VoiceRun.next(messages.toList(), id)!!.message?.id

    @Test
    fun ownAndPlayedOnesArePassedOver() = assertEquals(
        "d",
        after("a", sound("a"), sound("b", played = true), sound("c", fromMe = true), sound("d"), sound("e"))
    )

    @Test
    fun anythingElseEndsIt() {
        assertNull(after("a", sound("a"), message("t", MessageContent.Text("hi")), sound("b")))
        assertNull(after("a", sound("a"), sound("song", kind = MediaKind.Audio), sound("b")))
        assertNull(after("a", sound("a"), message("gone", MessageContent.Deleted), sound("b")))
        assertNull(after("a", sound("a")))
    }

    @Test
    fun whatIsNotInTheWindowIsNotKnown() = assertNull(VoiceRun.next(listOf(sound("b")), "a"))

    @Test
    fun theChatIsHeldOnceAndNeverRead() {
        val conversations = FakeConversationRepository()
        val run = VoiceRun(conversations)
        run.hold(chat)
        run.hold(chat)
        run.hold(ChatId("other"))
        run.letGo()
        run.letGo()
        assertEquals(listOf("open", "close", "open", "close"), conversations.calls)
    }
}
