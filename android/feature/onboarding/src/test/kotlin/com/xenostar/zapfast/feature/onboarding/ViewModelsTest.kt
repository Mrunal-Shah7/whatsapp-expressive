package com.xenostar.zapfast.feature.onboarding

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.testing.FakeAcknowledgmentStore
import com.xenostar.zapfast.core.testing.FakeConnectionStarter
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeLinkedStore
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.feature.onboarding.link.EnteredCountry
import com.xenostar.zapfast.feature.onboarding.sync.SyncingViewModel
import com.xenostar.zapfast.feature.onboarding.welcome.WelcomeViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** AC-1, AC-2, AC-16: Welcome's tick and "Get started". */
class WelcomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val acknowledgment = FakeAcknowledgmentStore()
    private val starter = FakeConnectionStarter()
    private val viewModel = WelcomeViewModel(acknowledgment, starter)

    @Test
    fun getStartedNeedsTheTick() = runTest(main.dispatcher) {
        viewModel.onGetStarted()
        advanceUntilIdle()
        assertFalse(acknowledgment.acknowledged.value)
        assertEquals(0, starter.starts)
    }

    @Test
    fun getStartedStoresStartsAndMovesOn() = runTest(main.dispatcher) {
        viewModel.onCheckedChange(true)
        viewModel.onGetStarted()
        assertEquals(Navigate(PermissionsKey, replace = false), viewModel.effects.first())
        assertTrue(acknowledgment.acknowledged.value)
        assertEquals(1, starter.starts)
    }

    @Test
    fun tickSurvivesBackAndUntickingKeepsTheAcknowledgment() = runTest(main.dispatcher) {
        viewModel.onCheckedChange(true)
        viewModel.onGetStarted()
        viewModel.effects.first()
        assertTrue(viewModel.checked)
        viewModel.onCheckedChange(false)
        assertTrue(acknowledgment.acknowledged.value)
    }
}

/** AC-3, AC-15, AC-16: the back stack. */
class OnboardingViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun theStackStartsWhereTheFlagsSay() = runTest(main.dispatcher) {
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(true), FakeLinkedStore(false))
        assertNull(viewModel.backStack)
        runCurrent()
        assertEquals(listOf(LinkKey), viewModel.backStack?.toList())
    }

    @Test
    fun backPopsUntilOneIsLeft() = runTest(main.dispatcher) {
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(), FakeLinkedStore())
        runCurrent()
        viewModel.navigate(Navigate(PermissionsKey, replace = false))
        viewModel.navigate(Navigate(LinkKey, replace = false))
        assertTrue(viewModel.back())
        assertTrue(viewModel.back())
        assertEquals(listOf(WelcomeKey), viewModel.backStack?.toList())
        assertFalse(viewModel.back())
    }

    /** AC-5 (spec 027): two taps before the next screen is drawn are one step, forward and back. */
    @Test
    fun aStepIsTakenOnce() = runTest(main.dispatcher) {
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(), FakeLinkedStore())
        runCurrent()
        viewModel.navigate(Navigate(PermissionsKey, replace = false))
        viewModel.navigate(Navigate(PermissionsKey, replace = false))
        viewModel.navigate(Navigate(LinkKey, replace = false))
        viewModel.navigate(Navigate(LinkKey, replace = false))
        assertEquals(listOf(WelcomeKey, PermissionsKey, LinkKey), viewModel.backStack?.toList())
        assertTrue(viewModel.backFrom(LinkKey))
        assertTrue(viewModel.backFrom(LinkKey))
        assertEquals(listOf(WelcomeKey, PermissionsKey), viewModel.backStack?.toList())
    }

    /** With nothing under it, Link's arrow leaves the app, as Android's Back does. */
    @Test
    fun theArrowOfTheOnlyScreenLeaves() = runTest(main.dispatcher) {
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(true), FakeLinkedStore())
        runCurrent()
        assertFalse(viewModel.backFrom(LinkKey))
        assertEquals(listOf(LinkKey), viewModel.backStack?.toList())
    }

    @Test
    fun openChatsReplacesTheStack() = runTest(main.dispatcher) {
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(true), FakeLinkedStore())
        runCurrent()
        viewModel.navigate(Navigate(SyncKey, replace = true))
        viewModel.navigate(Navigate(MainKey, replace = true))
        assertEquals(listOf(MainKey), viewModel.backStack?.toList())
    }

    @Test
    fun theLinkLostOnTheChatsOpensLink() = runTest(main.dispatcher) {
        val linked = FakeLinkedStore(true)
        val viewModel = OnboardingViewModel(FakeAcknowledgmentStore(true), linked)
        runCurrent()
        assertEquals(listOf(MainKey), viewModel.backStack?.toList())
        linked.linked.value = false
        runCurrent()
        assertEquals(listOf(LinkKey), viewModel.backStack?.toList())
    }
}

/** AC-14: the sync's figure and its end, and the number line. */
class SyncingViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeLinkRepository()
    private val entered = EnteredCountry().apply { code = "1" }

    @Test
    fun theFigureNeverGoesDownAndTheEndShows100() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        runCurrent()
        assertNull(viewModel.state.value.percent)
        repository.sync.value = SyncState(running = true)
        runCurrent()
        assertNull(viewModel.state.value.percent)
        repository.sync.value = SyncState(running = true, percent = 62)
        runCurrent()
        repository.sync.value = SyncState(running = true, percent = 40)
        runCurrent()
        assertEquals(62, viewModel.state.value.percent)
        repository.sync.value = SyncState(running = false, percent = 40)
        runCurrent()
        assertTrue(viewModel.state.value.finished)
        assertEquals(100, viewModel.state.value.percent)
    }

    /** AC-12 (spec 027): the end of a sync seen running is told once; nothing else is. */
    @Test
    fun theEndOfASyncIsToldOnce() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        var told = 0
        backgroundScope.launch { viewModel.completed.collect { told++ } }
        runCurrent()
        repeat(2) {
            repository.sync.value = SyncState(running = true, percent = 40)
            runCurrent()
            assertEquals(if (it == 0) 0 else 1, told)
            repository.sync.value = SyncState(running = false, percent = 40)
            runCurrent()
            assertEquals(1, told)
        }
    }

    @Test
    fun aSyncThatNeverRanIsNotTold() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        var told = 0
        backgroundScope.launch { viewModel.completed.collect { told++ } }
        advanceTimeBy(30_000)
        runCurrent()
        assertTrue("20 quiet seconds show it as done", viewModel.state.value.finished)
        assertEquals(0, told)
    }

    /** After 20 quiet seconds the card says it is done; a sync that starts after all and ends is told. */
    @Test
    fun aSyncThatStartsLateIsTold() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        var told = 0
        backgroundScope.launch { viewModel.completed.collect { told++ } }
        advanceTimeBy(30_000)
        repository.sync.value = SyncState(running = true, percent = 40)
        runCurrent()
        repository.sync.value = SyncState(running = false, percent = 40)
        runCurrent()
        assertEquals(1, told)
    }

    @Test
    fun aSyncThatEndedBeforeIsNotTold() = runTest(main.dispatcher) {
        repository.sync.value = SyncState(running = false, percent = 80)
        val viewModel = SyncingViewModel(repository, entered)
        var told = 0
        backgroundScope.launch { viewModel.completed.collect { told++ } }
        advanceTimeBy(30_000)
        assertEquals(0, told)
    }

    @Test
    fun afterOpenChatsNothingIsTold() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        var told = 0
        backgroundScope.launch { viewModel.completed.collect { told++ } }
        repository.sync.value = SyncState(running = true, percent = 40)
        runCurrent()
        viewModel.onOpenChats()
        repository.sync.value = SyncState(running = false, percent = 40)
        runCurrent()
        assertEquals(0, told)
    }

    @Test
    fun aFinishedSyncSeenFirstIsFinished() = runTest(main.dispatcher) {
        repository.sync.value = SyncState(running = false, percent = 80)
        val viewModel = SyncingViewModel(repository, entered)
        runCurrent()
        assertTrue(viewModel.state.value.finished)
    }

    @Test
    fun twentyQuietSecondsFinish() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        runCurrent()
        advanceTimeBy(19_000)
        assertFalse(viewModel.state.value.finished)
        advanceTimeBy(2_000)
        assertTrue(viewModel.state.value.finished)
    }

    @Test
    fun aRunningSyncIsNotEndedByTheQuietTimer() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        repository.sync.value = SyncState(running = true, percent = 30)
        runCurrent()
        advanceTimeBy(60_000)
        assertFalse(viewModel.state.value.finished)
    }

    @Test
    fun theNumberSetsTheEnteredCodeApart() = runTest(main.dispatcher) {
        val viewModel = SyncingViewModel(repository, entered)
        runCurrent()
        assertNull(viewModel.state.value.number)
        repository.ownNumber.value = "15550001111"
        runCurrent()
        assertEquals("+1 5550001111", viewModel.state.value.number)
    }
}
