package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** A media repository whose states the test sets; it records what it was asked (change 019). */
class FakeMediaRepository : MediaRepository {
    override val states = MutableStateFlow<Map<MediaKey, DownloadState>>(emptyMap())
    override val saved = MutableSharedFlow<Pair<MediaKey, String>>(extraBufferCapacity = 16)
    override val gone = MutableSharedFlow<MediaGone>(extraBufferCapacity = 16)

    val downloads = mutableListOf<Pair<MediaKey, Boolean>>()
    val cancels = mutableListOf<MediaKey>()
    val shown = mutableListOf<Pair<ChatId, List<String>>>()
    val opened = mutableListOf<ChatId>()
    val missing = mutableListOf<Pair<MediaKey, String>>()

    override fun download(key: MediaKey, manual: Boolean) {
        downloads += key to manual
    }

    override fun cancel(key: MediaKey) {
        cancels += key
    }

    override fun shown(chat: ChatId, messages: List<ChatMessage>) {
        shown += chat to messages.map { it.id }
    }

    override fun chatOpened(chat: ChatId) {
        opened += chat
    }

    override fun fileMissing(key: MediaKey, path: String) {
        missing += key to path
    }
}
