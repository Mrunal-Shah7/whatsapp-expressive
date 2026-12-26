package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.voice.Playable
import com.xenostar.zapfast.core.data.voice.PreviewState
import com.xenostar.zapfast.core.data.voice.RecorderState
import com.xenostar.zapfast.core.data.voice.RestoredDraft
import com.xenostar.zapfast.core.data.voice.SendResult
import com.xenostar.zapfast.core.data.voice.StartResult
import com.xenostar.zapfast.core.data.voice.StopResult
import com.xenostar.zapfast.core.data.voice.VoiceDrafts
import com.xenostar.zapfast.core.data.voice.VoiceNotes
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.data.voice.VoicePlayer
import com.xenostar.zapfast.core.data.voice.VoicePreview
import com.xenostar.zapfast.core.data.voice.VoiceRecorder
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.model.Waveform
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

private val WAVEFORM = ByteArray(Waveform.BARS) { BAR }
private const val BAR: Byte = 50
private const val SECOND = 1_000L

/** A player that is where the test puts it, and does what it is told at once (change 029). */
class FakeVoicePlayer : VoicePlayer {
    override val state = MutableStateFlow<VoicePlayback?>(null)
    override val failures = MutableSharedFlow<MediaKey>(extraBufferCapacity = 4)
    val played = mutableListOf<Pair<Playable, Long?>>()
    val speeds = mutableListOf<Pair<ChatId, VoiceSpeed>>()

    override fun play(item: Playable, fromMs: Long?) {
        played += item to fromMs
        val speed = VoiceSpeed.Normal
        state.value =
            VoicePlayback(item.chat, item.messageId, item.kind, true, fromMs ?: 0, item.durationMs, speed, false)
    }

    private fun change(how: (VoicePlayback) -> VoicePlayback) {
        state.value = state.value?.let(how)
    }

    override fun resume() = change { it.copy(playing = true) }

    override fun pause() = change { it.copy(playing = false) }

    override fun seekTo(ms: Long) = change { it.copy(positionMs = ms) }

    override fun stop() {
        state.value = null
    }

    override fun setSpeed(chat: ChatId, speed: VoiceSpeed) {
        speeds += chat to speed
    }
}

/** A recorder that records nothing, and goes through its states. */
class FakeVoiceRecorder : VoiceRecorder {
    override val state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    var starts: StartResult = StartResult.Started(VoiceDraftId("draft"))
    val calls = mutableListOf<String>()

    /** How long it is said to be. */
    var elapsedMs = 2 * SECOND

    private val chat: ChatId?
        get() = when (val now = state.value) {
            RecorderState.Idle -> null
            is RecorderState.Recording -> now.chat
            is RecorderState.Paused -> now.chat
        }

    private fun record(chat: ChatId) {
        state.value = RecorderState.Recording(VoiceDraftId("draft"), chat, elapsedMs, listOf(1f, 1f))
    }

    override suspend fun start(chat: ChatId, quoteId: String?): StartResult {
        calls += "start"
        if (starts is StartResult.Started) record(chat)
        return starts
    }

    override suspend fun pause() {
        calls += "pause"
        chat?.let {
            state.value = RecorderState.Paused(VoiceDraftId("draft"), it, elapsedMs, WAVEFORM, null)
        }
    }

    override suspend fun resume(): Boolean {
        calls += "resume"
        chat?.let(::record)
        return true
    }

    override suspend fun stop(): StopResult {
        calls += "stop"
        if (chat == null) return StopResult.Nothing
        state.value = RecorderState.Idle
        val seconds = (elapsedMs / SECOND).toInt()
        return if (seconds < 1) StopResult.TooShort else StopResult.Kept(VoiceDraftId("draft"), seconds, WAVEFORM)
    }

    override suspend fun discard() {
        calls += "discard"
        state.value = RecorderState.Idle
    }
}

class FakeVoicePreview : VoicePreview {
    override val state = MutableStateFlow<PreviewState?>(null)

    override fun play(draft: VoiceDraftId) {
        state.value = PreviewState(draft, true, 0, 2 * SECOND)
    }

    override fun pause() {
        state.value = state.value?.copy(playing = false)
    }

    override fun stop() {
        state.value = null
    }
}

/** Ends what [recorder] records. */
class FakeVoiceNotes(private val recorder: FakeVoiceRecorder = FakeVoiceRecorder()) : VoiceNotes {
    val sent = mutableListOf<Pair<ChatId, String?>>()
    val left = mutableListOf<ChatId>()

    override fun send(chat: ChatId, quoteId: String?): Deferred<SendResult> {
        val short = recorder.elapsedMs < SECOND
        val there = recorder.state.value != RecorderState.Idle
        recorder.state.value = RecorderState.Idle
        val result = when {
            !there -> SendResult.Nothing
            short -> SendResult.TooShort
            else -> SendResult.Sent(UploadId("voice-${sent.size + 1}")).also { sent += chat to quoteId }
        }
        return CompletableDeferred(result)
    }

    override fun leave(chat: ChatId, quoteId: String?) {
        left += chat
    }
}

/** Recordings that are nowhere. */
class FakeVoiceDrafts : VoiceDrafts {
    override suspend fun create(chat: ChatId, quoteId: String?) = VoiceDraftId("draft")

    override fun recording(id: VoiceDraftId) = File("/voice/${id.value}/recording.wav")

    override suspend fun finish(id: VoiceDraftId, seconds: Int, waveform: ByteArray) = Unit

    override suspend fun stored(id: VoiceDraftId) = Unit

    override suspend fun unsent(id: VoiceDraftId) = Unit

    override suspend fun delete(id: VoiceDraftId) = Unit

    override suspend fun wipe() = Unit

    override suspend fun restore(): List<RestoredDraft> = emptyList()
}
