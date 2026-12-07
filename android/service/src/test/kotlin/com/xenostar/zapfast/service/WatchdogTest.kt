package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The watchdog on virtual time (spec 006 AC-8, AC-9). */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchdogTest {
    private val state = MutableStateFlow<CoreState>(CoreState.Running(LinkStatus.Connected))
    private val network = MutableStateFlow(NetworkSnapshot(usable = true, handle = 1))
    private val attempts = mutableListOf<Int>()
    private val notifier = FakeNotifier()

    private fun TestScope.startWatchdog() = backgroundScope.launch {
        runWatchdog(state, network, reconnect = { attempts += it }, failure = notifier)
    }

    private fun TestScope.after(minutes: Int) {
        advanceTimeBy(minutes.minutes)
        runCurrent()
    }

    @Test
    fun reconnectsAtTwoFourAndSixThenTheFailureAtEightThenNothing() = runTest {
        startWatchdog()
        state.value = CoreState.Running(LinkStatus.Disconnected("eof"))
        runCurrent()
        advanceTimeBy(2.minutes - 1.seconds)
        runCurrent()
        assertEquals(emptyList<Int>(), attempts)
        after(0)
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(listOf(1), attempts)
        after(2)
        assertEquals(listOf(1, 2), attempts)
        after(2)
        assertEquals(listOf(1, 2, 3), attempts)
        assertEquals(0, notifier.failureShows)
        after(2)
        assertEquals(1, notifier.failureShows)
        after(30)
        assertEquals(listOf(1, 2, 3), attempts)
        assertEquals(1, notifier.failureShows)
    }

    @Test
    fun disconnectedAndConnectingAreOneDownPeriod() = runTest {
        startWatchdog()
        state.value = CoreState.Running(LinkStatus.Disconnected("eof"))
        after(2)
        state.value = CoreState.Running(LinkStatus.Connecting)
        after(2)
        state.value = CoreState.Running(LinkStatus.Disconnected("eof"))
        after(2)
        assertEquals(listOf(1, 2, 3), attempts)
    }

    @Test
    fun failureShowsOnceAndClearsOnConnected() = runTest {
        startWatchdog()
        state.value = CoreState.Running(LinkStatus.Connecting)
        after(8)
        assertTrue(notifier.failureVisible)
        state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        assertFalse(notifier.failureVisible)
        assertEquals(1, notifier.failureShows)
    }

    @Test
    fun connectedResetsTheCount() = runTest {
        startWatchdog()
        state.value = CoreState.Running(LinkStatus.Connecting)
        after(4)
        state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        state.value = CoreState.Running(LinkStatus.Connecting)
        after(2)
        assertEquals(listOf(1, 2, 1), attempts)
    }

    @Test
    fun aNetworkChangeResetsTheCount() = runTest {
        startWatchdog()
        state.value = CoreState.Running(LinkStatus.Connecting)
        after(4)
        network.value = NetworkSnapshot(usable = true, handle = 2)
        after(2)
        assertEquals(listOf(1, 2, 1), attempts)
    }

    @Test
    fun theOtherStatusesAndNoNetworkPauseIt() = runTest {
        startWatchdog()
        for (paused in listOf(
            CoreState.Starting,
            CoreState.Running(LinkStatus.Starting),
            CoreState.Running(LinkStatus.Unlinked()),
            CoreState.Running(LinkStatus.LoggedOut),
            CoreState.Running(LinkStatus.Failed("ban")),
            CoreState.Failed("no library")
        )) {
            state.value = paused
            after(10)
        }
        state.value = CoreState.Running(LinkStatus.Connecting)
        network.value = NetworkSnapshot(usable = false, handle = null)
        after(10)
        assertEquals(emptyList<Int>(), attempts)
        assertEquals(0, notifier.failureShows)
    }
}
