package com.xenostar.zapfast.core.data.voice

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.UploadId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** What sending a recording came to. */
sealed interface SendResult {
    data class Sent(val id: UploadId) : SendResult

    /** Under a second: gone, and the tip shows. */
    data object TooShort : SendResult

    data object Nothing : SendResult
}

/** Ends recordings, to their end, also when the screen that asked is gone in the same moment (change 029). */
interface VoiceNotes {
    /** Ends the recording of [chat] and queues it. */
    fun send(chat: ChatId, quoteId: String?): Deferred<SendResult>

    /** The screen of [chat] is gone, and nobody was asked: what was recorded there is kept as "Not sent". */
    fun leave(chat: ChatId, quoteId: String?)
}

@Singleton
class DefaultVoiceNotes
@Inject
constructor(
    private val recorder: VoiceRecorder,
    private val uploads: UploadRepository,
    @param:ApplicationScope private val scope: CoroutineScope
) : VoiceNotes {
    override fun send(chat: ChatId, quoteId: String?): Deferred<SendResult> =
        scope.async(start = CoroutineStart.UNDISPATCHED) {
            when (val ended = end(chat)) {
                is StopResult.Kept -> SendResult.Sent(uploads.sendVoice(chat, ended, quoteId))
                StopResult.TooShort -> SendResult.TooShort
                StopResult.Nothing -> SendResult.Nothing
            }
        }

    override fun leave(chat: ChatId, quoteId: String?) {
        if (recorder.state.value.chat != chat) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            (end(chat) as? StopResult.Kept)?.let { uploads.keepVoice(chat, it, quoteId) }
        }
    }

    /** Never the recording of another chat. */
    private suspend fun end(chat: ChatId): StopResult {
        val where = recorder.state.value.chat
        return if (where == null || where == chat) recorder.stop() else StopResult.Nothing
    }
}
