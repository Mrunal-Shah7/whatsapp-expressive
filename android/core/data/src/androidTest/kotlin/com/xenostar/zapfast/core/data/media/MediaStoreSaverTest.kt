package com.xenostar.zapfast.core.data.media

import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xenostar.zapfast.core.model.MediaKind
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val NAME = "zapfast-device-test"

/** AC-16 (spec 028), in the phone's own shared storage; what it saves there it deletes again. */
@RunWith(AndroidJUnit4::class)
class MediaStoreSaverTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = File(context.cacheDir, "saver-source")
    private val saver = MediaStoreSaver(context) { ZoneId.of("UTC") }
    private val files: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    @Before
    fun writeSource() {
        source.writeText("content")
    }

    /** Only this test's own files: the owner's cannot be deleted from here. */
    @After
    fun clean() {
        source.delete()
        saved().forEach { (id, _) -> context.contentResolver.delete(Uri.withAppendedPath(files, id), null, null) }
        assertEquals(emptyList<String>(), names())
    }

    private fun saved(): List<Pair<String, String>> {
        val columns = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DISPLAY_NAME
        )
        val where = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val found = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(files, columns, where, arrayOf("$NAME%"), null)?.use {
            while (it.moveToNext()) found += it.getString(0) to it.getString(1) + it.getString(2)
        }
        return found
    }

    private fun names(): List<String> = saved().map { it.second }.sorted()

    private fun save(kind: MediaKind, name: String?, mime: String) = runBlocking {
        saver.save(source.path, kind, name, mime, 0L)
    }

    @Test
    fun eachKindIntoItsFolderAndTwiceWithANumber() {
        repeat(2) {
            assertEquals(
                SaveResult.Saved("Pictures/ZapFast"),
                save(MediaKind.Photo, "$NAME.jpg", "image/jpeg")
            )
            assertEquals(SaveResult.Saved("Movies/ZapFast"), save(MediaKind.Video, "$NAME.mp4", "video/mp4"))
            assertEquals(SaveResult.Saved("Pictures/ZapFast"), save(MediaKind.Gif, "$NAME-gif.mp4", "video/mp4"))
            assertEquals(
                SaveResult.Saved("Download/ZapFast"),
                save(MediaKind.Document, "$NAME.pdf", "application/pdf")
            )
        }
        assertEquals(
            listOf(
                "Download/ZapFast/$NAME (2).pdf",
                "Download/ZapFast/$NAME.pdf",
                "Movies/ZapFast/$NAME (2).mp4",
                "Movies/ZapFast/$NAME.mp4",
                "Pictures/ZapFast/$NAME (2).jpg",
                "Pictures/ZapFast/$NAME-gif (2).mp4",
                "Pictures/ZapFast/$NAME-gif.mp4",
                "Pictures/ZapFast/$NAME.jpg"
            ),
            names()
        )
        for ((id, _) in saved()) {
            val content = context.contentResolver.openInputStream(Uri.withAppendedPath(files, id))!!
            assertEquals("content", content.use { String(it.readBytes()) })
        }
    }

    /** A picture sent as a document is one. */
    @Test
    fun aDocumentIsADocument() {
        assertEquals(SaveResult.Saved("Download/ZapFast"), save(MediaKind.Document, "$NAME.jpg", "image/jpeg"))
    }

    @Test
    fun aNameCannotLeadElsewhere() {
        save(MediaKind.Document, "$NAME/../../\u202Efdp.pdf", "application/pdf")
        assertEquals(listOf("Download/ZapFast/$NAME....fdp.pdf"), names())
    }

    @Test
    fun appPackagesAreRefused() {
        assertEquals(SaveResult.Refused, save(MediaKind.Document, "$NAME.apk", "application/zip"))
        assertEquals(SaveResult.Refused, save(MediaKind.Document, "$NAME.apk. ", "application/zip"))
        assertEquals(
            SaveResult.Refused,
            save(MediaKind.Document, NAME, "application/vnd.android.package-archive")
        )
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun aFullPhoneIsStorageFull() {
        saver.freeBytes = { 10L * 1024 * 1024 }
        assertEquals(SaveResult.StorageFull, save(MediaKind.Photo, "$NAME.jpg", "image/jpeg"))
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun aFileThatIsGoneLeavesNothing() {
        source.delete()
        assertEquals(SaveResult.Failed, save(MediaKind.Photo, "$NAME.jpg", "image/jpeg"))
        assertEquals(emptyList<String>(), names())
    }
}
