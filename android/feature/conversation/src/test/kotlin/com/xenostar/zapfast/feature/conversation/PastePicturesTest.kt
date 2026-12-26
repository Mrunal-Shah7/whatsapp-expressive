package com.xenostar.zapfast.feature.conversation

import android.content.ClipDescription
import androidx.core.net.toUri
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** AC-15 (spec 028): what the keyboard may insert. */
@RunWith(AndroidJUnit4::class)
class PastePicturesTest {
    private val taken = mutableListOf<String>()

    private fun insert(uri: String, mime: String, flags: Int = 0): Boolean {
        val picture = InputContentInfoCompat(uri.toUri(), ClipDescription("a picture", arrayOf(mime)), null)
        return takePicture(picture, flags) { source, done ->
            taken += source
            done()
        }
    }

    @Test
    fun picturesAreTaken() {
        assertTrue(insert("content://keys/a", "image/png"))
        val lent = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
        assertTrue(insert("content://keys/b", "image/jpeg", lent))
        assertTrue(insert("content://keys/c", "image/webp"))
        assertEquals(listOf("content://keys/a", "content://keys/b", "content://keys/c"), taken)
    }

    /** GIFs and stickers come with item 19; a path would be ZapFast's own file. */
    @Test
    fun anythingElseIsRefused() {
        assertFalse(insert("content://keys/a", "image/gif"))
        assertFalse(insert("content://keys/b", "video/mp4"))
        assertNull("on the clipboard", "file:///data/user/0/com.xenostar.zapfast/files/secret.png".toUri().lent())
        assertTrue(taken.isEmpty())
    }
}
