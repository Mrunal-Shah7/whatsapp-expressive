package com.xenostar.zapfast.feature.conversation

import android.content.Context
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.samples.SampleConversations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioManager

/** AC-9 and AC-11 (spec 019): how many pictures move in the conversation, and whose sound they take. */
@RunWith(AndroidJUnit4::class)
class InlinePlayersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var stops = 0
    private val players = InlinePlayers(context) { stops++ }
    private val audio: ShadowAudioManager =
        shadowOf(context.getSystemService(android.media.AudioManager::class.java))

    @After
    fun release() = players.release()

    /** Whether audio focus is asked for within a second: the player asks from its own thread. */
    private fun asksForSound(): Boolean {
        repeat(TRIES) {
            shadowOf(Looper.getMainLooper()).idle()
            if (audio.lastAudioFocusRequest != null) return true
            Thread.sleep(WAIT_MS)
        }
        return false
    }

    private fun player(id: String) = players.assigned.getValue(id) as ExoPlayer

    @Test
    fun atMostTwoMoveTheVideoFirst() {
        val gifs = listOf("g1" to "/g1", "g2" to "/g2", "g3" to "/g3")
        players.update(InlineWants(gifs = gifs))
        assertEquals(setOf("g1", "g2"), players.assigned.keys)
        players.update(InlineWants(video = "v" to "/v", gifs = gifs))
        assertEquals(setOf("v", "g1"), players.assigned.keys)
        players.update(InlineWants())
        assertTrue(players.assigned.isEmpty())
    }

    private fun bubbles(vararg kinds: Pair<String, MediaKind>) = sampleItems(
        SampleConversations.mayaConversation.copy(
            messages = kinds.map { (id, kind) ->
                SampleConversations.mayaMessages[0].copy(
                    id = id,
                    content = MessageContent.Media(
                        kind,
                        Attachment("video/mp4", 1_000L, 4, 3, null, null, null, "/$id", null),
                        null
                    )
                )
            }
        ),
        false
    )

    @Test
    fun theTappedVideoAndTheGifsOnScreenPlay() {
        val items =
            bubbles("g1" to MediaKind.Gif, "v" to MediaKind.Video, "g2" to MediaKind.Gif, "p" to MediaKind.Photo)
        val visible = listOf("g2", "v", "p")
        assertEquals(
            "a video never starts by itself",
            InlineWants(gifs = listOf("g2" to "/g2")),
            inlineWants(items, visible, MediaUi(), reduce = false)
        )
        val playing = MediaUi(playing = "v")
        assertEquals(
            InlineWants("v" to "/v", listOf("g2" to "/g2")),
            inlineWants(items, visible, playing, reduce = false)
        )
        assertEquals("scrolled away", null, inlineWants(items, listOf("g2"), playing, reduce = false).video)
        assertEquals(
            "lowest first",
            listOf("g2", "g1"),
            inlineWants(items, listOf("g2", "g1"), playing, false).gifs.map {
                it.first
            }
        )
    }

    /** AC-15: under reduced motion GIFs keep still; a tapped video still plays. */
    @Test
    fun reducedMotionKeepsGifsStill() {
        val items = bubbles("g1" to MediaKind.Gif, "v" to MediaKind.Video)
        assertEquals(
            InlineWants(video = "v" to "/v"),
            inlineWants(items, listOf("v", "g1"), MediaUi(playing = "v"), reduce = true)
        )
    }

    @Test
    fun gifsLoopSilentlyAndLeaveTheSoundAlone() {
        players.update(InlineWants(gifs = listOf("g1" to "/g1")))
        assertFalse("no audio focus asked", asksForSound())
        assertEquals(0f, player("g1").volume)
        assertEquals(Player.REPEAT_MODE_ONE, player("g1").repeatMode)
    }

    @Test
    fun theVideoPlaysOnceWithSound() {
        players.update(InlineWants(video = "v" to "/v"))
        assertTrue(asksForSound())
        assertEquals(1f, player("v").volume)
        assertEquals(Player.REPEAT_MODE_OFF, player("v").repeatMode)
    }

    /** Review of change 019: an inline video played over a call or another app's sound. */
    @Test
    fun theVideoStopsWhenItsSoundIsTaken() {
        players.update(InlineWants(video = "v" to "/v"))
        val video = player("v")
        val listener = VideoStops(video) { stops++ }
        listener.onPlaybackSuppressionReasonChanged(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS)
        assertFalse(video.playWhenReady)
        assertEquals(1, stops)
        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)
        assertEquals(3, stops)
        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        assertEquals("the owner's own pause is no loss", 3, stops)
    }

    private companion object {
        const val TRIES = 20
        const val WAIT_MS = 50L
    }
}
