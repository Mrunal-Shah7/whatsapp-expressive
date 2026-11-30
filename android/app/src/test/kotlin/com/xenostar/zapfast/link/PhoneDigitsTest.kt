package com.xenostar.zapfast.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The number field keeps digits only, 8 to 15 (spec 004, AC-11). */
class PhoneDigitsTest {
    @Test
    fun everythingButDigitsIsDropped() {
        assertEquals("15550001111", phoneDigits("+1 555-000 1111"))
        assertEquals("15550001111", phoneDigits("1a5b5c5d0e0f0g1h1i1j1"))
        assertEquals("", phoneDigits("+ - ()"))
    }

    @Test
    fun atMostFifteenDigitsAreKept() {
        assertEquals("123456789012345", phoneDigits("12345678901234567890"))
    }

    @Test
    fun aRequestNeedsEightToFifteenDigitsAndNoneOtherPending() {
        assertFalse(canRequest("1234567", pending = false))
        assertTrue(canRequest("12345678", pending = false))
        assertTrue(canRequest("123456789012345", pending = false))
        assertFalse(canRequest("12345678", pending = true))
        assertFalse(canRequest("", pending = false))
    }
}
