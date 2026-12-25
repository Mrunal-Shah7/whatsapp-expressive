package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Presence
import kotlinx.coroutines.flow.MutableStateFlow

/** Windows a test sets by hand (change 016); records every call. */
// One function for each of the interface's.
@Suppress("TooManyFunctions")
class FakeConversationRepository : ConversationRepository {
    private val windows = mutableMapOf<ChatId, MutableStateFlow<Conversation>>()
    val calls = mutableListOf<String>()
    override val contacts = MutableStateFlow<Map<String, Contact>>(emptyMap())
    override val presence = MutableStateFlow<Map<String, Presence>>(emptyMap())
    override val ownIds = MutableStateFlow<Set<String>>(emptySet())
    override val ownName = MutableStateFlow<String?>(null)

    fun window(chat: ChatId): MutableStateFlow<Conversation> = windows.getOrPut(chat) {
        MutableStateFlow(Conversation())
    }

    override fun conversation(chat: ChatId) = window(chat)

    override fun open(chat: ChatId) {
        calls += "open"
    }

    override fun close(chat: ChatId) {
        calls += "close"
    }

    override fun loadOlder(chat: ChatId) {
        calls += "loadOlder"
    }

    override fun askPhone(chat: ChatId) {
        calls += "askPhone"
    }

    override fun markRead(chat: ChatId) {
        calls += "markRead"
    }

    override fun reopenNewest(chat: ChatId) {
        calls += "reopenNewest"
    }

    /** Where the last jump was to. */
    var jumpedTo: MessageRef? = null
    val jumps = mutableListOf<MessageRef>()

    override fun jumpTo(ref: MessageRef) {
        calls += "jumpTo"
        jumpedTo = ref
        jumps += ref
    }

    override fun clearJump(chat: ChatId) {
        calls += "clearJump"
        window(chat).value = window(chat).value.copy(jump = null)
    }

    fun count(call: String): Int = calls.count { it == call }
}
