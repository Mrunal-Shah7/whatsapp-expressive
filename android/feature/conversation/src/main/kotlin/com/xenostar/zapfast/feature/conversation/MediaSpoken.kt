package com.xenostar.zapfast.feature.conversation

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.feature.conversation.voice.LocalVoice
import com.xenostar.zapfast.feature.conversation.voice.VoiceUi
import com.xenostar.zapfast.feature.conversation.voice.rememberSound
import com.xenostar.zapfast.feature.conversation.voice.speedText

private const val SECONDS_PER_MINUTE = 60

/**
 * What TalkBack reads for a media bubble (spec 019, "TalkBack and 200% font"): [what] it is, before the caption, its
 * [state] after it, and what a double tap does ([action], which TalkBack says itself: "Double tap to download").
 */
data class MediaSpoken(val what: String, val state: String?, val action: String)

/** The words for the media message [id]: null for any other message. */
@Composable
internal fun mediaSpoken(id: String, content: MessageContent, unplayed: Boolean = false): MediaSpoken? {
    if (content !is MessageContent.Media) return null
    val ui = LocalConvMedia.current.ui
    val download = ui.downloads[id]
    val size = content.attachment.sizeBytes.takeIf { it > 0 }
        ?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
    val here = stateWords(content, download, size, id in ui.undecodable)
    val state = listOfNotNull(stringResource(R.string.voice_not_played).takeIf { unplayed }, here)
    val plays = if (content.kind.isSound) rememberSound(id).now?.playing == true else ui.playing == id
    val action = actionWord(content, download, plays)
    return MediaSpoken(whatWords(content, size), state.joinToString(", ").ifEmpty { null }, stringResource(action))
}

/** What else TalkBack can do with a sound: its chat's speed, and five seconds forward and back while it plays. */
@Composable
internal fun soundActions(
    id: String,
    content: MessageContent.Media
): List<Pair<String, (VoiceUi, ChatMessage) -> Unit>> = buildList {
    if (content.kind == MediaKind.Voice) {
        val speed by LocalVoice.current.speed.collectAsState()
        add(stringResource(R.string.voice_speed, speedText(speed)) to { voice, _ -> voice.onSpeed() })
    }
    if (rememberSound(id).now != null) {
        add(stringResource(R.string.voice_forward) to { voice, message -> voice.onStep(message, STEP_MS) })
        add(stringResource(R.string.voice_back) to { voice, message -> voice.onStep(message, -STEP_MS) })
    }
}

private const val STEP_MS = 5_000L

@Composable
private fun stateWords(
    content: MessageContent.Media,
    download: DownloadState?,
    size: String?,
    undecodable: Boolean
): String? = when {
    download is DownloadState.Running -> listOfNotNull(
        stringResource(R.string.media_downloading),
        download.percent?.let { stringResource(R.string.media_percent, it) }
    ).joinToString(", ")

    download is DownloadState.Failed && download.failure == DownloadFailure.Unavailable ->
        stringResource(R.string.media_unavailable)

    content.attachment.path != null -> stringResource(R.string.media_cant_show).takeIf { undecodable }

    download is DownloadState.Failed -> stringResource(R.string.media_failed)

    // A document's size is among its details already.
    else -> listOfNotNull(
        stringResource(R.string.media_not_downloaded),
        size.takeIf { content.kind != MediaKind.Document }
    ).joinToString(", ")
}

private fun actionWord(content: MessageContent.Media, download: DownloadState?, playing: Boolean): Int = when {
    download is DownloadState.Running -> R.string.media_action_cancel
    content.attachment.path == null && download is DownloadState.Failed -> R.string.media_action_retry
    content.attachment.path == null -> R.string.media_action_download
    content.kind != MediaKind.Video && !content.kind.isSound -> R.string.media_action_open
    playing -> R.string.media_action_pause
    else -> R.string.media_action_play
}

/** "Photo", "Video, 42 seconds", "GIF" or "Document, report.pdf, PDF, 12 pages, 2.4 MB". */
@Composable
private fun whatWords(content: MessageContent.Media, size: String?): String {
    val attachment = content.attachment
    val details = when (content.kind) {
        MediaKind.Video, MediaKind.Voice, MediaKind.Audio ->
            listOf(attachment.seconds?.takeIf { it > 0 }?.let { spokenLength(it) })

        MediaKind.Document -> listOf(
            attachment.fileName,
            extensionOf(attachment.fileName).uppercase().ifEmpty { null },
            attachment.pages?.let { pluralStringResource(R.plurals.doc_pages, it, it) },
            size
        )

        MediaKind.Photo, MediaKind.Gif -> emptyList()
    }
    return (listOf(mediaName(content.kind)) + details).filterNotNull().joinToString(", ")
}

/** "42 seconds", "2 minutes 15 seconds". */
@Composable
private fun spokenLength(seconds: Int): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return listOfNotNull(
        minutes.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.media_minutes, it, it) },
        rest.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.media_seconds, it, it) }
    ).joinToString(" ")
}
