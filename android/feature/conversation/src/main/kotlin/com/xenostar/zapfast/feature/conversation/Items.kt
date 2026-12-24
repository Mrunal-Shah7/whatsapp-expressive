package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.model.markup.Span
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A sender's name colour in a group (spec 016): one of three, chosen from the person's id. */
enum class NameColor { Primary, Secondary, Tertiary }

/** The history row at the top of the list (spec 016, "History paging"). */
enum class HistoryRowState { Loading, Beginning, NoAnswer, Offline }

/** What a system row says. */
sealed interface SystemRow {
    data class Timer(val actor: String, val seconds: Int, val duration: String) : SystemRow

    data class Call(val video: Boolean, val missed: Boolean, val length: String?) : SystemRow
}

/** One row of the conversation's list. [key] is stable across updates; the list is newest first. */
sealed interface ConvItem {
    val key: String

    data class Bubble(
        val message: ChatMessage,
        val spans: List<Span>,
        val position: BubblePosition,
        /** The sender's name over the first incoming bubble of a run, in groups. */
        val senderName: String?,
        val nameColor: NameColor,
        /** The sender's avatar beside the last incoming bubble of a run, in groups: its id and name. */
        val avatar: Pair<String, String>?,
        val quoteName: String?,
        val captionSpans: List<Span>,
        /** An incoming bubble in a group: room for the sender's avatar beside it. */
        val indent: Boolean = false,
        /** An own text that failed, or is stuck pending (change 018): "Not sent", tap to try again. */
        val shownFailed: Boolean = false,
        /** An own message waiting in the outbox for the connection. */
        val waiting: Boolean = false,
        /** The owner's own text that can be edited now. */
        val editable: Boolean = false,
        /** Swipe, long press and the Reply action are on. */
        val replyable: Boolean = false,
        /** The text's link card. */
        val card: LinkCard? = null,
        /** The chat can be written to. */
        val writableChat: Boolean = true,
        /** Starred by the owner (change 022). */
        val starred: Boolean = false,
        /** Deleted for the owner, and WhatsApp has not confirmed it yet. */
        val removing: Boolean = false
    ) : ConvItem {
        /** A long press selects it: not a deleted message, nor one on its way out. */
        val selectable: Boolean get() = !removing && message.content !is MessageContent.Deleted

        /** A tap tries a failed text again: only where the chat can be written to. */
        val retryable: Boolean get() = shownFailed && writableChat

        override val key: String get() = "m:${message.id}"
    }

    data class System(val id: String, val row: SystemRow, val timeMs: Long) : ConvItem {
        override val key: String get() = "s:$id"
    }

    data class Day(val date: LocalDate) : ConvItem {
        override val key: String get() = "d:$date"
    }

    data class Divider(val count: Int) : ConvItem {
        override val key: String get() = "divider"
    }

    data class Typing(val sender: String, val name: String) : ConvItem {
        override val key: String get() = "typing"
    }

    data class History(val state: HistoryRowState) : ConvItem {
        override val key: String get() = "history"
    }
}

/** The history row for a window: none while the archive has more, or before the phone has been asked. */
fun historyRow(conversation: Conversation): HistoryRowState? {
    if (!conversation.archiveComplete && conversation.phone == PhoneHistory.Idle) return null
    return when (conversation.phone) {
        PhoneHistory.Idle -> null
        PhoneHistory.Loading -> HistoryRowState.Loading
        PhoneHistory.NoMore -> HistoryRowState.Beginning
        PhoneHistory.NoAnswer -> HistoryRowState.NoAnswer
        PhoneHistory.Offline -> HistoryRowState.Offline
    }
}

/** How long a send may stay pending while connected before it shows "Not sent" (spec 018, "Stuck"). */
const val STUCK_MS = 60_000L

/**
 * What the list knows of the owner's sends (change 018): the outbox ([waiting] null until the core reports it), when
 * each message left it, when the app started, the time now, the connection and whether the chat can be written to.
 */
data class SendState(
    val waiting: Set<MessageRef>? = emptySet(),
    val handedAtMs: (MessageRef) -> Long? = { null },
    val startedAtMs: Long = 0L,
    val nowMs: Long = 0L,
    val connected: Boolean = false,
    val writable: Writable = Writable.Yes,
    val editable: (ChatMessage) -> Boolean = { false }
) {
    /**
     * An own pending message the core no longer holds in its outbox, and either sent before this start with no word
     * since, or handed to WhatsApp (or written) a minute ago while connected.
     */
    fun stuck(message: ChatMessage): Boolean {
        val ref = MessageRef(message.chat, message.id)
        val outbox = waiting
        val handed = handedAtMs(ref)
        val tooLong = connected && nowMs - (handed ?: message.timeMs) >= STUCK_MS
        return outbox != null && ownPending(message) && ref !in outbox && (leftOver(message) || tooLong)
    }

    /** Sent before this start, with no word since. */
    fun leftOver(message: ChatMessage): Boolean =
        message.timeMs < startedAtMs && handedAtMs(MessageRef(message.chat, message.id)) == null

    fun waits(message: ChatMessage): Boolean =
        ownPending(message) && waiting?.contains(MessageRef(message.chat, message.id)) == true

    private fun ownPending(message: ChatMessage) = message.fromMe && message.receipt == Receipt.Pending
}

/** What the owner did to messages, by id (change 022). */
data class Marks(val starred: Set<String> = emptySet(), val removing: Set<String> = emptySet()) {
    override fun toString(): String = "Marks(starred=${starred.size}, removing=${removing.size})"
}

fun nameColor(sender: String): NameColor = NameColor.entries[Math.floorMod(sender.hashCode(), NameColor.entries.size)]

/**
 * The list's rows, newest first (for a list laid out from the bottom). Runs end at a change of sender or day, at a
 * system row and at the divider (DESIGN §5.2).
 */
// The one place the list's rows are laid out; split, its rules would be read across several functions.
@Suppress("LongParameterList", "CyclomaticComplexMethod", "LongMethod", "LoopWithTooManyJumpStatements")
fun items(
    conversation: Conversation,
    dividerId: String?,
    unreadCount: Int,
    group: Boolean,
    typist: Pair<String, String>?,
    names: Names,
    zone: ZoneId,
    spans: (ChatMessage) -> List<Span>,
    captionSpans: (ChatMessage, String) -> List<Span>,
    sends: SendState = SendState(),
    marks: Marks = Marks()
): List<ConvItem> {
    val out = mutableListOf<ConvItem>()
    historyRow(conversation)?.let { out += ConvItem.History(it) }
    val messages = conversation.messages
    fun day(message: ChatMessage): LocalDate = Instant.ofEpochMilli(message.timeMs).atZone(zone).toLocalDate()
    fun isSystem(message: ChatMessage) =
        message.content is MessageContent.Timer || message.content is MessageContent.Call
    fun sameRun(a: ChatMessage?, b: ChatMessage?): Boolean {
        if (a == null || b == null) return false
        val bubbles = !isSystem(a) && !isSystem(b) && b.id != dividerId && day(a) == day(b)
        return bubbles && a.fromMe == b.fromMe && (a.fromMe || a.sender == b.sender)
    }
    var lastDay: LocalDate? = null
    for ((index, message) in messages.withIndex()) {
        val today = day(message)
        if (today != lastDay) {
            out += ConvItem.Day(today)
            lastDay = today
        }
        if (message.id == dividerId && unreadCount > 0) out += ConvItem.Divider(unreadCount)
        val content = message.content
        if (content is MessageContent.Timer) {
            val actor = names.member(message.sender, message.senderName)
            out +=
                ConvItem.System(message.id, SystemRow.Timer(actor, content.seconds, content.duration), message.timeMs)
            continue
        }
        if (content is MessageContent.Call) {
            out += ConvItem.System(
                message.id,
                SystemRow.Call(content.video, content.missed, content.length),
                message.timeMs
            )
            continue
        }
        val previous = messages.getOrNull(index - 1)
        val next = messages.getOrNull(index + 1)
        val joinsPrevious = sameRun(previous, message)
        val joinsNext = sameRun(message, next)
        val position = when {
            joinsPrevious && joinsNext -> BubblePosition.Middle
            joinsPrevious -> BubblePosition.Last
            joinsNext -> BubblePosition.First
            else -> BubblePosition.Single
        }
        val incomingInGroup = group && !message.fromMe
        val caption = when (content) {
            is MessageContent.Labelled -> content.caption
            is MessageContent.Media -> content.caption
            else -> null
        }
        val text = content is MessageContent.Text
        val shownFailed = text && message.fromMe && (message.receipt == Receipt.Failed || sends.stuck(message))
        val unsettled = message.fromMe && (message.receipt == Receipt.Pending || message.receipt == Receipt.Failed)
        out += ConvItem.Bubble(
            message = message,
            spans = spans(message),
            position = position,
            senderName = if (incomingInGroup &&
                !joinsPrevious
            ) {
                names.member(message.sender, message.senderName)
            } else {
                null
            },
            nameColor = nameColor(message.sender),
            avatar = if (incomingInGroup &&
                !joinsNext
            ) {
                message.sender to names.member(message.sender, message.senderName)
            } else {
                null
            },
            quoteName = message.quote?.let { names.display(it.sender, it.senderName) },
            captionSpans = if (caption != null) {
                captionSpans(message, caption)
            } else {
                emptyList()
            },
            indent = incomingInGroup,
            shownFailed = shownFailed,
            waiting = sends.waits(message),
            editable = sends.writable == Writable.Yes && sends.editable(message),
            replyable = sends.writable == Writable.Yes && content !is MessageContent.Deleted && !unsettled &&
                message.id !in marks.removing,
            card = (content as? MessageContent.Text)?.preview,
            writableChat = sends.writable == Writable.Yes,
            starred = message.id in marks.starred && content !is MessageContent.Deleted,
            removing = message.id in marks.removing
        )
    }
    if (typist != null && group) out += ConvItem.Typing(typist.first, typist.second)
    out.reverse()
    return out
}
