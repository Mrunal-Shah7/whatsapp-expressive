package com.xenostar.zapfast.core.data.media

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import com.xenostar.zapfast.core.data.ZoneProvider
import com.xenostar.zapfast.core.media.isStorageFull
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.SendRules
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "zapfast"
private const val OWN_FOLDER = "ZapFast"
private const val SPARE_BYTES = 10L * 1024 * 1024
private const val MOST_COPIES = 1_000

/** Saves through Android's MediaStore, which needs no permission for an app's own files (plan 028). */
@Singleton
class MediaStoreSaver
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val zones: ZoneProvider
) : MediaSaver {
    /** The shared storage's free space; replaced in tests. */
    internal var freeBytes: () -> Long =
        { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }

    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun save(
        path: String,
        kind: MediaKind,
        fileName: String?,
        mime: String,
        timeMs: Long
    ): SaveResult = withContext(Dispatchers.IO) {
        val name = nameOf(fileName, mime, timeMs)
        val file = File(path)
        when {
            isAppPackage(name, mime) -> SaveResult.Refused
            freeBytes() < file.length() + SPARE_BYTES -> SaveResult.StorageFull
            else -> write(file, Place.of(kind, mime), name, mime)
        }
    }

    private fun nameOf(fileName: String?, mime: String, timeMs: Long): String = SafeNames.clean(fileName) ?: run {
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { ".$it" }.orEmpty()
        SendRules.fallbackName(timeMs, zones.zone(), OWN_FOLDER) + extension
    }

    private fun write(file: File, place: Place, name: String, mime: String): SaveResult {
        val folder = "${place.folder}/$OWN_FOLDER"
        var row: Uri? = null
        val result = try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, unused(place.collection, folder, name))
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            row = resolver.insert(place.collection, values) ?: throw IOException("no row")
            val output = resolver.openOutputStream(row) ?: throw IOException("no output")
            output.use { to -> file.inputStream().use { it.copyTo(to) } }
            resolver.update(row, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            SaveResult.Saved(folder)
        } catch (error: IOException) {
            failed(error, if (error.isStorageFull()) SaveResult.StorageFull else SaveResult.Failed)
        } catch (@Suppress("TooGenericExceptionCaught") error: RuntimeException) {
            // MediaStore's own words for a name or type it does not take.
            failed(error, SaveResult.Failed)
        }
        if (result !is SaveResult.Saved) row?.let { resolver.delete(it, null, null) }
        return result
    }

    private fun failed(error: Exception, result: SaveResult): SaveResult {
        Log.w(TAG, "a file could not be saved: ${error.javaClass.simpleName}")
        return result
    }

    /** [name], or with a number when ZapFast saved one of that name there; MediaStore sees to those it did not save. */
    private fun unused(collection: Uri, folder: String, name: String): String {
        val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        val stem = name.removeSuffix(extension)
        return generateSequence(1) { it + 1 }
            .take(MOST_COPIES)
            .map { if (it == 1) name else "$stem ($it)$extension" }
            .firstOrNull { !isThere(collection, folder, it) } ?: name
    }

    private fun isThere(collection: Uri, folder: String, name: String): Boolean {
        val where = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        val columns = arrayOf(MediaStore.MediaColumns._ID)
        return resolver.query(collection, columns, where, arrayOf("$folder/", name), null)?.use { it.count > 0 } == true
    }

    /** The phone's list a file belongs to, and the folder in which the owner looks for it. */
    private class Place(val collection: Uri, val folder: String) {
        companion object {
            /** WhatsApp's GIFs are short videos: they lie with the pictures, but in the list of videos. */
            fun of(kind: MediaKind, mime: String): Place {
                val storage = MediaStore.VOLUME_EXTERNAL_PRIMARY
                val video = mime.startsWith("video/", ignoreCase = true)
                return when {
                    kind != MediaKind.Document && mime.startsWith("image/", ignoreCase = true) ->
                        Place(MediaStore.Images.Media.getContentUri(storage), Environment.DIRECTORY_PICTURES)

                    kind == MediaKind.Gif && video ->
                        Place(MediaStore.Video.Media.getContentUri(storage), Environment.DIRECTORY_PICTURES)

                    kind != MediaKind.Document && video ->
                        Place(MediaStore.Video.Media.getContentUri(storage), Environment.DIRECTORY_MOVIES)

                    else -> Place(MediaStore.Downloads.getContentUri(storage), Environment.DIRECTORY_DOWNLOADS)
                }
            }
        }
    }
}
