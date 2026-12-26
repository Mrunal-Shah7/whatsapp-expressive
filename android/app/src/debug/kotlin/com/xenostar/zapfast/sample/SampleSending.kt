package com.xenostar.zapfast.sample

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.xenostar.zapfast.core.designsystem.component.AttachActions
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.feature.conversation.send.SendCallbacks
import com.xenostar.zapfast.feature.conversation.send.SendPage
import com.xenostar.zapfast.feature.conversation.send.SendScreen
import com.xenostar.zapfast.feature.conversation.send.SendUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STATE_MS = 700L
private const val PERCENT_STEP = 10
private const val PERCENT_MS = 150L
private const val DONE = 100
private const val WIDE = 1200
private const val HIGH = 900
private const val VIDEO_SECONDS = 4
private const val DOCUMENT_BYTES = 2_400_000L

/**
 * Sending made-up files in a sample chat (change 028): whatever the sheet's button, the same photo, video and document
 * are picked. Nothing leaves the phone; [arrived] puts what "was sent" among the messages.
 */
// Its functions are what can be done with files, one each.
@Suppress("TooManyFunctions")
internal class SampleSending(
    private val chat: ChatId,
    private val picks: () -> List<SendPage>,
    private val arrived: (id: String, content: MessageContent) -> Unit
) {
    var uploads by mutableStateOf(emptyList<PendingUpload>())
        private set

    /** The send preview, while it is open. */
    var preview by mutableStateOf<SendUiState?>(null)
        private set
    var hd by mutableStateOf(false)
    private var captions = emptyMap<String, TextFieldValue>()
    private var made = 0

    fun pick(typed: String) {
        val items = picks()
        val first = items.firstOrNull() ?: return
        captions = mapOf(first.id to TextFieldValue(typed, TextRange(typed.length)))
        preview = SendUiState(title = "Maya Rodriguez", avatarId = chat.value, showsHd = true, canSend = true)
        show(items, first.id)
    }

    private fun show(items: List<SendPage>, current: String) {
        preview = if (items.isEmpty()) {
            null
        } else {
            preview?.copy(
                items = items,
                current = current,
                caption = captions[current] ?: TextFieldValue(""),
                hd = hd,
                showsViewOnce = items.singleOrNull()?.kind == UploadKind.Photo
            )
        }
    }

    fun close() {
        preview = null
    }

    /** What the owner does on the preview; [onSend] is called once it is closed. */
    fun callbacks(onSend: (List<PendingUpload>) -> Unit) = SendCallbacks(
        onClose = { preview = preview?.copy(discarding = true) },
        onKeep = { preview = preview?.copy(discarding = false) },
        onDiscard = ::close,
        onShow = { id -> preview?.let { show(it.items, id) } },
        onCaption = { id, value ->
            captions = captions + (id to value)
            preview?.let { show(it.items, it.current) }
        },
        onHd = {
            hd = !hd
            preview = preview?.copy(hd = hd)
        },
        onViewOnce = { preview = preview?.let { it.copy(viewOnce = !it.viewOnce) } },
        onRemove = { id -> preview?.let { remove(it.items, id) } },
        onSend = {
            val new = preview?.items.orEmpty().map { upload(it, UploadState.Waiting, captions[it.id]?.text) }
            uploads = uploads + new
            close()
            onSend(new)
            true
        }
    )

    private fun remove(items: List<SendPage>, id: String) {
        val at = items.indexOfFirst { it.id == id }
        val left = items.filterNot { it.id == id }
        show(left, left.getOrNull(at.coerceAtMost(left.lastIndex))?.id.orEmpty())
    }

    /** Every state an upload can be in, one bubble each. */
    fun showStates() {
        val picks = picks().ifEmpty { return }
        uploads = listOf(
            UploadState.Sending("none"),
            UploadState.Uploading(percent = 40),
            UploadState.Preparing,
            UploadState.Waiting,
            UploadState.WaitingForConnection,
            UploadState.Failed(UploadFailure.Network)
        ).mapIndexed { index, state -> upload(picks[index % picks.size], state, null) }
    }

    fun cancel(id: UploadId) {
        uploads = uploads.filterNot { it.id == id }
    }

    /** Takes [id] through its states, to its message; it ends where the owner cancels it. */
    suspend fun carry(id: UploadId) {
        move(id, UploadState.Preparing)
        delay(STATE_MS)
        for (percent in 0..DONE step PERCENT_STEP) {
            move(id, UploadState.Uploading(percent))
            delay(PERCENT_MS)
        }
        val upload = uploads.firstOrNull { it.id == id } ?: return
        val message = "sent-${id.value}"
        move(id, UploadState.Sending(message))
        delay(STATE_MS)
        arrived(message, content(upload))
    }

    private fun move(id: UploadId, state: UploadState) {
        uploads = uploads.map { if (it.id == id) it.copy(state = state) else it }
    }

    private fun upload(page: SendPage, state: UploadState, caption: String?) = PendingUpload(
        id = UploadId("sample${made++}"),
        chat = chat,
        kind = page.kind,
        media = UploadMedia(
            mime = when (page.kind) {
                UploadKind.Photo -> "image/jpeg"
                UploadKind.Video -> "video/mp4"
                UploadKind.Document -> "application/pdf"
                UploadKind.Voice -> "audio/ogg"
            },
            sizeBytes = page.sizeBytes,
            fileName = page.name,
            width = WIDE.takeIf { page.kind != UploadKind.Document },
            height = HIGH.takeIf { page.kind != UploadKind.Document },
            seconds = VIDEO_SECONDS.takeIf { page.kind == UploadKind.Video },
            previewPath = page.picture
        ),
        caption = caption?.ifBlank { null },
        replies = false,
        viewOnce = false,
        hd = hd,
        state = state,
        sentAtMs = SampleChats.NOW.toEpochMilli()
    )

    private fun content(upload: PendingUpload): MessageContent {
        val media = upload.media
        val kind = when (upload.kind) {
            UploadKind.Photo -> MediaKind.Photo
            UploadKind.Video -> MediaKind.Video
            UploadKind.Document -> MediaKind.Document
            UploadKind.Voice -> MediaKind.Voice
        }
        val attachment = Attachment(
            mime = media.mime,
            sizeBytes = media.sizeBytes,
            width = media.width,
            height = media.height,
            seconds = media.seconds,
            fileName = media.fileName,
            pages = null,
            path = media.previewPath,
            preview = null
        )
        return MessageContent.Media(kind, attachment, upload.caption)
    }
}

/** What stands in for the phone's picker, its files app and its camera. */
internal fun SampleConversation.attachActions() = AttachActions(
    hd = sending.hd,
    onHd = { sending.hd = it },
    onGallery = ::pick,
    onDocument = ::pick,
    onPhoto = ::pick,
    onVideo = ::pick
)

/** The send preview over the chat, while it is open. */
@Composable
internal fun SampleSendPreview(chat: SampleConversation) {
    val scope = rememberCoroutineScope()
    val state = chat.sending.preview ?: return
    SendScreen(
        state,
        chat.sending.callbacks { new ->
            chat.clear()
            scope.launch { new.forEach { chat.sending.carry(it.id) } }
        },
        Modifier.fillMaxSize()
    )
}

/** The made-up files of the host, as they were picked. */
internal fun SampleFiles.picks(): List<SendPage> = listOf(
    page("photo", UploadKind.Photo, album.first().path.orEmpty(), album.first().path),
    page("video", UploadKind.Video, video.path.orEmpty(), album[1].path),
    page("document", UploadKind.Document, "", null)
)

private fun page(id: String, kind: UploadKind, source: String, picture: String?) = SendPage(
    id = id,
    kind = kind,
    source = source,
    picture = picture,
    name = "Trail map.pdf".takeIf { kind == UploadKind.Document },
    sizeBytes = DOCUMENT_BYTES,
    tooLarge = false
)
