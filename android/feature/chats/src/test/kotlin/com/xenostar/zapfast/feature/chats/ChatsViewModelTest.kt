package com.xenostar.zapfast.feature.chats

import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A clock a test moves by hand. */
private class TestClock(var instant: Instant) : Clock() {
    override fun instant(): Instant = instant

    override fun getZone(): ZoneId = ZoneId.of("UTC")

    override fun withZone(zone: ZoneId?): Clock = this
}

/** AC-12, AC-14, AC-15, AC-16, AC-19 (spec 015): the subtitle, the pull, the times and the rows. */
class ChatsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val chats = FakeChatRepository()
    private val link = FakeLinkRepository()
    private val clock = TestClock(SampleChats.NOW)
    private var zone: ZoneId = SampleChats.ZONE
    private val composer = com.xenostar.zapfast.core.testing.FakeComposerRepository()
    private val viewModel by lazy { ChatsViewModel(chats, link, composer, clock, { zone }, main.dispatcher) }

    private fun test(block: suspend TestScope.() -> Unit) = runTest(main.dispatcher) {
        try {
            viewModel
            runCurrent()
            block()
        } finally {
            // Its clock never ends by itself.
            viewModel.viewModelScope.cancel()
        }
    }

    /** AC-4 (spec 026): nobody looks at the list, and it is current all the same. */
    @Test
    fun theStateIsCurrentWithoutAScreen() = test {
        chats.chats.value = SampleChats.chats
        advanceTimeBy(30.seconds)
        chats.chats.value = SampleChats.chats.reversed()
        runCurrent()
        assertEquals(SampleChats.chats.reversed().map { it.id }, state.rows!!.map { it.id })
    }

    private val state get() = viewModel.state.value

    private fun TestScope.set(core: CoreState, usable: Boolean = true, sync: SyncState = SyncState()) {
        link.state.value = core
        link.usableNetwork.value = usable
        link.sync.value = sync
        runCurrent()
    }

    private fun running(status: LinkStatus) = CoreState.Running(status)

    @Test
    fun subtitleRules() = test {
        set(CoreState.Failed("x"))
        assertEquals(ChatsSubtitle.CantConnect, state.subtitle)
        set(running(LinkStatus.Failed("x")))
        assertEquals(ChatsSubtitle.CantConnect, state.subtitle)
        set(running(LinkStatus.Connected), sync = SyncState(running = true))
        assertEquals(ChatsSubtitle.Syncing(null), state.subtitle)
        set(running(LinkStatus.Connected))
        assertNull(state.subtitle)
        set(running(LinkStatus.Connecting), usable = false)
        assertEquals(ChatsSubtitle.WaitingForNetwork, state.subtitle)
        set(running(LinkStatus.Connecting))
        assertEquals(ChatsSubtitle.Connecting, state.subtitle)
        set(CoreState.Starting)
        assertEquals(ChatsSubtitle.Connecting, state.subtitle)
        set(running(LinkStatus.LoggedOut))
        assertNull(state.subtitle)
        set(running(LinkStatus.Unlinked()))
        assertNull(state.subtitle)
    }

    @Test
    fun syncFigureNeverGoesDown() = test {
        set(running(LinkStatus.Connected), sync = SyncState(running = true))
        link.sync.value = SyncState(running = true, percent = 34)
        runCurrent()
        assertEquals(ChatsSubtitle.Syncing(34), state.subtitle)
        link.sync.value = SyncState(running = true, percent = 20)
        runCurrent()
        assertEquals(ChatsSubtitle.Syncing(34), state.subtitle)
        link.sync.value = SyncState(running = true, percent = 50)
        runCurrent()
        assertEquals(ChatsSubtitle.Syncing(50), state.subtitle)
    }

    @Test
    fun newSyncStartsWithoutFigure() = test {
        set(running(LinkStatus.Connected), sync = SyncState(running = true))
        link.sync.value = SyncState(running = true, percent = 80)
        runCurrent()
        link.sync.value = SyncState(running = false, percent = 80)
        runCurrent()
        assertNull(state.subtitle)
        link.sync.value = SyncState(running = true, percent = 80)
        runCurrent()
        assertEquals(ChatsSubtitle.Syncing(null), state.subtitle)
        link.sync.value = SyncState(running = true, percent = 10)
        runCurrent()
        assertEquals(ChatsSubtitle.Syncing(10), state.subtitle)
    }

    @Test
    fun pullReconnectsAndWaitsForTheRoundTrip() = test {
        set(running(LinkStatus.Connected))
        viewModel.onRefresh()
        runCurrent()
        assertEquals(1, chats.reconnects)
        assertTrue(state.refreshing)
        set(running(LinkStatus.Connecting))
        assertTrue(state.refreshing)
        set(running(LinkStatus.Connected), sync = SyncState(running = true))
        assertTrue(state.refreshing)
        set(running(LinkStatus.Connected))
        assertFalse(state.refreshing)
    }

    @Test
    fun pullTimesOutAfterTenSeconds() = test {
        set(running(LinkStatus.Connected))
        viewModel.onRefresh()
        advanceTimeBy(9.seconds)
        runCurrent()
        assertTrue(state.refreshing)
        advanceTimeBy(1.seconds + 1.milliseconds)
        runCurrent()
        assertFalse(state.refreshing)
    }

    @Test
    fun pullDuringSyncSendsNothing() = test {
        set(running(LinkStatus.Connected), sync = SyncState(running = true))
        viewModel.onRefresh()
        runCurrent()
        assertEquals(0, chats.reconnects)
        assertTrue(state.refreshing)
        advanceTimeBy(1.seconds + 1.milliseconds)
        runCurrent()
        assertFalse(state.refreshing)
    }

    @Test
    fun pullWhenNotRunningOrFailedSendsNothing() = test {
        for (core in listOf(
            CoreState.Stopped,
            CoreState.Starting,
            CoreState.Failed("x"),
            running(LinkStatus.Failed("x"))
        )) {
            set(core)
            viewModel.onRefresh()
            runCurrent()
            assertTrue(state.refreshing)
            advanceTimeBy(1.seconds + 1.milliseconds)
            runCurrent()
            assertFalse(state.refreshing)
        }
        assertEquals(0, chats.reconnects)
    }

    @Test
    fun pullWhileWaitingForNetworkStillReconnects() = test {
        set(running(LinkStatus.Connecting), usable = false)
        viewModel.onRefresh()
        runCurrent()
        assertEquals(1, chats.reconnects)
    }

    @Test
    fun secondPullDoesNothing() = test {
        set(running(LinkStatus.Connected))
        viewModel.onRefresh()
        viewModel.onRefresh()
        runCurrent()
        assertEquals(1, chats.reconnects)
    }

    @Test
    fun rowsFollowTheListAndTyping() = test {
        assertNull(state.rows)
        chats.chats.value = emptyList()
        runCurrent()
        assertEquals(emptyList<ChatRowUi>(), state.rows)
        chats.chats.value = SampleChats.chats
        chats.typing.value = SampleChats.typing
        runCurrent()
        val rows = state.rows!!
        assertEquals(SampleChats.chats.map { it.id }, rows.map { it.id })
        assertEquals(Preview.Typing, rows.first { it.id == SampleChats.dad }.preview)
        chats.chats.value = null
        runCurrent()
        assertNull(state.rows)
    }

    @Test
    fun tickRereadsClockAndZone() = test {
        chats.chats.value = SampleChats.chats
        runCurrent()
        val maya = { state.rows!!.first { it.id == SampleChats.maya }.time }
        assertTrue(maya() is TimeLabel.TimeOfDay)
        // A day later, the minute timer is not needed: the tick reads the clock.
        clock.instant = SampleChats.NOW.plusSeconds(DAY_SECONDS)
        viewModel.tick()
        runCurrent()
        assertEquals(TimeLabel.Yesterday, maya())
        // Tom wrote yesterday at 16:05 in Berlin: already today in Tokyo.
        clock.instant = SampleChats.NOW
        viewModel.tick()
        runCurrent()
        val tom = { state.rows!!.first { it.id == SampleChats.tom }.time }
        assertEquals(TimeLabel.Yesterday, tom())
        zone = ZoneId.of("Asia/Tokyo")
        viewModel.tick()
        runCurrent()
        assertTrue(tom() is TimeLabel.TimeOfDay)
    }

    @Test
    fun theMinuteTimerRereadsTheClock() = test {
        chats.chats.value = SampleChats.chats
        runCurrent()
        clock.instant = SampleChats.NOW.plusSeconds(DAY_SECONDS)
        advanceTimeBy(61.seconds)
        runCurrent()
        assertEquals(TimeLabel.Yesterday, state.rows!!.first { it.id == SampleChats.maya }.time)
    }

    @Test
    fun stateTextHidesNames() = test {
        chats.chats.value = SampleChats.chats
        chats.typing.value = mapOf(SampleChats.maya to ChatActivity.Recording)
        runCurrent()
        val text = state.toString() + state.rows.toString()
        for (chat in SampleChats.chats) {
            assertFalse(chat.name, text.contains(chat.name))
            assertFalse(chat.id.value, text.contains(chat.id.value))
        }
        assertFalse(text.contains("Jonas"))
        assertFalse(text.contains("trailhead"))
    }

    private companion object {
        const val DAY_SECONDS = 86_400L
    }
}
