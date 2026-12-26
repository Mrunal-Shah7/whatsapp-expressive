package com.xenostar.zapfast.core.media

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xenostar.zapfast.core.model.CropRect
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.UploadKind
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** AC-7 (spec 028): the bubble shows the photo as it will go. */
@RunWith(AndroidJUnit4::class)
class PreviewMakerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "previews")
    private val output = File(folder, "preview.jpg")
    private val maker = AndroidPreviewMaker(context)

    @Before
    fun makeFolder() {
        folder.mkdirs()
    }

    @After
    fun clean() {
        folder.deleteRecursively()
    }

    private fun make(source: File, kind: UploadKind, edit: PhotoEdit? = null): Pair<Int, Int>? = runBlocking {
        val said = maker.make(source.path, kind, edit, output) ?: return@runBlocking null
        BitmapFactory.decodeFile(output.path).let { it.width to it.height }
            .also { assertEquals(it, said.width to said.height) }
    }

    @Test
    fun aPhotoAsTheOwnerEditedIt() {
        val photo = Samples.photo(File(folder, "a.jpg"), 4_000, 3_000)
        assertEquals(480 to 360, make(photo, UploadKind.Photo))
        assertEquals(Samples.Corners, Samples.corners(output))
        val edit = PhotoEdit(1, CropRect(0f, 0f, 1f, 0.5f))
        assertEquals(480 to 320, make(photo, UploadKind.Photo, edit))
        assertEquals(listOf(1, 2, 2, 1).map { Samples.Corners[it] }, Samples.corners(output))
    }

    @Test
    fun aVideosFirstPicture() {
        val video = Samples.video(context, folder, 854, 480)
        assumeNotNull(video)
        val (width, height) = make(video!!, UploadKind.Video)!!
        assertTrue("$width x $height", width in 470..480 && height in 260..280)
        assertEquals(Samples.Corners, Samples.corners(output))
    }

    @Test
    fun nothingToShow() {
        val text = File(folder, "a.txt").apply { writeText("words") }
        assertEquals(null, make(text, UploadKind.Document))
        assertEquals(null, make(text, UploadKind.Photo))
        assertEquals(null, make(text, UploadKind.Video))
        assertEquals(null, make(File(folder, "gone.jpg"), UploadKind.Photo))
        assertFalse(output.exists())
    }
}
