package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The chat the owner can see right now (spec 016, "Read receipts"): its screen resumed, its window focused, the
 * device unlocked, and on top of the shell. The one place that says so; build-order item 16 reads it too.
 */
@Singleton
class VisibleChat @Inject constructor() {
    private val shown = MutableStateFlow<ChatId?>(null)
    val chat: StateFlow<ChatId?> = shown.asStateFlow()

    fun show(chat: ChatId) {
        shown.value = chat
    }

    /** Clears only when [chat] is the one shown: a chat leaving never hides the one that replaced it. */
    fun hide(chat: ChatId) {
        shown.update { if (it == chat) null else it }
    }
}
