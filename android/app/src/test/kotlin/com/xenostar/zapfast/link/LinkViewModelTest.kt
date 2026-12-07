package com.xenostar.zapfast.link

import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The pending button, the shown code and errors (spec 004, AC-11). */
@OptIn(ExperimentalCoroutinesApi::class)
class LinkViewModelTest {
    private class FakeLinks : LinkRepository {
        override val state = MutableStateFlow<CoreState>(CoreState.Running(LinkStatus.Unlinked()))
        override val errors = MutableSharedFlow<String>()
        val requested = mutableListOf<String>()

        override fun requestPairingCode(digits: String) {
            requested += digits
        }
    }

    private val links = FakeLinks()

    @Before
    fun mainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun aRequestIsPendingUntilTheCodeArrives() = runTest {
        val viewModel = LinkViewModel(links)
        viewModel.onNumberChanged("+1 555 000 1111")
        assertTrue(viewModel.uiState.value.canRequest)

        viewModel.onRequestCode()
        assertEquals(listOf("15550001111"), links.requested)
        assertTrue(viewModel.uiState.value.pending)
        assertFalse(viewModel.uiState.value.canRequest)

        links.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null)))
        assertFalse(viewModel.uiState.value.pending)
        assertEquals("ABCD1234", viewModel.uiState.value.code)
        assertEquals(StatusLine(R.string.status_not_linked), viewModel.uiState.value.status)
    }

    @Test
    fun anErrorEndsTheRequestAndIsShown() = runTest {
        val viewModel = LinkViewModel(links)
        viewModel.onNumberChanged("15550001111")
        viewModel.onRequestCode()
        links.errors.emit("Not connected to WhatsApp yet")
        assertFalse(viewModel.uiState.value.pending)
        assertEquals("Not connected to WhatsApp yet", viewModel.uiState.value.error)
    }

    @Test
    fun aLaterUnlinkedWithoutACodeKeepsTheShownCode() = runTest {
        val viewModel = LinkViewModel(links)
        links.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null)))
        links.state.value = CoreState.Running(LinkStatus.Unlinked())
        assertEquals("ABCD1234", viewModel.uiState.value.code)
    }

    @Test
    fun aNewRequestClearsTheOldCodeAndAFailureShowsNone() = runTest {
        val viewModel = LinkViewModel(links)
        links.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null)))
        viewModel.onNumberChanged("15550001111")

        viewModel.onRequestCode()
        assertNull(viewModel.uiState.value.code)
        links.errors.emit("Could not link by phone number: bad-request")
        assertNull(viewModel.uiState.value.code)
        assertFalse(viewModel.uiState.value.pending)

        viewModel.onRequestCode()
        links.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("EFGH5678", null)))
        assertEquals("EFGH5678", viewModel.uiState.value.code)
        assertFalse(viewModel.uiState.value.pending)
    }

    @Test
    fun tooFewDigitsSendNothing() = runTest {
        val viewModel = LinkViewModel(links)
        viewModel.onNumberChanged("1234567")
        viewModel.onRequestCode()
        assertTrue(links.requested.isEmpty())
        assertNull(viewModel.uiState.value.error)
    }
}
