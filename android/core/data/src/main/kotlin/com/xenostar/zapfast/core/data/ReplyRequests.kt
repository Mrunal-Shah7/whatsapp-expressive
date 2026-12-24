package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The message the owner chose to reply to in the viewer, for the chat under it (change 022). */
@Singleton
class ReplyRequests @Inject constructor() {
    private val mutableAsked = MutableStateFlow<MessageRef?>(null)
    val asked: StateFlow<MessageRef?> = mutableAsked.asStateFlow()

    fun ask(ref: MessageRef) {
        mutableAsked.value = ref
    }

    /** For the chat now on screen: the message when it is one of its own. Either way nothing is asked any more. */
    fun take(chat: ChatId): MessageRef? {
        val ref = mutableAsked.value
        mutableAsked.value = null
        return ref?.takeIf { it.chat == chat }
    }
}
