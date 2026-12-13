package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.TypingEvent
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** Spec 015, AC-13 and AC-2: typing per person, recording wins, the 12-second expiry, cleared with the list. */
class ChatRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val chat = ChatId("group")

    private fun TestScope.repository() =
        DefaultChatRepository(bridge, backgroundScope, StandardTestDispatcher(testScheduler)).also { runCurrent() }

    private fun TestScope.send(sender: String, activity: ChatActivity?) {
        bridge.typing.tryEmit(TypingEvent(chat, sender, activity))
        runCurrent()
    }

    @Test
    fun twoTypistsOneStops() = runTest {
        val repository = repository()
        send("a", ChatActivity.Typing)
        send("b", ChatActivity.Typing)
        send("a", null)
        assertEquals(mapOf(chat to ChatActivity.Typing), repository.typing.value)
        send("b", null)
        assertEquals(emptyMap<ChatId, ChatActivity>(), repository.typing.value)
    }

    @Test
    fun recordingWins() = runTest {
        val repository = repository()
        send("a", ChatActivity.Typing)
        send("b", ChatActivity.Recording)
        assertEquals(mapOf(chat to ChatActivity.Recording), repository.typing.value)
    }

    @Test
    fun expiresAfterTwelveSeconds() = runTest {
        val repository = repository()
        send("a", ChatActivity.Typing)
        advanceTimeBy(11.seconds)
        send("a", ChatActivity.Typing)
        advanceTimeBy(11.seconds)
        runCurrent()
        assertEquals(mapOf(chat to ChatActivity.Typing), repository.typing.value)
        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(emptyMap<ChatId, ChatActivity>(), repository.typing.value)
    }

    @Test
    fun typingClearsWithTheList() = runTest {
        bridge.chats.value = emptyMap()
        val repository = repository()
        send("a", ChatActivity.Typing)
        bridge.chats.value = null
        runCurrent()
        assertEquals(emptyMap<ChatId, ChatActivity>(), repository.typing.value)
    }

    @Test
    fun onlineIsSentWhileTheCoreRunsAndAgainOnEachStart() = runTest {
        val repository = repository()
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        assertEquals("nothing before the shell says", emptyList<FfiCommand>(), bridge.sent)
        bridge.state.value = CoreState.Stopped
        runCurrent()
        repository.setOnline(true)
        runCurrent()
        assertEquals(emptyList<FfiCommand>(), bridge.sent)
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        repository.setOnline(false)
        runCurrent()
        bridge.state.value = CoreState.Stopped
        runCurrent()
        repository.setOnline(true)
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        assertEquals(
            listOf<FfiCommand>(FfiCommand.SetOnline(true), FfiCommand.SetOnline(false), FfiCommand.SetOnline(true)),
            bridge.sent
        )
    }

    /** Spec 016, AC-15: who types, per sender, expiring as the chat's typing does. */
    @Test
    fun typistsExpire() = runTest {
        val repository = repository()
        send("a", ChatActivity.Typing)
        send("b", ChatActivity.Recording)
        assertEquals(
            mapOf(chat to mapOf("a" to ChatActivity.Typing, "b" to ChatActivity.Recording)),
            repository.typists.value
        )
        advanceTimeBy(13.seconds)
        runCurrent()
        assertEquals(emptyMap<ChatId, Map<String, ChatActivity>>(), repository.typists.value)
    }

    @Test
    fun reconnectSendsTheCommand() = runTest {
        repository().reconnect()
        assertEquals(listOf<FfiCommand>(FfiCommand.Reconnect), bridge.sent)
    }
}
