package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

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

    /** Albums asked for, by chat and `around`. */
    val albums = mutableListOf<Pair<ChatId, String?>>()

    /** The page each album request answers with, by `around`; none answers with nothing. */
    val albumPages = mutableMapOf<String?, List<AlbumItem>>()

    override fun album(chat: ChatId, around: String?): Flow<AlbumPage> {
        albums += chat to around
        val items = albumPages[around] ?: return emptyFlow()
        return flowOf(AlbumPage(chat, around, items))
    }

    override fun download(key: MediaKey, manual: Boolean) {
        downloads += key to manual
    }

    /** What [fetch] was asked for, and what it answers. */
    val fetches = mutableListOf<Pair<MediaKey, Boolean>>()
    var fetched: suspend (MediaKey, Boolean) -> String? = { _, _ -> null }

    override suspend fun fetch(key: MediaKey, background: Boolean): String? {
        fetches += key to background
        return fetched(key, background)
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
