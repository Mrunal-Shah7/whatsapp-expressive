package com.xenostar.zapfast.core.model

/** The message a draft replies to, as the composer had it: [name] null for the owner's own. */
data class DraftReply(
    val id: String,
    val name: String?,
    val summary: String,
    val media: MediaKind?,
    val seconds: Int? = null
) {
    override fun toString(): String = "DraftReply(media=$media)"
}

/** An item of the send preview (change 028), with the picture the strip shows once there is one. */
data class DraftItem(
    val id: String,
    val item: SendItem,
    val thumbnail: String? = null,
    /** The page's picture of an edited photo; null while it is as picked. */
    val large: String? = null,
    /** Its new pictures are being made: the old ones stay until then. */
    val editing: Boolean = false
) {
    override fun toString(): String =
        "DraftItem(id=$id, item=$item, thumbnail=${thumbnail != null}, edited=${large != null}, editing=$editing)"
}

/** What a chat's send preview holds; it outlives the screen, not the process. */
data class SendDraft(
    val items: List<DraftItem>,
    val current: String,
    /** Where the first pick came from: Add opens the same picker. */
    val origin: SendOrigin,
    val reply: DraftReply? = null,
    /** The chat's typed text, which became the first item's caption; null once that item is gone. */
    val typed: String? = null,
    val viewOnce: Boolean = false,
    /** Another pick is being read. */
    val adding: Boolean = false
) {
    override fun toString(): String =
        "SendDraft(items=${items.size}, origin=$origin, viewOnce=$viewOnce, adding=$adding, reply=${reply != null})"
}

/** What a pick came to, when something of it was left out; [added] 0 made no draft. */
data class PickResult(
    val added: Int,
    val leftOutTooLarge: Boolean = false,
    val leftOutOverCount: Boolean = false,
    /** Why a lent picture could not be copied. */
    val failure: UploadFailure? = null
)
