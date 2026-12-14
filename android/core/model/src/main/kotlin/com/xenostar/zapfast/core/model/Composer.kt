package com.xenostar.zapfast.core.model

/**
 * The composer's types (change 018). Every text form hides text, ids and links (PRD F-SEC-8).
 */

/** One message, by its chat and id. */
data class MessageRef(val chat: ChatId, val id: String) {
    override fun toString(): String = "MessageRef"
}

/** Why a text was not sent. */
enum class Refusal { Blocked, QuoteUnavailable, ReadOnly, Other }

/** A text the core would not send, handed back with the message it replied to. */
data class SendRefusal(val chat: ChatId, val text: String, val quoteId: String?, val reason: Refusal) {
    override fun toString(): String = "SendRefusal(reason=$reason, quote=${quoteId != null})"
}

/** An edit WhatsApp or the core did not accept; [blocked] when the contact is blocked. */
data class EditFailure(val ref: MessageRef, val blocked: Boolean) {
    override fun toString(): String = "EditFailure(blocked=$blocked)"
}

/** The answer to a link-card request: [card] is null when the page said nothing. */
data class PreviewAnswer(val url: String, val card: LinkCard?) {
    override fun toString(): String = "PreviewAnswer(found=${card != null})"
}

/** Whether the owner can write in a chat, and if not, why. */
enum class Writable { Yes, AdminsOnly, Left, Broadcast, Blocked }

/**
 * A link's card: what the page says about itself, with its picture as JPEG. Equal when the bytes are equal; the text
 * form shows only whether there is a picture.
 */
class LinkCard(val url: String, val title: String?, val description: String?, val thumbnail: ByteArray?) {
    override fun equals(other: Any?): Boolean =
        other is LinkCard &&
            url == other.url &&
            title == other.title &&
            description == other.description &&
            thumbnail.contentEquals(other.thumbnail)

    override fun hashCode(): Int {
        var result = url.hashCode()
        result = HASH * result + (title?.hashCode() ?: 0)
        result = HASH * result + (description?.hashCode() ?: 0)
        result = HASH * result + (thumbnail?.contentHashCode() ?: 0)
        return result
    }

    override fun toString(): String = "LinkCard(thumbnail=${thumbnail != null})"

    private companion object {
        const val HASH = 31
    }
}
