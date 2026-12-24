package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardCopy
import com.xenostar.zapfast.core.model.ForwardLimit
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** AC-18 (spec 022): a forward is told once it is over, with what failed counted by message. */
class ForwardRepositoryTest {
    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val from = ChatId("from")
    private val ann = ChatId("ann")
    private val bob = ChatId("bob")

    private fun TestScope.repository() =
        DefaultForwardRepository(bridge, backgroundScope, StandardTestDispatcher(testScheduler)).also { runCurrent() }

    private fun TestScope.forward(repository: ForwardRepository, vararg ids: String, to: List<ChatId> = listOf(ann)) {
        repository.forward(from, ids.toList(), to)
        runCurrent()
    }

    private fun TestScope.emit(event: ConversationEvent) {
        bridge.conversation.tryEmit(event)
        runCurrent()
    }

    /** The core's answer for [to]; a null copy could not be made. */
    private fun TestScope.made(to: ChatId, vararg copies: Pair<String, String?>) =
        emit(ConversationEvent.Forwarded(from, to, copies.map { ForwardCopy(it.first, it.second) }))

    private fun copy(chat: ChatId, id: String, receipt: Receipt, timeMs: Long) =
        ChatMessage(id, chat, "me", null, true, timeMs, MessageContent.Text("Hey"), receipt)

    private fun TestScope.settle(chat: ChatId, id: String, receipt: Receipt, timeMs: Long = 1_000L) =
        emit(ConversationEvent.Updated(chat, copy(chat, id, receipt, timeMs)))

    /** The copy as it is stored, before the core says what it is. */
    private fun TestScope.arrives(chat: ChatId, id: String, timeMs: Long) = emit(
        ConversationEvent.Page(chat, listOf(copy(chat, id, Receipt.Pending, timeMs)), older = false, complete = false)
    )

    @Test
    fun allSentIsToldOnce() = runTest {
        val repository = repository()
        val started = mutableListOf<ChatId>()
        backgroundScope.launch { repository.started.collect { started += it } }
        runCurrent()
        forward(repository, "1", "2", to = listOf(ann, bob))
        assertEquals(listOf(from), started)
        assertEquals(
            listOf<FfiCommand>(FfiCommand.Forward("from", listOf("1", "2"), listOf("ann", "bob"))),
            bridge.sent
        )
        made(ann, "1" to "a1", "2" to "a2")
        settle(ann, "a1", Receipt.Pending)
        settle(ann, "a1", Receipt.Sent)
        settle(ann, "a2", Receipt.Delivered)
        assertNull(repository.take(from))
        made(bob, "1" to "b1", "2" to "b2")
        assertEquals(setOf(MessageRef(bob, "b1"), MessageRef(bob, "b2")), repository.waiting.value)
        settle(bob, "b1", Receipt.Sent)
        settle(bob, "b2", Receipt.Read)
        assertTrue(repository.waiting.value.isEmpty())
        assertEquals(ForwardOutcome(from, failed = 0), repository.take(from))
        assertNull(repository.take(from))
    }

    @Test
    fun aMessageThatFailedTwiceCountsOnce() = runTest {
        val repository = repository()
        forward(repository, "1", "2", to = listOf(ann, bob))
        made(ann, "1" to "a1", "2" to "a2")
        made(bob, "1" to "b1", "2" to "b2")
        settle(ann, "a1", Receipt.Failed)
        settle(bob, "b1", Receipt.Failed)
        settle(ann, "a2", Receipt.Sent)
        settle(bob, "b2", Receipt.Sent)
        assertEquals(1, repository.take(from)?.failed)
    }

    @Test
    fun oneNeverCopiedAndAllRefused() = runTest {
        val repository = repository()
        forward(repository, "1", "2")
        made(ann, "1" to null, "2" to "a2")
        settle(ann, "a2", Receipt.Sent)
        assertEquals(1, repository.take(from)?.failed)
        forward(repository, "1", "2", to = listOf(ann, bob))
        made(ann, "1" to null, "2" to null)
        made(bob, "1" to null, "2" to null)
        assertEquals(2, repository.take(from)?.failed)
    }

    /** However long it takes: a hundred copies go one after another. */
    @Test
    fun aLongForwardIsWaitedFor() = runTest {
        val repository = repository()
        forward(repository, "1")
        made(ann, "1" to "a1")
        advanceTimeBy(3_600_000)
        assertNull(repository.take(from))
        settle(ann, "a1", Receipt.Sent)
        assertEquals(0, repository.take(from)?.failed)
    }

    @Test
    fun aCopyThatIsGoneIsNoFailure() = runTest {
        val repository = repository()
        val row = ChatSummary(ann, "Ann", ChatKind.Direct, 0L, 0, false, null, null, false, null)
        bridge.chats.value = mapOf(ann to row, bob to row.copy(id = bob))
        runCurrent()
        forward(repository, "1", "2", to = listOf(ann, bob))
        made(ann, "1" to "a1", "2" to "a2")
        made(bob, "1" to "b1", "2" to "b2")
        emit(ConversationEvent.Removed(ann, "a1"))
        emit(ConversationEvent.Cleared(ann, 5_000L))
        assertNull(repository.take(from))
        bridge.chats.value = mapOf(ann to row)
        runCurrent()
        assertEquals(0, repository.take(from)?.failed)
    }

    /** Cleared on another device up to a time before the copies: they are still on their way. */
    @Test
    fun aClearingThatDoesNotReachTheCopies() = runTest {
        val repository = repository()
        forward(repository, "1", "2")
        arrives(ann, "a1", 10_000L)
        arrives(ann, "a2", 10_000L)
        made(ann, "1" to "a1", "2" to "a2")
        emit(ConversationEvent.Cleared(ann, 9_000L))
        assertEquals(2, repository.waiting.value.size)
        // WhatsApp gave the first one an earlier time.
        settle(ann, "a1", Receipt.Pending, timeMs = 8_000L)
        emit(ConversationEvent.Cleared(ann, 9_000L))
        assertEquals(setOf(MessageRef(ann, "a2")), repository.waiting.value)
        settle(ann, "a2", Receipt.Failed)
        assertEquals(1, repository.take(from)?.failed)
    }

    @Test
    fun aSecondForwardOfTheSameMessages() = runTest {
        val repository = repository()
        forward(repository, "1")
        forward(repository, "1")
        made(ann, "1" to "a1")
        made(ann, "1" to "a2")
        settle(ann, "a2", Receipt.Failed)
        assertEquals(1, repository.take(from)?.failed)
        settle(ann, "a1", Receipt.Sent)
        assertEquals(0, repository.take(from)?.failed)
    }

    /** One that ends while its chat is not on screen is told once it is. */
    @Test
    fun outcomesAreKeptAndAddedUp() = runTest {
        val repository = repository()
        repeat(2) {
            forward(repository, "1")
            made(ann, "1" to null)
        }
        assertNull(repository.take(ann))
        assertEquals(2, repository.take(from)?.failed)
    }

    @Test
    fun nothingIsToldOfAClosedChat() = runTest {
        val repository = repository()
        forward(repository, "1")
        made(ann, "1" to null)
        forward(repository, "2")
        repository.drop(from)
        runCurrent()
        made(ann, "2" to "a2")
        assertEquals(setOf(MessageRef(ann, "a2")), repository.waiting.value)
        settle(ann, "a2", Receipt.Sent)
        assertNull(repository.take(from))
        assertTrue(repository.waiting.value.isEmpty())
    }

    @Test
    fun theAccountGone() = runTest {
        for (gone in listOf(CoreState.Stopped, CoreState.Running(LinkStatus.LoggedOut))) {
            bridge.state.value = CoreState.Running(LinkStatus.Connected)
            val repository = repository()
            forward(repository, "1")
            made(ann, "1" to "a1")
            bridge.state.value = CoreState.Running(LinkStatus.Connecting)
            runCurrent()
            assertEquals(1, repository.waiting.value.size)
            bridge.state.value = gone
            runCurrent()
            assertTrue(repository.waiting.value.isEmpty())
            settle(ann, "a1", Receipt.Sent)
            assertNull(repository.take(from))
        }
    }

    @Test
    fun theLimitIsTheAnswerForTheseMessages() = runTest {
        val repository = repository()
        val limit = backgroundScope.async { repository.limit(from, listOf("1", "2")) }
        runCurrent()
        assertEquals(listOf<FfiCommand>(FfiCommand.ForwardLimit("from", listOf("1", "2"))), bridge.sent)
        bridge.forwardLimits.tryEmit(ForwardLimit(from, listOf("1"), 5))
        runCurrent()
        assertTrue(limit.isActive)
        bridge.forwardLimits.tryEmit(ForwardLimit(from, listOf("1", "2"), 1))
        assertEquals(1, limit.await())
    }
}
