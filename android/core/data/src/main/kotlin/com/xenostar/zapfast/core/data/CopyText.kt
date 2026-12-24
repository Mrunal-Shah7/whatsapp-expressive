package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.nameMentions
import com.xenostar.zapfast.core.model.markup.plainMarkup
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A quoted text is cut after this many characters in a copied line, as the desktop does. */
private const val QUOTE_LENGTH = 48
private val Stamp = DateTimeFormatter.ofPattern("H:mm, M/d/yyyy", Locale.ROOT)

/** A message's own words: its text, or its caption; null when it has none. */
fun ChatMessage.words(): String? = when (val content = content) {
    is MessageContent.Text -> content.text
    is MessageContent.Interactive -> content.text
    is MessageContent.Labelled -> content.caption
    is MessageContent.Media -> content.caption
    MessageContent.Deleted, is MessageContent.Timer, is MessageContent.Call -> null
}?.takeIf { it.isNotEmpty() }

/** One message copied alone: its words as they were written, with mentions by name (spec 022, "Copy"). */
fun copiedWords(message: ChatMessage, names: Names): String =
    nameMentions(message.words().orEmpty(), message.mentions.named(names))

/**
 * Several messages copied together, one line each, in the order given (PRD F-ACT-3): the desktop's transcript lines.
 * [names] must name the owner by their profile name, and [own] is that name.
 */
fun copiedLines(messages: List<ChatMessage>, names: Names, own: String, zone: ZoneId): String =
    messages.joinToString("\n") { copiedLine(it, names, own, zone) }

private fun copiedLine(message: ChatMessage, names: Names, own: String, zone: ZoneId): String {
    val stamp = Stamp.format(Instant.ofEpochMilli(message.timeMs).atZone(zone))
    val who = if (message.fromMe) own else names.display(message.sender, message.senderName)
    val marker = message.marker
    val words = plainMarkup(message.words().orEmpty(), message.mentions.named(names))
    val body = if (words.isEmpty() && marker == null) message.label() else words
    return buildString {
        append("[$stamp] $who: ")
        message.quote?.let { quote ->
            val quoted = plainMarkup(quote.summary, quote.mentions.named(names))
            append("(replying to ${names.display(quote.sender, quote.senderName)}: \"${quoted.cut()}\") ")
        }
        if (marker != null) {
            append(marker)
            if (body.isNotEmpty()) append(' ')
        }
        append(body)
        if (message.reactions.isNotEmpty()) {
            append(
                message.reactions.joinToString(", ", " (", ")") {
                    "${it.emoji} ${if (it.fromMe) own else names.display(it.sender)}"
                }
            )
        }
    }
}

private fun ChatMessage.label(): String = (content as? MessageContent.Labelled)?.label.orEmpty()

private fun String.cut(): String =
    if (codePointCount(0, length) <= QUOTE_LENGTH) this else substring(0, offsetByCodePoints(0, QUOTE_LENGTH)) + "…"

private fun List<MentionRef>.named(names: Names): List<MarkupMention> =
    map { MarkupMention(it.user, names.mention(it)) }
