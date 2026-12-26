package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.ActionFailure
import com.xenostar.zapfast.core.data.ActionOutcome
import com.xenostar.zapfast.core.data.ForwardOutcome
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.REVOKE_WINDOW_MS
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.SaveResult
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.SoundOwner
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.samples.SampleConversations
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeComposerRepository
import com.xenostar.zapfast.core.testing.FakeConversationRepository
import com.xenostar.zapfast.core.testing.FakeForwardRepository
import com.xenostar.zapfast.core.testing.FakeLinkRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository
import com.xenostar.zapfast.core.testing.FakeMessageActionsRepository.Call
import com.xenostar.zapfast.core.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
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

/** Spec 019, "Viewer": the opened item, its download, the chat shown while the viewer is, and closing when it goes. */
@RunWith(AndroidJUnit4::class)
class ViewerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val conversations = FakeConversationRepository()
    private val media = FakeMediaRepository()
    private val visible = VisibleChat()
    private val pip = PictureInPicture()
    private val chat = SampleConversations.maya.id
    private val opened = mutableListOf<String>()
    private val shared = mutableListOf<String>()
    private var sharing = Handover.Chooser
    private val saves = mutableListOf<Pair<String, MediaKind>>()
    private var saving = CompletableDeferred<SaveResult>()
    private val link = FakeLinkRepository()
    private val actions = FakeMessageActionsRepository()
    private val replies = ReplyRequests()
    private val forwards = FakeForwardRepository()
    private var now = 0L
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)
    }
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val photo = SampleConversations.mayaMessages[0].copy(
        id = "p1",
        fromMe = true,
        content = MessageContent.Media(
            MediaKind.Photo,
            Attachment("image/jpeg", 184_000L, 1600, 1200, null, null, null, null, null),
            "The view from last time"
        )
    )

    private val sound = AppSound()

    private fun album(id: String, timeMs: Long, video: Boolean = false) =
        AlbumItem(id, timeMs, video, null, null, "", false, null, 1080, 1920, null, 0L, "image/jpeg")

    private fun test(
        pages: Map<String?, List<AlbumItem>> = emptyMap(),
        block: suspend TestScope.(ViewerViewModel) -> Unit
    ) = runTest(main.dispatcher) {
        media.albumPages += pages
        conversations.window(chat).value =
            conversations.window(chat).value.copy(messages = listOf(photo), loaded = true)
        val vm = ViewerViewModel(
            ViewerRequest(chat, "p1", single = false, startMs = 0),
            conversations,
            media,
            visible,
            pip,
            FakeChatRepository().apply { chats.value = listOf(SampleConversations.maya) },
            FakeComposerRepository(),
            link,
            actions,
            replies,
            forwards,
            clock,
            { path, _, _ ->
                opened += path
                Handover.Opened
            },
            { path, _, _ ->
                shared += path
                sharing
            },
            { path, kind, _, _, _ ->
                saves += path to kind
                saving.await()
            },
            sound,
            context
        )
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        block(vm)
    }

    @Test
    fun showsTheOpenedItemAndItsSavedFile() = test { vm ->
        val item = vm.state.value.items.single()
        assertEquals("You", item.sender)
        assertEquals("The view from last time", item.caption)
        assertNull(item.path)
        vm.download("p1")
        assertEquals(listOf(MediaKey(chat, "p1") to true), media.downloads)
        media.saved.emit(MediaKey(chat, "p1") to "/cache/p1.jpg")
        runCurrent()
        assertEquals("/cache/p1.jpg", vm.state.value.items.single().path)
        assertTrue(vm.openWith(vm.state.value.items.single()))
        assertEquals(listOf("/cache/p1.jpg"), opened)
    }

    /** Marking read continues while the viewer shows the chat, but not from the picture-in-picture window. */
    @Test
    fun showsTheChatWhileVisible() = test { vm ->
        vm.visible(true)
        runCurrent()
        assertEquals(chat, visible.chat.value)
        pip.setActive(true)
        runCurrent()
        assertNull(visible.chat.value)
        pip.setActive(false)
        vm.visible(false)
        runCurrent()
        assertNull(visible.chat.value)
    }

    /** AC-5: the album around the opened item grows at both ends as the owner nears them, and stops at each end. */
    @Test
    fun albumExtendsBothEndsAndStops() = test(
        mapOf(
            "p1" to listOf(album("s2", 20), album("p1", photo.timeMs), album("e1", photo.timeMs + 10)),
            "s2" to listOf(album("s1", 10), album("s2", 20)),
            "e1" to listOf(album("e1", photo.timeMs + 10), album("e2", photo.timeMs + 20, video = true)),
            "s1" to listOf(album("s1", 10))
        )
    ) { vm ->
        assertEquals(listOf("s2", "p1", "e1"), vm.state.value.items.map { it.id })
        assertEquals("p1", vm.state.value.current)
        vm.pageShown("p1")
        runCurrent()
        assertEquals(listOf("s1", "s2", "p1", "e1", "e2"), vm.state.value.items.map { it.id })
        assertEquals(MediaKind.Video, vm.state.value.items.last().kind)
        vm.pageShown("s1")
        runCurrent()
        vm.pageShown("s1")
        runCurrent()
        assertEquals(listOf<String?>("p1", "s2", "e1", "s1"), media.albums.map { it.second })
        assertEquals("s1", vm.state.value.current)
    }

    /** A message that leaves while shown moves the viewer to the next item. */
    @Test
    fun movesOnWhenTheShownItemGoes() = test(
        mapOf("p1" to listOf(album("p1", photo.timeMs), album("e1", photo.timeMs + 10)))
    ) { vm ->
        vm.pageShown("p1")
        runCurrent()
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertEquals(listOf("e1"), vm.state.value.items.map { it.id })
        assertEquals("e1", vm.state.value.current)
        assertFalse(vm.state.value.closed)
    }

    /** AC-4: a tap on a running download stops it. */
    @Test
    fun aTapOnARunningDownloadCancelsIt() = test { vm ->
        media.states.value = mapOf(MediaKey(chat, "p1") to DownloadState.Running(40))
        runCurrent()
        vm.download("p1")
        assertEquals(listOf(MediaKey(chat, "p1")), media.cancels)
        assertTrue(media.downloads.isEmpty())
    }

    @Test
    fun closesWhenTheMessageGoes() = test { vm ->
        assertFalse(vm.state.value.closed)
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertTrue(vm.state.value.closed)
    }

    private fun TestScope.online(vm: ViewerViewModel): ViewerItem {
        now = photo.timeMs + 60_000L
        link.state.value = CoreState.Running(LinkStatus.Connected)
        vm.visible(true)
        runCurrent()
        return vm.state.value.items.single()
    }

    /** AC-14 (spec 022): the star, the reply and the question before a delete. */
    @Test
    fun replyStarDelete() = test { vm ->
        photoSent()
        runCurrent()
        val item = online(vm)
        assertTrue(vm.state.value.canReply)
        vm.star(item)
        actions.stars.value = mapOf(chat to setOf("p1"))
        runCurrent()
        assertTrue(vm.state.value.items.single().starred)
        vm.star(vm.state.value.items.single())
        vm.reply(item)
        assertEquals(MessageRef(chat, "p1"), replies.asked.value)
        vm.askDelete(item)
        runCurrent()
        assertEquals("the owner's own, just sent", true, vm.state.value.deleting)
        vm.keep()
        runCurrent()
        assertNull(vm.state.value.deleting)
        vm.askDelete(item)
        vm.deleteForMe()
        assertEquals(
            listOf(
                Call.Star(chat, listOf("p1"), true),
                Call.Star(chat, listOf("p1"), false),
                Call.DeleteForMe(chat, listOf("p1"))
            ),
            actions.calls
        )
    }

    private fun photoSent() {
        val window = conversations.window(chat)
        window.value = window.value.copy(messages = listOf(photo.copy(receipt = Receipt.Read)))
    }

    @Test
    fun deleteForEveryoneTooLateOrOffline() = test { vm ->
        photoSent()
        val notices = mutableListOf<Int>()
        backgroundScope.launch { vm.notices.collect { notices += it } }
        val item = online(vm)
        vm.askDelete(item)
        now = photo.timeMs + REVOKE_WINDOW_MS
        vm.deleteForEveryone()
        link.state.value = CoreState.Running(LinkStatus.Connecting)
        runCurrent()
        vm.star(item)
        vm.askDelete(item)
        actions.outcomes.emit(ActionOutcome(chat, ActionFailure.Star))
        runCurrent()
        // Not told from under another screen.
        vm.visible(false)
        actions.outcomes.emit(ActionOutcome(chat, ActionFailure.Star))
        runCurrent()
        assertTrue(actions.calls.isEmpty())
        assertEquals(
            listOf(
                R.string.viewer_delete_late,
                R.string.viewer_away,
                R.string.viewer_away,
                R.string.viewer_star_failed
            ),
            notices
        )
    }

    /** AC-19: the picker opens for the shown item; how it ended is told once the viewer is on screen. */
    @Test
    fun forwardsTheShownItem() = test { vm ->
        photoSent()
        val asked = mutableListOf<ForwardRequest>()
        val told = mutableListOf<Int>()
        backgroundScope.launch { vm.forwarding.collect { asked += it } }
        backgroundScope.launch { vm.forwarded.collect { told += it } }
        val item = online(vm)
        vm.forward(item)
        runCurrent()
        assertEquals(listOf(ForwardRequest(chat, listOf(item.id), item.labelled)), asked)
        vm.visible(false)
        forwards.outcomes.value = listOf(ForwardOutcome(chat, 0))
        runCurrent()
        assertTrue(told.isEmpty())
        vm.visible(true)
        runCurrent()
        assertEquals(listOf(0), told)
        // One of the chat's own, of several messages, can end while the viewer is open.
        forwards.outcomes.value = listOf(ForwardOutcome(chat, 3))
        runCurrent()
        assertEquals(listOf(0, 3), told)
    }

    /** AC-18 (spec 028): saved and shared as it is on the phone; one tap makes one copy. */
    @Test
    fun savesAndSharesTheDownloadedFile() = test { vm ->
        photoSent()
        val folders = mutableListOf<String>()
        val notices = mutableListOf<Int>()
        backgroundScope.launch { vm.saved.collect { folders += it } }
        backgroundScope.launch { vm.notices.collect { notices += it } }
        val item = online(vm).copy(path = "/media/p1.jpg")
        vm.save(item.copy(path = null))
        vm.share(item.copy(path = null))
        runCurrent()
        assertTrue("not downloaded", saves.isEmpty() && shared.isEmpty())
        vm.save(item)
        vm.save(item)
        runCurrent()
        assertEquals(listOf("/media/p1.jpg" to item.kind), saves)
        saving.complete(SaveResult.Saved("Pictures/ZapFast"))
        runCurrent()
        assertEquals(listOf("Pictures/ZapFast"), folders)
        for ((result, words) in listOf(
            SaveResult.StorageFull to R.string.viewer_storage_full,
            SaveResult.Failed to R.string.viewer_save_failed
        )) {
            saving = CompletableDeferred(result)
            vm.save(item)
            runCurrent()
            assertEquals(words, notices.last())
        }
        vm.share(item)
        assertEquals(listOf("/media/p1.jpg"), shared)
        assertEquals("the sheet says enough", 2, notices.size)
        sharing = Handover.Outside
        vm.share(item)
        runCurrent()
        assertEquals(R.string.viewer_share_failed, notices.last())
    }

    /** AC-17: a reaction sent in the chat can be refused once the viewer is open over it. */
    @Test
    fun aRefusedReactionIsSaid() = test { vm ->
        photoSent()
        val notices = mutableListOf<Int>()
        backgroundScope.launch { vm.notices.collect { notices += it } }
        online(vm)
        actions.outcomes.emit(ActionOutcome(chat, ActionFailure.React))
        runCurrent()
        assertEquals(listOf(R.string.viewer_react_failed), notices)
    }

    /** WhatsApp refused the delete for everyone, so the photo is there again. */
    @Test
    fun aRefusedDeleteComesBack() = test(mapOf("p1" to listOf(album("p0", 1L), album("p1", 2L)))) { vm ->
        assertEquals(listOf("p0", "p1"), vm.state.value.items.map { it.id })
        media.gone.emit(MediaGone.Message(MediaKey(chat, "p1")))
        runCurrent()
        assertEquals(listOf("p0"), vm.state.value.items.map { it.id })
        media.gone.emit(MediaGone.Back(MediaKey(chat, "p1")))
        runCurrent()
        assertEquals(listOf("p0", "p1"), vm.state.value.items.map { it.id })
    }

    /** AC-19 (spec 029): a heard video has the sound; a voice note started meanwhile quiets it. */
    @Test
    fun oneSoundAtATime() = test { vm ->
        var quieted = 0
        backgroundScope.launch { vm.quiet.collect { quieted++ } }
        vm.onSounding("v", true)
        runCurrent()
        assertEquals(SoundOwner.Video(MediaKey(chat, "v")) to 0, sound.owner.value to quieted)
        sound.claim(SoundOwner.Voice(MediaKey(chat, "m")))
        runCurrent()
        vm.onSounding("v", false)
        assertEquals(SoundOwner.Voice(MediaKey(chat, "m")) to 1, sound.owner.value to quieted)
    }
}
