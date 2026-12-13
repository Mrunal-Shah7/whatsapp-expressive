package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** Plan 016, "Repository": subscribed first, the archive before the phone, asked only as allowed (AC-13). */
class ConversationRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val chat = ChatId("a")

    private fun TestScope.repository() =
        DefaultConversationRepository(bridge, backgroundScope, StandardTestDispatcher(testScheduler)).also {
            runCurrent()
        }

    private fun message(id: String, time: Long) =
        ChatMessage(id, chat, "s", null, false, time, MessageContent.Text("t"), Receipt.None)

    private fun TestScope.emit(event: ConversationEvent) {
        bridge.conversation.tryEmit(event)
        runCurrent()
    }

    private fun connect(connected: Boolean) {
        bridge.state.value = CoreState.Running(if (connected) LinkStatus.Connected else LinkStatus.Connecting)
    }

    @Test
    fun subscribesBeforeOpen() = runTest {
        connect(true)
        val repository = repository()
        repository.open(chat)
        runCurrent()
        assertEquals(listOf<FfiCommand>(FfiCommand.OpenChat("a")), bridge.sent)
        emit(ConversationEvent.Page(chat, listOf(message("1", 1)), older = false, complete = false))
        assertEquals(1, repository.conversation(chat).value.messages.size)
        assertTrue(repository.conversation(chat).value.loaded)
    }

    @Test
    fun eventsForChatsNotOpenAreDropped() = runTest {
        val repository = repository()
        emit(ConversationEvent.Page(ChatId("b"), listOf(message("1", 1)), older = false, complete = false))
        assertEquals(0, repository.conversation(ChatId("b")).value.messages.size)
    }

    @Test
    fun archiveFirstThenPhone() = runTest {
        connect(true)
        val repository = repository()
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, listOf(message("1", 1_000)), older = false, complete = false))
        repository.askPhone(chat)
        repository.loadOlder(chat)
        runCurrent()
        assertEquals(
            "the archive is paged once, before the phone is asked",
            listOf<FfiCommand>(FfiCommand.OpenChat("a"), FfiCommand.LoadOlder("a", 1_000L, "1")),
            bridge.sent
        )
        emit(ConversationEvent.Page(chat, emptyList(), older = true, complete = true))
        repository.askPhone(chat)
        runCurrent()
        assertEquals(FfiCommand.FetchOlder("a"), bridge.sent.last())
        assertEquals(PhoneHistory.Loading, repository.conversation(chat).value.phone)
    }

    @Test
    fun asksOnlyAsAllowed() = runTest {
        connect(true)
        val repository = repository()
        repository.loadOlder(chat)
        repository.askPhone(chat)
        runCurrent()
        assertEquals("nothing is sent for a chat that is not open", emptyList<FfiCommand>(), bridge.sent)
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, emptyList(), older = false, complete = true))
        repository.loadOlder(chat)
        runCurrent()
        assertEquals("an empty window has nothing to page from", 1, bridge.sent.size)
    }

    @Test
    fun offlineThenReconnect() = runTest {
        connect(false)
        val repository = repository()
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, emptyList(), older = false, complete = true))
        repository.askPhone(chat)
        runCurrent()
        assertEquals(PhoneHistory.Offline, repository.conversation(chat).value.phone)
        assertEquals(listOf<FfiCommand>(FfiCommand.OpenChat("a")), bridge.sent)
        connect(true)
        runCurrent()
        assertEquals(FfiCommand.FetchOlder("a"), bridge.sent.last())
        assertEquals(PhoneHistory.Loading, repository.conversation(chat).value.phone)
    }

    @Test
    fun opensAreCountedAndCloseEmpties() = runTest {
        val repository = repository()
        repository.open(chat)
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, listOf(message("1", 1)), older = false, complete = false))
        repository.close(chat)
        runCurrent()
        assertEquals(1, repository.conversation(chat).value.messages.size)
        repository.close(chat)
        runCurrent()
        assertEquals(0, repository.conversation(chat).value.messages.size)
        assertEquals(1, bridge.sent.count { it is FfiCommand.OpenChat })
    }

    @Test
    fun markReadAndReopen() = runTest {
        val repository = repository()
        repository.open(chat)
        runCurrent()
        repository.markRead(chat)
        repository.reopenNewest(chat)
        runCurrent()
        assertEquals(
            listOf<FfiCommand>(FfiCommand.OpenChat("a"), FfiCommand.MarkRead("a"), FfiCommand.OpenChat("a")),
            bridge.sent
        )
    }
}
