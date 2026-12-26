package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.media.voice.WavWriter
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.VoiceDraftId
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** AC-20 and AC-21 (spec 029): what comes back after ZapFast stopped, and what does not stay. */
class VoiceDraftsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val chat = ChatId("chat")
    private val root by lazy { File(folder.root, "outgoing") }

    /** ZapFast started, [at] this time. */
    private fun TestScope.run(at: Long = 0) = DefaultVoiceDrafts(
        root,
        Clock.fixed(Instant.ofEpochMilli(at), ZoneOffset.UTC),
        StandardTestDispatcher(testScheduler)
    )

    private suspend fun VoiceDrafts.recorded(samples: Int, quoteId: String? = null): VoiceDraftId {
        val id = create(chat, quoteId)
        WavWriter(recording(id)).use { it.append(FloatArray(samples) { 0.5f }) }
        return id
    }

    private val left: List<String> get() = root.list().orEmpty().toList()

    @Test
    fun whatWasNotSentComesBackOldestFirst() = runTest {
        val bars = ByteArray(64) { it.toByte() }
        val second = run(at = 20).run { recorded(96_000).also { finish(it, 2, bars) } }
        val first = run(at = 10).run { recorded(96_000, "q").also { finish(it, 2, bars) } }
        val restored = run().restore()
        assertEquals(listOf(first, second), restored.map { it.id })
        assertEquals(listOf("q", null), restored.map { it.quoteId })
        assertEquals(listOf(chat to 2, chat to 2), restored.map { it.chat to it.seconds })
        assertEquals(listOf(10L, 20L), restored.map { it.createdAtMs })
        assertArrayEquals(bars, restored[0].waveform)
    }

    @Test
    fun oneCutShortComesBackWithWhatWasRecorded() = runTest {
        run().recorded(3 * 48_000 + 100)
        val restored = run().restore().single()
        assertEquals(3, restored.seconds)
        assertArrayEquals(ByteArray(64) { 100 }, restored.waveform)
    }

    /** A player goes by the sizes in the header, which are old in one that was cut short: it would play nothing. */
    @Test
    fun oneCutShortCanBePlayed() = runTest {
        val drafts = run()
        val id = drafts.create(chat, null)
        val writer = WavWriter(drafts.recording(id))
        writer.append(FloatArray(96_000) { 0.5f })
        writer.flush()
        run().restore()
        val header = ByteBuffer.wrap(drafts.recording(id).readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(96_000 * 4, header.getInt(40))
        assertEquals(96_000 * 4 + 36, header.getInt(4))
        writer.close()
    }

    /** The core has it: a Retry would send it twice. */
    @Test
    fun whatTheCoreTookDoesNotComeBack() = runTest {
        run().run { recorded(96_000).also { finish(it, 2, ByteArray(64)) }.also { stored(it) } }
        assertEquals(0, run().restore().size)
        assertEquals(emptyList<String>(), left)
    }

    /** WhatsApp did not take it in the end: "Not sent" must hold after a restart too. */
    @Test
    fun whatFailedAfterItWasStoredComesBack() = runTest {
        val drafts = run()
        val id = drafts.recorded(96_000, "q")
        drafts.finish(id, 2, ByteArray(64))
        drafts.stored(id)
        drafts.unsent(id)
        assertEquals(id to "q", run().restore().single().let { it.id to it.quoteId })
    }

    @Test
    fun straysAreDeletedAtTheStart() = runTest {
        run().recorded(47_999)
        run().create(chat, null)
        File(root, "stray").mkdirs()
        File(root, "file").writeText("x")
        assertEquals(0, run().restore().size)
        assertEquals(emptyList<String>(), left)
    }

    /** The queue restores while the owner may already be recording. */
    @Test
    fun whatThisRunRecordsIsLeftAlone() = runTest {
        val drafts = run()
        val id = drafts.recorded(10)
        assertEquals(0, drafts.restore().size)
        assertTrue(drafts.recording(id).exists())
        drafts.delete(id)
        assertFalse(drafts.recording(id).exists())
    }

    @Test
    fun unlinkingWipesThem() = runTest {
        val drafts = run()
        drafts.recorded(96_000)
        drafts.wipe()
        assertFalse(root.exists())
        drafts.create(chat, null)
        assertEquals(1, left.size)
    }
}
