package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import org.junit.Assert.assertEquals
import org.junit.Test

/** The title table, first match wins (spec 006 AC-4). */
class ConnectionStatusTest {
    private fun running(link: LinkStatus) = CoreState.Running(link)

    @Test
    fun eachRowWithAUsableNetwork() {
        assertEquals(ConnectionStatus.CantConnect, connectionStatus(CoreState.Failed("no library"), true))
        assertEquals(ConnectionStatus.CantConnect, connectionStatus(running(LinkStatus.Failed("ban")), true))
        assertEquals(ConnectionStatus.LoggedOut, connectionStatus(running(LinkStatus.LoggedOut), true))
        assertEquals(ConnectionStatus.Connected, connectionStatus(running(LinkStatus.Connected), true))
        assertEquals(ConnectionStatus.NotLinked, connectionStatus(running(LinkStatus.Unlinked()), true))
        assertEquals(ConnectionStatus.Connecting, connectionStatus(CoreState.Stopped, true))
        assertEquals(ConnectionStatus.Connecting, connectionStatus(CoreState.Starting, true))
        assertEquals(ConnectionStatus.Connecting, connectionStatus(running(LinkStatus.Starting), true))
        assertEquals(ConnectionStatus.Connecting, connectionStatus(running(LinkStatus.Connecting), true))
        assertEquals(ConnectionStatus.Connecting, connectionStatus(running(LinkStatus.Disconnected("eof")), true))
    }

    @Test
    fun withoutAUsableNetworkOnlyTheFirstThreeRowsWin() {
        assertEquals(ConnectionStatus.CantConnect, connectionStatus(running(LinkStatus.Failed("ban")), false))
        assertEquals(ConnectionStatus.LoggedOut, connectionStatus(running(LinkStatus.LoggedOut), false))
        assertEquals(ConnectionStatus.Connected, connectionStatus(running(LinkStatus.Connected), false))
        assertEquals(
            ConnectionStatus.WaitingForNetwork,
            connectionStatus(running(LinkStatus.Unlinked(code = PairingCode("CODE1234", null))), false)
        )
        assertEquals(ConnectionStatus.WaitingForNetwork, connectionStatus(running(LinkStatus.Connecting), false))
        assertEquals(ConnectionStatus.WaitingForNetwork, connectionStatus(CoreState.Starting, false))
    }
}
