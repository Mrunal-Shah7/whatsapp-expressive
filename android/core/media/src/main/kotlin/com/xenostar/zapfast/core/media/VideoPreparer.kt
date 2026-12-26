package com.xenostar.zapfast.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.SendRules
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine

private const val MP4 = "video/mp4"
private const val BIT_RATE = 2_500_000
private const val MS_PER_SECOND = 1_000f
private const val HALF_TURN = 180

/** Makes an MP4 ready (plan 028, "Video preparation"): without its place, and at most 720p unless in HD. */
internal class VideoPreparer(
    private val context: Context,
    private val space: FreeSpace = FreeSpace.Phone,
    private val most: Long = SendRules.MAX_BYTES,
    private val shrinker: VideoShrinker = TransformerShrinker(context)
) {
    suspend fun prepare(input: File, hd: Boolean, output: File): PrepareResult {
        var done = false
        try {
            val result = try {
                made(input, hd, output)
            } catch (error: IOException) {
                error.asFailure()
            }
            done = result is PrepareResult.Ready
            return result
        } finally {
            // A cancel comes through here as well.
            if (!done) output.delete()
        }
    }

    private suspend fun made(input: File, hd: Boolean, output: File): PrepareResult {
        val size = factsOf(input)?.size
        return when {
            size == null -> PrepareResult.Failed(PrepareFailure.Unreadable)

            !space.holds(input.length(), output.absoluteFile.parentFile!!) ->
                PrepareResult.Failed(PrepareFailure.StorageFull)

            !hd && shrunk(input, size, output) -> finished(output)

            // It goes at its own size, if that is not too much.
            input.length() > most -> PrepareResult.Failed(PrepareFailure.TooLarge)

            else -> {
                input.copyTo(output, overwrite = true)
                finished(output)
            }
        }
    }

    private suspend fun shrunk(input: File, size: PixelSize, output: File): Boolean {
        val target = SendRules.videoTarget(size.width, size.height)
        return target != size && shrinker.shrink(input, min(target.width, target.height), output)
    }

    /** Takes the place out, after shrinking too: that can carry it over. */
    private fun finished(output: File): PrepareResult {
        Mp4Locations.remove(output)
        val facts = factsOf(output)
        val size = facts?.size
        return if (output.length() > most) {
            PrepareResult.Failed(PrepareFailure.TooLarge)
        } else {
            PrepareResult.Ready(
                output,
                MP4,
                document = false,
                size?.width,
                size?.height,
                facts?.seconds,
                output.length()
            )
        }
    }

    private class Facts(val size: PixelSize, val seconds: Int?)

    /** The size as it is seen, after its rotation; null when it is no video the phone can read. */
    private fun factsOf(video: File): Facts? {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(video.path)
            val width = reader.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val height = reader.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val turned = (reader.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0) % HALF_TURN != 0
            val length = reader.number(MediaMetadataRetriever.METADATA_KEY_DURATION)
            if (width == null || height == null) {
                null
            } else {
                Facts(
                    if (turned) PixelSize(height, width) else PixelSize(width, height),
                    length?.let { (it / MS_PER_SECOND).roundToInt() }
                )
            }
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") error: RuntimeException) {
            // What the reader throws for a file it does not understand.
            null
        } finally {
            reader.release()
        }
    }

    private fun MediaMetadataRetriever.number(key: Int): Int? = extractMetadata(key)?.toIntOrNull()
}

/** Encodes a video again with its shorter side at [shorter]; false when the phone cannot. */
internal fun interface VideoShrinker {
    suspend fun shrink(input: File, shorter: Int, output: File): Boolean
}

/** Media3's Transformer, which wants to be made, started and stopped on one thread: its own. */
@OptIn(UnstableApi::class)
internal class TransformerShrinker(private val context: Context) : VideoShrinker {
    override suspend fun shrink(input: File, shorter: Int, output: File): Boolean {
        val thread = HandlerThread("zapfast-video").apply { start() }
        val handler = Handler(thread.looper)
        try {
            return suspendCancellableCoroutine { waiting ->
                var transformer: Transformer? = null
                waiting.invokeOnCancellation {
                    handler.post {
                        transformer?.cancel()
                        output.delete()
                    }
                }
                handler.post {
                    if (!waiting.isActive) return@post
                    transformer = transformer(thread) { if (waiting.isActive) waiting.resume(it) }.also {
                        it.start(edited(input, shorter), output.path)
                    }
                }
            }
        } finally {
            // After what is posted already, the cancel included.
            thread.quitSafely()
        }
    }

    /** In ordinary colours: a brighter video would stay one, in a form not every phone plays. */
    private fun edited(input: File, shorter: Int): Composition {
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(input)))
            .setEffects(Effects(emptyList(), listOf(Presentation.createForShortSide(shorter))))
            .build()
        return Composition.Builder(EditedMediaItemSequence.Builder(item).build())
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
    }

    private fun transformer(thread: HandlerThread, done: (Boolean) -> Unit): Transformer {
        val settings = VideoEncoderSettings.Builder().setBitrate(BIT_RATE).build()
        return Transformer.Builder(context)
            .setLooper(thread.looper)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(
                DefaultEncoderFactory.Builder(context).setRequestedVideoEncoderSettings(settings).build()
            )
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) = done(true)

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) = done(false)
            })
            .build()
    }
}
