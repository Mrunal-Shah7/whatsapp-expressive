package com.xenostar.zapfast.core.media.voice

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ExecutionException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the notification says of what plays, and where a tap on it goes. [initials] null shows the person icon. */
data class NowPlaying(
    val title: String,
    val subtitle: String,
    val initials: String?,
    val tone: Int,
    val chat: String,
    val messageId: String
) {
    override fun toString(): String = "NowPlaying"
}

/**
 * The sound that is loaded. [messageId] tells which one, once the player has moved on to the next by itself. [playing]
 * stays true while it gets its first sound ready.
 */
data class OutState(
    val messageId: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val ended: Boolean
) {
    override fun toString(): String = "OutState(playing=$playing, ended=$ended)"
}

/** Holds the playback service: [ready] once it is there. */
internal interface ServiceLink {
    val ready: ListenableFuture<*>

    fun release()
}

/** ZapFast's one player for voice notes and audio files (change 029). On the main thread. */
interface AudioOut {
    /** Null when nothing is loaded: nothing was yet, it was stopped, closed from its notification, or it broke. */
    val state: StateFlow<OutState?>

    /** What could not be played: its file is damaged. Told before [state] says that nothing is loaded. */
    val errors: SharedFlow<NowPlaying>

    /** Puts [path] in place of what is loaded, or with [next] after it. */
    fun load(path: String, nowPlaying: NowPlaying, next: Boolean = false)

    fun play()

    fun pause()

    fun seekTo(ms: Long)

    fun stop()

    /** Faster or slower, at the same pitch. */
    fun setSpeed(factor: Float)

    /** At the ear, or back to the speaker or the headphones. */
    fun setEarpiece(on: Boolean)

    /** What was loaded to come next does not. */
    fun clearNext()

    /** Waits at the end of what plays instead of ending, while the next one is fetched. */
    fun holdAtEnd(hold: Boolean)
}

// One function for each of the interface's.
@Suppress("TooManyFunctions")
@OptIn(UnstableApi::class)
@Singleton
class ExoAudioOut
@Inject
constructor(@param:ApplicationContext private val context: Context) : AudioOut {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager = context.getSystemService(AudioManager::class.java)
    private val mutableState = MutableStateFlow<OutState?>(null)
    override val state: StateFlow<OutState?> = mutableState.asStateFlow()
    private val mutableErrors = MutableSharedFlow<NowPlaying>(extraBufferCapacity = 1)
    override val errors: SharedFlow<NowPlaying> = mutableErrors.asSharedFlow()

    /** The service's session is over this one. Kept for the app's life: it holds no decoder while it is stopped. */
    internal val player: ExoPlayer by lazy {
        ExoPlayer.Builder(context)
            // Who may sound is SoundFocus's to say: Media3 would go on by itself after a call.
            .setAudioAttributes(attributes(C.USAGE_MEDIA), false)
            .build()
            .also { it.addListener(listener) }
    }

    /** The service, and with it the notification, for as long as something is loaded. */
    private var service: ServiceLink? = null

    /** Connects to the service; replaced in tests. */
    internal var connect: () -> ServiceLink = {
        val name = ComponentName(context, VoicePlaybackService::class.java)
        val controller = MediaController.Builder(context, SessionToken(context, name)).buildAsync()
        object : ServiceLink {
            override val ready = controller

            override fun release() = MediaController.releaseFuture(controller)
        }
    }

    /** It plays, or is to play once the service is there; a pause before that counts. */
    private var wanted = false

    /** It waits at its end, as [holdAtEnd] asked. */
    private var held = false
    private var ticks: Job? = null
    private var loads = 0

    /** A run stays in one chat: its picture is drawn once. */
    private val pictures = LruCache<Pair<String?, Int>, ByteArray>(PICTURES)

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            wanted = playWhenReady
            held = !playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
        }

        /** What was heard goes: a headset's "previous" would bring it back behind the player card's back. */
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            held = false
            val at = player.currentMediaItemIndex
            if (at > 0) player.removeMediaItems(0, at)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            publish()
            if (player.isPlaying) tick() else ticks?.cancel()
        }

        /** A file that cannot be played: gone or damaged. */
        override fun onPlayerError(error: PlaybackException) {
            (player.currentMediaItem?.localConfiguration?.tag as? NowPlaying)?.let(mutableErrors::tryEmit)
            stop()
        }
    }

    override fun load(path: String, nowPlaying: NowPlaying, next: Boolean) {
        val item = MediaItem.Builder()
            // Other apps can read a session's id and extras: which chat and message it is stays in the tag, in ZapFast.
            .setMediaId("voice-${++loads}")
            .setUri(File(path).toUri())
            .setTag(nowPlaying)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(nowPlaying.title)
                    .setArtist(nowPlaying.subtitle)
                    .setArtworkData(
                        picture(nowPlaying),
                        MediaMetadata.PICTURE_TYPE_FRONT_COVER
                    )
                    .build()
            )
            .build()
        if (next) {
            // One at most: what was queued before is not next any more.
            val after = player.currentMediaItemIndex + 1
            player.replaceMediaItems(after, player.mediaItemCount, listOf(item))
        } else {
            held = false
            player.setMediaItem(item)
            player.prepare()
        }
        // At once: what was loaded before must not be taken for this one.
        publish()
    }

    private fun picture(of: NowPlaying): ByteArray = pictures[of.initials to of.tone]
        ?: InitialsBitmap.png(context, of.initials, of.tone).also { pictures.put(of.initials to of.tone, it) }

    override fun play() {
        wanted = true
        val link = service ?: connect().also { service = it }
        link.ready.addListener({
            // Paused, stopped or closed before the service was there.
            if (service !== link || !wanted) return@addListener
            try {
                link.ready.get()
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                player.play()
            } catch (_: ExecutionException) {
                // Without its notification it does not play.
                stop()
            }
        }, context.mainExecutor)
        publish()
    }

    override fun pause() {
        wanted = false
        player.pause()
        publish()
    }

    override fun seekTo(ms: Long) {
        held = false
        player.seekTo(ms)
    }

    override fun stop() {
        wanted = false
        held = false
        ticks?.cancel()
        player.stop()
        player.clearMediaItems()
        service?.release()
        service = null
        publish()
    }

    override fun setSpeed(factor: Float) = player.setPlaybackSpeed(factor)

    override fun setEarpiece(on: Boolean) {
        val earpiece = manager.availableCommunicationDevices
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        if (on && earpiece != null) {
            player.setAudioAttributes(attributes(C.USAGE_VOICE_COMMUNICATION), false)
            manager.setCommunicationDevice(earpiece)
        } else {
            manager.clearCommunicationDevice()
            player.setAudioAttributes(attributes(C.USAGE_MEDIA), false)
        }
    }

    override fun clearNext() {
        val after = player.currentMediaItemIndex + 1
        if (after < player.mediaItemCount) player.removeMediaItems(after, player.mediaItemCount)
    }

    override fun holdAtEnd(hold: Boolean) {
        player.pauseAtEndOfMediaItems = hold
    }

    private fun attributes(usage: Int) =
        AudioAttributes.Builder().setUsage(usage).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()

    private fun tick() {
        if (ticks?.isActive == true) return
        ticks = scope.launch {
            while (true) {
                delay(Tick)
                publish()
            }
        }
    }

    private fun publish() {
        val item = player.currentMediaItem
        val now = item?.localConfiguration?.tag as? NowPlaying
        // Stopped with something in it: its notification was swiped away, or a headset's stop key.
        val closed = player.playbackState == Player.STATE_IDLE
        mutableState.value = now?.takeUnless { closed }?.let {
            val length = player.duration.takeIf { it != C.TIME_UNSET } ?: 0
            OutState(
                messageId = it.messageId,
                playing = wanted && player.playbackState in sounding,
                positionMs = player.currentPosition,
                durationMs = length,
                // Held at its end it counts too: the next one is not there yet.
                ended = held || player.playbackState == Player.STATE_ENDED
            )
        }
    }

    private companion object {
        val Tick = 50.milliseconds
        const val PICTURES = 4
        val sounding = setOf(Player.STATE_BUFFERING, Player.STATE_READY)
    }
}
