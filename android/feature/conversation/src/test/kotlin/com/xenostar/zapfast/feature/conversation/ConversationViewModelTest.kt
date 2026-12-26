package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.PhoneHistory
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.data.voice.SoundOwner
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.ViewerRequest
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
import com.xenostar.zapfast.feature.conversation.voice.voiceParts
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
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

/** AC-1, AC-6, AC-10 to AC-15, AC-19 (spec 016): opening, history, the jump count, read marks and the status line. */
@RunWith(AndroidJUnit4::class)
class ConversationViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val conversations = FakeConversationRepository()
    private val maya = SampleConversations.maya.copy(unread = 0)
    private val group = SampleConversations.hikingCrew
    private val chats = FakeChatRepository().apply { this.chats.value = listOf(maya, group) }
    private val link = FakeLinkRepository()
    private val visible = VisibleChat()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val composer = FakeComposerRepository()
    private val media = FakeMediaRepository()
    private val opened = mutableListOf<String>()
    private var handover = Handover.Opened
    private val requests = OpenRequests()
    private val sound = AppSound()

    private fun viewModel(chat: ChatId = maya.id) = ConversationViewModel(
        chat.value, conversations, chats, link, visible, {
            SampleChats.ZONE
        }, context, main.dispatcher, composer, java.time.Clock.systemUTC(), media,
        FakeMessageActionsRepository(), FakeTextClipboard(), ReplyRequests(),
        FakeForwardRepository(), FakePinRepository(), FakeUploadRepository(), attaching(), keeping(),
        voiceParts(requests = requests, sound = sound)
    ) { path, _, _ ->
        opened += path
        handover
    }

    private fun mediaMessage(kind: MediaKind, path: String?, id: String = "media1") =
        SampleConversations.mayaMessages[0].copy(
            id = id,
            content = MessageContent.Media(
                kind,
                Attachment("image/jpeg", 1_000L, 10, 10, null, "Trail map.pdf", null, path, null),
                null
            )
        )

    private fun TestScope.effects(vm: ConversationViewModel): MutableList<MediaEffect> {
        val seen = mutableListOf<MediaEffect>()
        backgroundScope.launch { vm.mediaEffects.collect { seen += it } }
        runCurrent()
        return seen
    }

    /** Plan 019's tap table: not downloaded downloads by hand, and says so without a connection. */
    @Test
    fun aTapDownloads() = test { vm ->
        val seen = effects(vm)
        vm.onMediaTap(mediaMessage(MediaKind.Photo, path = null))
        runCurrent()
        assertEquals(listOf(MediaKey(maya.id, "media1") to true), media.downloads)
        assertEquals(listOf<MediaEffect>(MediaEffect.Notice(NoticeKind.NotConnected)), seen)
        connect()
        runCurrent()
        vm.onMediaTap(mediaMessage(MediaKind.Photo, path = null))
        runCurrent()
        assertEquals(1, seen.size)
    }

    /** AC-4: a tap on a running download stops it, never starts a second one; a tap on a failed one tries again. */
    @Test
    fun aTapCancelsAndRetries() = test { vm ->
        connect()
        val key = MediaKey(maya.id, "media1")
        val photo = mediaMessage(MediaKind.Photo, path = null)
        media.states.value = mapOf(key to DownloadState.Running(40))
        vm.onMediaTap(photo)
        runCurrent()
        assertTrue(media.downloads.isEmpty())
        assertEquals(listOf(key), media.cancels)
        for (failure in listOf(DownloadFailure.Other, DownloadFailure.Unavailable)) {
            media.states.value = mapOf(key to DownloadState.Failed(failure))
            vm.onMediaTap(photo)
            runCurrent()
        }
        assertEquals(listOf(key to true, key to true), media.downloads)
    }

    /** A downloaded photo opens the viewer; a video plays inline and a second tap pauses it. */
    @Test
    fun photosOpenTheViewerAndVideosPlayInline() = test { vm ->
        val seen = effects(vm)
        backgroundScope.launch { vm.media.collect {} }
        vm.onMediaTap(mediaMessage(MediaKind.Photo, path = "/cache/a.jpg"))
        runCurrent()
        assertEquals(
            MediaEffect.OpenViewer(ViewerRequest(maya.id, "media1", single = false, startMs = 0)),
            seen.single()
        )
        vm.onMediaTap(mediaMessage(MediaKind.Gif, path = "/cache/a.mp4", id = "gif"))
        runCurrent()
        assertEquals(MediaEffect.OpenViewer(ViewerRequest(maya.id, "gif", single = true, startMs = 0)), seen.last())
        val video = mediaMessage(MediaKind.Video, path = "/cache/v.mp4", id = "video")
        vm.onMediaTap(video)
        runCurrent()
        assertEquals("video", vm.media.value.playing)
        vm.onMediaTap(video)
        runCurrent()
        assertNull(vm.media.value.playing)
        vm.onMediaTap(video)
        vm.onFullScreen("video", 4_200L)
        runCurrent()
        assertNull(vm.media.value.playing)
        assertEquals(
            MediaEffect.OpenViewer(ViewerRequest(maya.id, "video", single = false, startMs = 4_200L)),
            seen.last()
        )
    }

    /** A document goes to another app; an app package is refused and the owner is told to open it on the phone. */
    @Test
    fun documentsAreHandedOver() = test { vm ->
        val seen = effects(vm)
        vm.onMediaTap(mediaMessage(MediaKind.Document, path = "/cache/map.pdf"))
        runCurrent()
        assertEquals(listOf("/cache/map.pdf"), opened)
        assertTrue(seen.isEmpty())
        handover = Handover.Refused
        vm.onMediaTap(mediaMessage(MediaKind.Document, path = "/cache/app.apk"))
        handover = Handover.NoApp
        vm.onMediaTap(mediaMessage(MediaKind.Document, path = "/cache/odd.xyz"))
        runCurrent()
        assertEquals(
            listOf<MediaEffect>(MediaEffect.Notice(NoticeKind.OpenOnPhone), MediaEffect.Notice(NoticeKind.NoApp)),
            seen
        )
    }

    /** A photo Coil could not draw is handed to another app instead of the viewer. */
    @Test
    fun anUndecodablePhotoIsHandedOver() = test { vm ->
        val seen = effects(vm)
        vm.onUndecodable("media1")
        vm.onMediaTap(mediaMessage(MediaKind.Photo, path = "/cache/a.heic"))
        runCurrent()
        assertEquals(listOf("/cache/a.heic"), opened)
        assertTrue(seen.isEmpty())
    }

    /** Review of change 019: a photo whose cached file was gone stayed blurred after it was downloaded again. */
    @Test
    fun aPhotoFetchedAgainIsTriedAgain() = test { vm ->
        val seen = effects(vm)
        backgroundScope.launch { vm.media.collect {} }
        vm.onUndecodable("media1")
        runCurrent()
        assertEquals(setOf("media1"), vm.media.value.undecodable)
        media.states.value = mapOf(MediaKey(maya.id, "media1") to DownloadState.Running(null))
        runCurrent()
        media.states.value = emptyMap()
        runCurrent()
        assertTrue(vm.media.value.undecodable.isEmpty())
        vm.onMediaTap(mediaMessage(MediaKind.Photo, path = "/cache/a.jpg"))
        runCurrent()
        assertTrue(seen.single() is MediaEffect.OpenViewer)
        assertTrue(opened.isEmpty())
    }

    /** Opening the chat tells the repository; storage running out while downloading is said once. */
    @Test
    fun storageFullIsSaidOnce() = test { vm ->
        val seen = effects(vm)
        assertEquals(listOf(maya.id), media.opened)
        val key = MediaKey(maya.id, "media1")
        media.states.value = mapOf(key to DownloadState.Running(40))
        runCurrent()
        media.states.value = mapOf(key to DownloadState.Failed(DownloadFailure.StorageFull))
        runCurrent()
        media.states.value =
            mapOf(
                key to DownloadState.Failed(DownloadFailure.StorageFull),
                MediaKey(maya.id, "x") to DownloadState.Running(null)
            )
        runCurrent()
        assertEquals(listOf<MediaEffect>(MediaEffect.Notice(NoticeKind.StorageFull)), seen)
    }

    private fun test(chat: ChatId = maya.id, block: suspend TestScope.(ConversationViewModel) -> Unit) =
        runTest(main.dispatcher) {
            val vm = viewModel(chat)
            backgroundScope.launch { vm.state.collect {} }
            runCurrent()
            block(vm)
        }

    private fun window(chat: ChatId = maya.id) = conversations.window(chat)

    private fun connect() {
        link.state.value = CoreState.Running(LinkStatus.Connected)
    }

    private fun many(n: Int, from: Int = 0): List<ChatMessage> =
        (from until from + n).map { SampleConversations.mayaMessages[0].copy(id = "n$it", timeMs = it * 1_000L) }

    /** AC-6 (change 018): a failed text is sent again as a new message, with its quote and no card. */
    @Test
    fun retrySendsNewMessage() = test { vm ->
        // Only the failed one: a pending own message would keep the stuck rule's clock ticking.
        val failed = SampleConversations.ownSends.single { it.id == "m9" }.copy(
            quote = SampleConversations.mayaMessages[1].let { Quote(it.id, it.sender, null, "Trail", null) },
            content = MessageContent.Text("And the map", SampleConversations.trailCard)
        )
        window().value = SampleConversations.mayaConversation.copy(messages = SampleConversations.mayaMessages + failed)
        runCurrent()
        val bubble = vm.state.value.items.filterIsInstance<ConvItem.Bubble>().single { it.message.id == "m9" }
        assertTrue(bubble.retryable)
        vm.onRetry(failed)
        assertEquals(
            listOf(
                FakeComposerRepository.Call.Send(maya.id, "And the map", SampleConversations.mayaMessages[1].id, null)
            ),
            composer.calls
        )
    }

    @Test
    fun retryNothingWhereNotWritable() = test { vm ->
        composer.blocked.value = setOf(maya.id.value)
        runCurrent()
        vm.onRetry(SampleConversations.ownSends.single { it.id == "m9" })
        assertTrue(composer.calls.none { it is FakeComposerRepository.Call.Send })
    }

    /** AC-17: a send moves the list to the newest message, wherever it was. */
    @Test
    fun sendScrollsToBottom() = test { vm ->
        val scrolled = async(start = CoroutineStart.UNDISPATCHED) { vm.scrollToBottom.first() }
        vm.onValueChange(TextFieldValue("See you"))
        vm.onSend()
        runCurrent()
        scrolled.await()
        assertEquals("See you", (composer.calls.first() as FakeComposerRepository.Call.Send).text)
    }

    @Test
    fun leavingStoresTheDraft() = test { vm ->
        vm.onValueChange(TextFieldValue("Half"))
        vm.leaveComposer()
        assertEquals("Half", composer.drafts.value[maya.id])
    }

    @Test
    fun opensAtNewest() = test { vm ->
        window().value = SampleConversations.mayaConversation
        runCurrent()
        assertEquals(OpenAt.Newest, vm.state.value.openAt)
        assertEquals(1, conversations.count("open"))
    }

    @Test
    fun dividerIsFrozen() {
        chats.chats.value = listOf(maya.copy(unread = 2))
        test { vm ->
            window().value = SampleConversations.mayaConversation
            runCurrent()
            assertEquals(OpenAt.Divider("m5"), vm.state.value.openAt)
            val arrived = SampleConversations.mayaMessages[5].copy(
                id = "m7",
                timeMs =
                    SampleConversations.mayaMessages[5].timeMs + 60_000
            )
            window().value = SampleConversations.mayaConversation.copy(
                messages = SampleConversations.mayaMessages + arrived,
                latestIncomingId = "m7"
            )
            runCurrent()
            val divider = vm.state.value.items.indexOfFirst { it is ConvItem.Divider }
            assertEquals("m:m5", vm.state.value.items[divider - 1].key)
        }
    }

    @Test
    fun opensAtDividerWithinFourOlderPages() {
        chats.chats.value = listOf(maya.copy(unread = 70))
        test { vm ->
            window().value = Conversation(many(60, 100), loaded = true)
            runCurrent()
            assertEquals(1, conversations.count("loadOlder"))
            assertNull(vm.state.value.openAt)
            window().value = Conversation(many(120, 40), loaded = true)
            runCurrent()
            assertEquals(OpenAt.Divider("n90"), vm.state.value.openAt)
        }
    }

    @Test
    fun beyondThreeHundredOpensAtNewest() {
        chats.chats.value = listOf(maya.copy(unread = 1_000))
        test { vm ->
            for (page in 1..5) {
                window().value = Conversation(many(page * 60, 1_000 - page * 60), loaded = true)
                runCurrent()
            }
            assertEquals(4, conversations.count("loadOlder"))
            assertEquals(OpenAt.Newest, vm.state.value.openAt)
        }
    }

    @Test
    fun markedUnreadHasNoDivider() {
        chats.chats.value = listOf(maya.copy(unread = 0, markedUnread = true))
        test { vm ->
            window().value = SampleConversations.mayaConversation
            runCurrent()
            assertEquals(OpenAt.Newest, vm.state.value.openAt)
            assertEquals(0, conversations.count("loadOlder"))
        }
    }

    @Test
    fun emptyChatAsksThePhoneOnce() = test {
        window().value = Conversation(loaded = true, archiveComplete = true)
        runCurrent()
        window().value = Conversation(loaded = true, archiveComplete = true, phone = PhoneHistory.NoAnswer)
        runCurrent()
        assertEquals(1, conversations.count("askPhone"))
    }

    @Test
    fun topReachedPagesThenAsks() = test { vm ->
        window().value = SampleConversations.mayaConversation
        runCurrent()
        vm.onTopReached()
        assertEquals(1, conversations.count("loadOlder"))
        window().value = SampleConversations.mayaConversation.copy(archiveComplete = true)
        runCurrent()
        vm.onTopReached()
        assertEquals(1, conversations.count("askPhone"))
        window().value = SampleConversations.mayaConversation.copy(archiveComplete = true, phone = PhoneHistory.NoMore)
        runCurrent()
        vm.onTopReached()
        assertEquals(1, conversations.count("askPhone"))
        vm.onTryAgain()
        assertEquals(2, conversations.count("askPhone"))
    }

    @Test
    fun marksReadOnlyWhenVisibleConnectedAndOnTop() = test { vm ->
        window().value = SampleConversations.mayaConversation
        runCurrent()
        assertEquals(0, conversations.count("markRead"))
        vm.visible(true)
        runCurrent()
        assertEquals(0, conversations.count("markRead"))
        connect()
        runCurrent()
        assertEquals(1, conversations.count("markRead"))
        assertEquals(maya.id, visible.chat.value)
        vm.onTop(false)
        runCurrent()
        assertNull(visible.chat.value)
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "new")
        runCurrent()
        assertEquals(1, conversations.count("markRead"))
        vm.onTop(true)
        runCurrent()
        assertEquals(2, conversations.count("markRead"))
    }

    /** AC-14 (spec 019): the viewer over the chat keeps it visible, so what arrives is still marked read. */
    @Test
    fun marksReadUnderViewer() = test { vm ->
        connect()
        vm.visible(true)
        window().value = SampleConversations.mayaConversation
        runCurrent()
        assertEquals(1, conversations.count("markRead"))
        visible.show(maya.id, "viewer")
        vm.onTop(false)
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "n1")
        runCurrent()
        assertEquals(2, conversations.count("markRead"))
        visible.hide(maya.id, "viewer")
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "n2")
        runCurrent()
        assertEquals(2, conversations.count("markRead"))
    }

    @Test
    fun marksEveryArrival() = test { vm ->
        connect()
        vm.visible(true)
        window().value = SampleConversations.mayaConversation
        runCurrent()
        vm.onScrolledAway()
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "n1")
        runCurrent()
        assertEquals(2, conversations.count("markRead"))
    }

    @Test
    fun jumpCount() = test { vm ->
        window().value = SampleConversations.mayaConversation
        runCurrent()
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "a")
        runCurrent()
        assertEquals(0, vm.state.value.jumpCount)
        vm.onScrolledAway()
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "b")
        runCurrent()
        window().value = SampleConversations.mayaConversation.copy(latestIncomingId = "c")
        runCurrent()
        assertEquals(2, vm.state.value.jumpCount)
        vm.onAtBottom()
        runCurrent()
        assertEquals(0, vm.state.value.jumpCount)
    }

    @Test
    fun jumpReopensATrimmedWindow() = test { vm ->
        window().value = SampleConversations.mayaConversation.copy(newestTrimmed = true)
        runCurrent()
        vm.onJump()
        assertEquals(1, conversations.count("reopenNewest"))
    }

    @Test
    fun statusLine() = test { vm ->
        window().value = SampleConversations.mayaConversation
        runCurrent()
        assertEquals(StatusLine.None, vm.state.value.status)
        connect()
        conversations.presence.value = mapOf(maya.id.value to Presence(online = false, lastSeenMs = 5L))
        runCurrent()
        assertEquals(StatusLine.LastSeenAt(5L), vm.state.value.status)
        conversations.presence.value = SampleConversations.mayaOnline
        runCurrent()
        assertEquals(StatusLine.Online, vm.state.value.status)
        chats.typists.value = mapOf(maya.id to mapOf(maya.id.value to ChatActivity.Recording))
        runCurrent()
        assertEquals(StatusLine.Recording(null), vm.state.value.status)
    }

    @Test
    fun groupTyping() = test(group.id) { vm ->
        conversations.contacts.value = SampleConversations.contacts
        conversations.ownIds.value = setOf(SampleConversations.OWN_ID)
        window(group.id).value = SampleConversations.groupConversation
        connect()
        runCurrent()
        assertEquals(StatusLine.Members("Jonas, Maya, Nina, Sam, You"), vm.state.value.status)
        chats.typists.value = SampleConversations.groupTypists
        runCurrent()
        assertEquals(StatusLine.Typing("Jonas"), vm.state.value.status)
        chats.typists.value =
            mapOf(
                group.id to
                    mapOf(
                        SampleConversations.JONAS to ChatActivity.Typing,
                        SampleConversations.NINA to ChatActivity.Typing
                    )
            )
        runCurrent()
        assertEquals(StatusLine.Several(2), vm.state.value.status)
    }

    @Test
    fun selfChat() {
        val self = maya.copy(id = ChatId(SampleConversations.OWN_ID))
        chats.chats.value = listOf(self)
        test(self.id) { vm ->
            conversations.ownIds.value = setOf(SampleConversations.OWN_ID)
            conversations.presence.value = mapOf(SampleConversations.OWN_ID to Presence(true, null))
            connect()
            window(self.id).value = Conversation(loaded = true)
            runCurrent()
            assertEquals(StatusLine.None, vm.state.value.status)
        }
    }

    /** Spec 025: a new session each time the chat is both on screen and on top, none in between. */
    @Test
    fun aSessionLastsWhileTheChatIsOnScreenAndOnTop() = test { vm ->
        fun session(): Session? {
            runCurrent()
            return vm.state.value.session
        }
        assertNull(session())
        vm.onScreen(true)
        val first = session()!!
        assertEquals("whole seconds", 0L, first.sinceMs % 1_000L)
        // The menu takes the focus: not visible for read marks, but still on screen.
        vm.visible(false)
        assertEquals(first, session())
        vm.onTop(false)
        assertNull(session())
        vm.onTop(true)
        val second = session()!!
        assertTrue(second.number > first.number)
        vm.onScreen(false)
        assertNull(session())
    }

    /** Spec 025: a refusal is felt only while the chat is on screen. */
    @Test
    fun aRefusalIsAFailureOnlyOnScreen() = test { vm ->
        var failures = 0
        backgroundScope.launch { vm.failures.collect { failures++ } }
        val refusal = SendRefusal(maya.id, "Hi", null, Refusal.Other)
        runCurrent()
        composer.refusals.emit(refusal)
        runCurrent()
        assertEquals("in the background", 0, failures)
        vm.onScreen(true)
        composer.refusals.emit(refusal)
        runCurrent()
        assertEquals("on screen", 1, failures)
        vm.onTop(false)
        composer.refusals.emit(refusal)
        runCurrent()
        assertEquals("under the viewer", 1, failures)
    }

    /** AC-8, AC-9 (spec 029): to the message, once the chat is there; an unsent note is none. */
    @Test
    fun aRequestGoesToItsMessage() = test { vm ->
        val window = conversations.window(maya.id)
        requests.ask(MessageRef(group.id, "x"))
        requests.ask(MessageRef(maya.id, "m5"))
        window.value = Conversation(SampleConversations.mayaMessages, loaded = true)
        runCurrent()
        assertEquals(MessageRef(maya.id, "m5"), conversations.jumpedTo)
        assertEquals(null, requests.asked.value)
        requests.ask(MessageRef(maya.id, "u:one"))
        runCurrent()
        assertEquals("the chat is enough", 1, conversations.jumps.size)
        requests.ask(MessageRef(group.id, "x"))
        runCurrent()
        assertEquals("another chat's is left for it", MessageRef(group.id, "x"), requests.asked.value)
        assertEquals(maya.id, vm.chat)
    }

    /** AC-19: the inline video has the sound, and gives way to a voice note. */
    @Test
    fun oneSoundAtATime() = test { vm ->
        backgroundScope.launch { vm.media.collect {} }
        vm.onMediaTap(mediaMessage(MediaKind.Video, path = "/v"))
        runCurrent()
        assertEquals(SoundOwner.Video(MediaKey(maya.id, "media1")), sound.owner.value)
        sound.claim(SoundOwner.Voice(MediaKey(maya.id, "m5")))
        runCurrent()
        assertEquals(null, vm.media.value.playing)
        assertEquals("not taken back", SoundOwner.Voice(MediaKey(maya.id, "m5")), sound.owner.value)
        vm.onMediaTap(mediaMessage(MediaKind.Video, path = "/v"))
        runCurrent()
        vm.onPausePlayback()
        runCurrent()
        assertEquals(null, sound.owner.value)
    }
}
