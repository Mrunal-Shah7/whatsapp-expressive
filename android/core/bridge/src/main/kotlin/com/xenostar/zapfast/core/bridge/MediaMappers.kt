package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.model.VoiceSpeed
import uniffi.zapfast_ffi.FfiContent
import uniffi.zapfast_ffi.FfiDownloadFailure
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiMediaKind
import uniffi.zapfast_ffi.FfiVoiceSpeed

/** A download's progress or end as the app's own type (change 019); null for any other event. */
internal fun FfiEvent.toMediaEvent(): MediaEvent? = when (this) {
    is FfiEvent.DownloadProgress -> MediaEvent.Progress(MediaKey(ChatId(chat), message), percent.toInt())

    is FfiEvent.Downloaded -> {
        val key = MediaKey(ChatId(chat), message)
        val saved = path
        if (saved != null) MediaEvent.Done(key, saved) else MediaEvent.Failed(key, failure.toModel())
    }

    else -> null
}

/** An attachment with its details (change 019), and a voice note's own (change 029). */
internal fun FfiContent.Media.toMediaContent(): MessageContent.Media = MessageContent.Media(
    kind = kind.toModel(),
    attachment = Attachment(
        mime = mime,
        sizeBytes = size.toLong(),
        width = width?.toInt(),
        height = height?.toInt(),
        seconds = seconds?.toInt(),
        fileName = fileName,
        pages = pages?.toInt(),
        path = path,
        preview = preview?.let { Preview(it) }
    ),
    caption = caption,
    voice = if (kind == FfiMediaKind.VOICE) VoiceFacts(waveform, played) else null
)

internal fun FfiEvent.Album.toAlbumPage(): AlbumPage = AlbumPage(
    chat = ChatId(chat),
    around = around,
    items = items.map {
        AlbumItem(
            id = it.id,
            timeMs = it.timeMs,
            video = it.video,
            path = it.path,
            preview = it.preview?.let(::Preview),
            sender = it.sender,
            fromMe = it.fromMe,
            caption = it.caption,
            width = it.width?.toInt(),
            height = it.height?.toInt(),
            seconds = it.seconds?.toInt(),
            sizeBytes = it.size.toLong(),
            mime = it.mime
        )
    }
)

private fun FfiDownloadFailure?.toModel(): DownloadFailure = when (this) {
    FfiDownloadFailure.UNAVAILABLE -> DownloadFailure.Unavailable
    FfiDownloadFailure.CANCELLED -> DownloadFailure.Cancelled
    FfiDownloadFailure.STORAGE_FULL -> DownloadFailure.StorageFull
    FfiDownloadFailure.OTHER, null -> DownloadFailure.Other
}

private fun FfiMediaKind.toModel(): MediaKind = when (this) {
    FfiMediaKind.PHOTO -> MediaKind.Photo
    FfiMediaKind.VIDEO -> MediaKind.Video
    FfiMediaKind.GIF -> MediaKind.Gif
    FfiMediaKind.DOCUMENT -> MediaKind.Document
    FfiMediaKind.VOICE -> MediaKind.Voice
    FfiMediaKind.AUDIO -> MediaKind.Audio
}

internal fun FfiVoiceSpeed.toModel(): VoiceSpeed = when (this) {
    FfiVoiceSpeed.NORMAL -> VoiceSpeed.Normal
    FfiVoiceSpeed.ONE_AND_HALF -> VoiceSpeed.OneAndHalf
    FfiVoiceSpeed.DOUBLE -> VoiceSpeed.Twice
}

internal fun VoiceSpeed.toFfi(): FfiVoiceSpeed = when (this) {
    VoiceSpeed.Normal -> FfiVoiceSpeed.NORMAL
    VoiceSpeed.OneAndHalf -> FfiVoiceSpeed.ONE_AND_HALF
    VoiceSpeed.Twice -> FfiVoiceSpeed.DOUBLE
}
