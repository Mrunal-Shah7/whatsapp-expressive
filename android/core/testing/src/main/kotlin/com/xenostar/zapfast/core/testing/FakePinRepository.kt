package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.PinFailure
import com.xenostar.zapfast.core.data.PinRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Pin
import com.xenostar.zapfast.core.model.PinFor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Scripted pins for JVM tests (change 022): it records what was asked; [Call.lasts] is null for an unpin. */
class FakePinRepository : PinRepository {
    data class Call(val ref: MessageRef, val lasts: PinFor?)

    val calls = mutableListOf<Call>()
    val refreshed = mutableListOf<ChatId>()
    override val pins = MutableStateFlow<Map<ChatId, List<Pin>>>(emptyMap())
    override val outcomes = MutableSharedFlow<PinFailure>(extraBufferCapacity = 16)

    override fun pin(ref: MessageRef, lasts: PinFor) {
        calls += Call(ref, lasts)
    }

    override fun unpin(ref: MessageRef) {
        calls += Call(ref, null)
    }

    override fun refresh(chat: ChatId) {
        refreshed += chat
    }
}
