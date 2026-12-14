package com.xenostar.zapfast.core.bridge

import android.util.Log
import com.xenostar.zapfast.core.model.Attachment
import com.xenostar.zapfast.core.model.ChatActivity
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.CodeRefresh
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ContentKind
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.LinkCard
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MediaKind
import com.xenostar.zapfast.core.model.MentionRef
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.PairingCode
import com.xenostar.zapfast.core.model.PairingQr
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.Preview
import com.xenostar.zapfast.core.model.Quote
import com.xenostar.zapfast.core.model.Reaction
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.model.Refusal
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import uniffi.zapfast_ffi.EventSink
import uniffi.zapfast_ffi.FfiChat
import uniffi.zapfast_ffi.FfiChatActivity
import uniffi.zapfast_ffi.FfiChatKind
import uniffi.zapfast_ffi.FfiCommand
import uniffi.zapfast_ffi.FfiContact
import uniffi.zapfast_ffi.FfiContent
import uniffi.zapfast_ffi.FfiContentKind
import uniffi.zapfast_ffi.FfiDownloadFailure
import uniffi.zapfast_ffi.FfiEvent
import uniffi.zapfast_ffi.FfiLastMessage
import uniffi.zapfast_ffi.FfiLinkCard
import uniffi.zapfast_ffi.FfiLinkStatus
import uniffi.zapfast_ffi.FfiMediaKind
import uniffi.zapfast_ffi.FfiMessage
import uniffi.zapfast_ffi.FfiReceipt
import uniffi.zapfast_ffi.FfiRefusal

/** A conversation event as the app's own type (change 016); null for any other event. */
internal fun FfiEvent.toConversationEvent(): ConversationEvent? = when (this) {
    is FfiEvent.Messages -> ConversationEvent.Page(ChatId(chat), messages.map { it.toModel() }, older, complete)
    is FfiEvent.MessageUpdated -> ConversationEvent.Updated(ChatId(message.chat), message.toModel())
    is FfiEvent.MessageRemoved -> ConversationEvent.Removed(ChatId(chat), id)
    is FfiEvent.ChatCleared -> ConversationEvent.Cleared(ChatId(chat), throughMs)
    is FfiEvent.OlderFetched -> ConversationEvent.Older(ChatId(chat), more, silent)
    is FfiEvent.Downloaded -> path?.let { ConversationEvent.FileSaved(ChatId(chat), message, it) }
    else -> null
}

/** A download's progress or end as the app's own type (change 019); null for any other event. */
internal fun FfiEvent.toMediaEvent(): MediaEvent? = when (this) {
    is FfiEvent.DownloadProgress -> MediaEvent.Progress(MediaKey(ChatId(chat), message), percent.toInt())

    is FfiEvent.Downloaded -> {
        val key = MediaKey(ChatId(chat), message)
        val saved = path
        if (saved != null) MediaEvent.Done(key, saved) else MediaEvent.Failed(key, failure.toModel())
    }

    else -> null
}

private fun FfiDownloadFailure?.toModel(): DownloadFailure = when (this) {
    FfiDownloadFailure.UNAVAILABLE -> DownloadFailure.Unavailable
    FfiDownloadFailure.CANCELLED -> DownloadFailure.Cancelled
    FfiDownloadFailure.STORAGE_FULL -> DownloadFailure.StorageFull
    FfiDownloadFailure.OTHER, null -> DownloadFailure.Other
}

internal fun FfiMessage.toModel(): ChatMessage = ChatMessage(
    id = id,
    chat = ChatId(chat),
    sender = sender,
    senderName = senderName,
    fromMe = fromMe,
    timeMs = timeMs,
    content = content.toModel(),
    receipt = receipt.toModel(),
    quote = quote?.let { Quote(it.id, it.sender, it.senderName, it.summary, it.kind?.toModel()) },
    reactions = reactions.map { Reaction(it.sender, it.fromMe, it.emoji) },
    edited = edited,
    forwarded = forwarded,
    mentions = mentions.map { MentionRef(it.user, it.id) },
    emojiOnly = emojiOnly
)

internal fun FfiContent.toModel(): MessageContent = when (this) {
    is FfiContent.Text -> MessageContent.Text(text, preview?.toModel())

    is FfiContent.Interactive -> MessageContent.Interactive(text)

    is FfiContent.Labelled -> MessageContent.Labelled(kind?.toModel(), label, caption, phoneOnly)

    FfiContent.Deleted -> MessageContent.Deleted

    is FfiContent.Timer -> MessageContent.Timer(seconds.toInt(), duration)

    is FfiContent.Call -> MessageContent.Call(video, missed, length)

    is FfiContent.Media -> MessageContent.Media(
        kind = kind.toModel(),
        attachment = Attachment(
            mime = mime,
            sizeBytes = size.toLong(),
            width = width?.toInt(),
            height = height?.toInt(),
            seconds = seconds?.toInt(),
            fileName = fileName,
            pages = pages?.toInt(),
            path = path,
            preview = preview?.let { Preview(it) }
        ),
        caption = caption
    )
}

private fun FfiMediaKind.toModel(): MediaKind = when (this) {
    FfiMediaKind.PHOTO -> MediaKind.Photo
    FfiMediaKind.VIDEO -> MediaKind.Video
    FfiMediaKind.GIF -> MediaKind.Gif
    FfiMediaKind.DOCUMENT -> MediaKind.Document
}

internal fun FfiContact.toModel(): Contact = Contact(id, fullName, firstName, pushName)

/** A link's card (change 018). */
internal fun FfiLinkCard.toModel(): LinkCard = LinkCard(url, title, description, thumbnail)

/** The composer's card as the core's (change 018), for `FfiCommand.SendText`. */
fun LinkCard.toFfi(): FfiLinkCard = FfiLinkCard(url, title, description, thumbnail)

internal fun FfiEvent.SendRefused.toModel(): SendRefusal = SendRefusal(ChatId(chat), text, quoteId, reason.toModel())

internal fun FfiRefusal.toModel(): Refusal = when (this) {
    FfiRefusal.BLOCKED -> Refusal.Blocked
    FfiRefusal.QUOTE_UNAVAILABLE -> Refusal.QuoteUnavailable
    FfiRefusal.READ_ONLY -> Refusal.ReadOnly
    FfiRefusal.OTHER -> Refusal.Other
}
