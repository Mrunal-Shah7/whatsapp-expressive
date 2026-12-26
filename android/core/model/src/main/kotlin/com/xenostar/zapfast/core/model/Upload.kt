package com.xenostar.zapfast.core.model

/** One photo, video or document on its way, from Send until it is sent, cancelled or removed (change 028). */
@JvmInline
value class UploadId(val value: String)

enum class UploadKind { Photo, Video, Document, Voice }

/** Where an item was picked. One picked with [Document] goes as a document, whatever it is. */
enum class SendOrigin { Gallery, Camera, Document, Pasted }

/** The part of a photo that is kept: fractions, 0 to 1, of the photo after its rotation. */
data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** What the owner changed on a photo: [quarterTurns] anticlockwise, 0 to 3, then the [crop]. */
data class PhotoEdit(val quarterTurns: Int, val crop: CropRect?)

/** An item as picked. [source] is a content URI, or for the camera's own file its path. */
data class SendItem(
    val source: String,
    val mime: String,
    val sizeBytes: Long,
    val fileName: String?,
    val origin: SendOrigin,
    val caption: String? = null,
    val mentions: List<String> = emptyList(),
    val edit: PhotoEdit? = null
) {
    override fun toString(): String = "SendItem(mime=$mime, sizeBytes=$sizeBytes, origin=$origin)"
}

/** What one press of Send sends, in order; the first item carries the reply. [hd] null takes the owner's switch. */
data class SendBatch(
    val chat: ChatId,
    val items: List<SendItem>,
    val quoteId: String? = null,
    val viewOnce: Boolean = false,
    val hd: Boolean? = null,
    /** The sources are held already, and the queue takes these holds over. */
    val held: Boolean = false
) {
    override fun toString(): String = "SendBatch(items=${items.size}, viewOnce=$viewOnce, hd=$hd)"
}

/** Why the core did not send an upload. */
enum class CoreUploadFailure {
    Offline,
    Blocked,
    QuoteUnavailable,
    ReadOnly,
    ViewOnceNotAllowed,
    Unreadable,
    Network,
    Other
}

/** An upload's progress or end, from the core. [Stored] comes at most once and before the end. */
sealed interface UploadEvent {
    val id: UploadId

    data class Progress(override val id: UploadId, val percent: Int) : UploadEvent

    /** Its message [messageId] is about to reach the conversation. */
    data class Stored(override val id: UploadId, val chat: ChatId, val messageId: String) : UploadEvent {
        override fun toString(): String = "Stored(id=$id)"
    }

    data class Sent(override val id: UploadId, val messageId: String) : UploadEvent {
        override fun toString(): String = "Sent(id=$id)"
    }

    data class Cancelled(override val id: UploadId) : UploadEvent

    data class Failed(override val id: UploadId, val failure: CoreUploadFailure) : UploadEvent
}

/** Why an item did not go, for its bubble and the notices. [Interrupted]: ZapFast stopped first (change 029). */
enum class UploadFailure { Unreadable, StorageFull, TooLarge, Network, NotWritable, Interrupted, Other }

/** What stopped an item of [chat] before it could go out: its file, or the phone's storage. */
data class UploadNotice(val chat: ChatId, val failure: UploadFailure, val kind: UploadKind = UploadKind.Photo) {
    override fun toString(): String = "UploadNotice($failure, $kind)"
}

sealed interface UploadState {
    data object Waiting : UploadState

    data object WaitingForConnection : UploadState

    data object Preparing : UploadState

    /** [percent] is null until the core reports progress. */
    data class Uploading(val percent: Int?) : UploadState

    /** Uploaded: the conversation shows its message from here on. */
    data class Sending(val messageId: String) : UploadState {
        override fun toString(): String = "Sending"
    }

    data class Failed(val failure: UploadFailure) : UploadState
}

/** What an upload's bubble shows of its file, as far as it is known. */
data class UploadMedia(
    val mime: String,
    val sizeBytes: Long,
    val fileName: String?,
    val width: Int?,
    val height: Int?,
    val seconds: Int?,
    val previewPath: String?
) {
    override fun toString(): String = "UploadMedia(mime=$mime, sizeBytes=$sizeBytes, preview=${previewPath != null})"
}

/** An item not yet sent, as the conversation shows it. */
data class PendingUpload(
    val id: UploadId,
    val chat: ChatId,
    val kind: UploadKind,
    val media: UploadMedia,
    val caption: String?,
    val replies: Boolean,
    val viewOnce: Boolean,
    val hd: Boolean,
    val state: UploadState,
    val sentAtMs: Long,
    /** A voice note's bars, and its recording (change 029). */
    val voice: VoiceFacts? = null,
    val draft: VoiceDraftId? = null
) {
    override fun toString(): String = "PendingUpload(id=$id, kind=$kind, media=$media, state=$state)"
}
