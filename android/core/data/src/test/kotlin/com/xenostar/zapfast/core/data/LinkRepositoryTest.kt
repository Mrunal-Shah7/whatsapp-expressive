package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

class LinkRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val monitor = FakeNetworkMonitor()
    private val repository = DefaultLinkRepository(bridge, monitor, CoroutineScope(UnconfinedTestDispatcher()))

    @Test
    fun theStateFollowsTheBridge() {
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked())
        assertEquals(CoreState.Running(LinkStatus.Unlinked()), repository.state.value)
    }

    @Test
    fun theLatestStateIsThereForALateReader() {
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        bridge.state.value = CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null)))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null))),
            repository.state.value
        )
    }

    @Test
    fun aPairingRequestSendsTheDigits() {
        repository.requestPairingCode("15550001111")
        assertEquals(listOf<FfiCommand>(FfiCommand.PairWithPhone("15550001111")), bridge.sent)
    }

    @Test
    fun syncAndTheNumberFollowTheBridge() {
        bridge.sync.value = SyncState(running = true, percent = 40)
        bridge.ownNumber.value = "15550001111"
        assertEquals(SyncState(running = true, percent = 40), repository.sync.value)
        assertEquals("15550001111", repository.ownNumber.value)
    }

    @Test
    fun theNetworkStartsWithTheSnapshotThenFollowsTheMonitor() = runTest(UnconfinedTestDispatcher()) {
        monitor.snapshot.value = NetworkSnapshot(usable = false, handle = null)
        val offline = DefaultLinkRepository(bridge, monitor, backgroundScope)
        assertEquals(false, offline.usableNetwork.value)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { offline.usableNetwork.collect { seen += it } }
        monitor.snapshot.value = NetworkSnapshot(usable = true, handle = 1)
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun errorsReachTheReader() = runTest(UnconfinedTestDispatcher()) {
        var received: String? = null
        val job = launch { received = repository.errors.first() }
        bridge.errors.emit("Not connected to WhatsApp yet")
        job.join()
        assertEquals("Not connected to WhatsApp yet", received)
    }

    private class FakeNetworkMonitor : NetworkMonitor {
        val snapshot = MutableStateFlow(NetworkSnapshot(usable = true, handle = 1))
        override val network = snapshot

        override fun currentSnapshot(): NetworkSnapshot = snapshot.value
    }
}
