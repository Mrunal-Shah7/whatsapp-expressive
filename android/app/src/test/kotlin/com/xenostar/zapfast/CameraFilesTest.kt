package com.xenostar.zapfast

import android.content.Context
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.upload.AndroidCameraFiles
import com.xenostar.zapfast.core.data.upload.UploadFolder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** AC-3 (spec 028): the app's own provider lends the camera app a file to write. */
@RunWith(AndroidJUnit4::class)
class CameraFilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = AndroidCameraFiles(context, UploadFolder(context))

    /** FileProvider knows only "/" between folders: on Windows it finds none of them. CI runs these. */
    @Before
    fun whereFileProviderWorks() = assumeTrue(File.separatorChar == '/')

    @Test
    fun theCameraWritesToTheFile() {
        val file = files.next(video = false)
        assertEquals("content", file.uri.toUri().scheme)
        assertTrue(file.path.endsWith(".jpg"))
        context.contentResolver.openOutputStream(file.uri.toUri())!!.use { it.write(byteArrayOf(1, 2, 3)) }
        assertTrue(files.taken(file.path))
        assertEquals(3L, File(file.path).length())
        files.delete(file.path)
        assertFalse(File(file.path).exists())
    }

    @Test
    fun nothingTakenLeavesNothing() {
        val file = files.next(video = true)
        assertTrue(file.path.endsWith(".mp4"))
        assertFalse(files.taken(file.path))
        assertFalse(File(file.path).exists())
    }
}
