package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.component.MessageTicks
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.testing.SampleChats
import com.xenostar.zapfast.core.testing.SampleConversations
import com.xenostar.zapfast.feature.conversation.markup.parseMarkup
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
        popped = { false },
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

    @Test
    fun onlyTextShownFailed() {
        val call = withSends.copy(
            messages = withSends.messages.map {
                if (it.id ==
                    "m9"
                ) {
                    it.copy(content = MessageContent.Labelled(ContentKind.Photo, "Photo", null, phoneOnly = false))
                } else {
                    it
                }
            }
        )
        assertTrue(bubble("m9", SendState()).shownFailed)
        assertTrue(bubble("m9", SendState()).retryable)
        assertFalse(bubble("m9", SendState(), call).shownFailed)
    }

    /** AC-7, AC-14: reply only on settled, undeleted messages in a writable chat; retry only where writable. */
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
}
