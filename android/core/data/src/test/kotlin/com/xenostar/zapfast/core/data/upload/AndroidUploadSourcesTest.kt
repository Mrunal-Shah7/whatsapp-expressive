package com.xenostar.zapfast.core.data.upload

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.UploadFailure
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric

private const val PICKED = "content://media/picked"

/** AC-19 (spec 028): what was picked stays readable for as long as anyone needs it, and no longer. */
@RunWith(AndroidJUnit4::class)
class AndroidUploadSourcesTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Another app's files; the address says how it answers. */
    class Cloud : ContentProvider() {
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = when (uri.lastPathSegment) {
            "there" -> {
                val file = File(context!!.cacheDir, "cloud").apply { writeText("picked") }
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }

            "refused" -> throw SecurityException()

            else -> throw FileNotFoundException()
        }

        override fun onCreate() = true

        override fun getType(uri: Uri): String? = null

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            arguments: Array<String>?,
            order: String?
        ): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sources = AndroidUploadSources(context)
    private val granted: Int get() = context.contentResolver.persistedUriPermissions.size

    @Test
    fun theLastHolderLetsGo() {
        assertTrue(sources.hold(PICKED) && sources.hold(PICKED))
        sources.release(PICKED)
        assertEquals("another still needs it", 1, granted)
        sources.release(PICKED)
        assertEquals(0, granted)
        sources.release(PICKED)
    }

    @Test
    fun aStartLetsGoOfWhatAnEarlierRunKept() {
        AndroidUploadSources(context).hold(PICKED)
        assertEquals(1, granted)
        sources.releaseAll()
        assertEquals(0, granted)
    }

    /** The camera's file, or a pasted picture's copy. */
    @Test
    fun anOwnFileGoesWithItsLastHolder() {
        val file = folder.newFile()
        assertTrue(sources.hold(file.path) && sources.hold(file.path))
        sources.release(file.path)
        assertTrue(file.exists())
        sources.release(file.path)
        assertFalse(file.exists())
    }

    @Test
    fun copies() = runBlocking {
        val to = File(folder.root, "to")
        val from = folder.newFile().apply { writeText("content") }
        assertNull(sources.copy(from.path, to))
        assertEquals("content", to.readText())
        Robolectric.setupContentProvider(Cloud::class.java, "cloud")
        assertNull(sources.copy("content://cloud/there", to))
        assertEquals("picked", to.readText())
        for (bad in listOf(
            "content://cloud/gone",
            "content://cloud/refused",
            "content://nobody/1",
            "${folder.root}/no"
        )) {
            assertEquals(bad, UploadFailure.Unreadable, sources.copy(bad, to))
        }
    }
}
