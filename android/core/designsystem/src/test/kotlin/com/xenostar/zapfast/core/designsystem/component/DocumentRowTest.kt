package com.xenostar.zapfast.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 019, "Documents": a long name loses its middle, never its extension or the last characters before it. */
class DocumentRowTest {
    @Test
    fun aNameThatFitsIsKept() {
        assertEquals("Trail map.pdf", middleCut("Trail map.pdf") { true })
    }

    @Test
    fun aLongNameKeepsItsEnd() {
        val name = "Eagle Ridge trail conditions and parking for the weekend.pdf"
        val shown = middleCut(name) { it.length <= 30 }
        assertTrue(shown, shown.length <= 30)
        assertTrue(shown, shown.endsWith("weekend.pdf"))
        assertTrue(shown, shown.startsWith("Eagle"))
        assertTrue(shown, "…" in shown)
    }

    @Test
    fun graphemesAreNotSplit() {
        val name = "👩‍👩‍👧‍👦👩‍👩‍👧‍👦👩‍👩‍👧‍👦👩‍👩‍👧‍👦 family photos from the trip.zip"
        val shown = middleCut(name) { it.length <= 40 }
        assertTrue(shown, shown.endsWith("the trip.zip"))
        // The family emoji is one grapheme of eleven chars: it stays whole or goes whole.
        val families = shown.substringBefore("…")
        assertEquals(0, families.length % "👩‍👩‍👧‍👦".length)
    }

    @Test
    fun nothingLeftToCutGivesTheShortest() {
        val shown = middleCut("abcdefghijklmnop.txt") { false }
        assertEquals("…ijklmnop.txt", shown)
    }
}
