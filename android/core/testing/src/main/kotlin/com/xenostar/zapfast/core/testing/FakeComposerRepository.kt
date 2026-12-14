package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.SendRefusal
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A scripted composer repository for JVM tests (change 018): it records what was asked and plays back answers. */
class FakeComposerRepository(override val startedAtMs: Long = 0L) : ComposerRepository {
    /** One record per call, in order. */
    sealed interface Call {
        data class Send(val chat: ChatId, val text: String, val quoteId: String?, val card: LinkCard?) : Call

        data class Edit(val chat: ChatId, val id: String, val text: String) : Call

        data class Composing(val chat: ChatId, val on: Boolean) : Call

        data class FetchPreview(val url: String) : Call

        data class SaveDraft(val chat: ChatId, val text: String) : Call
    }

    val calls = mutableListOf<Call>()

    /** What `send` returns: false as when the core is not running. */
    var running = true

    val claims = mutableListOf<ChatId>()
    val handed = mutableMapOf<MessageRef, Long>()

    override val drafts = MutableStateFlow<Map<ChatId, String>>(emptyMap())
    override val refusals = MutableSharedFlow<SendRefusal>(extraBufferCapacity = 16)
    override val waiting = MutableStateFlow<Set<MessageRef>?>(emptySet())
    override val previews = MutableSharedFlow<PreviewAnswer>(extraBufferCapacity = 16)
    override val previewsDisabled = MutableStateFlow(false)
    override val editFailures = MutableSharedFlow<EditFailure>(extraBufferCapacity = 16)
    override val blocked = MutableStateFlow<Set<String>>(emptySet())

    override fun send(chat: ChatId, text: String, quoteId: String?, card: LinkCard?): Boolean {
        if (!running) return false
        calls += Call.Send(chat, text, quoteId, card)
        return true
    }

    override fun edit(chat: ChatId, id: String, text: String) {
        calls += Call.Edit(chat, id, text)
    }

    override fun composing(chat: ChatId, on: Boolean) {
        calls += Call.Composing(chat, on)
    }

    override fun fetchPreview(url: String) {
        calls += Call.FetchPreview(url)
    }

    override fun saveDraft(chat: ChatId, text: String) {
        calls += Call.SaveDraft(chat, text)
        drafts.update { if (text.isBlank()) it - chat else it + (chat to text) }
    }

    override fun claim(chat: ChatId) {
        claims += chat
    }

    override fun release(chat: ChatId) {
        claims -= chat
    }

    override fun handedAtMs(ref: MessageRef): Long? = handed[ref]
}
