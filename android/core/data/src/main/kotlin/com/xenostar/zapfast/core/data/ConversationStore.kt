package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef

/** What asking the primary phone for older history came to (spec 016, "History paging"). */
sealed interface PhoneHistory {
    /** Not asked, or answered. */
    data object Idle : PhoneHistory

    data object Loading : PhoneHistory

    /** The phone has nothing older. */
    data object NoMore : PhoneHistory

    /** The phone did not answer in time. */
    data object NoAnswer : PhoneHistory

    /** Not asked: this device is not connected. */
    data object Offline : PhoneHistory
}

/** Where going to a message stands (change 022, plan "Going to a message"). */
enum class JumpState {
    Loading,

    /** The window holds it: the screen goes there. */
    Ready,

    /** It is not in the archive. */
    Missing,

    /** It could not be read, or no answer came. */
    Failed
}

/** Going to one message of a chat; [ref]'s text form hides it. */
data class Jump(val ref: MessageRef, val state: JumpState)

/**
 * One open chat's window of messages and its history state, as the repository publishes it (change 016).
 * [arrivedWhileTrimmed] counts live messages kept out of a window whose newest end was trimmed; [latestIncomingId]
 * is the newest incoming message known, even one kept out.
 */
data class Conversation(
    val messages: List<ChatMessage> = emptyList(),
    val loaded: Boolean = false,
    val archiveComplete: Boolean = false,
    val phone: PhoneHistory = PhoneHistory.Idle,
    val newestTrimmed: Boolean = false,
    val arrivedWhileTrimmed: Int = 0,
    val latestIncomingId: String? = null,
    val jump: Jump? = null
) {
    override fun toString(): String =
        "Conversation(count=${messages.size}, loaded=$loaded, archiveComplete=$archiveComplete, phone=$phone, " +
            "newestTrimmed=$newestTrimmed, jump=${jump?.state})"
}

/**
 * The rules that fold one chat's events into its window (plan 016, "Store rules"). Not thread-safe: the repository
 * touches it on one confined dispatcher only.
 */
// One function per kind of event the window takes, plus what the repository reads.
@Suppress("TooManyFunctions")
class ConversationStore(private val cap: Int = WINDOW_CAP) {
    private var messages: List<ChatMessage> = emptyList()
    private var loaded = false
    private var awaitingNewest = true
    private var archiveComplete = false
    private var phone: PhoneHistory = PhoneHistory.Idle
    private var newestTrimmed = false
    private var arrivedWhileTrimmed = 0
    private var latestIncomingId: String? = null

    /** A page before the window's oldest arrived since the phone was last asked. */
    private var olderSinceAsk = false

    fun snapshot(): Conversation = Conversation(
        messages,
        loaded,
        archiveComplete,
        phone,
        newestTrimmed,
        arrivedWhileTrimmed,
        latestIncomingId
    )

    /** The next newest page replaces the window: after opening, and to bring back a trimmed newest end. */
    fun awaitNewest() {
        awaitingNewest = true
    }

    fun oldest(): ChatMessage? = messages.firstOrNull()

    /** The newest page is on its way; what the window holds now goes when it comes. */
    val isAwaitingNewest: Boolean get() = awaitingNewest

    fun holds(id: String): Boolean = messages.any { it.id == id }

    /** How many messages the window holds from before [id]. */
    fun above(id: String): Int = messages.indexOfFirst { it.id == id }

    val isArchiveComplete: Boolean get() = archiveComplete

    val phoneState: PhoneHistory get() = phone

    /** The phone was asked ([connected]) or could not be ([connected] false). */
    fun asked(connected: Boolean) {
        olderSinceAsk = false
        phone = if (connected) PhoneHistory.Loading else PhoneHistory.Offline
    }

    fun apply(event: ConversationEvent) {
        when (event) {
            is ConversationEvent.Page -> onPage(event)

            is ConversationEvent.Updated -> {
                messages = messages.map { if (it.id == event.message.id) event.message else it }
            }

            is ConversationEvent.Removed -> remove { it.id == event.id }

            is ConversationEvent.Cleared -> remove { it.timeMs <= event.throughMs }

            is ConversationEvent.Older -> onOlder(event)

            // The repository's: the window stays as it is.
            is ConversationEvent.Unavailable, is ConversationEvent.Forwarded -> Unit

            is ConversationEvent.FileSaved -> {
                messages = messages.map { message ->
                    val content = message.content
                    if (message.id == event.id && content is MessageContent.Media) {
                        message.copy(content = content.copy(attachment = content.attachment.copy(path = event.path)))
                    } else {
                        message
                    }
                }
            }
        }
    }

    private fun onPage(page: ConversationEvent.Page) {
        when {
            !page.older && awaitingNewest -> {
                messages = sorted(page.messages.distinctBy { it.id })
                awaitingNewest = false
                loaded = true
                archiveComplete = page.complete
                newestTrimmed = false
                arrivedWhileTrimmed = 0
                latestIncomingId = messages.lastOrNull { !it.fromMe }?.id
            }

            !page.older -> page.messages.forEach(::onLive)

            else -> {
                val held = messages.mapTo(HashSet()) { it.id }
                val older = page.messages.filter { it.id !in held }
                messages = sorted(older + messages)
                archiveComplete = page.complete
                olderSinceAsk = true
                if (phone == PhoneHistory.Loading || phone == PhoneHistory.NoAnswer) phone = PhoneHistory.Idle
                if (messages.size > cap) {
                    messages = messages.take(cap)
                    newestTrimmed = true
                }
            }
        }
    }

    private fun onLive(message: ChatMessage) {
        if (!message.fromMe) latestIncomingId = message.id
        if (newestTrimmed) {
            arrivedWhileTrimmed++
            return
        }
        val index = messages.indexOfFirst { it.id == message.id }
        messages = if (index >= 0) {
            messages.toMutableList().also { it[index] = message }
        } else {
            sorted(messages + message)
        }
        if (messages.size > cap) {
            messages = messages.drop(messages.size - cap)
            archiveComplete = false
        }
    }

    private fun onOlder(event: ConversationEvent.Older) {
        if (event.more) {
            // The core put an answer in the archive, or may yet: page it again.
            archiveComplete = false
            if (!event.silent && phone == PhoneHistory.Loading && !olderSinceAsk) phone = PhoneHistory.NoAnswer
        } else if (!event.silent) {
            phone = PhoneHistory.NoMore
        }
    }

    private fun remove(predicate: (ChatMessage) -> Boolean) {
        messages = messages.filterNot(predicate)
        if (!newestTrimmed) latestIncomingId = messages.lastOrNull { !it.fromMe }?.id
    }

    /** By time, keeping the core's order between messages of the same time (the sort is stable). */
    private fun sorted(list: List<ChatMessage>): List<ChatMessage> = list.sortedBy { it.timeMs }

    /** The id of the [n]-th newest incoming message, or null when fewer are loaded (the unread divider). */
    fun unreadStart(n: Int): String? = unreadStart(messages, n)

    companion object {
        const val WINDOW_CAP = 2_000

        /** One older page, as the core sends it. */
        const val PAGE = 60

        @Suppress("ReturnCount")
        fun unreadStart(messages: List<ChatMessage>, n: Int): String? {
            if (n <= 0) return null
            var seen = 0
            for (index in messages.indices.reversed()) {
                val message = messages[index]
                if (!message.fromMe && ++seen == n) return message.id
            }
            return null
        }
    }
}
