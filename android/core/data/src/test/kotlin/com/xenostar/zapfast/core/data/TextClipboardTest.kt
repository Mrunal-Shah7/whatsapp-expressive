package com.xenostar.zapfast.core.data

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.TransactionTooLargeException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 022, "Copy": an ordinary clip; who tells the owner; a copy Android cannot take does not crash. */
@RunWith(AndroidJUnit4::class)
class TextClipboardTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clipboard = AndroidTextClipboard(context)

    @Test
    @Config(sdk = [33])
    fun androidSaysItFrom13() {
        assertEquals(CopyResult.Noticed, clipboard.copy("hello"))
        val clip = context.getSystemService(ClipboardManager::class.java).primaryClip!!
        assertEquals("hello", clip.getItemAt(0).text)
        assertEquals(null, clip.description.extras?.get(ClipDescription.EXTRA_IS_SENSITIVE))
    }

    @Test
    @Config(sdk = [32])
    fun zapFastSaysItBefore13() = assertEquals(CopyResult.Copied, clipboard.copy("hello"))

    // As Android throws it: a plain RuntimeException around the cause.
    @Suppress("TooGenericExceptionThrown")
    @Test
    fun tooMuchTextIsNoCrash() {
        clipboard.set = { throw RuntimeException(TransactionTooLargeException("data parcel size")) }
        assertEquals(CopyResult.TooLong, clipboard.copy("hello"))
    }

    @Test
    fun anyOtherFailureIsNotHidden() {
        clipboard.set = { throw IllegalStateException("something else") }
        assertThrows(IllegalStateException::class.java) { clipboard.copy("hello") }
    }
}
