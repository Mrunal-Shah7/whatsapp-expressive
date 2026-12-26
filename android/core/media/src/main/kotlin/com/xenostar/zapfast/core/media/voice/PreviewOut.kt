package com.xenostar.zapfast.core.media.voice

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PreviewSound(val playing: Boolean, val positionMs: Long, val durationMs: Long)

/** Plays back a recording that is not sent yet, with a player of its own and no notification. On the main thread. */
interface PreviewOut {
    /** Null when nothing is loaded. */
    val state: StateFlow<PreviewSound?>

    /** Goes on where it was paused, when it is the same recording and it has not grown since. */
    fun play(path: String)

    fun pause()

    /** Lets the player go. */
    fun stop()
}

@Singleton
class ExoPreviewOut
@Inject
constructor(@param:ApplicationContext private val context: Context) : PreviewOut {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow<PreviewSound?>(null)
    override val state: StateFlow<PreviewSound?> = mutableState.asStateFlow()
    private var player: ExoPlayer? = null
    private var ticks: Job? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            // Back to its start, to be heard again.
            if (playbackState == Player.STATE_ENDED) {
                player?.pause()
                player?.seekTo(0)
            }
        }

        override fun onEvents(player: Player, events: Player.Events) = publish()

        override fun onPlayerError(error: PlaybackException) = stop()
    }

    override fun play(path: String) {
        val now = player ?: made(path).also { player = it }
        now.play()
        if (ticks?.isActive != true) {
            ticks = scope.launch {
                while (true) {
                    publish()
                    delay(Tick)
                }
            }
        }
    }

    private fun made(path: String): ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            false
        )
        .build()
        .apply {
            addListener(listener)
            setMediaItem(MediaItem.fromUri(File(path).toUri()))
            prepare()
        }

    override fun pause() {
        player?.pause()
        ticks?.cancel()
        publish()
    }

    override fun stop() {
        ticks?.cancel()
        player?.release()
        player = null
        mutableState.value = null
    }

    private fun publish() {
        val now = player ?: return
        mutableState.value = PreviewSound(
            playing = now.playWhenReady && now.playbackState != Player.STATE_ENDED,
            positionMs = now.currentPosition,
            durationMs = now.duration.takeIf { it != C.TIME_UNSET } ?: 0
        )
    }

    private companion object {
        val Tick = 50.milliseconds
    }
}
