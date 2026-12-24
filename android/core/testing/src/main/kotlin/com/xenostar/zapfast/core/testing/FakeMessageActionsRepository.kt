package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.ActionOutcome
import com.xenostar.zapfast.core.data.MessageActionsRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Scripted message actions for JVM tests (change 022): it records what was asked and plays back outcomes. */
class FakeMessageActionsRepository : MessageActionsRepository {
    /** One record per call, in order. */
    sealed interface Call {
        data class React(val ref: MessageRef, val emoji: String?) : Call

        data class Star(val chat: ChatId, val ids: List<String>, val on: Boolean) : Call

        data class DeleteForMe(val chat: ChatId, val ids: List<String>) : Call

        data class Revoke(val chat: ChatId, val ids: List<String>) : Call

        data class DeleteHere(val chat: ChatId, val ids: List<String>) : Call
    }

    val calls = mutableListOf<Call>()
    override val stars = MutableStateFlow<Map<ChatId, Set<String>>>(emptyMap())
    override val removing = MutableStateFlow<Set<MessageRef>>(emptySet())
    override val outcomes = MutableSharedFlow<ActionOutcome>(extraBufferCapacity = 16)

    override fun react(ref: MessageRef, emoji: String?) {
        calls += Call.React(ref, emoji)
    }

    override fun star(chat: ChatId, ids: Collection<String>, on: Boolean) {
        calls += Call.Star(chat, ids.toList(), on)
    }

    override fun deleteForMe(chat: ChatId, ids: Collection<String>) {
        calls += Call.DeleteForMe(chat, ids.toList())
    }

    override fun revoke(chat: ChatId, ids: Collection<String>) {
        calls += Call.Revoke(chat, ids.toList())
    }

    override fun deleteHere(chat: ChatId, ids: Collection<String>) {
        calls += Call.DeleteHere(chat, ids.toList())
    }
}
