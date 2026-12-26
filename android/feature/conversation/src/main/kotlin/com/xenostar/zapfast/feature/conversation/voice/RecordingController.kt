package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.voice.PauseReason
import com.xenostar.zapfast.core.data.voice.PreviewState
import com.xenostar.zapfast.core.data.voice.RecorderState
import com.xenostar.zapfast.core.data.voice.SendResult
import com.xenostar.zapfast.core.data.voice.StartResult
import com.xenostar.zapfast.core.data.voice.chat
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.feature.conversation.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What stands in the composer's place while there is a recording. */
sealed interface RecordingUi {
    data object None : RecordingUi

    /** The finger is on the mic. */
    data class Held(val elapsedMs: Long) : RecordingUi

    /** Locked, or paused. [preview] is what is heard back of it. */
    class Panel(
        val elapsedMs: Long,
        val bars: List<Float>,
        val recording: Boolean,
        val canResume: Boolean,
        val preview: PreviewState?
    ) : RecordingUi {
        override fun toString(): String = "Panel(elapsedMs=$elapsedMs, recording=$recording, canResume=$canResume)"
    }
}

enum class PanelAction { Discard, Preview, Pause, Resume, Send }

/** "Discard voice message?": whether "Keep recording" records on, and "Discard" leaves the chat. */
data class Question(val goesOn: Boolean, val leaves: Boolean)

/** What the screen does once. */
sealed interface VoiceEffect {
    data class Haptic(val haptic: ZapHaptic) : VoiceEffect

    /** A sentence, with a way to the phone's [settings] for it. */
    data class Say(val words: Int, val settings: Boolean = false) : VoiceEffect

    data object AskPermission : VoiceEffect

    data object Leave : VoiceEffect
}

/** Recording in one chat (spec 029, "Recording"): the hold, the panel, and leaving with a recording. */
// One function for each thing that can happen to a recording.
@Suppress("TooManyFunctions")
internal class RecordingController(
    private val chat: ChatId,
    private val scope: CoroutineScope,
    private val parts: VoiceParts,
    private val reply: () -> String?,
    private val onSent: (UploadId, String?) -> Unit
) {
    private val channel = Channel<VoiceEffect>(Channel.BUFFERED)
    val effects: Flow<VoiceEffect> = channel.receiveAsFlow()

    /** This hold's own recording runs, and a lift of the finger sends it. */
    private var holding = false

    /** One that is there from before this screen has no finger on it. */
    private val locked = MutableStateFlow(true)
    private val asked = MutableStateFlow<Question?>(null)
    val question: StateFlow<Question?> = asked.asStateFlow()

    private val own: RecorderState get() = mine(parts.recorder.state.value)

    /** [state], if it is this chat's: another's recording is none here. */
    private fun mine(state: RecorderState): RecorderState = if (state.chat == chat) state else RecorderState.Idle

    /** There is a recording in this chat. */
    val active: Boolean get() = own != RecorderState.Idle

    val recording: StateFlow<RecordingUi> =
        combine(parts.recorder.state, parts.preview.state, locked) { state, preview, isLocked ->
            when (val now = mine(state)) {
                RecorderState.Idle -> RecordingUi.None

                is RecorderState.Recording ->
                    if (isLocked) panel(now) else RecordingUi.Held(now.elapsedMs)

                is RecorderState.Paused -> panel(now, preview?.takeIf { it.draft == now.draft })
            }
        }.stateIn(scope, SharingStarted.Eagerly, RecordingUi.None)

    private fun panel(now: RecorderState.Recording) =
        RecordingUi.Panel(now.elapsedMs, now.recent, recording = true, canResume = true, preview = null)

    private fun panel(now: RecorderState.Paused, preview: PreviewState?) = RecordingUi.Panel(
        now.elapsedMs,
        now.waveform.map { it / MOST },
        recording = false,
        canResume = now.reason != PauseReason.Cap,
        preview = preview
    )

    init {
        scope.launch {
            var before: PauseReason? = null
            parts.recorder.state.collect { state ->
                val now = mine(state) as? RecorderState.Paused
                if (now != null) {
                    // It stopped by itself: the hold is over, and lifting the finger sends nothing.
                    holding = false
                    locked.value = true
                }
                if (now?.reason == PauseReason.StorageFull && before != PauseReason.StorageFull) {
                    say(R.string.media_storage_full)
                }
                before = now?.reason
            }
        }
        scope.launch {
            // Another chat is asked for, by a notification: its shell waits for the answer here.
            parts.requests.asked.collect { if (it != null && it.chat != chat && active) ask(leaves = false) }
        }
    }

    private fun say(words: Int, settings: Boolean = false) {
        channel.trySend(VoiceEffect.Say(words, settings))
    }

    private fun feel(haptic: ZapHaptic) {
        channel.trySend(VoiceEffect.Haptic(haptic))
    }

    @Suppress("ReturnCount") // Each is a reason not to go on.
    fun onHold(event: HoldEvent, permission: Boolean) {
        if (event == HoldEvent.Down) return if (permission) begin() else ask()
        // The hold was over before the finger knew, or never began.
        if (!holding || own is RecorderState.Paused) return
        when (event) {
            HoldEvent.Down, is HoldEvent.Moved -> return

            HoldEvent.Released -> send()

            HoldEvent.Cancelled -> discard()

            HoldEvent.Locked -> {
                locked.value = true
                feel(ZapHaptic.SegmentTick)
            }
        }
        holding = false
    }

    private fun ask() {
        channel.trySend(VoiceEffect.AskPermission)
    }

    /** The microphone was refused; [forGood], only the phone's settings help. */
    fun onRefused(forGood: Boolean) = say(R.string.voice_allow_mic, settings = forGood)

    private fun begin() {
        holding = true
        locked.value = false
        scope.launch {
            val started = parts.recorder.start(chat, reply())
            if (started is StartResult.Started) return@launch feel(ZapHaptic.Confirm)
            holding = false
            locked.value = true
            say(if (started == StartResult.StorageFull) R.string.media_storage_full else R.string.voice_cant_record)
        }
    }

    private fun send() {
        val quote = reply()
        parts.preview.stop()
        // Begun now, and finished also when this chat is left in the same moment.
        val sending = parts.notes.send(chat, quote)
        scope.launch {
            when (val result = sending.await()) {
                is SendResult.Sent -> {
                    onSent(result.id, quote)
                    feel(ZapHaptic.Confirm)
                }

                SendResult.TooShort -> say(R.string.voice_too_short)

                SendResult.Nothing -> Unit
            }
        }
    }

    private fun discard() {
        parts.preview.stop()
        scope.launch { parts.recorder.discard() }
        feel(ZapHaptic.Reject)
    }

    fun onPanel(action: PanelAction) {
        when (action) {
            PanelAction.Discard -> discard()

            PanelAction.Send -> send()

            PanelAction.Pause -> pause()

            PanelAction.Resume -> resume()

            PanelAction.Preview -> {
                val now = own as? RecorderState.Paused ?: return
                if (parts.preview.state.value?.playing == true) parts.preview.pause() else parts.preview.play(now.draft)
            }
        }
    }

    /** Also when something lies over the chat, where the panel is not seen. */
    fun pause() {
        if (own is RecorderState.Recording) scope.launch { parts.recorder.pause() }
    }

    private fun resume() {
        parts.preview.stop()
        scope.launch { if (!parts.recorder.resume()) say(R.string.voice_cant_record) }
    }

    /** Back, or the arrow: true when there is a recording, and the question stands there now. */
    fun onLeave(): Boolean = active.also { if (it) ask(leaves = true) }

    private fun ask(leaves: Boolean) {
        if (asked.value == null) asked.value = Question(own is RecorderState.Recording, leaves)
        pause()
    }

    fun onAnswer(discard: Boolean) {
        val now = asked.value ?: return
        asked.value = null
        when {
            discard -> {
                discard()
                if (now.leaves) channel.trySend(VoiceEffect.Leave)
            }

            else -> {
                if (!now.leaves) parts.requests.drop()
                if (now.goesOn) resume()
            }
        }
    }

    /** The chat takes no messages any more. */
    fun onNotWritable() {
        if (!active) return
        asked.value = null
        discard()
    }

    /** The screen is gone, and nobody was asked. */
    fun onCleared() = parts.notes.leave(chat, reply())

    private companion object {
        const val MOST = 100f
    }
}
