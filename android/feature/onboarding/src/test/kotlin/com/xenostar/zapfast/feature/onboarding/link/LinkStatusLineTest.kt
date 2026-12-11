package com.xenostar.zapfast.feature.onboarding.link

import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-6 (spec 007): each row of the live-status table, and the network only explaining row 4. */
class LinkStatusLineTest {
    private fun running(link: LinkStatus) = CoreState.Running(link)

    private val withQr = running(LinkStatus.Unlinked(qr = PairingQr("qr", null)))
    private val withCode = running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null)))
    private val nothingShown = running(LinkStatus.Unlinked())

    private fun line(state: CoreState, usable: Boolean = true, pending: Boolean = false) =
        linkStatusLine(state, usable, pending)

    @Test
    fun rowOneFailures() {
        assertEquals(LinkStatusLine.CantConnect, line(CoreState.Failed("no library")))
        assertEquals(LinkStatusLine.CantConnect, line(running(LinkStatus.Failed("banned")), usable = false))
        assertEquals("no library", failureReason(CoreState.Failed("no library")))
        assertEquals("banned", failureReason(running(LinkStatus.Failed("banned"))))
        assertNull(failureReason(withQr))
    }

    @Test
    fun rowTwoStarting() {
        assertEquals(LinkStatusLine.Starting, line(CoreState.Stopped))
        assertEquals(LinkStatusLine.Starting, line(CoreState.Starting, usable = false))
        assertEquals(LinkStatusLine.Starting, line(running(LinkStatus.Starting)))
    }

    @Test
    fun rowThreeWaitingEvenWithoutAUsableNetwork() {
        assertEquals(LinkStatusLine.Waiting, line(withQr))
        assertEquals(LinkStatusLine.Waiting, line(withQr, usable = false))
        assertEquals(LinkStatusLine.Waiting, line(withCode))
        assertEquals(LinkStatusLine.Asking, line(withQr, pending = true))
        assertEquals(LinkStatusLine.Asking, line(withQr, usable = false, pending = true))
    }

    @Test
    fun rowFourConnectingOrNoNetwork() {
        for (state in listOf(
            nothingShown,
            running(LinkStatus.Connecting),
            running(LinkStatus.Disconnected("eof")),
            running(LinkStatus.LoggedOut)
        )) {
            assertEquals(LinkStatusLine.Connecting, line(state))
            assertEquals(LinkStatusLine.NoNetwork, line(state, usable = false))
            assertEquals(LinkStatusLine.Connecting, line(state, pending = true))
        }
    }

    @Test
    fun rowFiveLinked() {
        assertEquals(LinkStatusLine.Linked, line(running(LinkStatus.Connected)))
        assertEquals(LinkStatusLine.Linked, line(running(LinkStatus.Connected), usable = false))
    }

    @Test
    fun aRequestIsOfferedOnlyWithAQrOrACode() {
        assertTrue(requestOffered(withQr))
        assertTrue(requestOffered(withCode))
        assertFalse(requestOffered(nothingShown))
        assertFalse(requestOffered(running(LinkStatus.Connecting)))
        assertFalse(requestOffered(CoreState.Starting))
        assertFalse(requestOffered(running(LinkStatus.Connected)))
    }

    @Test
    fun indicators() {
        assertEquals(Indicator.ErrorIcon, LinkStatusLine.CantConnect.indicator)
        assertEquals(Indicator.NoNetworkIcon, LinkStatusLine.NoNetwork.indicator)
        assertEquals(Indicator.Done, LinkStatusLine.Linked.indicator)
        assertEquals(Indicator.Loading, LinkStatusLine.Waiting.indicator)
    }
}
