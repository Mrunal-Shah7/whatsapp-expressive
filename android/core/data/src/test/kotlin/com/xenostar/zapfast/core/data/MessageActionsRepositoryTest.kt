package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.StarEvent
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** AC-9 and AC-11 (spec 022): stars show at once and go back, deletes wait for WhatsApp, refusals are told once. */
class MessageActionsRepositoryTest {
    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val chat = ChatId("a")
    private val outcomes = mutableListOf<ActionFailure>()
    private val goneStates = listOf(
        CoreState.Stopped,
        CoreState.Failed("x"),
        CoreState.Running(LinkStatus.LoggedOut),
        CoreState.Running(LinkStatus.Unlinked())
    )

    private fun TestScope.repository(): DefaultMessageActionsRepository {
        val repository =
            DefaultMessageActionsRepository(bridge, backgroundScope, StandardTestDispatcher(testScheduler))
        backgroundScope.launch { repository.outcomes.collect { outcomes += it.failure } }
        runCurrent()
        return repository
    }

    private fun ref(id: String) = MessageRef(chat, id)

    private fun DefaultMessageActionsRepository.starred() = stars.value[chat].orEmpty()

    private fun TestScope.star(id: String, on: Boolean, local: Boolean = true) {
        bridge.stars.tryEmit(StarEvent.Changed(chat, id, on, local))
        runCurrent()
    }

    private fun TestScope.emit(event: ConversationEvent) {
        bridge.conversation.tryEmit(event)
        runCurrent()
    }

    private fun updated(id: String, content: MessageContent) = ConversationEvent.Updated(
        chat,
        ChatMessage(id, chat, "me", null, true, 1_000L, content, Receipt.Sent)
    )

    private fun stars() = bridge.sent.filterIsInstance<FfiCommand.SetStar>().map { it.message to it.starred }

    @Test
    fun reactAndTakeBack() = runTest {
        val repository = repository()
        repository.react(ref("1"), "👍")
        repository.react(ref("1"), null)
        assertEquals(
            listOf<FfiCommand>(FfiCommand.React("a", "1", "👍"), FfiCommand.React("a", "1", "")),
            bridge.sent
        )
    }

    /** AC-17: the core has put the message back by then; only the words are missing. */
    @Test
    fun aRefusedReaction() = runTest {
        repository()
        bridge.reactionFailures.tryEmit(ref("1"))
        runCurrent()
        assertEquals(listOf(ActionFailure.React), outcomes)
    }

    /** AC-12: a message that failed goes at once, with no connection and no word. */
    @Test
    fun deleteHereLeavesAtOnce() = runTest {
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        val repository = repository()
        repository.deleteHere(chat, listOf("1", "2"))
        runCurrent()
        assertEquals(
            listOf<FfiCommand>(FfiCommand.DeleteHere("a", "1"), FfiCommand.DeleteHere("a", "2")),
            bridge.sent
        )
        assertEquals(setOf(ref("1"), ref("2")), repository.removing.value)
        emit(ConversationEvent.Removed(chat, "1"))
        assertEquals(setOf(ref("2")), repository.removing.value)
        // The core refuses one that was sent meanwhile: it is no longer dimmed.
        advanceTimeBy(10_001)
        assertTrue(repository.removing.value.isEmpty())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun starShowsAtOnceAndSendsOnlyWhatChanges() = runTest {
        val repository = repository()
        bridge.stars.tryEmit(StarEvent.Ids(chat, setOf("1")))
        runCurrent()
        repository.star(chat, listOf("1", "2"), on = true)
        runCurrent()
        assertEquals(setOf("1", "2"), repository.starred())
        assertEquals(listOf("2" to true), stars())
        star("2", on = true)
        advanceTimeBy(60_000)
        assertEquals(setOf("1", "2"), repository.starred())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun starWithNoAnswerGoesBackAndTellsOnce() = runTest {
        val repository = repository()
        repository.star(chat, listOf("1", "2", "3"), on = true)
        runCurrent()
        star("1", on = true)
        advanceTimeBy(9_999)
        assertEquals(setOf("1", "2", "3"), repository.starred())
        advanceTimeBy(2)
        assertEquals(setOf("1"), repository.starred())
        assertEquals(listOf(ActionFailure.Star), outcomes)
        // The answer comes after all.
        star("2", on = true)
        assertEquals(setOf("1", "2"), repository.starred())
    }

    @Test
    fun starAnswersStartTheTimeAgain() = runTest {
        val repository = repository()
        val ids = (1..5).map { "$it" }
        repository.star(chat, ids, on = true)
        runCurrent()
        ids.forEach {
            advanceTimeBy(9_000)
            star(it, on = true)
        }
        advanceTimeBy(60_000)
        assertEquals(ids.toSet(), repository.starred())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun starThenUnstarReportsNothing() = runTest {
        val repository = repository()
        repository.star(chat, listOf("1"), on = true)
        runCurrent()
        repository.star(chat, listOf("1"), on = false)
        runCurrent()
        assertTrue(repository.starred().isEmpty())
        // The core may still answer the first one; the newer wish stands.
        star("1", on = true)
        assertTrue(repository.starred().isEmpty())
        star("1", on = false)
        advanceTimeBy(60_000)
        assertTrue(repository.starred().isEmpty())
        assertTrue(outcomes.isEmpty())
    }

    /** Only an answer gives the others more time, not a newer wish for one of them. */
    @Test
    fun starTakenBackDoesNotHoldUpTheOthers() = runTest {
        val repository = repository()
        repository.star(chat, listOf("1", "2"), on = true)
        advanceTimeBy(9_000)
        repository.star(chat, listOf("1"), on = false)
        advanceTimeBy(1_001)
        assertEquals(listOf(ActionFailure.Star), outcomes)
    }

    /** The core says nothing when its archive has the star that way already. */
    @Test
    fun starAlreadyAsWantedIsNoFailure() = runTest {
        val repository = repository()
        repository.star(chat, listOf("1"), on = true)
        runCurrent()
        bridge.stars.tryEmit(StarEvent.Ids(chat, setOf("1")))
        advanceTimeBy(60_000)
        assertEquals(setOf("1"), repository.starred())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun starFromAnotherDeviceShows() = runTest {
        val repository = repository()
        star("7", on = true, local = false)
        assertEquals(setOf("7"), repository.starred())
        emit(ConversationEvent.Removed(chat, "7"))
        assertTrue("a deleted message loses its star", repository.starred().isEmpty())
    }

    @Test
    fun deleteWaitsForWhatsApp() = runTest {
        val repository = repository()
        repository.deleteForMe(chat, listOf("1", "2"))
        repository.deleteForMe(chat, listOf("1"))
        runCurrent()
        assertEquals(
            listOf<FfiCommand>(FfiCommand.DeleteForMe("a", "1"), FfiCommand.DeleteForMe("a", "2")),
            bridge.sent
        )
        assertEquals(setOf(ref("1"), ref("2")), repository.removing.value)
        emit(ConversationEvent.Removed(chat, "1"))
        assertEquals(setOf(ref("2")), repository.removing.value)
        advanceTimeBy(10_001)
        assertEquals("it stays dimmed: the core tries again", setOf(ref("2")), repository.removing.value)
        assertEquals(listOf(ActionFailure.DeleteUnconfirmed), outcomes)
        emit(ConversationEvent.Removed(chat, "2"))
        assertTrue(repository.removing.value.isEmpty())
    }

    @Test
    fun deleteEndsWithTheChatsClearing() = runTest {
        val repository = repository()
        repository.deleteForMe(chat, listOf("1"))
        runCurrent()
        emit(ConversationEvent.Cleared(chat, 5_000L))
        advanceTimeBy(60_000)
        assertTrue(repository.removing.value.isEmpty())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun revokeAcceptedSaysNothing() = runTest {
        val repository = repository()
        repository.revoke(chat, listOf("1"))
        runCurrent()
        assertEquals(listOf<FfiCommand>(FfiCommand.Revoke("a", "1")), bridge.sent)
        emit(updated("1", MessageContent.Deleted))
        advanceTimeBy(60_000)
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun revokeRefusedIsToldOnceForTheCall() = runTest {
        val repository = repository()
        repository.revoke(chat, listOf("1", "2"))
        runCurrent()
        emit(updated("1", MessageContent.Deleted))
        emit(updated("2", MessageContent.Deleted))
        advanceTimeBy(30_000)
        emit(updated("1", MessageContent.Text("back")))
        emit(updated("2", MessageContent.Text("back")))
        assertEquals(listOf(ActionFailure.Revoke), outcomes)
        // An ordinary change later is no refusal.
        emit(updated("1", MessageContent.Text("edited")))
        assertEquals(1, outcomes.size)
    }

    @Test
    fun revokeNeverShownIsAFailure() = runTest {
        val repository = repository()
        repository.revoke(chat, listOf("1"))
        advanceTimeBy(10_001)
        assertEquals(listOf(ActionFailure.Revoke), outcomes)
    }

    @Test
    fun aDroppedConnectionClearsNothing() = runTest {
        val repository = repository()
        star("7", on = true, local = false)
        repository.deleteForMe(chat, listOf("1"))
        runCurrent()
        for (link in listOf(LinkStatus.Disconnected("lost"), LinkStatus.Connecting, LinkStatus.Connected)) {
            bridge.state.value = CoreState.Running(link)
            runCurrent()
        }
        assertEquals(setOf("7"), repository.starred())
        assertEquals(setOf(ref("1")), repository.removing.value)
    }

    @Test
    fun anUnlinkedAccountLeavesNothing() = runTest {
        for (gone in goneStates) {
            bridge.state.value = CoreState.Running(LinkStatus.Connected)
            val repository = repository()
            star("7", on = true, local = false)
            repository.star(chat, listOf("8"), on = true)
            repository.deleteForMe(chat, listOf("1"))
            runCurrent()
            bridge.state.value = gone
            runCurrent()
            assertTrue(repository.starred().isEmpty())
            assertTrue(repository.removing.value.isEmpty())
            advanceTimeBy(60_000)
            assertTrue(outcomes.isEmpty())
        }
    }
}
