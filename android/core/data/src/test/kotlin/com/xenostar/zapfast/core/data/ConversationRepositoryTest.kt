package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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

    private fun TestScope.opened(vararg times: Long): DefaultConversationRepository {
        connect(true)
        val repository = repository()
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, times.map { message("$it", it) }, older = false, complete = false))
        return repository
    }

    private fun page(vararg times: Long) =
        ConversationEvent.Page(chat, times.map { message("$it", it) }, older = true, complete = false)

    /** The archive starts where the window does: a jump has no page above to wait for. */
    private fun TestScope.nothingAbove() =
        emit(ConversationEvent.Page(chat, emptyList(), older = true, complete = true))

    private fun DefaultConversationRepository.messages() = conversation(chat).value.messages.map { it.timeMs }

    private fun DefaultConversationRepository.jump() = conversation(chat).value.jump?.state

    @Test
    fun jumpToAMessageTheWindowHolds() = runTest {
        val repository = opened(10, 11)
        nothingAbove()
        repository.jumpTo(MessageRef(chat, "10"))
        runCurrent()
        assertEquals(JumpState.Ready, repository.jump())
        assertEquals("nothing is asked", 1, bridge.sent.size)
        repository.clearJump(chat)
        runCurrent()
        assertEquals(null, repository.jump())
    }

    @Test
    fun jumpToAnOlderMessage() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        assertEquals(JumpState.Loading, repository.jump())
        assertEquals(FfiCommand.LoadUntil("a", "3", 10L, "10"), bridge.sent.last())
        repository.loadOlder(chat)
        runCurrent()
        assertEquals("no page is asked meanwhile", 2, bridge.sent.size)
        emit(page(3, 4, 5))
        emit(page(*LongArray(20) { it - 20L }))
        assertEquals(JumpState.Ready, repository.jump())
        advanceTimeBy(60_000)
        assertEquals(JumpState.Ready, repository.jump())
        repository.loadOlder(chat)
        runCurrent()
        assertEquals("paging goes on from there", FfiCommand.LoadOlder("a", -20L, "-20"), bridge.sent.last())
    }

    /** Phone run of change 022: with nothing above it, an old message could only come to the top of the screen. */
    @Test
    fun jumpReadsWhatIsAboveTheMessageToo() = runTest {
        val repository = opened(100, 101)
        repository.jumpTo(MessageRef(chat, "50"))
        runCurrent()
        emit(page(*LongArray(50) { 50L + it }))
        assertEquals("not yet: it is the oldest here", JumpState.Loading, repository.jump())
        assertEquals(FfiCommand.LoadOlder("a", 50L, "50"), bridge.sent.last())
        emit(page(*LongArray(30) { 20L + it }))
        assertEquals(JumpState.Ready, repository.jump())
        assertEquals("one page is enough", 3, bridge.sent.size)
    }

    /** What is above may not come; the message is there all the same. */
    @Test
    fun jumpGoesThereWithoutWhatIsAbove() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "10"))
        runCurrent()
        assertEquals(JumpState.Loading, repository.jump())
        advanceTimeBy(10_001)
        assertEquals(JumpState.Ready, repository.jump())
    }

    /** A page asked for before the tap answers first; it does not mean the message is gone (plan 022). */
    @Test
    fun jumpAPageOnItsWayIsNotTheAnswer() = runTest {
        val repository = opened(10, 11)
        repository.loadOlder(chat)
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        emit(page(8, 9))
        assertEquals(JumpState.Loading, repository.jump())
        emit(page(3, 4, 5, 6, 7, 8, 9))
        nothingAbove()
        assertEquals(JumpState.Ready, repository.jump())
        assertEquals((3L..11L).toList(), repository.conversation(chat).value.messages.map { it.timeMs })
    }

    private fun until() = bridge.sent.filterIsInstance<FfiCommand.LoadUntil>().map { it.message }

    /** The answers name no request: the second waits for the first's, which then changes nothing. */
    @Test
    fun jumpASecondOneWaitsForTheFirstsAnswer() = runTest {
        val repository = opened(3_000, 3_001)
        repository.jumpTo(MessageRef(chat, "1"))
        repository.jumpTo(MessageRef(chat, "2900"))
        runCurrent()
        assertEquals(listOf("1"), until())
        emit(page(*(1L..2_000L).toList().toLongArray()))
        assertEquals("the first one's messages do not move the window", 2, repository.messages().size)
        assertEquals(listOf("1", "2900"), until())
        emit(page(*(2_900L..2_999L).toList().toLongArray()))
        nothingAbove()
        assertEquals(Jump(MessageRef(chat, "2900"), JumpState.Ready), repository.conversation(chat).value.jump)
        assertEquals((2_900L..3_001L).toList(), repository.messages())
    }

    @Test
    fun jumpTheFirstBeingGoneSaysNothingOfTheSecond() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "gone"))
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        emit(ConversationEvent.Unavailable(chat, missing = true))
        assertEquals(JumpState.Loading, repository.jump())
        emit(page(3, 4, 5, 6, 7, 8, 9))
        nothingAbove()
        assertEquals(JumpState.Ready, repository.jump())
    }

    @Test
    fun jumpToWhatIsThereKeepsItWhenTheFirstsAnswerComes() = runTest {
        val repository = opened(3_000, 3_001)
        repository.jumpTo(MessageRef(chat, "1"))
        repository.jumpTo(MessageRef(chat, "3000"))
        runCurrent()
        nothingAbove()
        assertEquals(JumpState.Ready, repository.jump())
        emit(page(*(1L..2_000L).toList().toLongArray()))
        assertEquals(listOf(3_000L, 3_001L), repository.messages())
    }

    @Test
    fun jumpAnsweredTooLateMovesNothing() = runTest {
        val repository = opened(3_000, 3_001)
        repository.jumpTo(MessageRef(chat, "1"))
        advanceTimeBy(10_001)
        assertEquals(JumpState.Failed, repository.jump())
        emit(page(*(1L..2_000L).toList().toLongArray()))
        assertEquals(JumpState.Failed, repository.jump())
        assertEquals(listOf(3_000L, 3_001L), repository.messages())
    }

    @Test
    fun jumpWaitsForTheNewestPage() = runTest {
        val repository = opened(10, 11)
        repository.reopenNewest(chat)
        repository.jumpTo(MessageRef(chat, "10"))
        runCurrent()
        assertEquals("the window it is in is about to go", JumpState.Loading, repository.jump())
        assertTrue(until().isEmpty())
        emit(ConversationEvent.Page(chat, listOf(message("50", 50)), older = false, complete = false))
        assertEquals(FfiCommand.LoadUntil("a", "10", 50L, "50"), bridge.sent.last())
        emit(page(10, 11, 12))
        nothingAbove()
        assertEquals(JumpState.Ready, repository.jump())
    }

    @Test
    fun jumpEndsWhenTheOwnerGoesToTheNewest() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "3"))
        repository.reopenNewest(chat)
        runCurrent()
        assertEquals(null, repository.jump())
        emit(page(3, 4, 5))
        emit(ConversationEvent.Page(chat, listOf(message("50", 50)), older = false, complete = false))
        assertEquals(listOf(50L), repository.messages())
        assertEquals(null, repository.jump())
    }

    @Test
    fun jumpAnAnswerFromBeforeTheChatClosedIsNotForTheNextOne() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "gone"))
        repository.close(chat)
        repository.open(chat)
        runCurrent()
        emit(ConversationEvent.Page(chat, listOf(message("10", 10)), older = false, complete = false))
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        emit(ConversationEvent.Unavailable(chat, missing = true))
        assertEquals(JumpState.Loading, repository.jump())
        assertEquals(listOf("gone", "3"), until())
    }

    @Test
    fun jumpAfterTheCoreStoppedAsksAgain() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        bridge.state.value = CoreState.Stopped
        runCurrent()
        connect(true)
        repository.jumpTo(MessageRef(chat, "4"))
        runCurrent()
        assertEquals(listOf("3", "4"), until())
    }

    @Test
    fun jumpToWhatIsNotThere() = runTest {
        val repository = opened(10, 11)
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        emit(ConversationEvent.Unavailable(chat, missing = true))
        assertEquals(JumpState.Missing, repository.jump())
        repository.jumpTo(MessageRef(chat, "3"))
        runCurrent()
        emit(ConversationEvent.Unavailable(chat, missing = false))
        assertEquals(JumpState.Failed, repository.jump())
        repository.jumpTo(MessageRef(chat, "3"))
        advanceTimeBy(10_001)
        assertEquals("no answer", JumpState.Failed, repository.jump())
        assertEquals(2, repository.conversation(chat).value.messages.size)
    }

    /**
     * The core answers with at most 2,000 messages from the target on. A full page may not reach the window: the window
     * then keeps that page alone, so no gap is left.
     */
    @Test
    fun aFullPageTrimsTheNewestEnd() = runTest {
        val repository = opened(9_000, 9_001)
        repository.jumpTo(MessageRef(chat, "1"))
        runCurrent()
        emit(page(*(1L..ConversationStore.WINDOW_CAP).toList().toLongArray()))
        nothingAbove()
        val window = repository.conversation(chat).value
        assertEquals(JumpState.Ready, window.jump?.state)
        assertEquals((1L..2_000L).toList(), window.messages.map { it.timeMs })
        assertTrue(window.newestTrimmed)
    }
}
