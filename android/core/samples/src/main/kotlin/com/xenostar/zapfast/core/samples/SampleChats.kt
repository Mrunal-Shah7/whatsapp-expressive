package com.xenostar.zapfast.core.samples

import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.Receipt
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The eight chats of `docs/design/html/Chats.html` (change 015, plan "Sample chats"), in the list's order, at a fixed
 * [NOW] in [ZONE]. Names and words are the mock's (DESIGN §12), never real chats.
 */
object SampleChats {
    val ZONE: ZoneId = ZoneId.of("Europe/Berlin")

    /** Thursday 2026-12-10, 13:00 in Berlin. */
    val NOW: Instant = at(2026, 12, 10, 13, 0)

    val maya = ChatId("maya")
    val hikingCrew = ChatId("hiking-crew")
    val dad = ChatId("dad")
    val lena = ChatId("lena")
    val designClub = ChatId("design-club")
    val tom = ChatId("tom")
    val aiko = ChatId("aiko")
    val oakStreet = ChatId("oak-street")

    val chats: List<ChatSummary> =
        listOf(
            chat(maya, "Maya Rodriguez", at(2026, 12, 10, 12, 48), unread = 2, pinnedAt = at(2026, 11, 2, 9, 0))
                .copy(last = received("Sounds great, see you at 7 at the trailhead")),
            chat(dad, "Dad", at(2026, 12, 10, 11, 58), pinnedAt = at(2026, 10, 1, 9, 0))
                .copy(last = received("Call me when you land")),
            chat(hikingCrew, "Weekend hiking crew", at(2026, 12, 10, 12, 31), unread = 5)
                .copy(
                    kind = ChatKind.Group,
                    mutedUntilMs = 0,
                    last = received("Photo", content = ContentKind.Photo, sender = "Jonas")
                ),
            chat(lena, "Lena Fischer", at(2026, 12, 10, 11, 20))
                .copy(last = sent("Voice message (0:42)", Receipt.Read, ContentKind.VoiceMessage)),
            chat(designClub, "Design Club", at(2026, 12, 9, 18, 30))
                .copy(
                    kind = ChatKind.Group,
                    mutedUntilMs = 0,
                    last = sent("Poll · Next meetup venue?", Receipt.Read, ContentKind.Poll)
                ),
            chat(tom, "Tom Becker", at(2026, 12, 9, 16, 5))
                .copy(last = received("I'll check and get back to you")),
            chat(aiko, "Aiko Tanaka", at(2026, 12, 7, 10, 15))
                .copy(last = sent("Thanks so much for the recommendation!", Receipt.Sent)),
            chat(oakStreet, "Oak Street Apartments", at(2026, 12, 6, 9, 40), unread = 1)
                .copy(last = received("Rent receipt – November.pdf", content = ContentKind.Document))
        )

    /** Dad is typing, as in the mock. */
    val typing: Map<ChatId, ChatActivity> = mapOf(dad to ChatActivity.Typing)

    val byId: Map<ChatId, ChatSummary> = chats.associateBy { it.id }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE).toInstant()

    private fun chat(id: ChatId, name: String, activity: Instant, unread: Int = 0, pinnedAt: Instant? = null) =
        ChatSummary(
            id = id,
            name = name,
            kind = ChatKind.Direct,
            lastActivityMs = activity.toEpochMilli(),
            unread = unread,
            markedUnread = false,
            pinnedAtMs = pinnedAt?.toEpochMilli(),
            mutedUntilMs = null,
            disappearing = false,
            last = null
        )

    private fun received(summary: String, content: ContentKind? = null, sender: String? = null) =
        LastMessage(fromMe = false, senderName = sender, summary = summary, content = content, receipt = Receipt.None)

    private fun sent(summary: String, receipt: Receipt, content: ContentKind? = null) =
        LastMessage(fromMe = true, senderName = null, summary = summary, content = content, receipt = receipt)
}
