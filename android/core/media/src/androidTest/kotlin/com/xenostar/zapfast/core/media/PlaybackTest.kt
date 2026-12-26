package com.xenostar.zapfast.core.media

import androidx.media3.session.MediaController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.xenostar.zapfast.core.media.voice.ExoAudioOut
import com.xenostar.zapfast.core.media.voice.NowPlaying
import com.xenostar.zapfast.core.media.voice.OutState
import com.xenostar.zapfast.core.media.voice.Wav
import com.xenostar.zapfast.core.media.voice.WavWriter
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** AC-5 and AC-9 (spec 029): the real player on silent recordings: their ends, and going on to the next. */
@RunWith(AndroidJUnit4::class)
class PlaybackTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var out: ExoAudioOut

    // The service is not in a module's tests; that it is there is all the player asks.
    @Suppress("UNCHECKED_CAST")
    @Before
    fun start() = onMain {
        out = ExoAudioOut(instrumentation.targetContext)
        val service = SettableFuture.create<MediaController?>().apply { set(null) }
        out.connect = { service as ListenableFuture<MediaController> }
    }

    @After
    fun end() = onMain { out.player.release() }

    private fun onMain(act: () -> Unit) = instrumentation.runOnMainSync(act)

    private fun silence(name: String): String {
        val file = File(folder.root, name)
        WavWriter(file).use { it.append(FloatArray(Wav.RATE)) }
        return file.path
    }

    private fun load(id: String, next: Boolean = false) =
        out.load(silence(id), NowPlaying("Lena", "Voice message", "L", 0, "chat", id), next)

    private fun wait(until: (OutState) -> Boolean): OutState =
        runBlocking { withTimeout(WAIT_MS) { out.state.first { it != null && until(it) }!! } }

    @Test
    fun itPlaysToItsEnd() {
        onMain {
            load("a")
            out.play()
        }
        val playing = wait { it.playing && it.positionMs > 0 }
        assertEquals(1_000L, playing.durationMs)
        assertEquals("a" to false, wait { it.ended }.let { it.messageId to it.playing })
    }

    @Test
    fun itGoesOnToTheNextAndForgetsTheFirst() {
        onMain {
            load("a")
            load("b", next = true)
            out.play()
        }
        wait { it.messageId == "b" && it.playing }
        onMain { assertEquals(1, out.player.mediaItemCount) }
        wait { it.messageId == "b" && it.ended }
    }

    /** The next one is still being fetched. */
    @Test
    fun toldToItWaitsAtItsEnd() {
        onMain {
            load("a")
            out.holdAtEnd(true)
            out.play()
        }
        assertEquals("a" to false, wait { it.ended }.let { it.messageId to it.playing })
        onMain {
            out.holdAtEnd(false)
            load("b")
            out.play()
        }
        wait { it.messageId == "b" && it.ended }
    }

    @Test
    fun whatIsNoSoundIsClosed() {
        val broken = File(folder.root, "broken").apply { writeText("no sound") }
        onMain {
            out.load(broken.path, NowPlaying("Lena", "Voice message", "L", 0, "chat", "x"))
            out.play()
        }
        runBlocking { withTimeout(WAIT_MS) { out.state.first { it == null } } }
        assertNull(out.state.value)
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
