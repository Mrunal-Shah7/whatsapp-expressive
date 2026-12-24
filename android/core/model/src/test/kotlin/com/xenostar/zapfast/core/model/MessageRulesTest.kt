package com.xenostar.zapfast.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-3 and AC-20 (spec 022): what can be forwarded, and who may pin. */
class MessageRulesTest {
    private fun labelled(kind: ContentKind?, phoneOnly: Boolean = false) =
        MessageContent.Labelled(kind, "label", null, phoneOnly)

    @Test
    fun whatCanBeForwarded() {
        assertTrue(MessageContent.Text("Hey").forwardable)
        assertTrue(labelled(ContentKind.VoiceMessage).forwardable)
        assertTrue(labelled(ContentKind.Contact).forwardable)
        assertFalse(labelled(ContentKind.Poll).forwardable)
        assertFalse(labelled(ContentKind.ViewOnce, phoneOnly = true).forwardable)
        assertFalse(labelled(null, phoneOnly = true).forwardable)
        assertFalse(MessageContent.Interactive("Choose").forwardable)
        assertFalse(MessageContent.Deleted.forwardable)
    }

    @Test
    fun whatOpensOnce() {
        assertTrue(labelled(ContentKind.ViewOnce, phoneOnly = true).viewOnce)
        assertFalse(labelled(ContentKind.Photo).viewOnce)
        assertFalse(MessageContent.Text("Hey").viewOnce)
    }

    @Test
    fun onlyAdminsPinInALockedGroup() {
        val group = ChatSummary(ChatId("g"), "Crew", ChatKind.Group, 0L, 0, false, null, null, false, null)
        assertEquals(
            listOf(true, false, true, true),
            listOf(
                group,
                group.copy(infoLocked = true),
                group.copy(infoLocked = true, admin = true),
                group.copy(admin = true)
            ).map { it.mayPin }
        )
    }
}
