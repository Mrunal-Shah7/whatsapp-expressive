package com.xenostar.zapfast.shell

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.data.voice.VoicePlayback
import com.xenostar.zapfast.core.data.voice.VoicePlayer
import com.xenostar.zapfast.core.data.voice.VoiceRecorder
import com.xenostar.zapfast.core.data.voice.chat
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull

/** Where a request to open a message leads the shell. */
sealed interface Opening {
    data class Open(val chat: ChatId) : Opening

    /** There is a recording in the open chat: it asks first, and has to be seen for that. */
    data object ShowQuestion : Opening
}

/** What the shell shows and does of voice notes (change 029); [playback] is for the card alone. */
@Stable
class ShellVoice(
    val playback: StateFlow<VoicePlayback?> = MutableStateFlow(null),
    val openings: Flow<Opening> = emptyFlow(),
    val onPlayPause: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onOpen: () -> Unit = {}
)

@HiltViewModel
class ShellVoiceViewModel
@Inject
constructor(
    private val player: VoicePlayer,
    private val requests: OpenRequests,
    recorder: VoiceRecorder,
    chats: ChatRepository
) : ViewModel() {
    val voice = ShellVoice(
        player.state,
        combine(requests.asked, chats.chats, recorder.state) { ref, list, recording ->
            val there = recording.chat
            when {
                // Not asked, or the chats are not known yet: it waits.
                ref == null || list == null -> null

                list.none { it.id == ref.chat } -> null.also { requests.drop() }

                there != null && there != ref.chat -> Opening.ShowQuestion

                else -> Opening.Open(ref.chat)
            }
        }.distinctUntilChanged().filterNotNull(),
        onPlayPause = { if (player.state.value?.playing == true) player.pause() else player.resume() },
        onClose = player::stop,
        onOpen = { player.state.value?.let { requests.ask(MessageRef(it.chat, it.messageId)) } }
    )
}
