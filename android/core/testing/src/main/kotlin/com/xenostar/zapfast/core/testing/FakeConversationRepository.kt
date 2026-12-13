package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.Conversation
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.Presence
import kotlinx.coroutines.flow.MutableStateFlow

/** Windows a test sets by hand (change 016); records every call. */
class FakeConversationRepository : ConversationRepository {
    private val windows = mutableMapOf<ChatId, MutableStateFlow<Conversation>>()
    val calls = mutableListOf<String>()
    override val contacts = MutableStateFlow<Map<String, Contact>>(emptyMap())
    override val presence = MutableStateFlow<Map<String, Presence>>(emptyMap())
    override val ownIds = MutableStateFlow<Set<String>>(emptySet())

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

    fun count(call: String): Int = calls.count { it == call }
}
