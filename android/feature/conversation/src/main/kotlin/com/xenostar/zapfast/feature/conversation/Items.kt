package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.model.markup.Span
import com.xenostar.zapfast.core.model.markup.parseMarkup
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

    /** Someone pinned a message (change 022): [who] is null for the owner ([own]) and when it is not known. */
    data class Pin(val who: String?, val own: Boolean) : SystemRow
}

/** One row of the conversation's list. [key] is stable across updates; the list is newest first. */
sealed interface ConvItem {
    val key: String

    /** What stands for it in a selection; null when it cannot be selected. */
    val pickId: String? get() = null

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
        /** An own message that failed, or that WhatsApp never answered (changes 018 and 022): "Not sent". */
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
        val removing: Boolean = false,
        /** It takes the place of its [Upload], so nothing moves for it (change 028). */
        val wasUpload: Boolean = false
    ) : ConvItem {
        /** A long press selects it: not a deleted message, nor one on its way out. */
        val selectable: Boolean get() = !removing && message.content !is MessageContent.Deleted

        /**
         * A tap tries a failed text again: only where the chat can be written to. A failed copy marked "Forwarded"
         * would lose that mark, and a photo's tap opens it (change 022).
         */
        val retryable: Boolean
            get() = shownFailed && writableChat && message.content is MessageContent.Text && !message.forwarded

        override val key: String get() = "m:${message.id}"
        override val pickId: String? get() = message.id.takeIf { selectable }
    }

    /** A photo, video or document on its way, not yet a message (change 028). */
    data class Upload(val upload: PendingUpload, val spans: List<Span>) : ConvItem {
        val failed: Boolean get() = upload.state is UploadState.Failed
        override val key: String get() = UPLOAD_KEY + upload.id.value

        /** Only a failed one: nothing can be done with the others but to cancel them. */
        override val pickId: String? get() = key.takeIf { failed }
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

internal const val UPLOAD_KEY = "u:"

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
    val editable: (ChatMessage) -> Boolean = { false },
    /** Forwarded copies on their way: they go one after another, which can take long. */
    val forwarding: Set<MessageRef> = emptySet()
) {
    /** What reads "Not sent" (spec 022): what failed, and what never got an answer. */
    fun shownFailed(message: ChatMessage): Boolean =
        message.fromMe && (message.receipt == Receipt.Failed || stuck(message))

    /**
     * An own pending message the core no longer holds in its outbox, nor in its queue of forwards, and either sent
     * before this start with no word since, or a text handed to WhatsApp (or written) a minute ago while connected.
     */
    fun stuck(message: ChatMessage): Boolean {
        val ref = MessageRef(message.chat, message.id)
        val outbox = waiting
        val handed = handedAtMs(ref)
        val tooLong = message.content is MessageContent.Text && connected &&
            nowMs - (handed ?: message.timeMs) >= STUCK_MS
        val queued = outbox == null || ref in outbox || ref in forwarding
        return ownPending(message) && !queued && (leftOver(message) || tooLong)
    }

    /** Sent before this start, with no word since. */
    fun leftOver(message: ChatMessage): Boolean =
        message.timeMs < startedAtMs && handedAtMs(MessageRef(message.chat, message.id)) == null

    fun waits(message: ChatMessage): Boolean =
        ownPending(message) && waiting?.contains(MessageRef(message.chat, message.id)) == true

    private fun ownPending(message: ChatMessage) = message.fromMe && message.receipt == Receipt.Pending
}

/** What the owner did to messages, by id (change 022). */
data class Marks(
    val starred: Set<String> = emptySet(),
    val removing: Set<String> = emptySet(),
    /** The chat's active pins, newest first; each has its notice in the list. */
    val pins: List<Pin> = emptyList(),
    /** The chat's uploads, in the order sent (change 028). */
    val uploads: List<PendingUpload> = emptyList()
) {
    override fun toString(): String =
        "Marks(starred=${starred.size}, removing=${removing.size}, pins=${pins.size}, uploads=${uploads.size})"
}

/**
 * The pins whose notice belongs in the window, oldest first: not one from before its oldest message while the archive
 * has more, nor one from after a window that ends before the newest message.
 */
private fun Conversation.notices(pins: List<Pin>): List<Pin> {
    val from = messages.firstOrNull()?.timeMs?.takeIf { !archiveComplete } ?: Long.MIN_VALUE
    val until = messages.lastOrNull()?.timeMs?.takeIf { newestTrimmed } ?: Long.MAX_VALUE
    if (messages.isEmpty() && !archiveComplete) return emptyList()
    return pins.filter { it.pinnedAtMs in from..until }.sortedBy { it.pinnedAtMs }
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
    val notices = ArrayDeque(conversation.notices(marks.pins))
    fun day(timeMs: Long): LocalDate = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
    fun day(message: ChatMessage): LocalDate = day(message.timeMs)
    fun isSystem(message: ChatMessage) =
        message.content is MessageContent.Timer || message.content is MessageContent.Call
    fun sameRun(a: ChatMessage?, b: ChatMessage?): Boolean {
        if (a == null || b == null) return false
        // A pin of the same second comes after its message.
        val parted = marks.pins.any { it.pinnedAtMs >= a.timeMs && it.pinnedAtMs < b.timeMs }
        val bubbles = !isSystem(a) && !isSystem(b) && b.id != dividerId && day(a) == day(b) && !parted
        return bubbles && a.fromMe == b.fromMe && (a.fromMe || a.sender == b.sender)
    }
    val sending = marks.uploads.mapNotNullTo(HashSet()) { (it.state as? UploadState.Sending)?.messageId }
    var lastDay: LocalDate? = null
    fun begin(today: LocalDate) {
        if (today == lastDay) return
        out += ConvItem.Day(today)
        lastDay = today
    }
    fun pinnedBefore(timeMs: Long) {
        while (notices.isNotEmpty() && notices.first().pinnedAtMs < timeMs) {
            val pin = notices.removeFirst()
            begin(day(pin.pinnedAtMs))
            val row = SystemRow.Pin(pin.by?.takeIf { !pin.byMe }?.let { names.member(it) }, pin.byMe)
            out += ConvItem.System("pin:${pin.id}", row, pin.pinnedAtMs)
        }
    }
    for ((index, message) in messages.withIndex()) {
        pinnedBefore(message.timeMs)
        begin(day(message))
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
        val shownFailed = sends.shownFailed(message)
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
            removing = message.id in marks.removing,
            wasUpload = message.id in sending
        )
    }
    pinnedBefore(Long.MAX_VALUE)
    // At the bottom until each is sent; not in a window that ends before the newest message.
    if (!conversation.newestTrimmed) {
        val shown = messages.mapTo(HashSet()) { it.id }
        for (upload in marks.uploads.filterNot { (it.state as? UploadState.Sending)?.messageId in shown }) {
            // Never back to an earlier day: a pill twice would be a key twice, which stops the list.
            val day = day(upload.sentAtMs)
            if (lastDay?.isBefore(day) != false) begin(day)
            out += ConvItem.Upload(upload, upload.caption?.let { parseMarkup(it) }.orEmpty())
        }
    }
    if (typist != null && group) out += ConvItem.Typing(typist.first, typist.second)
    out.reverse()
    return out
}
