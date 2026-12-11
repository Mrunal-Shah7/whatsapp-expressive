package com.xenostar.zapfast

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-1 (spec 007): nothing reaches WhatsApp before the acknowledgment, unless the install is already linked. */
class StartPolicyTest {
    @Test
    fun aFreshInstallStartsNothing() = assertFalse(shouldStartService(acknowledged = false, linked = false))

    @Test
    fun theAcknowledgmentStartsTheService() = assertTrue(shouldStartService(acknowledged = true, linked = false))

    @Test
    fun aLinkedInstallStartsWithoutAnAcknowledgment() =
        assertTrue(shouldStartService(acknowledged = false, linked = true))

    @Test
    fun bothStart() = assertTrue(shouldStartService(acknowledged = true, linked = true))
}
