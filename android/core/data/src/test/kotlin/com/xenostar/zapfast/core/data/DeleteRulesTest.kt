package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.Writable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-10 (spec 022): when a delete for everyone is offered. */
class DeleteRulesTest {
    private val now = 10 * REVOKE_WINDOW_MS
    private val own = Deletable(fromMe = true, settled = true, timeMs = now - 1_000)

    @Test
    fun ownRecentMessagesOnly() {
        assertTrue(forEveryone(listOf(own, own), Writable.Yes, now))
        assertFalse(forEveryone(listOf(own, own.copy(fromMe = false)), Writable.Yes, now))
        assertFalse(forEveryone(listOf(own.copy(settled = false)), Writable.Yes, now))
        assertFalse(forEveryone(emptyList(), Writable.Yes, now))
    }

    @Test
    fun twoDaysToTheMillisecond() {
        assertTrue(forEveryone(listOf(own.copy(timeMs = now - REVOKE_WINDOW_MS + 1)), Writable.Yes, now))
        assertFalse(forEveryone(listOf(own.copy(timeMs = now - REVOKE_WINDOW_MS)), Writable.Yes, now))
    }

    @Test
    fun notWhereTheOwnerCannotWrite() {
        for (writable in Writable.entries - Writable.Yes) {
            assertFalse("$writable", forEveryone(listOf(own), writable, now))
        }
    }
}
