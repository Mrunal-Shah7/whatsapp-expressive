package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
import uniffi.zapfast_ffi.FfiPinFor

/** AC-20 (spec 022): pins end by themselves, wait for WhatsApp, and follow what happens to their message. */
class PinRepositoryTest {
    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val chat = ChatId("a")
    private val outcomes = mutableListOf<PinFailure>()

    /** How far the phone's clock is ahead of the test's: a sleeping phone's timers stand still. */
    private var slept = 0L

    private fun TestScope.repository(): DefaultPinRepository {
        val scheduler = testScheduler
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = this

            override fun instant(): Instant = Instant.ofEpochMilli(scheduler.currentTime + slept)
        }
        val repository = DefaultPinRepository(bridge, backgroundScope, StandardTestDispatcher(scheduler), clock)
        backgroundScope.launch { repository.outcomes.collect { outcomes += it } }
        runCurrent()
        return repository
    }

    private fun pin(id: String, until: Long = 1_000_000L) = Pin(id, 0L, until, "text $id", emptyList(), true, null)

    private fun TestScope.pins(vararg pins: Pin) {
        bridge.pins.tryEmit(PinEvent.All(chat, pins.toList()))
        runCurrent()
    }

    private fun TestScope.emit(event: ConversationEvent) {
        bridge.conversation.tryEmit(event)
        runCurrent()
    }

    private fun updated(id: String, content: MessageContent = MessageContent.Text("Hey")) =
        ConversationEvent.Updated(chat, ChatMessage(id, chat, "me", null, true, 1L, content, Receipt.Sent))

    private fun DefaultPinRepository.ids() = pins.value[chat].orEmpty().map { it.id }

    private fun asks() = bridge.sent.count { it is FfiCommand.LoadPins }

    @Test
    fun aPinLeavesAtItsExpiry() = runTest {
        val repository = repository()
        pins(pin("2", until = 5_000), pin("1", until = 2_000))
        assertEquals(listOf("2", "1"), repository.ids())
        advanceTimeBy(1_999)
        assertEquals(listOf("2", "1"), repository.ids())
        advanceTimeBy(2)
        assertEquals(listOf("2"), repository.ids())
        advanceTimeBy(3_000)
        assertTrue(repository.ids().isEmpty())
    }

    @Test
    fun aSleepingPhonesPinLeavesOnTheWayBack() = runTest {
        val repository = repository()
        pins(pin("1", until = 2_000))
        slept = 10_000
        assertEquals(listOf("1"), repository.ids())
        repository.refresh(chat)
        runCurrent()
        assertTrue(repository.ids().isEmpty())
    }

    @Test
    fun pinAndUnpinWaitForWhatsApp() = runTest {
        val repository = repository()
        repository.pin(MessageRef(chat, "1"), PinFor.Day)
        repository.unpin(MessageRef(chat, "2"))
        runCurrent()
        assertEquals(
            listOf(FfiCommand.PinMessage("a", "1", FfiPinFor.DAY), FfiCommand.UnpinMessage("a", "2")),
            bridge.sent
        )
        assertTrue(repository.ids().isEmpty())
        bridge.pins.tryEmit(PinEvent.Changed(chat, "1", pinned = true))
        runCurrent()
        advanceTimeBy(10_001)
        assertEquals(listOf(PinFailure(chat, pinning = false)), outcomes)
    }

    /** The same change can come from another device first: then only the list says so. */
    @Test
    fun theListConfirmsToo() = runTest {
        val repository = repository()
        pins(pin("2"))
        repository.pin(MessageRef(chat, "1"), PinFor.Week)
        repository.unpin(MessageRef(chat, "2"))
        runCurrent()
        pins(pin("1"))
        advanceTimeBy(60_000)
        assertTrue(outcomes.isEmpty())
    }

    /** An answer to an earlier, opposite wish does not end the newer one. */
    @Test
    fun aNewerWishStands() = runTest {
        val repository = repository()
        repository.pin(MessageRef(chat, "1"), PinFor.Week)
        repository.unpin(MessageRef(chat, "1"))
        runCurrent()
        bridge.pins.tryEmit(PinEvent.Changed(chat, "1", pinned = true))
        runCurrent()
        advanceTimeBy(10_001)
        assertEquals(listOf(PinFailure(chat, pinning = false)), outcomes)
    }

    @Test
    fun aDeletedMessageIsNoPin() = runTest {
        val repository = repository()
        pins(pin("3"), pin("2"), pin("1"))
        emit(ConversationEvent.Removed(chat, "3"))
        assertEquals(listOf("2", "1"), repository.ids())
        emit(updated("2", MessageContent.Deleted))
        assertEquals(listOf("1"), repository.ids())
        assertEquals(0, asks())
        // WhatsApp refused the delete for everyone: the message is back, and the core says whether its pin is.
        emit(updated("2"))
        assertEquals(1, asks())
        pins(pin("2"), pin("1"))
        assertEquals(listOf("2", "1"), repository.ids())
    }

    /** A list that comes while the delete is on its way changes nothing, whether it was made before it or after. */
    @Test
    fun aListDuringADelete() = runTest {
        for (list in listOf(listOf("2", "1"), listOf("1"))) {
            bridge.sent.clear()
            val repository = repository()
            pins(pin("2"), pin("1"))
            emit(updated("2", MessageContent.Deleted))
            pins(*list.map { pin(it) }.toTypedArray())
            assertEquals(listOf("1"), repository.ids())
            emit(updated("2"))
            assertTrue(asks() > 0)
            pins(pin("2"), pin("1"))
            assertEquals(listOf("2", "1"), repository.ids())
        }
    }

    @Test
    fun anEditedPinIsReadAgain() = runTest {
        repository()
        pins(pin("1"))
        emit(updated("9"))
        assertEquals(0, asks())
        emit(updated("1"))
        assertEquals(1, asks())
        emit(ConversationEvent.Cleared(chat, 5L))
        assertEquals(2, asks())
        emit(ConversationEvent.Cleared(ChatId("other"), 5L))
        assertEquals(2, asks())
    }

    @Test
    fun theAccountGone() = runTest {
        val repository = repository()
        pins(pin("1"))
        repository.pin(MessageRef(chat, "2"), PinFor.Month)
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        assertEquals(listOf("1"), repository.ids())
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        runCurrent()
        advanceTimeBy(60_000)
        assertTrue(repository.pins.value.isEmpty())
        assertTrue(outcomes.isEmpty())
    }
}
