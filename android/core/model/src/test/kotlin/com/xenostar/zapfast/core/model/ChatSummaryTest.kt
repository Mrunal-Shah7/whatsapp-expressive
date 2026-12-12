package com.xenostar.zapfast.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chat data never shows names, previews, senders or ids in its text form (spec 015, AC-19). */
class ChatSummaryTest {
    @Test
    fun textFormsHideNamesAndIds() {
        val id = ChatId("15550001111@s.whatsapp.net")
        val summary =
            ChatSummary(
                id = id,
                name = "Maya Rodriguez",
                kind = ChatKind.Group,
                lastActivityMs = 1_765_000_000_000,
                unread = 2,
                markedUnread = false,
                pinnedAtMs = 1L,
                mutedUntilMs = null,
                disappearing = true,
                last = LastMessage(false, "Jonas Weber", "Sounds great", ContentKind.Photo, Receipt.None)
            )
        val texts =
            listOf(id.toString(), summary.toString(), TypingEvent(id, "15550002222", ChatActivity.Typing).toString())
        for (text in texts) {
            for (secret in listOf("Maya", "Jonas", "Sounds", "15550001111", "15550002222")) {
                assertFalse("$text shows $secret", text.contains(secret))
            }
        }
        assertTrue(summary.toString().contains("unread=2"))
    }
}
