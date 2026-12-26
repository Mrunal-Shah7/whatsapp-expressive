package com.xenostar.zapfast.core.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** AC-8 and AC-22 (spec 028), with the phone's own encoder. */
@RunWith(AndroidJUnit4::class)
class VideoPreparerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "videos")
    private val output = File(folder, "ready.mp4")
    private val preparer = VideoPreparer(context)

    @Before
    fun makeFolder() {
        folder.mkdirs()
    }

    @After
    fun clean() {
        folder.deleteRecursively()
    }

    /** With a place, as a camera's. Skipped where the phone cannot encode that size. */
    private fun video(width: Int, height: Int): File {
        val made = Samples.video(context, folder, width, height)
        assumeNotNull(made)
        val placed = Samples.withPlace(made!!, File(folder, "source.mp4"))
        assertNotNull("the sample has a place", Samples.place(placed))
        return placed
    }

    private fun ready(input: File, hd: Boolean, with: VideoPreparer = preparer): PrepareResult.Ready {
        val result = runBlocking { with.prepare(input, hd, output) } as PrepareResult.Ready
        assertEquals("video/mp4", result.mime)
        assertEquals(output.length(), result.sizeBytes)
        assertNull("its place is gone", Samples.place(output))
        assertEquals(Samples.size(output), result.width to result.height)
        assertEquals(1, result.seconds)
        return result
    }

    private val PrepareResult.Ready.size get() = width to height

    @Test
    fun aFullHdVideoIsShrunkUnlessInHd() {
        val input = video(1_920, 1_080)
        assertEquals(1_280 to 720, ready(input, hd = false).size)
        assertEquals("what every phone plays", listOf("video/avc"), Samples.tracks(output))
        assertEquals(1_920 to 1_080, ready(input, hd = true).size)
        assertEquals("not encoded again", input.length(), output.length())
    }

    @Test
    fun a4kVideoIsShrunk() {
        assertEquals(1_280 to 720, ready(video(3_840, 2_160), hd = false).size)
    }

    @Test
    fun aSmallVideoKeepsItsSize() {
        val input = video(854, 480)
        assertEquals(854 to 480, ready(input, hd = false).size)
        assertEquals(input.length(), output.length())
    }

    @Test
    fun oneThePhoneCannotShrinkGoesAtItsSizeIfItMay() {
        val input = video(1_920, 1_080)
        val cannot = VideoShrinker { _, _, _ -> false }
        assertEquals(1_920 to 1_080, ready(input, hd = false, VideoPreparer(context, shrinker = cannot)).size)
        val less = VideoPreparer(context, most = input.length() - 1, shrinker = cannot)
        val result = runBlocking { less.prepare(input, false, output) }
        assertEquals(PrepareResult.Failed(PrepareFailure.TooLarge), result)
        assertFalse(output.exists())
    }

    @Test
    fun oneStillTooLargeAfterwardsIsSaid() {
        val input = video(1_920, 1_080)
        val result = runBlocking { VideoPreparer(context, most = 1_000).prepare(input, false, output) }
        assertEquals(PrepareResult.Failed(PrepareFailure.TooLarge), result)
        assertFalse(output.exists())
    }

    @Test
    fun whatIsNoVideoIsUnreadable() {
        val input = File(folder, "source.mp4").apply { writeText("not a video") }
        val result = runBlocking { preparer.prepare(input, false, output) }
        assertEquals(PrepareResult.Failed(PrepareFailure.Unreadable), result)
    }

    /** The encoder stops, and leaves neither its thread nor half a file. */
    @Test
    fun aCancelStopsTheEncoder() = runBlocking {
        val input = video(1_920, 1_080)
        val started = CompletableDeferred<Unit>()
        val work = launch(kotlinx.coroutines.Dispatchers.IO) {
            started.complete(Unit)
            preparer.prepare(input, false, output)
        }
        started.await()
        Thread.sleep(150)
        work.cancelAndJoin()
        assertTrue(work.isCancelled)
        Thread.sleep(500)
        assertFalse(output.exists())
        assertFalse(Thread.getAllStackTraces().keys.any { it.name == "zapfast-video" })
    }
}
