package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.model.Reaction
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-3 (spec 025): which changes of a message's reactions pop its pill. */
class ReactionCountTest {
    private val pops = Pops()
    private val here = Session(1, 0L)
    private val heart = Reaction("REACTOR_A", fromMe = false, emoji = "A")
    private val thumb = Reaction("REACTOR_B", fromMe = true, emoji = "B")

    @Test
    fun everyChangeOnScreenCounts() {
        assertEquals(0, pops.next(emptyList(), here))
        assertEquals("the first", 1, pops.next(listOf(heart), here))
        assertEquals("the same", 1, pops.next(listOf(heart), here))
        assertEquals("a second", 2, pops.next(listOf(heart, thumb), here))
        assertEquals("changed", 3, pops.next(listOf(heart, thumb.copy(emoji = "C")), here))
        assertEquals("one taken back", 4, pops.next(listOf(heart), here))
        assertEquals("the last gone", 4, pops.next(emptyList(), here))
        assertEquals("one again", 5, pops.next(listOf(heart), here))
    }

    /** A bubble that scrolls into view starts a new count with what it finds. */
    @Test
    fun whatIsFoundDoesNotCount() = assertEquals(0, pops.next(listOf(heart), here))

    @Test
    fun aChangeWhileAwayDoesNotCount() {
        pops.next(listOf(heart), here)
        assertEquals(0, pops.next(listOf(heart, thumb), null))
        assertEquals(0, pops.next(listOf(thumb), Session(2, 0L)))
        assertEquals(1, pops.next(listOf(heart), Session(2, 0L)))
    }

    /** The change and the return can come in one state. */
    @Test
    fun aChangeThatComesWithANewSessionDoesNotCount() {
        pops.next(listOf(heart), here)
        assertEquals(0, pops.next(listOf(heart, thumb), Session(2, 0L)))
    }
}
