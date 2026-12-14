package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.feature.conversation.markup.Span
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
        /** The reactions changed while shown: the pill pops. */
        val pop: Boolean,
        /** An incoming bubble in a group: room for the sender's avatar beside it. */
        val indent: Boolean = false
    ) : ConvItem {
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
    popped: (ChatMessage) -> Boolean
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
            pop = popped(message),
            indent = incomingInGroup
        )
    }
    if (typist != null && group) out += ConvItem.Typing(typist.first, typist.second)
    out.reverse()
    return out
}
