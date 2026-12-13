package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.MentionRef
import org.junit.Assert.assertEquals
import org.junit.Test

/** AC-3, AC-19 (spec 016): names as the core knows them, a tilde for WhatsApp names, then the number. */
class NamesTest {
    private val own = "15550000000@s.whatsapp.net"
    private val names =
        Names(
            contacts =
                mapOf(
                    "1@s.whatsapp.net" to Contact("1@s.whatsapp.net", "Maya Rodriguez", "Maya", "maya"),
                    "2@s.whatsapp.net" to Contact("2@s.whatsapp.net", " ", null, "Jonas"),
                    "3@lid" to Contact("3@lid", null, null, null)
                ),
            ownIds = setOf(own, "9@lid"),
            you = "You",
            unknown = "Unknown",
            formatNumber = { "+$it" }
        )

    @Test
    fun contactNameFirst() = assertEquals("Maya Rodriguez", names.display("1@s.whatsapp.net"))

    @Test
    fun blankNamesSkipped() = assertEquals("~Jonas", names.display("2@s.whatsapp.net"))

    @Test
    fun senderNameWhenNoContact() = assertEquals("~Sam", names.display("4@s.whatsapp.net", "Sam"))

    @Test
    fun numberLast() = assertEquals("+15550004444", names.display("15550004444@s.whatsapp.net"))

    @Test
    fun lidIsUnknown() = assertEquals("Unknown", names.display("3@lid"))

    @Test
    fun ownIdsAreYou() {
        assertEquals("You", names.display(own))
        assertEquals("You", names.display("9@lid"))
    }

    @Test
    fun membersLineHasYouLast() = assertEquals(
        "Maya, ~Jonas, You",
        names.membersLine(listOf(own, "1@s.whatsapp.net", "2@s.whatsapp.net"))
    )

    @Test
    fun mentionAll() {
        assertEquals("all", names.mention(MentionRef("all", MentionRef.ALL_ID)))
        assertEquals("You", names.mention(MentionRef("15550000000", own)))
    }
}
