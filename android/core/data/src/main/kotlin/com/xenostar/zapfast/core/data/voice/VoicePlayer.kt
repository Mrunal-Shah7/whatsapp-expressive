package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.media.voice.AudioOut
import com.xenostar.zapfast.core.media.voice.EarRouter
import com.xenostar.zapfast.core.media.voice.NowPlaying
import com.xenostar.zapfast.core.media.voice.OutState
import com.xenostar.zapfast.core.media.voice.SoundFocus
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceSpeed
import com.xenostar.zapfast.core.model.initialsOf
import java.io.File
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A downloaded voice note or audio file, to be played. [played] and [sender] decide about its played receipt. */
data class Playable(
    val chat: ChatId,
    val messageId: String,
    val sender: String,
    val kind: MediaKind,
    val path: String,
    val durationMs: Long,
    val played: Boolean,
    val fromMe: Boolean
) {
    val key: MediaKey get() = MediaKey(chat, messageId)

    /** An own voice note that is still being sent. */
    val unsent: UploadId? get() = messageId.takeIf { it.startsWith(UNSENT) }?.let { UploadId(it.removePrefix(UNSENT)) }

    companion object {
        private const val UNSENT = "u:"

        /** Its id while it is no message yet. Nothing can go to it. */
        fun idOf(upload: UploadId): String = UNSENT + upload.value

        fun isUnsent(messageId: String): Boolean = messageId.startsWith(UNSENT)
    }

    override fun toString(): String = "Playable(kind=$kind, played=$played, fromMe=$fromMe)"
}

/** What plays, or is paused part-way. */
data class VoicePlayback(
    val chat: ChatId,
    val messageId: String,
    val kind: MediaKind,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val speed: VoiceSpeed,
    val earpiece: Boolean,
    /** The chat's name, as its notification has it. */
    val title: String = ""
) {
    override fun toString(): String = "VoicePlayback(kind=$kind, playing=$playing, earpiece=$earpiece)"
}

/** Plays voice notes and audio files, one at a time, in and out of their chat (spec 029). On the main thread. */
interface VoicePlayer {
    /** Null when nothing plays or is paused. */
    val state: StateFlow<VoicePlayback?>

    /** What could not be played, as its file is damaged. */
    val failures: SharedFlow<MediaKey>

    /**
     * Plays [item], from [fromMs] if given; goes on when it is the one that is paused. A file gone from the phone is
     * downloaded first.
     */
    fun play(item: Playable, fromMs: Long? = null)

    /** Goes on with what is paused. */
    fun resume()

    fun pause()

    fun seekTo(ms: Long)

    fun stop()

    /** For all voice notes of [chat], also the one that plays; audio files have no speed. */
    fun setSpeed(chat: ChatId, speed: VoiceSpeed)
}

/** The main thread, a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PlayerDispatcher

// One function for each thing that can happen to what plays.
@Suppress("LongParameterList", "TooManyFunctions")
@Singleton
class DefaultVoicePlayer
@Inject
constructor(
    private val out: AudioOut,
    private val focus: SoundFocus,
    private val ear: EarRouter,
    private val sound: AppSound,
    private val run: VoiceRun,
    private val chats: ChatRepository,
    private val media: MediaRepository,
    private val visibleChat: VisibleChat,
    private val foreground: AppForeground,
    private val bridge: CoreBridge,
    uploads: UploadRepository,
    @param:VoiceDispatcher private val files: CoroutineDispatcher,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:PlayerDispatcher private val dispatcher: CoroutineDispatcher
) : VoicePlayer {
    private val mutableState = MutableStateFlow<VoicePlayback?>(null)
    override val state: StateFlow<VoicePlayback?> = mutableState.asStateFlow()
    private val mutableFailures = MutableSharedFlow<MediaKey>(extraBufferCapacity = 1)
    override val failures: SharedFlow<MediaKey> = mutableFailures.asSharedFlow()

    /** Whether a file is still there; replaced in tests. */
    internal var fileExists: (String) -> Boolean = { File(it).exists() }

    private var current: Playable? = null

    /** Loaded to come after [current]. */
    private var queued: Playable? = null

    /** The next one is being fetched: [current] waits at its end for it. */
    private var fetching = false

    /** [current] was deleted: only what follows it is still wanted. */
    private var deleted = false
    private var ahead: Job? = null

    /** What was tapped, until its file is looked at and there. */
    private var starting: Job? = null

    /** Speeds asked for that the chat list does not have yet. */
    private val asked = mutableMapOf<ChatId, VoiceSpeed>()
    private var speed = VoiceSpeed.Normal

    /** The sound is ours: false while paused. */
    private var sounding = false
    private var wasPlaying = false

    init {
        scope.launch(dispatcher) { out.state.collect(::onOut) }
        scope.launch(dispatcher) { focus.losses.collect { pause() } }
        scope.launch(dispatcher) { ear.atEar.collect { publish() } }
        scope.launch(dispatcher) {
            sound.owner.filter { it != null && it != current?.let(::owner) }.collect {
                starting?.cancel()
                stop()
            }
        }
        scope.launch(dispatcher) {
            // Another chat was opened; none on screen stops nothing.
            visibleChat.chat.filter { it != null && it != current?.chat }.collect {
                starting?.cancel()
                stop()
            }
        }
        scope.launch(dispatcher) {
            uploads.uploads.collect { all ->
                val id = current?.unsent ?: return@collect
                val state = all.firstOrNull { it.id == id }?.state
                // It is sent, and its recording goes.
                if (state == null || state is UploadState.Sending) stop()
            }
        }
        scope.launch(dispatcher) {
            out.errors.collect { mutableFailures.tryEmit(MediaKey(ChatId(it.chat), it.messageId)) }
        }
        scope.launch(dispatcher) {
            chats.chats.collect { list -> list?.forEach { if (asked[it.id] == it.voiceSpeed) asked -= it.id } }
        }
        scope.launch(dispatcher) { media.gone.collect(::onGone) }
        scope.launch(dispatcher) {
            bridge.state.map { (it as? CoreState.Running)?.link }
                .filter { it is LinkStatus.Unlinked || it == LinkStatus.LoggedOut }
                .collect { stop() }
        }
    }

    /** [current] is over: never what the player says of the one before it. */
    private val over: Boolean
        get() = deleted || out.state.value?.let { it.ended && it.messageId == current?.messageId } == true

    private fun owner(item: Playable): SoundOwner =
        if (item.kind == MediaKind.Voice) SoundOwner.Voice(item.key) else SoundOwner.Audio(item.key)

    override fun play(item: Playable, fromMs: Long?) {
        if (item.key == current?.key) {
            fromMs?.let(out::seekTo)
            resume()
            return
        }
        starting?.cancel()
        starting = scope.launch(dispatcher) {
            val here = withFile(item) ?: return@launch
            forgetNext()
            // A call has the sound: nothing starts, and what was paused is left alone.
            if (take(here)) begin(here, fromMs)
        }
    }

    /** [item] with a file that is there, downloaded again if need be; null when it cannot be had. */
    private suspend fun withFile(item: Playable): Playable? = when {
        withContext(files) { fileExists(item.path) } -> item

        item.unsent != null -> null

        else -> {
            media.fileMissing(item.key, item.path)
            media.fetch(item.key, background = isAway(item.chat))?.let { item.copy(path = it) }
        }
    }

    /** Nobody sees the chat. */
    private fun isAway(chat: ChatId): Boolean = visibleChat.chat.value != chat || !foreground.started.value

    /** The sound for [item]; false when the phone does not give it. */
    private fun take(item: Playable): Boolean {
        if (!focus.request(this)) return false
        sounding = true
        val before = current
        current = item
        sound.claim(owner(item))
        if (before != null && before.kind != item.kind) ear.stop()
        if (item.kind == MediaKind.Voice) ear.start()
        return true
    }

    private fun begin(item: Playable, fromMs: Long? = null) {
        deleted = false
        wasPlaying = false
        out.holdAtEnd(false)
        out.load(item.path, nowPlaying(item))
        speed = speedOf(item)
        out.setSpeed(speed.factor)
        fromMs?.let(out::seekTo)
        out.play()
        started(item)
    }

    /** [item] makes its first sound: here, or because the player went on to it. */
    private fun started(item: Playable) {
        if (item.kind == MediaKind.Voice) {
            run.hold(item.chat)
            if (!item.fromMe && !item.played) bridge.markPlayed(item.chat, item.messageId, item.sender)
            lookAhead(item)
        } else {
            run.letGo()
        }
        publish()
    }

    /** Finds what follows [item], and has it ready before [item] ends; again when the chat changes meanwhile. */
    private fun lookAhead(item: Playable) {
        ahead?.cancel()
        ahead = scope.launch(dispatcher) {
            run.after(item.chat, item.messageId).map { it.message }.collectLatest { next ->
                if (next?.id == queued?.messageId && !fetching) return@collectLatest
                queued = null
                out.clearNext()
                if (next == null) nothingFollows() else follow(next)
            }
        }
    }

    private suspend fun follow(next: ChatMessage) {
        val content = next.content as MessageContent.Media
        fetching = true
        out.holdAtEnd(true)
        val key = MediaKey(next.chat, next.id)
        val had = content.attachment.path
        val path = had?.takeIf { withContext(files) { fileExists(it) } } ?: run {
            if (had != null) media.fileMissing(key, had)
            media.fetch(key, background = isAway(next.chat))
        }
        if (path == null) return nothingFollows()
        fetching = false
        val item = Playable(
            next.chat,
            next.id,
            next.sender,
            content.kind,
            path,
            content.lengthMs,
            played = false,
            fromMe = false
        )
        if (over) {
            moveOn(item)
        } else {
            queued = item
            out.load(path, nowPlaying(item), next = true)
            out.holdAtEnd(false)
        }
    }

    private fun nothingFollows() {
        fetching = false
        out.holdAtEnd(false)
        if (over) stop()
    }

    /** From a job of its own: beginning the next one ends the search that found it. */
    private fun moveOn(item: Playable) {
        scope.launch(dispatcher) { goTo(item) }
    }

    private fun goTo(item: Playable) {
        if (current != null && take(item)) begin(item) else stop()
    }

    private fun forgetNext() {
        ahead?.cancel()
        ahead = null
        fetching = false
        queued = null
        out.clearNext()
    }

    private fun onOut(now: OutState?) {
        val item = current ?: return
        val next = queued
        when {
            // Closed from its notification, or it could not be played.
            now == null -> stop()

            next != null && now.messageId == next.messageId -> {
                queued = null
                wasPlaying = now.playing
                current = next
                sound.claim(owner(next))
                started(next)
            }

            now.messageId != item.messageId -> Unit

            // The next one came in the very moment this one ended, which waited for it.
            now.ended && next != null -> goTo(next.also { forgetNext() })

            now.ended -> if (fetching) publish() else stop()

            else -> {
                if (now.playing != wasPlaying) heard(now.playing, item)
                publish()
            }
        }
    }

    /** The notification or a headset played or paused it: the sound and the ear follow. */
    private fun heard(playing: Boolean, item: Playable) {
        wasPlaying = playing
        when {
            // A deleted one is never heard again.
            playing && deleted -> out.pause()

            playing && !sounding -> if (!take(item)) out.pause()

            !playing && sounding -> quiet()
        }
    }

    private fun quiet() {
        sounding = false
        ear.stop()
        focus.abandon(this)
    }

    override fun resume() {
        val item = current?.takeUnless { deleted } ?: return
        if (take(item)) out.play()
    }

    override fun pause() {
        if (current == null) return
        // It waits for the next one at its own end: there is nothing to go on with.
        if (over) return stop()
        out.pause()
        if (sounding) quiet()
        publish()
    }

    override fun seekTo(ms: Long) {
        if (current != null) out.seekTo(ms)
    }

    override fun stop() {
        starting?.cancel()
        val item = current ?: return
        forgetNext()
        current = null
        deleted = false
        wasPlaying = false
        out.stop()
        out.holdAtEnd(false)
        if (sounding) quiet()
        run.letGo()
        sound.release(owner(item))
        publish()
    }

    override fun setSpeed(chat: ChatId, speed: VoiceSpeed) {
        asked[chat] = speed
        bridge.setVoiceSpeed(chat, speed)
        if (current?.let { it.chat == chat && it.kind == MediaKind.Voice } != true) return
        this.speed = speed
        out.setSpeed(speed.factor)
        publish()
    }

    /** Deleted while it plays: it stops, and the run goes on. */
    private fun onGone(gone: MediaGone) {
        val item = current?.takeIf { it.chat == gone.chat } ?: return
        when (gone) {
            is MediaGone.Message -> if (gone.key == item.key) {
                val next = queued
                when {
                    !sounding -> stop()

                    next != null -> goTo(next.also { forgetNext() })

                    // Silent until it is there, or known not to come.
                    fetching -> {
                        deleted = true
                        out.pause()
                    }

                    else -> stop()
                }
            }

            is MediaGone.Cleared -> stop()

            is MediaGone.Back -> Unit
        }
    }

    private fun publish() {
        val item = current
        val now = out.state.value?.takeIf { it.messageId == item?.messageId }
        mutableState.value = item?.let {
            VoicePlayback(
                chat = it.chat,
                messageId = it.messageId,
                kind = it.kind,
                playing = now?.playing ?: sounding,
                positionMs = now?.positionMs ?: 0,
                durationMs = now?.durationMs?.takeIf { length -> length > 0 } ?: it.durationMs,
                speed = speed,
                earpiece = ear.atEar.value,
                title = titleOf(it)
            )
        }
    }

    private fun speedOf(item: Playable): VoiceSpeed = when (item.kind) {
        MediaKind.Voice ->
            asked[item.chat] ?: chats.chats.value?.firstOrNull { it.id == item.chat }?.voiceSpeed ?: VoiceSpeed.Normal

        else -> VoiceSpeed.Normal
    }

    private fun nameOf(chat: ChatId): String? = chats.chats.value?.firstOrNull { it.id == chat }?.name
        ?: bridge.contacts.value[chat.value]?.let { it.fullName ?: it.pushName }

    private fun whatIs(item: Playable): String = if (item.kind == MediaKind.Voice) VOICE else AUDIO

    private fun titleOf(item: Playable): String = nameOf(item.chat) ?: whatIs(item)

    private fun nowPlaying(item: Playable): NowPlaying = NowPlaying(
        titleOf(item),
        whatIs(item),
        nameOf(item.chat)?.let(::initialsOf),
        item.chat.value.hashCode(),
        item.chat.value,
        item.messageId
    )

    private companion object {
        /** The notification's words; the app is in English only (PRD). */
        const val VOICE = "Voice message"
        const val AUDIO = "Audio"
    }
}

/** Its length as its message says it. */
val MessageContent.Media.lengthMs: Long get() = (attachment.seconds ?: 0) * 1_000L
