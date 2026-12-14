package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiLinkCard

/** Plan 018, "core:data": commands, the drafts overlay, refusals by claim, and when a waiting message left. */
class ComposerRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val clock = MutableClock(1_000L)
    private val chat = ChatId("a")

    private fun TestScope.repository() = DefaultComposerRepository(bridge, backgroundScope, clock).also { runCurrent() }

    private fun running() {
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
    }

    @Test
    fun sendsTheComposerCommands() = runTest {
        running()
        val repository = repository()
        val card = LinkCard("https://x.example", "T", null, byteArrayOf(1))
        assertTrue(repository.send(chat, "Hi", "q", card))
        repository.edit(chat, "1", "Fixed")
        repository.composing(chat, true)
        repository.fetchPreview("https://x.example")
        assertEquals(
            listOf(
                FfiCommand.SendText("a", "Hi", "q", FfiLinkCard("https://x.example", "T", null, byteArrayOf(1))),
                FfiCommand.EditText("a", "1", "Fixed"),
                FfiCommand.Composing("a", true),
                FfiCommand.FetchLinkPreview("https://x.example")
            ).map { it.toString() },
            bridge.sent.map { it.toString() }
        )
        assertEquals("q", (bridge.sent.first() as FfiCommand.SendText).quoteId)
    }

    /** AC-5: a send while the core is not running is not taken; the composer keeps the text. */
    @Test
    fun coreNotRunningSendsNothing() = runTest {
        val repository = repository()
        assertFalse(repository.send(chat, "Hi", null, null))
        assertTrue(bridge.sent.isEmpty())
    }

    /** AC-10: a saved draft shows at once, and gives way to the core's once the core agrees. */
    @Test
    fun overlayDroppedWhenCoreAgrees() = runTest {
        val repository = repository()
        repository.saveDraft(chat, "Later")
        runCurrent()
        assertEquals(mapOf(chat to "Later"), repository.drafts.value)
        assertEquals(listOf<FfiCommand>(FfiCommand.SaveDraft("a", "Later")), bridge.sent)
        bridge.drafts.value = mapOf(chat to "Later")
        runCurrent()
        bridge.drafts.value = emptyMap()
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
    }

    @Test
    fun aClearedDraftHidesTheStoredOneUntilTheCoreAgrees() = runTest {
        bridge.drafts.value = mapOf(chat to "Old")
        val repository = repository()
        repository.saveDraft(chat, "  ")
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
        assertEquals(listOf<FfiCommand>(FfiCommand.SaveDraft("a", "")), bridge.sent)
    }

    @Test
    fun overlayDroppedOnClear() = runTest {
        val repository = repository()
        repository.saveDraft(chat, "Later")
        runCurrent()
        bridge.conversation.tryEmit(ConversationEvent.Cleared(chat, 5L))
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
    }

    @Test
    fun overlayDroppedWhenTheChatIsRemovedOrTheCoreStops() = runTest {
        bridge.chats.value = mapOf(chat to summary(chat))
        val repository = repository()
        repository.saveDraft(chat, "Later")
        runCurrent()
        bridge.chats.value = emptyMap()
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
        repository.saveDraft(ChatId("b"), "Other")
        running()
        runCurrent()
        bridge.state.value = CoreState.Stopped
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
    }

    /** Drafts go with an unlink, even while the core keeps running. */
    @Test
    fun overlayDroppedOnUnlink() = runTest {
        running()
        val repository = repository()
        repository.saveDraft(chat, "Later")
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
        repository.saveDraft(chat, "Again")
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked())
        runCurrent()
        assertEquals(emptyMap<ChatId, String>(), repository.drafts.value)
    }

    /** AC-5: a refusal for a chat not on screen goes into its draft, after what is there. */
    @Test
    fun unclaimedRefusalBecomesDraft() = runTest {
        val repository = repository()
        bridge.refusals.tryEmit(SendRefusal(chat, "First", null, Refusal.ReadOnly))
        runCurrent()
        assertEquals(mapOf(chat to "First"), repository.drafts.value)
        bridge.refusals.tryEmit(SendRefusal(chat, "Second", "q", Refusal.Blocked))
        runCurrent()
        assertEquals(mapOf(chat to "First\nSecond"), repository.drafts.value)
    }

    @Test
    fun claimedRefusalIsPassedOn() = runTest {
        val repository = repository()
        repository.claim(chat)
        val refusal = SendRefusal(chat, "Hi", "q", Refusal.QuoteUnavailable)
        val received = async(start = CoroutineStart.UNDISPATCHED) { repository.refusals.first() }
        bridge.refusals.tryEmit(refusal)
        runCurrent()
        assertEquals(refusal, received.await())
        assertTrue(repository.drafts.value.isEmpty())
        repository.release(chat)
        bridge.refusals.tryEmit(refusal)
        runCurrent()
        assertEquals(mapOf(chat to "Hi"), repository.drafts.value)
    }

    /** AC-6: the stuck rule knows when a message left the outbox, and when the app started. */
    @Test
    fun handedAtIsWhenAMessageLeftTheOutbox() = runTest {
        val repository = repository()
        assertEquals(1_000L, repository.startedAtMs)
        val first = MessageRef(chat, "1")
        val second = MessageRef(chat, "2")
        bridge.waiting.value = setOf(first, second)
        runCurrent()
        assertNull(repository.handedAtMs(first))
        clock.ms = 4_000L
        bridge.waiting.value = setOf(second)
        runCurrent()
        assertEquals(4_000L, repository.handedAtMs(first))
        assertNull(repository.handedAtMs(second))
    }

    private fun summary(id: ChatId) =
        ChatSummary(id, "Maya Rodriguez", ChatKind.Direct, 0L, 0, false, null, null, false, null)

    /** A clock the test moves. */
    private class MutableClock(var ms: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(ms)
    }
}
