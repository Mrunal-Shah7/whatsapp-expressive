package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.model.ChatId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/** One chat's voice notes and audio files (change 029), for as long as its screen lives. */
internal class ChatVoice(chat: ChatId, scope: CoroutineScope, parts: VoiceParts, connected: () -> Boolean) {
    private val sounds = SoundsController(chat, scope, parts, connected)

    /** For the bubbles. */
    val ui: VoiceUi = sounds.ui

    /** Sentences for the snackbar. */
    val notices: Flow<Int> = sounds.notices
}
