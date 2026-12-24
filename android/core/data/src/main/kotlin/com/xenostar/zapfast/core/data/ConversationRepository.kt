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

    private class Open(val store: ConversationStore, var refs: Int, var olderAskedFor: String? = null) {
        var jump: Jump? = null
        var jumpTimer: Job? = null
    }

    /** Touched only on [dispatcher]. */
    private val open = mutableMapOf<ChatId, Open>()

    /** Published windows; read from any thread. */
    private val flows = ConcurrentHashMap<ChatId, MutableStateFlow<Conversation>>()

    private val connected: Boolean
        get() = (bridge.state.value as? CoreState.Running)?.link == LinkStatus.Connected

    init {
        // Subscribed before any chat opens, in the application scope, so no page is lost (TRD §5.5). Events for
        // chats that are not open are dropped: the archive holds them, and the next open reads them.
        scope.launch(dispatcher) {
            bridge.conversation.collect { event ->
                val entry = open[event.chat] ?: return@collect
                entry.store.apply(event)
                onJumpEvent(entry, event)
                publish(event.chat, entry)
            }
        }
        scope.launch(dispatcher) {
            bridge.state
                .map { (it as? CoreState.Running)?.link == LinkStatus.Connected }
                .distinctUntilChanged()
                .collect { now -> if (now) onConnected() }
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

    @Suppress("ReturnCount")
    private fun loadOlder(chat: ChatId, entry: Open) {
        // While going to a message, its own request reads everything from there on.
        if (entry.store.isArchiveComplete || entry.jump?.state == JumpState.Loading) return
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
            bridge.send(FfiCommand.OpenChat(chat.value))
        }
    }

    override fun jumpTo(ref: MessageRef) {
        scope.launch(dispatcher) {
            val entry = open[ref.chat] ?: return@launch
            entry.jumpTimer?.cancel()
            val oldest = entry.store.oldest()
            when {
                entry.store.holds(ref.id) -> entry.jump = Jump(ref, JumpState.Ready)

                oldest == null -> entry.jump = Jump(ref, JumpState.Failed)

                else -> {
                    entry.jump = Jump(ref, JumpState.Loading)
                    bridge.send(FfiCommand.LoadUntil(ref.chat.value, ref.id, oldest.timeMs, oldest.id))
                    entry.jumpTimer = scope.launch(dispatcher) {
                        delay(JUMP_TIMEOUT_MS)
                        endJump(entry, JumpState.Failed)
                        publish(ref.chat, entry)
                    }
                }
            }
            publish(ref.chat, entry)
        }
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
     * A page without the message may answer an earlier request, so it changes nothing: only the core's word that there
     * is no such message ends the wait, or the time limit (plan 022).
     */
    private fun onJumpEvent(entry: Open, event: ConversationEvent) {
        val jump = entry.jump?.takeIf { it.state == JumpState.Loading } ?: return
        when {
            entry.store.holds(jump.ref.id) -> endJump(entry, JumpState.Ready)

            event is ConversationEvent.Unavailable ->
                endJump(entry, if (event.missing) JumpState.Missing else JumpState.Failed)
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
    }
}
