package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.data.ConnectionStatus
import com.xenostar.zapfast.core.testing.FakeLinkedStore
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** The service's logic with a fake core (spec 006 AC-3, AC-7, AC-9, AC-10). */
@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionControllerTest {
    private val bridge = FakeCoreBridge()
    private val linked = FakeLinkedStore()
    private val network = MutableStateFlow(NetworkSnapshot(usable = true, handle = 1))
    private val visible = MutableStateFlow(true)
    private val notifier = FakeNotifier()
    private val logs = mutableListOf<String>()
    private val controller = ConnectionController(bridge, linked, network, visible, notifier) { logs += it }

    private fun TestScope.running() = backgroundScope.async { controller.run() }

    @Test
    fun theCoreStartsOnlyThroughTheController() = runTest {
        assertEquals(0, bridge.starts)
        running()
        runCurrent()
        assertEquals(1, bridge.starts)
    }

    @Test
    fun aStartWhileNotLinkedAndNotVisibleReturnsWithoutStartingTheCore() = runTest {
        visible.value = false
        assertTrue(controller.run())
        assertEquals(0, bridge.starts)
        assertTrue(logs.contains("service: not linked and not on screen, stopping"))
    }

    @Test
    fun stopsSixtySecondsAfterLeavingWhileNotLinked() = runTest {
        val result = running()
        runCurrent()
        visible.value = false
        advanceTimeBy(59.seconds)
        runCurrent()
        assertEquals(0, bridge.stops)
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(1, bridge.stops)
        assertTrue(result.await())
    }

    @Test
    fun noStopWhenTheScreenComesBackWithinSixtySeconds() = runTest {
        running()
        runCurrent()
        visible.value = false
        advanceTimeBy(30.seconds)
        visible.value = true
        advanceTimeBy(2.minutes)
        runCurrent()
        assertEquals(0, bridge.stops)
    }

    @Test
    fun noStopWhenLinkedWithinSixtySeconds() = runTest {
        running()
        runCurrent()
        visible.value = false
        advanceTimeBy(30.seconds)
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
        advanceTimeBy(2.minutes)
        runCurrent()
        assertTrue(linked.linked.value)
        assertEquals(0, bridge.stops)
    }

    @Test
    fun theCoreStartsAgainWhenTheScreenComesBackDuringAStop() = runTest {
        val gate = CompletableDeferred<Unit>()
        bridge.stopGate = gate
        running()
        runCurrent()
        visible.value = false
        advanceTimeBy(UNLINKED_STOP_DELAY)
        runCurrent()
        assertEquals(1, bridge.starts)
        visible.value = true
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, bridge.stops)
        assertEquals(2, bridge.starts)
        assertTrue(logs.contains("service: screen came back, starting again"))
    }

    @Test
    fun aMissedStopIsReported() = runTest {
        bridge.stopResult = false
        val result = running()
        runCurrent()
        visible.value = false
        advanceTimeBy(UNLINKED_STOP_DELAY)
        runCurrent()
        assertFalse(result.await())
        assertTrue(logs.contains("service: the core did not stop in time"))
    }

    @Test
    fun aNetworkChangeSendsOneReconnect() = runTest {
        running()
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        network.value = NetworkSnapshot(usable = true, handle = 2)
        runCurrent()
        assertEquals(listOf<FfiCommand>(FfiCommand.Reconnect), bridge.sent)
        assertTrue(logs.contains("reconnect: network changed"))
    }

    @Test
    fun aNetworkChangeInFailedOrLoggedOutSendsNothing() = runTest {
        running()
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Failed("ban"))
        network.value = NetworkSnapshot(usable = true, handle = 2)
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        network.value = NetworkSnapshot(usable = true, handle = 3)
        runCurrent()
        assertEquals(emptyList<FfiCommand>(), bridge.sent)
    }

    @Test
    fun failureShownAndClearedAreLogged() = runTest {
        running()
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        advanceTimeBy(WATCHDOG_STEP * (WATCHDOG_TRIES + 1))
        runCurrent()
        assertTrue(logs.contains("reconnect: watchdog forced reconnect 3"))
        assertTrue(logs.contains("watchdog: failure notification shown"))
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        assertTrue(logs.contains("watchdog: failure notification cleared"))
        assertEquals(1, logs.count { it == "watchdog: failure notification cleared" })
    }

    @Test
    fun theLinkedFlagFollowsTheLink() = runTest {
        running()
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        assertTrue(linked.linked.value)
        bridge.state.value = CoreState.Running(LinkStatus.LoggedOut)
        runCurrent()
        assertFalse(linked.linked.value)
    }

    @Test
    fun theTitleFollowsTheStateAndTheNetwork() = runTest {
        running()
        runCurrent()
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked())
        runCurrent()
        network.value = NetworkSnapshot(usable = false, handle = null)
        runCurrent()
        assertEquals(
            listOf(ConnectionStatus.Connecting, ConnectionStatus.NotLinked, ConnectionStatus.WaitingForNetwork),
            notifier.titles
        )
    }
}
