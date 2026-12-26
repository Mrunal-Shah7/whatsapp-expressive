package com.xenostar.zapfast.core.data.media

import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.data.network.NetworkSnapshot
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.testing.FakeCoreBridge
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.FfiCommand

/** Plan 019, "Media repository" (AC-3, AC-4, AC-12, AC-17). */
class MediaRepositoryTest {
    private val bridge = FakeCoreBridge()
    private val chat = ChatId("a")
    private val visible = VisibleChat()
    private val snapshot = MutableStateFlow(NetworkSnapshot(usable = true, handle = 1L))
    private val network = object : NetworkMonitor {
        override val network = snapshot

        override fun currentSnapshot(): NetworkSnapshot = snapshot.value
    }
    private val started = MutableStateFlow(true)
    private val foreground = object : AppForeground {
        override val started = this@MediaRepositoryTest.started
    }
    private val files = mutableSetOf<String>()

    private fun TestScope.repository() = DefaultMediaRepository(
        bridge,
        network,
        visible,
        foreground,
        backgroundScope,
        StandardTestDispatcher(testScheduler)
    )
        .also {
            it.fileExists = { path -> path in files }
            runCurrent()
        }

    private fun media(id: String, kind: MediaKind = MediaKind.Photo, size: Long = 1_000L, path: String? = null) =
        ChatMessage(
            id,
            chat,
            "s",
            null,
            false,
            1L,
            MessageContent.Media(kind, Attachment("image/jpeg", size, null, null, null, null, null, path, null), null),
            Receipt.None
        )

    private fun connect(connected: Boolean) {
        bridge.state.value = CoreState.Running(if (connected) LinkStatus.Connected else LinkStatus.Connecting)
    }

    private fun downloads() = bridge.sent.filterIsInstance<FfiCommand.Download>()

    private fun key(id: String) = MediaKey(chat, id)

    private fun cancels() = bridge.sent.filterIsInstance<FfiCommand.CancelDownload>()

    @Test
    fun shownStartsOnlyWhenVisibleConnectedAllowed() = runTest {
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        assertEquals("not connected and not visible", 0, downloads().size)

        connect(true)
        repository.shown(chat, listOf(media("2")))
        runCurrent()
        assertEquals("not visible", 0, downloads().size)

        visible.show(chat)
        snapshot.value = snapshot.value.copy(metered = true)
        runCurrent()
        repository.shown(
            chat,
            listOf(media("3", MediaKind.Video), media("4"), media("5", size = AutoDownload.LIMIT + 1))
        )
        runCurrent()
        assertEquals(
            "the photo shown while hidden starts once the chat shows",
            listOf(FfiCommand.Download("a", "2", false), FfiCommand.Download("a", "4", false)),
            downloads()
        )
        assertEquals(DownloadState.Running(null), repository.states.value[key("4")])
    }

    /** Hands-on run 2026-12-21: a chat opened before the link came up downloaded nothing until it was scrolled. */
    @Test
    fun shownBeforeConnectingStartsOnceConnected() = runTest {
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        assertEquals(0, downloads().size)
        connect(true)
        runCurrent()
        assertEquals(listOf(FfiCommand.Download("a", "1", false)), downloads())
        connect(false)
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals("tried once until the chat is opened again", 1, downloads().size)
    }

    @Test
    fun triedOnceUntilReopened() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.Unavailable))
        runCurrent()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        assertEquals(1, downloads().size)
        assertEquals(DownloadState.Failed(DownloadFailure.Unavailable), repository.states.value[key("1")])

        repository.chatOpened(chat)
        runCurrent()
        assertNull(repository.states.value[key("1")])
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        assertEquals(2, downloads().size)
    }

    @Test
    fun retriesOnceOnReconnect() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.Other))
        runCurrent()
        connect(false)
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals(2, downloads().size)
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.Other))
        runCurrent()
        connect(false)
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals("only once", 2, downloads().size)
    }

    @Test
    fun networkChangeCancelsDisallowed() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1", MediaKind.Video), media("2")))
        repository.download(key("3"), manual = true)
        runCurrent()
        snapshot.value = snapshot.value.copy(metered = true)
        runCurrent()
        assertEquals(setOf(key("2"), key("3")), repository.states.value.keys)
        assertEquals(listOf(FfiCommand.CancelDownload("a", "1")), cancels())
    }

    /** Review of change 019: the kind was looked up among the bubbles on screen, so scrolling lost it. */
    @Test
    fun networkChangeKeepsAnAllowedDownloadScrolledAway() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1"), media("2", MediaKind.Video)))
        runCurrent()
        repository.shown(chat, emptyList())
        runCurrent()
        snapshot.value = snapshot.value.copy(metered = true)
        runCurrent()
        assertEquals(setOf(key("1")), repository.states.value.keys)
        assertEquals(listOf(FfiCommand.CancelDownload("a", "2")), cancels())
    }

    /** Review of change 019: a video that failed as Wi-Fi dropped was tried again on mobile data. */
    @Test
    fun retryOnReconnectFollowsTheNetworkRule() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1", MediaKind.Video), media("2")))
        runCurrent()
        snapshot.value = snapshot.value.copy(usable = false)
        connect(false)
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.Other))
        bridge.media.tryEmit(MediaEvent.Failed(key("2"), DownloadFailure.Other))
        runCurrent()
        snapshot.value = snapshot.value.copy(usable = true, metered = true)
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals(listOf("1", "2", "2"), downloads().map { it.message })
    }

    /** A tap without a connection is the owner's to repeat: it never comes back as an automatic download. */
    @Test
    fun aTapWhileDisconnectedIsNotRetriedByItself() = runTest {
        connect(false)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1", size = AutoDownload.LIMIT + 1)))
        repository.download(key("1"), manual = true)
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals(0, downloads().size)
    }

    /** Review of change 019: a stopped core reports nothing for its downloads, and the ring turned for good. */
    @Test
    fun aStoppedCoreLeavesNothingRunning() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        repository.download(key("2"), manual = true)
        runCurrent()
        bridge.state.value = CoreState.Stopped
        runCurrent()
        assertTrue(repository.states.value.isEmpty())
        connect(true)
        runCurrent()
        assertEquals("the automatic one is tried once more", listOf("1", "2", "1"), downloads().map { it.message })
        bridge.state.value = CoreState.Stopped
        runCurrent()
        connect(true)
        runCurrent()
        assertEquals("only once", 3, downloads().size)
    }

    @Test
    fun noneCancelsNothing() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1", MediaKind.Video)))
        runCurrent()
        snapshot.value = snapshot.value.copy(usable = false)
        runCurrent()
        assertEquals(setOf(key("1")), repository.states.value.keys)
    }

    @Test
    fun pausedWhenStorageFullUntilStarted() = runTest {
        connect(true)
        visible.show(chat)
        val repository = repository()
        repository.shown(chat, listOf(media("1")))
        runCurrent()
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.StorageFull))
        runCurrent()
        repository.shown(chat, listOf(media("2")))
        runCurrent()
        assertEquals(1, downloads().size)
        started.value = false
        runCurrent()
        started.value = true
        runCurrent()
        repository.shown(chat, listOf(media("3")))
        runCurrent()
        assertEquals(2, downloads().size)
    }

    @Test
    fun events() = runTest {
        connect(true)
        val repository = repository()
        repository.download(key("1"), manual = true)
        runCurrent()
        bridge.media.tryEmit(MediaEvent.Progress(key("1"), 40))
        runCurrent()
        assertEquals(DownloadState.Running(40), repository.states.value[key("1")])
        bridge.media.tryEmit(MediaEvent.Done(key("1"), "/m/1.jpg"))
        runCurrent()
        assertTrue(repository.states.value.isEmpty())
        repository.download(key("2"), manual = true)
        runCurrent()
        bridge.media.tryEmit(MediaEvent.Failed(key("2"), DownloadFailure.Cancelled))
        runCurrent()
        assertTrue("a cancel leaves nothing", repository.states.value.isEmpty())
    }

    @Test
    fun notConnectedSendsNothing() = runTest {
        connect(false)
        val repository = repository()
        repository.download(key("1"), manual = true)
        runCurrent()
        assertEquals(0, downloads().size)
        assertEquals(DownloadState.Failed(DownloadFailure.NotConnected), repository.states.value[key("1")])
    }

    @Test
    fun secondTapIgnoredWhileRunning() = runTest {
        connect(true)
        val repository = repository()
        repository.download(key("1"), manual = true)
        repository.download(key("1"), manual = true)
        runCurrent()
        assertEquals(1, downloads().size)
    }

    @Test
    fun goneCancelsRunning() = runTest {
        connect(true)
        val repository = repository()
        repository.download(key("1"), manual = true)
        repository.download(key("2"), manual = true)
        runCurrent()
        val gone = mutableListOf<MediaGone>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.gone.collect { gone += it } }
        runCurrent()
        bridge.conversation.tryEmit(ConversationEvent.Removed(chat, "1"))
        runCurrent()
        assertEquals(setOf(key("2")), repository.states.value.keys)
        bridge.conversation.tryEmit(ConversationEvent.Cleared(chat, 5L))
        runCurrent()
        assertTrue(repository.states.value.isEmpty())
        assertEquals(listOf(MediaGone.Message(key("1")), MediaGone.Cleared(chat, 5L)), gone)
        assertEquals(listOf(FfiCommand.CancelDownload("a", "1"), FfiCommand.CancelDownload("a", "2")), cancels())
    }

    /** Change 022: WhatsApp refused a delete for everyone, so the message is there again. */
    @Test
    fun aMessageSeenDeletedCanComeBack() = runTest {
        connect(true)
        val repository = repository()
        val gone = mutableListOf<MediaGone>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.gone.collect { gone += it } }
        runCurrent()
        fun updated(content: MessageContent) = ConversationEvent.Updated(
            chat,
            ChatMessage("1", chat, "me", null, true, 1_000L, content, Receipt.Sent)
        )
        bridge.conversation.tryEmit(updated(MessageContent.Text("not a delete")))
        bridge.conversation.tryEmit(updated(MessageContent.Deleted))
        bridge.conversation.tryEmit(updated(MessageContent.Text("back")))
        bridge.conversation.tryEmit(updated(MessageContent.Text("edited")))
        runCurrent()
        assertEquals(listOf(MediaGone.Message(key("1")), MediaGone.Back(key("1"))), gone)
    }

    /** AC-4: a cancel goes to the core; the download shows running until the core says it stopped. */
    @Test
    fun cancelSendsAndWaitsForTheCore() = runTest {
        connect(true)
        val repository = repository()
        repository.cancel(key("1"))
        runCurrent()
        assertTrue("nothing running, nothing sent", cancels().isEmpty())
        repository.download(key("1"), manual = true)
        runCurrent()
        repository.cancel(key("1"))
        runCurrent()
        assertEquals(listOf(FfiCommand.CancelDownload("a", "1")), cancels())
        assertEquals(DownloadState.Running(null), repository.states.value[key("1")])
        bridge.media.tryEmit(MediaEvent.Failed(key("1"), DownloadFailure.Cancelled))
        runCurrent()
        assertTrue(repository.states.value.isEmpty())
        // Hands-on run 2026-12-21: the transfer reported on after the cancel and the ring came back for good.
        bridge.media.tryEmit(MediaEvent.Progress(key("1"), 40))
        runCurrent()
        assertTrue("a late report brings no ring back", repository.states.value.isEmpty())
    }

    /** The album asks the core once and takes only the page answering it. */
    @Test
    fun albumTakesItsOwnPage() = runTest {
        val repository = repository()
        val pages = mutableListOf<AlbumPage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.album(chat, "p1").collect { pages += it }
        }
        runCurrent()
        assertEquals(listOf(FfiCommand.LoadAlbum("a", "p1")), bridge.sent)
        val item = AlbumItem("p1", 1L, false, null, null, "", true, null, null, null, null, 0L, "image/jpeg")
        bridge.album.tryEmit(AlbumPage(chat, null, listOf(item)))
        bridge.album.tryEmit(AlbumPage(ChatId("b"), "p1", listOf(item)))
        bridge.album.tryEmit(AlbumPage(chat, "p1", listOf(item)))
        bridge.album.tryEmit(AlbumPage(chat, "p1", emptyList()))
        runCurrent()
        assertEquals(listOf(AlbumPage(chat, "p1", listOf(item))), pages)
    }

    @Test
    fun missingFileReported() = runTest {
        connect(true)
        visible.show(chat)
        files += "/m/2.jpg"
        val repository = repository()
        repository.shown(chat, listOf(media("1", path = "/m/1.jpg"), media("2", path = "/m/2.jpg")))
        runCurrent()
        assertEquals(listOf(FfiCommand.FileMissing("a", "1", "/m/1.jpg")), bridge.sent)
    }

    /** AC-6 and AC-9 (spec 029): a run in the background asks for no more than the owner's network allows. */
    @Test
    fun fetchWaitsForTheFile() = runTest {
        val repository = repository()
        connect(true)
        runCurrent()
        val file = backgroundScope.async { repository.fetch(key("1"), background = true) }
        runCurrent()
        assertEquals(listOf(FfiCommand.Download("a", "1", true)), downloads())
        bridge.media.emit(MediaEvent.Done(key("1"), "/1"))
        runCurrent()
        assertEquals("/1", file.await())

        val failing = backgroundScope.async { repository.fetch(key("2"), background = false) }
        runCurrent()
        bridge.media.emit(MediaEvent.Failed(key("2"), DownloadFailure.Unavailable))
        runCurrent()
        assertNull(failing.await())
    }

    @Test
    fun fetchInTheBackgroundRefusesCostlyNetworks() = runTest {
        val repository = repository()
        connect(true)
        val usable = NetworkSnapshot(usable = true, handle = 1L)
        for (costly in listOf(
            usable.copy(roaming = true),
            usable.copy(restricted = true),
            usable.copy(usable = false)
        )) {
            snapshot.value = costly
            runCurrent()
            assertNull(repository.fetch(key("1"), background = true))
        }
        assertEquals(0, downloads().size)
        snapshot.value = usable.copy(metered = true)
        runCurrent()
        backgroundScope.launch { repository.fetch(key("1"), background = true) }
        runCurrent()
        assertEquals(1, downloads().size)
    }
}
