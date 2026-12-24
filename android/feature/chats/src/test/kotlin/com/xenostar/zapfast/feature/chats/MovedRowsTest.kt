package com.xenostar.zapfast.feature.chats

import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-3 and AC-5 (spec 026): which chats changed their own place, and which only made room. */
class MovedRowsTest {
    private fun moved(before: String, after: String) =
        movedRows(before.map { "$it" }, after.map { "$it" }).joinToString("").toList().sorted().joinToString("")

    @Test
    fun nothingMoved() = assertEquals("", moved("abcde", "abcde"))

    @Test
    fun oneGoesUp() = assertEquals("d", moved("abcde", "dabce"))

    @Test
    fun oneGoesDown() = assertEquals("a", moved("abcde", "bcdae"))

    /** Either could be the one that moved: it is the one that went up. */
    @Test
    fun neighboursSwap() {
        assertEquals("b", moved("ab", "ba"))
        assertEquals("b", moved("abcde", "bacde"))
        assertEquals("d", moved("abcde", "abdce"))
        assertEquals("bd", moved("abcd", "badc"))
    }

    @Test
    fun severalGoUp() = assertEquals("de", moved("abcde", "edabc"))

    @Test
    fun aNewOneOrOneThatLeftDidNotMove() {
        assertEquals("", moved("abc", "xabc"))
        assertEquals("", moved("abc", "ac"))
        assertEquals("c", moved("abc", "xcb"))
    }

    @Test
    fun allTurnedRound() = assertEquals(4, moved("abcde", "edcba").length)

    @Test
    fun emptyLists() {
        assertEquals("", moved("", "abc"))
        assertEquals("", moved("abc", ""))
    }
}
