package com.xenostar.zapfast.feature.conversation.info

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.ReceiptKind
import com.xenostar.zapfast.core.model.Recipient
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeReceiptsRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-23 (spec 022): what message info shows, and when it closes. */
@RunWith(AndroidJUnit4::class)
class MessageInfoViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val crew = SampleConversations.hikingCrew
    private val maya = SampleConversations.maya
    private val receipts = FakeReceiptsRepository()
    private val conversations = FakeConversationRepository().apply {
        contacts.value = SampleConversations.contacts
        ownIds.value = setOf(SampleConversations.OWN_ID)
    }

    private fun viewModel(chat: ChatSummary, id: String) = MessageInfoViewModel(
        MessageRef(chat.id, id),
        conversations,
        FakeChatRepository().apply { chats.value = listOf(chat) },
        receipts,
        { SampleChats.ZONE },
        ApplicationProvider.getApplicationContext<Context>()
    )

    private fun test(
        chat: ChatSummary,
        id: String,
        window: Conversation,
        block: suspend TestScope.(MessageInfoViewModel) -> Unit
    ) = runTest(main.dispatcher) {
        conversations.window(chat.id).value = window
        val vm = viewModel(chat, id)
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        block(vm)
    }

    private fun person(id: String, read: Long?) = Recipient(id, true, 1L, read, null)

    @Test
    fun aGroupsReceiptsFollowTheCore() = test(crew, "g4", SampleConversations.groupConversation) { vm ->
        assertEquals(InfoReceipts.Group(null), vm.state.value.receipts)
        assertEquals(listOf(MessageRef(crew.id, "g4")), receipts.asked)
        val ref = MessageRef(crew.id, "g4")
        receipts.receipts.value = MessageReceipts(ref, emptyList())
        runCurrent()
        assertEquals(InfoReceipts.Group(emptyList()), vm.state.value.receipts)
        val people = listOf(person(SampleConversations.JONAS, 5L), person(SampleConversations.NINA, null))
        receipts.receipts.value = MessageReceipts(ref, people)
        runCurrent()
        val sections = (vm.state.value.receipts as InfoReceipts.Group).sections!!
        assertEquals(listOf(ReceiptKind.Read, ReceiptKind.Delivered), sections.map { it.kind })
        assertEquals(listOf("Jonas Weber"), sections[0].people.map { it.name })
    }

    @Test
    fun withOnePersonItIsTheMessagesOwnTimes() {
        val window = SampleConversations.mayaConversation
        val timed = window.copy(
            messages = window.messages.map { if (it.id == "m3") it.copy(deliveredMs = 7L) else it }
        )
        test(maya, "m3", timed) { vm ->
            assertEquals(InfoReceipts.Direct(readMs = null, deliveredMs = 7L), vm.state.value.receipts)
            assertTrue("nothing is watched", receipts.asked.isEmpty())
            assertEquals("m3", vm.state.value.bubble!!.message.id)
        }
    }

    @Test
    fun itClosesWithItsMessage() {
        val window = SampleConversations.mayaConversation
        for (gone in listOf(
            window.copy(messages = window.messages.filter { it.id != "m3" }),
            window.copy(
                messages = window.messages.map {
                    if (it.id == "m3") it.copy(content = MessageContent.Deleted) else it
                }
            )
        )) {
            test(maya, "m3", window) { vm ->
                assertFalse(vm.state.value.closed)
                conversations.window(maya.id).value = gone
                runCurrent()
                assertTrue(vm.state.value.closed)
            }
        }
    }

    /** Review of change 022: nothing older is left to tell by, and the window has the chat's beginning. */
    @Test
    fun itClosesWithTheChatsFirstMessage() {
        val window = SampleConversations.mayaConversation.copy(archiveComplete = true)
        test(maya, "m1", window) { vm ->
            conversations.window(maya.id).value = window.copy(messages = window.messages.filter { it.id != "m1" })
            runCurrent()
            assertTrue(vm.state.value.closed)
        }
    }

    /** Review of change 022: after a while in the background it forgot the message, and stayed open on nothing. */
    @Test
    fun itClosesWithAMessageDeletedWhileAway() {
        val window = SampleConversations.mayaConversation
        conversations.window(maya.id).value = window
        runTest(main.dispatcher) {
            val vm = viewModel(maya, "m3")
            val first = launch { vm.state.collect {} }
            runCurrent()
            assertNotNull(vm.state.value.bubble)
            first.cancel()
            advanceTimeBy(6_000L)
            conversations.window(maya.id).value = window.copy(messages = window.messages.filter { it.id != "m3" })
            runCurrent()
            backgroundScope.launch { vm.state.collect {} }
            runCurrent()
            assertTrue(vm.state.value.closed)
        }
    }

    /** The window let the message go to make room: it is still there, so what was seen of it stays. */
    @Test
    fun aWindowThatMovedOnKeepsIt() {
        val window = SampleConversations.mayaConversation
        test(maya, "m1", window) { vm ->
            conversations.window(maya.id).value = window.copy(messages = window.messages.drop(3))
            runCurrent()
            assertFalse(vm.state.value.closed)
            assertNotNull(vm.state.value.bubble)
        }
    }

    @Test
    fun onlyAVoiceOrVideoNoteIsPlayed() {
        val file = Attachment("audio/ogg", 1L, null, null, 42, null, null, null, null)
        val voice = MessageContent.Media(MediaKind.Voice, file, null, VoiceFacts(ByteArray(0), played = true))
        val song = MessageContent.Media(MediaKind.Audio, file, null)
        val round = MessageContent.Labelled(ContentKind.VideoMessage, "Video message", null, phoneOnly = false)
        val played = MessageReceipts(
            MessageRef(crew.id, "g4"),
            listOf(Recipient(SampleConversations.JONAS, true, 1L, 2L, 3L))
        )
        val window = SampleConversations.groupConversation
        val kinds = mutableListOf<ReceiptKind>()
        for (content in listOf(voice, round, song, MessageContent.Text("Hey"))) {
            val shown = window.copy(messages = window.messages.map { it.copy(content = content) })
            receipts.receipts.value = played
            test(crew, "g4", shown) { vm ->
                kinds += (vm.state.value.receipts as InfoReceipts.Group).sections!!.single().kind
            }
        }
        assertEquals(listOf(ReceiptKind.Played, ReceiptKind.Played, ReceiptKind.Read, ReceiptKind.Read), kinds)
    }

    @Test
    fun aMessageNotThereYetShowsNothing() = test(maya, "nope", SampleConversations.mayaConversation) { vm ->
        assertNull(vm.state.value.bubble)
        assertFalse(vm.state.value.closed)
    }
}
