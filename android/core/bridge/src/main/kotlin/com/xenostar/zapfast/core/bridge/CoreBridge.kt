package com.xenostar.zapfast.core.bridge

import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Contact
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.EditFailure
import com.xenostar.zapfast.core.model.ForwardLimit
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MessageReceipts
import com.xenostar.zapfast.core.model.MessageRef
import com.xenostar.zapfast.core.model.PinEvent
import com.xenostar.zapfast.core.model.Presence
import com.xenostar.zapfast.core.model.PreviewAnswer
import com.xenostar.zapfast.core.model.SendRefusal
import com.xenostar.zapfast.core.model.StarEvent
import com.xenostar.zapfast.core.model.SyncState
import com.xenostar.zapfast.core.model.TypingEvent
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.VoiceSpeed
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import uniffi.zapfast_ffi.FfiCommand

/** What became of handing a recording to the core (change 029). */
enum class VoiceSendResult { Sent, Unreadable, NotRunning }

/**
 * The one owner of the core in the app (TRD §6.3, changes 004 and 006). `state` keeps the latest state, so a screen
 * that comes back shows it at once; `errors` carries the core's error messages.
 */
interface CoreBridge {
    val state: StateFlow<CoreState>
    val errors: SharedFlow<String>

    /** The history sync's state (change 007); back to its default when the core stops. */
    val sync: StateFlow<SyncState>

    /** The linked account's phone number, digits only, once the core knows it; never logged (PRD F-SEC-8). */
    val ownNumber: StateFlow<String?>

    /**
     * The listed chats by id (change 015), folded from the core's events since it started; null until its first list,
     * and again once it stops or the link becomes unlinked or logged out. Unordered: the repository orders them.
     */
    val chats: StateFlow<Map<ChatId, ChatSummary>?>

    /** Typing and recording starts and stops, as they come; not kept. */
    val typing: SharedFlow<TypingEvent>

    /**
     * The core's conversation events, in order (change 016). Not replayed: a repository collects it from its creation,
     * in the application scope, so none is lost. Emitting suspends the bridge's event thread while the buffer is full.
     */
    val conversation: SharedFlow<ConversationEvent>

    /**
     * Attachment downloads' progress and ends (change 019), in order; a saved file also reaches [conversation] as
     * `FileSaved`. Not replayed, like [conversation].
     */
    val media: SharedFlow<MediaEvent>

    /**
     * What becomes of the files sent with `SendUpload` (change 028), in order; each ends in exactly one `Sent`,
     * `Cancelled` or `Failed` while the core runs. Not replayed, like [conversation].
     */
    val uploads: SharedFlow<UploadEvent>

    /** Album pages, each answering one `LoadAlbum` (change 019). Not replayed. */
    val album: SharedFlow<AlbumPage>

    /** Contacts' names by id, merged as the core learns them; empty once the core stops or the link is lost. */
    val contacts: StateFlow<Map<String, Contact>>

    /** Contacts' presence by id, as the core reports it; empty once the core stops or the link is lost. */
    val presence: StateFlow<Map<String, Presence>>

    /** The account's own ids (its phone id and, when known, its privacy id); empty until the core knows them. */
    val ownIds: StateFlow<Set<String>>

    /** The account's profile name (change 022); null until the core knows it, and once it stops or the link is lost. */
    val ownName: StateFlow<String?>

    /** Stars, in order (change 022). Not replayed, like [conversation]. */
    val stars: SharedFlow<StarEvent>

    /** Pins, in order (change 022). Not replayed: a chat's come as it opens, and when asked for. */
    val pins: SharedFlow<PinEvent>

    /** Own reactions that did not reach WhatsApp; the message shows the earlier one again by then. Not replayed. */
    val reactionFailures: SharedFlow<MessageRef>

    /** Answers to `ForwardLimit`; not replayed. */
    val forwardLimits: SharedFlow<ForwardLimit>

    /** The receipts of the message asked for with `WatchReceipts`; not replayed. */
    val receipts: SharedFlow<MessageReceipts>

    /** Stored drafts by chat (change 018); empty once the core stops or the link is lost. */
    val drafts: StateFlow<Map<ChatId, String>>

    /**
     * The own messages waiting for the connection, oldest first; null until the core first reports them, and again
     * once it stops or the link is lost.
     */
    val waiting: StateFlow<Set<MessageRef>?>

    /** The blocked contacts' ids; empty until the core reads the list, and once it stops or the link is lost. */
    val blocked: StateFlow<Set<String>>

    /** The phone's "Disable link previews"; true until the core reports it, and again once it stops. */
    val previewsDisabled: StateFlow<Boolean>

    /** Texts the core would not send, handed back; not replayed. */
    val refusals: SharedFlow<SendRefusal>

    /** Answers to link-card requests; not replayed. */
    val previews: SharedFlow<PreviewAnswer>

    /** Edits WhatsApp or the core did not accept; not replayed. */
    val editFailures: SharedFlow<EditFailure>

    /** Queues a start on the bridge's lifecycle dispatcher; it starts the core if the state is `Stopped` then. */
    fun start()

    /** Sends a command, in order, without blocking the caller; when the core is not running, `errors` says so. */
    fun send(command: FfiCommand)

    /**
     * Cancels an upload that has not ended yet, at once: not behind what waits in [send]. Its end still comes in
     * [uploads]: `Cancelled`, or `Sent` when the cancel was too late.
     */
    fun cancelUpload(id: UploadId)

    /**
     * Sends the recording at [path], one of ZapFast's own, as a voice note (change 029). `Sent` means handed to the
     * core: its end comes in [uploads], under [caller]. Reads the file on the caller's thread.
     */
    suspend fun sendVoice(caller: UploadId, chat: ChatId, path: String, quoteId: String?): VoiceSendResult

    /** Tells [sender] that the voice note was played, as far as the account's receipts setting allows. */
    fun markPlayed(chat: ChatId, message: String, sender: String)

    /** How fast voice notes play in [chat] from now on; it comes back with the chat. */
    fun setVoiceSpeed(chat: ChatId, speed: VoiceSpeed)

    /**
     * Stops the core on the lifecycle dispatcher, never on the main thread; starts and stops run one at a time, in
     * call order. True when stopped (state `Stopped`); false when it missed the deadline (state
     * `Failed("The core did not stop in time")`).
     */
    suspend fun stop(deadline: Duration = STOP_DEADLINE): Boolean

    companion object {
        val STOP_DEADLINE: Duration = 10.seconds
    }
}
