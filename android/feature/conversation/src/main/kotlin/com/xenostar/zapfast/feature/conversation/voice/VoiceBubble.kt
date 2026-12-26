package com.xenostar.zapfast.feature.conversation.voice

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.xenostar.zapfast.core.data.voice.Playable
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.designsystem.component.AudioContent
import com.xenostar.zapfast.core.designsystem.component.VoiceButton
import com.xenostar.zapfast.core.designsystem.component.VoiceNoteContent
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.feature.conversation.LocalConvMedia
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.lengthText
import com.xenostar.zapfast.feature.conversation.mediaName

private const val PERCENT = 100f
private const val MS = 1_000L

/** What a bubble shows of the playback when it is its own: changes once a second, and when it pauses. */
internal data class Playing(val playing: Boolean, val seconds: Int)

internal class SoundState(private val mine: State<Playing?>, private val part: State<Float>) {
    val now: Playing? get() = mine.value

    /** How far it is, 0 to 1; to be read while drawing. */
    val progress: () -> Float = { part.value }
}

/** The playback of the sound [id], which nothing but its own bubble reads. */
@Composable
internal fun rememberSound(id: String): SoundState {
    val playback = LocalVoice.current.playback.collectAsState()
    return remember(id, playback) {
        fun own(): VoicePlayback? = playback.value?.takeIf { it.messageId == id }
        SoundState(
            derivedStateOf { own()?.let { Playing(it.playing, (it.positionMs / MS).toInt()) } },
            derivedStateOf {
                own()?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs } ?: 0f
            }
        )
    }
}

/** "1×", "1.5×", "2×". */
@Composable
internal fun speedText(speed: VoiceSpeed): String = stringResource(
    com.xenostar.zapfast.core.designsystem.R.string.zap_speed,
    when (speed) {
        VoiceSpeed.Normal -> "1"
        VoiceSpeed.OneAndHalf -> "1.5"
        VoiceSpeed.Twice -> "2"
    }
)

/** An unplayed voice note someone sent: it has the dot. */
internal fun ChatMessage.isUnplayed(): Boolean = !fromMe && (content as? MessageContent.Media)?.voice?.played == false

/** A voice note or an audio file in its message's bubble; with [enabled] false it is only shown. */
@Composable
internal fun SoundContent(
    message: ChatMessage,
    content: MessageContent.Media,
    enabled: Boolean,
    meta: @Composable () -> Unit
) {
    val voice = LocalVoice.current
    SideEffect { voice.onComposed(message.id) }
    val sound = rememberSound(message.id)
    val download = LocalConvMedia.current.ui.downloads[message.id]
    val now = sound.now
    val button = buttonOf(content, download, now)
    val length = content.attachment.seconds ?: 0
    val time = when {
        button != VoiceButton.Retry -> lengthText(now?.seconds ?: length)

        (download as? DownloadState.Failed)?.failure == DownloadFailure.Unavailable ->
            stringResource(R.string.media_unavailable)

        else -> stringResource(R.string.media_retry)
    }
    val onButton = { voice.onButton(message) }
    val onSeek = { to: Float -> voice.onSeek(message, to) }
    if (content.kind == MediaKind.Voice) {
        val speed by voice.speed.collectAsState()
        VoiceNoteContent(
            remember(content.voice) { content.voice?.levels().orEmpty() },
            sound.progress,
            button,
            time,
            message.isUnplayed() && now == null,
            speedText(speed),
            onButton,
            onSeek,
            voice.onSpeed,
            meta,
            enabled = enabled
        )
    } else {
        val size = content.attachment.sizeBytes.takeIf { it > 0 }
            ?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
        AudioContent(
            mediaName(content.kind),
            sound.progress,
            button,
            time,
            size,
            onButton,
            onSeek,
            meta,
            enabled = enabled
        )
    }
}

private fun buttonOf(content: MessageContent.Media, download: DownloadState?, now: Playing?): VoiceButton = when {
    download is DownloadState.Running -> VoiceButton.Busy(download.percent?.let { it / PERCENT })
    content.attachment.path != null || now != null -> if (now?.playing == true) VoiceButton.Pause else VoiceButton.Play
    download is DownloadState.Failed -> VoiceButton.Retry
    else -> VoiceButton.Download
}

/** An own voice note on its way: its button is Cancel or Retry, and a tap on its bars plays it. */
@Composable
internal fun UploadSound(upload: PendingUpload, onButton: () -> Unit, enabled: Boolean, meta: @Composable () -> Unit) {
    val voice = LocalVoice.current
    val sound = rememberSound(Playable.idOf(upload.id))
    val state = upload.state
    val time = when (state) {
        UploadState.Waiting, UploadState.WaitingForConnection -> stringResource(R.string.upload_waiting)
        is UploadState.Failed -> stringResource(R.string.media_retry)
        else -> lengthText(upload.media.seconds ?: 0)
    }
    VoiceNoteContent(
        remember(upload.voice) { upload.voice?.levels().orEmpty() },
        sound.progress,
        when (state) {
            UploadState.Waiting, UploadState.WaitingForConnection -> VoiceButton.Busy(null, turning = false)
            UploadState.Preparing -> VoiceButton.Busy(null)
            is UploadState.Uploading -> VoiceButton.Busy((state.percent ?: 0) / PERCENT)
            is UploadState.Sending -> VoiceButton.Busy(1f, cancel = false)
            is UploadState.Failed -> VoiceButton.Retry
        },
        sound.now?.let { lengthText(it.seconds) } ?: time,
        unplayed = false,
        speed = null,
        onButton,
        { to -> voice.onUpload(upload, to) },
        {},
        meta,
        enabled = enabled
    )
}
