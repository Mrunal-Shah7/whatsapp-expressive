package com.xenostar.zapfast.sample

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.ConvItem
import com.xenostar.zapfast.feature.conversation.Marks
import com.xenostar.zapfast.feature.conversation.items

private val names = Names(SampleConversations.contacts, setOf(SampleConversations.OWN_ID), "You", "Unknown") { "+$it" }

private fun spans(message: ChatMessage) = when (val content = message.content) {
    is MessageContent.Text ->
        parseMarkup(content.text, message.mentions.map { MarkupMention(it.user, names.mention(it)) })

    is MessageContent.Interactive -> parseMarkup(content.text)

    else -> emptyList()
}

/** A sample chat (DESIGN §12), built as `feature:conversation`'s test samples build theirs. */
internal fun sampleItems(
    conversation: Conversation,
    group: Boolean,
    typist: Pair<String, String>?,
    marks: Marks
): List<ConvItem> = items(
    conversation,
    dividerId = null,
    unreadCount = 0,
    group = group,
    typist = typist,
    names = names,
    zone = SampleChats.ZONE,
    spans = ::spans,
    captionSpans = { _, caption -> parseMarkup(caption) },
    marks = marks
)

/** A person of the samples, as the sheet of reactions names them. */
internal fun sampleName(user: String): String = names.display(user)

/** Who wrote [message], as the reply card names them; null for the owner. */
internal fun sampleSender(message: ChatMessage): String? =
    if (message.fromMe) null else names.member(message.sender, message.senderName)
