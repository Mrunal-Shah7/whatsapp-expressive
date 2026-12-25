package com.xenostar.zapfast.core.data.upload

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val UNKNOWN = "application/octet-stream"

/** What a picked file is: its type, size and name. */
fun interface PickedFiles {
    /** What cannot be read has size 0 and no name: it fails when its turn comes (spec 028, "Rules and edge cases"). */
    suspend fun read(source: String, origin: SendOrigin): SendItem
}

class AndroidPickedFiles
@Inject
constructor(@param:ApplicationContext private val context: Context) : PickedFiles {
    private class Facts(val name: String?, val size: Long?)

    override suspend fun read(source: String, origin: SendOrigin): SendItem = withContext(Dispatchers.IO) {
        val uri = source.toUri()
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) shared(uri, origin) else own(File(source), origin)
    }

    private fun shared(uri: Uri, origin: SendOrigin): SendItem {
        val facts = try {
            ask(uri)
        } catch (@Suppress("TooGenericExceptionCaught") _: RuntimeException) {
            // Another app answers, or fails to.
            null
        }
        val said = try {
            context.contentResolver.getType(uri)
        } catch (@Suppress("TooGenericExceptionCaught") _: RuntimeException) {
            null
        }
        // A type of no type, as some file apps give, says less than the name does.
        val mime = said?.takeIf { it != UNKNOWN } ?: typeOf(facts?.name) ?: UNKNOWN
        return SendItem(uri.toString(), mime, facts?.size ?: 0L, facts?.name, origin)
    }

    private fun ask(uri: Uri): Facts? {
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return context.contentResolver.query(uri, columns, null, null, null)?.use { row ->
            if (!row.moveToFirst()) return null
            val name = row.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val size = row.getColumnIndex(OpenableColumns.SIZE)
            Facts(
                name.takeIf { it >= 0 }?.let(row::getString)?.takeIf { it.isNotBlank() },
                size.takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)
            )
        }
    }

    /** What the camera made: its name is ZapFast's own, and says nothing. */
    private fun own(file: File, origin: SendOrigin) =
        SendItem(file.path, typeOf(file.name) ?: UNKNOWN, file.length(), fileName = null, origin)

    private fun typeOf(name: String?): String? {
        val extension = name?.substringAfterLast('.', "").orEmpty().lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    }
}
