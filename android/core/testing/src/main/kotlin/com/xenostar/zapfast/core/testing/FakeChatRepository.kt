package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import kotlinx.coroutines.flow.MutableStateFlow

/** A chat list a test sets by hand (change 015); counts the reconnects asked for and keeps the last online. */
class FakeChatRepository(chats: List<ChatSummary>? = null) : ChatRepository {
    override val chats = MutableStateFlow(chats)
    override val typing = MutableStateFlow<Map<ChatId, ChatActivity>>(emptyMap())
    override val typists = MutableStateFlow<Map<ChatId, Map<String, ChatActivity>>>(emptyMap())
    var reconnects = 0
    var online: Boolean? = null

    override fun reconnect() {
        reconnects++
    }

    override fun setOnline(online: Boolean) {
        this.online = online
    }
}
