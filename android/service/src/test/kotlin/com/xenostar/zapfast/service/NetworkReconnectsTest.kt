package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The network rule (spec 006 AC-6, AC-7). */
class NetworkReconnectsTest {
    private val wifi = NetworkSnapshot(usable = true, handle = 1)
    private val data = NetworkSnapshot(usable = true, handle = 2)
    private val none = NetworkSnapshot(usable = false, handle = null)
    private val unvalidatedWifi = NetworkSnapshot(usable = false, handle = 1)

    private suspend fun reasons(vararg snapshots: NetworkSnapshot) = networkReconnects(flowOf(*snapshots)).toList()

    @Test
    fun theNetworkPresentAtStartAsksForNothing() = runTest {
        assertEquals(emptyList<String>(), reasons(wifi))
        assertEquals(emptyList<String>(), reasons(wifi, wifi))
    }

    @Test
    fun nothingWithoutAUsableNetwork() = runTest {
        assertEquals(emptyList<String>(), reasons(none, none, unvalidatedWifi))
    }

    @Test
    fun aUsableNetworkAfterNoneAppears() = runTest {
        assertEquals(listOf(NETWORK_APPEARED), reasons(none, wifi))
        assertEquals(listOf(NETWORK_APPEARED), reasons(unvalidatedWifi, wifi))
    }

    @Test
    fun aSwitchIsAChange() = runTest {
        assertEquals(listOf(NETWORK_CHANGED, NETWORK_CHANGED), reasons(wifi, data, wifi))
    }

    @Test
    fun aFlapReconnectsEachTimeTheNetworkComesBack() = runTest {
        assertEquals(listOf(NETWORK_APPEARED, NETWORK_APPEARED), reasons(wifi, none, wifi, none, wifi))
    }

    @Test
    fun theSameNetworkChangingDetailsAsksForNothing() = runTest {
        assertEquals(emptyList<String>(), reasons(wifi, wifi.copy(), wifi))
    }

    @Test
    fun onlyARunningCoreWithALiveLinkAcceptsAReconnect() {
        assertTrue(CoreState.Running(LinkStatus.Connecting).acceptsReconnect())
        assertTrue(CoreState.Running(LinkStatus.Connected).acceptsReconnect())
        assertTrue(CoreState.Running(LinkStatus.Disconnected("eof")).acceptsReconnect())
        assertTrue(CoreState.Running(LinkStatus.Unlinked()).acceptsReconnect())
        assertFalse(CoreState.Running(LinkStatus.Starting).acceptsReconnect())
        assertFalse(CoreState.Running(LinkStatus.LoggedOut).acceptsReconnect())
        assertFalse(CoreState.Running(LinkStatus.Failed("ban")).acceptsReconnect())
        assertFalse(CoreState.Stopped.acceptsReconnect())
        assertFalse(CoreState.Starting.acceptsReconnect())
        assertFalse(CoreState.Failed("no library").acceptsReconnect())
    }
}
