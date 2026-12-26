package com.xenostar.zapfast.core.samples

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.VoiceFacts
import java.time.LocalDateTime

private const val OLDER_COUNT = 30
private const val OLDER_HOUR = 9

/** A voice note's bars: any that are not all the same. */
private const val BARS = 64
private const val BAR_STEP = 37
private const val BAR_MOST = 100
private val OLDER_OWN = setOf(1, 4, 5, 8)
private val OLDER_LINES =
    listOf(
        "Morning! Are we still on for Saturday?",
        "Yes, wouldn’t miss it",
        "Great. I was thinking of the ridge trail this time, the lake one gets so busy at weekends",
        "Also the parking there is free before eight",
        "Early start then",
        "I can drive, there’s room for four",
        "Perfect",
        "Jonas said he might come too, he only has to check his shift",
        "Tell him to bring the good coffee",
        "Ha, I will"
    )

/**
 * The two conversations of `docs/design/html/Conv.html` and `ConvGroup.html` (change 016, plan "Sample
 * conversations"), on [SampleChats.NOW]'s day. Names and words are the mocks' (DESIGN §12), never real chats.
 */
object SampleConversations {
    const val OWN_ID = "15550000000@s.whatsapp.net"
    const val MAYA = "15550001111@s.whatsapp.net"
    const val JONAS = "15550002222@s.whatsapp.net"
    const val NINA = "15550003333@s.whatsapp.net"
    const val SAM = "15550004444@s.whatsapp.net"

    val maya: ChatSummary = SampleChats.byId.getValue(SampleChats.maya)
    val hikingCrew: ChatSummary =
        SampleChats.byId.getValue(SampleChats.hikingCrew).copy(members = listOf(JONAS, MAYA, NINA, SAM, OWN_ID))

    /** The chat list with the group that has its members here. */
    val chats: List<ChatSummary> = SampleChats.chats.map { if (it.id == hikingCrew.id) hikingCrew else it }

    val contacts: Map<String, Contact> =
        listOf(
            Contact(MAYA, "Maya Rodriguez", "Maya", null),
            Contact(JONAS, "Jonas Weber", "Jonas", null),
            Contact(NINA, "Nina Park", "Nina", null),
            Contact(SAM, "Sam Okafor", "Sam", null)
        ).associateBy { it.id }

    val mayaOnline: Map<String, Presence> = mapOf(maya.id.value to Presence(online = true, lastSeenMs = null))

    /** Jonas is typing in the group, as in the mock. */
    val groupTypists: Map<ChatId, Map<String, ChatActivity>> =
        mapOf(hikingCrew.id to mapOf(JONAS to ChatActivity.Typing))

    val mayaMessages: List<ChatMessage> =
        listOf(
            message("m1", maya.id, MAYA, 12, 31, MessageContent.Text("Hey! Did you see the trail conditions update?")),
            message("m2", maya.id, MAYA, 12, 31, MessageContent.Text("trails.example.org/eagle-ridge")),
            message(
                "m3",
                maya.id,
                OWN_ID,
                12,
                40,
                MessageContent.Text("Yes, dry all weekend. Perfect timing"),
                receipt = Receipt.Read
            ).copy(
                quote = Quote("m1", MAYA, null, "Did you see the trail conditions update?", null),
                reactions = listOf(Reaction(MAYA, false, "❤️"))
            ),
            message(
                "m4",
                maya.id,
                OWN_ID,
                12,
                41,
                MessageContent.Media(
                    MediaKind.Photo,
                    Attachment("image/jpeg", 184_000L, 1600, 1200, null, null, null, null, null),
                    "The view from last time"
                ),
                receipt = Receipt.Read
            ),
            message(
                "m5",
                maya.id,
                MAYA,
                12,
                46,
                MessageContent.Media(
                    MediaKind.Voice,
                    Attachment("audio/ogg; codecs=opus", 96_000L, null, null, 42, null, null, null, null),
                    null,
                    VoiceFacts(ByteArray(BARS) { (it * BAR_STEP % BAR_MOST).toByte() }, played = false)
                )
            ),
            message("m6", maya.id, MAYA, 12, 48, MessageContent.Text("Sounds great, see you at 7 at the trailhead"))
        )

    /** What was said before m1, so that Maya's chat scrolls (change 025). */
    val mayaOlder: List<ChatMessage> =
        List(OLDER_COUNT) {
            val own = it % OLDER_LINES.size in OLDER_OWN
            message(
                "o$it",
                maya.id,
                if (own) OWN_ID else MAYA,
                OLDER_HOUR,
                it,
                MessageContent.Text(OLDER_LINES[it % OLDER_LINES.size]),
                receipt = if (own) Receipt.Read else Receipt.None
            )
        }

    val groupMessages: List<ChatMessage> =
        listOf(
            message(
                "g1",
                hikingCrew.id,
                JONAS,
                12,
                20,
                MessageContent.Text("Weather says clear until 3pm. Let’s vote on the route")
            ),
            message(
                "g2",
                hikingCrew.id,
                JONAS,
                12,
                21,
                MessageContent.Labelled(ContentKind.Poll, "Poll: Saturday plan?", null, phoneOnly = false)
            ),
            message(
                "g3",
                hikingCrew.id,
                NINA,
                12,
                25,
                MessageContent.Text("@15550000000 can you bring the spare poles?")
            ).copy(
                mentions = listOf(MentionRef("15550000000", OWN_ID)),
                reactions = listOf(Reaction(MAYA, false, "👍"), Reaction(SAM, false, "👍"))
            ),
            message(
                "g4",
                hikingCrew.id,
                OWN_ID,
                12,
                26,
                MessageContent.Text("Already packed them"),
                receipt = Receipt.Read
            )
        )

    /** The trail link's card, as the mock draws it under Maya's link (change 018). */
    val trailCard =
        LinkCard(
            url = "https://trails.example.org/eagle-ridge",
            title = "Eagle Ridge Trail — conditions",
            description = "Dry and clear through Sunday. Parking opens 6:30.",
            thumbnail = null
        )

    /** Maya's chat with the link's card on m2, as in the mock (change 018). */
    val mayaMessagesWithCard: List<ChatMessage> =
        mayaMessages.map {
            if (it.id == "m2") {
                it.copy(content = MessageContent.Text("trails.example.org/eagle-ridge", trailCard))
            } else {
                it
            }
        }

    /** The owner's own messages after m6 (change 018): m7 still pending, m8 waiting for the connection, m9 failed. */
    val ownSends: List<ChatMessage> =
        listOf(
            message("m7", maya.id, OWN_ID, 12, 50, MessageContent.Text("On my way"), receipt = Receipt.Pending),
            message("m8", maya.id, OWN_ID, 12, 51, MessageContent.Text("Bringing snacks"), receipt = Receipt.Pending),
            message("m9", maya.id, OWN_ID, 12, 52, MessageContent.Text("And the map"), receipt = Receipt.Failed)
        )

    /** m8 waits in the outbox. */
    val mayaWaiting: Set<MessageRef> = setOf(MessageRef(maya.id, "m8"))

    val mayaConversation = Conversation(mayaMessages, loaded = true, archiveComplete = false, latestIncomingId = "m6")
    val groupConversation = Conversation(groupMessages, loaded = true, archiveComplete = false, latestIncomingId = "g3")

    // The mock's fields, one per column of the design's sample table.
    @Suppress("LongParameterList")
    private fun message(
        id: String,
        chat: ChatId,
        sender: String,
        hour: Int,
        minute: Int,
        content: MessageContent,
        receipt: Receipt = Receipt.None
    ) = ChatMessage(
        id = id,
        chat = chat,
        sender = sender,
        senderName = null,
        fromMe = sender == OWN_ID,
        timeMs = SampleChats.NOW.atZone(
            SampleChats.ZONE
        ).toLocalDate().atTime(hour, minute).atZone(SampleChats.ZONE).toInstant().toEpochMilli(),
        content = content,
        receipt = receipt
    )
}
