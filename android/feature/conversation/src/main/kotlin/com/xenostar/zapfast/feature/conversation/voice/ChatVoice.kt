package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.UploadId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/** One chat's voice notes and audio files (change 029), for as long as its screen lives. */
internal class ChatVoice(
    chat: ChatId,
    scope: CoroutineScope,
    parts: VoiceParts,
    connected: () -> Boolean,
    reply: () -> String?,
    onSent: (UploadId, String?) -> Unit
) {
    private val sounds = SoundsController(chat, scope, parts, connected)

    val recorder = RecordingController(chat, scope, parts, reply, onSent)

    /** For the bubbles. */
    val ui: VoiceUi = sounds.ui

    /** Sentences for the snackbar. */
    val notices: Flow<Int> = sounds.notices
}
