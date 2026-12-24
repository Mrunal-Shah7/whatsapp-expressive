package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.bridge.toFfi
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.PinFor
import java.time.Clock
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

/** A pin ([pinning]) or an unpin in [chat] that WhatsApp did not confirm. */
data class PinFailure(val chat: ChatId, val pinning: Boolean) {
    override fun toString(): String = "PinFailure(pinning=$pinning)"
}

/** Messages pinned for everyone (change 022, plan "Pins"). */
interface PinRepository {
    /** The active pins of each chat opened so far, newest first. */
    val pins: StateFlow<Map<ChatId, List<Pin>>>

    /** Failures, one for each call at most; not replayed. */
    val outcomes: SharedFlow<PinFailure>

    /** Nothing changes until WhatsApp confirms. The caller offers it only while connected. */
    fun pin(ref: MessageRef, lasts: PinFor)

    fun unpin(ref: MessageRef)

    /** [chat] came on screen: what ran out meanwhile goes, for a timer can be late on a sleeping phone. */
    fun refresh(chat: ChatId)
}

// One function for each action and each kind of event that settles it.
@Suppress("TooManyFunctions")
@Singleton
class DefaultPinRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:ConversationDispatcher private val dispatcher: CoroutineDispatcher,
    private val clock: Clock
) : PinRepository {
    /** A pin or unpin without an answer yet. */
    private class Asked(val pinning: Boolean, val timer: Job)

    // All of it is touched only on [dispatcher].
    private val asked = mutableMapOf<MessageRef, Asked>()

    /**
     * Pinned messages that were deleted. A list made before the delete can still come after it, so none of them is
     * shown as a pin until its message is back, which is how WhatsApp's refusal shows.
     */
    private val deleted = mutableSetOf<MessageRef>()
    private var expiry: Job? = null

    private val mutablePins = MutableStateFlow<Map<ChatId, List<Pin>>>(emptyMap())
    private val mutableOutcomes = MutableSharedFlow<PinFailure>(extraBufferCapacity = OUTCOME_BUFFER)
    override val pins: StateFlow<Map<ChatId, List<Pin>>> = mutablePins.asStateFlow()
    override val outcomes: SharedFlow<PinFailure> = mutableOutcomes.asSharedFlow()

    init {
        // Queued before any chat opens on the same one-thread dispatcher, so a chat's pins are never missed.
        scope.launch(dispatcher) { bridge.pins.collect(::onPins) }
        scope.launch(dispatcher) { bridge.conversation.collect(::onConversation) }
        scope.launch(dispatcher) {
            bridge.state.collect { state -> if (state.accountGone()) clear() }
        }
    }

    override fun pin(ref: MessageRef, lasts: PinFor) =
        ask(ref, pinning = true, FfiCommand.PinMessage(ref.chat.value, ref.id, lasts.toFfi()))

    override fun unpin(ref: MessageRef) = ask(ref, pinning = false, FfiCommand.UnpinMessage(ref.chat.value, ref.id))

    override fun refresh(chat: ChatId) {
        scope.launch(dispatcher) { if (chat in mutablePins.value) keepActive() }
    }

    private fun ask(ref: MessageRef, pinning: Boolean, command: FfiCommand) {
        scope.launch(dispatcher) {
            asked.remove(ref)?.timer?.cancel()
            bridge.send(command)
            val timer = scope.launch(dispatcher) {
                delay(ANSWER_MS)
                asked -= ref
                mutableOutcomes.tryEmit(PinFailure(ref.chat, pinning))
            }
            asked[ref] = Asked(pinning, timer)
        }
    }

    private fun onPins(event: PinEvent) {
        when (event) {
            is PinEvent.All -> {
                show(event.chat, event.pins.filter { MessageRef(event.chat, it.id) !in deleted })
                val ids = event.pins.mapTo(HashSet()) { it.id }
                // The same change can come from another device first: what was asked for is there.
                confirm { ref, pinning -> ref.chat == event.chat && (ref.id in ids) == pinning }
            }

            is PinEvent.Changed ->
                confirm { ref, pinning -> ref == MessageRef(event.chat, event.id) && pinning == event.pinned }
        }
    }

    private fun confirm(which: (MessageRef, Boolean) -> Boolean) {
        asked.filter { (ref, it) -> which(ref, it.pinning) }.forEach { (ref, it) ->
            it.timer.cancel()
            asked -= ref
        }
    }

    private fun onConversation(event: ConversationEvent) {
        when (event) {
            is ConversationEvent.Updated -> {
                val ref = MessageRef(event.chat, event.message.id)
                when {
                    event.message.content is MessageContent.Deleted -> takeOff(ref)

                    // Back after a refused delete, or edited: the core knows its pin, or its words.
                    deleted.remove(ref) || ref.isPinned() -> bridge.send(FfiCommand.LoadPins(ref.chat.value))
                }
            }

            is ConversationEvent.Removed -> takeOff(MessageRef(event.chat, event.id))

            is ConversationEvent.Cleared ->
                if (event.chat in mutablePins.value) bridge.send(FfiCommand.LoadPins(event.chat.value))

            is ConversationEvent.Page, is ConversationEvent.Older, is ConversationEvent.FileSaved,
            is ConversationEvent.Unavailable, is ConversationEvent.Forwarded -> Unit
        }
    }

    private fun MessageRef.isPinned() = mutablePins.value[chat].orEmpty().any { it.id == id }

    private fun takeOff(ref: MessageRef) {
        if (!ref.isPinned()) return
        deleted += ref
        show(ref.chat, mutablePins.value.getValue(ref.chat).filter { it.id != ref.id })
    }

    private fun show(chat: ChatId, pins: List<Pin>) {
        mutablePins.value += chat to pins
        keepActive()
    }

    /** Lets go of the pins that ran out, and waits for the next one. */
    private fun keepActive() {
        val now = clock.millis()
        mutablePins.value = mutablePins.value.mapValues { (_, pins) -> pins.filter { it.expiresAtMs > now } }
        expiry?.cancel()
        val next = mutablePins.value.values.flatten().minOfOrNull { it.expiresAtMs } ?: return
        expiry = scope.launch(dispatcher) {
            delay(next - now)
            keepActive()
        }
    }

    private fun clear() {
        asked.values.forEach { it.timer.cancel() }
        asked.clear()
        deleted.clear()
        expiry?.cancel()
        mutablePins.value = emptyMap()
    }

    private companion object {
        /** No confirmation for this long is no answer (spec 022, "No answer"). */
        const val ANSWER_MS = 10_000L
        const val OUTCOME_BUFFER = 16
    }
}
