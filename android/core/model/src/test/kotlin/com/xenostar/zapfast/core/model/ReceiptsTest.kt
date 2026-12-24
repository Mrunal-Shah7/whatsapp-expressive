package com.xenostar.zapfast.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-23 (spec 022): who is in which section of message info, and in what order. */
class ReceiptsTest {
    private val ref = MessageRef(ChatId("g"), "m")

    private fun person(id: String, delivered: Long? = null, read: Long? = null, played: Long? = null) =
        Recipient(id, expected = true, deliveredMs = delivered, readMs = read, playedMs = played)

    private fun sections(vararg people: Recipient, playable: Boolean = false) =
        MessageReceipts(ref, people.toList()).sections(playable) { it.reversed() }
            .associate { section -> section.kind to section.rows.map { it.id to it.timeMs } }

    @Test
    fun eachPersonIsInOneSectionNewestFirst() {
        val sections = sections(
            person("d1", delivered = 5),
            person("r1", delivered = 1, read = 10),
            person("r2", delivered = 1, read = 20),
            person("d2", delivered = 7),
            person("ab"),
            person("ca")
        )
        assertEquals(listOf("r2" to 20L, "r1" to 10L), sections[ReceiptKind.Read])
        assertEquals(listOf("d2" to 7L, "d1" to 5L), sections[ReceiptKind.Delivered])
        // By the name shown, here the id read backwards.
        assertEquals(listOf("ca" to null, "ab" to null), sections[ReceiptKind.Waiting])
        assertEquals(setOf(ReceiptKind.Read, ReceiptKind.Delivered, ReceiptKind.Waiting), sections.keys)
    }

    @Test
    fun onlyAVoiceOrVideoNoteIsPlayed() {
        val people = arrayOf(person("a", delivered = 1, read = 2, played = 3), person("b", delivered = 1, played = 4))
        assertEquals(
            mapOf(ReceiptKind.Played to listOf("b" to 4L, "a" to 3L)),
            sections(*people, playable = true)
        )
        assertEquals(mapOf(ReceiptKind.Read to listOf("b" to 4L, "a" to 2L)), sections(*people))
    }

    @Test
    fun oneNotKnownToExpectItIsNotWaiting() {
        assertTrue(sections(person("a").copy(expected = false)).isEmpty())
        assertTrue(sections().isEmpty())
    }
}
