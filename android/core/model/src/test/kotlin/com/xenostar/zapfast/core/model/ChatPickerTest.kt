package com.xenostar.zapfast.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-18 (spec 022) and plan 030's AC-4 and AC-5: picking chats, searching them, and the cap. */
class ChatPickerTest {
    private val rows = (1..7).map { PickerRow(ChatId("$it"), "Chat $it") }
    private val ready = ChatPicker(rows = rows, cap = 5)

    private fun ChatPicker.tick(vararg ids: Int) = ids.fold(this) { picker, id -> picker.toggle(ChatId("$id")).first }

    @Test
    fun ticksComeAndGo() {
        val (one, did) = ready.toggle(ChatId("1"))
        assertEquals(Toggle.Ticked, did)
        assertEquals(listOf(ChatId("1")), one.ticked)
        val (none, undid) = one.toggle(ChatId("1"))
        assertEquals(Toggle.Unticked, undid)
        assertEquals(ready, none)
    }

    @Test
    fun theSixthIsRefused() {
        val five = ready.tick(1, 2, 3, 4, 5)
        val (same, did) = five.toggle(ChatId("6"))
        assertEquals(Toggle.AtCap, did)
        assertEquals(five, same)
        // One of the five can still go.
        assertEquals(Toggle.Unticked, five.toggle(ChatId("3")).second)
    }

    @Test
    fun nothingIsTickedBeforeTheCapIsKnown() {
        val waiting = ready.copy(cap = null)
        assertEquals(waiting to Toggle.NotReady, waiting.toggle(ChatId("1")))
    }

    @Test
    fun ticksAreKeptWhileSearching() {
        val searching = ready.tick(1, 2).search("chat 7")
        assertEquals(listOf(ChatId("7")), searching.visible().map { it.id })
        assertEquals(listOf(ChatId("1"), ChatId("2")), searching.ticked)
        assertEquals(rows, searching.search("").visible())
    }

    @Test
    fun aChatThatIsGoneLosesItsTick() {
        val fewer = ready.tick(1, 2).withRows(rows.drop(1))
        assertEquals(listOf(ChatId("2")), fewer.ticked)
        // Not known again for a moment: nothing is lost.
        assertEquals(listOf(ChatId("2")), fewer.withRows(null).ticked)
    }

    @Test
    fun theFirstGoesOnTop() {
        val ids = ready.copy(first = ChatId("4")).visible().map { it.id.value }
        assertEquals(listOf("4", "1", "2", "3", "5", "6", "7"), ids)
    }

    @Test
    fun theTextFormHidesNames() {
        assertFalse("Chat" in rows[0].toString())
        assertFalse("Chat 1" in ready.tick(1).toString())
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        assertTrue(ChatSearch.matches("José Álvarez", "jose alv"))
        assertTrue(ChatSearch.matches("Jose", "JOSÉ"))
        assertTrue(ChatSearch.matches("مايا رودريغيز", "مايا"))
        assertTrue(ChatSearch.matches("Hiking 🏔️ Crew", "🏔️"))
        assertTrue(ChatSearch.matches("Maya", "  "))
        assertFalse(ChatSearch.matches("Maya", "mayo"))
    }
}
