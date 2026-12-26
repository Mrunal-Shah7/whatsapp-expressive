package com.xenostar.zapfast.core.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.UploadKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val QUALITY = 80

/** Enough for a sharp preview of a small part of a photo, and little memory for thirty of them. */
private const val MOST_PIXELS = 4_000_000L

@Singleton
internal class AndroidPreviewMaker
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    PreviewMaker {
    override suspend fun make(source: String, kind: UploadKind, edit: PhotoEdit?, output: File, side: Int): PixelSize? =
        withContext(Dispatchers.IO) {
            val picture = try {
                when (kind) {
                    UploadKind.Photo -> photo(source, edit, side)
                    UploadKind.Video -> firstFrame(source, side)
                    UploadKind.Document, UploadKind.Voice -> null
                }
            } catch (_: IOException) {
                null
            } catch (_: OutOfMemoryError) {
                null
            } catch (@Suppress("TooGenericExceptionCaught") _: RuntimeException) {
                // A source that may no longer be read, or that the phone's reader does not understand.
                null
            }
            picture?.let { write(it, output) }
        }

    private fun photo(source: String, edit: PhotoEdit?, side: Int): Bitmap {
        val uri = contentUri(source)
        val from = if (uri == null) {
            ImageDecoder.createSource(File(source))
        } else {
            ImageDecoder.createSource(context.contentResolver, uri)
        }
        return Photos.decode(from, edit, MOST_PIXELS) { small(it, side) }
    }

    private fun firstFrame(source: String, side: Int): Bitmap? {
        val reader = MediaMetadataRetriever()
        return try {
            val uri = contentUri(source)
            if (uri == null) reader.setDataSource(source) else reader.setDataSource(context, uri)
            reader.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, side, side)
        } finally {
            reader.release()
        }
    }

    private fun write(picture: Bitmap, output: File): PixelSize? {
        val size = PixelSize(picture.width, picture.height)
        val written = try {
            output.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        } catch (_: IOException) {
            false
        }
        picture.recycle()
        if (!written) output.delete()
        return size.takeIf { written }
    }

    private fun contentUri(source: String): Uri? = source.toUri().takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }

    private fun small(size: PixelSize, side: Int): PixelSize {
        val longer = max(size.width, size.height)
        if (longer <= side) return size
        val scale = side.toDouble() / longer
        return PixelSize(
            (size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1)
        )
    }
}
