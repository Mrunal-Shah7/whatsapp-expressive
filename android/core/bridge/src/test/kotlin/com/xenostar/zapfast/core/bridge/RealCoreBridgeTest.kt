package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiChat
import uniffi.zapfast_ffi.FfiChatActivity
import uniffi.zapfast_ffi.FfiChatKind
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiContentKind
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLastMessage
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.FfiReceipt

/** The bridge's lifecycle with a fake core: order, the stop's thread, events while stopping, a missed deadline. */
class RealCoreBridgeTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val launcher = FakeLauncher()
    private val bridge = RealCoreBridge(launcher, scope)

    @After
    fun cancelScope() {
        scope.cancel()
    }

    @Test
    fun aStopRunsOffTheCallersThreadAndLeavesStopped() = runBlocking {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertTrue(bridge.stop())
        assertEquals(CoreState.Stopped, bridge.state.value)
        val shutdownThread = launcher.handles.single().shutdownThread
        assertTrue(shutdownThread, shutdownThread!!.startsWith("DefaultDispatcher-worker-"))
        assertTrue(shutdownThread != Thread.currentThread().name)
    }

    @Test
    fun eventsSentWhileStoppingArriveBeforeStopped() = runBlocking {
        launcher.duringShutdown = { sink -> sink.onEvent(FfiEvent.Link(FfiLinkStatus.Disconnected("stopping"))) }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertTrue(bridge.stop())
        assertEquals(
            CoreState.Running(LinkStatus.Disconnected("stopping")),
            launcher.handles.single().stateAfterEvents
        )
        assertEquals(CoreState.Stopped, bridge.state.value)
    }

    @Test
    fun aMissedDeadlineLeavesFailedAndNoNewStart() = runBlocking {
        launcher.shutdownResult = false
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertFalse(bridge.stop())
        assertEquals(CoreState.Failed("The core did not stop in time"), bridge.state.value)
        bridge.start()
        assertFalse(bridge.stop())
        assertEquals(1, launcher.handles.size)
    }

    @Test
    fun aStartQueuedDuringAStopRunsAfterIt() = runBlocking {
        val inShutdown = CountDownLatch(1)
        val release = CountDownLatch(1)
        launcher.duringShutdown = {
            inShutdown.countDown()
            release.await(5, TimeUnit.SECONDS)
        }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        val stopping = scope.async { bridge.stop() }
        assertTrue(inShutdown.await(5, TimeUnit.SECONDS))
        bridge.start()
        assertEquals(1, launcher.handles.size)
        release.countDown()
        assertTrue(stopping.await())
        waitUntil { launcher.handles.size == 2 }
        assertEquals(CoreState.Starting, bridge.state.value)
    }

    @Test
    fun aFailedStartThenAStopLeavesStopped() = runBlocking {
        launcher.failWith = IllegalStateException("boom")
        bridge.start()
        waitUntil { bridge.state.value is CoreState.Failed }
        assertEquals(CoreState.Failed("Could not start the core: boom"), bridge.state.value)
        assertTrue(bridge.stop())
        assertEquals(CoreState.Stopped, bridge.state.value)
    }

    @Test
    fun aCommandSentWhileTheCoreStartsIsNotDropped() = runBlocking {
        launcher.duringLaunch = { bridge.send(FfiCommand.SetOnline(true)) }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        val handle = launcher.handles.single()
        waitUntil { handle.sent.isNotEmpty() }
        assertEquals(listOf<FfiCommand>(FfiCommand.SetOnline(true)), handle.sent.toList())
    }

    @Test
    fun commandsReachTheCoreInOrder() = runBlocking {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        bridge.send(FfiCommand.PairWithPhone("15550001111"))
        bridge.send(FfiCommand.Reconnect)
        val handle = launcher.handles.single()
        waitUntil { handle.sent.size == 2 }
        assertEquals(listOf(FfiCommand.PairWithPhone("15550001111"), FfiCommand.Reconnect), handle.sent.toList())
    }

    @Test
    fun lifetimesAttachToTheUnlinkedThatFollows() {
        val sink = started()
        sink.onEvent(FfiEvent.PairingLifetimes(qrSecs = 60u, codeSecs = null))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = null)))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(qr = PairingQr("qr", 60.seconds))),
            bridge.state.value
        )
    }

    @Test
    fun lateLifetimesReEmitTheState() {
        val sink = started()
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = null, pairCode = "ABCD1234")))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null))),
            bridge.state.value
        )
        sink.onEvent(FfiEvent.PairingLifetimes(qrSecs = null, codeSecs = 180u))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", 180.seconds))),
            bridge.state.value
        )
    }

    @Test
    fun refreshIsKeptUntilACodeArrives() {
        val sink = started()
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = "ABCD1234")))
        sink.onEvent(FfiEvent.PairCodeRefresh(byHand = false))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = null)))
        assertEquals(CodeRefresh.Automatic, unlinked().refresh)
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr2", pairCode = null)))
        assertEquals(CodeRefresh.Automatic, unlinked().refresh)
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr2", pairCode = "EFGH5678")))
        assertEquals(null, unlinked().refresh)
    }

    @Test
    fun syncAndNumberFlows() {
        val sink = started()
        sink.onEvent(FfiEvent.Syncing(running = true))
        sink.onEvent(FfiEvent.SyncProgress(percent = 62u))
        assertEquals(SyncState(running = true, percent = 62), bridge.sync.value)
        sink.onEvent(FfiEvent.Syncing(running = false))
        assertEquals(SyncState(running = false, percent = 62), bridge.sync.value)
        sink.onEvent(FfiEvent.Account(number = "15550001111"))
        assertEquals("15550001111", bridge.ownNumber.value)
    }

    @Test
    fun stoppedResetsEverything() = runBlocking {
        val sink = started()
        sink.onEvent(FfiEvent.SyncProgress(percent = 62u))
        sink.onEvent(FfiEvent.Account(number = "15550001111"))
        assertTrue(bridge.stop())
        assertEquals(SyncState(), bridge.sync.value)
        assertEquals(null, bridge.ownNumber.value)
    }

    @Test
    fun chatEventsFoldIntoTheList() {
        val sink = started()
        sink.onEvent(FfiEvent.ChatUpdated(chat("a")))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"), chat("b"))))
        assertEquals(setOf(ChatId("a"), ChatId("b")), bridge.chats.value!!.keys)
        sink.onEvent(FfiEvent.ChatUpdated(chat("c", unread = 4u)))
        assertEquals(4, bridge.chats.value!![ChatId("c")]!!.unread)
        sink.onEvent(FfiEvent.ChatRemoved("a"))
        assertEquals(setOf(ChatId("b"), ChatId("c")), bridge.chats.value!!.keys)
    }

    @Test
    fun loggedOutAndUnlinkedClearTheChats() {
        val sink = started()
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.LoggedOut))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = null, pairCode = null)))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Connected))
        assertEquals(1, bridge.chats.value!!.size)
    }

    @Test
    fun stopClearsTheChats() = runBlocking {
        val sink = started()
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        assertTrue(bridge.stop())
        assertEquals(null, bridge.chats.value)
    }

    @Test
    fun typingIsPassedOn() = runBlocking {
        val sink = started()
        // Undispatched, so it is subscribed before the event is sent.
        val first = async(start = CoroutineStart.UNDISPATCHED) { bridge.typing.first() }
        sink.onEvent(FfiEvent.Typing(chat = "a", sender = "s", activity = FfiChatActivity.RECORDING))
        assertEquals(TypingEvent(ChatId("a"), "s", ChatActivity.Recording), first.await())
    }

    @Test
    fun chatFieldsMapToTheModel() {
        val mapped =
            FfiChat(
                id = "g",
                name = "Design Club",
                kind = FfiChatKind.GROUP,
                lastActivityMs = 5L,
                unread = 0u,
                markedUnread = true,
                pinnedAtMs = 7L,
                mutedUntilMs = 0L,
                disappearing = true,
                last = FfiLastMessage(true, null, "Poll: Next meetup venue?", FfiContentKind.POLL, FfiReceipt.READ)
            ).toModel()
        assertEquals(
            ChatSummary(
                ChatId("g"),
                "Design Club",
                ChatKind.Group,
                5L,
                0,
                true,
                7L,
                0L,
                true,
                LastMessage(true, null, "Poll: Next meetup venue?", ContentKind.Poll, Receipt.Read)
            ),
            mapped
        )
    }

    private fun chat(id: String, unread: UInt = 0u) = FfiChat(
        id = id,
        name = "Maya Rodriguez",
        kind = FfiChatKind.DIRECT,
        lastActivityMs = 1_000L,
        unread = unread,
        markedUnread = false,
        pinnedAtMs = null,
        mutedUntilMs = null,
        disappearing = false,
        last = null
    )

    private fun started(): EventSink {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        return launcher.handles.single().sink
    }

    private fun unlinked(): LinkStatus.Unlinked = (bridge.state.value as CoreState.Running).link as LinkStatus.Unlinked

    private inner class FakeLauncher : CoreLauncher {
        val handles: MutableList<FakeHandle> = Collections.synchronizedList(mutableListOf())
        var duringShutdown: (EventSink) -> Unit = {}
        var shutdownResult = true
        var failWith: Throwable? = null

        /** Runs inside `launch`, before it returns: as the core's first events can. */
        var duringLaunch: () -> Unit = {}

        override fun launch(sink: EventSink): CoreHandle {
            failWith?.let { throw it }
            duringLaunch()
            return FakeHandle(sink).also { handles += it }
        }

        inner class FakeHandle(val sink: EventSink) : CoreHandle {
            val sent: MutableList<FfiCommand> = Collections.synchronizedList(mutableListOf())

            @Volatile var shutdownThread: String? = null

            @Volatile var stateAfterEvents: CoreState? = null

            override fun send(command: FfiCommand) {
                sent += command
            }

            override fun shutdown(deadlineMs: UInt): Boolean {
                shutdownThread = Thread.currentThread().name
                duringShutdown(sink)
                stateAfterEvents = bridge.state.value
                return shutdownResult
            }
        }
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "condition not met within $WAIT_SECONDS s" }
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val WAIT_SECONDS = 5L
        const val POLL_MS = 10L
    }
}
