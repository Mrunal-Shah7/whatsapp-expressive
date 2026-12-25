package com.xenostar.zapfast.core.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.xenostar.zapfast.core.model.CropRect
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PixelSize
import java.io.IOException
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val QUARTER = 90f
private const val QUARTERS = 4
private val Whole = CropRect(0f, 0f, 1f, 1f)

/** Decodes photos as they are sent and shown: upright, with the owner's edit, on white where they are see-through. */
internal object Photos {
    /**
     * [target] gives the size to end at from the size there is; null keeps it. Where the whole photo is needed first it
     * is decoded at [mostPixels] at the most. Throws [IOException] when it cannot be read.
     */
    @Throws(IOException::class)
    fun decode(
        source: ImageDecoder.Source,
        edit: PhotoEdit?,
        mostPixels: Long,
        target: ((PixelSize) -> PixelSize)?
    ): Bitmap {
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val whole = PixelSize(info.size.width, info.size.height)
            val size = if (edit == null && target != null) target(whole) else whole.capped(mostPixels)
            if (size != whole) decoder.setTargetSize(size.width, size.height)
        }
        // Only the picture: the brighter layer some phones add would be written as a second one.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) decoded.gainmap = null
        return decoded.then { edited(it, edit) }.then { shrunk(it, target) }.then(::onWhite)
    }

    /** Cut out and turned in one step: another whole photo in between would need as much memory again. */
    private fun edited(photo: Bitmap, edit: PhotoEdit?): Bitmap {
        val turns = (edit?.quarterTurns ?: 0) % QUARTERS
        // Where the owner's frame, drawn on the turned photo, lies on the photo as it is.
        val frame = (0 until turns).fold(edit?.crop ?: Whole) { crop, _ -> crop.turnedBack() }
        val left = (frame.left * photo.width).roundToInt().coerceIn(0, photo.width - 1)
        val top = (frame.top * photo.height).roundToInt().coerceIn(0, photo.height - 1)
        val right = (frame.right * photo.width).roundToInt().coerceIn(left + 1, photo.width)
        val bottom = (frame.bottom * photo.height).roundToInt().coerceIn(top + 1, photo.height)
        val turn = Matrix().apply { postRotate(-QUARTER * turns) }
        return Bitmap.createBitmap(photo, left, top, right - left, bottom - top, turn, true)
    }

    /** A quarter clockwise. */
    private fun CropRect.turnedBack() = CropRect(1 - bottom, left, 1 - top, right)

    private fun shrunk(photo: Bitmap, target: ((PixelSize) -> PixelSize)?): Bitmap {
        val size = target?.invoke(PixelSize(photo.width, photo.height)) ?: return photo
        return photo.scale(size.width, size.height)
    }

    /** JPEG has no see-through pixels: left alone they turn black (owner, 2026-12-22). */
    private fun onWhite(photo: Bitmap): Bitmap {
        if (!photo.hasAlpha()) return photo
        val opaque = createBitmap(photo.width, photo.height)
        Canvas(opaque).apply {
            drawColor(Color.WHITE)
            drawBitmap(photo, 0f, 0f, null)
        }
        return opaque
    }

    /** The next step, and the photo before it gone when it made a new one. */
    private inline fun Bitmap.then(step: (Bitmap) -> Bitmap): Bitmap = step(this).also { if (it !== this) recycle() }

    private fun PixelSize.capped(most: Long): PixelSize {
        val pixels = width.toLong() * height
        if (pixels <= most) return this
        val scale = sqrt(most.toDouble() / pixels)
        return PixelSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }
}
