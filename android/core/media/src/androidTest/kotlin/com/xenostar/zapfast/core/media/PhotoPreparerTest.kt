package com.xenostar.zapfast.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xenostar.zapfast.core.model.CropRect
import com.xenostar.zapfast.core.model.PhotoEdit
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** AC-7, AC-8 and AC-22 (spec 028), with the phone's own decoder and encoder. */
@RunWith(AndroidJUnit4::class)
class PhotoPreparerTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "photos")
    private val output = File(folder, "ready.jpg")
    private val preparer = PhotoPreparer()

    @Before
    fun makeFolder() {
        folder.mkdirs()
    }

    @After
    fun clean() {
        folder.deleteRecursively()
    }

    private fun photo(width: Int, height: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG) =
        Samples.photo(File(folder, "source"), width, height, format)

    private fun ready(input: File, hd: Boolean = false, edit: PhotoEdit? = null): PrepareResult.Ready {
        val result = preparer.prepare(input, edit, hd, output) as PrepareResult.Ready
        assertEquals("image/jpeg", result.mime)
        assertFalse(result.document)
        assertEquals(output.length(), result.sizeBytes)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(output.path, bounds)
        assertEquals("image/jpeg", bounds.outMimeType)
        assertEquals(bounds.outWidth to bounds.outHeight, result.width to result.height)
        val left = ExifInterface(output)
        assertNull(left.latLong)
        assertNull(left.getAttribute(ExifInterface.TAG_MODEL))
        assertFalse(String(output.readBytes(), Charsets.ISO_8859_1).contains("SECRET"))
        return result
    }

    private val PrepareResult.Ready.size get() = width to height

    @Test
    fun aLargePhotoIsShrunkUnlessInHd() {
        val input = photo(4_000, 3_000).also { Samples.describe(it) }
        assertEquals(1_600 to 1_200, ready(input).size)
        assertEquals(Samples.Corners, Samples.corners(output))
        assertEquals(4_000 to 3_000, ready(input, hd = true).size)
        assertEquals(Samples.Corners, Samples.corners(output))
    }

    /** Nothing but its details is changed: it is not encoded again. */
    @Test
    fun aSmallPhotoKeepsItsPixels() {
        val input = photo(1_200, 900)
        val pixels = BitmapFactory.decodeFile(input.path)
        Samples.describe(input)
        assertEquals(1_200 to 900, ready(input).size)
        assertTrue(BitmapFactory.decodeFile(output.path).sameAs(pixels))
    }

    @Test
    fun aTurnedPhotoIsMadeUpright() {
        val input = photo(1_200, 900).also { Samples.describe(it, ExifInterface.ORIENTATION_ROTATE_90) }
        for (hd in listOf(false, true)) {
            assertEquals(900 to 1_200, ready(input, hd).size)
            assertEquals(Samples.Corners.takeLast(1) + Samples.Corners.dropLast(1), Samples.corners(output))
        }
    }

    @Test
    fun theOwnersTurnsAndCropAreApplied() {
        val input = photo(1_200, 900).also { Samples.describe(it) }
        val corners = Samples.Corners
        for (turns in 0..3) {
            val size = if (turns % 2 == 0) 1_200 to 900 else 900 to 1_200
            assertEquals(size, ready(input, edit = PhotoEdit(turns, null)).size)
            // Anticlockwise: the right side comes to the top.
            assertEquals("$turns turns", corners.drop(turns) + corners.take(turns), Samples.corners(output))
        }
        // The upper half after one turn: green on the left, blue on the right.
        val upper = PhotoEdit(1, CropRect(0f, 0f, 1f, 0.5f))
        assertEquals(900 to 600, ready(input, edit = upper).size)
        assertEquals(listOf(corners[1], corners[2], corners[2], corners[1]), Samples.corners(output))
        val nothing = PhotoEdit(0, CropRect(1f, 1f, 1f, 1f))
        assertEquals("at least a pixel", 1 to 1, ready(input, edit = nothing).size)
    }

    @Test
    fun anEditedLargePhotoIsShrunkAfterwards() {
        val input = photo(4_000, 3_000)
        val left = PhotoEdit(0, CropRect(0f, 0f, 0.5f, 1f))
        assertEquals(1_067 to 1_600, ready(input, edit = left).size)
        assertEquals(2_000 to 3_000, ready(input, hd = true, edit = left).size)
    }

    @Test
    fun aHeicBecomesAJpeg() {
        val input = Samples.heic(File(folder, "source"), 2_000, 1_000)
        assumeNotNull(input)
        assertEquals(1_600 to 800, ready(input!!).size)
        assertEquals(Samples.Corners, Samples.corners(output))
        assertEquals(2_000 to 1_000, ready(input, hd = true).size)
    }

    @Test
    fun aSeeThroughPictureComesOnWhite() {
        val picture = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val input = File(folder, "source")
        for (format in listOf(Bitmap.CompressFormat.PNG, Bitmap.CompressFormat.WEBP_LOSSLESS)) {
            input.outputStream().use { picture.compress(format, 100, it) }
            ready(input, hd = true)
            assertEquals(List(4) { Color.WHITE }, Samples.corners(output))
        }
    }

    @Test
    fun whatIsNoPictureIsUnreadable() {
        val input = File(folder, "source").apply { writeText("not a picture") }
        assertEquals(PrepareResult.Failed(PrepareFailure.Unreadable), preparer.prepare(input, null, false, output))
        val cut = photo(4_000, 3_000).apply { writeBytes(readBytes().copyOf(400)) }
        assertEquals(PrepareResult.Failed(PrepareFailure.Unreadable), preparer.prepare(cut, null, false, output))
        assertFalse(output.exists())
    }

    @Test
    fun aFullPhoneIsSaid() {
        val full = PhotoPreparer { 11L * 1024 }
        val result = full.prepare(photo(1_200, 900), null, false, output)
        assertEquals(PrepareResult.Failed(PrepareFailure.StorageFull), result)
        assertFalse(output.exists())
    }
}
