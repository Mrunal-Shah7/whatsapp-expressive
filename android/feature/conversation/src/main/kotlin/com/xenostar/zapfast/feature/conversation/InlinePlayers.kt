package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the inline players should play now: the tapped video, then the GIFs on screen (plan 019, "Inline players"). */
data class InlineWants(val video: Pair<String, String>? = null, val gifs: List<Pair<String, String>> = emptyList())

/**
 * What plays among the bubbles on screen, [visible] from the lowest up: the tapped video, then the downloaded GIFs,
 * none of them under reduced motion ([reduce]), where they show their first frame (spec 019, "GIFs").
 */
internal fun inlineWants(items: List<ConvItem>, visible: List<String>, media: MediaUi, reduce: Boolean): InlineWants {
    val shown = items.filterIsInstance<ConvItem.Bubble>().associateBy { it.message.id }
    fun file(id: String, kind: MediaKind): Pair<String, String>? =
        (shown[id]?.message?.content as? MessageContent.Media)
            ?.takeIf { it.kind == kind && id !in media.undecodable }?.attachment?.path?.let { id to it }
    return InlineWants(
        video = media.playing?.takeIf { it in visible }?.let { file(it, MediaKind.Video) },
        gifs = if (reduce) emptyList() else visible.mapNotNull { file(it, MediaKind.Gif) }
    )
}

/**
 * At most [MAX_PLAYERS] players for the conversation, created on first use and released with the screen. The playing
 * video always has one, with sound, played once; GIFs take the rest, muted and looping. Pairs are (message id, path).
 * The video stops, with [onVideoStopped], at its end, when another app takes the sound and when the headphones go;
 * a GIF never takes the sound from another app.
 */
@Stable
internal class InlinePlayers(private val context: Context, private val onVideoStopped: () -> Unit) {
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
            player.setAudioAttributes(VideoSound, video)
            player.setHandleAudioBecomingNoisy(video)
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
        player.addListener(VideoStops(player, onVideoStopped))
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
        val VideoSound: AudioAttributes =
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
    }
}

private val SoundTaken = setOf(
    Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
    Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
)

/** Calls [onStopped] when [player]'s video, not a GIF, ends or loses its sound (spec 019, "Sound"). */
internal class VideoStops(private val player: Player, private val onStopped: () -> Unit) : Player.Listener {
    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) stopped()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady && reason in SoundTaken) stopped()
    }

    // A call: Media3 would play on by itself after it, which the spec rules out.
    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) {
            player.pause()
            stopped()
        }
    }

    private fun stopped() {
        if (player.repeatMode == Player.REPEAT_MODE_OFF) onStopped()
    }
}
