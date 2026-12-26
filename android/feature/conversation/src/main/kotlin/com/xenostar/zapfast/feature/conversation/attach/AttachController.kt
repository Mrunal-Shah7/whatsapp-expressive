package com.xenostar.zapfast.feature.conversation.attach

import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.feature.conversation.ComposerController
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/** One chat's way to the send preview and back (change 028). [onScreen]: the owner has the chat in front of them. */
internal class AttachController(
    private val chat: ChatId,
    private val attaching: Attaching,
    private val composer: ComposerController,
    onScreen: Flow<Boolean>
) {
    /** The one HD switch, and where the phone's camera writes. */
    val hd: StateFlow<Boolean> = attaching.hd.hd
    val camera: CameraFiles = attaching.camera

    /** On screen with something to send: the send preview goes over it, also after another chat (spec 028). */
    val wantsSend: Flow<Boolean> =
        combine(onScreen, attaching.drafts.drafts) { on, drafts -> on && chat in drafts }.distinctUntilChanged()

    /**
     * What a pick left out, a string for each sentence. With a draft the send preview, over this chat, says it. Kept
     * until the screen is back from the picker.
     */
    val leftOut: Flow<List<Int>> = flow {
        attaching.drafts.results.collect { all ->
            if (chat !in all || attaching.drafts.drafts.value[chat] != null) return@collect
            val words = attaching.drafts.takeResult(chat)?.words().orEmpty()
            if (words.isNotEmpty()) emit(words)
        }
    }

    private val sentChannel = Channel<UploadId>(Channel.CONFLATED)

    /** The newest upload of a send: the chat goes to it once it is back on screen. */
    val sentLast: Flow<UploadId> = sentChannel.receiveAsFlow()

    /** The text a pick took along, until its draft is there. */
    private var taken: String? = null

    fun setHd(on: Boolean) = attaching.hd.set(on)

    /** Files to send: they go to the send preview, with the field's text and reply. */
    fun picked(sources: List<String>, origin: SendOrigin, done: () -> Unit = {}) {
        if (sources.isEmpty()) return done()
        val (typed, reply) = composer.forMedia()
        taken = typed
        attaching.drafts.add(chat, sources, origin, typed, reply, done)
        composer.attach(null)
    }

    /** A text that was sent, or changed, while its files were still being read is no caption any more. */
    suspend fun followPicks() {
        attaching.drafts.drafts.collect { all ->
            val typed = taken ?: return@collect
            val first = all[chat]?.items?.firstOrNull() ?: return@collect
            taken = null
            if (typed.isNotBlank() && composer.forMedia().first != typed) attaching.drafts.caption(chat, first.id, "")
        }
    }

    /** After each send: the field lets go of what went with it, and [toNewest] has the window hold the newest. */
    suspend fun followSent(toNewest: () -> Unit) {
        attaching.sent.waiting.collect { all ->
            if (chat !in all) return@collect
            val sent = attaching.sent.take(chat) ?: return@collect
            composer.wentOut(sent.typed, sent.replyId)
            toNewest()
            sent.last?.let { sentChannel.trySend(it) }
        }
    }
}
