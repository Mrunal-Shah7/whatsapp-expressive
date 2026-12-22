package com.xenostar.zapfast.sample

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import com.xenostar.zapfast.R
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.feature.mediaviewer.ViewerItem
import java.io.File
import java.time.Duration

private const val WIDTH = 1200
private const val HEIGHT = 900
private const val JPEG_QUALITY = 85

private val pictures =
    listOf(
        0xFF5E4024.toInt() to 0xFF8C6A45.toInt(),
        0xFF5C3F4A.toInt() to 0xFFD9A3BB.toInt(),
        0xFFEDBB93.toInt() to 0xFF6E3048.toInt()
    )

/** The host's made-up pictures and clip, in a cache folder of their own, deleted when the host closes. */
class SampleFiles(private val context: Context) {
    private val folder = File(context.cacheDir, "sample")

    val album: List<ViewerItem> by lazy {
        pictures.mapIndexed { index, (from, to) ->
            item("p$index", MediaKind.Photo, picture("p$index.jpg", from, to), "The view from last time", index)
        }
    }

    val video: ViewerItem by lazy {
        item("v0", MediaKind.Video, clip(), "Tiny goat at the farm", 0)
    }

    private fun item(id: String, kind: MediaKind, file: File, caption: String, index: Int) = ViewerItem(
        id = id,
        kind = kind,
        path = file.path,
        preview = null,
        mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
        fileName = null,
        caption = caption,
        sender = "Maya Rodriguez",
        timeMs = SampleChats.NOW.plus(Duration.ofMinutes(index.toLong())).toEpochMilli(),
        width = WIDTH,
        height = HEIGHT
    )

    private fun picture(name: String, from: Int, to: Int): File {
        val bitmap = createBitmap(WIDTH, HEIGHT)
        val paint =
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(), from, to, Shader.TileMode.CLAMP)
            }
        Canvas(bitmap).drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
        return file(name).apply { outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) } }
    }

    private fun clip(): File = file("clip.mp4").apply {
        context.resources.openRawResource(R.raw.sample_clip).use { from -> outputStream().use { from.copyTo(it) } }
    }

    private fun file(name: String): File {
        folder.mkdirs()
        return File(folder, name)
    }

    fun delete() {
        folder.deleteRecursively()
    }
}
