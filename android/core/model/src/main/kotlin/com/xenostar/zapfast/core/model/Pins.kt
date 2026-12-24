package com.xenostar.zapfast.core.model

/**
 * A message pinned for everyone in its chat (change 022). [text] is the message's whole text, or the core's label for
 * one without text; [by] is who pinned it, null for the owner ([byMe]) and when the archive does not say.
 */
data class Pin(
    val id: String,
    val pinnedAtMs: Long,
    val expiresAtMs: Long,
    val text: String,
    val mentions: List<MentionRef>,
    val byMe: Boolean,
    val by: String?
) {
    override fun toString(): String = "Pin(byMe=$byMe)"
}

/** How long a pin lasts. */
enum class PinFor { Day, Week, Month }

/** What the core says of a chat's pins (change 022). */
sealed interface PinEvent {
    val chat: ChatId

    /** Every active pin, newest first. */
    data class All(override val chat: ChatId, val pins: List<Pin>) : PinEvent {
        override fun toString(): String = "All(count=${pins.size})"
    }

    /** WhatsApp accepted a pin or an unpin made here. */
    data class Changed(override val chat: ChatId, val id: String, val pinned: Boolean) : PinEvent {
        override fun toString(): String = "Changed(pinned=$pinned)"
    }
}
