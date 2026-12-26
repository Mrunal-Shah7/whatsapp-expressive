package com.xenostar.zapfast.core.media.voice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The notification's picture (owner, 2026-12-22, plan question 3). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InitialsBitmapTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun aCircleInTheChatsTone() {
        val bitmap = InitialsBitmap.draw(context, "LF", 0)
        assertEquals(256 to 256, bitmap.width to bitmap.height)
        assertEquals("round", 0, bitmap.getPixel(0, 0))
        assertEquals(context.getColor(android.R.color.system_accent1_100), bitmap.getPixel(128, 12))
        assertFalse("other initials", bitmap.sameAs(InitialsBitmap.draw(context, "MR", 0)))
        assertFalse("no name", bitmap.sameAs(InitialsBitmap.draw(context, null, 0)))
    }

    /** A chat id's hash may be negative; it names the same tone as `ShapeAvatar`. */
    @Test
    fun anyNumberNamesATone() {
        val last = InitialsBitmap.draw(context, "LF", 5)
        assertEquals(true, last.sameAs(InitialsBitmap.draw(context, "LF", -1)))
        assertEquals(true, last.sameAs(InitialsBitmap.draw(context, "LF", 11)))
    }
}
