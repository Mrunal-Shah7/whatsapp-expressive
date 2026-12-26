package com.xenostar.zapfast.feature.mediaviewer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ActionFailure
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.ConversationRepository
import com.xenostar.zapfast.core.data.Deletable
import com.xenostar.zapfast.core.data.ForwardRepository
import com.xenostar.zapfast.core.data.LinkRepository
import com.xenostar.zapfast.core.data.MessageActionsRepository
import com.xenostar.zapfast.core.data.Names
import com.xenostar.zapfast.core.data.PictureInPicture
import com.xenostar.zapfast.core.data.ReplyRequests
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.forEveryone
import com.xenostar.zapfast.core.data.media.FileOpener
import com.xenostar.zapfast.core.data.media.FileSharer
import com.xenostar.zapfast.core.data.media.Handover
import com.xenostar.zapfast.core.data.media.MediaGone
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.media.MediaSaver
import com.xenostar.zapfast.core.data.media.SaveResult
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.SoundOwner
import com.xenostar.zapfast.core.data.writable
import com.xenostar.zapfast.core.model.AlbumItem
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.ForwardRequest
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.ViewerRequest
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.core.model.isSound
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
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
    val sizeBytes: Long = 0L,
    val fromMe: Boolean = false,
    /** WhatsApp has the message (change 022). */
    val settled: Boolean = true,
    val starred: Boolean = false,
    /** A copy of it will carry "Forwarded", as far as the app knows (change 022). */
    val labelled: Boolean = false
) {
    override fun toString(): String = "ViewerItem(kind=$kind, downloaded=${path != null})"
}

/** The viewer's state: its items, oldest first, and the one shown. Empty items close it. */
data class ViewerUiState(
    val items: List<ViewerItem> = emptyList(),
    val current: String? = null,
    val downloads: Map<String, DownloadState> = emptyMap(),
    val closed: Boolean = false,
    /** The chat can be written to (change 022). */
    val canReply: Boolean = false,
    val online: Boolean = false,
    /** The question before deleting the shown item: whether it can be for everyone. Null while it is not asked. */
    val deleting: Boolean? = null
)

/**
 * The full-screen viewer (plan 019, "Viewer view model"). A single request shows the opened item alone, from the
 * conversation's window; otherwise the chat's album around it, extended at either end as the owner nears it.
 */
// The viewer's actions, one function each.
@Suppress("TooManyFunctions")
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
    chats: ChatRepository,
    composers: ComposerRepository,
    link: LinkRepository,
    private val actions: MessageActionsRepository,
    private val replies: ReplyRequests,
    private val forwards: ForwardRepository,
    private val clock: Clock,
    private val opener: FileOpener,
    private val sharer: FileSharer,
    private val saver: MediaSaver,
    private val sound: AppSound,
    @ApplicationContext context: Context
) : ViewModel() {
    /** Another sound has started: a voice note from the notification's button, say. */
    val quiet: Flow<Unit> = sound.owner.filter { it != null && it !is SoundOwner.Video }.map { }

    /** The video [id] is heard, or is not any more. */
    fun onSounding(id: String, on: Boolean) {
        val own = SoundOwner.Video(MediaKey(request.chat, id))
        if (on) sound.claim(own) else sound.release(own)
    }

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
    private val asking = MutableStateFlow<String?>(null)
    private val noticeChannel = Channel<Int>(Channel.BUFFERED)

    /** Strings to show at the bottom, each something that did not work. */
    val notices: Flow<Int> = noticeChannel.receiveAsFlow()
    private val forwardChannel = Channel<ForwardRequest>(Channel.BUFFERED)

    /** What the owner chose to forward: the picker opens for it. */
    val forwarding: Flow<ForwardRequest> = forwardChannel.receiveAsFlow()
    private val savedChannel = Channel<String>(Channel.BUFFERED)

    /** A file was saved to the phone: the folder it is in. */
    val saved: Flow<String> = savedChannel.receiveAsFlow()
    private val saving = mutableSetOf<String>()
    private val sentChannel = Channel<Int>(Channel.BUFFERED)

    /** A forward from this chat ended, the chat's own ones too: how many messages did not go. */
    val forwarded: Flow<Int> = sentChannel.receiveAsFlow()

    private val online: Flow<Boolean> =
        link.state.map { (it as? CoreState.Running)?.link == LinkStatus.Connected }.distinctUntilChanged()
    private val writable: Flow<Writable> =
        combine(chats.chats, composers.blocked) { list, blocked ->
            writable(list?.firstOrNull { it.id == request.chat }, blocked)
        }.distinctUntilChanged()

    private val viewed: Flow<ViewerUiState> =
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
        }

    val state: StateFlow<ViewerUiState> =
        combine(viewed, actions.stars, writable, online, asking) { shown, stars, write, connected, asked ->
            val starred = stars[request.chat].orEmpty()
            shown.copy(
                items = shown.items.map { it.copy(starred = it.id in starred) },
                canReply = write == Writable.Yes,
                online = connected,
                deleting = shown.items.firstOrNull { it.id == asked }?.let { it.canGoForEveryone(write) }
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            ViewerUiState(current = request.messageId)
        )

    private fun ViewerItem.canGoForEveryone(write: Writable) =
        forEveryone(listOf(Deletable(fromMe, settled, timeMs)), write, clock.millis())

    init {
        viewModelScope.launch {
            actions.outcomes.collect { if (it.chat == request.chat && shownOnScreen.value) tell(it.failure.words()) }
        }
        viewModelScope.launch {
            // One that ended under the picker is told once the viewer is on screen again.
            combine(forwards.outcomes, shownOnScreen) { _, on -> on }.collect { on ->
                if (on) forwards.take(request.chat)?.let { sentChannel.trySend(it.failed) }
            }
        }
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
        sizeBytes = item.sizeBytes,
        fromMe = item.fromMe,
        labelled = !item.fromMe
    )

    private fun itemOf(message: ChatMessage, names: Names, savedPath: String?): ViewerItem? {
        val content =
            (message.content as? MessageContent.Media)
                ?.takeIf { it.kind != MediaKind.Document && !it.kind.isSound } ?: return null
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
            sizeBytes = attachment.sizeBytes,
            fromMe = message.fromMe,
            settled = message.settled,
            labelled = !message.fromMe || message.forwarded
        )
    }

    /** Stars the item, or takes its star. */
    fun star(item: ViewerItem) = whileOnline { actions.star(request.chat, listOf(item.id), on = !item.starred) }

    /** The chat under the viewer opens a reply to it, once the viewer is gone. */
    fun reply(item: ViewerItem) = replies.ask(MessageRef(request.chat, item.id))

    fun forward(item: ViewerItem) = whileOnline {
        forwardChannel.trySend(ForwardRequest(request.chat, listOf(item.id), item.labelled))
    }

    fun share(item: ViewerItem) {
        val path = item.path ?: return
        if (sharer.share(path, item.mime, item.fileName) != Handover.Chooser) tell(R.string.viewer_share_failed)
    }

    /** Copies it to the phone's own pictures or videos; a second tap meanwhile makes no second copy. */
    fun save(item: ViewerItem) {
        val path = item.path ?: return
        if (!saving.add(item.id)) return
        viewModelScope.launch {
            when (val result = saver.save(path, item.kind, item.fileName, item.mime, item.timeMs)) {
                is SaveResult.Saved -> savedChannel.trySend(result.folder)
                SaveResult.StorageFull -> tell(R.string.viewer_storage_full)
                SaveResult.Refused, SaveResult.Failed -> tell(R.string.viewer_save_failed)
            }
            saving -= item.id
        }
    }

    fun askDelete(item: ViewerItem) = whileOnline { asking.value = item.id }

    fun keep() {
        asking.value = null
    }

    fun deleteForMe() = delete { actions.deleteForMe(request.chat, listOf(it)) }

    /** The two days may have passed while the question stood there. */
    fun deleteForEveryone() {
        val item = state.value.items.firstOrNull { it.id == asking.value }
        val write = if (state.value.canReply) Writable.Yes else Writable.Left
        if (item != null && !item.canGoForEveryone(write)) {
            keep()
            tell(R.string.viewer_delete_late)
        } else {
            delete { actions.revoke(request.chat, listOf(it)) }
        }
    }

    private fun delete(act: (String) -> Unit) = whileOnline {
        asking.value?.let(act)
        keep()
    }

    /** Offline it says so, and closes the question, which would hide the words. */
    private fun whileOnline(act: () -> Unit) {
        if (state.value.online) return act()
        keep()
        tell(R.string.viewer_away)
    }

    private fun tell(words: Int) {
        noticeChannel.trySend(words)
    }

    private fun ActionFailure.words(): Int = when (this) {
        ActionFailure.Star -> R.string.viewer_star_failed
        ActionFailure.Unstar -> R.string.viewer_unstar_failed
        ActionFailure.DeleteUnconfirmed -> R.string.viewer_delete_unconfirmed
        ActionFailure.Revoke -> R.string.viewer_delete_everyone_failed
        ActionFailure.React -> R.string.viewer_react_failed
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
