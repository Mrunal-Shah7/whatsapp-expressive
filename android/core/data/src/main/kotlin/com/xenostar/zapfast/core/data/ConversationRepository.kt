package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Presence
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/**
 * The open chats' windows of messages, the names and presence they show, and the commands that page, ask the
 * primary phone and mark read (change 016, plan "Repository").
 */
interface ConversationRepository {
    /** The chat's window; empty and not loaded until it is opened and its newest page arrives. */
    fun conversation(chat: ChatId): StateFlow<Conversation>

    /** Opens the chat: asks for its newest page (and, on a 1:1 chat, its presence). Counted: each open has a close. */
    fun open(chat: ChatId)

    fun close(chat: ChatId)

    /** Asks the archive for the page before the window's oldest message, once per oldest message. */
    fun loadOlder(chat: ChatId)

    /** Pages the archive while it has more; otherwise asks the primary phone, or notes that it cannot (offline). */
    fun askPhone(chat: ChatId)

    fun markRead(chat: ChatId)

    /** Brings back a window whose newest end was trimmed: its newest page replaces it. */
    fun reopenNewest(chat: ChatId)

    /**
     * Goes to a message of an open chat (change 022): the window takes in the archive from it on, and
     * [Conversation.jump] says how far that is. A second call replaces the first.
     */
    fun jumpTo(ref: MessageRef)

    /** The screen went to the message, or said why it cannot. */
    fun clearJump(chat: ChatId)

    val contacts: StateFlow<Map<String, Contact>>
    val presence: StateFlow<Map<String, Presence>>
    val ownIds: StateFlow<Set<String>>

    /** The account's profile name, for copied lines (change 022); null until known. */
    val ownName: StateFlow<String?>
}

/** The one-thread dispatcher the open chats' windows live on (plan 016), a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ConversationDispatcher

// The repository's interface (open, close, page, ask, read, reopen) and the bookkeeping each needs.
@Suppress("TooManyFunctions")
@Singleton
class DefaultConversationRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher
) : ConversationRepository {
    override val contacts: StateFlow<Map<String, Contact>> = bridge.contacts
    override val presence: StateFlow<Map<String, Presence>> = bridge.presence
    override val ownIds: StateFlow<Set<String>> = bridge.ownIds
    override val ownName: StateFlow<String?> = bridge.ownName

    private class Open(val store: ConversationStore, var refs: Int, var olderAskedFor: String? = null) {
        var jump: Jump? = null
        var jumpTimer: Job? = null
    }

    /** Touched only on [dispatcher]. */
    private val open = mutableMapOf<ChatId, Open>()

    /**
     * The message of the one `LoadUntil` each chat waits on. The answer names no request, so a second one is sent only
     * after it, and it is kept when the chat closes: the answer comes all the same.
     */
    private val asked = mutableMapOf<ChatId, MessageRef>()

    /** Published windows; read from any thread. */
    private val flows = ConcurrentHashMap<ChatId, MutableStateFlow<Conversation>>()

    private val connected: Boolean
        get() = (bridge.state.value as? CoreState.Running)?.link == LinkStatus.Connected

    init {
        // Subscribed before any chat opens, in the application scope, so no page is lost (TRD §5.5). Events for
        // chats that are not open are dropped: the archive holds them, and the next open reads them.
        scope.launch(dispatcher) {
            bridge.conversation.collect { event ->
                val answered = asked[event.chat]?.takeIf { event.answers(it) }
                if (answered != null) asked -= event.chat
                val entry = open[event.chat] ?: return@collect
                if (answered == null) entry.store.apply(event) else onAnswer(entry, answered, event)
                proceed(event.chat, entry)
                publish(event.chat, entry)
            }
        }
        scope.launch(dispatcher) {
            bridge.state
                .map { (it as? CoreState.Running)?.link == LinkStatus.Connected }
                .distinctUntilChanged()
                .collect { now -> if (now) onConnected() }
        }
        scope.launch(dispatcher) {
            // A core that stopped answers nothing any more.
            bridge.state.map { it is CoreState.Running }.distinctUntilChanged().collect { if (!it) asked.clear() }
        }
    }

    override fun conversation(chat: ChatId): StateFlow<Conversation> = flow(chat).asStateFlow()

    override fun open(chat: ChatId) {
        scope.launch(dispatcher) {
            val entry = open[chat]
            if (entry != null) {
                entry.refs++
                return@launch
            }
            val created = Open(ConversationStore(), refs = 1)
            open[chat] = created
            publish(chat, created)
            bridge.send(FfiCommand.OpenChat(chat.value))
        }
    }

    override fun close(chat: ChatId) {
        scope.launch(dispatcher) {
            val entry = open[chat] ?: return@launch
            if (--entry.refs > 0) return@launch
            entry.jumpTimer?.cancel()
            open.remove(chat)
            // The flow stays, emptied: a screen still holding it sees the next open's window.
            flows[chat]?.value = Conversation()
        }
    }

    override fun loadOlder(chat: ChatId) {
        scope.launch(dispatcher) { open[chat]?.let { loadOlder(chat, it) } }
    }

    private fun loadOlder(chat: ChatId, entry: Open) {
        // While going to a message, its own requests read what it needs.
        if (entry.jump?.state != JumpState.Loading) askOlder(chat, entry)
    }

    @Suppress("ReturnCount")
    private fun askOlder(chat: ChatId, entry: Open) {
        if (entry.store.isArchiveComplete) return
        val oldest = entry.store.oldest() ?: return
        if (entry.olderAskedFor == oldest.id) return
        entry.olderAskedFor = oldest.id
        bridge.send(FfiCommand.LoadOlder(chat.value, oldest.timeMs, oldest.id))
    }

    override fun askPhone(chat: ChatId) {
        scope.launch(dispatcher) {
            val entry = open[chat] ?: return@launch
            ask(chat, entry)
        }
    }

    private fun ask(chat: ChatId, entry: Open) {
        val store = entry.store
        if (!store.isArchiveComplete && store.oldest() != null) {
            // Read what the archive holds first.
            entry.olderAskedFor = null
            loadOlder(chat, entry)
            return
        }
        val now = connected
        store.asked(now)
        if (now) bridge.send(FfiCommand.FetchOlder(chat.value))
        publish(chat, entry)
    }

    /** Asks once more for each chat whose last request went unanswered or could not be sent (spec 016). */
    private fun onConnected() {
        open.forEach { (chat, entry) ->
            val phone = entry.store.phoneState
            if (phone == PhoneHistory.Offline || phone == PhoneHistory.NoAnswer) ask(chat, entry)
        }
    }

    override fun markRead(chat: ChatId) = bridge.send(FfiCommand.MarkRead(chat.value))

    override fun reopenNewest(chat: ChatId) {
        scope.launch(dispatcher) {
            val entry = open[chat] ?: return@launch
            entry.store.awaitNewest()
            entry.olderAskedFor = null
            // The owner goes to the newest messages instead.
            entry.jumpTimer?.cancel()
            entry.jump = null
            publish(chat, entry)
            bridge.send(FfiCommand.OpenChat(chat.value))
        }
    }

    override fun jumpTo(ref: MessageRef) {
        scope.launch(dispatcher) {
            val entry = open[ref.chat] ?: return@launch
            entry.jumpTimer?.cancel()
            entry.jump = Jump(ref, JumpState.Loading)
            entry.jumpTimer = scope.launch(dispatcher) {
                delay(JUMP_TIMEOUT_MS)
                endJump(entry, if (entry.store.holds(ref.id)) JumpState.Ready else JumpState.Failed)
                publish(ref.chat, entry)
            }
            proceed(ref.chat, entry)
            publish(ref.chat, entry)
        }
    }

    /** Takes a running jump as far as it goes now: to its end, or to asking the archive once nothing else is asked. */
    // The returns are what it has to wait for, in order.
    @Suppress("ReturnCount")
    private fun proceed(chat: ChatId, entry: Open) {
        val jump = entry.jump?.takeIf { it.state == JumpState.Loading } ?: return
        // The window there now goes when the newest page comes.
        if (entry.store.isAwaitingNewest) return
        if (entry.store.holds(jump.ref.id)) {
            // The archive answers from the message on: without some above it, it could not come to the middle.
            val room = entry.store.isArchiveComplete || entry.store.above(jump.ref.id) >= ROOM_ABOVE
            return if (room) endJump(entry, JumpState.Ready) else askOlder(chat, entry)
        }
        if (chat in asked) return
        val oldest = entry.store.oldest() ?: return endJump(entry, JumpState.Missing)
        asked[chat] = jump.ref
        bridge.send(FfiCommand.LoadUntil(chat.value, jump.ref.id, oldest.timeMs, oldest.id))
    }

    override fun clearJump(chat: ChatId) {
        scope.launch(dispatcher) {
            val entry = open[chat] ?: return@launch
            entry.jumpTimer?.cancel()
            entry.jump = null
            publish(chat, entry)
        }
    }

    /**
     * Whether this is the answer to going to [ref]: the core's word that there is none, or a page that starts with the
     * messages of its second. A page of older messages asked for before is neither.
     */
    private fun ConversationEvent.answers(ref: MessageRef): Boolean = when (this) {
        is ConversationEvent.Unavailable -> true

        is ConversationEvent.Page -> {
            val target = messages.firstOrNull { it.id == ref.id }
            older && target != null && target.timeMs == messages.first().timeMs
        }

        else -> false
    }

    /** The answer for a message the owner no longer goes to is dropped: it would move the window under them. */
    private fun onAnswer(entry: Open, ref: MessageRef, event: ConversationEvent) {
        if (entry.jump != Jump(ref, JumpState.Loading) || entry.store.isAwaitingNewest) return
        if (event is ConversationEvent.Unavailable) {
            endJump(entry, if (event.missing) JumpState.Missing else JumpState.Failed)
        } else {
            entry.store.apply(event)
        }
    }

    private fun endJump(entry: Open, state: JumpState) {
        entry.jump = entry.jump?.copy(state = state)
        entry.olderAskedFor = null
        entry.jumpTimer?.cancel()
    }

    private fun flow(chat: ChatId) = flows.getOrPut(chat) { MutableStateFlow(Conversation()) }

    private fun publish(chat: ChatId, entry: Open) {
        flow(chat).value = entry.store.snapshot().copy(jump = entry.jump)
    }

    private companion object {
        const val JUMP_TIMEOUT_MS = 10_000L

        /** More messages than half a screen shows. */
        const val ROOM_ABOVE = 20
    }
}
