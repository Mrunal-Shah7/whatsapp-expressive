package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A message to be opened in its chat, asked for by the player card or a notification (change 029). */
@Singleton
class OpenRequests
@Inject
constructor() {
    private val mutableAsked = MutableStateFlow<MessageRef?>(null)
    val asked: StateFlow<MessageRef?> = mutableAsked.asStateFlow()

    fun ask(ref: MessageRef) {
        mutableAsked.value = ref
    }

    /** The request, when it is for [chat]; one for another chat stays for that one. */
    fun take(chat: ChatId): MessageRef? {
        val ref = mutableAsked.value?.takeIf { it.chat == chat }
        return ref?.takeIf { mutableAsked.compareAndSet(it, null) }
    }

    /** Nobody wants it any more. */
    fun drop() {
        mutableAsked.value = null
    }
}
