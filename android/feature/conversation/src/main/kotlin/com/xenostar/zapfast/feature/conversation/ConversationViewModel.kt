package com.xenostar.zapfast.feature.conversation

import android.content.Context
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ActionFailure
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.ConversationDispatcher
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.data.ConversationStore
import com.xenostar.zapfast.core.data.CopyResult
import com.xenostar.zapfast.core.data.Deletable
import com.xenostar.zapfast.core.data.ForwardOutcome
import com.xenostar.zapfast.core.data.ForwardRepository
import com.xenostar.zapfast.core.data.JumpState
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.data.MessageActionsRepository
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PinFailure
import com.xenostar.zapfast.core.data.PinRepository
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.TextClipboard
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.ZoneProvider
import com.xenostar.zapfast.core.data.copiedLines
import com.xenostar.zapfast.core.data.copiedWords
import com.xenostar.zapfast.core.data.forEveryone
import com.xenostar.zapfast.core.data.media.FileOpener
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.data.voice.Playable
import com.xenostar.zapfast.core.data.writable
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinFor
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.feature.conversation.attach.AttachController
import com.xenostar.zapfast.feature.conversation.attach.Attaching
import com.xenostar.zapfast.feature.conversation.voice.ChatVoice
import com.xenostar.zapfast.feature.conversation.voice.VoiceParts
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The screen's inputs before the sends (change 018). */
private data class Base(
    val window: Conversation,
    val summary: ChatSummary?,
    val people: People,
    val online: Boolean,
    val jumps: Int
)

/** What the composer is told of the chat. */
private data class ComposerInputs(
    val summary: ChatSummary?,
    val connected: Boolean,
    val people: People,
    val window: Conversation
)

/**
 * One conversation's state (spec 016): its window, the opening position and divider, the status line, history
 * requests, the jump count and marking read while the chat is visible.
 */
// The screen's actions and the rules behind them (opening, paging, jump count, read marks) live together.
// Each part of a chat has a controller of its own; what is left here ties them together.
@Suppress("LargeClass", "TooManyFunctions")
@HiltViewModel(assistedFactory = ConversationViewModel.Factory::class)
class ConversationViewModel
@Suppress("LongParameterList")
@AssistedInject
constructor(
    @Assisted chatId: String,
    private val repository: ConversationRepository,
    private val chatsRepository: ChatRepository,
    link: LinkRepository,
    private val visibleChat: VisibleChat,
    private val zones: ZoneProvider,
    @ApplicationContext context: Context,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher,
    private val composerRepository: ComposerRepository,
    private val clock: Clock,
    mediaRepository: MediaRepository,
    private val actions: MessageActionsRepository,
    private val clipboard: TextClipboard,
    private val replies: ReplyRequests,
    private val forwards: ForwardRepository,
    private val pins: PinRepository,
    uploads: UploadRepository,
    attaching: Attaching,
    private val keeper: FileKeeper,
    voiceParts: VoiceParts,
    opener: FileOpener
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(chatId: String): ConversationViewModel
    }

    val chat = ChatId(chatId)
    private val you = context.getString(R.string.conv_you)
    private val unknown = context.getString(R.string.conv_unknown)

    /** The unread count as the chat opened (spec 016: the divider does not move). */
    private val unread: Int = chatsRepository.chats.value?.firstOrNull { it.id == chat }?.unread ?: 0
    private var dividerId: String? = null
    private var openAt: OpenAt? = null
    private var olderPagesAsked = 0
    private var askedBefore: String? = null
    private var askedEmpty = false

    private val visibleOnScreen = MutableStateFlow(false)
    private val onTop = MutableStateFlow(true)

    /** Resumed and unlocked, focused or not: with [onTop], what [session] is made of. */
    private var onScreen = false
    private var sessions = 0
    private val session = MutableStateFlow<Session?>(null)
    private val scrolledAway = MutableStateFlow(false)
    private val jumpCount = MutableStateFlow(0)
    private var countedLatest: String? = null

    private val texts = Texts()

    private val connected: StateFlow<Boolean> =
        link.state.map { (it as? CoreState.Running)?.link == LinkStatus.Connected }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Received media (change 019): taps, the inline video, notices and the viewer. */
    private val mediaController =
        MediaController(chat, viewModelScope, mediaRepository, opener, voiceParts.sound) { connected.value }

    val media: StateFlow<MediaUi> =
        mediaController.ui.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MediaUi())
    val mediaEffects: Flow<MediaEffect> = mediaController.effects

    private val conversation: StateFlow<Conversation> = repository.conversation(chat)

    private val summary: Flow<ChatSummary?> = chatsRepository.chats.map { list -> list?.firstOrNull { it.id == chat } }

    private val people: StateFlow<People> =
        combine(repository.contacts, repository.presence, repository.ownIds, chatsRepository.typists) { c, p, o, t ->
            People(c, p, o, t[chat].orEmpty())
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            People(repository.contacts.value, repository.presence.value, repository.ownIds.value, emptyMap())
        )

    /** The composer (change 018), on the main thread. */
    private val composer = ComposerController(chat, viewModelScope, clock, composerRepository)
    val composerUi: StateFlow<ComposerUi> = composer.ui
    val snackbars: SharedFlow<Int> = composer.snackbars
    val scrollToBottom: SharedFlow<Unit> = composer.scrollToBottom

    /** Files to send: picking them, and what became of them on the send preview (change 028). */
    private val attach = AttachController(chat, attaching, composer, session.map { it != null })
    val hd: StateFlow<Boolean> = attach.hd
    val camera: CameraFiles = attach.camera
    val wantsSend: Flow<Boolean> = attach.wantsSend
    private val voiceSent = Channel<UploadId>(Channel.CONFLATED)
    val sentLast: Flow<UploadId> = merge(attach.sentLast, voiceSent.receiveAsFlow())

    /** Voice notes and audio files (change 029). */
    internal val voice = ChatVoice(
        chat,
        viewModelScope,
        voiceParts,
        { connected.value },
        { (composer.ui.value.mode as? ComposerUi.Mode.Reply)?.id }
    ) { id, replyId ->
        composer.wentOut(null, replyId)
        if (conversation.value.newestTrimmed) repository.reopenNewest(chat)
        voiceSent.trySend(id)
    }

    fun sentAway(id: UploadId): Flow<Unit> = sending.away(id)

    private val notSent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Selecting messages and what is done with them (change 022). */
    private val selected = SelectionController()

    private val sending = UploadsController(chat, uploads)

    /** The banner over the chat, and the pins it goes through. */
    private val banner = PinsController()
    private val pinned: List<Pin> get() = pins.pins.value[chat].orEmpty()

    /** The message a reply from the viewer goes to once the window holds it. */
    private var replyAfterJump: String? = null
    private val effectChannel = Channel<SelectionEffect>(Channel.BUFFERED)
    val effects: Flow<SelectionEffect> = effectChannel.receiveAsFlow()
    private val refused = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** A failure to be felt, while the chat is on screen (spec 025, "A failure is felt"). */
    val failures: Flow<Unit> = merge(composer.failures.filter { session.value != null }, notSent, refused)

    /** The time the stuck rule reads; moved every 15 s while an own message is pending (spec 018). */
    private val now = MutableStateFlow(clock.millis())

    private val sends: Flow<SendState> =
        combine(composerRepository.waiting, composerRepository.blocked, summary, connected, now) {
                out,
                blocked,
                s,
                c,
                t
            ->
            SendState(
                waiting = out,
                handedAtMs = composerRepository::handedAtMs,
                startedAtMs = composerRepository.startedAtMs,
                nowMs = t,
                connected = c,
                writable = writable(s, blocked),
                editable = composer::editable
            )
        }.combine(forwards.waiting) { sends, forwarding -> sends.copy(forwarding = forwarding) }

    private val base: Flow<Base> =
        combine(conversation, summary, people, connected, jumpCount) { window, chatSummary, who, online, jumps ->
            Base(window, chatSummary, who, online, jumps)
        }

    private val marks: Flow<Marks> =
        combine(actions.stars, actions.removing, pins.pins, sending.all) { stars, removing, pinned, uploads ->
            Marks(
                stars[chat].orEmpty(),
                removing.filter { it.chat == chat }.mapTo(HashSet()) { it.id },
                pinned[chat].orEmpty(),
                uploads
            )
        }.distinctUntilChanged()

    val state: StateFlow<ConversationUiState> =
        combine(
            combine(base, sends, session, marks, banner.shown, ::build).flowOn(dispatcher),
            selected.state,
            people
        ) { shown, now, who -> shown.withSelection(now, who) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ConversationUiState())

    init {
        repository.open(chat)
        viewModelScope.launch {
            combine(summary, connected, people, conversation) { s, c, who, window -> ComposerInputs(s, c, who, window) }
                .collect { inputs ->
                    val who = inputs.people
                    val names = Names(who.contacts, who.ownIds, you, unknown)
                    composer.update(inputs.summary, inputs.connected, who.ownIds, inputs.window.messages) {
                        names.member(it.sender, it.senderName)
                    }
                }
        }
        viewModelScope.launch {
            conversation.map { window -> window.messages.any { it.fromMe && it.receipt == Receipt.Pending } }
                .distinctUntilChanged()
                .collectLatest { pending ->
                    while (pending) {
                        delay(TICK_MS)
                        now.value = clock.millis()
                    }
                }
        }
        viewModelScope.launch { conversation.collect(::onWindow) }
        viewModelScope.launch { sending.all.collect { keepSelected(conversation.value) } }
        viewModelScope.launch { attach.leftOut.collect { say(SelectionEffect.LeftOut(it)) } }
        viewModelScope.launch { attach.followPicks() }
        viewModelScope.launch {
            composer.ui.map { it.writable }.distinctUntilChanged()
                .collect { if (it != Writable.Yes) voice.recorder.onNotWritable() }
        }
        viewModelScope.launch {
            attach.followSent { if (conversation.value.newestTrimmed) repository.reopenNewest(chat) }
        }
        viewModelScope.launch { sending.notices.collect { if (session.value != null) tell(it) } }
        viewModelScope.launch {
            session.collectLatest { on -> if (on != null) sending.losses.collect { notSent.tryEmit(Unit) } }
        }
        viewModelScope.launch {
            conversation.map { it.jump }.distinctUntilChanged().collect { jump ->
                when (jump?.state) {
                    JumpState.Ready -> replyAfterJump?.takeIf { it == jump.ref.id }?.let(::replyTo)

                    JumpState.Missing -> endJump(R.string.conv_message_missing)

                    JumpState.Failed -> endJump(R.string.conv_message_not_loaded)

                    JumpState.Loading -> return@collect

                    // Left on the way: so is the reply.
                    null -> Unit
                }
                replyAfterJump = null
            }
        }
        viewModelScope.launch {
            combine(replies.asked, session, conversation) { ref, on, window ->
                ref != null && on != null &&
                    window.loaded
            }
                .distinctUntilChanged()
                .collect { if (it) replies.take(chat)?.let { ref -> replyFromViewer(ref) } }
        }
        viewModelScope.launch {
            combine(voiceParts.requests.asked, conversation) { ref, window -> ref?.chat == chat && window.loaded }
                .distinctUntilChanged()
                .collect { if (it) voiceParts.requests.take(chat)?.let(::openAt) }
        }
        viewModelScope.launch {
            actions.outcomes.collect { if (it.chat == chat && session.value != null) tell(it.failure.words()) }
        }
        viewModelScope.launch {
            pins.outcomes.collect {
                if (it.chat == chat &&
                    session.value != null
                ) {
                    tell(it.words())
                }
            }
        }
        viewModelScope.launch {
            pins.pins.map { it[chat].isNullOrEmpty() }.distinctUntilChanged().collect { none ->
                if (none && selected.state.value.panel == Panel.Pins) selected.closePanel()
            }
        }
        viewModelScope.launch { session.collect { if (it != null) pins.refresh(chat) } }
        viewModelScope.launch { forwards.started.collect { if (it == chat) selected.clear() } }
        viewModelScope.launch {
            // One that ended under the picker or the viewer is told once this chat is on screen again.
            combine(forwards.outcomes, session) { _, on -> on != null }.collect { on ->
                if (on) forwards.take(chat)?.let { say(SelectionEffect.Forwarded(it.failed)) }
            }
        }
        viewModelScope.launch {
            val failed = FailedSends()
            session.collectLatest { on ->
                if (on == null) return@collectLatest
                combine(conversation, sends) { window, sends -> window to sends }.collect { (window, sends) ->
                    if (window.loaded && failed.turned(window.messages, sends, on)) notSent.tryEmit(Unit)
                }
            }
        }
        viewModelScope.launch {
            combine(visibleOnScreen, onTop) { visible, top -> visible && top }
                .distinctUntilChanged()
                .collect { if (it) visibleChat.show(chat) else visibleChat.hide(chat) }
        }
        viewModelScope.launch {
            // While this screen or the viewer over it shows the chat (plan 019).
            combine(visibleChat.chat, connected, conversation) { shown, online, window ->
                (shown == chat && online && window.loaded) to window.latestIncomingId
            }.distinctUntilChanged().collect { (active, _) -> if (active) repository.markRead(chat) }
        }
    }

    /** Pages back to the first unread message, decides where the list opens, and asks once for an empty chat. */
    // The opening rules of spec 016, in their order; each condition is one of them.
    @Suppress("CyclomaticComplexMethod")
    private fun onWindow(window: Conversation) {
        if (!window.loaded) return
        keepSelected(window)
        countArrival(window.latestIncomingId)
        if (dividerId == null && unread > 0) dividerId = ConversationStore.unreadStart(window.messages, unread)
        val oldest = window.messages.firstOrNull()?.id
        val pending = askedBefore != null && askedBefore == oldest
        val searching = unread > 0 && dividerId == null && !window.archiveComplete && oldest != null
        if (searching && !pending && olderPagesAsked < OPENING_OLDER_PAGES) {
            olderPagesAsked++
            askedBefore = oldest
            repository.loadOlder(chat)
            return
        }
        if (openAt == null && !(searching && pending)) {
            openAt = dividerId?.let { OpenAt.Divider(it) } ?: OpenAt.Newest
        }
        if (!askedEmpty && window.messages.isEmpty() && window.archiveComplete) {
            askedEmpty = true
            repository.askPhone(chat)
        }
    }

    /** To a message asked for from outside. An own note that is not sent yet is no message: the chat is enough. */
    private fun openAt(ref: MessageRef) {
        // Else the list would go on to the unread divider.
        if (openAt == null) openAt = OpenAt.Newest
        if (!Playable.isUnsent(ref.id)) repository.jumpTo(ref)
    }

    private fun keepSelected(window: Conversation) {
        if (selected.state.value == Selected()) return
        val there = window.messages.filter { it.content !is MessageContent.Deleted }
        selected.keep(
            there.mapTo(HashSet()) { it.id } + sending.failedKeys,
            there.filter { it.reactions.isNotEmpty() }.mapTo(HashSet()) { it.id }
        )
    }

    private fun countArrival(latest: String?) {
        if (latest == null || latest == countedLatest) return
        val first = countedLatest == null
        countedLatest = latest
        if (!first && scrolledAway.value) jumpCount.value += 1
    }

    // Combines the screen's inputs into one state; each rule is one branch.
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun build(
        base: Base,
        sends: SendState,
        session: Session?,
        marks: Marks,
        shownPin: String?
    ): ConversationUiState {
        val window = base.window
        val chatSummary = base.summary
        val who = base.people
        val online = base.online
        val jumps = base.jumps
        val names = Names(who.contacts, who.ownIds, you, unknown)
        val group = chatSummary?.kind == ChatKind.Group
        val self = chat.value in who.ownIds
        val presence = who.presence[chat.value]
        val typists = who.typists.filterKeys { it !in who.ownIds }
        val typist = if (group && online) typists.keys.firstOrNull()?.let { it to names.member(it) } else null
        val zone: ZoneId = zones.zone()
        val items = items(
            conversation = window,
            dividerId = dividerId,
            unreadCount = unread,
            group = group,
            typist = typist,
            names = names,
            zone = zone,
            spans = { message -> texts.of(message, names) },
            captionSpans = { message, caption -> texts.ofCaption(message, caption, names) },
            sends = sends,
            marks = marks
        )
        return ConversationUiState(
            title = chatSummary?.name.orEmpty(),
            avatarId = chat.value,
            group = group,
            online = !self && online && presence?.online == true && !group,
            status = statusLine(chatSummary, chat.value, who, online, names),
            items = items,
            openAt = openAt,
            jumpCount = jumps,
            loaded = window.loaded,
            session = session,
            jump = window.jump,
            newestTrimmed = window.newestTrimmed,
            banner = banner(marks.pins, shownPin, names)
        )
    }

    private fun ConversationUiState.withSelection(now: Selected, who: People): ConversationUiState {
        if (now.ids.isEmpty() && now.panel == null) return this
        val bubbles = items.filterIsInstance<ConvItem.Bubble>()
        val chosen = bubbles.filter { it.message.id in now.ids && it.selectable }
        val rules = ChatRules(
            writable = chosen.firstOrNull()?.writableChat ?: true,
            mayPin = chatsRepository.chats.value?.firstOrNull { it.id == chat }?.mayPin ?: true,
            pinned = pinned.mapTo(HashSet()) { it.id }
        )
        val lost = items.filterIsInstance<ConvItem.Upload>().filter { it.pickId in now.ids }
        val shown = selectionUi(chosen, rules, connected.value, lost) {
            it.editable && composer.editable(it.message)
        }
        // The question about a pin goes when the chat stops taking pins.
        val open = now.panel.takeIf { it != Panel.PinTime || shown?.actions.orEmpty().contains(SelectionAction.Pin) }
        return copy(selection = shown, panel = panel(open, bubbles, chosen, lost.size, who))
    }

    /** What is open over the chat, as long as what it is about is there. */
    private fun panel(
        open: Panel?,
        bubbles: List<ConvItem.Bubble>,
        chosen: List<ConvItem.Bubble>,
        uploads: Int,
        who: People
    ): PanelUi? = when (open) {
        null -> null

        is Panel.Reactions ->
            bubbles.firstOrNull { it.message.id == open.id }?.message
                ?.takeIf { it.reactions.isNotEmpty() && it.content !is MessageContent.Deleted }
                ?.let { PanelUi.Reactions(reactors(it.reactions, names(who))) }

        Panel.SelectText -> chosen.singleOrNull()?.let { one ->
            PanelUi.SelectText(one.spans.ifEmpty { one.captionSpans })
        }

        Panel.Delete ->
            PanelUi.Delete(chosen.size + uploads, uploads == 0 && chosen.canGoForEveryone())
                .takeIf { it.count > 0 }

        Panel.PinTime -> PanelUi.PinTime.takeIf { chosen.isNotEmpty() }

        Panel.Pins -> PanelUi.Pins(pinRows(pinned, names(who))).takeIf { it.rows.isNotEmpty() }
    }

    private fun names(who: People, own: String = you) = Names(who.contacts, who.ownIds, own, unknown)

    private fun List<ConvItem.Bubble>.canGoForEveryone(): Boolean = forEveryone(
        map { Deletable(it.message.fromMe, it.message.settled, it.message.timeMs) },
        if (all { it.writableChat }) Writable.Yes else Writable.Left,
        clock.millis()
    )

    /** The screen is resumed, focused and unlocked. */
    fun visible(on: Boolean) {
        visibleOnScreen.value = on
    }

    /** This conversation is the shell's top entry. */
    fun onTop(on: Boolean) {
        onTop.value = on
        // What lies over the chat hides the panel: the microphone does not go on behind it.
        if (!on) voice.recorder.pause()
        updateSession()
    }

    /** The screen is resumed and unlocked; a menu over it may have the focus. */
    fun onScreen(on: Boolean) {
        onScreen = on
        updateSession()
    }

    private fun updateSession() {
        val shown = onScreen && onTop.value
        if (shown == (session.value != null)) return
        session.value = if (shown) Session(++sessions, clock.millis() / SECOND_MS * SECOND_MS) else null
    }

    fun onTopReached() {
        val window = conversation.value
        if (!window.loaded) return
        // One more page would let the newest messages go, and what is selected among them (plan 022).
        val full = window.messages.size + ConversationStore.PAGE > ConversationStore.WINDOW_CAP
        if (full && selected.state.value.ids.isNotEmpty()) return
        if (!window.archiveComplete) {
            repository.loadOlder(chat)
        } else if (historyRow(window) == null) {
            repository.askPhone(chat)
        }
    }

    fun onTryAgain() = repository.askPhone(chat)

    fun onScrolledAway() {
        scrolledAway.value = true
    }

    fun onAtBottom() {
        scrolledAway.value = false
        jumpCount.value = 0
    }

    /** The jump button: a window whose newest end was trimmed reads its newest page again. */
    fun onJump() {
        if (conversation.value.newestTrimmed) repository.reopenNewest(chat)
    }

    fun onValueChange(value: TextFieldValue) = composer.onValueChange(value)

    /** After a jump far back the window ends before the newest message: it is read again, so what is sent shows. */
    fun onSend(): Boolean? {
        if (conversation.value.newestTrimmed) repository.reopenNewest(chat)
        return composer.send()
    }

    fun onReply(message: ChatMessage) = composer.reply(message)

    fun onSave(): Boolean? = composer.save()

    fun onCancel() = composer.cancel()

    fun onClosePreview() = composer.closePreview()

    /** Sends a failed text again, as a new message with its quote and without a card (spec 018, "Retry"). */
    fun onRetry(message: ChatMessage) = composer.retry(message)

    /** The composer's field took the focus. */
    fun onFocusTaken() = composer.focusTaken()

    // Message actions (change 022).

    private val present: Set<String>
        get() = state.value.items.mapNotNullTo(HashSet()) { it.pickId }

    /** The selected messages, in the chat's order. */
    private val chosen: List<ConvItem.Bubble>
        get() {
            val ids = state.value.selection?.ids.orEmpty()
            return state.value.items.filterIsInstance<ConvItem.Bubble>().filter { it.message.id in ids }.asReversed()
        }

    fun onAttach(page: AttachPage?) = composer.attach(page)

    fun onHd(on: Boolean) = attach.setHd(on)

    /** The sheet it was opened from would hide the words. */
    fun onAttachProblem(words: Int) {
        composer.attach(null)
        tell(words)
    }

    fun onPicked(sources: List<String>, origin: SendOrigin) = attach.picked(sources, origin)

    fun onPicture(uri: String, done: () -> Unit) = attach.picked(listOf(uri), SendOrigin.Pasted, done)

    fun onCancelUpload(id: UploadId) = sending.cancel(id)

    fun onRetryUpload(id: UploadId) = sending.retry(id)

    fun onSelectUpload(item: ConvItem.Upload) {
        item.pickId?.let(::onToggle)
    }

    /** Selects a message or takes it out; false when it would be the 101st. */
    fun onToggle(id: String): Boolean = selected.toggle(id, present).also { if (!it) tell(R.string.conv_select_most) }

    /** Not while there is a recording: the selection would hide its panel. */
    fun onSelect(message: ChatMessage) {
        if (!voice.recorder.active) onToggle(message.id)
    }

    fun onDelete(message: ChatMessage) {
        if (voice.recorder.active) return
        selected.clear()
        onToggle(message.id)
        whileDeletable(listOf(message)) { selected.open(Panel.Delete) }
    }

    /** TalkBack's Forward, without a selection. */
    fun onForward(message: ChatMessage) = whileConnected { openForward(listOf(message)) }

    private fun openForward(messages: List<ChatMessage>) {
        val request = ForwardRequest(chat, messages.map { it.id }, messages.any { !it.fromMe || it.forwarded })
        effectChannel.trySend(SelectionEffect.OpenForward(request))
    }

    fun onEndSelection() = selected.clear()

    fun onClosePanel() = selected.closePanel()

    fun onReactionsTap(message: ChatMessage) = selected.open(Panel.Reactions(message.id))

    fun onQuoteTap(message: ChatMessage) {
        message.quote?.let { repository.jumpTo(MessageRef(chat, it.id)) }
    }

    /** The screen went to the message. */
    fun onJumped() = repository.clearJump(chat)

    // One branch for each button.
    @Suppress("CyclomaticComplexMethod")
    fun onAction(action: SelectionAction) {
        val messages = chosen.map { it.message }
        // The one thing that can also be done with uploads.
        if (action == SelectionAction.Delete) return whileDeletable(messages) { selected.open(Panel.Delete) }
        val one = messages.firstOrNull() ?: return
        when (action) {
            SelectionAction.Reply -> {
                selected.clear()
                composer.replyInstead(one)
            }

            SelectionAction.Edit -> {
                selected.clear()
                composer.edit(one)
            }

            SelectionAction.Copy -> copy(messages)

            // The selection stays until something is sent: the way back from the picker comes to it.
            SelectionAction.Forward -> whileConnected { openForward(messages) }

            SelectionAction.Pin -> whileConnected {
                if (pinned.size >= MOST_PINS) tell(R.string.conv_pin_full) else selected.open(Panel.PinTime)
            }

            SelectionAction.Unpin -> whileConnected {
                pins.unpin(MessageRef(chat, one.id))
                selected.clear()
            }

            SelectionAction.Info -> {
                selected.clear()
                effectChannel.trySend(SelectionEffect.OpenInfo(MessageRef(chat, one.id)))
            }

            SelectionAction.Star, SelectionAction.Unstar -> whileConnected {
                actions.star(chat, messages.map { it.id }, on = action == SelectionAction.Star)
                selected.clear()
            }

            SelectionAction.Delete -> Unit

            SelectionAction.Save, SelectionAction.Share -> {
                selected.clear()
                viewModelScope.launch { keeper.act(action, one)?.let(::say) }
            }

            SelectionAction.SelectText -> selected.open(Panel.SelectText)
        }
    }

    /** A quick reaction: the owner's own again takes it back. */
    fun onReact(emoji: String) = whileConnected {
        val message = chosen.singleOrNull()?.message ?: return@whileConnected
        val current = message.reactions.firstOrNull { it.fromMe }?.emoji
        val same = current != null && sameEmoji(current, emoji)
        actions.react(MessageRef(chat, message.id), if (same) null else emoji)
        selected.clear()
    }

    /** The owner's row in the sheet of who reacted. */
    fun onRemoveReaction() = whileConnected {
        val open = selected.state.value.panel as? Panel.Reactions ?: return@whileConnected
        actions.react(MessageRef(chat, open.id), null)
        selected.closePanel()
    }

    /** What surely failed goes from this phone alone; anything else may be at WhatsApp, and goes through it. */
    fun onDeleteForMe() {
        val messages = chosen.map { it.message }
        whileDeletable(messages) {
            val (failed, others) = messages.partition { it.receipt == Receipt.Failed }
            if (failed.isNotEmpty()) actions.deleteHere(chat, failed.map { it.id })
            if (others.isNotEmpty()) actions.deleteForMe(chat, others.map { it.id })
            sending.delete(state.value.selection?.ids.orEmpty())
            selected.clear()
        }
    }

    private fun whileDeletable(messages: List<ChatMessage>, act: () -> Unit) {
        // None at all are uploads alone, which are only here.
        val here = messages.all { it.receipt == Receipt.Failed }
        if (here) act() else whileConnected(act)
    }

    // Pinned messages.

    /** A tap on the banner goes to the message it shows, and then it shows the next. */
    fun onBanner() {
        banner.step(pinned)?.let { repository.jumpTo(MessageRef(chat, it)) }
    }

    fun onPins() = selected.open(Panel.Pins)

    fun onPickPin(id: String) {
        selected.closePanel()
        banner.show(id)
        repository.jumpTo(MessageRef(chat, id))
    }

    fun onPin(lasts: PinFor) = whileConnected {
        val message = chosen.singleOrNull()?.message ?: return@whileConnected
        // Others can pin while the question stands there.
        if (pinned.size >= MOST_PINS) tell(R.string.conv_pin_full) else pins.pin(MessageRef(chat, message.id), lasts)
        selected.clear()
    }

    /** The two days may have passed while the question stood there. */
    fun onDeleteForEveryone() = whileConnected {
        val bubbles = chosen
        if (bubbles.canGoForEveryone()) {
            actions.revoke(chat, bubbles.map { it.message.id })
        } else {
            tell(R.string.conv_delete_everyone_late)
        }
        selected.clear()
    }

    private fun copy(messages: List<ChatMessage>) {
        val own = repository.ownName.value ?: you
        val who = names(people.value, own)
        val text =
            messages.singleOrNull()?.let { copiedWords(it, who) } ?: copiedLines(messages, who, own, zones.zone())
        when (clipboard.copy(text)) {
            CopyResult.Noticed -> effectChannel.trySend(SelectionEffect.Copied)

            CopyResult.Copied -> {
                effectChannel.trySend(SelectionEffect.Copied)
                effectChannel.trySend(SelectionEffect.CopiedNotice(messages.size))
            }

            CopyResult.TooLong -> {
                tell(R.string.conv_copy_too_long)
                return
            }
        }
        selected.clear()
    }

    /** The viewer's album reaches further back than the chat's window: then the chat goes to the message first. */
    private fun replyFromViewer(ref: MessageRef) {
        selected.clear()
        if (conversation.value.messages.any { it.id == ref.id }) {
            replyTo(ref.id)
        } else {
            replyAfterJump = ref.id
            repository.jumpTo(ref)
        }
    }

    private fun replyTo(id: String) {
        val message = conversation.value.messages.firstOrNull { it.id == id } ?: return
        if (composer.ui.value.writable == Writable.Yes && message.settled) composer.replyInstead(message)
    }

    /** What needs WhatsApp's answer is not begun without a connection. */
    private fun whileConnected(act: () -> Unit) {
        if (connected.value) return act()
        // What is open over the chat would hide the words.
        selected.closePanel()
        tell(R.string.conv_away)
    }

    private fun endJump(words: Int) {
        repository.clearJump(chat)
        tell(words)
    }

    private fun tell(words: Int) = say(SelectionEffect.Failed(words))

    /** Something that did not work is felt too, once. */
    private fun say(notice: SelectionEffect.Notice) {
        effectChannel.trySend(notice)
        if (notice.unwelcome) refused.tryEmit(Unit)
    }

    private fun PinFailure.words(): Int = if (pinning) R.string.conv_pin_failed else R.string.conv_unpin_failed

    private fun ActionFailure.words(): Int = when (this) {
        ActionFailure.Star -> R.string.conv_star_failed
        ActionFailure.Unstar -> R.string.conv_unstar_failed
        ActionFailure.DeleteUnconfirmed -> R.string.conv_delete_unconfirmed
        ActionFailure.Revoke -> R.string.conv_delete_everyone_failed
        ActionFailure.React -> R.string.conv_react_failed
    }

    /** The chat is left or ZapFast goes to the background. */
    fun leaveComposer() = composer.leave()

    /** A tap on a photo, video, GIF or document (plan 019's table). */
    fun onMediaTap(message: ChatMessage) = mediaController.onTap(message)

    /** The inline video's full-screen button. */
    fun onFullScreen(id: String, positionMs: Long) = mediaController.onFullScreen(id, positionMs)

    /** A downloaded photo Coil could not draw: a tap hands it to another app. */
    fun onUndecodable(id: String) = mediaController.onUndecodable(id)

    /** The inline video stops (it scrolled away, or ZapFast went to the background). */
    fun onPausePlayback() = mediaController.pause()

    /** The bubbles on screen once scrolling stopped. */
    fun onSettled(ids: List<String>) {
        val shown = ids.toSet()
        mediaController.shown(conversation.value.messages.filter { it.id in shown })
    }

    fun onMicRefused(forGood: Boolean) = voice.recorder.onRefused(forGood)

    override fun onCleared() {
        voice.recorder.onCleared()
        composer.leave()
        forwards.drop(chat)
        visibleChat.hide(chat)
        repository.close(chat)
    }

    private companion object {
        /** The newest page and four older ones: 300 messages, the core's `PAGE` being 60 (spec 016). */
        const val OPENING_OLDER_PAGES = 4
        const val STOP_TIMEOUT_MS = 5_000L
        const val TICK_MS = 15_000L

        /** WhatsApp's times are whole seconds. */
        const val SECOND_MS = 1_000L
    }
}
