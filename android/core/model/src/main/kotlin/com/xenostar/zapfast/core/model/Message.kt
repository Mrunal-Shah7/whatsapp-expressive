package com.xenostar.zapfast.core.model

/**
 * A chat message as the conversation shows it (change 016). [timeMs] is epoch milliseconds. The text form shows kinds,
 * counts and flags only: never ids, names or text (PRD F-SEC-8).
 */
data class ChatMessage(
    val id: String,
    val chat: ChatId,
    val sender: String,
    val senderName: String?,
    val fromMe: Boolean,
    val timeMs: Long,
    val content: MessageContent,
    val receipt: Receipt,
    val quote: Quote? = null,
    val reactions: List<Reaction> = emptyList(),
    val edited: Boolean = false,
    val forwarded: Boolean = false,
    val mentions: List<MentionRef> = emptyList(),
    val emojiOnly: Boolean = false,
    /** What a message that is not text is, in copied lines: "[photo]" (change 022). */
    val marker: String? = null,
    /** When an own message was first delivered, and first read or played (change 022). */
    val deliveredMs: Long? = null,
    val readMs: Long? = null
) {
    /** WhatsApp has it: a received message, or an own one it accepted (change 022). */
    val settled: Boolean get() = !fromMe || receipt in ACCEPTED

    override fun toString(): String =
        "ChatMessage(fromMe=$fromMe, content=$content, receipt=$receipt, quote=${quote != null}, " +
            "reactions=${reactions.size}, edited=$edited, forwarded=$forwarded)"

    private companion object {
        val ACCEPTED = setOf(Receipt.Sent, Receipt.Delivered, Receipt.Read)
    }
}

/** What a message holds, as far as change 016 draws it. */
sealed interface MessageContent {
    /** WhatsApp lets it be forwarded, as far as the app can tell (spec 022, the button table). */
    val forwardable: Boolean
        get() = when (this) {
            is Text, is Media -> true
            is Labelled -> !phoneOnly && kind != ContentKind.Poll
            is Interactive, Deleted, is Timer, is Call -> false
        }

    /** A photo, video or voice message that opens once, on the phone only. */
    val viewOnce: Boolean get() = this is Labelled && kind == ContentKind.ViewOnce

    /** A text, with its link's card when the message carries one (change 018). */
    data class Text(val text: String, val preview: LinkCard? = null) : MessageContent {
        override fun toString(): String = "Text"
    }

    /** A message with buttons or a card; its text only. */
    data class Interactive(val text: String) : MessageContent {
        override fun toString(): String = "Interactive"
    }

    /** A kind drawn as its icon and the core's label, then its caption. */
    data class Labelled(val kind: ContentKind?, val label: String, val caption: String?, val phoneOnly: Boolean) :
        MessageContent {
        override fun toString(): String = "Labelled(kind=$kind, phoneOnly=$phoneOnly)"
    }

    /** Deleted for everyone. */
    data object Deleted : MessageContent

    /** The disappearing-messages timer changed; [duration] is the core's English wording. */
    data class Timer(val seconds: Int, val duration: String) : MessageContent {
        override fun toString(): String = "Timer"
    }

    /** A call; [length] only for an answered call. */
    data class Call(val video: Boolean, val missed: Boolean, val length: String?) : MessageContent

    /** A photo, video, GIF or document (change 019), a voice note with its [voice], or an audio file (change 029). */
    data class Media(
        val kind: MediaKind,
        val attachment: Attachment,
        val caption: String?,
        val voice: VoiceFacts? = null
    ) : MessageContent {
        override fun toString(): String = "Media(kind=$kind, $attachment)"
    }
}

data class Quote(
    val id: String,
    val sender: String,
    val senderName: String?,
    val summary: String,
    val kind: ContentKind?,
    val mentions: List<MentionRef> = emptyList()
) {
    override fun toString(): String = "Quote(kind=$kind)"
}

data class Reaction(val sender: String, val fromMe: Boolean, val emoji: String) {
    override fun toString(): String = "Reaction(fromMe=$fromMe)"
}

/** A mention: the token in the text ([user]) and the canonical id it stands for. */
data class MentionRef(val user: String, val id: String) {
    override fun toString(): String = "MentionRef"

    companion object {
        /** The core's id for a mention of everyone (`mentions.rs`, `ALL_ID`). */
        const val ALL_ID = "mention-all"
    }
}

data class Contact(val id: String, val fullName: String?, val firstName: String?, val pushName: String?) {
    override fun toString(): String = "Contact"
}

data class Presence(val online: Boolean, val lastSeenMs: Long?) {
    override fun toString(): String = "Presence(online=$online)"
}

/** A conversation event from the core, for one chat (change 016). */
sealed interface ConversationEvent {
    val chat: ChatId

    /** A page, oldest first; a live message arrives alone with [older] and [complete] false. */
    data class Page(
        override val chat: ChatId,
        val messages: List<ChatMessage>,
        val older: Boolean,
        val complete: Boolean
    ) : ConversationEvent {
        override fun toString(): String = "Page(count=${messages.size}, older=$older, complete=$complete)"
    }

    data class Updated(override val chat: ChatId, val message: ChatMessage) : ConversationEvent

    data class Removed(override val chat: ChatId, val id: String) : ConversationEvent {
        override fun toString(): String = "Removed"
    }

    data class Cleared(override val chat: ChatId, val throughMs: Long) : ConversationEvent {
        override fun toString(): String = "Cleared"
    }

    /** A message's attachment was downloaded to [path] (change 019). */
    data class FileSaved(override val chat: ChatId, val id: String, val path: String) : ConversationEvent {
        override fun toString(): String = "FileSaved"
    }

    /** The primary phone answered or gave up; [more]: page the archive again; [silent]: a background request. */
    data class Older(override val chat: ChatId, val more: Boolean, val silent: Boolean) : ConversationEvent

    /**
     * What a forward made in the chat [to] (change 022), before any of the copies is sent or fails. [chat] is the one
     * forwarded from. It comes here and not in a flow of its own, so that it stays ahead of its copies' updates.
     */
    data class Forwarded(override val chat: ChatId, val to: ChatId, val copies: List<ForwardCopy>) : ConversationEvent {
        override fun toString(): String = "Forwarded(count=${copies.size})"
    }

    /** Going to a message found nothing (change 022): it is not in the archive ([missing]), or it could not be read. */
    data class Unavailable(override val chat: ChatId, val missing: Boolean) : ConversationEvent
}
