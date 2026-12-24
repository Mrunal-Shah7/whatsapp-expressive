package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Receipt
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/** How a forward from [from] ended: how many of its messages did not reach every chosen chat. */
data class ForwardOutcome(val from: ChatId, val failed: Int) {
    override fun toString(): String = "ForwardOutcome(failed=$failed)"
}

/** Forwarding messages (change 022, plan "Forwarding"). It lives for the app, so a forward outlives its screen. */
interface ForwardRepository {
    /** The copies on their way: neither sent nor failed yet. */
    val waiting: StateFlow<Set<MessageRef>>

    /** The chat forwarded from, as a forward starts; not replayed. */
    val started: SharedFlow<ChatId>

    /** How forwards ended, kept until [take] or [drop]. */
    val outcomes: StateFlow<List<ForwardOutcome>>

    /** How many chats these messages may go to. */
    suspend fun limit(from: ChatId, ids: List<String>): Int

    /** Forwards [ids], oldest first, to each of [to]. The caller offers it only while connected. */
    fun forward(from: ChatId, ids: List<String>, to: List<ChatId>)

    /** How the forwards from [chat] ended, together; null when there is nothing to tell. */
    fun take(chat: ChatId): ForwardOutcome?

    /** [chat] was closed: nothing is told of its forwards any more, of those still on their way either. */
    fun drop(chat: ChatId)
}

@Singleton
class DefaultForwardRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher
) : ForwardRepository {
    /** One forward: the chats the core has not answered for, the copies on their way, and what failed. */
    private class Batch(val from: ChatId, ids: List<String>, to: List<ChatId>) {
        val sources = ids.toSet()
        val unanswered = to.toMutableSet()
        val copies = mutableMapOf<MessageRef, String>()
        val failed = mutableSetOf<String>()
        var silent = false
        val finished: Boolean get() = unanswered.isEmpty() && copies.isEmpty()
    }

    // Touched only on [dispatcher].
    private val batches = mutableListOf<Batch>()

    private val mutableWaiting = MutableStateFlow<Set<MessageRef>>(emptySet())
    private val mutableStarted = MutableSharedFlow<ChatId>(extraBufferCapacity = STARTED_BUFFER)
    private val mutableOutcomes = MutableStateFlow<List<ForwardOutcome>>(emptyList())
    override val waiting: StateFlow<Set<MessageRef>> = mutableWaiting.asStateFlow()
    override val started: SharedFlow<ChatId> = mutableStarted.asSharedFlow()
    override val outcomes: StateFlow<List<ForwardOutcome>> = mutableOutcomes.asStateFlow()

    init {
        scope.launch(dispatcher) { bridge.conversation.collect(::onConversation) }
        scope.launch(dispatcher) {
            // A chat that was deleted takes its copies with it, and nothing else says so.
            bridge.chats.collect { chats -> if (chats != null) finish { it.chat !in chats } }
        }
        scope.launch(dispatcher) {
            bridge.state.collect { state -> if (state.accountGone()) clear() }
        }
    }

    override suspend fun limit(from: ChatId, ids: List<String>): Int = bridge.forwardLimits
        .onSubscription { bridge.send(FfiCommand.ForwardLimit(from.value, ids)) }
        .first { it.from == from && it.ids == ids }
        .limit

    override fun forward(from: ChatId, ids: List<String>, to: List<ChatId>) {
        if (ids.isEmpty() || to.isEmpty()) return
        mutableStarted.tryEmit(from)
        scope.launch(dispatcher) {
            batches += Batch(from, ids, to)
            bridge.send(FfiCommand.Forward(from.value, ids, to.map { it.value }))
        }
    }

    override fun take(chat: ChatId): ForwardOutcome? {
        var taken = emptyList<ForwardOutcome>()
        mutableOutcomes.update { all ->
            taken = all.filter { it.from == chat }
            all - taken.toSet()
        }
        return if (taken.isEmpty()) null else ForwardOutcome(chat, taken.sumOf { it.failed })
    }

    override fun drop(chat: ChatId) {
        take(chat)
        scope.launch(dispatcher) { batches.filter { it.from == chat }.forEach { it.silent = true } }
    }

    private fun onConversation(event: ConversationEvent) {
        when (event) {
            is ConversationEvent.Forwarded -> onForwarded(event)

            is ConversationEvent.Updated -> {
                val ref = MessageRef(event.chat, event.message.id)
                when (event.message.receipt) {
                    Receipt.Failed -> finish(failed = true) { it == ref }
                    Receipt.Sent, Receipt.Delivered, Receipt.Read -> finish { it == ref }
                    Receipt.Pending, Receipt.None -> Unit
                }
            }

            is ConversationEvent.Removed -> finish { it == MessageRef(event.chat, event.id) }

            // The copies are the chat's newest messages: a clearing that comes now takes them too.
            is ConversationEvent.Cleared -> finish { it.chat == event.chat }

            is ConversationEvent.Page, is ConversationEvent.Older, is ConversationEvent.FileSaved,
            is ConversationEvent.Unavailable -> Unit
        }
    }

    /** The core answers forwards in order, once for each chat: this is the oldest one's that still waits for it. */
    private fun onForwarded(event: ConversationEvent.Forwarded) {
        val sources = event.copies.mapTo(HashSet()) { it.source }
        val batch = batches.firstOrNull { it.from == event.chat && it.sources == sources && event.to in it.unanswered }
            ?: return
        batch.unanswered -= event.to
        event.copies.forEach { copy ->
            val id = copy.copy
            if (id == null) batch.failed += copy.source else batch.copies[MessageRef(event.to, id)] = copy.source
        }
        settle()
    }

    /** The copies that match are on their way no more. */
    private fun finish(failed: Boolean = false, which: (MessageRef) -> Boolean) {
        var changed = false
        batches.forEach { batch ->
            batch.copies.keys.filter(which).forEach { ref ->
                val source = batch.copies.remove(ref) ?: return@forEach
                if (failed) batch.failed += source
                changed = true
            }
        }
        if (changed) settle()
    }

    private fun settle() {
        val (over, running) = batches.partition { it.finished }
        batches.clear()
        batches += running
        mutableWaiting.value = running.flatMapTo(HashSet()) { it.copies.keys }
        val told = over.filterNot { it.silent }.map { ForwardOutcome(it.from, it.failed.size) }
        if (told.isNotEmpty()) mutableOutcomes.update { it + told }
    }

    private fun clear() {
        batches.clear()
        mutableWaiting.value = emptySet()
        mutableOutcomes.value = emptyList()
    }

    private companion object {
        const val STARTED_BUFFER = 8
    }
}
