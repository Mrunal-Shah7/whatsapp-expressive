package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.voice.Playable
import com.xenostar.zapfast.core.data.voice.lengthMs
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.feature.conversation.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What a tap on a voice note or an audio file does (spec 029, "The voice note bubble"). */
internal class SoundsController(
    private val chat: ChatId,
    private val scope: CoroutineScope,
    private val parts: VoiceParts,
    private val connected: () -> Boolean
) {
    private val words = Channel<Int>(Channel.BUFFERED)

    /** Sentences for the snackbar. */
    val notices: Flow<Int> = words.receiveAsFlow()

    /** The chat's speed; the player shows the one asked for before the chat has it. */
    private val asked = MutableStateFlow<VoiceSpeed?>(null)
    private val chats: Flow<VoiceSpeed> =
        parts.chats.chats.map { list -> list?.firstOrNull { it.id == chat }?.voiceSpeed ?: VoiceSpeed.Normal }
    private val speed: StateFlow<VoiceSpeed> =
        combine(chats, asked) { kept, wanted -> wanted ?: kept }
            .stateIn(scope, SharingStarted.Eagerly, VoiceSpeed.Normal)

    /** What was tapped and is not here yet; another tap takes its place. */
    private var waiting: Job? = null

    val ui = VoiceUi(parts.player.state, speed, ::onButton, ::onSeek, ::onStep, ::onSpeed, ::onUpload)

    init {
        scope.launch {
            parts.player.failures.filter { it.chat == chat }.collect { words.trySend(R.string.voice_cant_play) }
        }
        // The chat has it: from here on it goes by the chat, whoever changes it.
        scope.launch { chats.collect { if (it == asked.value) asked.value = null } }
    }

    private fun plays(id: String): Boolean =
        parts.player.state.value?.let { it.chat == chat && it.messageId == id } == true

    private fun onButton(message: ChatMessage) {
        val key = MediaKey(chat, message.id)
        when {
            parts.media.states.value[key] is DownloadState.Running -> {
                waiting?.cancel()
                parts.media.cancel(key)
            }

            plays(message.id) && parts.player.state.value?.playing == true -> parts.player.pause()

            else -> play(message, null)
        }
    }

    private fun play(message: ChatMessage, fromMs: Long?) {
        val content = (message.content as? MessageContent.Media)?.takeIf { it.kind.isSound } ?: return
        waiting?.cancel()
        val path = content.attachment.path
        if (path ==
            null
        ) {
            fetch(message, content, fromMs)
        } else {
            parts.player.play(playable(message, content, path), fromMs)
        }
    }

    /** Downloads it, and plays it once it is here. */
    private fun fetch(message: ChatMessage, content: MessageContent.Media, fromMs: Long?) {
        if (!connected()) words.trySend(R.string.media_not_connected)
        val before = parts.sound.owner.value
        waiting = scope.launch {
            val file = parts.media.fetch(MediaKey(chat, message.id), background = false) ?: return@launch
            // Something else was started meanwhile: that is what the owner wants to hear.
            if (parts.sound.owner.value.let { it == null || it == before }) {
                parts.player.play(playable(message, content, file), fromMs)
            }
        }
    }

    private fun playable(message: ChatMessage, content: MessageContent.Media, path: String) = Playable(
        chat,
        message.id,
        message.sender,
        content.kind,
        path,
        content.lengthMs,
        played = content.voice?.played ?: true,
        fromMe = message.fromMe
    )

    private fun lengthOf(message: ChatMessage): Long =
        parts.player.state.value?.takeIf { it.messageId == message.id }?.durationMs
            ?: (message.content as? MessageContent.Media)?.lengthMs ?: 0

    private fun onSeek(message: ChatMessage, to: Float) {
        val ms = (to * lengthOf(message)).toLong()
        if (plays(message.id)) parts.player.seekTo(ms) else play(message, ms)
    }

    private fun onStep(message: ChatMessage, byMs: Long) {
        val now = parts.player.state.value?.takeIf { plays(message.id) } ?: return
        parts.player.seekTo((now.positionMs + byMs).coerceIn(0, now.durationMs))
    }

    private fun onSpeed() {
        val next = speed.value.next()
        asked.value = next
        parts.player.setSpeed(chat, next)
    }

    private fun onUpload(upload: PendingUpload, to: Float) {
        val draft = upload.draft ?: return
        val id = Playable.idOf(upload.id)
        if (plays(id) && parts.player.state.value?.playing == true) return parts.player.pause()
        waiting?.cancel()
        val lengthMs = (upload.media.seconds ?: 0) * MS
        val note = Playable(
            chat,
            id,
            sender = "",
            MediaKind.Voice,
            parts.drafts.recording(draft).path,
            lengthMs,
            played = true,
            fromMe = true
        )
        parts.player.play(note, (to * lengthMs).toLong())
    }

    private companion object {
        const val MS = 1_000L
    }
}
