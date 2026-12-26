package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AC-3, AC-4, AC-6, AC-7, AC-9, AC-19 (spec 016): the list's rows, newest first. */
class ItemsTest {
    private val names =
        Names(SampleConversations.contacts, setOf(SampleConversations.OWN_ID), "You", "Unknown") { "+$it" }

    // The builder names each input of `items`; a holder would hide which one a test changes.
    @Suppress("LongParameterList")
    private fun build(
        conversation: Conversation,
        group: Boolean = false,
        dividerId: String? = null,
        unread: Int = 0,
        typist: Pair<String, String>? = null,
        sends: SendState = SendState()
    ) = items(
        conversation,
        dividerId,
        unread,
        group,
        typist,
        names,
        SampleChats.ZONE,
        spans = { message -> parseMarkup((message.content as? MessageContent.Text)?.text.orEmpty()) },
        captionSpans = { _, caption -> parseMarkup(caption) },
        sends = sends
    )

    private fun bubbles(list: List<ConvItem>) = list.filterIsInstance<ConvItem.Bubble>().reversed()

    private val withSends = SampleConversations.mayaConversation.copy(
        messages = SampleConversations.mayaMessages + SampleConversations.ownSends
    )
    private val m7 = SampleConversations.ownSends[0]

    private fun bubble(id: String, sends: SendState, conversation: Conversation = withSends) =
        bubbles(build(conversation, sends = sends)).single { it.message.id == id }

    /** AC-5b: a message waiting in the outbox keeps its clock, whatever the time. */
    @Test
    fun waitingKeepsClock() {
        val sends = SendState(
            waiting = SampleConversations.mayaWaiting,
            startedAtMs = Long.MAX_VALUE,
            nowMs = Long.MAX_VALUE,
            connected = true
        )
        val m8 = bubble("m8", sends)
        assertTrue(m8.waiting)
        assertFalse(m8.shownFailed)
    }

    /** AC-6: a pending message from before this start, with no word since, reads "Not sent". */
    @Test
    fun stuckAfterRestart() {
        assertTrue(bubble("m7", SendState(startedAtMs = m7.timeMs + 1)).shownFailed)
        assertFalse(bubble("m7", SendState(startedAtMs = m7.timeMs)).shownFailed)
    }

    @Test
    fun stuckAfterOneMinuteConnected() {
        val handed = m7.timeMs + 5_000
        fun at(now: Long, connected: Boolean = true) =
            SendState(handedAtMs = { handed }, nowMs = now, connected = connected)
        assertFalse(bubble("m7", at(handed + STUCK_MS - 1)).shownFailed)
        assertTrue(bubble("m7", at(handed + STUCK_MS)).shownFailed)
        assertFalse(bubble("m7", at(handed + STUCK_MS, connected = false)).shownFailed)
    }

    @Test
    fun laterStatusReplacesNotSent() {
        val sent = withSends.copy(
            messages = withSends.messages.map { if (it.id == "m7") it.copy(receipt = Receipt.Sent) else it }
        )
        val late = SendState(startedAtMs = Long.MAX_VALUE, nowMs = Long.MAX_VALUE, connected = true)
        assertFalse(bubble("m7", late, sent).shownFailed)
    }

    @Test
    fun waitingNeverStuck() {
        val late = SendState(
            waiting = SampleConversations.mayaWaiting,
            startedAtMs = Long.MAX_VALUE,
            nowMs = Long.MAX_VALUE,
            connected = true
        )
        assertFalse(bubble("m8", late).shownFailed)
    }

    @Test
    fun noStuckBeforeOutboxKnown() {
        val unknown = SendState(waiting = null, startedAtMs = Long.MAX_VALUE, nowMs = Long.MAX_VALUE, connected = true)
        assertFalse(bubble("m7", unknown).shownFailed)
        assertFalse(bubble("m8", unknown).waiting)
    }

    private fun with(vararg own: ChatMessage) = SampleConversations.mayaConversation.copy(messages = own.toList())

    private val photo =
        MessageContent.Labelled(ContentKind.Photo, "Photo", null, phoneOnly = false)

    /** AC-12: a failed copy can be a photo; one cut off by a restart never got an answer. */
    @Test
    fun whatReadsNotSent() {
        val failed = SampleConversations.ownSends.last()
        val waiting = m7.copy(id = "w", content = photo)
        val old = SendState(startedAtMs = Long.MAX_VALUE, nowMs = Long.MAX_VALUE, connected = true)
        val late = SendState(nowMs = Long.MAX_VALUE, connected = true)
        assertTrue(bubble("m9", SendState(), with(failed)).shownFailed)
        assertTrue(bubble("m9", SendState(), with(failed.copy(content = photo))).shownFailed)
        assertTrue("cut off", bubble("w", old, with(waiting)).shownFailed)
        assertFalse("a minute is a text's rule", bubble("w", late, with(waiting)).shownFailed)
        assertFalse(bubble("m1", old, SampleConversations.mayaConversation).shownFailed)
    }

    /** The tap on a failed photo opens it; a copy sent again would lose its "Forwarded". */
    @Test
    fun aFailedPhotoKeepsItsTapAndALabelledCopyIsNotRetried() {
        val failed = SampleConversations.ownSends.last()
        assertTrue(bubble("m9", SendState(), with(failed)).retryable)
        assertFalse(bubble("m9", SendState(), with(failed.copy(content = photo))).retryable)
        assertFalse(bubble("m9", SendState(), with(failed.copy(forwarded = true))).retryable)
        assertFalse(bubble("m9", SendState(writable = Writable.Blocked), with(failed)).retryable)
    }

    /** AC-18: a hundred copies go one after another, which takes longer than the minute a text is given. */
    @Test
    fun aCopyInTheQueueIsNotStuck() {
        val late = SendState(
            startedAtMs = Long.MAX_VALUE,
            nowMs = Long.MAX_VALUE,
            connected = true,
            forwarding = setOf(MessageRef(SampleConversations.maya.id, "m7"))
        )
        assertFalse(bubble("m7", late).shownFailed)
        assertTrue(bubble("m7", late.copy(forwarding = emptySet())).shownFailed)
    }

    private fun pin(id: String, atMs: Long, byMe: Boolean = false, by: String? = null) =
        Pin(id, atMs, Long.MAX_VALUE, "text", emptyList(), byMe, by)

    private fun notices(conversation: Conversation, vararg pins: Pin) = items(
        conversation, null, 0, true, null, names, SampleChats.ZONE,
        spans = { emptyList() }, captionSpans = { _, _ -> emptyList() }, marks = Marks(pins = pins.toList())
    ).reversed()

    /** AC-22: who pinned, at the time it was done; a run of bubbles ends there. */
    @Test
    fun pinNoticesStandAtTheirTime() {
        val at = SampleConversations.mayaMessages.first { it.id == "m3" }.timeMs
        val rows = notices(
            SampleConversations.mayaConversation,
            pin("a", at, by = SampleConversations.JONAS),
            pin("b", at + 1, byMe = true),
            pin("c", at + 2)
        )
        val first = rows.indexOfFirst { it.key == "m:m3" }
        assertEquals(listOf("s:pin:a", "s:pin:b", "s:pin:c"), rows.subList(first + 1, first + 4).map { it.key })
        assertEquals(
            listOf(SystemRow.Pin("Jonas", false), SystemRow.Pin(null, true), SystemRow.Pin(null, false)),
            rows.filterIsInstance<ConvItem.System>().map { it.row }
        )
        val m3 = rows[first] as ConvItem.Bubble
        assertEquals("the run ends", BubblePosition.Single, m3.position)
    }

    @Test
    fun pinNoticesOutsideTheWindowWait() {
        val conversation = SampleConversations.mayaConversation
        val oldest = conversation.messages.first().timeMs
        val newest = conversation.messages.last().timeMs
        fun count(window: Conversation, atMs: Long) = notices(window, pin("a", atMs)).count { it is ConvItem.System }
        assertEquals(0, count(conversation, oldest - DAY_MS))
        assertEquals(1, count(conversation.copy(archiveComplete = true), oldest - DAY_MS))
        assertEquals(1, count(conversation, newest + 1))
        assertEquals(0, count(conversation.copy(newestTrimmed = true), newest + 1))
    }

    /** A pin on a day without messages brings that day's pill. */
    @Test
    fun aPinBringsItsDay() {
        val later = SampleConversations.mayaMessages.last().timeMs + DAY_MS
        val rows = notices(SampleConversations.mayaConversation, pin("a", later))
        assertEquals(listOf("s:pin:a"), rows.takeLast(1).map { it.key })
        assertTrue(rows[rows.size - 2] is ConvItem.Day)
    }

    /** AC-7, AC-14: reply only on settled, undeleted messages in a writable chat; retry only where writable. */
    private fun upload(id: String, atMs: Long, state: UploadState = UploadState.Waiting) = PendingUpload(
        UploadId(id),
        SampleConversations.maya.id,
        UploadKind.Photo,
        UploadMedia("image/jpeg", 5L, null, null, null, null, null),
        "caption $id",
        replies = false,
        viewOnce = false,
        hd = false,
        state = state,
        sentAtMs = atMs
    )

    private fun withUploads(
        vararg uploads: PendingUpload,
        conversation: Conversation = SampleConversations.mayaConversation
    ) = items(
        conversation,
        null,
        0,
        false,
        null,
        names,
        SampleChats.ZONE,
        spans = { emptyList() },
        captionSpans = { _, _ -> emptyList() },
        marks = Marks(uploads = uploads.toList())
    )

    private val lastAt = SampleConversations.mayaMessages.last().timeMs

    /** AC-12 (spec 028): below every message, also one that came later, the first sent on top. */
    @Test
    fun uploadsStandBelowTheMessages() {
        val rows = withUploads(upload("a", lastAt - 60_000), upload("b", lastAt + 60_000))
        assertEquals(listOf("u:b", "u:a", "m:m6"), rows.take(3).map { it.key })
        assertEquals("caption a", (rows[1] as ConvItem.Upload).upload.caption)
        assertEquals("only a failed one can be selected", listOf(null, null), rows.take(2).map { it.pickId })
        val failed = withUploads(upload("a", lastAt, UploadState.Failed(UploadFailure.Network)))
        assertEquals("u:a", failed.first().pickId)
        val trimmed = SampleConversations.mayaConversation.copy(newestTrimmed = true)
        assertTrue(withUploads(upload("a", lastAt), conversation = trimmed).none { it is ConvItem.Upload })
    }

    /** A pill twice would stop the list: over midnight, or for a failed one of days ago. */
    @Test
    fun uploadsNeverRepeatADay() {
        val day = 24 * 60 * 60 * 1_000L
        val rows = withUploads(upload("old", lastAt - 3 * day), upload("a", lastAt), upload("b", lastAt + day))
        assertEquals(rows.size, rows.distinctBy { it.key }.size)
        assertEquals(
            "a new day begins with b",
            listOf("u:b", "d:", "u:a", "u:old"),
            rows.take(4).map {
                it.key.take(if (it is ConvItem.Day) 2 else 9)
            }
        )
        val empty =
            withUploads(upload("a", lastAt), conversation = Conversation(loaded = true, archiveComplete = false))
        assertEquals(2, empty.size)
    }

    @Test
    fun aMessageTakesItsUploadsPlace() {
        val sending = upload("a", lastAt, UploadState.Sending("m6"))
        val rows = withUploads(sending)
        assertTrue(rows.none { it is ConvItem.Upload })
        assertEquals(
            listOf("m6"),
            rows.filterIsInstance<ConvItem.Bubble>().filter {
                it.wasUpload
            }.map { it.message.id }
        )
        assertEquals("not there yet", "u:a", withUploads(sending.copy(state = UploadState.Sending("new"))).first().key)
    }

    @Test
    fun replyableAndRetryableRules() {
        assertTrue(bubble("m6", SendState()).replyable)
        assertFalse(bubble("m7", SendState()).replyable)
        assertFalse(bubble("m9", SendState()).replyable)
        assertFalse(bubble("m6", SendState(writable = Writable.Left)).replyable)
        assertFalse(bubble("m9", SendState(writable = Writable.Left)).retryable)
    }

    @Test
    fun editableOnlyWhereWritable() {
        val mine = SendState(editable = { it.id == "m3" })
        assertTrue(bubble("m3", mine).editable)
        assertFalse(bubble("m3", mine.copy(writable = Writable.Blocked)).editable)
    }

    /** AC-13: a text's link card reaches its bubble. */
    @Test
    fun cardReachesTheBubble() {
        val cards = SampleConversations.mayaConversation.copy(messages = SampleConversations.mayaMessagesWithCard)
        assertEquals(SampleConversations.trailCard, bubble("m2", SendState(), cards).card)
        assertNull(bubble("m1", SendState(), cards).card)
    }

    @Test
    fun runsFollowTheSender() {
        val positions = bubbles(build(SampleConversations.mayaConversation)).map { it.message.id to it.position }
        assertEquals(
            listOf(
                "m1" to BubblePosition.First,
                "m2" to BubblePosition.Last,
                "m3" to BubblePosition.First,
                "m4" to BubblePosition.Last,
                "m5" to BubblePosition.First,
                "m6" to BubblePosition.Last
            ),
            positions
        )
    }

    @Test
    fun newestFirstWithOneDayPill() {
        val list = build(SampleConversations.mayaConversation)
        assertEquals("m:m6", list.first().key)
        assertTrue(list.last() is ConvItem.Day)
        assertEquals(1, list.count { it is ConvItem.Day })
    }

    @Test
    fun groupsNameTheFirstAndPictureTheLastOfARun() {
        val group = bubbles(build(SampleConversations.groupConversation, group = true))
        val g1 = group.first { it.message.id == "g1" }
        val g2 = group.first { it.message.id == "g2" }
        val g4 = group.first { it.message.id == "g4" }
        assertEquals("Jonas", g1.senderName)
        assertNull(g1.avatar)
        assertNull(g2.senderName)
        assertEquals(SampleConversations.JONAS, g2.avatar?.first)
        assertNull(g4.senderName)
        assertNull(g4.avatar)
        assertTrue(g1.indent && g2.indent)
        assertTrue(!g4.indent)
    }

    @Test
    fun oneToOneHasNoNames() = assertTrue(
        bubbles(build(SampleConversations.mayaConversation)).all {
            it.senderName == null && it.avatar == null
        }
    )

    @Test
    fun dividerEndsARun() {
        val list = build(SampleConversations.mayaConversation, dividerId = "m2", unread = 5)
        val divider = list.indexOfFirst { it is ConvItem.Divider }
        assertEquals(list.indexOfFirst { it.key == "m:m2" } + 1, divider)
        assertEquals(BubblePosition.Single, bubbles(list).first { it.message.id == "m1" }.position)
    }

    @Test
    fun systemRowsAreChipsOutsideRuns() {
        val base = SampleConversations.mayaMessages
        val timer = base[0].copy(id = "t", content = MessageContent.Timer(604_800, "7 days"))
        val list = build(Conversation(listOf(base[0], timer, base[1]), loaded = true))
        assertTrue(list.any { it is ConvItem.System && it.row == SystemRow.Timer("Maya", 604_800, "7 days") })
        assertTrue(bubbles(list).all { it.position == BubblePosition.Single })
    }

    @Test
    fun quoteNotLoadedKeepsItsOwnText() {
        val message =
            SampleConversations.mayaMessages[2].copy(
                quote = Quote("gone", SampleConversations.OWN_ID, null, "old", null)
            )
        val bubble = bubbles(build(Conversation(listOf(message), loaded = true))).single()
        assertEquals("You", bubble.quoteName)
    }

    @Test
    fun metaStates() {
        assertEquals(MessageTicks.Read, ticksFor(Receipt.Read, fromMe = true))
        assertEquals(MessageTicks.Failed, ticksFor(Receipt.Failed, fromMe = true))
        assertEquals(MessageTicks.None, ticksFor(Receipt.Read, fromMe = false))
    }

    @Test
    fun reactionsShowTheTopThreeAndTheTotal() {
        val reactions = listOf("👍", "❤️", "👍", "😂", "🎉").map { Reaction("x", false, it) }
        assertEquals(listOf("👍", "❤️", "😂") to "5", reactionSummary(reactions))
        assertEquals(listOf("❤️") to "", reactionSummary(listOf(Reaction("x", false, "❤️"))))
    }

    @Test
    fun historyRows() {
        val loaded = Conversation(loaded = true)
        assertNull(historyRow(loaded))
        assertNull(historyRow(loaded.copy(archiveComplete = true)))
        assertEquals(
            HistoryRowState.Loading,
            historyRow(loaded.copy(archiveComplete = true, phone = PhoneHistory.Loading))
        )
        assertEquals(
            HistoryRowState.Beginning,
            historyRow(loaded.copy(archiveComplete = true, phone = PhoneHistory.NoMore))
        )
        assertEquals(HistoryRowState.NoAnswer, historyRow(loaded.copy(phone = PhoneHistory.NoAnswer)))
        assertEquals(HistoryRowState.Offline, historyRow(loaded.copy(phone = PhoneHistory.Offline)))
    }

    @Test
    fun typingBubbleIsNewestInGroups() {
        val list = build(
            SampleConversations.groupConversation,
            group = true,
            typist =
                SampleConversations.JONAS to "Jonas"
        )
        assertTrue(list.first() is ConvItem.Typing)
    }

    @Test
    fun nameColourIsStablePerPerson() =
        assertEquals(nameColor(SampleConversations.JONAS), nameColor(SampleConversations.JONAS))

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
