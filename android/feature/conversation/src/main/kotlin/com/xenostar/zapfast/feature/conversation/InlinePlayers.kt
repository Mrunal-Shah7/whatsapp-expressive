package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the inline players should play now: the tapped video, then the GIFs on screen (plan 019, "Inline players"). */
data class InlineWants(val video: Pair<String, String>? = null, val gifs: List<Pair<String, String>> = emptyList())

/**
 * At most [MAX_PLAYERS] players for the conversation, created on first use and released with the screen. The playing
 * video always has one, with sound, played once; GIFs take the rest, muted and looping. Pairs are (message id, path).
 */
@Stable
internal class InlinePlayers(private val context: Context, private val onVideoEnded: () -> Unit) {
    private val pool = mutableListOf<ExoPlayer>()

    /** Which message each player shows; read by the bubbles. */
    var assigned by mutableStateOf<Map<String, Player>>(emptyMap())
        private set

    private val frames = LruCache<String, Bitmap>(FRAME_CACHE)

    fun update(wants: InlineWants) {
        val wanted = buildList {
            wants.video?.let { add(Triple(it.first, it.second, true)) }
            wants.gifs.forEach { add(Triple(it.first, it.second, false)) }
        }.take(MAX_PLAYERS)
        val keep = assigned.filterKeys { id -> wanted.any { it.first == id } }
        val free = pool.filter { player -> player !in keep.values }.toMutableList()
        val next = keep.toMutableMap()
        for ((id, path, video) in wanted) {
            val player = (next[id] as? ExoPlayer) ?: (free.removeFirstOrNull() ?: newPlayer())
            if (id !in keep) {
                player.setMediaItem(MediaItem.fromUri(File(path).toURI().toString()))
                player.prepare()
            }
            player.volume = if (video) 1f else 0f
            player.repeatMode = if (video) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            player.playWhenReady = true
            next[id] = player
        }
        free.forEach {
            it.stop()
            it.clearMediaItems()
        }
        assigned = next
    }

    /** Where the video [id] has got to, for the full-screen button. */
    fun position(id: String): Long = assigned[id]?.currentPosition ?: 0L

    fun release() {
        pool.forEach { it.release() }
        pool.clear()
        assigned = emptyMap()
    }

    private fun newPlayer(): ExoPlayer = ExoPlayer.Builder(context).build().also { player ->
        player.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && player.repeatMode == Player.REPEAT_MODE_OFF) {
                        onVideoEnded()
                    }
                }
            }
        )
        pool += player
    }

    /** A video's or GIF's first frame, scaled to [width] pixels, while no player shows it. */
    suspend fun firstFrame(id: String, path: String, width: Int): Bitmap? {
        frames.get(id)?.let { return it }
        val frame = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(path)
                    retriever.getFrameAtTime(0)?.let { scaled(it, width) }
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
        frame?.let { frames.put(id, it) }
        return frame
    }

    private fun scaled(bitmap: Bitmap, width: Int): Bitmap {
        if (width <= 0 || bitmap.width <= width) return bitmap
        val height = (bitmap.height.toLong() * width / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private companion object {
        const val MAX_PLAYERS = 2
        const val FRAME_CACHE = 20
    }
}
