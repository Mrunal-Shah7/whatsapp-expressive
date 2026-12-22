package com.xenostar.zapfast.sample

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.feature.conversation.ConversationUiState
import com.xenostar.zapfast.feature.conversation.OpenAt
import com.xenostar.zapfast.feature.conversation.StatusLine
import com.xenostar.zapfast.feature.conversation.items

private val names = Names(SampleConversations.contacts, setOf(SampleConversations.OWN_ID), "You", "Unknown") { "+$it" }

private fun spans(message: ChatMessage) = when (val content = message.content) {
    is MessageContent.Text ->
        parseMarkup(content.text, message.mentions.map { MarkupMention(it.user, names.mention(it)) })

    is MessageContent.Interactive -> parseMarkup(content.text)

    else -> emptyList()
}

/** Maya's chat (DESIGN §12), built as `feature:conversation`'s test samples build it. */
internal val mayaState =
    ConversationUiState(
        title = "Maya Rodriguez",
        avatarId = SampleConversations.maya.id.value,
        online = true,
        status = StatusLine.Online,
        items =
            items(
                SampleConversations.mayaConversation,
                dividerId = null,
                unreadCount = 0,
                group = false,
                typist = null,
                names = names,
                zone = SampleChats.ZONE,
                spans = ::spans,
                captionSpans = { _, caption -> parseMarkup(caption) },
                popped = { false }
            ),
        openAt = OpenAt.Newest,
        loaded = true
    )
