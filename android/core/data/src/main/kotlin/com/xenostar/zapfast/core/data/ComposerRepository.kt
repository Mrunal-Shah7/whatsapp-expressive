package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.bridge.toFfi
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.SendRefusal
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/**
 * What the composer sends and hears (change 018, plan "core:data"): texts, edits, typing, link cards and drafts; the
 * texts the core hands back; the messages still waiting for the connection.
 */
interface ComposerRepository {
    /** Sends a text; false, and nothing sent, when the core is not running. */
    fun send(chat: ChatId, text: String, quoteId: String?, card: LinkCard?): Boolean

    fun edit(chat: ChatId, id: String, text: String)

    /** Tells the chat the owner is typing ([on]) or has stopped. */
    fun composing(chat: ChatId, on: Boolean)

    /** Asks for a link's card; the answer comes on [previews]. */
    fun fetchPreview(url: String)

    /** Stores a chat's draft; blank text removes it. Shown in [drafts] at once. */
    fun saveDraft(chat: ChatId, text: String)

    /** Stored drafts by chat, with the ones saved here and not yet confirmed by the core. */
    val drafts: StateFlow<Map<ChatId, String>>

    /** Marks [chat] as on screen: its refusals come on [refusals] instead of going into its draft. */
    fun claim(chat: ChatId)

    fun release(chat: ChatId)

    /** Refusals for a claimed chat. A refusal for any other chat is added to that chat's draft. */
    val refusals: SharedFlow<SendRefusal>

    /** The own messages waiting for the connection; null until the core first reports them. */
    val waiting: StateFlow<Set<MessageRef>?>
    val previews: SharedFlow<PreviewAnswer>
    val previewsDisabled: StateFlow<Boolean>
    val editFailures: SharedFlow<EditFailure>
    val blocked: StateFlow<Set<String>>

    /** When [ref] left [waiting] (handed to WhatsApp), in epoch milliseconds; null if it has not, here. */
    fun handedAtMs(ref: MessageRef): Long?

    /** When this repository was made: the app's start, for the stuck rule. */
    val startedAtMs: Long
}

@Singleton
class DefaultComposerRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val clock: Clock
) : ComposerRepository {
    override val startedAtMs: Long = clock.millis()
    override val waiting: StateFlow<Set<MessageRef>?> = bridge.waiting
    override val previews: SharedFlow<PreviewAnswer> = bridge.previews
    override val previewsDisabled: StateFlow<Boolean> = bridge.previewsDisabled
    override val editFailures: SharedFlow<EditFailure> = bridge.editFailures
    override val blocked: StateFlow<Set<String>> = bridge.blocked

    /** Drafts saved here and not yet confirmed by the core; an empty text is a removal. */
    private val overlay = MutableStateFlow<Map<ChatId, String>>(emptyMap())
    private val claimed = ConcurrentHashMap.newKeySet<ChatId>()
    private val handed = ConcurrentHashMap<MessageRef, Long>()
    private val claimedRefusals = MutableSharedFlow<SendRefusal>(extraBufferCapacity = REFUSAL_BUFFER)
    override val refusals: SharedFlow<SendRefusal> = claimedRefusals.asSharedFlow()

    override val drafts: StateFlow<Map<ChatId, String>> =
        combine(bridge.drafts, overlay) { stored, local -> merged(stored, local) }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    init {
        scope.launch { bridge.drafts.collect { stored -> overlay.update { local -> unconfirmed(stored, local) } } }
        scope.launch {
            bridge.conversation.collect { event ->
                if (event is ConversationEvent.Cleared) overlay.update { it - event.chat }
            }
        }
        scope.launch {
            var known: Set<ChatId> = emptySet()
            bridge.chats.collect { chats ->
                val now = chats?.keys.orEmpty()
                val removed = known - now
                if (chats != null && removed.isNotEmpty()) overlay.update { it - removed }
                if (chats != null) known = now
            }
        }
        scope.launch {
            bridge.state.collect { state ->
                val unlinked = state is CoreState.Running &&
                    (state.link is LinkStatus.Unlinked || state.link == LinkStatus.LoggedOut)
                if (state == CoreState.Stopped || unlinked) overlay.value = emptyMap()
            }
        }
        scope.launch {
            var before: Set<MessageRef> = emptySet()
            bridge.waiting.collect { now ->
                val current = now.orEmpty()
                (before - current).forEach { handed[it] = clock.millis() }
                current.forEach { handed.remove(it) }
                before = current
            }
        }
        scope.launch { bridge.refusals.collect(::onRefusal) }
    }

    override fun send(chat: ChatId, text: String, quoteId: String?, card: LinkCard?): Boolean {
        if (bridge.state.value !is CoreState.Running) return false
        bridge.send(FfiCommand.SendText(chat.value, text, quoteId, card?.toFfi()))
        return true
    }

    override fun edit(chat: ChatId, id: String, text: String) = bridge.send(FfiCommand.EditText(chat.value, id, text))

    override fun composing(chat: ChatId, on: Boolean) = bridge.send(FfiCommand.Composing(chat.value, on))

    override fun fetchPreview(url: String) = bridge.send(FfiCommand.FetchLinkPreview(url))

    override fun saveDraft(chat: ChatId, text: String) {
        val stored = if (text.isBlank()) "" else text
        overlay.update { it + (chat to stored) }
        bridge.send(FfiCommand.SaveDraft(chat.value, stored))
    }

    override fun claim(chat: ChatId) {
        claimed += chat
    }

    override fun release(chat: ChatId) {
        claimed -= chat
    }

    override fun handedAtMs(ref: MessageRef): Long? = handed[ref]

    private suspend fun onRefusal(refusal: SendRefusal) {
        if (refusal.chat in claimed) {
            claimedRefusals.emit(refusal)
            return
        }
        val draft = drafts.value[refusal.chat].orEmpty()
        saveDraft(refusal.chat, if (draft.isEmpty()) refusal.text else draft + "\n" + refusal.text)
    }

    private companion object {
        const val REFUSAL_BUFFER = 16

        fun merged(stored: Map<ChatId, String>, local: Map<ChatId, String>): Map<ChatId, String> {
            val all = stored + local
            return all.filterValues { it.isNotEmpty() }
        }

        /** The overlay entries the core does not agree with yet. */
        fun unconfirmed(stored: Map<ChatId, String>, local: Map<ChatId, String>): Map<ChatId, String> =
            local.filter { (chat, text) -> stored[chat].orEmpty() != text }
    }
}
