package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.media.FileOpener
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.ViewerRequest
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One photo, video or GIF the viewer shows (spec 019, "Viewer"). */
data class ViewerItem(
    val id: String,
    val kind: MediaKind,
    val path: String?,
    val preview: Preview?,
    val mime: String,
    val fileName: String?,
    val caption: String?,
    val sender: String,
    val timeMs: Long,
    val width: Int?,
    val height: Int?,
    val sizeBytes: Long = 0L
) {
    override fun toString(): String = "ViewerItem(kind=$kind, downloaded=${path != null})"
}

/** The viewer's state: its items, oldest first, and the one shown. Empty items close it. */
data class ViewerUiState(
    val items: List<ViewerItem> = emptyList(),
    val current: String? = null,
    val downloads: Map<String, DownloadState> = emptyMap(),
    val closed: Boolean = false
)

/**
 * The full-screen viewer (plan 019, "Viewer view model"). A single request shows the opened item alone, from the
 * conversation's window; otherwise the chat's album around it, extended at either end as the owner nears it.
 */
@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel
@Suppress("LongParameterList")
@AssistedInject
constructor(
    @Assisted val request: ViewerRequest,
    conversations: ConversationRepository,
    private val media: MediaRepository,
    private val visibleChat: VisibleChat,
    private val pictureInPicture: PictureInPicture,
    private val opener: FileOpener,
    @ApplicationContext context: Context
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: ViewerRequest): ViewerViewModel
    }

    private val you = context.getString(R.string.viewer_you)
    private val unknown = context.getString(R.string.viewer_unknown)
    private val paths = MutableStateFlow<Map<String, String>>(emptyMap())
    private val gone = MutableStateFlow<Set<String>>(emptySet())
    private val shownOnScreen = MutableStateFlow(false)
    private val album = MutableStateFlow<List<AlbumItem>>(emptyList())
    private val currentId = MutableStateFlow(request.messageId)
    private val ended = mutableSetOf<Side>()
    private val loading = mutableSetOf<Side>()
    private var lastItems: List<String> = emptyList()

    val state: StateFlow<ViewerUiState> =
        combine(
            conversations.conversation(request.chat),
            conversations.contacts,
            conversations.ownIds,
            media.states,
            combine(paths, gone, album, currentId, ::Patches)
        ) { window, contacts, own, downloads, patches ->
            val names = Names(contacts, own, you, unknown)
            val message = window.messages.firstOrNull { it.id == request.messageId }
            val opened =
                message?.takeIf { it.id !in patches.removed }?.let { itemOf(it, names, patches.saved[it.id]) }
            val listed =
                patches.album.filter { it.id !in patches.removed }.map { itemOf(it, names, patches.saved[it.id]) }
            val items = if (opened == null || listed.any { it.id == opened.id }) {
                listed
            } else {
                (listed + opened).sortedBy { it.timeMs }
            }
            ViewerUiState(
                items = items,
                current = currentOf(items, patches.current),
                downloads = downloads.filterKeys { it.chat == request.chat }.mapKeys { it.key.id },
                closed = items.isEmpty() && (patches.removed.isNotEmpty() || (message != null && opened == null))
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            ViewerUiState(current = request.messageId)
        )

    init {
        if (!request.single) load(around = request.messageId, side = null)
        viewModelScope.launch {
            media.saved.collect { (key, path) -> if (key.chat == request.chat) paths.value += key.id to path }
        }
        viewModelScope.launch {
            media.gone.collect { event ->
                when (event) {
                    is MediaGone.Message -> if (event.key.chat == request.chat) gone.value += event.key.id

                    is MediaGone.Back -> if (event.key.chat == request.chat) gone.value -= event.key.id

                    is MediaGone.Cleared ->
                        if (event.chat ==
                            request.chat
                        ) {
                            gone.value +=
                                state.value.items.filter { it.timeMs <= event.throughMs }.map { it.id }
                        }
                }
            }
        }
        viewModelScope.launch {
            combine(shownOnScreen, pictureInPicture.active) { shown, pip -> shown && !pip }.collect { shown ->
                if (shown) {
                    visibleChat.show(
                        request.chat,
                        VisibleChat.VIEWER
                    )
                } else {
                    visibleChat.hide(request.chat, VisibleChat.VIEWER)
                }
            }
        }
    }

    /** The shown item; when it left, the one now at its place, or the last. */
    private fun currentOf(items: List<ViewerItem>, wanted: String): String? {
        val ids = items.map { it.id }
        val current = if (wanted in ids || ids.isEmpty()) {
            wanted.takeIf { ids.isNotEmpty() }
        } else {
            val was = lastItems.indexOf(wanted).coerceAtLeast(0)
            val next = lastItems.drop(was + 1).firstOrNull { it in ids }
            next ?: lastItems.take(was).lastOrNull { it in ids } ?: ids.first()
        }
        lastItems = ids
        return current
    }

    /** The pager settled on [id]: within [NEAR_END] of an end not yet reached, the album asks for more there. */
    fun pageShown(id: String) {
        currentId.value = id
        if (request.single) return
        val items = state.value.items
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        if (index < NEAR_END) load(items.first().id, Side.Start)
        if (index >= items.size - NEAR_END) load(items.last().id, Side.End)
    }

    private fun load(around: String, side: Side?) {
        if (side != null && (side in ended || !loading.add(side))) return
        viewModelScope.launch {
            media.album(request.chat, around).collect { page -> merge(page.items, side) }
            if (side != null) loading -= side
        }
    }

    private fun merge(page: List<AlbumItem>, side: Side?) {
        val before = album.value
        val merged = (before + page).associateBy { it.id }.values.sortedBy { it.timeMs }
        album.value = merged
        when (side) {
            Side.Start -> if (merged.firstOrNull()?.id == before.firstOrNull()?.id) ended += Side.Start
            Side.End -> if (merged.lastOrNull()?.id == before.lastOrNull()?.id) ended += Side.End
            null -> Unit
        }
    }

    private fun itemOf(item: AlbumItem, names: Names, savedPath: String?) = ViewerItem(
        id = item.id,
        kind = if (item.video) MediaKind.Video else MediaKind.Photo,
        path = savedPath ?: item.path,
        preview = item.preview,
        mime = item.mime,
        fileName = null,
        caption = item.caption,
        sender = if (item.fromMe) you else names.member(item.sender),
        timeMs = item.timeMs,
        width = item.width,
        height = item.height,
        sizeBytes = item.sizeBytes
    )

    private fun itemOf(message: ChatMessage, names: Names, savedPath: String?): ViewerItem? {
        val content =
            (message.content as? MessageContent.Media)?.takeIf { it.kind != MediaKind.Document } ?: return null
        val attachment = content.attachment
        return ViewerItem(
            id = message.id,
            kind = content.kind,
            path = savedPath ?: attachment.path,
            preview = attachment.preview,
            mime = attachment.mime,
            fileName = attachment.fileName,
            caption = content.caption,
            sender = if (message.fromMe) you else names.member(message.sender, message.senderName),
            timeMs = message.timeMs,
            width = attachment.width,
            height = attachment.height,
            sizeBytes = attachment.sizeBytes
        )
    }

    /** The viewer is resumed, focused and unlocked. */
    fun visible(on: Boolean) {
        shownOnScreen.value = on
    }

    /** A tap on an item not downloaded: downloads it by hand, or stops its running download. */
    fun download(id: String) {
        val key = MediaKey(request.chat, id)
        if (state.value.downloads[id] is DownloadState.Running) {
            media.cancel(key)
        } else {
            media.download(key, manual = true)
        }
    }

    /** Hands an item Coil or the player cannot show to another app; true when one took it. */
    fun openWith(item: ViewerItem): Boolean {
        val path = item.path ?: return false
        return when (opener.open(path, item.mime, item.fileName)) {
            Handover.Opened, Handover.Chooser -> true
            Handover.NoApp, Handover.Refused, Handover.Outside -> false
        }
    }

    override fun onCleared() {
        visibleChat.hide(request.chat, VisibleChat.VIEWER)
    }

    private enum class Side { Start, End }

    private class Patches(
        val saved: Map<String, String>,
        val removed: Set<String>,
        val album: List<AlbumItem>,
        val current: String
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NEAR_END = 3
    }
}
