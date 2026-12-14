package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt

/** The words TalkBack reads for a bubble, resolved from resources by the screen. */
data class BubbleWords(
    val edited: String,
    val forwarded: String,
    val deletedIn: String,
    val deletedOut: String,
    val onPhone: String,
    val replyTo: (String) -> String,
    val state: (Receipt) -> String?,
    val media: (MediaKind) -> String = { it.name }
)

/**
 * A bubble as one item for TalkBack (spec 016, "Rules and edge cases"): the sender in groups, the text, "edited", the
 * time, and the state in words.
 */
// One branch per kind of content and per part TalkBack reads.
@Suppress("CyclomaticComplexMethod")
fun bubbleDescription(item: ConvItem.Bubble, time: String, words: BubbleWords): String {
    val message = item.message
    val parts = mutableListOf<String>()
    item.senderName?.let { parts += it }
    if (message.forwarded) parts += words.forwarded
    item.quoteName?.takeIf { message.content !is MessageContent.Deleted }?.let { parts += words.replyTo(it) }
    when (val content = message.content) {
        is MessageContent.Text, is MessageContent.Interactive -> parts += item.spans.joinToString("") { it.text }

        is MessageContent.Labelled -> {
            parts += content.label
            if (item.captionSpans.isNotEmpty()) parts += item.captionSpans.joinToString("") { it.text }
            if (content.phoneOnly) parts += words.onPhone
        }

        MessageContent.Deleted -> parts += if (message.fromMe) words.deletedOut else words.deletedIn

        is MessageContent.Media -> {
            parts += content.attachment.fileName ?: words.media(content.kind)
            if (item.captionSpans.isNotEmpty()) parts += item.captionSpans.joinToString("") { it.text }
        }

        is MessageContent.Timer, is MessageContent.Call -> Unit
    }
    if (message.content is MessageContent.Interactive) parts += words.onPhone
    if (message.edited && message.content !is MessageContent.Deleted) parts += words.edited
    parts += time
    if (message.fromMe) words.state(message.receipt)?.let { parts += it }
    return parts.filter { it.isNotBlank() }.joinToString(", ")
}
