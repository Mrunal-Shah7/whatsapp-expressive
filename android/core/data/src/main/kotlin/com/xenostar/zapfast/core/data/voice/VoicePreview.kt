package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.media.voice.PreviewOut
import com.xenostar.zapfast.core.media.voice.SoundFocus
import com.xenostar.zapfast.core.model.VoiceDraftId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

data class PreviewState(val draft: VoiceDraftId, val playing: Boolean, val positionMs: Long, val durationMs: Long)

/** Listening back to a paused recording before it is sent (spec 029, "The recording panel"). On the main thread. */
interface VoicePreview {
    /** Null when none was started. */
    val state: StateFlow<PreviewState?>

    /** Plays it, or goes on where it was paused. Does nothing when the phone does not give the sound. */
    fun play(draft: VoiceDraftId)

    fun pause()

    /** Before the recording goes on, is sent or is discarded. */
    fun stop()
}

@Suppress("LongParameterList")
@Singleton
class DefaultVoicePreview
@Inject
constructor(
    private val out: PreviewOut,
    private val focus: SoundFocus,
    private val sound: AppSound,
    private val drafts: VoiceDrafts,
    foreground: AppForeground,
    @ApplicationScope scope: CoroutineScope,
    @PlayerDispatcher dispatcher: CoroutineDispatcher
) : VoicePreview {
    private val mutableState = MutableStateFlow<PreviewState?>(null)
    override val state: StateFlow<PreviewState?> = mutableState.asStateFlow()
    private var draft: VoiceDraftId? = null
    private var sounding = false

    init {
        scope.launch(dispatcher) {
            out.state.collect { now ->
                mutableState.value =
                    now?.let { draft?.let { id -> PreviewState(id, now.playing, now.positionMs, now.durationMs) } }
                // It came to its end.
                if (now?.playing == false && sounding && heard) quiet()
                heard = now?.playing == true
            }
        }
        scope.launch(dispatcher) { focus.losses.collect { if (sounding) pause() } }
        scope.launch(dispatcher) {
            sound.owner.filter { it != null && it != SoundOwner.Preview }.collect { if (sounding) pause() }
        }
        scope.launch(dispatcher) { foreground.started.filter { !it }.collect { if (sounding) pause() } }
    }

    private var heard = false

    override fun play(draft: VoiceDraftId) {
        if (!focus.request(this)) return
        sounding = true
        sound.claim(SoundOwner.Preview)
        if (this.draft != draft) out.stop()
        this.draft = draft
        out.play(drafts.recording(draft).path)
    }

    override fun pause() {
        out.pause()
        quiet()
    }

    override fun stop() {
        out.stop()
        draft = null
        quiet()
    }

    private fun quiet() {
        if (!sounding) return
        sounding = false
        heard = false
        focus.abandon(this)
        sound.release(SoundOwner.Preview)
    }
}
