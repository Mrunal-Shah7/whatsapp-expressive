package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import com.xenostar.zapfast.core.testing.FakePreviewMaker
import com.xenostar.zapfast.core.testing.FakeSendQualityStore
import com.xenostar.zapfast.core.testing.FakeUploadSources
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** AC-4 to AC-6 and AC-19 (spec 028): what the send preview holds, and that nothing is left of what it let go. */
class SendDraftsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val bridge = FakeCoreBridge().apply { state.value = CoreState.Running(LinkStatus.Connected) }
    private val previews = FakePreviewMaker()
    private val sources = FakeUploadSources()
    private val quality = FakeSendQualityStore()
    private val chat = ChatId("chat")
    private val results = mutableListOf<PickResult>()
    private var gate: CompletableDeferred<Unit>? = null

    /** By its name: "v…" a video, "d…" a document; with "big" over the limit. */
    private val files = PickedFiles { source, origin ->
        gate?.await()
        val mime = when (source.first()) {
            'v' -> "video/mp4"
            'd' -> "application/pdf"
            else -> "image/jpeg"
        }
        SendItem(source, mime, if ("big" in source) SendRules.MAX_BYTES + 1 else 5L, "$source.x", origin)
    }

    private fun TestScope.drafts(): SendDrafts {
        val drafts = DefaultSendDrafts(
            bridge,
            files,
            previews,
            sources,
            UploadFolder(folder.root),
            HdSwitch(quality, backgroundScope),
            backgroundScope,
            StandardTestDispatcher(testScheduler)
        )
        backgroundScope.launch {
            drafts.results.collect { all -> all.keys.forEach { chat -> drafts.takeResult(chat)?.let(results::add) } }
        }
        runCurrent()
        return drafts
    }

    private fun TestScope.add(
        drafts: SendDrafts,
        vararg names: String,
        origin: SendOrigin = SendOrigin.Gallery,
        typed: String? = null,
        reply: DraftReply? = null
    ) {
        drafts.add(chat, names.toList(), origin, typed, reply)
        runCurrent()
    }

    private val SendDrafts.draft: SendDraft? get() = drafts.value[chat]
    private val SendDrafts.names: List<String?> get() = draft?.items.orEmpty().map {
        it.item.fileName?.removeSuffix(".x")
    }

    private fun left(): List<String> = File(folder.root, "picked").list().orEmpty().toList()

    private fun assertNothingLeft() {
        assertEquals("files", emptyList<String>(), left())
        assertEquals("holds", emptySet<String>(), sources.held)
    }

    @Test
    fun theFirstPickMakesTheDraft() = runTest {
        val drafts = drafts()
        val reply = DraftReply("m", "Maya", "Hey", null)
        add(drafts, "a", "b", typed = "typed", reply = reply)
        val draft = drafts.draft!!
        assertEquals(listOf("typed", null), draft.items.map { it.item.caption })
        assertEquals(reply to "typed", draft.reply to draft.typed)
        assertEquals(draft.items.first().id, draft.current)
        assertTrue(draft.items.all { File(it.thumbnail!!).exists() })
        assertEquals(setOf("a", "b"), sources.held)
        assertTrue("nothing to say", results.isEmpty())
        // A later one joins at the end, and brings neither.
        add(drafts, "c", origin = SendOrigin.Document, typed = "later", reply = reply.copy(id = "n"))
        assertEquals(listOf("a", "b", "c"), drafts.names)
        assertEquals(listOf("typed", null, null), drafts.draft!!.items.map { it.item.caption })
        assertEquals("m" to SendOrigin.Gallery, drafts.draft!!.reply!!.id to drafts.draft!!.origin)
        assertEquals(drafts.draft!!.items.last().id, drafts.draft!!.current)
        assertNull("another chat has none", drafts.drafts.value[ChatId("other")])
    }

    @Test
    fun blankTextIsNoCaption() = runTest {
        val drafts = drafts()
        add(drafts, "a", typed = "  ")
        assertNull(drafts.draft!!.items.single().item.caption)
        assertNull(drafts.draft!!.typed)
    }

    @Test
    fun whatIsTooLargeOrTooManyIsLeftOut() = runTest {
        val drafts = drafts()
        val many = (1..35).map { "p$it" }.toTypedArray()
        add(drafts, "dbig", "vbig", *many)
        assertEquals("a video will be shrunk", listOf("vbig") + many.take(29), drafts.names)
        assertEquals(listOf(PickResult(30, leftOutTooLarge = true, leftOutOverCount = true)), results)
        assertEquals("the rest is let go", drafts.names.toSet(), sources.held)
        add(drafts, "one more")
        assertEquals(PickResult(0, leftOutOverCount = true), results.last())
        assertEquals(30, drafts.names.size)
    }

    @Test
    fun allLeftOutMakesNoDraft() = runTest {
        quality.hd.value = true
        val drafts = drafts()
        add(drafts, "dbig", "vbig")
        assertNull(drafts.draft)
        assertEquals(listOf(PickResult(0, leftOutTooLarge = true)), results)
        assertNothingLeft()
    }

    @Test
    fun captionsStayWithTheirItems() = runTest {
        val drafts = drafts()
        add(drafts, "a", "b", "c", typed = "typed")
        val (a, b, c) = drafts.draft!!.items.map { it.id }
        drafts.caption(chat, b, "two")
        drafts.show(chat, b)
        drafts.remove(chat, a)
        runCurrent()
        assertEquals(listOf("two", null), drafts.draft!!.items.map { it.item.caption })
        assertEquals("still shown", b, drafts.draft!!.current)
        assertNull("the typed text went with its item", drafts.draft!!.typed)
        assertEquals(setOf("b", "c"), sources.held)
        drafts.show(chat, c)
        drafts.remove(chat, c)
        assertEquals("the one before the last", b, drafts.draft!!.current)
        drafts.remove(chat, b)
        runCurrent()
        assertNull("the last takes the draft along", drafts.draft)
        assertNothingLeft()
    }

    @Test
    fun viewOnceEndsWithTheSinglePhoto() = runTest {
        val drafts = drafts()
        add(drafts, "a")
        assertFalse(drafts.draft!!.viewOnce)
        drafts.viewOnce(chat, true)
        assertTrue(drafts.draft!!.viewOnce)
        add(drafts, "b")
        assertFalse(drafts.draft!!.viewOnce)
        drafts.remove(chat, drafts.draft!!.items.last().id)
        assertFalse("it does not come back", drafts.draft!!.viewOnce)
        drafts.discard(chat)
        add(drafts, "v")
        drafts.viewOnce(chat, true)
        assertFalse("not for a video", drafts.draft!!.viewOnce)
    }

    /** Its app may take it back as soon as it is told. */
    @Test
    fun aPastedPictureIsCopiedBeforeItsAppIsTold() = runTest {
        val drafts = drafts()
        var told = 0
        drafts.add(chat, listOf("a"), SendOrigin.Pasted) {
            told++
            assertEquals(listOf("a"), sources.copies)
        }
        runCurrent()
        assertEquals(1, told)
        val source = drafts.draft!!.items.single().item.source
        assertEquals(setOf(source), sources.held)
        assertTrue(File(source).exists())
        sources.failures["full"] = UploadFailure.StorageFull
        drafts.add(chat, listOf("full"), SendOrigin.Pasted) { told++ }
        runCurrent()
        assertEquals("told of a failure too", 2, told)
        assertEquals(listOf(PickResult(0, failure = UploadFailure.StorageFull)), results)
        assertEquals(1, drafts.names.size)
    }

    @Test
    fun takeGivesTheHoldsAway() = runTest {
        val drafts = drafts()
        add(drafts, "a", "b")
        val taken = drafts.take(chat)!!
        runCurrent()
        assertEquals(2, taken.items.size)
        assertNull(drafts.draft)
        assertNull(drafts.take(chat))
        assertEquals("for the queue", setOf("a", "b"), sources.held)
        assertEquals("its pictures are done with", emptyList<String>(), left())
    }

    /** The owner sends, discards or unlinks while a later pick is still being read. */
    @Test
    fun aPickForADraftThatIsGoneIsLetGo() = runTest {
        val drafts = drafts()
        val ends = listOf<(SendDrafts) -> Unit>(
            { it.discard(chat) },
            { it.take(chat)!!.items.forEach { item -> sources.release(item.item.source) } },
            { bridge.state.value = CoreState.Running(LinkStatus.LoggedOut) }
        )
        for (end in ends) {
            add(drafts, "a")
            gate = CompletableDeferred()
            add(drafts, "b")
            assertTrue("Send waits for it", drafts.draft!!.adding)
            end(drafts)
            runCurrent()
            assertNull(drafts.draft)
            gate!!.complete(Unit)
            gate = null
            runCurrent()
            assertNull(drafts.draft)
            assertNothingLeft()
            bridge.state.value = CoreState.Running(LinkStatus.Connected)
            runCurrent()
        }
    }

    @Test
    fun sendWaitsOnlyWhileAPickIsRead() = runTest {
        val drafts = drafts()
        add(drafts, "a")
        assertFalse(drafts.draft!!.adding)
        gate = CompletableDeferred()
        add(drafts, "b")
        add(drafts, "c")
        assertTrue(drafts.draft!!.adding)
        gate!!.complete(Unit)
        runCurrent()
        assertFalse(drafts.draft!!.adding)
        assertEquals("in the order picked", listOf("a", "b", "c"), drafts.names)
    }

    /** Review of the screens (change 028): a cloud file's picture may take long, or never come. */
    @Test
    fun aSlowThumbnailHoldsUpNothing() = runTest {
        val drafts = drafts()
        previews.gate = CompletableDeferred()
        add(drafts, "v1", "v2")
        add(drafts, "b")
        assertEquals(listOf("v1", "v2", "b"), drafts.names)
        assertFalse(drafts.draft!!.adding)
        assertNull(drafts.draft!!.items.first().thumbnail)
        previews.gate!!.complete(Unit)
        runCurrent()
        assertTrue(drafts.draft!!.items.all { it.thumbnail != null })
    }

    /** AC-7: the picked file stays; new names, because the image loader keeps a picture by its path. */
    @Test
    fun anEditShowsUnderANewName() = runTest {
        val drafts = drafts()
        add(drafts, "a", "b")
        val id = drafts.draft!!.current
        val before = drafts.draft!!.items.first()
        val edit = PhotoEdit(1, null)
        previews.gate = CompletableDeferred()
        drafts.edit(chat, id, edit)
        runCurrent()
        assertTrue("Send waits", drafts.draft!!.adding && drafts.draft!!.items.first().editing)
        assertEquals("the old picture stays", before.thumbnail, drafts.draft!!.items.first().thumbnail)
        previews.gate!!.complete(Unit)
        runCurrent()
        val after = drafts.draft!!.items.first()
        assertFalse(drafts.draft!!.adding || after.editing)
        assertEquals(edit to "a", after.item.edit to after.item.source)
        assertTrue(after.thumbnail != before.thumbnail && after.large != null)
        assertEquals("the old one is gone", 3, left().size)
        drafts.edit(chat, id, null)
        runCurrent()
        val back = drafts.draft!!.items.first()
        assertEquals(null to null, back.item.edit to back.large)
        assertEquals(2, left().size)
        drafts.discard(chat)
        runCurrent()
        assertNothingLeft()
    }

    @Test
    fun anEditThatFailsOrComesTooLateChangesNothing() = runTest {
        val drafts = drafts()
        add(drafts, "a")
        val before = drafts.draft!!
        previews.works = false
        drafts.edit(chat, before.current, PhotoEdit(1, null))
        runCurrent()
        assertEquals(before, drafts.draft)
        assertEquals(listOf(PickResult(0, failure = UploadFailure.Unreadable)), results)
        previews.works = true
        previews.gate = CompletableDeferred()
        drafts.edit(chat, before.current, PhotoEdit(2, null))
        runCurrent()
        drafts.discard(chat)
        previews.gate!!.complete(Unit)
        runCurrent()
        assertNothingLeft()
        assertEquals("nothing is said of it", 1, results.size)
        add(drafts, "b")
        assertFalse("the next draft does not wait", drafts.draft!!.adding)
    }

    /** AC-19: what is made for an item that is gone by then goes too. */
    @Test
    fun aLateThumbnailLeavesNothing() = runTest {
        val drafts = drafts()
        previews.gate = CompletableDeferred()
        add(drafts, "a", "b")
        drafts.discard(chat)
        previews.gate!!.complete(Unit)
        runCurrent()
        assertNothingLeft()
    }
}
