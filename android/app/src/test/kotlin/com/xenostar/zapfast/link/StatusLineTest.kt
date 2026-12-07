package com.xenostar.zapfast.link

import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import org.junit.Assert.assertEquals
import org.junit.Test

/** The status line follows spec 004's table (AC-11). */
class StatusLineTest {
    @Test
    fun everyStateHasItsLine() {
        val cases =
            listOf(
                CoreState.Stopped to StatusLine(R.string.status_not_started),
                CoreState.Starting to StatusLine(R.string.status_starting),
                CoreState.Running(LinkStatus.Starting) to StatusLine(R.string.status_starting),
                CoreState.Running(LinkStatus.Unlinked()) to StatusLine(R.string.status_not_linked),
                CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null))) to StatusLine(R.string.status_not_linked),
                CoreState.Running(LinkStatus.Connecting) to StatusLine(R.string.status_connecting),
                CoreState.Running(LinkStatus.Connected) to StatusLine(R.string.status_connected),
                CoreState.Running(LinkStatus.Disconnected("socket closed")) to
                    StatusLine(R.string.status_disconnected, "socket closed"),
                CoreState.Running(LinkStatus.LoggedOut) to StatusLine(R.string.status_logged_out),
                CoreState.Running(LinkStatus.Failed("no store")) to StatusLine(R.string.status_failed, "no store"),
                CoreState.Failed("Could not start the core: boom") to
                    StatusLine(R.string.status_failed, "Could not start the core: boom")
            )
        for ((state, line) in cases) assertEquals(state.toString(), line, statusLine(state))
    }
}
