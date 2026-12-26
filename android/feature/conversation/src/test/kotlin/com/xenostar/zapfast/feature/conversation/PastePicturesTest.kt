package com.xenostar.zapfast.feature.conversation

import android.content.ClipDescription
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val OWN = "com.xenostar.zapfast"

/** AC-15 (spec 028): what the clipboard and the keyboard may give, and what they get back. */
@RunWith(AndroidJUnit4::class)
class PastePicturesTest {
    private val steps = mutableListOf<String>()

    private fun picture(mime: String) = ClipDescription("a picture", arrayOf(mime)).isPicture()

    /** GIFs and stickers come with item 19. */
    @Test
    fun onlyPicturesAreTaken() {
        assertTrue(listOf("image/jpeg", "image/png", "image/webp").all(::picture))
        assertFalse(listOf("image/gif", "video/mp4", "text/plain").any(::picture))
    }

    /** ZapFast may read all of its own files, whoever names them. */
    @Test
    fun itsOwnFilesAreRefused() {
        assertEquals("content://keys/a", "content://keys/a".toUri().lent(OWN))
        assertNull("file:///data/user/0/$OWN/files/secret.png".toUri().lent(OWN))
        assertNull("content://$OWN.media/media/secret.png".toUri().lent(OWN))
        assertNull("https://example.com/a.png".toUri().lent(OWN))
    }

    private fun borrow(lent: Boolean, ask: () -> Unit = { steps += "ask" }) =
        borrow(lent, ask, { steps += "give back" }) { done ->
            steps += "take"
            done()
        }

    @Test
    fun whatIsLentIsGivenBackAfterIt() {
        assertTrue(borrow(lent = true))
        assertEquals(listOf("ask", "take", "give back"), steps)
        steps.clear()
        assertTrue(borrow(lent = false))
        assertEquals(listOf("take"), steps)
    }

    @Test
    fun whatIsNotGivenIsNotTaken() {
        assertFalse(borrow(lent = true) { throw SecurityException() })
        assertTrue(steps.isEmpty())
    }
}
