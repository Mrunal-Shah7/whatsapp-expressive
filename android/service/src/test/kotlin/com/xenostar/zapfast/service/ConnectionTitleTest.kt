package com.xenostar.zapfast.service

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** The title table, first match wins (spec 006 AC-4). */
class ConnectionTitleTest {
    private fun running(link: LinkStatus) = CoreState.Running(link)

    @Test
    fun eachRowWithAUsableNetwork() {
        assertEquals(ConnectionTitle.CantConnect, connectionTitle(CoreState.Failed("no library"), true))
        assertEquals(ConnectionTitle.CantConnect, connectionTitle(running(LinkStatus.Failed("ban")), true))
        assertEquals(ConnectionTitle.LoggedOut, connectionTitle(running(LinkStatus.LoggedOut), true))
        assertEquals(ConnectionTitle.Connected, connectionTitle(running(LinkStatus.Connected), true))
        assertEquals(ConnectionTitle.NotLinked, connectionTitle(running(LinkStatus.Unlinked(null)), true))
        assertEquals(ConnectionTitle.Connecting, connectionTitle(CoreState.Stopped, true))
        assertEquals(ConnectionTitle.Connecting, connectionTitle(CoreState.Starting, true))
        assertEquals(ConnectionTitle.Connecting, connectionTitle(running(LinkStatus.Starting), true))
        assertEquals(ConnectionTitle.Connecting, connectionTitle(running(LinkStatus.Connecting), true))
        assertEquals(ConnectionTitle.Connecting, connectionTitle(running(LinkStatus.Disconnected("eof")), true))
    }

    @Test
    fun withoutAUsableNetworkOnlyTheFirstThreeRowsWin() {
        assertEquals(ConnectionTitle.CantConnect, connectionTitle(running(LinkStatus.Failed("ban")), false))
        assertEquals(ConnectionTitle.LoggedOut, connectionTitle(running(LinkStatus.LoggedOut), false))
        assertEquals(ConnectionTitle.Connected, connectionTitle(running(LinkStatus.Connected), false))
        assertEquals(
            ConnectionTitle.WaitingForNetwork,
            connectionTitle(running(LinkStatus.Unlinked("CODE1234")), false)
        )
        assertEquals(ConnectionTitle.WaitingForNetwork, connectionTitle(running(LinkStatus.Connecting), false))
        assertEquals(ConnectionTitle.WaitingForNetwork, connectionTitle(CoreState.Starting, false))
    }
}
