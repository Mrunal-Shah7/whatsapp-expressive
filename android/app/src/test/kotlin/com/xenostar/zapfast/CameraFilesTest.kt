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
import org.junit.Test
import org.junit.runner.RunWith

/** AC-3 (spec 028): the app's own provider lends the camera app a file to write. */
@RunWith(AndroidJUnit4::class)
class CameraFilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = AndroidCameraFiles(context, UploadFolder(context))

    /**
     * One test, because FileProvider keeps the first test's folder for the whole run. It knows only "/" between
     * folders, so on Windows it finds none of them: CI runs this.
     */
    @Test
    fun theCameraWritesToTheFile() {
        assumeTrue(File.separatorChar == '/')
        val photo = files.next(video = false)
        assertEquals("content", photo.uri.toUri().scheme)
        assertTrue(photo.path.endsWith(".jpg"))
        context.contentResolver.openOutputStream(photo.uri.toUri())!!.use { it.write(byteArrayOf(1, 2, 3)) }
        assertTrue(files.taken(photo.path))
        assertEquals(3L, File(photo.path).length())
        files.delete(photo.path)
        assertFalse(File(photo.path).exists())

        val video = files.next(video = true)
        assertTrue(video.path.endsWith(".mp4"))
        assertFalse("nothing was taken", files.taken(video.path))
        assertFalse("nothing is left", File(video.path).exists())
    }
}
