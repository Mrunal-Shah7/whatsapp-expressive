package com.xenostar.zapfast.feature.conversation.send

import android.content.Context
import android.os.Looper
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private const val TRIES = 100
private const val WAIT_MS = 50L

/** The send preview's one player (spec 028): silent, for one item at a time, and gone with the screen. */
@RunWith(AndroidJUnit4::class)
class PreviewPlayerTest {
    private val player = PreviewPlayer(ApplicationProvider.getApplicationContext<Context>())

    @After
    fun release() = player.release()

    @Test
    fun itPlaysOneItemWithoutSound() {
        assertNull("made on first use", player.shown)
        player.toggle("a", "/none/a.mp4")
        assertEquals("a" to true, player.item to player.playing)
        assertEquals(0f, player.shown!!.volume)
        player.toggle("a", "/none/a.mp4")
        assertEquals("a" to false, player.item to player.playing)
        player.toggle("b", "/none/b.mp4")
        assertEquals("b" to true, player.item to player.playing)
        player.stop()
        assertEquals(null to false, player.item to player.playing)
        assertEquals(0, player.shown!!.mediaItemCount)
        player.release()
        assertNull(player.shown)
    }

    /** Its picture stays, and it is not offered again. */
    @Test
    fun whatCannotBePlayedIsMarked() {
        player.toggle("a", "/none/a.mp4")
        repeat(TRIES) {
            // The player's own thread waits by the test's clock.
            if (player.broken.isEmpty()) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(WAIT_MS))
                Thread.sleep(WAIT_MS)
            }
        }
        assertEquals(setOf("a"), player.broken)
        assertFalse(player.playing)
        assertTrue(player.shown!!.playbackState == Player.STATE_IDLE)
    }
}
