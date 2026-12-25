package com.xenostar.zapfast.feature.conversation.send

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

/**
 * The send preview's one player (spec 028): it plays a page's video without sound, so it takes none from another app;
 * at the end it goes back to the start and waits. Made on first use, released with the screen.
 */
@Stable
internal class PreviewPlayer(private val context: Context) {
    private var player: ExoPlayer? = null

    /** The item whose video it holds, once its button was tapped. */
    var item by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set

    /** What cannot be played keeps its picture, without the button. */
    var broken by mutableStateOf<Set<String>>(emptySet())
        private set
    val shown: Player? get() = player

    /** The playing video's width over its height, once known. */
    var shape by mutableStateOf<Float?>(null)
        private set

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            pause()
            player?.seekTo(0)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.height > 0) shape = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
        }

        override fun onPlayerError(error: PlaybackException) {
            item?.let { broken = broken + it }
            stop()
        }
    }

    fun toggle(id: String, source: String) {
        if (id == item && playing) return pause()
        val one = player ?: ExoPlayer.Builder(context).build().also {
            it.volume = 0f
            it.addListener(listener)
            player = it
        }
        if (id != item) {
            one.setMediaItem(MediaItem.fromUri(if (source.startsWith("/")) File(source).toURI().toString() else source))
            one.prepare()
            item = id
            shape = null
        }
        one.play()
        playing = true
    }

    fun pause() {
        player?.pause()
        playing = false
    }

    /** Another page is shown, or the item is gone. */
    fun stop() {
        pause()
        player?.stop()
        player?.clearMediaItems()
        item = null
        shape = null
    }

    fun release() {
        player?.release()
        player = null
        item = null
        playing = false
    }
}
