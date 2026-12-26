package com.xenostar.zapfast.core.model

/**
 * A chat's id as the core gives it (a WhatsApp JID). Never logged: its text form hides it (PRD F-SEC-8, change 015).
 */
@JvmInline
value class ChatId(val value: String) {
    override fun toString(): String = "ChatId(<redacted>)"
}

enum class ChatKind { Direct, Group, Broadcast }

/** What a labelled last message stands for, for its icon (change 015). */
enum class ContentKind {
    Photo,
    Video,
    Gif,
    VideoMessage,
    VoiceMessage,
    Audio,
    Document,
    Sticker,
    Location,
    Contact,
    Poll,
    Deleted,
    ViewOnce,
    VoiceCall,
    VideoCall,
    MissedVoiceCall,
    MissedVideoCall
}

/** The receipt of the owner's own message; [None] for someone else's. */
enum class Receipt { None, Pending, Sent, Delivered, Read, Failed }

enum class ChatActivity { Typing, Recording }

/** How fast a chat's voice notes play; the button goes through them in this order (change 029). */
@Suppress("MagicNumber") // The factors are what the names say.
enum class VoiceSpeed(val factor: Float) {
    Normal(1f),
    OneAndHalf(1.5f),
    Twice(2f);

    fun next(): VoiceSpeed = entries[(ordinal + 1) % entries.size]
}

/** A chat's last message as its one-line preview. The text form hides the sender and the summary. */
data class LastMessage(
    val fromMe: Boolean,
    val senderName: String?,
    val summary: String,
    val content: ContentKind?,
    val receipt: Receipt
) {
    override fun toString(): String = "LastMessage(fromMe=$fromMe, content=$content, receipt=$receipt)"
}

/**
 * A listed chat (change 015). Times are epoch milliseconds: [lastActivityMs] 0 when there is none; [pinnedAtMs] set
 * only when pinned (0 in older archives); [mutedUntilMs] null when not muted, 0 when muted with no end. The text form
 * shows kind, counts and flags only.
 */
data class ChatSummary(
    val id: ChatId,
    val name: String,
    val kind: ChatKind,
    val lastActivityMs: Long,
    val unread: Int,
    val markedUnread: Boolean,
    val pinnedAtMs: Long?,
    val mutedUntilMs: Long?,
    val disappearing: Boolean,
    val last: LastMessage?,
    /** A group's canonical member ids (change 016); empty for other chats. */
    val members: List<String> = emptyList(),
    /** Only admins may send (change 018); a left group carries it too. */
    val readOnly: Boolean = false,
    /** The owner left this group. */
    val left: Boolean = false,
    /** The owner is an admin of this group (change 022). */
    val admin: Boolean = false,
    /** Only admins edit this group's settings, as far as the core knows. */
    val infoLocked: Boolean = false,
    /** How fast its voice notes play (change 029). */
    val voiceSpeed: VoiceSpeed = VoiceSpeed.Normal
) {
    /** Where only admins edit a group, only they pin in it (owner, spec 022 question 7). */
    val mayPin: Boolean get() = !infoLocked || admin

    override fun toString(): String =
        "ChatSummary(kind=$kind, unread=$unread, markedUnread=$markedUnread, pinned=${pinnedAtMs != null}, " +
            "muted=${mutedUntilMs != null}, disappearing=$disappearing, readOnly=$readOnly, left=$left, last=$last)"
}

/** Someone started ([activity] set) or stopped typing or recording in [chat]. The text form hides who and where. */
data class TypingEvent(val chat: ChatId, val sender: String, val activity: ChatActivity?) {
    override fun toString(): String = "TypingEvent(activity=$activity)"
}
