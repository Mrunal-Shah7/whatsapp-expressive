package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLinkStatus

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
    fun commandsReachTheCoreInOrder() = runBlocking {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        bridge.send(FfiCommand.PairWithPhone("15550001111"))
        bridge.send(FfiCommand.Reconnect)
        val handle = launcher.handles.single()
        waitUntil { handle.sent.size == 2 }
        assertEquals(listOf(FfiCommand.PairWithPhone("15550001111"), FfiCommand.Reconnect), handle.sent.toList())
    }

    private inner class FakeLauncher : CoreLauncher {
        val handles: MutableList<FakeHandle> = Collections.synchronizedList(mutableListOf())
        var duringShutdown: (EventSink) -> Unit = {}
        var shutdownResult = true
        var failWith: Throwable? = null

        override fun launch(sink: EventSink): CoreHandle {
            failWith?.let { throw it }
            return FakeHandle(sink).also { handles += it }
        }

        inner class FakeHandle(private val sink: EventSink) : CoreHandle {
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
