package com.xenostar.zapfast.core.media.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.util.concurrent.ListenableFuture
import com.xenostar.zapfast.core.model.OpenChat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** AC-9 (spec 029): what the notification's tap and its close button do. */
@RunWith(AndroidJUnit4::class)
class VoiceSessionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var player: ExoPlayer
    private lateinit var voice: VoiceSession
    private var closed = 0

    private fun item(message: String) = MediaItem.Builder()
        .setMediaId("voice-$message")
        .setUri("file:///$message")
        .setTag(NowPlaying("Lena", "Voice message", "L", 0, "chat", message))
        .build()

    @Before
    fun start() {
        // The app's screen, which a test of a library has not.
        val main = ComponentName(context.packageName, "Main")
        shadowOf(context.packageManager).addActivityIfNotPresent(main)
        shadowOf(context.packageManager).addIntentFilterForActivity(
            main,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        )
        player = ExoPlayer.Builder(context).build()
        player.setMediaItems(listOf(item("a"), item("b")))
        voice = VoiceSession(context, player) { closed++ }
    }

    @After
    fun end() {
        voice.release()
        player.release()
    }

    private fun opens(): List<String?> {
        val intent = shadowOf(voice.session.sessionActivity!!).savedIntent
        return listOf(OpenChat.EXTRA_CHAT, OpenChat.EXTRA_MESSAGE).map(intent::getStringExtra)
    }

    @Test
    fun aTapOpensTheMessageThatPlays() {
        assertEquals(listOf("chat", "a"), opens())
        player.seekToNextMediaItem()
        ShadowLooper.idleMainLooper()
        assertEquals("the run has moved on", listOf("chat", "b"), opens())
    }

    private fun <T> wait(future: ListenableFuture<T>): T {
        repeat(TRIES) {
            if (!future.isDone) ShadowLooper.idleMainLooper()
        }
        assertTrue(future.isDone)
        return future.get()
    }

    @Test
    fun theCloseButtonCloses() {
        val controller = wait(MediaController.Builder(context, voice.session.token).buildAsync())
        assertEquals(VoiceSession.CLOSE, voice.session.mediaButtonPreferences.single().sessionCommand)
        val result = wait(controller.sendCustomCommand(VoiceSession.CLOSE, Bundle.EMPTY))
        assertEquals(SessionResult.RESULT_SUCCESS to 1, result.resultCode to closed)
        controller.release()
    }

    /** One note, not a playlist. */
    @Test
    fun thereIsNoPreviousAndNoNext() {
        val controller = wait(MediaController.Builder(context, voice.session.token).buildAsync())
        val commands = controller.availableCommands
        assertTrue(commands.contains(Player.COMMAND_PLAY_PAUSE))
        val others = listOf(
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
        )
        assertEquals(emptyList<Int>(), others.filter(commands::contains))
        controller.release()
    }

    private companion object {
        const val TRIES = 50
    }
}
