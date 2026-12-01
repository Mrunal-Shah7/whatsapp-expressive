package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

class LinkRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val repository = DefaultLinkRepository(bridge)

    @Test
    fun startGoesToTheBridgeAndTheStateFollowsIt() {
        repository.start()
        assertEquals(1, bridge.starts)
        assertEquals(CoreState.Starting, repository.state.value)
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked(pairCode = null))
        assertEquals(CoreState.Running(LinkStatus.Unlinked(null)), repository.state.value)
    }

    @Test
    fun theLatestStateIsThereForALateReader() {
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked("ABCD1234"))
        assertEquals(CoreState.Running(LinkStatus.Unlinked("ABCD1234")), repository.state.value)
    }

    @Test
    fun aPairingRequestSendsTheDigits() {
        repository.requestPairingCode("15550001111")
        assertEquals(listOf<FfiCommand>(FfiCommand.PairWithPhone("15550001111")), bridge.sent)
    }

    @Test
    fun errorsReachTheReader() = runTest(UnconfinedTestDispatcher()) {
        var received: String? = null
        val job = launch { received = repository.errors.first() }
        bridge.errors.emit("Not connected to WhatsApp yet")
        job.join()
        assertEquals("Not connected to WhatsApp yet", received)
    }
}
