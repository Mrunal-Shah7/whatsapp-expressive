package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DraftItem
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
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
import com.xenostar.zapfast.core.testing.FakeSendDrafts
import com.xenostar.zapfast.core.testing.FakeTextClipboard
import com.xenostar.zapfast.core.testing.FakeUploadRepository
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import com.xenostar.zapfast.feature.conversation.voice.voiceParts
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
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
    private val drafts = FakeSendDrafts()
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
        uploads,
        attaching(drafts), keeping(),
        voiceParts()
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
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.TooLarge, UploadKind.Video))
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.TooLarge, UploadKind.Document))
        uploads.notices.emit(UploadNotice(maya.id, UploadFailure.Unreadable))
        runCurrent()
        val words = listOf(
            R.string.media_storage_full,
            R.string.upload_too_large,
            R.string.attach_over_size,
            R.string.upload_unreadable
        )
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
        assertEquals(4, failed().size)
    }

    /** AC-9 (spec 028): what is picked takes the text and the reply along; the sheet closes. */
    @Test
    fun aPickTakesTheTextAndTheReply() = selecting { vm ->
        vm.onValueChange(TextFieldValue("Look"))
        vm.onReply(SampleConversations.mayaMessages.last())
        vm.onAttach(AttachPage.Share)
        assertEquals(AttachPage.Share, vm.composerUi.value.attach)
        vm.onPicked(emptyList(), SendOrigin.Gallery)
        assertEquals("nothing was picked", AttachPage.Share, vm.composerUi.value.attach)
        vm.onPicked(listOf("content://a"), SendOrigin.Gallery)
        assertNull(vm.composerUi.value.attach)
        val added = drafts.added.single()
        assertEquals(listOf("content://a"), added.sources)
        assertEquals("Look" to "m6", added.typed to added.reply?.id)
        assertEquals("the field keeps it until it is sent", "Look", vm.composerUi.value.value.text)
    }

    /** The sheet would hide the words. */
    @Test
    fun aProblemWithAttachingClosesTheSheet() = selecting { vm ->
        vm.onAttach(AttachPage.Camera)
        vm.onAttachProblem(R.string.attach_no_app)
        runCurrent()
        assertNull(vm.composerUi.value.attach)
        assertEquals(listOf(R.string.attach_no_app), failed())
    }

    /** Review of the screens (change 028): a text sent while its files were being read went out twice. */
    @Test
    fun aTextSentMeanwhileIsNoCaption() = selecting { vm ->
        fun arrive() {
            val item = SendItem("content://a", "image/jpeg", 5L, null, SendOrigin.Gallery, caption = "Look")
            drafts.drafts.value =
                mapOf(maya.id to SendDraft(listOf(DraftItem("a", item)), "a", SendOrigin.Gallery, typed = "Look"))
        }

        fun caption() = drafts.drafts.value.getValue(maya.id).items.single().item.caption
        vm.onValueChange(TextFieldValue("Look"))
        vm.onPicked(listOf("content://a"), SendOrigin.Gallery)
        arrive()
        runCurrent()
        assertEquals("Look", caption())
        drafts.drafts.value = emptyMap()
        runCurrent()
        vm.onPicked(listOf("content://a"), SendOrigin.Gallery)
        vm.onValueChange(TextFieldValue(""))
        arrive()
        runCurrent()
        assertEquals("", caption())
    }

    /** Only this chat's, and only when there is no send preview to say it. */
    @Test
    fun whatWasLeftOutIsSaid() = selecting { vm ->
        fun said() = effects.filterIsInstance<SelectionEffect.LeftOut>().map { it.words }
        val both = PickResult(0, leftOutTooLarge = true, leftOutOverCount = true)
        drafts.results.value = mapOf(ChatId("other") to both, maya.id to PickResult(0))
        runCurrent()
        assertTrue(said().isEmpty())
        drafts.results.value = mapOf(maya.id to both)
        runCurrent()
        drafts.results.value = mapOf(maya.id to PickResult(0, failure = UploadFailure.StorageFull))
        runCurrent()
        val limits = listOf(R.string.attach_over_size, R.string.attach_over_count)
        assertEquals(listOf(limits, listOf(R.string.media_storage_full)), said())
        val item = SendItem("content://a", "image/jpeg", 5L, null, SendOrigin.Gallery)
        drafts.drafts.value = mapOf(maya.id to SendDraft(listOf(DraftItem("a", item)), "a", SendOrigin.Gallery))
        drafts.results.value = mapOf(maya.id to both)
        runCurrent()
        assertEquals("the send preview says it", 2, said().size)
        assertEquals(both, drafts.takeResult(maya.id))
        assertFalse(vm.hd.value)
    }

    /** The attach sheet is not there while editing, and what is edited is no caption. */
    @Test
    fun theAttachSheetGoesWithTheComposer() = runTest(main.dispatcher) {
        val repository = FakeComposerRepository()
        val composer = ComposerController(maya.id, backgroundScope, clock, repository)
        composer.update(maya, connected = true, emptySet(), emptyList()) { null }
        composer.attach(AttachPage.Camera)
        assertEquals(AttachPage.Camera, composer.ui.value.attach)
        val mine = SampleConversations.mayaMessages.last { it.fromMe && it.content is MessageContent.Text }
        composer.edit(mine.copy(timeMs = clock.millis(), receipt = Receipt.Read))
        assertNull(composer.ui.value.attach)
        composer.attach(AttachPage.Share)
        assertNull("not while editing", composer.ui.value.attach)
        assertEquals("" to null, composer.forMedia())
        composer.cancel()
        composer.attach(AttachPage.Share)
        assertEquals(AttachPage.Share, composer.ui.value.attach)
        repository.blocked.value = setOf(maya.id.value)
        runCurrent()
        assertNull("nor where the owner cannot write", composer.ui.value.attach)
    }
}
