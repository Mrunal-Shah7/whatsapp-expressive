package com.xenostar.zapfast.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.heifwriter.HeifWriter
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Photos and videos drawn by the tests: no real one is in the repository. */
internal object Samples {
    /** Red, green, blue and yellow from the top left, clockwise: what a turn or a crop does can be seen. */
    val Corners = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
    private const val LATITUDE = 12.9716
    private const val LONGITUDE = 77.5946
    private const val NEAR = 60
    private const val WAIT_SECONDS = 120L
    private const val BUFFER = 4 * 1024 * 1024

    fun picture(width: Int, height: Int): Bitmap {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        val paint = Paint()
        val (midX, midY) = width / 2f to height / 2f
        fun part(color: Int, left: Float, top: Float, right: Float, bottom: Float) {
            paint.color = color
            canvas.drawRect(left, top, right, bottom, paint)
        }
        part(Corners[0], 0f, 0f, midX, midY)
        part(Corners[1], midX, 0f, width.toFloat(), midY)
        part(Corners[2], midX, midY, width.toFloat(), height.toFloat())
        part(Corners[3], 0f, midY, midX, height.toFloat())
        return picture
    }

    fun photo(file: File, width: Int, height: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG): File =
        file.apply { outputStream().use { picture(width, height).compress(format, 95, it) } }

    /** As newer phones take them; null when this one cannot write it. */
    fun heic(file: File, width: Int, height: Int): File? = try {
        HeifWriter.Builder(file.path, width, height, HeifWriter.INPUT_MODE_BITMAP).build().use {
            it.start()
            it.addBitmap(picture(width, height))
            it.stop(0)
        }
        file
    } catch (_: IllegalStateException) {
        null
    } catch (_: IOException) {
        null
    }

    /** Its place, camera and, unless upright, how to turn it. */
    fun describe(photo: File, orientation: Int = ExifInterface.ORIENTATION_NORMAL) = ExifInterface(photo).run {
        setLatLong(LATITUDE, LONGITUDE)
        setAttribute(ExifInterface.TAG_MODEL, "SECRET")
        setAttribute(ExifInterface.TAG_ORIENTATION, "$orientation")
        saveAttributes()
    }

    /** The colours in the four corners, from the top left, clockwise. */
    fun corners(photo: File): List<Int> {
        val picture = BitmapFactory.decodeFile(photo.path)
        val (x, y) = picture.width / 8 to picture.height / 8
        return listOf(x to y, picture.width - x to y, picture.width - x to picture.height - y, x to picture.height - y)
            .map { (atX, atY) -> nearest(picture.getPixel(atX, atY)) }
    }

    private fun nearest(color: Int): Int = (Corners + Color.WHITE + Color.BLACK).firstOrNull {
        abs(Color.red(it) - Color.red(color)) < NEAR && abs(Color.green(it) - Color.green(color)) < NEAR &&
            abs(Color.blue(it) - Color.blue(color)) < NEAR
    } ?: color

    /** A second of a still picture, as an MP4; null when this phone cannot encode that size. */
    @OptIn(UnstableApi::class)
    fun video(context: Context, folder: File, width: Int, height: Int): File? {
        val picture = photo(File(folder, "frame.jpg"), width, height)
        val output = File(folder, "sample-$width.mp4")
        val thread = HandlerThread("samples").apply { start() }
        val done = CountDownLatch(1)
        var made = false
        Handler(thread.looper).post {
            val item = MediaItem.Builder().setUri(Uri.fromFile(picture)).setImageDurationMs(1_000).build()
            val sized = Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
            Transformer.Builder(context)
                .setLooper(thread.looper)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        made = true
                        done.countDown()
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) = done.countDown()
                })
                .build()
                .start(
                    EditedMediaItem.Builder(item)
                        .setFrameRate(30)
                        .setEffects(Effects(emptyList(), listOf(sized)))
                        .build(),
                    output.path
                )
        }
        done.await(WAIT_SECONDS, TimeUnit.SECONDS)
        thread.quitSafely()
        // An encoder may choose a smaller size by itself.
        return output.takeIf { made && size(it) == width to height }
    }

    /** The same pictures with a place, as a phone's camera writes it. */
    fun withPlace(video: File, output: File): File {
        val reader = MediaExtractor().apply { setDataSource(video.path) }
        val writer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        writer.setLocation(LATITUDE.toFloat(), LONGITUDE.toFloat())
        reader.selectTrack(0)
        val track = writer.addTrack(reader.getTrackFormat(0))
        writer.start()
        val buffer = ByteBuffer.allocate(BUFFER)
        val info = MediaCodec.BufferInfo()
        while (true) {
            val size = reader.readSampleData(buffer, 0)
            if (size < 0) break
            val key = reader.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
            info.set(0, size, reader.sampleTime, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            writer.writeSampleData(track, buffer, info)
            reader.advance()
        }
        writer.stop()
        writer.release()
        reader.release()
        return output
    }

    fun size(video: File): Pair<Int?, Int?> = read(video) {
        extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() to
            extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
    }

    /** The type of each track. */
    fun tracks(video: File): List<String?> {
        val reader = MediaExtractor().apply { setDataSource(video.path) }
        return (0 until reader.trackCount).map { reader.getTrackFormat(it).getString(MediaFormat.KEY_MIME) }
            .also { reader.release() }
    }

    fun place(video: File): String? = read(video) { extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) }

    private fun <T> read(video: File, ask: MediaMetadataRetriever.() -> T): T {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(video.path)
            reader.ask()
        } finally {
            reader.release()
        }
    }
}
