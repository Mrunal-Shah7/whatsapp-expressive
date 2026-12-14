package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The chat the owner can see right now (spec 016, "Read receipts"): its screen resumed, its window focused, the
 * device unlocked, and on top of the shell. The one place that says so; build-order item 16 reads it too.
 *
 * Each screen that shows a chat is an owner (change 019): the conversation and the media viewer over it. The chat is
 * the one most recently shown by an owner still showing it, so the conversation leaving under the viewer never hides
 * the chat the viewer shows.
 */
@Singleton
class VisibleChat @Inject constructor() {
    private val lock = Any()
    private var shown: List<Pair<String, ChatId>> = emptyList()
    private val current = MutableStateFlow<ChatId?>(null)
    val chat: StateFlow<ChatId?> = current.asStateFlow()

    fun show(chat: ChatId, owner: String = CONVERSATION) = synchronized(lock) {
        shown = shown.filterNot { it == owner to chat } + (owner to chat)
        current.value = shown.lastOrNull()?.second
    }

    /** Clears only [owner]'s showing of [chat]: a chat leaving never hides the one that replaced it. */
    fun hide(chat: ChatId, owner: String = CONVERSATION) = synchronized(lock) {
        shown = shown - (owner to chat)
        current.value = shown.lastOrNull()?.second
    }

    companion object {
        const val CONVERSATION = "conversation"
        const val VIEWER = "viewer"
    }
}
