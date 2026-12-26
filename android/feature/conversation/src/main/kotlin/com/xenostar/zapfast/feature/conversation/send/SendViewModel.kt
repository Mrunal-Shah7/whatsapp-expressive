package com.xenostar.zapfast.feature.conversation.send

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.ComposerRepository
import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.data.upload.SentMedia
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.data.writable
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CropFrame
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.Writable
import com.xenostar.zapfast.feature.conversation.ComposerController
import com.xenostar.zapfast.feature.conversation.attach.Attaching
import com.xenostar.zapfast.feature.conversation.attach.words
import com.xenostar.zapfast.feature.conversation.send.crop.CropUi
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One item of the send preview. [tooLarge]: a video that cannot go at its own size, while HD is on. */
data class SendPage(
    val id: String,
    val kind: UploadKind,
    val source: String,
    val picture: String?,
    val name: String?,
    val sizeBytes: Long,
    val tooLarge: Boolean,
    /** The page's picture of an edited photo. */
    val edited: String? = null,
    /** Its new pictures are on their way. */
    val editing: Boolean = false
) {
    override fun toString(): String = "SendPage(id=$id, kind=$kind, tooLarge=$tooLarge)"
}

data class SendUiState(
    val title: String = "",
    val avatarId: String = "",
    val items: List<SendPage> = emptyList(),
    val current: String = "",
    /** The current item's. */
    val caption: TextFieldValue = TextFieldValue(""),
    val reply: DraftReply? = null,
    val hd: Boolean = false,
    val showsHd: Boolean = false,
    val showsViewOnce: Boolean = false,
    val viewOnce: Boolean = false,
    val canSend: Boolean = false,
    val origin: SendOrigin = SendOrigin.Gallery,
    val discarding: Boolean = false,
    /** The photo in the crop editor, while that is open. */
    val crop: CropUi? = null
) {
    /** Cropping is for photos, one edit at a time. */
    val showsCrop: Boolean
        get() = items.firstOrNull { it.id == current }.let { it?.kind == UploadKind.Photo && !it.editing }

    /** How many more fit. */
    val room: Int get() = SendRules.MAX_ITEMS - items.size

    override fun toString(): String = "SendUiState(items=${items.size}, hd=$hd, viewOnce=$viewOnce, canSend=$canSend)"
}

sealed interface SendEffect {
    /** Sent, discarded or gone: the screen closes. */
    data object Leave : SendEffect

    /** Something did not work, or was left out: a string for each sentence. */
    data class Said(val words: List<Int>) : SendEffect
}

/** What a chat is about to be sent (spec 028, "The send preview"). Nothing goes out before Send. */
// One function for each thing the owner does on the screen.
@Suppress("TooManyFunctions")
@HiltViewModel(assistedFactory = SendViewModel.Factory::class)
class SendViewModel
@AssistedInject
constructor(
    @Assisted chatId: String,
    private val attaching: Attaching,
    private val uploads: UploadRepository,
    chats: ChatRepository,
    composer: ComposerRepository
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(chatId: String): SendViewModel
    }

    private val chat = ChatId(chatId)
    private val drafts = attaching.drafts
    val camera: CameraFiles = attaching.camera

    /** The captions as the field has them, with its cursor; the draft has their text. */
    private val captions = MutableStateFlow<Map<String, TextFieldValue>>(emptyMap())
    private val discarding = MutableStateFlow(false)
    private val crop = MutableStateFlow<CropUi?>(null)

    /** Left, or about to: the screen takes taps until it is gone, and a second one must not send again. */
    private var over = false
    private val effectChannel = Channel<SendEffect>(Channel.BUFFERED)
    val effects: Flow<SendEffect> = effectChannel.receiveAsFlow()

    /** What the screen shows; the draft's last state while the screen leaves. */
    private var last = SendUiState()

    private val about: Flow<Pair<ChatSummary?, Set<String>>> =
        combine(chats.chats.map { list -> list?.firstOrNull { it.id == chat } }, composer.blocked) { s, b -> s to b }

    val state: StateFlow<SendUiState> =
        combine(drafts.drafts, attaching.hd.hd, about, captions, combine(discarding, crop, ::Pair)) {
                all,
                hd,
                (summary, blocked),
                texts,
                (ask, cropped)
            ->
            val draft = all[chat] ?: return@combine last.copy(canSend = false, discarding = false, crop = null)
            shown(draft, hd, summary, blocked, texts).copy(discarding = ask, crop = cropped).also { last = it }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SendUiState())

    init {
        viewModelScope.launch { drafts.drafts.collect { if (chat !in it) leave() } }
        viewModelScope.launch {
            drafts.results.collect { all ->
                if (chat !in all || drafts.drafts.value[chat] == null) return@collect
                val words = drafts.takeResult(chat)?.words().orEmpty()
                if (words.isNotEmpty()) effectChannel.trySend(SendEffect.Said(words))
            }
        }
    }

    private fun shown(
        draft: SendDraft,
        hd: Boolean,
        summary: ChatSummary?,
        blocked: Set<String>,
        texts: Map<String, TextFieldValue>
    ): SendUiState {
        val items = draft.items.map { it.item }
        val pages = draft.items.map { one ->
            val item = one.item
            val kind = SendRules.kindOf(item)
            SendPage(
                one.id,
                kind,
                item.source,
                one.thumbnail,
                item.fileName,
                item.sizeBytes,
                tooLarge = SendRules.blocksSend(listOf(item), hd),
                edited = one.large,
                editing = one.editing
            )
        }
        val current = draft.items.firstOrNull { it.id == draft.current }
        return SendUiState(
            title = summary?.name.orEmpty(),
            avatarId = chat.value,
            items = pages,
            current = draft.current,
            caption = texts[draft.current] ?: field(current?.item?.caption.orEmpty()),
            reply = draft.reply,
            hd = hd,
            showsHd = pages.any { it.kind != UploadKind.Document },
            showsViewOnce = SendRules.viewOnceAllowed(items),
            viewOnce = draft.viewOnce,
            canSend = !draft.adding && !SendRules.blocksSend(items, hd) && writable(summary, blocked) == Writable.Yes,
            origin = draft.origin
        )
    }

    private fun field(text: String) = TextFieldValue(text, TextRange(text.length))

    fun onShow(id: String) = drafts.show(chat, id)

    /** [id] is the item the field was for: the page may have turned since. */
    fun onCaption(id: String, value: TextFieldValue) {
        val capped = ComposerController.cap(value)
        captions.update { it + (id to capped) }
        drafts.caption(chat, id, capped.text)
    }

    fun onHd() = attaching.hd.set(!attaching.hd.hd.value)

    fun onViewOnce() = drafts.viewOnce(chat, !state.value.viewOnce)

    /** Opens the crop editor on the current photo, with its last edit. */
    fun onCrop() {
        val item = drafts.drafts.value[chat]?.let { draft -> draft.items.firstOrNull { it.id == draft.current } }
        val photo = item?.takeIf { !it.editing && SendRules.kindOf(it.item) == UploadKind.Photo }
        if (over || photo == null) return
        crop.value = CropUi(photo.id, photo.item.source, CropFrame.of(photo.item.edit))
    }

    fun onCropFrame(frame: CropFrame) = crop.update { it?.copy(frame = frame) }

    fun onCropCancel() {
        crop.value = null
    }

    fun onCropDone() {
        val done = crop.value ?: return
        crop.value = null
        drafts.edit(chat, done.id, done.frame.toEdit())
    }

    fun onRemove(id: String) = drafts.remove(chat, id)

    fun onPicked(sources: List<String>, origin: SendOrigin) {
        if (!over) drafts.add(chat, sources, origin)
    }

    fun onProblem(words: Int) {
        effectChannel.trySend(SendEffect.Said(listOf(words)))
    }

    fun onClose() {
        if (!over) discarding.value = true
    }

    fun onKeep() {
        discarding.value = false
    }

    fun onDiscard() {
        discarding.value = false
        drafts.discard(chat)
        leave()
    }

    /** True when handed over, null when there is nothing to do. */
    fun onSend(): Boolean? {
        val draft = (if (over || !state.value.canSend) null else drafts.take(chat)) ?: return null
        val items = draft.items.map { one ->
            one.item.copy(caption = one.item.caption?.trim()?.takeIf { it.isNotEmpty() })
        }
        val hd = attaching.hd.hd.value
        val ids = uploads.send(SendBatch(chat, items, draft.reply?.id, draft.viewOnce, hd, held = true))
        attaching.sent.tell(chat, SentMedia(draft.typed, draft.reply?.id, ids.lastOrNull()))
        leave()
        return true
    }

    private fun leave() {
        if (over) return
        over = true
        effectChannel.trySend(SendEffect.Leave)
    }
}
