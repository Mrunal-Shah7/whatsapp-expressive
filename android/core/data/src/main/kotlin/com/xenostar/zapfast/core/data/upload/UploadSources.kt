package com.xenostar.zapfast.core.data.upload

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.xenostar.zapfast.core.media.isStorageFull
import com.xenostar.zapfast.core.model.UploadFailure
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads what the owner picked: another app's content, or a file of ZapFast's own camera folder. */
interface UploadSources {
    /** Asks that [source] may still be read at its turn; false when it must be copied now, and is not held. */
    fun hold(source: String): Boolean

    /** A holder does not need it any more. The last one lets go of it; a file of ZapFast's own is deleted then. */
    fun release(source: String)

    /** Copies [source] to [to]; null when done. */
    suspend fun copy(source: String, to: File): UploadFailure?
}

@Singleton
class AndroidUploadSources
@Inject
constructor(@param:ApplicationContext private val context: Context) : UploadSources {
    /** How many hold each source: Android counts none, and letting go once lets go for all. */
    private val holders = mutableMapOf<String, Int>()

    @Synchronized
    override fun hold(source: String): Boolean {
        val uri = contentUri(source)
        val held = uri == null || try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            true
        } catch (_: SecurityException) {
            // A pasted picture's app lends it only for now.
            false
        }
        if (held) holders[source] = (holders[source] ?: 0) + 1
        return held
    }

    @Synchronized
    override fun release(source: String) {
        when (val held = holders[source]) {
            null -> Unit

            1 -> {
                holders -= source
                letGo(source)
            }

            else -> holders[source] = held - 1
        }
    }

    private fun letGo(source: String) {
        val uri = contentUri(source)
        if (uri == null) {
            File(source).delete()
            return
        }
        try {
            context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Taken back meanwhile.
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

    private fun contentUri(source: String): Uri? = source.toUri().takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}
