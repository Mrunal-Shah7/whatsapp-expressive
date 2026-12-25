package com.xenostar.zapfast.core.data.upload

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.xenostar.zapfast.core.media.isStorageFull
import com.xenostar.zapfast.core.model.UploadFailure
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads what the owner picked: another app's content, or a file of ZapFast's own camera folder. */
interface UploadSources {
    /** Asks that [source] may still be read when its turn comes; false when it must be copied now. */
    fun hold(source: String): Boolean

    /** It is not needed any more. */
    fun release(source: String)

    /** Copies [source] to [to]; null when done. */
    suspend fun copy(source: String, to: File): UploadFailure?
}

class AndroidUploadSources
@Inject
constructor(@param:ApplicationContext private val context: Context) : UploadSources {
    override fun hold(source: String): Boolean {
        val uri = contentUri(source) ?: return true
        return try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            true
        } catch (_: SecurityException) {
            // A pasted picture's app lends it only for now.
            false
        }
    }

    override fun release(source: String) {
        val uri = contentUri(source)
        if (uri == null) {
            File(source).delete()
            return
        }
        try {
            context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Never held.
        }
    }

    override suspend fun copy(source: String, to: File): UploadFailure? = withContext(Dispatchers.IO) {
        try {
            val uri = contentUri(source)
            val from = if (uri == null) File(source).inputStream() else context.contentResolver.openInputStream(uri)
            if (from == null) {
                UploadFailure.Unreadable
            } else {
                from.use { input -> to.outputStream().use { input.copyTo(it) } }
                null
            }
        } catch (error: IOException) {
            if (error.isStorageFull()) UploadFailure.StorageFull else UploadFailure.Unreadable
        } catch (@Suppress("TooGenericExceptionCaught") _: RuntimeException) {
            // The other app no longer lets it be read, or failed itself: it may throw anything.
            UploadFailure.Unreadable
        }
    }

    private fun contentUri(source: String): Uri? =
        Uri.parse(source).takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}
