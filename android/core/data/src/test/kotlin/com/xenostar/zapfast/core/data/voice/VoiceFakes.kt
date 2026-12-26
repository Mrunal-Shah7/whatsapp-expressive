package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.media.voice.AudioOut
import com.xenostar.zapfast.core.media.voice.EarRouter
import com.xenostar.zapfast.core.media.voice.NowPlaying
import com.xenostar.zapfast.core.media.voice.OutState
import com.xenostar.zapfast.core.media.voice.PcmSource
import com.xenostar.zapfast.core.media.voice.PcmStream
import com.xenostar.zapfast.core.media.voice.PreviewOut
import com.xenostar.zapfast.core.media.voice.PreviewSound
import com.xenostar.zapfast.core.media.voice.SoundFocus
import com.xenostar.zapfast.core.media.voice.Wav
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** A microphone that hears what the test [speak]s. */
internal class FakePcmSource : PcmSource {
    var available = true
    var opened = 0
    var closed = 0
    val silenced = MutableStateFlow(false)
    private val blocks = Channel<Float?>(Channel.UNLIMITED)

    fun speak(seconds: Double, level: Float = 0.5f) =
        repeat((seconds * Wav.RATE / Wav.BLOCK_SAMPLES).toInt()) { blocks.trySend(level) }

    /** The microphone ends by itself. */
    fun breakOff() {
        blocks.trySend(null)
    }

    override fun open(): PcmStream? {
        if (!available) return null
        opened++
        silenced.value = false
        return object : PcmStream {
            override val silenced = this@FakePcmSource.silenced

            override suspend fun read(block: FloatArray): Int {
                val level = blocks.receive() ?: return -1
                block.fill(level)
                return block.size
            }

            override fun close() {
                closed++
            }
        }
    }
}

internal class FakeSoundFocus : SoundFocus {
    var given = true
    var holder: Any? = null
    val held: Boolean get() = holder != null
    override val losses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun request(holder: Any): Boolean {
        if (given) this.holder = holder
        return given
    }

    override fun abandon(holder: Any) {
        if (this.holder === holder) this.holder = null
    }
}

internal class FakeForeground : AppForeground {
    override val started = MutableStateFlow(true)
}

/**
 * A player that plays only as far as the test says. Like the real one it says what a call did only [later], but for a
 * load and a stop.
 */
internal class FakeAudioOut : AudioOut {
    var later: (() -> Unit) -> Unit = { it() }

    /** Whether it says only later what it has loaded: the player must not take the one before for it. */
    var slowLoads = false
    override val state = MutableStateFlow<OutState?>(null)
    override val errors = MutableSharedFlow<NowPlaying>(extraBufferCapacity = 1)
    val loaded = mutableListOf<NowPlaying>()
    var next: NowPlaying? = null
    var factor = 0f
    var holds = false
    var atEar = false

    private fun put(item: NowPlaying, playing: Boolean) {
        loaded += item
        state.value = OutState(item.messageId, playing, 0, LENGTH, ended = false)
    }

    override fun load(path: String, nowPlaying: NowPlaying, next: Boolean) {
        val put = { put(nowPlaying, playing = false) }
        when {
            next -> this.next = nowPlaying
            slowLoads -> later(put)
            else -> put()
        }
    }

    override fun play() = change { it.copy(playing = true) }

    override fun pause() = change { it.copy(playing = false) }

    override fun seekTo(ms: Long) = change { it.copy(positionMs = ms) }

    private fun change(how: (OutState) -> OutState) = later { state.value = state.value?.let(how) }

    override fun stop() {
        state.value = null
        next = null
    }

    override fun setSpeed(factor: Float) {
        this.factor = factor
    }

    override fun setEarpiece(on: Boolean) {
        atEar = on
    }

    override fun clearNext() {
        next = null
    }

    override fun holdAtEnd(hold: Boolean) {
        holds = hold
    }

    /** What plays comes to its end, and the next one plays if it is there. */
    fun finish() {
        val following = next.also { next = null }
        if (following != null && !holds) {
            later { put(following, playing = true) }
        } else {
            change { it.copy(playing = false, positionMs = LENGTH, ended = true) }
        }
    }

    companion object {
        const val LENGTH = 5_000L
    }
}

/** A preview's player; the test says when it has come to its end. */
internal class FakePreviewOut : PreviewOut {
    override val state = MutableStateFlow<PreviewSound?>(null)
    val played = mutableListOf<String>()

    override fun play(path: String) {
        played += path
        state.value = PreviewSound(true, state.value?.positionMs ?: 0, 2_000)
    }

    override fun pause() {
        state.value = state.value?.copy(playing = false)
    }

    override fun stop() {
        state.value = null
    }

    fun finish() {
        state.value = PreviewSound(false, 0, 2_000)
    }
}

internal class FakeEar : EarRouter {
    override val atEar = MutableStateFlow(false)
    var listening = false

    override fun start() {
        listening = true
    }

    override fun stop() {
        listening = false
        atEar.value = false
    }
}
