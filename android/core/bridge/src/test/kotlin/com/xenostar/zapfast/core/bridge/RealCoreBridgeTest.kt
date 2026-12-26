package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.CoreUploadFailure
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.ForwardCopy
import com.xenostar.zapfast.core.model.ForwardLimit
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Recipient
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.StarEvent
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.VoiceFacts
import com.xenostar.zapfast.core.model.VoiceSpeed
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiAlbumItem
import uniffi.zapfast_ffi.FfiChat
import uniffi.zapfast_ffi.FfiChatActivity
import uniffi.zapfast_ffi.FfiChatKind
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiContact
import uniffi.zapfast_ffi.FfiContent
import uniffi.zapfast_ffi.FfiContentKind
import uniffi.zapfast_ffi.FfiDraft
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiException
import uniffi.zapfast_ffi.FfiForwardCopy
import uniffi.zapfast_ffi.FfiLastMessage
import uniffi.zapfast_ffi.FfiLinkCard
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.FfiMediaKind
import uniffi.zapfast_ffi.FfiMention
import uniffi.zapfast_ffi.FfiMessage
import uniffi.zapfast_ffi.FfiMessageRef
import uniffi.zapfast_ffi.FfiPin
import uniffi.zapfast_ffi.FfiPinFor
import uniffi.zapfast_ffi.FfiQuote
import uniffi.zapfast_ffi.FfiReaction
import uniffi.zapfast_ffi.FfiReceipt
import uniffi.zapfast_ffi.FfiRecipient
import uniffi.zapfast_ffi.FfiRefusal
import uniffi.zapfast_ffi.FfiUploadFailure
import uniffi.zapfast_ffi.FfiVoiceSpeed

/** The bridge's lifecycle with a fake core: order, the stop's thread, events while stopping, a missed deadline. */
class RealCoreBridgeTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val launcher = FakeLauncher()
    private val bridge = RealCoreBridge(launcher, scope)

    @After
    fun cancelScope() {
        scope.cancel()
    }

    @Test
    fun aStopRunsOffTheCallersThreadAndLeavesStopped() = runBlocking {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertTrue(bridge.stop())
        assertEquals(CoreState.Stopped, bridge.state.value)
        val shutdownThread = launcher.handles.single().shutdownThread
        assertTrue(shutdownThread, shutdownThread!!.startsWith("DefaultDispatcher-worker-"))
        assertTrue(shutdownThread != Thread.currentThread().name)
    }

    @Test
    fun eventsSentWhileStoppingArriveBeforeStopped() = runBlocking {
        launcher.duringShutdown = { sink -> sink.onEvent(FfiEvent.Link(FfiLinkStatus.Disconnected("stopping"))) }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertTrue(bridge.stop())
        assertEquals(
            CoreState.Running(LinkStatus.Disconnected("stopping")),
            launcher.handles.single().stateAfterEvents
        )
        assertEquals(CoreState.Stopped, bridge.state.value)
    }

    @Test
    fun aMissedDeadlineLeavesFailedAndNoNewStart() = runBlocking {
        launcher.shutdownResult = false
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        assertFalse(bridge.stop())
        assertEquals(CoreState.Failed("The core did not stop in time"), bridge.state.value)
        bridge.start()
        assertFalse(bridge.stop())
        assertEquals(1, launcher.handles.size)
    }

    @Test
    fun aStartQueuedDuringAStopRunsAfterIt() = runBlocking {
        val inShutdown = CountDownLatch(1)
        val release = CountDownLatch(1)
        launcher.duringShutdown = {
            inShutdown.countDown()
            release.await(5, TimeUnit.SECONDS)
        }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        val stopping = scope.async { bridge.stop() }
        assertTrue(inShutdown.await(5, TimeUnit.SECONDS))
        bridge.start()
        assertEquals(1, launcher.handles.size)
        release.countDown()
        assertTrue(stopping.await())
        waitUntil { launcher.handles.size == 2 }
        assertEquals(CoreState.Starting, bridge.state.value)
    }

    @Test
    fun aFailedStartThenAStopLeavesStopped() = runBlocking {
        launcher.failWith = IllegalStateException("boom")
        bridge.start()
        waitUntil { bridge.state.value is CoreState.Failed }
        assertEquals(CoreState.Failed("Could not start the core: boom"), bridge.state.value)
        assertTrue(bridge.stop())
        assertEquals(CoreState.Stopped, bridge.state.value)
    }

    @Test
    fun aCommandSentWhileTheCoreStartsIsNotDropped() = runBlocking {
        launcher.duringLaunch = { bridge.send(FfiCommand.SetOnline(true)) }
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        val handle = launcher.handles.single()
        waitUntil { handle.sent.isNotEmpty() }
        assertEquals(listOf<FfiCommand>(FfiCommand.SetOnline(true)), handle.sent.toList())
    }

    @Test
    fun commandsReachTheCoreInOrder() = runBlocking {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        bridge.send(FfiCommand.PairWithPhone("15550001111"))
        bridge.send(FfiCommand.Reconnect)
        val handle = launcher.handles.single()
        waitUntil { handle.sent.size == 2 }
        assertEquals(listOf(FfiCommand.PairWithPhone("15550001111"), FfiCommand.Reconnect), handle.sent.toList())
    }

    @Test
    fun lifetimesAttachToTheUnlinkedThatFollows() {
        val sink = started()
        sink.onEvent(FfiEvent.PairingLifetimes(qrSecs = 60u, codeSecs = null))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = null)))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(qr = PairingQr("qr", 60.seconds))),
            bridge.state.value
        )
    }

    @Test
    fun lateLifetimesReEmitTheState() {
        val sink = started()
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = null, pairCode = "ABCD1234")))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", null))),
            bridge.state.value
        )
        sink.onEvent(FfiEvent.PairingLifetimes(qrSecs = null, codeSecs = 180u))
        assertEquals(
            CoreState.Running(LinkStatus.Unlinked(code = PairingCode("ABCD1234", 180.seconds))),
            bridge.state.value
        )
    }

    @Test
    fun refreshIsKeptUntilACodeArrives() {
        val sink = started()
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = "ABCD1234")))
        sink.onEvent(FfiEvent.PairCodeRefresh(byHand = false))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr", pairCode = null)))
        assertEquals(CodeRefresh.Automatic, unlinked().refresh)
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr2", pairCode = null)))
        assertEquals(CodeRefresh.Automatic, unlinked().refresh)
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = "qr2", pairCode = "EFGH5678")))
        assertEquals(null, unlinked().refresh)
    }

    @Test
    fun syncAndNumberFlows() {
        val sink = started()
        sink.onEvent(FfiEvent.Syncing(running = true))
        sink.onEvent(FfiEvent.SyncProgress(percent = 62u))
        assertEquals(SyncState(running = true, percent = 62), bridge.sync.value)
        sink.onEvent(FfiEvent.Syncing(running = false))
        assertEquals(SyncState(running = false, percent = 62), bridge.sync.value)
        sink.onEvent(FfiEvent.Account(number = "15550001111", ids = listOf("15550001111@s.whatsapp.net"), name = "Sam"))
        assertEquals("15550001111", bridge.ownNumber.value)
        assertEquals(setOf("15550001111@s.whatsapp.net"), bridge.ownIds.value)
        assertEquals("Sam", bridge.ownName.value)
    }

    @Test
    fun stoppedResetsEverything() = runBlocking {
        val sink = started()
        sink.onEvent(FfiEvent.SyncProgress(percent = 62u))
        sink.onEvent(FfiEvent.Account(number = "15550001111", ids = listOf("15550001111@s.whatsapp.net"), name = "Sam"))
        sink.onEvent(FfiEvent.Presence(id = "p", online = true, lastSeenMs = null))
        assertTrue(bridge.stop())
        assertEquals(emptySet<String>(), bridge.ownIds.value)
        assertEquals(emptyMap<String, Presence>(), bridge.presence.value)
        assertEquals(SyncState(), bridge.sync.value)
        assertEquals(null, bridge.ownNumber.value)
        assertEquals(null, bridge.ownName.value)
    }

    @Test
    fun chatEventsFoldIntoTheList() {
        val sink = started()
        sink.onEvent(FfiEvent.ChatUpdated(chat("a")))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"), chat("b"))))
        assertEquals(setOf(ChatId("a"), ChatId("b")), bridge.chats.value!!.keys)
        sink.onEvent(FfiEvent.ChatUpdated(chat("c", unread = 4u)))
        assertEquals(4, bridge.chats.value!![ChatId("c")]!!.unread)
        sink.onEvent(FfiEvent.ChatRemoved("a"))
        assertEquals(setOf(ChatId("b"), ChatId("c")), bridge.chats.value!!.keys)
    }

    @Test
    fun loggedOutAndUnlinkedClearTheChats() {
        val sink = started()
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.LoggedOut))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = null, pairCode = null)))
        assertEquals(null, bridge.chats.value)
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Connected))
        assertEquals(1, bridge.chats.value!!.size)
    }

    @Test
    fun stopClearsTheChats() = runBlocking {
        val sink = started()
        sink.onEvent(FfiEvent.Chats(listOf(chat("a"))))
        assertTrue(bridge.stop())
        assertEquals(null, bridge.chats.value)
    }

    @Test
    fun typingIsPassedOn() = runBlocking {
        val sink = started()
        // Undispatched, so it is subscribed before the event is sent.
        val first = async(start = CoroutineStart.UNDISPATCHED) { bridge.typing.first() }
        sink.onEvent(FfiEvent.Typing(chat = "a", sender = "s", activity = FfiChatActivity.RECORDING))
        assertEquals(TypingEvent(ChatId("a"), "s", ChatActivity.Recording), first.await())
    }

    @Test
    fun chatFieldsMapToTheModel() {
        val mapped =
            FfiChat(
                id = "g",
                name = "Design Club",
                kind = FfiChatKind.GROUP,
                lastActivityMs = 5L,
                unread = 0u,
                markedUnread = true,
                pinnedAtMs = 7L,
                mutedUntilMs = 0L,
                disappearing = true,
                last = FfiLastMessage(true, null, "Poll: Next meetup venue?", FfiContentKind.POLL, FfiReceipt.READ),
                members = listOf("m1", "m2"),
                readOnly = true,
                left = true,
                admin = false,
                infoLocked = false,
                voiceSpeed = FfiVoiceSpeed.ONE_AND_HALF
            ).toModel()
        assertEquals(
            ChatSummary(
                ChatId("g"),
                "Design Club",
                ChatKind.Group,
                5L,
                0,
                true,
                7L,
                0L,
                true,
                LastMessage(true, null, "Poll: Next meetup venue?", ContentKind.Poll, Receipt.Read),
                listOf("m1", "m2"),
                readOnly = true,
                left = true,
                admin = false,
                infoLocked = false,
                voiceSpeed = VoiceSpeed.OneAndHalf
            ),
            mapped
        )
    }

    @Test
    fun conversationEventsArePassedOnInOrder() = runBlocking {
        val sink = started()
        val events = async(start = CoroutineStart.UNDISPATCHED) { bridge.conversation.take(3).toList() }
        sink.onEvent(FfiEvent.Messages(chat = "a", messages = listOf(message("1")), older = false, complete = true))
        sink.onEvent(FfiEvent.MessageRemoved(chat = "a", id = "1"))
        sink.onEvent(FfiEvent.OlderFetched(chat = "a", more = true, silent = false))
        val received = events.await()
        val page = received[0] as ConversationEvent.Page
        assertEquals(ChatId("a"), page.chat)
        assertEquals("Hey", (page.messages.single().content as MessageContent.Text).text)
        assertTrue(page.complete)
        assertEquals(ConversationEvent.Removed(ChatId("a"), "1"), received[1])
        assertEquals(ConversationEvent.Older(ChatId("a"), more = true, silent = false), received[2])
    }

    @Test
    fun contactsMergeAndPresenceIsKeptById() {
        val sink = started()
        sink.onEvent(FfiEvent.Contacts(listOf(FfiContact("a", "Maya Rodriguez", "Maya", null))))
        sink.onEvent(FfiEvent.Contacts(listOf(FfiContact("b", null, null, "Jonas"))))
        assertEquals(setOf("a", "b"), bridge.contacts.value.keys)
        assertEquals("Maya", bridge.contacts.value["a"]!!.firstName)
        sink.onEvent(FfiEvent.Presence(id = "a", online = false, lastSeenMs = 9L))
        assertEquals(Presence(online = false, lastSeenMs = 9L), bridge.presence.value["a"])
    }

    /** AC-19: an unlinked or logged-out account keeps no names, presence or ids. */
    @Test
    fun unlinkResetsContactsPresenceAndIds() {
        val sink = started()
        sink.onEvent(FfiEvent.Contacts(listOf(FfiContact("a", "Maya Rodriguez", null, null))))
        sink.onEvent(FfiEvent.Presence(id = "a", online = true, lastSeenMs = null))
        sink.onEvent(FfiEvent.Account(number = null, ids = listOf("1@lid"), name = null))
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.Unlinked(qr = null, pairCode = null)))
        assertTrue(bridge.contacts.value.isEmpty())
        assertTrue(bridge.presence.value.isEmpty())
        assertTrue(bridge.ownIds.value.isEmpty())
    }

    @Test
    fun messageFieldsMapToTheModel() {
        val mapped =
            message("1").copy(
                content = FfiContent.Call(video = true, missed = false, length = "1 min"),
                receipt = FfiReceipt.DELIVERED,
                quote = FfiQuote("q", "s", null, "Photo", FfiContentKind.PHOTO, listOf(FfiMention("u", "u@lid"))),
                marker = "[photo]",
                reactions = listOf(FfiReaction("s", false, "x")),
                mentions = listOf(FfiMention("u", "u@s.whatsapp.net"))
            ).toModel()
        assertEquals(MessageContent.Call(video = true, missed = false, length = "1 min"), mapped.content)
        assertEquals(Receipt.Delivered, mapped.receipt)
        assertEquals(
            Quote("q", "s", null, "Photo", ContentKind.Photo, listOf(MentionRef("u", "u@lid"))),
            mapped.quote
        )
        assertEquals("[photo]", mapped.marker)
        assertEquals(listOf(Reaction("s", false, "x")), mapped.reactions)
        assertEquals(listOf(MentionRef("u", "u@s.whatsapp.net")), mapped.mentions)
        assertEquals(
            MessageContent.Labelled(ContentKind.Photo, "Photo", "cap", phoneOnly = false),
            FfiContent.Labelled(FfiContentKind.PHOTO, "Photo", "cap", false).toModel()
        )
        assertEquals(
            MessageContent.Media(
                MediaKind.Document,
                Attachment(
                    "application/pdf", 2_400_000L, null, null, null, "Trail map.pdf", 3, "/m/a.pdf",
                    Preview(
                        byteArrayOf(1, 2)
                    )
                ),
                "cap"
            ),
            FfiContent.Media(
                FfiMediaKind.DOCUMENT, "application/pdf", 2_400_000uL, null, null, null, "Trail map.pdf", 3u, "cap",
                "/m/a.pdf", byteArrayOf(1, 2), byteArrayOf(), false
            ).toModel()
        )
        val bars = byteArrayOf(0, 100)
        fun sound(kind: FfiMediaKind, waveform: ByteArray) = FfiContent.Media(
            kind, "audio/ogg; codecs=opus", 9uL, null, null, 42u, null, null, null, null, null, waveform, true
        ).toModel() as MessageContent.Media
        val voice = sound(FfiMediaKind.VOICE, bars)
        assertEquals(MediaKind.Voice to VoiceFacts(bars, played = true), voice.kind to voice.voice)
        assertEquals(42, voice.attachment.seconds)
        val audio = sound(FfiMediaKind.AUDIO, byteArrayOf())
        assertEquals(MediaKind.Audio to null, audio.kind to audio.voice)
        assertEquals(MessageContent.Deleted, FfiContent.Deleted.toModel())
        assertEquals(MessageContent.Timer(604_800, "7 days"), FfiContent.Timer(604_800u, "7 days").toModel())
    }

    /** Change 018: drafts, the outbox, the blocklist and the preview setting fold; their reset. */
    @Test
    fun composerStatesFoldAndResetOnUnlink() {
        val sink = started()
        assertEquals(null, bridge.waiting.value)
        assertTrue(bridge.previewsDisabled.value)
        sink.onEvent(FfiEvent.Drafts(listOf(FfiDraft("a", "Later"))))
        sink.onEvent(FfiEvent.Outbox(listOf(FfiMessageRef("a", "2"), FfiMessageRef("a", "1"))))
        sink.onEvent(FfiEvent.Blocked(listOf("b")))
        sink.onEvent(FfiEvent.LinkPreviewsDisabled(false))
        assertEquals(mapOf(ChatId("a") to "Later"), bridge.drafts.value)
        assertEquals(
            listOf(MessageRef(ChatId("a"), "2"), MessageRef(ChatId("a"), "1")),
            bridge.waiting.value!!.toList()
        )
        assertEquals(setOf("b"), bridge.blocked.value)
        assertFalse(bridge.previewsDisabled.value)
        sink.onEvent(FfiEvent.Link(FfiLinkStatus.LoggedOut))
        assertTrue(bridge.drafts.value.isEmpty())
        assertEquals(null, bridge.waiting.value)
        assertTrue(bridge.blocked.value.isEmpty())
        assertTrue(bridge.previewsDisabled.value)
    }

    @Test
    fun stopResetsTheComposerStates() = runBlocking {
        val sink = started()
        sink.onEvent(FfiEvent.Drafts(listOf(FfiDraft("a", "Later"))))
        sink.onEvent(FfiEvent.Outbox(emptyList()))
        sink.onEvent(FfiEvent.LinkPreviewsDisabled(false))
        assertTrue(bridge.stop())
        assertTrue(bridge.drafts.value.isEmpty())
        assertEquals(null, bridge.waiting.value)
        assertTrue(bridge.previewsDisabled.value)
    }

    /** AC-5, AC-9, AC-12: refusals, edit failures and link cards are passed on. */
    @Test
    fun composerAnswersArePassedOn() = runBlocking {
        val sink = started()
        val refusal = async(start = CoroutineStart.UNDISPATCHED) { bridge.refusals.first() }
        val failure = async(start = CoroutineStart.UNDISPATCHED) { bridge.editFailures.first() }
        val preview = async(start = CoroutineStart.UNDISPATCHED) { bridge.previews.first() }
        sink.onEvent(FfiEvent.SendRefused("a", "Hello all", "q", FfiRefusal.READ_ONLY))
        sink.onEvent(FfiEvent.EditFailed("a", "1", true))
        val card = FfiLinkCard("https://x.example", "T", null, byteArrayOf(1))
        sink.onEvent(FfiEvent.LinkPreview("https://x.example", card))
        assertEquals(SendRefusal(ChatId("a"), "Hello all", "q", Refusal.ReadOnly), refusal.await())
        assertEquals(EditFailure(MessageRef(ChatId("a"), "1"), blocked = true), failure.await())
        assertEquals(
            PreviewAnswer("https://x.example", LinkCard("https://x.example", "T", null, byteArrayOf(1))),
            preview.await()
        )
    }

    /** AC-5: an album page reaches [CoreBridge.album] with its items in the app's types. */
    @Test
    fun albumPagesArePassedOn() = runBlocking {
        val sink = started()
        val page = async(start = CoroutineStart.UNDISPATCHED) { bridge.album.first() }
        val item = FfiAlbumItem(
            "p1", 1_700_000_000_000L, true, "/m/p1.mp4", byteArrayOf(1, 2), "b", false, "Sunset",
            1080u, 1920u, 12u, 2048uL, "video/mp4"
        )
        sink.onEvent(FfiEvent.Album("a", "p1", listOf(item)))
        assertEquals(
            AlbumPage(
                ChatId("a"),
                "p1",
                listOf(
                    AlbumItem(
                        "p1", 1_700_000_000_000L, true, "/m/p1.mp4", Preview(byteArrayOf(1, 2)), "b", false, "Sunset",
                        1080, 1920, 12, 2048L, "video/mp4"
                    )
                )
            ),
            page.await()
        )
    }

    @Test
    fun refusalsAndCardsMap() {
        assertEquals(Refusal.Blocked, FfiRefusal.BLOCKED.toModel())
        assertEquals(Refusal.QuoteUnavailable, FfiRefusal.QUOTE_UNAVAILABLE.toModel())
        assertEquals(Refusal.Other, FfiRefusal.OTHER.toModel())
        val card = LinkCard("https://x.example", "T", "D", byteArrayOf(1, 2))
        assertEquals(card, card.toFfi().toModel())
        assertEquals(
            MessageContent.Text("Hey", card),
            FfiContent.Text("Hey", FfiLinkCard("https://x.example", "T", "D", byteArrayOf(1, 2))).toModel()
        )
    }

    /** Change 022: stars and an unavailable history reach their flows, in order. */
    @Test
    fun starsAndUnavailableHistoryAreHeard() = runBlocking {
        val sink = started()
        val stars = mutableListOf<StarEvent>()
        val conversation = mutableListOf<ConversationEvent>()
        val jobs = listOf(
            launch(Dispatchers.Unconfined) { bridge.stars.collect { stars += it } },
            launch(Dispatchers.Unconfined) { bridge.conversation.collect { conversation += it } }
        )
        sink.onEvent(FfiEvent.Stars("a", listOf("1", "2")))
        sink.onEvent(FfiEvent.StarChanged("a", "1", starred = false, local = true))
        sink.onEvent(FfiEvent.HistoryUnavailable("a", missing = true))
        withTimeout(5_000) { while (stars.size < 2 || conversation.isEmpty()) delay(10) }
        jobs.forEach { it.cancel() }
        assertEquals(
            listOf(
                StarEvent.Ids(ChatId("a"), setOf("1", "2")),
                StarEvent.Changed(ChatId("a"), "1", starred = false, local = true)
            ),
            stars
        )
        assertEquals(
            listOf<ConversationEvent>(ConversationEvent.Unavailable(ChatId("a"), missing = true)),
            conversation
        )
    }

    /** Change 022, part 2: pins, receipts, a refused reaction and the limit each reach their flow. */
    @Test
    fun whatIsSaidOfSingleMessagesIsHeard() = runBlocking {
        val sink = started()
        val heard = mutableListOf<Any>()
        val jobs = listOf(bridge.pins, bridge.receipts, bridge.reactionFailures, bridge.forwardLimits).map { flow ->
            launch(Dispatchers.Unconfined) { flow.collect { heard += it } }
        }
        val mention = FfiMention("1", "1@s")
        sink.onEvent(FfiEvent.Pins("a", listOf(FfiPin("p", 1L, 2L, "Hey", listOf(mention), false, "b"))))
        sink.onEvent(FfiEvent.PinChanged("a", "p", pinned = true))
        sink.onEvent(FfiEvent.Receipts("a", "m", listOf(FfiRecipient("b", true, 1L, 2L, null))))
        sink.onEvent(FfiEvent.ReactionFailed("a", "m"))
        sink.onEvent(FfiEvent.ForwardLimit("a", listOf("m"), 5u))
        jobs.forEach { it.cancel() }
        val chat = ChatId("a")
        assertEquals(
            listOf(
                PinEvent.All(chat, listOf(Pin("p", 1L, 2L, "Hey", listOf(MentionRef("1", "1@s")), false, "b"))),
                PinEvent.Changed(chat, "p", pinned = true),
                MessageReceipts(MessageRef(chat, "m"), listOf(Recipient("b", true, 1L, 2L, null))),
                MessageRef(chat, "m"),
                ForwardLimit(chat, listOf("m"), 5)
            ),
            heard
        )
        assertEquals(
            listOf(FfiPinFor.DAY, FfiPinFor.WEEK, FfiPinFor.MONTH),
            PinFor.entries.map { it.toFfi() }
        )
    }

    /** A forward's answer keeps its place before its copies' updates: it comes in the same flow. */
    @Test
    fun aForwardIsHeardInOrder() = runBlocking {
        val sink = started()
        val heard = mutableListOf<ConversationEvent>()
        val job = launch(Dispatchers.Unconfined) { bridge.conversation.collect { heard += it } }
        sink.onEvent(FfiEvent.Forwarded("a", "b", listOf(FfiForwardCopy("1", "c"), FfiForwardCopy("2", null))))
        sink.onEvent(FfiEvent.MessageUpdated(message("c")))
        job.cancel()
        assertEquals(
            ConversationEvent.Forwarded(
                ChatId("a"),
                ChatId("b"),
                listOf(ForwardCopy("1", "c"), ForwardCopy("2", null))
            ),
            heard.first()
        )
        assertEquals(2, heard.size)
    }

    private fun message(id: String) = FfiMessage(
        id = id,
        chat = "a",
        sender = "s",
        senderName = null,
        fromMe = false,
        timeMs = 1_000L,
        content = FfiContent.Text("Hey", null),
        receipt = FfiReceipt.NONE,
        quote = null,
        reactions = emptyList(),
        edited = false,
        forwarded = false,
        mentions = emptyList(),
        emojiOnly = false,
        marker = null,
        deliveredMs = null,
        readMs = null
    )

    private fun chat(id: String, unread: UInt = 0u) = FfiChat(
        id = id,
        name = "Maya Rodriguez",
        kind = FfiChatKind.DIRECT,
        lastActivityMs = 1_000L,
        unread = unread,
        markedUnread = false,
        pinnedAtMs = null,
        mutedUntilMs = null,
        disappearing = false,
        last = null,
        members = emptyList(),
        readOnly = false,
        left = false,
        admin = false,
        infoLocked = false,
        voiceSpeed = FfiVoiceSpeed.ONE_AND_HALF
    )

    /** Change 028: what the core says of an upload, in order, under the app's own id. */
    @Test
    fun uploadEventsArePassedOn() = runBlocking {
        val heard = Collections.synchronizedList(mutableListOf<UploadEvent>())
        val collecting = scope.launch { bridge.uploads.collect { heard += it } }
        waitUntil { collecting.isActive }
        val sink = started()
        val events = listOf(
            FfiEvent.UploadProgress("u1", 40u) to UploadEvent.Progress(UploadId("u1"), 40),
            FfiEvent.UploadStored("u1", "c", "m") to UploadEvent.Stored(UploadId("u1"), ChatId("c"), "m"),
            FfiEvent.UploadSent("u1", "m") to UploadEvent.Sent(UploadId("u1"), "m"),
            FfiEvent.UploadCancelled("u2") to UploadEvent.Cancelled(UploadId("u2"))
        ) + FfiUploadFailure.entries.zip(CoreUploadFailure.entries) { ffi, model ->
            FfiEvent.UploadFailed("u3", ffi) to UploadEvent.Failed(UploadId("u3"), model)
        }
        // The collector is there once a first event has come through.
        waitUntil {
            sink.onEvent(FfiEvent.UploadCancelled("probe"))
            heard.isNotEmpty()
        }
        heard.clear()
        events.forEach { (ffi, _) -> sink.onEvent(ffi) }
        waitUntil { heard.count { it.id.value != "probe" } == events.size }
        assertEquals(events.map { it.second }, heard.filter { it.id.value != "probe" })
    }

    /** Change 028: a cancel does not wait behind a command that is still being taken. */
    @Test
    fun aCancelGoesStraightToTheCore() {
        bridge.cancelUpload(UploadId("nobody hears this"))
        started()
        val handle = launcher.handles.single()
        val held = CountDownLatch(1)
        handle.duringSend = { held.await(5, TimeUnit.SECONDS) }
        bridge.send(FfiCommand.Reconnect)
        waitUntil {
            bridge.cancelUpload(UploadId("u1"))
            handle.cancelled.isNotEmpty()
        }
        assertEquals("u1", handle.cancelled.first())
        assertTrue("the command is still being taken", handle.sent.isEmpty())
        held.countDown()
    }

    /** Change 029: a recording handed over, unreadable, or without a core; nothing of the error is kept. */
    @Test
    fun aRecordingIsHandedOver() = runBlocking {
        suspend fun send() = bridge.sendVoice(UploadId("v1"), ChatId("c"), "/voice/v1.wav", "quoted")
        assertEquals(VoiceSendResult.NotRunning, send())
        started()
        val handle = launcher.handles.single()
        assertEquals(VoiceSendResult.Sent, send())
        assertEquals(listOf<String?>("v1", "c", "/voice/v1.wav", "quoted"), handle.voices.single())
        handle.voiceError = FfiException.Invalid("The recording could not be read")
        assertEquals(VoiceSendResult.Unreadable, send())
        handle.voiceError = FfiException.Io("closed")
        assertEquals(VoiceSendResult.NotRunning, send())
        assertEquals(1, handle.voices.size)
    }

    @Test
    fun playedAndSpeedAreSent() {
        started()
        bridge.markPlayed(ChatId("c"), "m", "s")
        VoiceSpeed.entries.forEach { bridge.setVoiceSpeed(ChatId("c"), it) }
        val sent = launcher.handles.single().sent
        waitUntil { sent.size == 1 + VoiceSpeed.entries.size }
        assertEquals(FfiCommand.MarkPlayed("c", "m", "s"), sent.first())
        assertEquals(
            FfiVoiceSpeed.entries.map { FfiCommand.SetChatVoiceSpeed("c", it) },
            sent.drop(1)
        )
        assertEquals("both ways", VoiceSpeed.entries, FfiVoiceSpeed.entries.map { it.toModel() })
    }

    private fun started(): EventSink {
        bridge.start()
        waitUntil { launcher.handles.size == 1 }
        return launcher.handles.single().sink
    }

    private fun unlinked(): LinkStatus.Unlinked = (bridge.state.value as CoreState.Running).link as LinkStatus.Unlinked

    private inner class FakeLauncher : CoreLauncher {
        val handles: MutableList<FakeHandle> = Collections.synchronizedList(mutableListOf())
        var duringShutdown: (EventSink) -> Unit = {}
        var shutdownResult = true
        var failWith: Throwable? = null

        /** Runs inside `launch`, before it returns: as the core's first events can. */
        var duringLaunch: () -> Unit = {}

        override fun launch(sink: EventSink): CoreHandle {
            failWith?.let { throw it }
            duringLaunch()
            return FakeHandle(sink).also { handles += it }
        }

        inner class FakeHandle(val sink: EventSink) : CoreHandle {
            val sent: MutableList<FfiCommand> = Collections.synchronizedList(mutableListOf())

            @Volatile var shutdownThread: String? = null

            @Volatile var stateAfterEvents: CoreState? = null

            val cancelled: MutableList<String> = Collections.synchronizedList(mutableListOf())

            /** Runs in place of `send`'s work, as a slow command would. */
            var duringSend: () -> Unit = {}

            override fun send(command: FfiCommand) {
                duringSend()
                sent += command
            }

            override fun cancelUpload(caller: String) {
                cancelled += caller
            }

            val voices: MutableList<List<String?>> = Collections.synchronizedList(mutableListOf())
            var voiceError: FfiException? = null

            override fun sendVoiceFile(caller: String, chat: String, path: String, quoteId: String?) {
                voiceError?.let { throw it }
                voices += listOf(caller, chat, path, quoteId)
            }

            override fun shutdown(deadlineMs: UInt): Boolean {
                shutdownThread = Thread.currentThread().name
                duringShutdown(sink)
                stateAfterEvents = bridge.state.value
                return shutdownResult
            }
        }
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "condition not met within $WAIT_SECONDS s" }
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val WAIT_SECONDS = 5L
        const val POLL_MS = 10L
    }
}
