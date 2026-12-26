package com.xenostar.zapfast.core.data.upload

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.bridge.VoiceSendResult
import com.xenostar.zapfast.core.data.voice.DefaultVoiceDrafts
import com.xenostar.zapfast.core.data.voice.StopResult
import com.xenostar.zapfast.core.data.voice.VoiceDrafts
import com.xenostar.zapfast.core.media.PrepareFailure
import com.xenostar.zapfast.core.media.PrepareResult
import com.xenostar.zapfast.core.media.voice.WavWriter
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.CoreUploadFailure
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadNotice
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import com.xenostar.zapfast.core.testing.FakeMediaPreparer
import com.xenostar.zapfast.core.testing.FakePreviewMaker
import com.xenostar.zapfast.core.testing.FakeSendQualityStore
import com.xenostar.zapfast.core.testing.FakeUploadSources
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import uniffi.zapfast_ffi.FfiCommand

/** AC-9, AC-10, AC-12 to AC-14 and AC-19 (spec 028): one item after the other, each ending once. */
@RunWith(AndroidJUnit4::class)
class UploadQueueTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val connected = CoreState.Running(LinkStatus.Connected)
    private val bridge = FakeCoreBridge().apply { state.value = connected }
    private val preparer = FakeMediaPreparer()
    private val previews = FakePreviewMaker()
    private val sources = FakeUploadSources()
    private val quality = FakeSendQualityStore()
    private val chat = ChatId("chat")
    private val notices = mutableListOf<UploadNotice>()
    private lateinit var root: File
    private val voices by lazy { File(folder.root, "voice") }
    private var disk: VoiceDrafts? = null

    @Before
    fun makeRoot() {
        root = File(folder.root, "uploads")
    }

    private fun TestScope.queue(): UploadQueue {
        val queue = UploadQueue(
            bridge,
            preparer,
            previews,
            sources,
            UploadFolder(root),
            quality,
            disk ?: drafts(this),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
            { ZoneId.of("UTC") },
            backgroundScope,
            StandardTestDispatcher(testScheduler)
        )
        queue.extensionFor = { if (it == "image/jpeg") "jpg" else null }
        backgroundScope.launch { queue.notices.collect { notices += it } }
        runCurrent()
        return queue
    }

    private fun item(name: String, caption: String? = null) =
        SendItem(name, "image/jpeg", 5L, "$name.jpg", SendOrigin.Gallery, caption)

    private fun TestScope.send(queue: UploadQueue, vararg items: SendItem, quote: String? = null): List<UploadId> =
        queue.send(SendBatch(chat, items.toList(), quote)).also { runCurrent() }

    private fun TestScope.tell(event: UploadEvent) {
        bridge.uploads.tryEmit(event)
        runCurrent()
    }

    private fun TestScope.core(state: CoreState) {
        bridge.state.value = state
        runCurrent()
    }

    private val given: List<FfiCommand.SendUpload> get() = bridge.sent.filterIsInstance<FfiCommand.SendUpload>()

    private val UploadQueue.states: List<UploadState> get() = uploads.value.map { it.state }

    private fun folders(): List<String> = root.list().orEmpty().toList()

    @Test
    fun itemsGoInOrderWithTheirCaptionsAndOnlyTheFirstReplies() = runTest {
        val queue = queue()
        val ids = send(queue, item("a", "one"), item("b"), item("c", "three"), quote = "q")
        assertEquals("one at a time", 1, given.size)
        assertEquals(listOf(UploadState.Uploading(null), UploadState.Waiting, UploadState.Waiting), queue.states)
        assertEquals(listOf(true, false, false), queue.uploads.value.map { it.replies })
        for (id in ids) {
            tell(UploadEvent.Stored(id, chat, "m"))
            tell(UploadEvent.Sent(id, "m"))
        }
        assertEquals(ids.map { it.value }, given.map { it.caller })
        assertEquals(listOf("one", null, "three"), given.map { it.caption })
        assertEquals(listOf("q", null, null), given.map { it.quoteId })
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), given.map { it.name })
        assertTrue(queue.uploads.value.isEmpty())
        assertEquals("nothing is left of them", emptyList<String>(), folders())
        assertTrue(sources.held.isEmpty())
    }

    @Test
    fun aFileWithoutANameGetsOne() = runTest {
        send(queue(), item("a").copy(fileName = null))
        assertEquals("ZapFast 1970-01-01 00.00.jpg", given.single().name)
    }

    @Test
    fun itemsWaitForTheConnectionThenGoInOrder() = runTest {
        bridge.state.value = CoreState.Running(LinkStatus.Connecting)
        val queue = queue()
        val ids = send(queue, item("a"), item("b"))
        assertEquals(List(2) { UploadState.WaitingForConnection }, queue.states)
        assertTrue(given.isEmpty() && preparer.calls.isEmpty())
        core(connected)
        assertEquals(listOf(UploadState.Uploading(null), UploadState.Waiting), queue.states)
        tell(UploadEvent.Sent(ids[0], "m"))
        assertEquals(ids.map { it.value }, given.map { it.caller })
    }

    @Test
    fun anOfflineRefusalWaitsAndTriesAgain() = runTest {
        val queue = queue()
        val (first, second) = send(queue, item("a"), item("b"))
        core(CoreState.Running(LinkStatus.Connecting))
        tell(UploadEvent.Failed(first, CoreUploadFailure.Offline))
        assertEquals(List(2) { UploadState.WaitingForConnection }, queue.states)
        core(connected)
        assertEquals("the first is still the first", listOf("a.jpg", "a.jpg"), given.map { it.name })
        assertEquals("and is not prepared again", 1, preparer.calls.size)

        // Connected all the while: the core was not ready to judge the chat.
        tell(UploadEvent.Failed(first, CoreUploadFailure.Offline))
        assertEquals(2, given.size)
        advanceTimeBy(3_100)
        assertEquals(listOf("a.jpg", "a.jpg", "a.jpg"), given.map { it.name })
        tell(UploadEvent.Sent(first, "m"))
        assertEquals(second.value, given.last().caller)
    }

    @Test
    fun progressAndStoredMoveTheState() = runTest {
        val queue = queue()
        val (id) = send(queue, item("a"))
        assertEquals("known once it is ready", 4, queue.uploads.value.single().media.width)
        tell(UploadEvent.Progress(id, 40))
        assertEquals(listOf(UploadState.Uploading(40)), queue.states)
        tell(UploadEvent.Stored(id, chat, "m"))
        assertEquals(listOf(UploadState.Sending("m")), queue.states)
        tell(UploadEvent.Progress(id, 100))
        assertEquals("a late report changes nothing", listOf(UploadState.Sending("m")), queue.states)
    }

    @Test
    fun cancelWhileWaitingPreparingAndUploading() = runTest {
        val queue = queue()
        preparer.gate = CompletableDeferred()
        val (a, b, c) = send(queue, item("a"), item("b"), item("c"))
        assertEquals(UploadState.Preparing, queue.states.first())
        queue.cancel(b)
        runCurrent()
        assertEquals(listOf(a, c), queue.uploads.value.map { it.id })
        queue.cancel(a)
        runCurrent()
        assertEquals(listOf(c), queue.uploads.value.map { it.id })
        preparer.gate = null
        runCurrent()
        assertTrue("neither reaches the core", given.isEmpty())
        queue.cancel(c)
        runCurrent()
        assertTrue(queue.uploads.value.isEmpty())
        assertEquals(emptyList<String>(), folders())
        assertTrue(sources.held.isEmpty())
        assertTrue(bridge.cancelled.isEmpty())

        val (d) = send(queue, item("d"))
        queue.cancel(d)
        runCurrent()
        assertEquals(listOf(d), bridge.cancelled)
        assertEquals("until the core says so", 1, queue.uploads.value.size)
        tell(UploadEvent.Cancelled(d))
        assertTrue(queue.uploads.value.isEmpty())
    }

    @Test
    fun aCancelTooLateEndsAsSent() = runTest {
        val queue = queue()
        val (id) = send(queue, item("a"))
        tell(UploadEvent.Stored(id, chat, "m"))
        queue.cancel(id)
        runCurrent()
        tell(UploadEvent.Sent(id, "m"))
        assertTrue(queue.uploads.value.isEmpty())
        assertTrue(notices.isEmpty())
    }

    @Test
    fun eachFailureKindMapsAsPlanned() = runTest {
        val queue = queue()
        for ((core, shown) in mapOf(
            CoreUploadFailure.Blocked to UploadFailure.NotWritable,
            CoreUploadFailure.ReadOnly to UploadFailure.NotWritable,
            CoreUploadFailure.Unreadable to UploadFailure.Unreadable,
            CoreUploadFailure.Network to UploadFailure.Network,
            CoreUploadFailure.QuoteUnavailable to UploadFailure.Other,
            CoreUploadFailure.ViewOnceNotAllowed to UploadFailure.Other,
            CoreUploadFailure.Other to UploadFailure.Other
        )) {
            val (id) = send(queue, item("a"))
            tell(UploadEvent.Failed(id, core))
            assertEquals(core.name, listOf(UploadState.Failed(shown)), queue.states)
            assertEquals("kept for another try", 1, folders().size)
            queue.delete(id)
            runCurrent()
            assertTrue(queue.uploads.value.isEmpty() && folders().isEmpty())
        }
        assertTrue("the bubble says it", notices.isEmpty())
    }

    @Test
    fun aFileThatCannotBeMadeReadyIsTold() = runTest {
        sources.failures["gone"] = UploadFailure.Unreadable
        preparer.failures["long"] = PrepareResult.Failed(PrepareFailure.TooLarge)
        preparer.failures["full"] = PrepareResult.Failed(PrepareFailure.StorageFull)
        preparer.broken += "broken"
        val queue = queue()
        send(queue, item("gone"), item("long"), item("full"), item("broken"), item("fine"))
        val told = listOf(UploadFailure.Unreadable, UploadFailure.TooLarge, UploadFailure.StorageFull)
        assertEquals(
            (told + UploadFailure.Other).map { UploadState.Failed(it) } + UploadState.Uploading(null),
            queue.states
        )
        assertEquals(told.map { UploadNotice(chat, it) }, notices)
        assertEquals("the rest still go", listOf("fine.jpg"), given.map { it.name })
        assertEquals("only what was never read can still be needed", setOf("gone"), sources.held)
    }

    @Test
    fun aFailedAfterCancelEndsAsCancelled() = runTest {
        val queue = queue()
        for (failure in listOf(CoreUploadFailure.Network, CoreUploadFailure.Offline)) {
            val (id) = send(queue, item("a"))
            queue.cancel(id)
            runCurrent()
            tell(UploadEvent.Failed(id, failure))
            assertTrue(queue.uploads.value.isEmpty())
        }
    }

    @Test
    fun retryReusesThePreparedFileUnderANewId() = runTest {
        val queue = queue()
        val (id, second) = send(queue, item("a", "one"), item("b"), quote = "q")
        tell(UploadEvent.Failed(id, CoreUploadFailure.Network))
        queue.retry(id)
        runCurrent()
        val again = queue.uploads.value.last()
        assertEquals("after the one that is out", listOf(second, again.id), queue.uploads.value.map { it.id })
        assertFalse(again.id == id)
        tell(UploadEvent.Sent(second, "m"))
        assertEquals(listOf("one", null, "one"), given.map { it.caption })
        assertEquals("q", given.last().quoteId)
        assertEquals(given.first().path, given.last().path)
        assertTrue(File(given.last().path).exists())
        assertEquals("made ready once", 2, preparer.calls.size)
        tell(UploadEvent.Sent(again.id, "m2"))
        assertEquals(emptyList<String>(), folders())
    }

    @Test
    fun retryDropsAGoneReply() = runTest {
        val queue = queue()
        val (id) = send(queue, item("a"), quote = "q")
        tell(UploadEvent.Failed(id, CoreUploadFailure.QuoteUnavailable))
        assertEquals(listOf(UploadState.Failed(UploadFailure.Other)), queue.states)
        queue.retry(id)
        runCurrent()
        val again = queue.uploads.value.single().id
        tell(UploadEvent.Failed(again, CoreUploadFailure.QuoteUnavailable))
        assertEquals(listOf("q", "q", null), given.map { it.quoteId })
        assertFalse(queue.uploads.value.single().replies)
        tell(UploadEvent.Sent(again, "m"))
        assertTrue(queue.uploads.value.isEmpty())
    }

    @Test
    fun aBatchQualityOverridesTheSwitch() = runTest {
        quality.hd.value = true
        val queue = queue()
        queue.send(SendBatch(chat, listOf(item("switch"))))
        queue.send(SendBatch(chat, listOf(item("own")), hd = false))
        runCurrent()
        quality.hd.value = false
        assertEquals(listOf(true, false), queue.uploads.value.map { it.hd })
        tell(UploadEvent.Sent(queue.uploads.value.first().id, "m"))
        assertEquals(listOf(true, false), preparer.calls.map { it.hd })
    }

    @Test
    fun viewOnceOnlyWhereItIsAllowed() = runTest {
        val queue = queue()
        queue.send(SendBatch(chat, listOf(item("a")), viewOnce = true))
        queue.send(SendBatch(chat, listOf(item("b"), item("c")), viewOnce = true))
        runCurrent()
        assertEquals(listOf(true, false, false), queue.uploads.value.map { it.viewOnce })
    }

    @Test
    fun sendReturnsTheIdsInOrder() = runTest {
        val queue = queue()
        val first = queue.send(SendBatch(chat, listOf(item("a"), item("b"))))
        val second = queue.send(SendBatch(ChatId("other"), listOf(item("c"))))
        runCurrent()
        assertEquals(first + second, queue.uploads.value.map { it.id })
        assertEquals(listOf("chat", "chat", "other"), queue.uploads.value.map { it.chat.value })
    }

    @Test
    fun aDropFailsTheRunningItemAndTheRestWait() = runTest {
        val queue = queue()
        val (id, second) = send(queue, item("a"), item("b"))
        core(CoreState.Running(LinkStatus.Disconnected("lost")))
        tell(UploadEvent.Failed(id, CoreUploadFailure.Network))
        assertEquals(
            listOf(UploadState.Failed(UploadFailure.Network), UploadState.WaitingForConnection),
            queue.states
        )
        core(connected)
        assertEquals(second.value, given.last().caller)
    }

    @Test
    fun aStopBeforeStoredFailsTheItem() = runTest {
        val queue = queue()
        send(queue, item("a"), item("b"))
        core(CoreState.Stopped)
        assertEquals(
            listOf(UploadState.Failed(UploadFailure.Network), UploadState.WaitingForConnection),
            queue.states
        )
    }

    /** The message is in the archive: another try would send it twice. */
    @Test
    fun aStopAfterStoredLeavesNoRetry() = runTest {
        val queue = queue()
        val (id) = send(queue, item("a"))
        tell(UploadEvent.Stored(id, chat, "m"))
        core(CoreState.Stopped)
        assertTrue(queue.uploads.value.isEmpty())
        assertEquals(emptyList<String>(), folders())
    }

    /** Review of change 028: the item waited for an answer nobody would give, and all others behind it. */
    @Test
    fun aStopWhilePreparingOnlyDelaysTheItem() = runTest {
        val queue = queue()
        preparer.gate = CompletableDeferred()
        val (first, second) = send(queue, item("a"), item("b"))
        core(CoreState.Stopped)
        preparer.gate!!.complete(Unit)
        preparer.gate = null
        runCurrent()
        assertTrue("nobody would take it", given.isEmpty())
        assertEquals(List(2) { UploadState.WaitingForConnection }, queue.states)
        core(connected)
        tell(UploadEvent.Sent(first, "m"))
        assertEquals(listOf(first.value, second.value), given.map { it.caller })
        assertEquals("each made ready once", listOf("a", "b"), preparer.calls.map { it.source })
    }

    /** Review of change 028: a cloud app may take minutes to give up a file. */
    @Test
    fun aCancelledSlowFileDoesNotHoldUpTheRest() = runTest {
        sources.stubborn["cloud"] = CompletableDeferred()
        val queue = queue()
        val (cloud, next) = send(queue, item("cloud"), item("b"))
        assertTrue(given.isEmpty())
        queue.cancel(cloud)
        runCurrent()
        assertEquals(listOf(next.value), given.map { it.caller })
        sources.stubborn.getValue("cloud").complete(Unit)
        runCurrent()
        assertEquals("it does not come back", listOf(next), queue.uploads.value.map { it.id })
    }

    @Test
    fun nothingSurvivesARestart() = runTest {
        File(root, "old").mkdirs()
        File(root, "old/source").writeText("left")
        val queue = queue()
        assertTrue(queue.uploads.value.isEmpty())
        assertEquals(emptyList<String>(), folders())
        assertEquals("what it could read, too", 1, sources.releasedAll)
    }

    @Test
    fun anUnlinkEmptiesTheQueue() = runTest {
        for (gone in listOf(LinkStatus.LoggedOut, LinkStatus.Unlinked(null, null, null))) {
            core(connected)
            val queue = queue()
            val (id) = send(queue, item("a"), item("b"))
            core(CoreState.Running(gone))
            assertTrue(queue.uploads.value.isEmpty())
            assertEquals(id, bridge.cancelled.last())
            assertEquals(emptyList<String>(), folders())
            assertTrue(sources.held.isEmpty())
        }
    }

    /** The same photo twice in one send: each has its own hold on it. */
    @Test
    fun aSourceSentTwiceStaysReadableForTheSecond() = runTest {
        val queue = queue()
        preparer.gate = CompletableDeferred()
        val (first, second) = send(queue, item("a"), item("a"))
        assertEquals("the second still has to read it", setOf("a"), sources.held)
        queue.cancel(first)
        runCurrent()
        assertEquals(listOf("a", "a"), sources.copies)
        assertTrue(sources.held.isEmpty())
        queue.cancel(second)
        runCurrent()
        assertTrue(queue.uploads.value.isEmpty())
    }

    /** The send preview held them already: they are let go of once, not twice. */
    @Test
    fun holdsAreTakenOver() = runTest {
        val queue = queue()
        sources.hold("a")
        val (id) = queue.send(SendBatch(chat, listOf(item("a")), held = true)).also { runCurrent() }
        assertTrue(sources.held.isEmpty())
        tell(UploadEvent.Sent(id, "m"))
        assertTrue(queue.uploads.value.isEmpty())
    }

    /** A pasted picture's app may take it back at once; one that may be kept is copied at its turn. */
    @Test
    fun whatIsLentIsCopiedAtOnce() = runTest {
        sources.lent += "pasted"
        val queue = queue()
        preparer.gate = CompletableDeferred()
        send(queue, item("a"), item("b"), item("pasted"))
        assertEquals(setOf("pasted", "a"), sources.copies.toSet())
        assertEquals(setOf("b"), sources.held)
        assertTrue("its preview comes from the copy", previews.sources.any { it.endsWith("source") })
    }

    @Test
    fun aPreviewIsShownWhenThereIsOne() = runTest {
        val queue = queue()
        preparer.gate = CompletableDeferred()
        send(queue, item("a"))
        assertEquals(3 to 2, queue.uploads.value.single().media.let { it.width to it.height })
        assertTrue(File(queue.uploads.value.single().media.previewPath!!).exists())
        previews.works = false
        send(queue, item("b"))
        assertNull(queue.uploads.value.last().media.previewPath)
    }

    private fun drafts(scope: TestScope) = DefaultVoiceDrafts(
        voices,
        Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
        StandardTestDispatcher(scope.testScheduler)
    )

    private suspend fun VoiceDrafts.recorded(quoteId: String? = null): StopResult.Kept {
        val id = create(chat, quoteId)
        WavWriter(recording(id)).use { it.append(FloatArray(96_000) { 0.5f }) }
        finish(id, 2, ByteArray(64) { 7 })
        return StopResult.Kept(id, 2, ByteArray(64) { 7 })
    }

    private fun recordings(): Int = voices.list().orEmpty().size

    /** AC-17 (spec 029). */
    @Test
    fun aVoiceNoteWaitsItsTurnAndIsGoneOnceSent() = runTest {
        val note = drafts(this).recorded()
        val queue = queue()
        // The queue found it as one of an earlier run's: this test is about a new one.
        queue.uploads.value.forEach { assertEquals(UploadState.Failed(UploadFailure.Interrupted), it.state) }
        val photo = send(queue, item("a")).single()
        val voice = queue.sendVoice(chat, note, "q").also { runCurrent() }
        assertEquals("one at a time", 0, bridge.voices.size)
        val shown = queue.uploads.value.last()
        assertEquals(UploadKind.Voice to 2, shown.kind to shown.media.seconds)
        assertEquals(note.draft, shown.draft)
        tell(UploadEvent.Sent(photo, "m1"))
        assertEquals(listOf(voice to "q"), bridge.voices.map { it.caller to it.quoteId })
        tell(UploadEvent.Stored(voice, chat, "m2"))
        assertEquals(UploadState.Sending("m2"), queue.states.last())
        tell(UploadEvent.Sent(voice, "m2"))
        assertTrue(queue.uploads.value.none { it.id == voice })
        assertEquals(0, recordings())
    }

    /** AC-20: "Not sent", with Retry and Delete, and never by itself. */
    @Test
    fun aVoiceNoteOfAnEarlierRunComesBackUnsent() = runTest {
        drafts(this).recorded("q")
        val queue = queue()
        assertEquals(listOf(UploadState.Failed(UploadFailure.Interrupted)), queue.states)
        assertEquals("not by itself", 0, bridge.voices.size)
        queue.retry(queue.uploads.value.single().id)
        runCurrent()
        assertEquals("q", bridge.voices.single().quoteId)
        tell(UploadEvent.Failed(bridge.voices.single().caller, CoreUploadFailure.Network))
        assertEquals("kept for another try", 1, recordings())
        queue.delete(queue.uploads.value.single().id)
        runCurrent()
        assertEquals(0 to 0, queue.uploads.value.size to recordings())
    }

    @Test
    fun aVoiceNoteTheCoreCannotTakeFails() = runTest {
        val ways = mapOf(
            VoiceSendResult.Unreadable to UploadFailure.Unreadable,
            VoiceSendResult.NotRunning to UploadFailure.Network
        )
        drafts(this).recorded()
        val queue = queue()
        for ((result, failure) in ways) {
            bridge.voiceResult = result
            queue.retry(queue.uploads.value.single().id)
            runCurrent()
            assertEquals(listOf(UploadState.Failed(failure)), queue.states)
        }
    }

    @Test
    fun aWaitingVoiceNoteIsCancelledAndUnlinkingLosesAll() = runTest {
        core(CoreState.Running(LinkStatus.Connecting))
        drafts(this).recorded()
        val queue = queue()
        queue.retry(queue.uploads.value.single().id)
        runCurrent()
        assertEquals(listOf(UploadState.WaitingForConnection), queue.states)
        queue.cancel(queue.uploads.value.single().id)
        runCurrent()
        assertEquals(0 to 0, queue.uploads.value.size to recordings())

        drafts(this).recorded()
        core(CoreState.Running(LinkStatus.LoggedOut))
        assertEquals(0, recordings())
    }

    @Test
    fun aVoiceNoteThatFailedLateIsStillThereAfterARestart() = runTest {
        drafts(this).recorded()
        val queue = queue()
        queue.retry(queue.uploads.value.single().id)
        runCurrent()
        val id = bridge.voices.single().caller
        tell(UploadEvent.Stored(id, chat, "m"))
        assertEquals("not twice, should it stop now", 0, voices.walk().count { it.name == "note.bin" })
        tell(UploadEvent.Failed(id, CoreUploadFailure.Network))
        assertEquals(1, drafts(this).restore().size)
    }

    @Test
    fun aFullPhoneStopsNothing() = runTest {
        drafts(this).recorded()
        val real = drafts(this)
        disk = object : VoiceDrafts by real {
            override suspend fun stored(id: VoiceDraftId) = throw IOException("no space left")
        }
        val queue = queue()
        queue.retry(queue.uploads.value.single().id)
        runCurrent()
        val id = bridge.voices.single().caller
        tell(UploadEvent.Stored(id, chat, "m"))
        tell(UploadEvent.Sent(id, "m"))
        assertEquals(0 to 0, queue.uploads.value.size to recordings())
    }
}
