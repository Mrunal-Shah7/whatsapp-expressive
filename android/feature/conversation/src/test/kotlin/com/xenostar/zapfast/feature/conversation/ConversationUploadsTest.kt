package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadNotice
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository.Call
import com.xenostar.zapfast.core.testing.FakePinRepository
import com.xenostar.zapfast.core.testing.FakeTextClipboard
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-12 (spec 028): uploads in the conversation: selecting, deleting, trying again, and what is told and felt. */
@RunWith(AndroidJUnit4::class)
class ConversationUploadsTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val conversations = FakeConversationRepository()
    private val maya = SampleConversations.maya.copy(unread = 0)
    private val chats = FakeChatRepository().apply { this.chats.value = listOf(maya) }
    private val link = FakeLinkRepository()
    private val actions = FakeMessageActionsRepository()
    private val uploads = FakeUploadRepository()
    private val effects = mutableListOf<SelectionEffect>()
    private val now = SampleConversations.mayaMessages.maxOf { it.timeMs } + 60_000L
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)

    private fun viewModel() = ConversationViewModel(
        maya.id.value,
        conversations,
        chats,
        link,
        VisibleChat(),
        { SampleChats.ZONE },
        ApplicationProvider.getApplicationContext<Context>(),
        main.dispatcher,
        FakeComposerRepository(),
        clock,
        FakeMediaRepository(),
        actions,
        FakeTextClipboard(),
        ReplyRequests(),
        FakeForwardRepository(),
        FakePinRepository(),
        uploads
    ) { _, _, _ -> Handover.Opened }

    /** The chat on screen. */
    private fun selecting(block: suspend TestScope.(ConversationViewModel) -> Unit) = runTest(main.dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.effects.collect { effects += it } }
        conversations.ownIds.value = setOf(SampleConversations.OWN_ID)
        link.state.value = CoreState.Running(LinkStatus.Connected)
        vm.onScreen(true)
        conversations.window(maya.id).value = SampleConversations.mayaConversation
        runCurrent()
        block(vm)
    }

    private fun TestScope.pick(vm: ConversationViewModel, vararg ids: String) {
        ids.forEach {
            vm.onToggle(it)
            runCurrent()
        }
    }

    private fun failed(): List<Int> = effects.filterIsInstance<SelectionEffect.Failed>().map { it.words }

    private fun upload(id: String, state: UploadState) = PendingUpload(
        UploadId(id),
        maya.id,
        UploadKind.Photo,
        UploadMedia("image/jpeg", 5L, null, null, null, null, null),
        null,
        replies = false,
        viewOnce = false,
        hd = false,
        state = state,
        sentAtMs = clock.millis()
    )

    private val lost = UploadState.Failed(UploadFailure.Network)

    private val ConversationViewModel.shownUploads: List<ConvItem.Upload>
        get() = state.value.items.filterIsInstance<ConvItem.Upload>()

    /** AC-12 (spec 028): a failed upload is only here, so the connection does not matter. */
    @Test
    fun aFailedUploadIsDeletedOffline() = selecting { vm ->
        uploads.uploads.value = listOf(upload("a", lost), upload("b", UploadState.Uploading(4)))
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        vm.shownUploads.forEach(vm::onSelectUpload)
        runCurrent()
        val selection = vm.state.value.selection!!
        assertEquals("one on its way is not selected", setOf("u:a"), selection.ids)
        assertEquals(setOf(SelectionAction.Delete), selection.actions)
        assertTrue(selection.deletes)
        vm.onAction(SelectionAction.Delete)
        runCurrent()
        assertEquals(PanelUi.Delete(1, everyone = false), vm.state.value.panel)
        vm.onDeleteForMe()
        runCurrent()
        assertEquals(listOf(UploadId("a")), uploads.deleted)
        assertTrue(actions.calls.isEmpty())
        assertNull(vm.state.value.selection)
        assertTrue("nothing to complain of", failed().isEmpty())
    }

    /** With messages beside it the only thing left to do is Delete, for the owner alone. */
    @Test
    fun aFailedUploadAmongMessages() = selecting { vm ->
        uploads.uploads.value = listOf(upload("a", lost))
        runCurrent()
        pick(vm, "m3", "u:a")
        assertEquals(setOf(SelectionAction.Delete), vm.state.value.selection!!.actions)
        vm.onAction(SelectionAction.Delete)
        runCurrent()
        assertEquals(PanelUi.Delete(2, everyone = false), vm.state.value.panel)
        vm.onDeleteForMe()
        runCurrent()
        assertEquals(listOf<Call>(Call.DeleteForMe(maya.id, listOf("m3"))), actions.calls)
        assertEquals(listOf(UploadId("a")), uploads.deleted)
        // Tried again, it is another one: it is not selected any more.
        uploads.uploads.value = listOf(upload("a", lost))
        runCurrent()
        pick(vm, "u:a")
        uploads.uploads.value = listOf(upload("a2", UploadState.Waiting))
        runCurrent()
        assertNull(vm.state.value.selection)
    }

    @Test
    fun cancelAndRetryAreTwoThings() = selecting { vm ->
        vm.onCancelUpload(UploadId("a"))
        vm.onRetryUpload(UploadId("b"))
        assertEquals(listOf(UploadId("a")) to listOf(UploadId("b")), uploads.cancelled to uploads.retried)
    }

    /** Only this chat's, while it is on screen; a failure on the way is felt, and said by its bubble. */
    @Test
    fun whatStopsAnUploadIsTold() = selecting { vm ->
        val felt = mutableListOf<Unit>()
        backgroundScope.launch { vm.failures.collect { felt += it } }
        runCurrent()
        uploads.notices.emit(UploadNotice(ChatId("other"), UploadFailure.Unreadable))
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.StorageFull))
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.TooLarge))
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.Unreadable))
        runCurrent()
        val words = listOf(R.string.media_storage_full, R.string.upload_too_large, R.string.upload_unreadable)
        assertEquals(words, failed())
        felt.clear()
        uploads.uploads.value = listOf(upload("a", UploadState.Uploading(4)))
        runCurrent()
        assertTrue(felt.isEmpty())
        uploads.uploads.value = listOf(upload("a", lost))
        runCurrent()
        assertEquals(1, felt.size)
        uploads.uploads.value = listOf(upload("a", lost), upload("b", UploadState.Waiting))
        runCurrent()
        assertEquals("once", 1, felt.size)
        vm.onScreen(false)
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.StorageFull))
        runCurrent()
        assertEquals(3, failed().size)
    }
}
