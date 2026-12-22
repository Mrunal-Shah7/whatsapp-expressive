package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val START = 1_000_000L
private const val OPENED = 2_000_000L

/** AC-7 (spec 025): which failures are felt, and how often. */
class FailuresTest {
    private val failed = FailedSends()
    private val here = Session(1, OPENED)
    private val sample = SampleConversations.mayaMessages.first()

    private fun own(id: String, receipt: Receipt, timeMs: Long = OPENED + 1_000L) = sample.copy(
        id = id,
        fromMe = true,
        timeMs = timeMs,
        content = MessageContent.Text("Hi"),
        receipt = receipt,
        reactions = emptyList()
    )

    private fun sends(
        connected: Boolean = true,
        nowMs: Long = OPENED + 10_000L,
        waiting: Set<MessageRef>? = emptySet(),
        handed: Map<String, Long> = emptyMap()
    ) = SendState(
        waiting = waiting,
        handedAtMs = { handed[it.id] },
        startedAtMs = START,
        nowMs = nowMs,
        connected = connected
    )

    private fun turned(vararg messages: ChatMessage, sends: SendState = sends(), session: Session = here) =
        failed.turned(messages.toList(), sends, session)

    @Test
    fun aMessageThatTurnsToNotSentIsFeltOnce() {
        assertFalse(turned(own("a", Receipt.Pending)))
        assertTrue(turned(own("a", Receipt.Failed)))
        assertFalse(turned(own("a", Receipt.Failed)))
    }

    /** Any kind of message, not only a text. */
    @Test
    fun aFailedPhotoIsFelt() {
        val photo = own("a", Receipt.Pending).copy(content = SampleConversations.mayaMessages[3].content)
        assertFalse(turned(photo))
        assertTrue(turned(photo.copy(receipt = Receipt.Failed)))
    }

    /** It can fail before the list has shown it waiting. */
    @Test
    fun aMessageSentHereAndFirstSeenFailedIsFelt() {
        assertFalse(turned())
        assertTrue(turned(own("a", Receipt.Failed)))
    }

    @Test
    fun aStuckMessageIsFelt() {
        val message = own("a", Receipt.Pending)
        assertFalse(turned(message))
        assertTrue(turned(message, sends = sends(nowMs = message.timeMs + STUCK_MS)))
        // The core then gives up on it: nothing new.
        assertFalse(turned(message.copy(receipt = Receipt.Failed)))
    }

    /** A photo that waits long still shows its clock, not "Not sent". */
    @Test
    fun aStuckPhotoIsNot() {
        val photo = own("a", Receipt.Pending).copy(content = SampleConversations.mayaMessages[3].content)
        assertFalse(turned(photo))
        assertFalse(turned(photo, sends = sends(nowMs = photo.timeMs + STUCK_MS)))
    }

    @Test
    fun someoneElsesMessageIsNot() {
        assertFalse(turned())
        assertFalse(turned(own("a", Receipt.Failed).copy(fromMe = false)))
    }

    @Test
    fun whatHadFailedWhenTheChatOpenedIsSilent() {
        assertFalse(turned(own("a", Receipt.Failed)))
        assertFalse(turned(own("a", Receipt.Failed)))
    }

    /** It failed while the owner was away. */
    @Test
    fun whatHadFailedOnReturnIsSilent() {
        assertFalse(turned(own("a", Receipt.Pending)))
        val back = Session(2, OPENED + 60_000L)
        assertFalse(turned(own("a", Receipt.Failed), session = back))
        assertFalse(turned(own("a", Receipt.Failed), session = back))
    }

    /** Offline a stuck message still shows as waiting; it is not news when the connection comes. */
    @Test
    fun openingWhileStillConnectingIsSilent() {
        val old = own("a", Receipt.Pending, timeMs = OPENED - 2 * STUCK_MS)
        assertFalse(turned(old, sends = sends(connected = false)))
        assertFalse(turned(old, sends = sends(connected = true)))
    }

    @Test
    fun aConnectionThatDropsAndReturnsIsFeltOnce() {
        val message = own("a", Receipt.Pending)
        val late = message.timeMs + STUCK_MS
        assertFalse(turned(message))
        assertTrue(turned(message, sends = sends(nowMs = late)))
        repeat(2) {
            assertFalse(turned(message, sends = sends(connected = false, nowMs = late)))
            assertFalse(turned(message, sends = sends(nowMs = late)))
        }
    }

    /** WhatsApp took it after all; if it then fails, that is news. */
    @Test
    fun aMessageTakenAfterAllCountsAgain() {
        assertFalse(turned(own("a", Receipt.Pending)))
        assertTrue(turned(own("a", Receipt.Failed)))
        assertFalse(turned(own("a", Receipt.Sent)))
        assertTrue(turned(own("a", Receipt.Failed)))
    }

    @Test
    fun anOldFailureOnAnOlderPageIsSilent() {
        assertFalse(turned(own("b", Receipt.Sent)))
        assertFalse(turned(own("a", Receipt.Failed, timeMs = OPENED - 5_000L), own("b", Receipt.Sent)))
    }

    /** Left over from before ZapFast started, and in the window only now. */
    @Test
    fun aMessageLeftOverFromBeforeTheStartIsSilent() {
        assertFalse(turned())
        assertFalse(turned(own("a", Receipt.Pending, timeMs = START - 1)))
    }

    /** One that waited in the outbox through the restart, was handed over since, and fails here. */
    @Test
    fun aWaitingMessageThatFailsIsFelt() {
        val message = own("a", Receipt.Pending, timeMs = START - 1)
        val ref = MessageRef(message.chat, message.id)
        assertFalse(turned(message, sends = sends(waiting = setOf(ref))))
        val handed = sends(handed = mapOf("a" to OPENED + 5_000L))
        assertFalse(turned(message, sends = handed))
        assertTrue(turned(message.copy(receipt = Receipt.Failed), sends = handed))
    }

    /** Before the outbox is known nothing is decided, and the first look afterwards is silent. */
    @Test
    fun nothingIsDecidedBeforeTheOutboxIsKnown() {
        val old = own("a", Receipt.Failed)
        assertFalse(turned(old, sends = sends(waiting = null)))
        assertFalse(turned(old))
        assertFalse(turned(old))
    }

    @Test
    fun twoAtOnceAreOne() {
        assertFalse(turned(own("a", Receipt.Pending), own("b", Receipt.Pending)))
        assertTrue(turned(own("a", Receipt.Failed), own("b", Receipt.Failed)))
        assertFalse(turned(own("a", Receipt.Failed), own("b", Receipt.Failed)))
    }

    @Test
    fun buzzesWithin300MillisecondsAreOne() {
        var now = 0L
        val rejects = RejectOnce { now }
        assertTrue(rejects.take())
        now = 299
        assertFalse(rejects.take())
        now = 300
        assertTrue(rejects.take())
        // The send button's own counts too.
        now = 1_000
        rejects.played()
        now = 1_299
        assertFalse(rejects.take())
        now = 1_300
        assertTrue(rejects.take())
    }

    @Test
    fun onlyARefusalAtTheTapIsTold() {
        var now = 0L
        val rejects = RejectOnce { now }
        var answer: Boolean? = true
        val callbacks = ComposerCallbacks(onSend = { answer }, onSave = { answer }).telling(rejects)
        assertEquals(true, callbacks.onSend())
        assertTrue(rejects.take())
        now = 1_000
        answer = false
        assertEquals(false, callbacks.onSave())
        assertFalse(rejects.take())
    }
}
