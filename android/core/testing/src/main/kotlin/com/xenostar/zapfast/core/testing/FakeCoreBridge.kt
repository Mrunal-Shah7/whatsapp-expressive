package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.bridge.VoiceSendResult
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import uniffi.zapfast_ffi.FfiCommand

/** A scripted core for JVM tests: link states, errors and the stop (changes 004 and 006). Never used by the app. */
class FakeCoreBridge : CoreBridge {
    override val state = MutableStateFlow<CoreState>(CoreState.Stopped)
    override val errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val sync = MutableStateFlow(SyncState())
    override val ownNumber = MutableStateFlow<String?>(null)
    override val chats = MutableStateFlow<Map<ChatId, ChatSummary>?>(null)
    override val typing = MutableSharedFlow<TypingEvent>(extraBufferCapacity = 64)
    override val conversation = MutableSharedFlow<ConversationEvent>(extraBufferCapacity = 256)
    override val media = MutableSharedFlow<MediaEvent>(extraBufferCapacity = 64)
    override val uploads = MutableSharedFlow<UploadEvent>(extraBufferCapacity = 64)
    override val album = MutableSharedFlow<AlbumPage>(extraBufferCapacity = 16)
    override val contacts = MutableStateFlow<Map<String, Contact>>(emptyMap())
    override val presence = MutableStateFlow<Map<String, Presence>>(emptyMap())
    override val ownIds = MutableStateFlow<Set<String>>(emptySet())
    override val ownName = MutableStateFlow<String?>(null)
    override val stars = MutableSharedFlow<StarEvent>(extraBufferCapacity = 64)
    override val pins = MutableSharedFlow<PinEvent>(extraBufferCapacity = 64)
    override val reactionFailures = MutableSharedFlow<MessageRef>(extraBufferCapacity = 16)
    override val forwardLimits = MutableSharedFlow<ForwardLimit>(extraBufferCapacity = 16)
    override val receipts = MutableSharedFlow<MessageReceipts>(extraBufferCapacity = 16)
    override val drafts = MutableStateFlow<Map<ChatId, String>>(emptyMap())
    override val waiting = MutableStateFlow<Set<MessageRef>?>(null)
    override val blocked = MutableStateFlow<Set<String>>(emptySet())
    override val previewsDisabled = MutableStateFlow(true)
    override val refusals = MutableSharedFlow<SendRefusal>(extraBufferCapacity = 16)
    override val previews = MutableSharedFlow<PreviewAnswer>(extraBufferCapacity = 16)
    override val editFailures = MutableSharedFlow<EditFailure>(extraBufferCapacity = 16)
    val sent = mutableListOf<FfiCommand>()
    val cancelled = mutableListOf<UploadId>()

    /** A recording handed over with `sendVoice` (change 029). */
    data class SentVoice(val caller: UploadId, val chat: ChatId, val path: String, val quoteId: String?)

    val voices = mutableListOf<SentVoice>()

    /** What `sendVoice` returns; only `Sent` is recorded. */
    var voiceResult = VoiceSendResult.Sent
    val played = mutableListOf<Triple<ChatId, String, String>>()
    val speeds = mutableListOf<Pair<ChatId, VoiceSpeed>>()
    var starts = 0
    var stops = 0

    /** When set, `stop` waits for it, so a test can act while a stop is under way. */
    var stopGate: CompletableDeferred<Unit>? = null

    /** What `stop` returns: false leaves the state `Failed`, as a missed deadline does. */
    var stopResult = true

    override fun start() {
        starts++
        if (state.value == CoreState.Stopped) state.value = CoreState.Starting
    }

    override fun send(command: FfiCommand) {
        sent += command
    }

    override fun cancelUpload(id: UploadId) {
        cancelled += id
    }

    override suspend fun sendVoice(caller: UploadId, chat: ChatId, path: String, quoteId: String?): VoiceSendResult {
        if (voiceResult == VoiceSendResult.Sent) voices += SentVoice(caller, chat, path, quoteId)
        return voiceResult
    }

    override fun markPlayed(chat: ChatId, message: String, sender: String) {
        played += Triple(chat, message, sender)
    }

    override fun setVoiceSpeed(chat: ChatId, speed: VoiceSpeed) {
        speeds += chat to speed
    }

    override suspend fun stop(deadline: Duration): Boolean {
        stopGate?.await()
        stops++
        state.value = if (stopResult) CoreState.Stopped else CoreState.Failed("The core did not stop in time")
        return stopResult
    }
}
