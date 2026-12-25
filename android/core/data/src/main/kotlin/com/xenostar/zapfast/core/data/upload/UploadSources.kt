package com.xenostar.zapfast.core.data.upload

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import androidx.core.net.toUri
import com.xenostar.zapfast.core.media.isStorageFull
import com.xenostar.zapfast.core.model.UploadFailure
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BLOCK = 64 * 1024

/** Reads what the owner picked: another app's content, or a file of ZapFast's own camera folder. */
interface UploadSources {
    /** Asks that [source] may still be read at its turn; false when it must be copied now, and is not held. */
    fun hold(source: String): Boolean

    /** A holder does not need it any more. The last one lets go of it; a file of ZapFast's own is deleted then. */
    fun release(source: String)

    /** Nobody of an earlier run needs anything any more. */
    fun releaseAll()

    /** Copies [source] to [to]; null when done. A cancel ends the reading, also where another app is slow to answer. */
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

    /** Android keeps what an app may read over a restart, and nothing else here asks for it. */
    override fun releaseAll() {
        for (kept in context.contentResolver.persistedUriPermissions.toList()) letGo(kept.uri.toString())
    }

    override suspend fun copy(source: String, to: File): UploadFailure? = withContext(Dispatchers.IO) {
        val reading = Reading()
        val cancel = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                reading.stop()
            }
        }
        val failure = try {
            reading.open(source)?.use { input -> to.outputStream().use { copy(input, it) } }
                .let { if (it == null) UploadFailure.Unreadable else null }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            if (error.isStorageFull()) UploadFailure.StorageFull else UploadFailure.Unreadable
        } catch (@Suppress("TooGenericExceptionCaught") _: RuntimeException) {
            // The other app no longer lets it be read, or failed itself: it may throw anything.
            UploadFailure.Unreadable
        }
        // Stopped on purpose it is no failure.
        ensureActive()
        cancel.cancel()
        failure
    }

    private fun CoroutineScope.copy(from: InputStream, to: OutputStream) {
        val block = ByteArray(BLOCK)
        while (true) {
            ensureActive()
            val count = from.read(block)
            if (count < 0) break
            to.write(block, 0, count)
        }
    }

    /** What is being read, so that another thread can stop it: an app may take minutes to fetch a file. */
    private inner class Reading {
        private val signal = CancellationSignal()

        @Volatile private var input: InputStream? = null

        fun open(source: String): InputStream? {
            val uri = contentUri(source)
            val opened = if (uri == null) {
                File(source).inputStream()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r", signal)?.createInputStream()
            }
            return opened.also { input = it }
        }

        fun stop() {
            signal.cancel()
            try {
                input?.close()
            } catch (_: IOException) {
                // It is stopped either way.
            }
        }
    }

    private fun contentUri(source: String): Uri? = source.toUri().takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}
