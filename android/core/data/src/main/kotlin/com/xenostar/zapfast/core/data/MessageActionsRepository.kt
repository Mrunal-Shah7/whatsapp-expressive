package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.StarEvent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/** What did not work, of what the owner did to messages (change 022). */
enum class ActionFailure {
    Star,
    Unstar,

    /** WhatsApp has not confirmed a delete for me; the core tries again after reconnecting. */
    DeleteUnconfirmed,

    /** WhatsApp refused a delete for everyone. */
    Revoke,

    /** A reaction did not reach WhatsApp; the message shows the earlier one again. */
    React
}

/** One failure in [chat], however many messages it was about. */
data class ActionOutcome(val chat: ChatId, val failure: ActionFailure) {
    override fun toString(): String = "ActionOutcome(failure=$failure)"
}

/**
 * What the owner does to messages (change 022, plan "Actions"): reactions, stars and deletes. It lives for the app, so
 * an action outlives its screen. The caller offers them only while connected.
 */
interface MessageActionsRepository {
    /** The starred messages of each chat opened so far, as the owner should see them: a star shows at once. */
    val stars: StateFlow<Map<ChatId, Set<String>>>

    /** Messages deleted for me that WhatsApp has not confirmed yet. */
    val removing: StateFlow<Set<MessageRef>>

    /** Failures, one for each call at most; not replayed. */
    val outcomes: SharedFlow<ActionOutcome>

    /** Reacts with [emoji], in place of an earlier reaction; null takes it back. */
    fun react(ref: MessageRef, emoji: String?)

    fun star(chat: ChatId, ids: Collection<String>, on: Boolean)

    fun deleteForMe(chat: ChatId, ids: Collection<String>)

    /** Deletes the owner's own messages for everyone. */
    fun revoke(chat: ChatId, ids: Collection<String>)

    /** Removes own messages that failed to send from this phone alone; it needs no connection. */
    fun deleteHere(chat: ChatId, ids: Collection<String>)
}

// One function for each action and each kind of event that settles it.
@Suppress("TooManyFunctions")
@Singleton
class DefaultMessageActionsRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher
) : MessageActionsRepository {
    /** The messages of one call still without an answer; [failure] is null for one that ends without a word. */
    private class Batch(val chat: ChatId, val failure: ActionFailure?, val waiting: MutableSet<String>) {
        var timer: Job? = null
        var reported = false
    }

    /** A delete for everyone on its way: WhatsApp's refusal shows only as the message coming back. */
    private class Watch(val batch: Batch, var seenDeleted: Boolean = false)

    // All of it is touched only on [dispatcher].
    private var confirmed: Map<ChatId, Set<String>> = emptyMap()
    private val wanted = mutableMapOf<MessageRef, Boolean>()
    private val batches = mutableListOf<Batch>()
    private val watches = mutableMapOf<MessageRef, Watch>()

    private val mutableStars = MutableStateFlow<Map<ChatId, Set<String>>>(emptyMap())
    private val mutableRemoving = MutableStateFlow<Set<MessageRef>>(emptySet())
    private val mutableOutcomes = MutableSharedFlow<ActionOutcome>(extraBufferCapacity = OUTCOME_BUFFER)
    override val stars: StateFlow<Map<ChatId, Set<String>>> = mutableStars.asStateFlow()
    override val removing: StateFlow<Set<MessageRef>> = mutableRemoving.asStateFlow()
    override val outcomes: SharedFlow<ActionOutcome> = mutableOutcomes.asSharedFlow()

    init {
        // Queued before any chat opens on the same one-thread dispatcher, so a chat's stars are never missed.
        scope.launch(dispatcher) { bridge.stars.collect(::onStars) }
        scope.launch(dispatcher) { bridge.conversation.collect(::onConversation) }
        scope.launch(dispatcher) {
            bridge.reactionFailures.collect { mutableOutcomes.tryEmit(ActionOutcome(it.chat, ActionFailure.React)) }
        }
        scope.launch(dispatcher) {
            bridge.state.collect { state -> if (state.accountGone()) clear() }
        }
    }

    override fun react(ref: MessageRef, emoji: String?) =
        bridge.send(FfiCommand.React(ref.chat.value, ref.id, emoji.orEmpty()))

    override fun star(chat: ChatId, ids: Collection<String>, on: Boolean) {
        scope.launch(dispatcher) {
            val changing = ids.filterTo(LinkedHashSet()) { it.isStarred(chat) != on }
            if (changing.isEmpty()) return@launch
            // A newer wish for a message takes it from an older call, whose answer the core will not give.
            batches.filter { it.chat == chat && it.isStars }.forEach { it.settle(changing, answered = false) }
            changing.forEach { id ->
                wanted[MessageRef(chat, id)] = on
                bridge.send(FfiCommand.SetStar(chat.value, id, on))
            }
            publishStars()
            begin(Batch(chat, if (on) ActionFailure.Star else ActionFailure.Unstar, changing))
        }
    }

    override fun deleteForMe(chat: ChatId, ids: Collection<String>) {
        scope.launch(dispatcher) {
            val new = ids.filterTo(LinkedHashSet()) { MessageRef(chat, it) !in mutableRemoving.value }
            if (new.isEmpty()) return@launch
            mutableRemoving.value += new.map { MessageRef(chat, it) }
            new.forEach { bridge.send(FfiCommand.DeleteForMe(chat.value, it)) }
            begin(Batch(chat, ActionFailure.DeleteUnconfirmed, new))
        }
    }

    override fun deleteHere(chat: ChatId, ids: Collection<String>) {
        scope.launch(dispatcher) {
            val new = ids.filterTo(LinkedHashSet()) { MessageRef(chat, it) !in mutableRemoving.value }
            if (new.isEmpty()) return@launch
            mutableRemoving.value += new.map { MessageRef(chat, it) }
            new.toList().forEach { bridge.send(FfiCommand.DeleteHere(chat.value, it)) }
            begin(Batch(chat, null, new))
        }
    }

    override fun revoke(chat: ChatId, ids: Collection<String>) {
        scope.launch(dispatcher) {
            val new = ids.filterTo(LinkedHashSet()) { MessageRef(chat, it) !in watches }
            if (new.isEmpty()) return@launch
            val batch = Batch(chat, ActionFailure.Revoke, new)
            new.forEach { watches[MessageRef(chat, it)] = Watch(batch) }
            new.toList().forEach { bridge.send(FfiCommand.Revoke(chat.value, it)) }
            begin(batch)
        }
    }

    private val Batch.isStars: Boolean get() = failure == ActionFailure.Star || failure == ActionFailure.Unstar

    private fun String.isStarred(chat: ChatId): Boolean =
        wanted[MessageRef(chat, this)] ?: (this in confirmed[chat].orEmpty())

    private fun begin(batch: Batch) {
        batches += batch
        batch.wait()
    }

    /** The 10 seconds start again with each answer: a hundred messages can take longer than that in all. */
    private fun Batch.wait() {
        timer?.cancel()
        timer = scope.launch(dispatcher) {
            delay(ANSWER_MS)
            expire(this@wait)
        }
    }

    /** [ids] need no more waiting. Only an answer ([answered]) starts the time again for the others. */
    private fun Batch.settle(ids: Collection<String>, answered: Boolean = true) {
        if (!waiting.removeAll(ids.toSet())) return
        if (waiting.isEmpty()) {
            timer?.cancel()
            batches -= this
        } else if (answered) {
            wait()
        }
    }

    private fun expire(batch: Batch) {
        batches -= batch
        val refs = batch.waiting.map { MessageRef(batch.chat, it) }
        when (batch.failure) {
            ActionFailure.Star, ActionFailure.Unstar -> {
                val on = batch.failure == ActionFailure.Star
                refs.forEach { wanted -= it }
                publishStars()
                if (batch.waiting.any { (it in confirmed[batch.chat].orEmpty()) != on }) report(batch)
            }

            ActionFailure.DeleteUnconfirmed -> report(batch)

            // The core refuses only a message that was sent meanwhile: it stays, and shows that itself.
            null -> mutableRemoving.value -= refs.toSet()

            // Told by the core itself.
            ActionFailure.React -> Unit

            ActionFailure.Revoke -> {
                refs.forEach { watches -= it }
                report(batch)
            }
        }
    }

    private fun report(batch: Batch) {
        if (batch.reported) return
        batch.reported = true
        batch.failure?.let { mutableOutcomes.tryEmit(ActionOutcome(batch.chat, it)) }
    }

    private fun onStars(event: StarEvent) {
        when (event) {
            is StarEvent.Ids -> confirmed += event.chat to event.ids

            is StarEvent.Changed -> {
                val before = confirmed[event.chat].orEmpty()
                confirmed += event.chat to if (event.starred) before + event.id else before - event.id
                val ref = MessageRef(event.chat, event.id)
                // An answer to an older wish does not end a newer, opposite one.
                if (wanted[ref] == event.starred) {
                    wanted -= ref
                    batches.filter { it.chat == event.chat && it.isStars }.forEach { it.settle(listOf(event.id)) }
                }
            }
        }
        publishStars()
    }

    private fun onConversation(event: ConversationEvent) {
        when (event) {
            is ConversationEvent.Updated ->
                onUpdated(MessageRef(event.chat, event.message.id), event.message.content is MessageContent.Deleted)

            is ConversationEvent.Removed -> onRemoved(event.chat, setOf(event.id))

            // What waits there was on screen, so it is older than the clearing.
            is ConversationEvent.Cleared ->
                onRemoved(event.chat, mutableRemoving.value.filter { it.chat == event.chat }.mapTo(HashSet()) { it.id })

            is ConversationEvent.Page, is ConversationEvent.Older, is ConversationEvent.FileSaved,
            is ConversationEvent.Unavailable, is ConversationEvent.Forwarded -> Unit
        }
    }

    private fun onUpdated(ref: MessageRef, deleted: Boolean) {
        val watch = watches[ref] ?: return
        if (deleted) {
            watch.seenDeleted = true
            watch.batch.settle(listOf(ref.id))
        } else if (watch.seenDeleted) {
            watches -= ref
            report(watch.batch)
        }
    }

    private fun onRemoved(chat: ChatId, ids: Set<String>) {
        val refs = ids.mapTo(HashSet()) { MessageRef(chat, it) }
        mutableRemoving.value -= refs
        watches -= refs
        wanted -= refs
        confirmed[chat]?.let { confirmed += chat to it - ids }
        batches.filter { it.chat == chat }.forEach { it.settle(ids) }
        publishStars()
    }

    private fun publishStars() {
        var shown = confirmed
        wanted.forEach { (ref, on) ->
            val ids = shown[ref.chat].orEmpty()
            shown = shown + (ref.chat to if (on) ids + ref.id else ids - ref.id)
        }
        mutableStars.value = shown
    }

    private fun clear() {
        batches.forEach { it.timer?.cancel() }
        batches.clear()
        watches.clear()
        wanted.clear()
        confirmed = emptyMap()
        mutableRemoving.value = emptySet()
        publishStars()
    }

    private companion object {
        /** No confirmation for this long is no answer (spec 022, "No answer"). */
        const val ANSWER_MS = 10_000L
        const val OUTCOME_BUFFER = 16
    }
}
