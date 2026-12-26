package com.xenostar.zapfast.core.bridge

import android.util.Log
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.ForwardLimit
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.StarEvent
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.VoiceSpeed
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiChat
import uniffi.zapfast_ffi.FfiChatActivity
import uniffi.zapfast_ffi.FfiChatKind
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiContact
import uniffi.zapfast_ffi.FfiContent
import uniffi.zapfast_ffi.FfiContentKind
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiException
import uniffi.zapfast_ffi.FfiLastMessage
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.FfiMessage
import uniffi.zapfast_ffi.FfiReceipt

/**
 * Starts and stops the core one step at a time on its lifecycle dispatcher, and turns its events into [state] and
 * [errors] (TRD §5.5, §6.3, change 006).
 */
@Singleton
class RealCoreBridge
@Inject
constructor(
    private val launcher: CoreLauncher,
    @param:ApplicationScope private val scope: CoroutineScope
) : CoreBridge {
    private val mutableState = MutableStateFlow<CoreState>(CoreState.Stopped)
    private val mutableErrors = MutableSharedFlow<String>()
    override val state: StateFlow<CoreState> = mutableState.asStateFlow()
    override val errors: SharedFlow<String> = mutableErrors.asSharedFlow()
    private val mutableSync = MutableStateFlow(SyncState())
    private val mutableOwnNumber = MutableStateFlow<String?>(null)
    override val sync: StateFlow<SyncState> = mutableSync.asStateFlow()
    override val ownNumber: StateFlow<String?> = mutableOwnNumber.asStateFlow()
    private val mutableChats = MutableStateFlow<Map<ChatId, ChatSummary>?>(null)
    private val mutableTyping =
        MutableSharedFlow<TypingEvent>(
            extraBufferCapacity = TYPING_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    override val chats: StateFlow<Map<ChatId, ChatSummary>?> = mutableChats.asStateFlow()
    override val typing: SharedFlow<TypingEvent> = mutableTyping.asSharedFlow()
    private val mutableConversation =
        MutableSharedFlow<ConversationEvent>(
            extraBufferCapacity = CONVERSATION_BUFFER,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    private val mutableMedia =
        MutableSharedFlow<MediaEvent>(
            extraBufferCapacity = CONVERSATION_BUFFER,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    private val mutableContacts = MutableStateFlow<Map<String, Contact>>(emptyMap())
    private val mutablePresence = MutableStateFlow<Map<String, Presence>>(emptyMap())
    private val mutableOwnIds = MutableStateFlow<Set<String>>(emptySet())
    override val conversation: SharedFlow<ConversationEvent> = mutableConversation.asSharedFlow()
    override val media: SharedFlow<MediaEvent> = mutableMedia.asSharedFlow()
    private val mutableUploads =
        MutableSharedFlow<UploadEvent>(
            extraBufferCapacity = CONVERSATION_BUFFER,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    override val uploads: SharedFlow<UploadEvent> = mutableUploads.asSharedFlow()
    private val mutableAlbum = MutableSharedFlow<AlbumPage>(extraBufferCapacity = COMPOSER_BUFFER)
    override val album: SharedFlow<AlbumPage> = mutableAlbum.asSharedFlow()
    override val contacts: StateFlow<Map<String, Contact>> = mutableContacts.asStateFlow()
    override val presence: StateFlow<Map<String, Presence>> = mutablePresence.asStateFlow()
    override val ownIds: StateFlow<Set<String>> = mutableOwnIds.asStateFlow()
    private val mutableOwnName = MutableStateFlow<String?>(null)
    override val ownName: StateFlow<String?> = mutableOwnName.asStateFlow()
    private val mutableStars =
        MutableSharedFlow<StarEvent>(
            extraBufferCapacity = CONVERSATION_BUFFER,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    override val stars: SharedFlow<StarEvent> = mutableStars.asSharedFlow()
    private val mutablePins =
        MutableSharedFlow<PinEvent>(
            extraBufferCapacity = CONVERSATION_BUFFER,
            onBufferOverflow = BufferOverflow.SUSPEND
        )
    private val mutableReactionFailures = MutableSharedFlow<MessageRef>(extraBufferCapacity = CONVERSATION_BUFFER)
    private val mutableForwardLimits = MutableSharedFlow<ForwardLimit>(extraBufferCapacity = COMPOSER_BUFFER)
    private val mutableReceipts = MutableSharedFlow<MessageReceipts>(extraBufferCapacity = CONVERSATION_BUFFER)
    override val pins: SharedFlow<PinEvent> = mutablePins.asSharedFlow()
    override val reactionFailures: SharedFlow<MessageRef> = mutableReactionFailures.asSharedFlow()
    override val forwardLimits: SharedFlow<ForwardLimit> = mutableForwardLimits.asSharedFlow()
    override val receipts: SharedFlow<MessageReceipts> = mutableReceipts.asSharedFlow()
    private val mutableDrafts = MutableStateFlow<Map<ChatId, String>>(emptyMap())
    private val mutableWaiting = MutableStateFlow<Set<MessageRef>?>(null)
    private val mutableBlocked = MutableStateFlow<Set<String>>(emptySet())
    private val mutablePreviewsDisabled = MutableStateFlow(true)
    private val mutableRefusals = MutableSharedFlow<SendRefusal>(extraBufferCapacity = COMPOSER_BUFFER)
    private val mutablePreviews = MutableSharedFlow<PreviewAnswer>(extraBufferCapacity = COMPOSER_BUFFER)
    private val mutableEditFailures = MutableSharedFlow<EditFailure>(extraBufferCapacity = COMPOSER_BUFFER)
    override val drafts: StateFlow<Map<ChatId, String>> = mutableDrafts.asStateFlow()
    override val waiting: StateFlow<Set<MessageRef>?> = mutableWaiting.asStateFlow()
    override val blocked: StateFlow<Set<String>> = mutableBlocked.asStateFlow()
    override val previewsDisabled: StateFlow<Boolean> = mutablePreviewsDisabled.asStateFlow()
    override val refusals: SharedFlow<SendRefusal> = mutableRefusals.asSharedFlow()
    override val previews: SharedFlow<PreviewAnswer> = mutablePreviews.asSharedFlow()
    override val editFailures: SharedFlow<EditFailure> = mutableEditFailures.asSharedFlow()

    /** One start or stop at a time, in call order, on IO worker threads. */
    private val lifecycle = Dispatchers.IO.limitedParallelism(1)

    /** Commands in order, so a slow one never blocks the caller. */
    private val commands = Dispatchers.IO.limitedParallelism(1)

    @Volatile private var core: CoreHandle? = null

    override fun start() {
        scope.launch(lifecycle) {
            if (mutableState.value != CoreState.Stopped) return@launch
            mutableState.value = CoreState.Starting
            try {
                core = launcher.launch(Sink())
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                // A library that does not load (UnsatisfiedLinkError) included: the screen shows it, no crash.
                mutableState.value = CoreState.Failed("Could not start the core: ${error.message ?: error}")
            }
        }
    }

    override fun send(command: FfiCommand) {
        val running = core
        if (running != null) {
            scope.launch(commands) { running.send(command) }
            return
        }
        // The core's first event can publish `Running` before `launch` returns and sets `core`: a command sent then
        // waits for the start to finish on the lifecycle dispatcher instead of being dropped (change 015).
        scope.launch(lifecycle) {
            val started = core
            if (started == null) {
                mutableErrors.emit("The core is not running")
            } else {
                withContext(commands) { started.send(command) }
            }
        }
    }

    override fun cancelUpload(id: UploadId) {
        core?.cancelUpload(id.value)
    }

    override suspend fun sendVoice(caller: UploadId, chat: ChatId, path: String, quoteId: String?): VoiceSendResult {
        val running = core ?: return VoiceSendResult.NotRunning
        // No exception's text is kept: it may say where the file is.
        return try {
            running.sendVoiceFile(caller.value, chat.value, path, quoteId)
            VoiceSendResult.Sent
        } catch (_: FfiException.Invalid) {
            VoiceSendResult.Unreadable
        } catch (_: FfiException) {
            VoiceSendResult.NotRunning
        }
    }

    override fun markPlayed(chat: ChatId, message: String, sender: String) =
        send(FfiCommand.MarkPlayed(chat.value, message, sender))

    override fun setVoiceSpeed(chat: ChatId, speed: VoiceSpeed) =
        send(FfiCommand.SetChatVoiceSpeed(chat.value, speed.toFfi()))

    override suspend fun stop(deadline: Duration): Boolean = withContext(lifecycle) {
        val running = core
        if (running == null) {
            if (mutableState.value is CoreState.Failed) mutableState.value = CoreState.Stopped
            return@withContext true
        }
        val finished = running.shutdown(deadline.inWholeMilliseconds.toUInt())
        if (finished) {
            core = null
            mutableSync.value = SyncState()
            mutableOwnNumber.value = null
            mutableChats.value = null
            forgetPeople()
            mutablePreviewsDisabled.value = true
            mutableState.value = CoreState.Stopped
        } else {
            mutableState.value = CoreState.Failed(NOT_STOPPED)
        }
        finished
    }

    /**
     * Contacts, presence and own ids (change 016), drafts, the waiting messages and the blocklist (change 018) belong
     * to the linked account: gone when it stops or is lost.
     */
    private fun forgetPeople() {
        mutableContacts.value = emptyMap()
        mutablePresence.value = emptyMap()
        mutableOwnIds.value = emptySet()
        mutableOwnName.value = null
        mutableDrafts.value = emptyMap()
        mutableWaiting.value = null
        mutableBlocked.value = emptySet()
        mutablePreviewsDisabled.value = true
    }

    /**
     * Called on the bridge's event thread, in order; it may block (TRD §5.5). One sink per started core, so what it
     * remembers (the lifetimes, a pending code refresh) starts empty with each core. It never logs an event: the
     * generated UniFFI classes print the QR, the code and the number (change 007).
     */
    private inner class Sink : EventSink {
        private var link: FfiLinkStatus? = null
        private var lifetimes: FfiEvent.PairingLifetimes? = null
        private var refresh: CodeRefresh? = null

        // One arm per event the core sends; the arms only pass each on.
        @Suppress("CyclomaticComplexMethod")
        override fun onEvent(event: FfiEvent) {
            try {
                when (event) {
                    is FfiEvent.Link -> onLink(event.status)

                    is FfiEvent.PairingLifetimes -> {
                        lifetimes = event
                        if (link is FfiLinkStatus.Unlinked) publish()
                    }

                    is FfiEvent.PairCodeRefresh -> {
                        refresh = if (event.byHand) CodeRefresh.ByHand else CodeRefresh.Automatic
                        if (link is FfiLinkStatus.Unlinked) publish()
                    }

                    is FfiEvent.Syncing -> mutableSync.value = mutableSync.value.copy(running = event.running)

                    is FfiEvent.SyncProgress ->
                        mutableSync.value =
                            mutableSync.value.copy(percent = event.percent.toInt())

                    is FfiEvent.Account -> {
                        mutableOwnNumber.value = event.number
                        mutableOwnIds.value = event.ids.toSet()
                        mutableOwnName.value = event.name
                    }

                    is FfiEvent.Error -> runBlocking { mutableErrors.emit(event.message) }

                    is FfiEvent.Chats, is FfiEvent.ChatUpdated, is FfiEvent.ChatRemoved, is FfiEvent.Typing ->
                        onChatEvent(event)

                    is FfiEvent.Messages, is FfiEvent.MessageUpdated, is FfiEvent.MessageRemoved,
                    is FfiEvent.ChatCleared, is FfiEvent.OlderFetched, is FfiEvent.HistoryUnavailable,
                    is FfiEvent.Forwarded ->
                        // Suspends this thread while the buffer is full: no page is dropped (TRD §5.5).
                        event.toConversationEvent()?.let { runBlocking { mutableConversation.emit(it) } }

                    is FfiEvent.Stars, is FfiEvent.StarChanged ->
                        event.toStarEvent()?.let { runBlocking { mutableStars.emit(it) } }

                    is FfiEvent.Pins, is FfiEvent.PinChanged, is FfiEvent.ReactionFailed, is FfiEvent.ForwardLimit,
                    is FfiEvent.Receipts -> onMessageEvent(event)

                    is FfiEvent.DownloadProgress, is FfiEvent.Downloaded -> {
                        event.toMediaEvent()?.let { runBlocking { mutableMedia.emit(it) } }
                        event.toConversationEvent()?.let { runBlocking { mutableConversation.emit(it) } }
                    }

                    is FfiEvent.UploadProgress, is FfiEvent.UploadStored, is FfiEvent.UploadSent,
                    is FfiEvent.UploadCancelled, is FfiEvent.UploadFailed ->
                        event.toUploadEvent()?.let { runBlocking { mutableUploads.emit(it) } }

                    is FfiEvent.Album -> runBlocking { mutableAlbum.emit(event.toAlbumPage()) }

                    is FfiEvent.Contacts ->
                        mutableContacts.value =
                            mutableContacts.value + event.contacts.associate { it.id to it.toModel() }

                    is FfiEvent.Presence ->
                        mutablePresence.value =
                            mutablePresence.value + (event.id to Presence(event.online, event.lastSeenMs))

                    is FfiEvent.Drafts, is FfiEvent.Outbox, is FfiEvent.SendRefused, is FfiEvent.EditFailed,
                    is FfiEvent.LinkPreview, is FfiEvent.LinkPreviewsDisabled, is FfiEvent.Blocked ->
                        onComposerEvent(event)
                }
            } catch (@Suppress("TooGenericExceptionCaught") error: Throwable) {
                Log.e(TAG, "an event could not be delivered: ${error.javaClass.simpleName}")
            }
        }

        private fun onLink(status: FfiLinkStatus) {
            // A refresh holds until a new code shows, or the link leaves `Unlinked`.
            if (status !is FfiLinkStatus.Unlinked || status.pairCode != null) refresh = null
            link = status
            // An unlinked or logged-out account keeps nothing of its chats (spec 015).
            if (status is FfiLinkStatus.Unlinked || status == FfiLinkStatus.LoggedOut) {
                mutableChats.value = null
                forgetPeople()
            }
            publish()
        }

        /** The list folds only once the core has sent one since it started (spec 015). */
        private fun onChatEvent(event: FfiEvent) {
            when (event) {
                is FfiEvent.Chats -> mutableChats.value = event.chats.associate { ChatId(it.id) to it.toModel() }

                is FfiEvent.ChatUpdated ->
                    mutableChats.value = mutableChats.value?.plus(ChatId(event.chat.id) to event.chat.toModel())

                is FfiEvent.ChatRemoved -> mutableChats.value = mutableChats.value?.minus(ChatId(event.id))

                is FfiEvent.Typing ->
                    mutableTyping.tryEmit(TypingEvent(ChatId(event.chat), event.sender, event.activity?.toModel()))

                else -> Unit
            }
        }

        /** What is said of single messages (change 022), each to its own flow. */
        private fun onMessageEvent(event: FfiEvent) = runBlocking {
            when (event) {
                is FfiEvent.Pins, is FfiEvent.PinChanged -> event.toPinEvent()?.let { mutablePins.emit(it) }

                is FfiEvent.ReactionFailed ->
                    mutableReactionFailures.emit(MessageRef(ChatId(event.chat), event.message))

                is FfiEvent.ForwardLimit ->
                    mutableForwardLimits.emit(
                        ForwardLimit(ChatId(event.fromChat), event.messages, event.limit.toInt())
                    )

                is FfiEvent.Receipts -> mutableReceipts.emit(event.toModel())

                else -> Unit
            }
        }

        /** The composer's events (change 018): states folded, answers passed on. */
        private fun onComposerEvent(event: FfiEvent) {
            when (event) {
                is FfiEvent.Drafts -> mutableDrafts.value = event.drafts.associate { ChatId(it.chat) to it.text }

                is FfiEvent.Outbox ->
                    mutableWaiting.value = event.waiting.mapTo(LinkedHashSet()) { MessageRef(ChatId(it.chat), it.id) }

                is FfiEvent.Blocked -> mutableBlocked.value = event.ids.toSet()

                is FfiEvent.LinkPreviewsDisabled -> mutablePreviewsDisabled.value = event.disabled

                is FfiEvent.SendRefused -> runBlocking { mutableRefusals.emit(event.toModel()) }

                is FfiEvent.EditFailed ->
                    runBlocking {
                        mutableEditFailures.emit(EditFailure(MessageRef(ChatId(event.chat), event.id), event.blocked))
                    }

                is FfiEvent.LinkPreview ->
                    runBlocking { mutablePreviews.emit(PreviewAnswer(event.url, event.card?.toModel())) }

                else -> Unit
            }
        }

        private fun publish() {
            val status = link ?: return
            mutableState.value = CoreState.Running(status.toModel(lifetimes, refresh))
        }
    }

    private companion object {
        const val TAG = "zapfast"
        const val NOT_STOPPED = "The core did not stop in time"
        const val TYPING_BUFFER = 64
        const val CONVERSATION_BUFFER = 256
        const val COMPOSER_BUFFER = 16
    }
}

/**
 * The core's link status as the app's own type. An `Unlinked` gets the last lifetimes the core reported, each only
 * where its QR or code is present, and a pending code refresh.
 */
internal fun FfiLinkStatus.toModel(
    lifetimes: FfiEvent.PairingLifetimes? = null,
    refresh: CodeRefresh? = null
): LinkStatus = when (this) {
    FfiLinkStatus.Starting -> LinkStatus.Starting

    is FfiLinkStatus.Unlinked ->
        LinkStatus.Unlinked(
            qr = qr?.let { PairingQr(it, lifetimes?.qrSecs?.toLong()?.seconds) },
            code = pairCode?.let { PairingCode(it, lifetimes?.codeSecs?.toLong()?.seconds) },
            refresh = refresh
        )

    FfiLinkStatus.Connecting -> LinkStatus.Connecting

    FfiLinkStatus.Connected -> LinkStatus.Connected

    is FfiLinkStatus.Disconnected -> LinkStatus.Disconnected(reason)

    FfiLinkStatus.LoggedOut -> LinkStatus.LoggedOut

    is FfiLinkStatus.Failed -> LinkStatus.Failed(reason)
}

/** A listed chat as the app's own type (change 015). */
internal fun FfiChat.toModel(): ChatSummary = ChatSummary(
    id = ChatId(id),
    name = name,
    kind = kind.toModel(),
    lastActivityMs = lastActivityMs,
    unread = unread.toInt(),
    markedUnread = markedUnread,
    pinnedAtMs = pinnedAtMs,
    mutedUntilMs = mutedUntilMs,
    disappearing = disappearing,
    last = last?.toModel(),
    members = members,
    readOnly = readOnly,
    left = left,
    admin = admin,
    infoLocked = infoLocked,
    voiceSpeed = voiceSpeed.toModel()
)

internal fun FfiLastMessage.toModel(): LastMessage =
    LastMessage(fromMe, senderName, summary, content?.toModel(), receipt.toModel())

internal fun FfiChatKind.toModel(): ChatKind = when (this) {
    FfiChatKind.DIRECT -> ChatKind.Direct
    FfiChatKind.GROUP -> ChatKind.Group
    FfiChatKind.BROADCAST -> ChatKind.Broadcast
}

// One branch per kind: a plain one-to-one mapping, not a complex function.
@Suppress("CyclomaticComplexMethod")
internal fun FfiContentKind.toModel(): ContentKind = when (this) {
    FfiContentKind.PHOTO -> ContentKind.Photo
    FfiContentKind.VIDEO -> ContentKind.Video
    FfiContentKind.GIF -> ContentKind.Gif
    FfiContentKind.VIDEO_MESSAGE -> ContentKind.VideoMessage
    FfiContentKind.VOICE_MESSAGE -> ContentKind.VoiceMessage
    FfiContentKind.AUDIO -> ContentKind.Audio
    FfiContentKind.DOCUMENT -> ContentKind.Document
    FfiContentKind.STICKER -> ContentKind.Sticker
    FfiContentKind.LOCATION -> ContentKind.Location
    FfiContentKind.CONTACT -> ContentKind.Contact
    FfiContentKind.POLL -> ContentKind.Poll
    FfiContentKind.DELETED -> ContentKind.Deleted
    FfiContentKind.VIEW_ONCE -> ContentKind.ViewOnce
    FfiContentKind.VOICE_CALL -> ContentKind.VoiceCall
    FfiContentKind.VIDEO_CALL -> ContentKind.VideoCall
    FfiContentKind.MISSED_VOICE_CALL -> ContentKind.MissedVoiceCall
    FfiContentKind.MISSED_VIDEO_CALL -> ContentKind.MissedVideoCall
}

internal fun FfiReceipt.toModel(): Receipt = when (this) {
    FfiReceipt.NONE -> Receipt.None
    FfiReceipt.PENDING -> Receipt.Pending
    FfiReceipt.SENT -> Receipt.Sent
    FfiReceipt.DELIVERED -> Receipt.Delivered
    FfiReceipt.READ -> Receipt.Read
    FfiReceipt.FAILED -> Receipt.Failed
}

internal fun FfiChatActivity.toModel(): ChatActivity = when (this) {
    FfiChatActivity.TYPING -> ChatActivity.Typing
    FfiChatActivity.RECORDING -> ChatActivity.Recording
}
