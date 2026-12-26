package com.xenostar.zapfast.feature.conversation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.writable
import com.xenostar.zapfast.core.designsystem.component.AttachPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.model.isSound
import com.xenostar.zapfast.core.model.markup.parseMarkup
import com.xenostar.zapfast.feature.conversation.ComposerUi.Mode
import com.xenostar.zapfast.feature.conversation.ComposerUi.PreviewUi
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One chat's composer (change 018, plan "ComposerController"): the field and its mode, sending, refusals, reply, edit,
 * drafts, typing and link previews. Every change runs on [scope]'s thread (the main thread in the app).
 */
// The composer's rules (spec 018) live together: each public function is one of the screen's actions.
@Suppress("TooManyFunctions")
class ComposerController(
    private val chat: ChatId,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val repository: ComposerRepository
) {
    private val state = MutableStateFlow(ComposerUi())
    val ui: StateFlow<ComposerUi> = state.asStateFlow()

    private val snackbarFlow = MutableSharedFlow<Int>(extraBufferCapacity = SIGNALS)
    private val scrollFlow = MutableSharedFlow<Unit>(extraBufferCapacity = SIGNALS)
    private val failureFlow = MutableSharedFlow<Unit>(extraBufferCapacity = SIGNALS)

    /** String ids of the snackbars to show, in order. */
    val snackbars: SharedFlow<Int> = snackbarFlow.asSharedFlow()
    val scrollToBottom: SharedFlow<Unit> = scrollFlow.asSharedFlow()

    /** A send, retry or edit was refused, other than by the answer of [send] or [save] (change 025). */
    val failures: SharedFlow<Unit> = failureFlow.asSharedFlow()

    private var summary: ChatSummary? = null
    private var connected = false
    private var ownIds: Set<String> = emptySet()
    private var window: List<ChatMessage> = emptyList()
    private var names: (ChatMessage) -> String? = { null }
    private var blocked: Set<String> = repository.blocked.value
    private var previewsDisabled = repository.previewsDisabled.value

    /** The field as it was before edit mode; it comes back when edit mode ends. */
    private var putAside: TextFieldValue? = null
    private var editTimeMs = 0L

    private var draftJob: Job? = null
    private var typingOn = false
    private var lastTypingMs = 0L
    private var typingOffJob: Job? = null

    private var previewJob: Job? = null
    private var previewTimeout: Job? = null
    private var askedUrl: String? = null
    private val dismissed = mutableSetOf<String>()

    /** The cards closed before each send, by sent text, so a handed-back text keeps them closed. */
    private val closedBeforeSend = LinkedHashMap<String, Set<String>>()

    init {
        repository.claim(chat)
        scope.coroutineContext[Job]?.invokeOnCompletion { repository.release(chat) }
        fill(repository.drafts.value[chat].orEmpty())
        scope.launch { repository.refusals.collect { if (it.chat == chat) onRefusal(it) } }
        scope.launch { repository.editFailures.collect { if (it.ref.chat == chat) onEditFailure(it) } }
        scope.launch { repository.previews.collect(::onPreview) }
        scope.launch {
            repository.previewsDisabled.collect {
                previewsDisabled = it
                if (it) removePreview()
            }
        }
        scope.launch {
            repository.blocked.collect {
                blocked = it
                refresh()
            }
        }
    }

    /** The view model's inputs, on each change. [names] gives a message's sender, null for the owner. */
    fun update(
        summary: ChatSummary?,
        connected: Boolean,
        ownIds: Set<String>,
        window: List<ChatMessage>,
        names: (ChatMessage) -> String?
    ) {
        this.summary = summary
        this.connected = connected
        this.ownIds = ownIds
        this.window = window
        this.names = names
        refresh()
    }

    /** An owner change from the field. */
    fun onValueChange(value: TextFieldValue) {
        val capped = cap(value)
        // The field also reports cursor and composition changes: only a change of text is the owner typing.
        val changed = capped.text != state.value.value.text
        state.update { it.copy(value = capped) }
        refresh()
        if (!changed || state.value.mode is Mode.Edit) return
        scheduleDraft()
        typing(capped.text)
        previewRule(capped.text)
    }

    /** True when handed over, false when refused at once, null when there was nothing to send. */
    // Each return is one of the answers.
    @Suppress("ReturnCount")
    fun send(): Boolean? {
        val now = state.value
        val text = now.value.text.trim()
        if (text.isEmpty() || now.writable != Writable.Yes || now.mode is Mode.Edit) return null
        val quoteId = (now.mode as? Mode.Reply)?.id
        val card = (now.preview as? PreviewUi.Shown)?.card
        if (!repository.send(chat, text, quoteId, card)) {
            snackbarFlow.tryEmit(R.string.conv_refused_other)
            return false
        }
        state.update { it.copy(mode = Mode.Normal) }
        removePreview()
        if (dismissed.isNotEmpty()) closedBeforeSend[text] = dismissed.toSet()
        while (closedBeforeSend.size > CLOSED_KEPT) closedBeforeSend.remove(closedBeforeSend.keys.first())
        dismissed.clear()
        askedUrl = null
        fill("")
        draftJob?.cancel()
        repository.saveDraft(chat, "")
        stopTyping()
        scrollFlow.tryEmit(Unit)
        return true
    }

    fun reply(message: ChatMessage) {
        if (state.value.mode is Mode.Edit) return
        state.update { it.copy(mode = replyTo(message), wantsFocus = true) }
    }

    /** Reply from a selection: an edit in progress is left first, as its close button does (owner, 2026-12-24). */
    fun replyInstead(message: ChatMessage) {
        if (state.value.mode is Mode.Edit) cancel()
        reply(message)
    }

    /** Opens the attach sheet, turns its page, or closes it with null. */
    fun attach(page: AttachPage?) = state.update {
        it.copy(attach = page.takeIf { _ -> it.writable == Writable.Yes && it.mode !is Mode.Edit })
    }

    /** What the first of the picked files goes out with: the text as its caption, and the reply. */
    fun forMedia(): Pair<String, DraftReply?> {
        val now = state.value
        if (now.mode is Mode.Edit) return "" to null
        val reply = (now.mode as? Mode.Reply)?.let { DraftReply(it.id, it.name, it.summary, it.media, it.seconds) }
        return now.value.text to reply
    }

    /**
     * Photos went out with [typed] as a caption, and as the reply [replyId]: neither stays here. A text that is another
     * by now stays, and so does one whose photo was taken out ([typed] null).
     */
    fun wentOut(typed: String?, replyId: String?) {
        val now = state.value
        if (replyId != null && (now.mode as? Mode.Reply)?.id == replyId) state.update { it.copy(mode = Mode.Normal) }
        if (typed == null || now.mode is Mode.Edit || now.value.text != typed) return
        removePreview()
        dismissed.clear()
        askedUrl = null
        fill("")
        draftJob?.cancel()
        repository.saveDraft(chat, "")
        stopTyping()
    }

    /** The field has the focus. */
    fun focusTaken() = state.update { it.copy(wantsFocus = false) }

    /** Whether [message] can be edited now: the owner's own accepted text, at most 15 minutes old. */
    fun editable(message: ChatMessage): Boolean = message.fromMe &&
        message.content is MessageContent.Text &&
        message.receipt in ACCEPTED &&
        clock.millis() - message.timeMs <= EDIT_WINDOW_MS

    fun edit(message: ChatMessage) {
        val content = message.content
        if (!editable(message) || content !is MessageContent.Text) {
            snackbarFlow.tryEmit(R.string.conv_edit_expired)
            failureFlow.tryEmit(Unit)
            return
        }
        // Another edit in progress is left first: the text put aside before it is the one to keep.
        if (state.value.mode is Mode.Edit) cancel()
        val aside = state.value.value
        draftJob?.cancel()
        storeDraft(aside.text)
        stopTyping()
        removePreview()
        putAside = aside
        editTimeMs = message.timeMs
        state.update { it.copy(mode = Mode.Edit(message.id, content.text), wantsFocus = true, attach = null) }
        fill(content.text)
    }

    /** True when saved or unchanged, false when it cannot be saved now, null when there was nothing to save. */
    // Each return is one of the answers.
    @Suppress("ReturnCount")
    fun save(): Boolean? {
        val mode = state.value.mode as? Mode.Edit ?: return null
        val text = state.value.value.text.trim()
        val refused = when {
            text == mode.original -> null
            text.isBlank() -> return null
            !connected -> R.string.conv_edit_offline
            clock.millis() - editTimeMs > EDIT_WINDOW_MS -> R.string.conv_edit_expired
            else -> null
        }
        if (refused != null) {
            snackbarFlow.tryEmit(refused)
            return false
        }
        if (text != mode.original) repository.edit(chat, mode.id, text)
        leaveEdit()
        return true
    }

    /** Sends a failed text again as a new message, with its quote and without a card (spec 018, "Retry"). */
    fun retry(message: ChatMessage) {
        val content = message.content as? MessageContent.Text ?: return
        if (state.value.writable != Writable.Yes) return
        if (!repository.send(chat, content.text, message.quote?.id, null)) {
            snackbarFlow.tryEmit(R.string.conv_refused_other)
            failureFlow.tryEmit(Unit)
        }
    }

    /** Closes the reply card, or leaves edit mode. */
    fun cancel() {
        when (state.value.mode) {
            is Mode.Edit -> leaveEdit()
            is Mode.Reply -> state.update { it.copy(mode = Mode.Normal) }
            Mode.Normal -> Unit
        }
    }

    fun closePreview() {
        state.value.preview?.let { dismissed += it.url }
        removePreview()
    }

    /** The chat is left or ZapFast goes to the background: the draft is stored and typing stops. */
    fun leave() {
        draftJob?.cancel()
        storeDraft((putAside ?: state.value.value).text)
        stopTyping()
        previewJob?.cancel()
    }

    private fun onRefusal(refusal: SendRefusal) {
        failureFlow.tryEmit(Unit)
        snackbarFlow.tryEmit(
            when (refusal.reason) {
                Refusal.Blocked -> R.string.conv_refused_blocked
                Refusal.QuoteUnavailable -> R.string.conv_refused_quote
                Refusal.ReadOnly, Refusal.Other -> R.string.conv_refused_other
            }
        )
        val aside = putAside
        if (aside != null) {
            val joined = joined(aside.text, refusal.text)
            putAside = TextFieldValue(joined, TextRange(joined.length))
            storeDraft(joined)
            return
        }
        closedBeforeSend.remove(refusal.text)?.let { dismissed += it }
        val text = joined(state.value.value.text, refusal.text)
        fill(text)
        val quoted = refusal.quoteId?.let { id -> window.firstOrNull { it.id == id } }
        if (quoted != null && state.value.mode == Mode.Normal) state.update { it.copy(mode = replyTo(quoted)) }
        previewRule(text)
    }

    private fun onEditFailure(failure: EditFailure) {
        failureFlow.tryEmit(Unit)
        snackbarFlow.tryEmit(if (failure.blocked) R.string.conv_refused_blocked else R.string.conv_edit_failed)
    }

    private fun onPreview(answer: PreviewAnswer) {
        val shown = state.value.preview ?: return
        if (answer.url != shown.url) return
        previewTimeout?.cancel()
        val card = answer.card
        if (card == null) {
            state.update { it.copy(preview = null) }
        } else {
            state.update { it.copy(preview = PreviewUi.Shown(card)) }
        }
    }

    private fun leaveEdit() {
        val back = putAside ?: TextFieldValue("")
        putAside = null
        state.update { it.copy(mode = Mode.Normal) }
        state.update { it.copy(value = back) }
        refresh()
    }

    /** A value the controller sets: no typing, no draft store, no preview. */
    private fun fill(text: String) {
        state.update { it.copy(value = TextFieldValue(text, TextRange(text.length))) }
        refresh()
    }

    /** Writability and the button, from the inputs; a chat that becomes unwritable loses its cards and edit mode. */
    private fun refresh() {
        val can = writable(summary, blocked)
        if (can != Writable.Yes && state.value.writable == Writable.Yes) {
            if (state.value.mode is Mode.Edit) leaveEdit()
            state.update { it.copy(mode = Mode.Normal, attach = null) }
            removePreview()
        }
        state.update { it.copy(writable = can, canSend = can == Writable.Yes && it.value.text.isNotBlank()) }
    }

    private fun scheduleDraft() {
        draftJob?.cancel()
        draftJob = scope.launch {
            delay(DRAFT_DELAY_MS)
            storeDraft(state.value.value.text)
        }
    }

    /** Stores [text] as the draft when it differs from the stored one. */
    private fun storeDraft(text: String) {
        val stored = repository.drafts.value[chat].orEmpty()
        val next = if (text.isBlank()) "" else text
        if (next != stored) repository.saveDraft(chat, next)
    }

    private fun typing(text: String) {
        if (chat.value in ownIds || !connected) return
        if (text.isBlank()) {
            stopTyping()
            return
        }
        val now = clock.millis()
        if (!typingOn || now - lastTypingMs >= TYPING_REPEAT_MS) {
            repository.composing(chat, true)
            typingOn = true
            lastTypingMs = now
        }
        typingOffJob?.cancel()
        typingOffJob = scope.launch {
            delay(TYPING_STOP_MS)
            typingOffJob = null
            stopTyping()
        }
    }

    private fun stopTyping() {
        typingOffJob?.cancel()
        typingOffJob = null
        if (typingOn) {
            typingOn = false
            repository.composing(chat, false)
        }
    }

    private fun previewRule(text: String) {
        if (previewsDisabled || state.value.mode is Mode.Edit) return
        val url = firstLink(text)
        val shown = state.value.preview
        if (shown != null && shown.url != url) removePreview()
        previewJob?.cancel()
        if (url == null) {
            askedUrl = null
            return
        }
        previewJob = scope.launch {
            delay(PREVIEW_DELAY_MS)
            if (url == askedUrl || url in dismissed) return@launch
            askedUrl = url
            repository.fetchPreview(url)
            state.update { it.copy(preview = PreviewUi.Loading(url)) }
            previewTimeout?.cancel()
            previewTimeout = scope.launch {
                delay(PREVIEW_TIMEOUT_MS)
                if (state.value.preview == PreviewUi.Loading(url)) state.update { it.copy(preview = null) }
            }
        }
    }

    private fun removePreview() {
        previewJob?.cancel()
        previewTimeout?.cancel()
        state.update { it.copy(preview = null) }
    }

    private fun replyTo(message: ChatMessage): Mode.Reply {
        val media = message.content as? MessageContent.Media
        return Mode.Reply(
            message.id,
            if (message.fromMe) null else names(message),
            summaryOf(message),
            media?.kind,
            media?.takeIf { it.kind.isSound }?.attachment?.seconds
        )
    }

    companion object {
        /** The most the field holds, in UTF-16 units (spec 018). */
        const val MAX_LENGTH = 65_536
        private const val CLOSED_KEPT = 16
        const val EDIT_WINDOW_MS = 15 * 60_000L
        const val DRAFT_DELAY_MS = 1_000L
        const val TYPING_REPEAT_MS = 10_000L
        const val TYPING_STOP_MS = 4_000L
        const val PREVIEW_DELAY_MS = 500L

        /** The core's five-second fetch timeout and a second for its answer. */
        const val PREVIEW_TIMEOUT_MS = 6_000L
        private const val SIGNALS = 8
        private val ACCEPTED = setOf(Receipt.Sent, Receipt.Delivered, Receipt.Read)

        /** [value] cut at [MAX_LENGTH], never inside a surrogate pair, its selection kept inside. */
        fun cap(value: TextFieldValue): TextFieldValue {
            if (value.text.length <= MAX_LENGTH) return value
            var end = MAX_LENGTH
            if (Character.isHighSurrogate(value.text[end - 1])) end--
            val text = value.text.substring(0, end)
            val selection =
                TextRange(value.selection.start.coerceAtMost(end), value.selection.end.coerceAtMost(end))
            return TextFieldValue(text, selection)
        }

        /** The first web link of [text], as the bubble would link it. */
        fun firstLink(text: String): String? = parseMarkup(text).firstNotNullOfOrNull { span ->
            span.link?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }

        private fun joined(before: String, text: String) = if (before.isEmpty()) text else before + "\n" + text

        /** One line for the reply card: the text, or the kind's label and caption. */
        fun summaryOf(message: ChatMessage): String = when (val content = message.content) {
            is MessageContent.Text -> content.text
            is MessageContent.Interactive -> content.text
            is MessageContent.Labelled -> content.caption?.let { "${content.label}: $it" } ?: content.label
            is MessageContent.Media -> content.caption.orEmpty()
            else -> ""
        }.lineSequence().firstOrNull().orEmpty()
    }
}
