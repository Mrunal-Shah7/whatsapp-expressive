package com.xenostar.zapfast.feature.conversation.send

import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.upload.MediaSent
import com.xenostar.zapfast.core.data.upload.SentMedia
import com.xenostar.zapfast.core.model.CropFrame
import com.xenostar.zapfast.core.model.DraftItem
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeSendDrafts
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.feature.conversation.R
import com.xenostar.zapfast.feature.conversation.attaching
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BIG = 150L * 1024 * 1024

/** AC-4 to AC-6, AC-9 and AC-11 (spec 028): what the send preview shows, and what goes out. */
@RunWith(AndroidJUnit4::class)
class SendViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val maya = SampleConversations.maya
    private val drafts = FakeSendDrafts()
    private val uploads = FakeUploadRepository()
    private val composer = FakeComposerRepository()
    private val sent = MediaSent()
    private val effects = mutableListOf<SendEffect>()
    private val attach = attaching(drafts, sent = sent)

    private fun item(id: String, mime: String = "image/jpeg", size: Long = 5L, caption: String? = null) =
        DraftItem(id, SendItem("content://$id", mime, size, null, SendOrigin.Gallery, caption = caption))

    private fun previewing(draft: SendDraft, block: suspend TestScope.(SendViewModel) -> Unit) =
        runTest(main.dispatcher) {
            drafts.drafts.value = mapOf(maya.id to draft)
            val chats = FakeChatRepository().apply { chats.value = listOf(maya) }
            val vm = SendViewModel(maya.id.value, attach, uploads, chats, composer)
            backgroundScope.launch { vm.effects.collect { effects += it } }
            runCurrent()
            block(vm)
        }

    private fun draft(vararg items: DraftItem, reply: DraftReply? = null, typed: String? = null) =
        SendDraft(items.toList(), items.first().id, SendOrigin.Gallery, reply, typed)

    @Test
    fun sendGivesTheItemsOnceWithTheReply() = previewing(
        draft(item("a", caption = "Look"), item("b"), reply = DraftReply("m1", "Maya", "Hi", null), typed = "Look")
    ) { vm ->
        assertEquals("Look", vm.state.value.caption.text)
        vm.onCaption("a", TextFieldValue("  Look here "))
        vm.onShow("b")
        vm.onCaption("b", TextFieldValue("   "))
        runCurrent()
        assertEquals("   ", vm.state.value.caption.text)
        assertEquals(true, vm.onSend())
        assertNull("a second tap", vm.onSend())
        runCurrent()
        val batch = uploads.batches.single()
        assertEquals(listOf("Look here", null), batch.items.map { it.caption })
        assertEquals("m1" to true, batch.quoteId to batch.held)
        assertEquals(SentMedia("Look", "m1", UploadId("upload-2")), sent.take(maya.id))
        assertEquals(listOf<SendEffect>(SendEffect.Leave), effects)
        assertEquals("it does not empty while it leaves", 2, vm.state.value.items.size)
    }

    @Test
    fun theShownQualityIsSent() = previewing(draft(item("a"))) { vm ->
        vm.onHd()
        runCurrent()
        assertTrue(vm.state.value.hd)
        vm.onSend()
        assertEquals(true, uploads.batches.single().hd)
    }

    @Test
    fun aLargeVideoBlocksSendInHd() = previewing(draft(item("a"), item("v", "video/mp4", BIG))) { vm ->
        assertTrue(vm.state.value.canSend)
        vm.onHd()
        runCurrent()
        assertEquals(listOf(false, true), vm.state.value.items.map { it.tooLarge })
        assertFalse(vm.state.value.canSend)
        assertNull(vm.onSend())
        assertTrue("the draft is still there", maya.id in drafts.drafts.value)
        vm.onRemove("v")
        runCurrent()
        assertTrue(vm.state.value.canSend)
    }

    @Test
    fun viewOnceOnlyForOnePhoto() = previewing(draft(item("a"), item("b"))) { vm ->
        assertFalse(vm.state.value.showsViewOnce)
        vm.onRemove("b")
        runCurrent()
        assertTrue(vm.state.value.showsViewOnce)
        vm.onViewOnce()
        runCurrent()
        vm.onSend()
        assertTrue(uploads.batches.single().viewOnce)
    }

    @Test
    fun aDocumentHasNoQuality() = previewing(draft(item("d", "application/pdf"))) { vm ->
        assertFalse(vm.state.value.showsHd || vm.state.value.showsViewOnce)
    }

    @Test
    fun discardAsksAndSendsNothing() = previewing(draft(item("a"))) { vm ->
        vm.onClose()
        runCurrent()
        assertTrue(vm.state.value.discarding)
        vm.onKeep()
        runCurrent()
        assertFalse(vm.state.value.discarding)
        assertTrue(effects.isEmpty())
        vm.onClose()
        vm.onDiscard()
        runCurrent()
        assertEquals(listOf(maya.id), drafts.discarded)
        assertEquals(listOf<SendEffect>(SendEffect.Leave), effects)
        assertTrue(uploads.batches.isEmpty())
    }

    /** AC-7: the editor starts from the last Done; Cancel leaves the photo as it was. */
    @Test
    fun cropAndRotate() = previewing(draft(item("a"), item("v", "video/mp4"))) { vm ->
        assertTrue(vm.state.value.showsCrop)
        vm.onCrop()
        runCurrent()
        assertEquals("a" to CropFrame(), vm.state.value.crop?.let { it.id to it.frame })
        vm.onCropFrame(CropFrame().turned())
        vm.onCropCancel()
        runCurrent()
        assertNull(vm.state.value.crop)
        assertTrue(drafts.edits.isEmpty())
        vm.onCrop()
        vm.onCropFrame(CropFrame().turned())
        vm.onCropDone()
        assertEquals(listOf("a" to PhotoEdit(1, null)), drafts.edits)
        vm.onCrop()
        runCurrent()
        assertEquals(1, vm.state.value.crop?.frame?.turns)
        vm.onCropFrame(CropFrame())
        vm.onCropDone()
        assertEquals("a" to null, drafts.edits.last())
        vm.onShow("v")
        runCurrent()
        assertFalse("videos are sent uncut", vm.state.value.showsCrop)
        vm.onCrop()
        runCurrent()
        assertNull(vm.state.value.crop)
    }

    /** The last item taken out, or the phone unlinked. */
    @Test
    fun withoutADraftItLeaves() = previewing(draft(item("a"))) { vm ->
        vm.onRemove("a")
        runCurrent()
        assertEquals(listOf<SendEffect>(SendEffect.Leave), effects)
        assertNull(vm.onSend())
    }

    /** Also of the pick that opened it, which was over before the screen was there. */
    @Test
    fun whatWasLeftOutIsSaid() {
        drafts.results.value = mapOf(maya.id to PickResult(1, leftOutOverCount = true))
        previewing(draft(item("a"))) {
            assertEquals(listOf<SendEffect>(SendEffect.Said(listOf(R.string.attach_over_count))), effects)
            assertTrue(drafts.results.value.isEmpty())
        }
    }

    @Test
    fun nothingGoesWhereTheOwnerCannotWrite() = previewing(draft(item("a"))) { vm ->
        composer.blocked.value = setOf(maya.id.value)
        runCurrent()
        assertNull(vm.onSend())
        assertTrue(uploads.batches.isEmpty())
    }

    @Test
    fun theStateNamesNothing() = previewing(draft(item("a", caption = "Secret"))) { vm ->
        val text = "${vm.state.value} ${vm.state.value.items}"
        for (word in listOf("Secret", "Maya", "content:")) assertFalse(word, word in text)
    }
}
