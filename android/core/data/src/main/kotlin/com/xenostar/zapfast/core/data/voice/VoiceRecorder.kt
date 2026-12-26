package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.media.isStorageFull
import com.xenostar.zapfast.core.media.voice.PcmSource
import com.xenostar.zapfast.core.media.voice.PcmStream
import com.xenostar.zapfast.core.media.voice.SoundFocus
import com.xenostar.zapfast.core.media.voice.Wav
import com.xenostar.zapfast.core.media.voice.WavWriter
import com.xenostar.zapfast.core.media.voice.rms
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.model.Waveform
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Why a recording stopped by itself; it waits in the panel. */
enum class PauseReason { Cap, Interrupted, StorageFull }

/** The recording under way (spec 029, "Recording"). */
sealed interface RecorderState {
    data object Idle : RecorderState

    /** [recent]: the loudness of the last blocks, 0 to 1, oldest first, for the moving waveform. */
    data class Recording(val draft: VoiceDraftId, val chat: ChatId, val elapsedMs: Long, val recent: List<Float>) :
        RecorderState {
        override fun toString(): String = "Recording(draft=$draft, elapsedMs=$elapsedMs)"
    }

    /** [waveform]: the bars of all of it so far. [reason] null when the owner paused it. */
    class Paused(
        val draft: VoiceDraftId,
        val chat: ChatId,
        val elapsedMs: Long,
        val waveform: ByteArray,
        val reason: PauseReason?
    ) : RecorderState {
        override fun toString(): String = "Paused(draft=$draft, elapsedMs=$elapsedMs, reason=$reason)"
    }
}

/** The chat of the recording there is. */
val RecorderState.chat: ChatId? get() = when (this) {
    RecorderState.Idle -> null
    is RecorderState.Recording -> chat
    is RecorderState.Paused -> chat
}

/** Whether a recording began, and why not. */
sealed interface StartResult {
    data class Started(val draft: VoiceDraftId) : StartResult

    /** No permission, no microphone, a call, or the recording cannot be written. */
    data object NoMicrophone : StartResult

    data object StorageFull : StartResult

    /** There is a recording already. */
    data object Busy : StartResult
}

/** What a stopped recording came to. */
sealed interface StopResult {
    /** Kept as [draft], to be sent. */
    class Kept(val draft: VoiceDraftId, val seconds: Int, val waveform: ByteArray) : StopResult {
        override fun toString(): String = "Kept(draft=$draft, seconds=$seconds)"
    }

    /** Under a second: gone, and the tip shows. */
    data object TooShort : StopResult

    data object Nothing : StopResult
}

/** Records voice notes, one at a time (change 029). Each call waits for the one before it. */
interface VoiceRecorder {
    val state: StateFlow<RecorderState>

    suspend fun start(chat: ChatId, quoteId: String?): StartResult

    suspend fun pause()

    /** Adds to the same recording; false without a microphone, or when it is as long as may be. */
    suspend fun resume(): Boolean

    /** Ends it, to be sent. */
    suspend fun stop(): StopResult

    suspend fun discard()
}

// One function for each step of a recording.
@Suppress("LongParameterList", "TooManyFunctions")
@Singleton
class DefaultVoiceRecorder
@Inject
constructor(
    private val source: PcmSource,
    private val focus: SoundFocus,
    private val sound: AppSound,
    private val foreground: AppForeground,
    private val drafts: VoiceDrafts,
    bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:VoiceDispatcher private val dispatcher: CoroutineDispatcher
) : VoiceRecorder {
    private val mutableState = MutableStateFlow<RecorderState>(RecorderState.Idle)
    override val state: StateFlow<RecorderState> = mutableState.asStateFlow()

    /** Every step of the owner's, and each pause by itself, one after the other. */
    private val turn = Mutex()

    /**
     * To its end, also when the screen that asked is gone meanwhile: else nobody would close the microphone. It takes
     * its turn before anything else, so that two steps go in the order they were asked for.
     */
    private fun <T> begun(block: suspend () -> T): Deferred<T> =
        scope.async(start = CoroutineStart.UNDISPATCHED) { turn.withLock { block() } }

    private suspend fun <T> step(block: suspend () -> T): T = begun(block).await()

    private class Session(val draft: VoiceDraftId, val chat: ChatId, val writer: WavWriter) {
        val levels = Levels()
        var listening: Listening? = null
        val elapsedMs: Long get() = writer.samples * MS / Wav.RATE
    }

    /** The microphone while it is open; [ended] says why it stopped by itself, and is cancelled to stop it. */
    private class Listening(val stream: PcmStream) {
        lateinit var ended: Deferred<PauseReason>
        lateinit var watch: Job
    }

    private var session: Session? = null

    init {
        scope.launch {
            bridge.state.map { (it as? CoreState.Running)?.link }
                .filter { it is LinkStatus.Unlinked || it == LinkStatus.LoggedOut }
                .collect { discard() }
        }
    }

    override suspend fun start(chat: ChatId, quoteId: String?): StartResult {
        val made = begun { begin(chat, quoteId) }
        return try {
            made.await()
        } catch (left: CancellationException) {
            // Nobody holds the mic any more: nothing listens on.
            scope.launch { (made.await() as? StartResult.Started)?.let { drop(it.draft) } }
            throw left
        }
    }

    private suspend fun drop(draft: VoiceDraftId) = step {
        session?.takeIf { it.draft == draft }?.let {
            halt(it)
            forget(it)
        } ?: Unit
    }

    @Suppress("ReturnCount") // Each is a reason not to record.
    private suspend fun begin(chat: ChatId, quoteId: String?): StartResult {
        if (session != null) return StartResult.Busy
        val stream = open() ?: return StartResult.NoMicrophone
        val made = try {
            withContext(dispatcher) {
                val draft = drafts.create(chat, quoteId)
                try {
                    Session(draft, chat, WavWriter(drafts.recording(draft)))
                } catch (error: IOException) {
                    drafts.delete(draft)
                    throw error
                }
            }
        } catch (error: IOException) {
            withContext(dispatcher) { stream.close() }
            letGo()
            return if (error.isStorageFull()) StartResult.StorageFull else StartResult.NoMicrophone
        }
        session = made
        listen(made, stream)
        return StartResult.Started(made.draft)
    }

    /** The sound and the microphone, or neither. */
    private suspend fun open(): PcmStream? {
        // First: whatever plays stops, and is not recorded.
        sound.claim(SoundOwner.Recording)
        val stream = if (focus.request(this)) withContext(dispatcher) { source.open() } else null
        if (stream == null) letGo()
        return stream
    }

    private fun letGo() {
        focus.abandon(this)
        sound.release(SoundOwner.Recording)
    }

    private fun listen(session: Session, stream: PcmStream) {
        val listening = Listening(stream)
        session.listening = listening
        show(session)
        listening.ended = scope.async(dispatcher) { record(session, listening) }
        listening.watch = scope.launch {
            launch { pauseItself(listening, listening.ended.await()) }
            merge(
                focus.losses,
                stream.silenced.filter { it }.map { },
                foreground.started.filter { !it }.map { },
                sound.owner.filter { it != SoundOwner.Recording }.map { }
            ).first()
            pauseItself(listening, PauseReason.Interrupted)
        }
    }

    /** Reads until it is cancelled, to the longest there may be, or until something breaks. */
    @Suppress("ReturnCount") // Each is a way it ends.
    private suspend fun record(session: Session, listening: Listening): PauseReason {
        val block = FloatArray(Wav.BLOCK_SAMPLES)
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = listening.stream.read(block)
                if (count <= 0) return PauseReason.Interrupted
                val room = (MOST_SAMPLES - session.writer.samples).coerceAtMost(count.toLong()).toInt()
                session.writer.append(block, room)
                session.levels.add(rms(block, room))
                show(session)
                if (session.writer.samples >= MOST_SAMPLES) return PauseReason.Cap
                if (session.levels.size % FLUSH_BLOCKS == 0) session.writer.flush()
            }
        } catch (error: IOException) {
            return if (error.isStorageFull()) PauseReason.StorageFull else PauseReason.Interrupted
        }
    }

    private fun show(session: Session) {
        mutableState.value =
            RecorderState.Recording(session.draft, session.chat, session.elapsedMs, session.levels.last(RECENT))
    }

    /** From a scope of its own: closing the microphone ends the watch that called this. */
    private fun pauseItself(listening: Listening, reason: PauseReason) {
        scope.launch {
            turn.withLock {
                // The owner was faster.
                session?.takeIf { it.listening === listening }?.let {
                    halt(it)
                    paused(it, reason)
                }
            }
        }
    }

    override suspend fun pause() = step {
        session?.takeIf { it.listening != null }?.let {
            halt(it)
            paused(it, null)
        } ?: Unit
    }

    /** Closes the microphone; other apps may sound again. What is recorded stays. */
    private suspend fun halt(session: Session) {
        val listening = session.listening ?: return
        session.listening = null
        listening.watch.cancel()
        listening.ended.cancelAndJoin()
        withContext(dispatcher) {
            listening.stream.close()
            // On a full phone the sizes stay old, and the recording is read to its end all the same.
            runCatching { session.writer.fixSizes() }
        }
        letGo()
    }

    /** Only for one that waits in the panel: a sent or discarded one must not show it for a moment. */
    private fun paused(session: Session, reason: PauseReason?) {
        val waveform = Waveform.fromLevels(session.levels.all())
        mutableState.value =
            RecorderState.Paused(session.draft, session.chat, session.elapsedMs, waveform, reason)
    }

    override suspend fun resume(): Boolean = step {
        val paused = session?.takeIf { it.listening == null && it.writer.samples < MOST_SAMPLES }
        val stream = paused?.let { open() }
        if (stream != null) listen(paused, stream)
        stream != null
    }

    override suspend fun stop(): StopResult = step { end() }

    @Suppress("ReturnCount") // One for each result.
    private suspend fun end(): StopResult {
        val ended = session ?: return StopResult.Nothing
        halt(ended)
        val samples = ended.writer.samples
        if (samples < Wav.RATE) {
            forget(ended)
            return StopResult.TooShort
        }
        val seconds = ((samples + Wav.RATE / 2) / Wav.RATE).toInt()
        val waveform = Waveform.fromLevels(ended.levels.all())
        withContext(dispatcher) { runCatching { ended.writer.close() } }
        // When this fails, the length is worked out from the recording at the next start.
        runCatching { drafts.finish(ended.draft, seconds, waveform) }
        session = null
        mutableState.value = RecorderState.Idle
        return StopResult.Kept(ended.draft, seconds, waveform)
    }

    override suspend fun discard() = step {
        session?.let {
            halt(it)
            forget(it)
        } ?: Unit
    }

    private suspend fun forget(session: Session) {
        withContext(dispatcher) { runCatching { session.writer.close() } }
        drafts.delete(session.draft)
        this.session = null
        mutableState.value = RecorderState.Idle
    }

    private companion object {
        const val MS = 1_000L

        /** Fifteen minutes (owner, spec question 4). */
        const val MOST_SAMPLES = 15L * 60 * Wav.RATE

        /** A second: what a kill may cost. */
        const val FLUSH_BLOCKS = 20
        const val RECENT = 64
    }
}

/** A growing list of loudness, without a box for each: eighteen thousand of them in fifteen minutes. */
private class Levels {
    private var values = FloatArray(1_024)

    @Volatile var size = 0
        private set

    @Synchronized
    fun add(level: Float) {
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = level
    }

    @Synchronized
    fun all(): FloatArray = values.copyOf(size)

    @Synchronized
    fun last(count: Int): List<Float> = values.copyOfRange((size - count).coerceAtLeast(0), size).asList()
}
