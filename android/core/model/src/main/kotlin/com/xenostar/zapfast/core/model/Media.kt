package com.xenostar.zapfast.core.model

/** The kinds of attachment drawn as media (change 019). [Voice] was recorded in WhatsApp; [Audio] is any other sound. */
enum class MediaKind { Photo, Video, Gif, Document, Voice, Audio }

/** Heard, not seen: no viewer opens it (change 029). */
val MediaKind.isSound: Boolean get() = this == MediaKind.Voice || this == MediaKind.Audio

/**
 * What a voice note brings besides its file (change 029): the [waveform] it was sent with, 64 bars from 0 to 100 or
 * none, and whether it was [played]: by the owner, or an own one by who got it.
 */
data class VoiceFacts(val waveform: ByteArray, val played: Boolean) {
    /** The bars from 0 to 1. */
    fun levels(): List<Float> = waveform.map { it.coerceIn(0, MOST) / MOST.toFloat() }

    override fun equals(other: Any?): Boolean =
        other is VoiceFacts && played == other.played && waveform.contentEquals(other.waveform)

    override fun hashCode(): Int = 31 * waveform.contentHashCode() + played.hashCode()

    override fun toString(): String = "VoiceFacts(played=$played)"

    private companion object {
        const val MOST: Byte = 100
    }
}

/**
 * A message's attachment (change 019). [sizeBytes] is 0 when unknown; [path] is the downloaded file; [preview] the
 * message's small JPEG. The text form shows the kind of facts only: never names, paths or bytes (PRD F-SEC-8).
 */
data class Attachment(
    val mime: String,
    val sizeBytes: Long,
    val width: Int?,
    val height: Int?,
    val seconds: Int?,
    val fileName: String?,
    val pages: Int?,
    val path: String?,
    val preview: Preview?
) {
    override fun toString(): String = "Attachment(downloaded=${path != null}, preview=${preview != null})"
}

/** A preview's JPEG bytes, compared by content. */
class Preview(val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean = other is Preview && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "Preview"
}

/** A message's attachment, by its chat and message id. */
data class MediaKey(val chat: ChatId, val id: String) {
    override fun toString(): String = "MediaKey"
}

/** Why a download ended without a file. [NotConnected] is set by the app, which sends nothing while offline. */
enum class DownloadFailure { Unavailable, Cancelled, StorageFull, NotConnected, Other }

/** A download in progress or failed; a downloaded attachment has its path instead. */
sealed interface DownloadState {
    /** [percent] is null until the core reports progress. */
    data class Running(val percent: Int?) : DownloadState

    data class Failed(val failure: DownloadFailure) : DownloadState
}

/** A download's progress or end, from the core. */
sealed interface MediaEvent {
    val key: MediaKey

    data class Progress(override val key: MediaKey, val percent: Int) : MediaEvent

    data class Done(override val key: MediaKey, val path: String) : MediaEvent {
        override fun toString(): String = "Done"
    }

    data class Failed(override val key: MediaKey, val failure: DownloadFailure) : MediaEvent
}

/**
 * One photo or playable video of a chat's album (change 019): who sent it, when, and what a page needs to draw it
 * before the file is loaded. [sender] is the archive's id, empty when unknown; [sizeBytes] is 0 when unknown.
 */
data class AlbumItem(
    val id: String,
    val timeMs: Long,
    val video: Boolean,
    val path: String?,
    val preview: Preview?,
    val sender: String,
    val fromMe: Boolean,
    val caption: String?,
    val width: Int?,
    val height: Int?,
    val seconds: Int?,
    val sizeBytes: Long,
    val mime: String
) {
    override fun toString(): String = "AlbumItem(video=$video, downloaded=${path != null})"
}

/** A page of a chat's album, oldest first, answering a request around [around] (the newest page for null). */
data class AlbumPage(val chat: ChatId, val around: String?, val items: List<AlbumItem>) {
    override fun toString(): String = "AlbumPage(items=${items.size})"
}

/** What the viewer opens: a message's attachment, alone or among the chat's photos and videos, at [startMs]. */
data class ViewerRequest(val chat: ChatId, val messageId: String, val single: Boolean, val startMs: Long) {
    override fun toString(): String = "ViewerRequest(single=$single)"
}

/** Extensions the core lists in a chat's photos and videos (`model.rs`, `gallery_file`). */
private val ALBUM_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "mp4", "m4v", "mov", "webm", "mkv", "3gp")

/** Whether a downloaded file is among the chat's photos and videos in the viewer; GIFs and other photos open alone. */
fun viewerListed(path: String): Boolean = path.substringAfterLast('/').substringAfterLast('.', "").lowercase() in
    ALBUM_EXTENSIONS
