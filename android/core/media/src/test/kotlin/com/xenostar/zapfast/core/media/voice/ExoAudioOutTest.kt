package com.xenostar.zapfast.core.media.voice

import android.content.Context
import androidx.media3.session.MediaController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/** AC-9 and AC-19 (spec 029): the real player, up to the sound itself. */
@RunWith(AndroidJUnit4::class)
class ExoAudioOutTest {
    private val service = SettableFuture.create<MediaController?>()
    private val out = ExoAudioOut(ApplicationProvider.getApplicationContext<Context>())

    // Whether it is there is all that counts, not what it is.
    @Suppress("UNCHECKED_CAST")
    @Before
    fun connect() {
        out.connect = { service as ListenableFuture<MediaController> }
    }

    private fun note(id: String) = NowPlaying("Lena", "Voice message", "L", 0, "4915550001111@s.whatsapp.net", id)

    private fun idle() = ShadowLooper.idleMainLooper()

    @After
    fun release() = out.player.release()

    @Test
    fun aLoadSaysAtOnceWhichOneItIs() {
        out.load("/a", note("a"))
        assertEquals("a" to false, out.state.value!!.let { it.messageId to it.ended })
        out.load("/b", note("b"))
        assertEquals("b", out.state.value!!.messageId)
        out.stop()
        assertNull(out.state.value)
    }

    /** A call, or a tap on pause, while the notification's service is only starting. */
    @Test
    fun aPauseBeforeTheServiceIsThereCounts() {
        out.load("/a", note("a"))
        out.play()
        out.pause()
        service.set(null)
        idle()
        assertFalse(out.player.playWhenReady)
    }

    @Test
    fun itPlaysOnceTheServiceIsThere() {
        out.load("/a", note("a"))
        out.play()
        idle()
        assertFalse("not without its notification", out.player.playWhenReady)
        assertTrue("but its button says pause", out.state.value!!.playing)
        service.set(null)
        idle()
        assertTrue(out.player.playWhenReady)
    }

    /** What the notification's swipe and a headset's stop key do. */
    @Test
    fun stoppedFromOutsideNothingIsLoaded() {
        out.load("/a", note("a"))
        idle()
        out.player.stop()
        idle()
        assertNull(out.state.value)
    }

    /** Any app that may read notifications reads these. */
    @Test
    fun otherAppsDoNotLearnWhichChatItIs() {
        out.load("/a", note("3EB0SECRET"))
        val item = out.player.currentMediaItem!!
        val told = item.mediaId + item.mediaMetadata.extras + item.mediaMetadata.title + item.mediaMetadata.artist
        assertFalse(told, "3EB0SECRET" in told || "49155" in told)
    }
}
