package com.xenostar.zapfast.feature.conversation.voice

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.VoiceSpeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What the bubbles of sounds read and call (change 029). One for the screen's life: what plays changes twenty times a
 * second, and only the bubble it is about may be drawn again.
 */
@Suppress("LongParameterList")
@Stable
class VoiceUi(
    val playback: StateFlow<VoicePlayback?> = MutableStateFlow(null),
    val speed: StateFlow<VoiceSpeed> = MutableStateFlow(VoiceSpeed.Normal),
    /** The button: download, cancel, play or pause. */
    val onButton: (ChatMessage) -> Unit = {},
    /** To a part of it, 0 to 1. */
    val onSeek: (ChatMessage, Float) -> Unit = { _, _ -> },
    /** Some milliseconds forward or back, for TalkBack. */
    val onStep: (ChatMessage, Long) -> Unit = { _, _ -> },
    val onSpeed: () -> Unit = {},
    /** An own note that is not sent yet: heard from a part of it, or paused while it plays. */
    val onUpload: (PendingUpload, Float) -> Unit = { _, _ -> },
    /** A test counts here how often each sound is composed. */
    val onComposed: (String) -> Unit = {}
) {
    override fun toString(): String = "VoiceUi"
}

internal val LocalVoice = staticCompositionLocalOf { VoiceUi() }
