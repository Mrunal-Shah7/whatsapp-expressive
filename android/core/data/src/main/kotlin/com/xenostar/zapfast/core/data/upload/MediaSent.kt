package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.UploadId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * What of the composer went out with photos: [typed] as a caption, and the reply [replyId]. [last] is the newest of the
 * uploads, which the chat shows at its bottom.
 */
data class SentMedia(val typed: String?, val replyId: String?, val last: UploadId? = null) {
    override fun toString(): String = "SentMedia(typed=${typed != null}, reply=${replyId != null})"
}

/** What the send preview tells the chat under it (change 028): its composer lets go of what went out. */
@Singleton
class MediaSent
@Inject
constructor() {
    private val told = MutableStateFlow<Map<ChatId, SentMedia>>(emptyMap())
    val waiting: StateFlow<Map<ChatId, SentMedia>> = told.asStateFlow()

    fun tell(chat: ChatId, sent: SentMedia) = told.update { it + (chat to sent) }

    /** For the chat itself, once. */
    fun take(chat: ChatId): SentMedia? = told.getAndUpdate { it - chat }[chat]
}
