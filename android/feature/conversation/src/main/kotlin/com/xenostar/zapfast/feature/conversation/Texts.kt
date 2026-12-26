package com.xenostar.zapfast.feature.conversation

import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.markup.MarkupMention
import com.xenostar.zapfast.core.model.markup.Span
import com.xenostar.zapfast.core.model.markup.parseMarkup

private const val KEPT = 500
private const val LOAD = 0.75f

/** The messages' texts with their markup read, once for each text: the list is built anew with every change. */
internal class Texts {
    private val read = object : LinkedHashMap<String, List<Span>>(KEPT, LOAD, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Span>>?) = size > KEPT
    }

    fun of(message: ChatMessage, names: Names): List<Span> {
        val text = when (val content = message.content) {
            is MessageContent.Text -> content.text
            is MessageContent.Interactive -> content.text
            else -> return emptyList()
        }
        val mentions = mentions(message, names)
        return cached("t:${message.id}:${text.hashCode()}:${mentions.hashCode()}") { parseMarkup(text, mentions) }
    }

    fun ofCaption(message: ChatMessage, caption: String, names: Names): List<Span> =
        cached("c:${message.id}:${caption.hashCode()}") { parseMarkup(caption, mentions(message, names)) }

    private fun mentions(message: ChatMessage, names: Names) =
        message.mentions.map { MarkupMention(it.user, names.mention(it)) }

    private fun cached(key: String, parse: () -> List<Span>): List<Span> =
        synchronized(read) { read[key] } ?: parse().also { synchronized(read) { read[key] = it } }
}
