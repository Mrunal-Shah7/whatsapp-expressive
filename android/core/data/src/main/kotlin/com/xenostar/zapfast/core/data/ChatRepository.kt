package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.TypingEvent
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uniffi.zapfast_ffi.FfiCommand

/** The listed chats, in order, and who is typing where (change 015), in the app's own types (TRD §6.2). */
interface ChatRepository {
    /** The listed chats in the list's order; null until the core has sent a list since it started. */
    val chats: StateFlow<List<ChatSummary>?>

    /** The chats where someone types or records: recording if anyone records. */
    val typing: StateFlow<Map<ChatId, ChatActivity>>

    /** Who types or records in each chat, by sender id (change 016); expires as [typing] does. */
    val typists: StateFlow<Map<ChatId, Map<String, ChatActivity>>>

    /** Asks the core to reconnect now (F-CHL-14). */
    fun reconnect()

    /**
     * Whether ZapFast is on screen (spec 015, revision 3): the core shows this device online while it is, and
     * offline 10 seconds after it leaves. WhatsApp sends typing only to a device that is online. Sent again each
     * time the core starts.
     */
    fun setOnline(online: Boolean)
}

/** How long a typing or recording lasts without word from the core: the desktop app's `TYPING_TIMEOUT`. */
val TYPING_TIMEOUT = 12.seconds

@Singleton
class DefaultChatRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:TypingDispatcher private val typingDispatcher: CoroutineDispatcher
) : ChatRepository {
    override val chats: StateFlow<List<ChatSummary>?> =
        bridge.chats
            .map { list -> list?.let { orderChats(it.values) } }
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Eagerly, null)

    private val mutableTyping = MutableStateFlow<Map<ChatId, ChatActivity>>(emptyMap())
    override val typing: StateFlow<Map<ChatId, ChatActivity>> = mutableTyping.asStateFlow()
    private val mutableTypists = MutableStateFlow<Map<ChatId, Map<String, ChatActivity>>>(emptyMap())
    override val typists: StateFlow<Map<ChatId, Map<String, ChatActivity>>> = mutableTypists.asStateFlow()

    /** Touched only on [typingDispatcher], one thread at a time. */
    private val active = mutableMapOf<ChatId, MutableMap<String, ChatActivity>>()
    private val expiries = mutableMapOf<Pair<ChatId, String>, Job>()

    /** Null until the main shell first says whether it is shown: onboarding never sends either. */
    private val wantOnline = MutableStateFlow<Boolean?>(null)

    init {
        scope.launch {
            combine(
                wantOnline,
                bridge.state.map {
                    it is CoreState.Running
                }.distinctUntilChanged()
            ) { online, running ->
                online to running
            }.collect { (online, running) -> if (running && online != null) bridge.send(FfiCommand.SetOnline(online)) }
        }
        scope.launch(typingDispatcher) { bridge.typing.collect(::onTyping) }
        scope.launch(typingDispatcher) {
            bridge.chats.collect { if (it == null) clearTyping() }
        }
    }

    override fun reconnect() = bridge.send(FfiCommand.Reconnect)

    override fun setOnline(online: Boolean) {
        wantOnline.value = online
    }

    private fun onTyping(event: TypingEvent) {
        val key = event.chat to event.sender
        expiries.remove(key)?.cancel()
        val activity = event.activity
        if (activity == null) {
            drop(event.chat, event.sender)
            return
        }
        active.getOrPut(event.chat) { mutableMapOf() }[event.sender] = activity
        expiries[key] =
            scope.launch(typingDispatcher) {
                delay(TYPING_TIMEOUT)
                expiries.remove(key)
                drop(event.chat, event.sender)
            }
        publish()
    }

    private fun drop(chat: ChatId, sender: String) {
        val senders = active[chat] ?: return
        senders.remove(sender)
        if (senders.isEmpty()) active.remove(chat)
        publish()
    }

    private fun clearTyping() {
        expiries.values.forEach { it.cancel() }
        expiries.clear()
        active.clear()
        publish()
    }

    private fun publish() {
        mutableTypists.value = active.mapValues { (_, senders) -> senders.toMap() }
        mutableTyping.value =
            active.mapValues { (_, senders) ->
                if (ChatActivity.Recording in senders.values) ChatActivity.Recording else ChatActivity.Typing
            }
    }
}
