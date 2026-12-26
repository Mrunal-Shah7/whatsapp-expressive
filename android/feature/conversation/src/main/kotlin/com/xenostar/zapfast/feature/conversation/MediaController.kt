package com.xenostar.zapfast.feature.conversation

import androidx.compose.runtime.compositionLocalOf
import com.xenostar.zapfast.core.data.media.FileOpener
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.SoundOwner
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.core.model.viewerListed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

/** The media parts of the conversation's state (change 019), by message id. */
data class MediaUi(
    val downloads: Map<String, DownloadState> = emptyMap(),
    val playing: String? = null,
    val undecodable: Set<String> = emptySet()
)

/** The media state the bubbles read (change 019); provided by the screen. */
internal class ConvMedia(val ui: MediaUi = MediaUi(), val players: InlinePlayers? = null)

internal val LocalConvMedia = compositionLocalOf { ConvMedia() }

/** A short message at the bottom of the screen (spec 019). */
enum class NoticeKind { NoApp, OpenOnPhone, NotConnected, StorageFull }

/** What the screen does once (change 019). */
sealed interface MediaEffect {
    data class OpenViewer(val request: ViewerRequest) : MediaEffect

    data class Notice(val kind: NoticeKind) : MediaEffect
}

/**
 * The conversation's media (plan 019, "Conversation view model"): what a tap on a photo, video, GIF or document does,
 * which video plays inline, which photos could not be drawn, and the notices.
 */
internal class MediaController(
    private val chat: ChatId,
    scope: CoroutineScope,
    private val media: MediaRepository,
    private val opener: FileOpener,
    private val sound: AppSound,
    private val connected: () -> Boolean
) {
    private val playing = MutableStateFlow<String?>(null)
    private val undecodable = MutableStateFlow<Set<String>>(emptySet())
    private val channel = Channel<MediaEffect>(Channel.BUFFERED)

    val effects: Flow<MediaEffect> = channel.receiveAsFlow()

    val ui: Flow<MediaUi> =
        combine(media.states, playing, undecodable) { states, now, broken ->
            MediaUi(states.filterKeys { it.chat == chat }.mapKeys { it.key.id }, now, broken)
        }

    val playingId: StateFlow<String?> = playing

    init {
        media.chatOpened(chat)
        scope.launch {
            // The inline video has the sound while it plays, and gives way to whatever starts after it.
            var held: SoundOwner? = null
            playing.collect { id ->
                held?.let(sound::release)
                held = id?.let { SoundOwner.Video(MediaKey(chat, it)) }?.also(sound::claim)
            }
        }
        scope.launch {
            sound.owner.collect { owner ->
                // The next inline video takes its place without it.
                if (owner != null && owner !is SoundOwner.Video) playing.value = null
            }
        }
        scope.launch {
            // A file fetched again is a new one: it gets another try at being drawn.
            media.states.collect { states ->
                undecodable.value -= states.filter { (key, state) ->
                    key.chat == chat && state is DownloadState.Running
                }.map { it.key.id }.toSet()
            }
        }
        scope.launch {
            // A key newly failed for want of storage gives one notice.
            media.states.runningFold(emptyMap<MediaKey, DownloadState>() to emptyMap<MediaKey, DownloadState>()) {
                    (_, previous),
                    next
                ->
                previous to next
            }.collect { (before, after) ->
                for ((key, state) in after) {
                    if (key.chat != chat || state !is DownloadState.Failed || before[key] == state) continue
                    if (state.failure == DownloadFailure.StorageFull) {
                        channel.trySend(MediaEffect.Notice(NoticeKind.StorageFull))
                    }
                }
            }
        }
    }

    /** Bubbles on screen once scrolling stopped: the repository decides automatic downloads. */
    fun shown(messages: List<ChatMessage>) = media.shown(chat, messages)

    fun onUndecodable(id: String) {
        undecodable.value += id
    }

    /** Leaves the inline video for the viewer, at [positionMs]. */
    fun onFullScreen(id: String, positionMs: Long) {
        playing.value = null
        channel.trySend(MediaEffect.OpenViewer(ViewerRequest(chat, id, single = false, startMs = positionMs)))
    }

    /** The inline video stops: it left the screen, or the app went to the background. */
    fun pause() {
        playing.value = null
    }

    /** A tap on a media message's picture or document row (plan 019's table). */
    fun onTap(message: ChatMessage) {
        // A sound's button is its own (change 029).
        val content = (message.content as? MessageContent.Media)?.takeIf { !it.kind.isSound } ?: return
        val key = MediaKey(chat, message.id)
        val path = content.attachment.path
        when {
            media.states.value[key] is DownloadState.Running -> media.cancel(key)
            path == null -> download(key)
            content.kind == MediaKind.Document -> open(path, content, documents = true)
            message.id in undecodable.value -> open(path, content, documents = false)
            content.kind == MediaKind.Video -> playing.value = if (playing.value == message.id) null else message.id
            content.kind == MediaKind.Photo && viewerListed(path) -> view(message.id, single = false)
            else -> view(message.id, single = true)
        }
    }

    /** Without a connection the repository marks it failed; the tap also says why. */
    private fun download(key: MediaKey) {
        if (!connected()) channel.trySend(MediaEffect.Notice(NoticeKind.NotConnected))
        media.download(key, manual = true)
    }

    private fun view(id: String, single: Boolean) {
        playing.value = null
        channel.trySend(MediaEffect.OpenViewer(ViewerRequest(chat, id, single, startMs = 0L)))
    }

    private fun open(path: String, content: MessageContent.Media, documents: Boolean) {
        val notice = when (opener.open(path, content.attachment.mime, content.attachment.fileName)) {
            Handover.NoApp -> NoticeKind.NoApp
            Handover.Refused -> if (documents) NoticeKind.OpenOnPhone else null
            Handover.Opened, Handover.Chooser, Handover.Outside -> null
        }
        notice?.let { channel.trySend(MediaEffect.Notice(it)) }
    }
}

/** The words of a media notice. */
internal fun noticeText(kind: NoticeKind): Int = when (kind) {
    NoticeKind.NoApp -> R.string.media_no_app
    NoticeKind.OpenOnPhone -> R.string.media_open_on_phone
    NoticeKind.NotConnected -> R.string.media_not_connected
    NoticeKind.StorageFull -> R.string.media_storage_full
}
