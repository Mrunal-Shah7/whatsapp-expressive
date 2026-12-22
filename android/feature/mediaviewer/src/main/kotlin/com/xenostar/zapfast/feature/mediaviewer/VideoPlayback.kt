package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

private val Speeds = listOf(1f, 1.5f, 2f, 0.5f)
private const val SEEK_MS = 10_000L

/** Media3's errors for a file that is there but that this phone cannot play: its container, or its streams. */
private val UnplayableErrors = setOf(
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
) + (PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED)

/** The player for the video at [path], from [startMs]; it plays at once only when [play]. */
@OptIn(UnstableApi::class)
internal fun videoPlayer(context: Context, path: String, startMs: Long, play: Boolean): ExoPlayer =
    ExoPlayer.Builder(context).setSeekBackIncrementMs(SEEK_MS).setSeekForwardIncrementMs(SEEK_MS).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true
        )
        setHandleAudioBecomingNoisy(true)
        setMediaItem(MediaItem.fromUri(File(path).toURI().toString()))
        if (startMs > 0) seekTo(startMs)
        prepare()
        playWhenReady = play
    }

/** What the player's controls show and do (spec 019, "The player"), over [player]. */
// The player's callbacks and one function per control.
@Suppress("TooManyFunctions")
@Stable
@OptIn(UnstableApi::class)
internal class VideoPlayback(val player: ExoPlayer, private val onEnded: () -> Unit) : Player.Listener {
    var playing by mutableStateOf(false)
        private set
    var position by mutableLongStateOf(player.currentPosition)
        private set
    var duration by mutableLongStateOf(0L)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var muted by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var size by mutableStateOf(VideoSize.UNKNOWN)
        private set
    private var seeking = false

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        // Scrubbing holds playback; the button keeps what it showed until the finger lifts.
        if (!seeking) playing = isPlaying
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        duration = player.duration.coerceAtLeast(0L)
        if (playbackState == Player.STATE_ENDED) onEnded()
    }

    /** A call takes the sound for a while: Media3 would play on by itself after it, which the spec rules out. */
    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) player.pause()
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        size = videoSize
    }

    override fun onPlayerError(error: PlaybackException) {
        failed = error.errorCode in UnplayableErrors
    }

    /** Reads where the video is, except while the owner's finger decides it. */
    fun tick() {
        if (!seeking) position = player.currentPosition
    }

    /** The finger is at [ms] on the seek bar: the picture follows. */
    fun seek(ms: Long) {
        if (!seeking) {
            seeking = true
            player.setScrubbingModeEnabled(true)
        }
        position = ms
        player.seekTo(ms)
    }

    fun seekFinished() {
        if (!seeking) return
        player.setScrubbingModeEnabled(false)
        seeking = false
        playing = player.isPlaying
    }

    /** Plays or pauses; at the end, plays again from the beginning. */
    fun toggle() {
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) player.pause() else player.play()
    }

    fun skip(forward: Boolean) {
        if (forward) player.seekForward() else player.seekBack()
        tick()
    }

    fun nextSpeed() {
        speed = Speeds[(Speeds.indexOf(speed) + 1) % Speeds.size]
        player.setPlaybackSpeed(speed)
    }

    fun toggleMute() {
        muted = !muted
        player.volume = if (muted) 0f else 1f
    }
}
