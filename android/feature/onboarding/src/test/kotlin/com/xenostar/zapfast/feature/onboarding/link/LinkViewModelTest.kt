package com.xenostar.zapfast.feature.onboarding.link

import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.feature.onboarding.MainKey
import com.xenostar.zapfast.feature.onboarding.Navigate
import com.xenostar.zapfast.feature.onboarding.SyncKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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

/** AC-6, AC-8, AC-10, AC-12, AC-13, AC-16 (spec 007) on a fake core with virtual time. Fake numbers only. */
class LinkViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeLinkRepository()
    private val entered = EnteredCountry()
    private val created = mutableListOf<LinkViewModel>()

    /**
     * `runTest` drains every timer on its scheduler when the body ends, and the countdown ticks for as long as a code
     * or QR shows, so each test cancels its view models' scope before it ends, or it never would.
     */
    private fun linkTest(body: suspend TestScope.() -> Unit) = runTest(main.dispatcher) {
        try {
            body()
        } finally {
            created.forEach { it.viewModelScope.cancel() }
        }
    }

    private fun unlinked(
        qr: String? = "qr-1",
        code: String? = null,
        codeSecs: Int? = null,
        refresh: CodeRefresh? = null
    ) = CoreState.Running(
        LinkStatus.Unlinked(
            qr = qr?.let { PairingQr(it, 20.seconds) },
            code = code?.let { PairingCode(it, codeSecs?.seconds) },
            refresh = refresh
        )
    )

    private fun TestScope.ready(): LinkViewModel {
        val viewModel = LinkViewModel(repository, entered).also(created::add)
        repository.state.value = unlinked()
        runCurrent()
        viewModel.onCountry(COUNTRIES[1])
        viewModel.onNumber("5550001111")
        return viewModel
    }

    private fun TestScope.codeArrives(viewModel: LinkViewModel, code: String, secs: Int? = 180) {
        repository.state.value = unlinked(code = code, codeSecs = secs)
        runCurrent()
        assertEquals(code, viewModel.state.value.code?.text)
    }

    @Test
    fun aRequestSendsTheFullNumberAndShowsAsking() = linkTest {
        val viewModel = ready()
        assertTrue(viewModel.state.value.canGetCode)
        viewModel.onGetCode()
        assertEquals(listOf("15550001111"), repository.requested)
        assertTrue(viewModel.state.value.pending)
        assertEquals(LinkStatusLine.Asking, viewModel.state.value.status)
        assertEquals("1", entered.code)
    }

    @Test
    fun countdownRenewsTheSameNumberThreeTimes() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        for ((i, next) in listOf("BBBB2222", "CCCC3333", "DDDD4444").withIndex()) {
            advanceTimeBy(180_001)
            assertEquals(i + 2, repository.requested.size)
            codeArrives(viewModel, next)
        }
        advanceTimeBy(180_001)
        assertEquals(4, repository.requested.size)
        assertTrue(viewModel.state.value.codeExpired)
        assertNull(viewModel.state.value.code)
        viewModel.onGetCode()
        assertEquals(5, repository.requested.size)
    }

    @Test
    fun theCountdownUsesTheLifetime() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111", secs = null)
        assertEquals(180, viewModel.state.value.code?.secondsLeft)
        advanceTimeBy(10_001)
        repository.state.value = unlinked(code = "AAAA1111", codeSecs = 60)
        runCurrent()
        assertEquals(50, viewModel.state.value.code?.secondsLeft)
    }

    @Test
    fun aByHandRefreshExpiresAtOnce() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        repository.state.value = unlinked(code = null, refresh = CodeRefresh.ByHand)
        runCurrent()
        assertTrue(viewModel.state.value.codeExpired)
        assertEquals(1, repository.requested.size)
    }

    @Test
    fun refreshDropIsNotASessionEnd() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        repository.state.value = unlinked(code = null, refresh = CodeRefresh.Automatic)
        runCurrent()
        assertEquals(2, repository.requested.size)
        assertTrue(viewModel.state.value.pending)
    }

    @Test
    fun ownRequestDropIsNotASessionEnd() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        viewModel.onGetCode()
        repository.state.value = unlinked(code = null)
        runCurrent()
        assertTrue(viewModel.state.value.pending)
        assertFalse(viewModel.state.value.codeExpired)
    }

    @Test
    fun aRenewalDueBehindAFailedRequestIsNotSent() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111", secs = 5)
        viewModel.onGetCode()
        advanceTimeBy(5_001)
        assertEquals(2, repository.requested.size)
        repository.errors.emit("Could not link by phone number: Synthetic refusal")
        runCurrent()
        assertEquals(2, repository.requested.size)
    }

    @Test
    fun errorsShowOnlyWhilePendingWithoutThePrefix() = linkTest {
        val viewModel = ready()
        repository.errors.emit("Not connected to WhatsApp yet")
        runCurrent()
        assertNull(viewModel.state.value.error)
        viewModel.onGetCode()
        repository.errors.emit("Could not link by phone number: Synthetic refusal")
        runCurrent()
        assertEquals("Synthetic refusal", viewModel.state.value.error)
        assertFalse(viewModel.state.value.pending)
        viewModel.onNumber("5550001112")
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun preLinkLossOffersNoRequest() = linkTest {
        val viewModel = ready()
        repository.state.value = CoreState.Running(LinkStatus.Connecting)
        repository.usableNetwork.value = false
        runCurrent()
        assertFalse(viewModel.state.value.canGetCode)
        assertEquals(LinkStatusLine.NoNetwork, viewModel.state.value.status)
        repository.state.value = unlinked(qr = "qr-2")
        runCurrent()
        assertTrue(viewModel.state.value.canGetCode)
        assertEquals(LinkStatusLine.Waiting, viewModel.state.value.status)
    }

    @Test
    fun qrRotatesAndCountsDown() = linkTest {
        val viewModel = ready()
        assertEquals(20, viewModel.state.value.qr?.secondsLeft)
        advanceTimeBy(5_001)
        assertEquals(15, viewModel.state.value.qr?.secondsLeft)
        repository.state.value = unlinked(qr = "qr-2")
        runCurrent()
        assertEquals("qr-2", viewModel.state.value.qr?.payload)
        assertEquals(20, viewModel.state.value.qr?.secondsLeft)
    }

    @Test
    fun spentQrShowsTheStatus() = linkTest {
        val viewModel = ready()
        viewModel.onTab(LinkTab.Qr)
        assertTrue(viewModel.state.value.qrShown)
        repository.state.value = unlinked(qr = null)
        runCurrent()
        assertFalse(viewModel.state.value.qrShown)
        assertEquals(LinkStatusLine.Connecting, viewModel.state.value.status)
    }

    @Test
    fun tabSwitchKeepsTheCode() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        viewModel.onTab(LinkTab.Qr)
        viewModel.onTab(LinkTab.Code)
        assertEquals("AAAA1111", viewModel.state.value.code?.text)
    }

    @Test
    fun connectedMovesToSyncing() = linkTest {
        val viewModel = ready()
        repository.state.value = CoreState.Running(LinkStatus.Connected)
        runCurrent()
        assertEquals(LinkStatusLine.Linked, viewModel.state.value.status)
        assertEquals(Navigate(SyncKey, replace = true), viewModel.effects.first())
    }

    @Test
    fun firstSeenConnectedGoesToTheChats() = linkTest {
        repository.state.value = CoreState.Running(LinkStatus.Connected)
        val viewModel = LinkViewModel(repository, entered).also(created::add)
        runCurrent()
        assertEquals(Navigate(MainKey, replace = true), viewModel.effects.first())
    }

    @Test
    fun textFormsHideTheNumberAndTheCode() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        val printed = viewModel.state.value.toString()
        assertFalse(printed, printed.contains("5550001111"))
        assertFalse(printed, printed.contains("AAAA1111"))
        assertFalse(printed, printed.contains("qr-1"))
    }

    @Test
    fun aChangedNumberDropsTheCodeAndRenewsNothingForIt() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        viewModel.onNumber("5550001112")
        assertNull(viewModel.state.value.code)
        assertTrue(viewModel.state.value.canGetCode)
        advanceTimeBy(200_000)
        assertEquals(1, repository.requested.size)
        repository.state.value = unlinked(qr = "qr-2", code = "AAAA1111", codeSecs = 180)
        runCurrent()
        assertNull(viewModel.state.value.code)
        viewModel.onGetCode()
        assertEquals("15550001112", repository.requested.last())
    }

    /** TR-069: the answer for the old number is not shown, and "Get code" works again for the new one. */
    @Test
    fun aNumberChangedDuringARequestCanBeAskedFor() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        viewModel.onNumber("5550001112")
        // Not before the answer: a code that comes now is still the old number's.
        assertFalse(viewModel.state.value.canGetCode)
        repository.state.value = unlinked(code = "AAAA1111", codeSecs = 180)
        runCurrent()
        assertNull(viewModel.state.value.code)
        assertFalse(viewModel.state.value.pending)
        assertEquals(LinkStatusLine.Waiting, viewModel.state.value.status)
        assertTrue(viewModel.state.value.canGetCode)
        viewModel.onGetCode()
        assertEquals("15550001112", repository.requested.last())
        // The core reports each code twice; the second report may come after the new request, which still runs.
        repository.state.value = unlinked(qr = "qr-2", code = "AAAA1111", codeSecs = 180)
        runCurrent()
        assertTrue(viewModel.state.value.pending)
        // Then it clears the old code, until the new one is there.
        repository.state.value = unlinked(qr = "qr-2")
        runCurrent()
        assertTrue(viewModel.state.value.pending)
        repository.state.value = unlinked(qr = "qr-2", code = "BBBB2222", codeSecs = 180)
        runCurrent()
        assertEquals("BBBB2222", viewModel.state.value.code?.text)
    }

    @Test
    fun aCodeAskedForBeforeThisScreenIsNotShown() = linkTest {
        repository.state.value = unlinked(code = "AAAA1111", codeSecs = 180)
        val viewModel = LinkViewModel(repository, entered).also(created::add)
        runCurrent()
        assertNull(viewModel.state.value.code)
        advanceTimeBy(200_000)
        assertTrue(repository.requested.isEmpty())
    }

    @Test
    fun anExpiredCodeNeverComesBack() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        for (next in listOf("BBBB2222", "CCCC3333", "DDDD4444")) {
            advanceTimeBy(180_001)
            codeArrives(viewModel, next)
        }
        advanceTimeBy(180_001)
        assertTrue(viewModel.state.value.codeExpired)
        repository.state.value = unlinked(qr = "qr-2", code = "DDDD4444", codeSecs = 180)
        runCurrent()
        assertNull(viewModel.state.value.code)
        assertTrue(viewModel.state.value.codeExpired)
    }

    @Test
    fun aShorterLifetimeArrivingLateStillRenews() = linkTest {
        val viewModel = ready()
        viewModel.onGetCode()
        codeArrives(viewModel, "AAAA1111")
        advanceTimeBy(10_001)
        repository.state.value = unlinked(code = "AAAA1111", codeSecs = 5)
        runCurrent()
        advanceTimeBy(1_001)
        assertEquals(2, repository.requested.size)
    }
}
