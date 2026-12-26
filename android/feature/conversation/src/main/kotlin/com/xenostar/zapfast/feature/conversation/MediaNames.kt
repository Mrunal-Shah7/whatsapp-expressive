package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.MediaKind

internal fun MediaKind.toContentKind(): ContentKind = when (this) {
    MediaKind.Photo -> ContentKind.Photo
    MediaKind.Video -> ContentKind.Video
    MediaKind.Gif -> ContentKind.Gif
    MediaKind.Document -> ContentKind.Document
    MediaKind.Voice -> ContentKind.VoiceMessage
    MediaKind.Audio -> ContentKind.Audio
}

/** With [seconds] as the chat list has it: "Voice message (0:42)". */
@Composable
internal fun mediaName(kind: MediaKind, seconds: Int?): String {
    val name = mediaName(kind)
    return seconds?.let { "$name (${lengthText(it)})" } ?: name
}

@Composable
internal fun mediaName(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Photo -> R.string.media_photo
        MediaKind.Video -> R.string.media_video
        MediaKind.Gif -> R.string.media_gif
        MediaKind.Document -> R.string.doc_default
        MediaKind.Voice -> R.string.media_voice
        MediaKind.Audio -> R.string.media_audio
    }
)
