package com.xenostar.zapfast.feature.onboarding.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The number field keeps digits only, 8 to 15 in all (spec 004 AC-11; spec 007 AC-7). */
class PhoneNumberTest {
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
        assertFalse(canRequest("1234567890123456", pending = false))
        assertFalse(canRequest("12345678", pending = true))
        assertFalse(canRequest("", pending = false))
    }

    @Test
    fun theCountryCodeCountsTowardsTheLength() {
        assertFalse(canRequest(fullNumber("91", "12345"), pending = false))
        assertTrue(canRequest(fullNumber("91", "123456"), pending = false))
        assertTrue(canRequest(fullNumber("1", "55500011112345"), pending = false))
        assertFalse(canRequest(fullNumber("1", "555000111123456"), pending = false))
    }

    @Test
    fun oneLeadingZeroIsDropped() {
        assertEquals("447700900123", fullNumber("44", "07700900123"))
        assertEquals("4407700900123", fullNumber("44", "007700900123"))
        assertEquals("15550001111", fullNumber("1", "5550001111"))
    }

    @Test
    fun anOtherCodeKeepsThreeDigits() {
        assertEquals("123", otherCode("1234"))
        assertEquals("44", otherCode("+44"))
    }

    @Test
    fun theListStartsWithIndiaAndEndsWithOther() {
        assertEquals("91", COUNTRIES.first().code)
        assertEquals(OTHER_COUNTRY, COUNTRIES.last())
        assertEquals(listOf("91", "1", "44", "971", "61", "65", "49", ""), COUNTRIES.map { it.code })
    }
}
