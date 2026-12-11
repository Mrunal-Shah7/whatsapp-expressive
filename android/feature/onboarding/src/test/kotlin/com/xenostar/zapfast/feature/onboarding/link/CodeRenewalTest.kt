package com.xenostar.zapfast.feature.onboarding.link

import com.xenostar.zapfast.core.model.CodeRefresh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-8 (spec 007): plan 007's renewal table, row by row. */
class CodeRenewalTest {
    private val renewal = CodeRenewal()

    @Test
    fun threeAutomaticRenewalsThenExpired() {
        assertTrue(renewal.ownRequest())
        repeat(3) {
            renewal.codeShown()
            assertTrue(renewal.countdownEnded(ready = true))
        }
        assertEquals(3, renewal.autoCount)
        renewal.codeShown()
        assertFalse(renewal.countdownEnded(ready = true))
        assertTrue(renewal.expired)
    }

    @Test
    fun anAutomaticRefreshCountsLikeACountdown() {
        renewal.ownRequest()
        assertTrue(renewal.refresh(CodeRefresh.Automatic, ready = true))
        assertTrue(renewal.countdownEnded(ready = true))
        assertTrue(renewal.refresh(CodeRefresh.Automatic, ready = true))
        assertFalse(renewal.refresh(CodeRefresh.Automatic, ready = true))
        assertTrue(renewal.expired)
    }

    @Test
    fun anOwnRequestResetsTheCount() {
        renewal.ownRequest()
        repeat(4) { renewal.countdownEnded(ready = true) }
        assertTrue(renewal.expired)
        assertTrue(renewal.ownRequest())
        assertEquals(0, renewal.autoCount)
        assertFalse(renewal.expired)
        assertTrue(renewal.countdownEnded(ready = true))
    }

    @Test
    fun aNumberChangeResetsTheCount() {
        renewal.ownRequest()
        renewal.countdownEnded(ready = true)
        renewal.countdownEnded(ready = false)
        renewal.numberChanged()
        assertEquals(0, renewal.autoCount)
        assertFalse(renewal.due)
        assertFalse(renewal.expired)
    }

    @Test
    fun aByHandRefreshExpiresAtOnce() {
        renewal.ownRequest()
        assertFalse(renewal.refresh(CodeRefresh.ByHand, ready = true))
        assertTrue(renewal.expired)
        assertEquals(0, renewal.autoCount)
    }

    @Test
    fun aRenewalDueWhileNotReadyWaits() {
        renewal.ownRequest()
        assertFalse(renewal.countdownEnded(ready = false))
        assertTrue(renewal.due)
        assertEquals(0, renewal.autoCount)
        assertTrue(renewal.becameReady())
        assertEquals(1, renewal.autoCount)
        assertFalse(renewal.becameReady())
    }

    @Test
    fun aDroppedCodeCancelsWhatWaits() {
        renewal.ownRequest()
        renewal.countdownEnded(ready = false)
        renewal.codeDropped()
        assertFalse(renewal.due)
        assertFalse(renewal.becameReady())
        assertFalse(renewal.expired)
    }

    @Test
    fun aShownCodeClearsExpiredAndDue() {
        renewal.ownRequest()
        renewal.refresh(CodeRefresh.ByHand, ready = true)
        renewal.codeShown()
        assertFalse(renewal.expired)
    }
}
