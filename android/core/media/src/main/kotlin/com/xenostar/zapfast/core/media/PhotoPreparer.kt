// Android 12 and later read a photo's orientation themselves; the library lint asks for is for older ones.
@file:SuppressLint("ExifInterface")

package com.xenostar.zapfast.core.media

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ExifInterface
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.SendRules
import java.io.File
import java.io.IOException

private const val JPEG = "image/jpeg"
private const val HD_QUALITY = 92
private const val STANDARD_QUALITY = 82

/** A photo is decoded whole up to this size; about 256 MB of memory (owner, 2026-12-22). */
private const val MOST_PIXELS = 64_000_000L

/** Makes a photo ready (plan 028, "Photo preparation"): an upright JPEG that says nothing of where it was taken. */
internal class PhotoPreparer(private val space: FreeSpace = FreeSpace.Phone) {
    fun prepare(input: File, edit: PhotoEdit?, hd: Boolean, output: File): PrepareResult {
        val header = headerOf(input)
        val result = when {
            header == null -> PrepareResult.Failed(PrepareFailure.Unreadable)

            !space.holds(input.length(), output.absoluteFile.parentFile!!) ->
                PrepareResult.Failed(PrepareFailure.StorageFull)

            else -> made(input, header, edit, hd, output)
        }
        if (result !is PrepareResult.Ready) output.delete()
        return result
    }

    private fun made(input: File, header: Header, edit: PhotoEdit?, hd: Boolean, output: File): PrepareResult = try {
        copied(input, header, edit, hd, output) ?: encoded(input, edit, hd, output)
    } catch (error: IOException) {
        error.asFailure()
    } catch (_: OutOfMemoryError) {
        PrepareResult.Failed(PrepareFailure.Unreadable)
    }

    private class Header(val size: PixelSize, val mime: String?)

    private fun headerOf(input: File): Header? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(input.path, bounds)
        val size = PixelSize(bounds.outWidth, bounds.outHeight)
        return if (size.width > 0 && size.height > 0) Header(size, bounds.outMimeType) else null
    }

    /** The same picture without its details, where nothing else has to change; null where something has. */
    private fun copied(input: File, header: Header, edit: PhotoEdit?, hd: Boolean, output: File): PrepareResult? {
        val size = header.size
        val same = header.mime == JPEG && edit == null &&
            (hd || SendRules.photoTarget(size.width, size.height) == size) && isUpright(input)
        if (!same) return null
        val whole = input.inputStream().use { from -> output.outputStream().use { JpegCleaner.clean(from, it) } }
        return if (whole) ready(output, size) else null
    }

    private fun isUpright(input: File): Boolean {
        val orientation = ExifInterface(input)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        return orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED
    }

    private fun encoded(input: File, edit: PhotoEdit?, hd: Boolean, output: File): PrepareResult {
        val target: ((PixelSize) -> PixelSize)? = if (hd) null else ({ SendRules.photoTarget(it.width, it.height) })
        val photo = Photos.decode(ImageDecoder.createSource(input), edit, MOST_PIXELS, target)
        val size = PixelSize(photo.width, photo.height)
        val quality = if (hd) HD_QUALITY else STANDARD_QUALITY
        val written = output.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        photo.recycle()
        // The encoder says only that it could not write.
        return if (written) ready(output, size) else PrepareResult.Failed(PrepareFailure.StorageFull)
    }

    private fun ready(file: File, size: PixelSize) =
        PrepareResult.Ready(file, JPEG, document = false, size.width, size.height, seconds = null, file.length())
}
