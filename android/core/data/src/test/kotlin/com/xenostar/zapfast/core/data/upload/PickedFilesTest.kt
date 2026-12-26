package com.xenostar.zapfast.core.data.upload

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** What a picked file is, as other apps tell it (spec 028, "Rules and edge cases"). */
@RunWith(AndroidJUnit4::class)
class PickedFilesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val files = AndroidPickedFiles(context)

    /** The last part of the address says how it answers. */
    class Others : ContentProvider() {
        override fun onCreate() = true

        override fun getType(uri: Uri): String? = when (uri.lastPathSegment) {
            "photo" -> "image/heic"
            "untyped" -> "application/octet-stream"
            "refused" -> throw SecurityException()
            else -> null
        }

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            arguments: Array<String>?,
            order: String?
        ): Cursor? {
            val row = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            when (uri.lastPathSegment) {
                "photo" -> row.addRow(arrayOf<Any?>("Beach.HEIC", 7L))
                "untyped" -> row.addRow(arrayOf<Any?>("Plan.PDF", null))
                "refused" -> throw SecurityException()
                "silent" -> return null
                else -> Unit
            }
            return row
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    }

    @Before
    fun answer() {
        Robolectric.setupContentProvider(Others::class.java, "others")
        for ((extension, mime) in mapOf("pdf" to "application/pdf", "mp4" to "video/mp4", "jpg" to "image/jpeg")) {
            shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping(extension, mime)
        }
    }

    private fun read(source: String, origin: SendOrigin = SendOrigin.Gallery): SendItem =
        runBlocking { files.read(source, origin) }

    @Test
    fun whatOtherAppsSay() {
        val photo = read("content://others/photo")
        assertEquals(listOf("image/heic", 7L, "Beach.HEIC"), listOf(photo.mime, photo.sizeBytes, photo.fileName))
        val untyped = read("content://others/untyped", SendOrigin.Document)
        assertEquals("by its name", "application/pdf", untyped.mime)
        assertEquals(0L to SendOrigin.Document, untyped.sizeBytes to untyped.origin)
    }

    @Test
    fun whatCannotBeReadIsStillAnItem() {
        for (source in listOf("refused", "silent", "empty")) {
            val item = read("content://others/$source")
            assertEquals(
                source,
                listOf("application/octet-stream", 0L, null),
                listOf(item.mime, item.sizeBytes, item.fileName)
            )
        }
    }

    @Test
    fun theCamerasFileHasNoName() {
        val video = File(context.cacheDir, "1234.mp4").apply { writeText("video") }
        val item = read(video.path, SendOrigin.Camera)
        assertEquals(listOf("video/mp4", 5L, null), listOf(item.mime, item.sizeBytes, item.fileName))
        assertEquals(video.path, item.source)
    }
}
