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
    val height: Int?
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
 * The full-screen viewer (plan 019, "Viewer view model"). Until the chat's album arrives with the fork's change (plan
 * step 7), it shows the opened item alone, from the conversation's window.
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

    val state: StateFlow<ViewerUiState> =
        combine(
            conversations.conversation(request.chat),
            conversations.contacts,
            conversations.ownIds,
            media.states,
            combine(paths, gone) { p, g -> p to g }
        ) { window, contacts, own, downloads, (saved, removed) ->
            val names = Names(contacts, own, you, unknown)
            val message = window.messages.firstOrNull { it.id == request.messageId }
            val item = message?.takeIf { it.id !in removed }?.let { itemOf(it, names, saved[it.id]) }
            ViewerUiState(
                items = listOfNotNull(item),
                current = item?.id,
                downloads = downloads.filterKeys { it.chat == request.chat }.mapKeys { it.key.id },
                closed = message != null && item == null
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            ViewerUiState(current = request.messageId)
        )

    init {
        viewModelScope.launch {
            media.saved.collect { (key, path) -> if (key.chat == request.chat) paths.value += key.id to path }
        }
        viewModelScope.launch {
            media.gone.collect { event ->
                when (event) {
                    is MediaGone.Message -> if (event.key.chat == request.chat) gone.value += event.key.id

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
            height = attachment.height
        )
    }

    /** The viewer is resumed, focused and unlocked. */
    fun visible(on: Boolean) {
        shownOnScreen.value = on
    }

    /** Downloads an item from the viewer, by hand. */
    fun download(id: String) = media.download(MediaKey(request.chat, id), manual = true)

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

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
