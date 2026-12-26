package com.xenostar.zapfast.core.data.upload

import android.util.Log
import android.webkit.MimeTypeMap
import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.bridge.VoiceSendResult
import com.xenostar.zapfast.core.data.ZoneProvider
import com.xenostar.zapfast.core.data.voice.RestoredDraft
import com.xenostar.zapfast.core.data.voice.StopResult
import com.xenostar.zapfast.core.data.voice.VoiceDrafts
import com.xenostar.zapfast.core.media.MediaPreparer
import com.xenostar.zapfast.core.media.PrepareFailure
import com.xenostar.zapfast.core.media.PrepareResult
import com.xenostar.zapfast.core.media.PreviewMaker
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.CoreUploadFailure
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PendingUpload
import com.xenostar.zapfast.core.model.PixelSize
import com.xenostar.zapfast.core.model.SendBatch
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.UploadEvent
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadId
import com.xenostar.zapfast.core.model.UploadKind
import com.xenostar.zapfast.core.model.UploadMedia
import com.xenostar.zapfast.core.model.UploadNotice
import com.xenostar.zapfast.core.model.UploadState
import com.xenostar.zapfast.core.model.VoiceDraftId
import com.xenostar.zapfast.core.model.VoiceFacts
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.zapfast_ffi.FfiCommand

/** The upload queue's own dispatcher: everything it keeps is touched there, one thing at a time. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UploadDispatcher

/** How an item that was given to the core ended. */
private sealed interface End {
    class Told(val event: UploadEvent) : End

    data object CoreStopped : End
}

/** A voice note's recording, kept in [VoiceDrafts] until it is sent. */
private class Recording(val draft: VoiceDraftId, val file: File, val seconds: Int, val waveform: ByteArray)

/** One item, from Send to its end. Changed only on the queue's dispatcher. */
@Suppress("LongParameterList")
private class Entry(
    val id: UploadId,
    val chat: ChatId,
    val item: SendItem,
    val hd: Boolean,
    var quoteId: String?,
    val viewOnce: Boolean,
    val folder: File,
    val sentAtMs: Long,
    val retried: Boolean = false,
    val voice: Recording? = null
) {
    val kind: UploadKind = if (voice != null) UploadKind.Voice else SendRules.kindOf(item)
    var state: UploadState = UploadState.Waiting

    /** The app's own copy of what was picked. */
    val source = File(folder, "source")
    var copied = false

    /** Its source is held for it. */
    var holds = false
    var prepared: PrepareResult.Ready? = null
    var preview: File? = null
    var previewSize: PixelSize? = null

    /** Its copy, where that cannot wait for its turn; and its preview. */
    var copying: Job? = null
    var looking: Job? = null

    /** Its turn. [gone] ends it for the queue at once, though a read may go on until its app answers. */
    var work: Job? = null
    val gone = CompletableDeferred<Unit>()

    /** Set while the core has it. */
    var end: CompletableDeferred<End>? = null
    var cancelled = false

    val waits: Boolean get() = state == UploadState.Waiting || state == UploadState.WaitingForConnection
}

/** The one queue behind [UploadRepository] (plan 028, "The upload queue"). */
// One function for each thing that can happen to an item.
@Suppress("LongParameterList", "TooManyFunctions")
@Singleton
class UploadQueue
@Inject
constructor(
    private val bridge: CoreBridge,
    private val preparer: MediaPreparer,
    private val previews: PreviewMaker,
    private val sources: UploadSources,
    private val folders: UploadFolder,
    private val quality: SendQualityStore,
    private val drafts: VoiceDrafts,
    private val clock: Clock,
    private val zones: ZoneProvider,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:UploadDispatcher private val dispatcher: CoroutineDispatcher
) : UploadRepository {
    private val mutableUploads = MutableStateFlow<List<PendingUpload>>(emptyList())
    private val mutableNotices = MutableSharedFlow<UploadNotice>(extraBufferCapacity = NOTICES)
    override val uploads: StateFlow<List<PendingUpload>> = mutableUploads.asStateFlow()
    override val notices: SharedFlow<UploadNotice> = mutableNotices.asSharedFlow()

    /** A type's usual extension; replaced in tests, which have no such list. */
    internal var extensionFor: (String) -> String? = { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }

    private val entries = mutableListOf<Entry>()

    /** What was sent, to join the queue in that order. */
    private val arrivals = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    /** Something changed that the worker may have waited for. */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    /** Previews one at a time: thirty photos decoded at once would fill the memory. */
    private val looking = Mutex()

    private val connected: Boolean
        get() = (bridge.state.value as? CoreState.Running)?.link == LinkStatus.Connected

    init {
        scope.launch(dispatcher) {
            // What an earlier run left: its uploads are lost (spec question 13).
            folders.wipe()
            sources.releaseAll()
            launch { bridge.uploads.collect(::onEvent) }
            launch { bridge.state.collect(::onCore) }
            // But a voice note cannot be picked again: it comes back, and is never sent by itself.
            onDisk { drafts.restore().forEach(::restore) }
            launch { for (arrival in arrivals) arrival() }
            work()
        }
    }

    override fun send(batch: SendBatch): List<UploadId> {
        val ids = batch.items.map { UploadId(UUID.randomUUID().toString()) }
        arrivals.trySend { arrive(batch, ids) }
        return ids
    }

    override fun sendVoice(chat: ChatId, note: StopResult.Kept, quoteId: String?): UploadId {
        val id = UploadId(UUID.randomUUID().toString())
        arrivals.trySend {
            entries += voice(id, chat, quoteId, note.draft, note.seconds, note.waveform, clock.millis())
                .apply { state = waiting() }
            publish()
            wake.trySend(Unit)
        }
        return id
    }

    override fun keepVoice(chat: ChatId, note: StopResult.Kept, quoteId: String?) {
        arrivals.trySend {
            restore(RestoredDraft(note.draft, chat, quoteId, note.seconds, note.waveform, clock.millis()))
        }
    }

    private fun restore(left: RestoredDraft) {
        val id = UploadId(UUID.randomUUID().toString())
        entries += voice(id, left.chat, left.quoteId, left.id, left.seconds, left.waveform, left.createdAtMs)
            .apply { state = UploadState.Failed(UploadFailure.Interrupted) }
        publish()
    }

    @Suppress("LongParameterList")
    private fun voice(
        id: UploadId,
        chat: ChatId,
        quoteId: String?,
        draft: VoiceDraftId,
        seconds: Int,
        waveform: ByteArray,
        sentAtMs: Long
    ): Entry {
        val file = drafts.recording(draft)
        val item = SendItem(file.path, VOICE_MIME, file.length(), fileName = null, SendOrigin.Pasted)
        val recording = Recording(draft, file, seconds, waveform)
        return Entry(id, chat, item, hd = false, quoteId, viewOnce = false, folders.of(id), sentAtMs, voice = recording)
    }

    override fun cancel(id: UploadId) = on(id) { entry ->
        when {
            entry.state is UploadState.Failed -> Unit

            entry.end != null -> {
                entry.cancelled = true
                bridge.cancelUpload(id)
            }

            else -> remove(entry)
        }
    }

    override fun retry(id: UploadId) = on(id) { entry ->
        if (entry.state !is UploadState.Failed) return@on
        val again = Entry(
            UploadId(UUID.randomUUID().toString()),
            entry.chat,
            entry.item,
            entry.hd,
            entry.quoteId,
            entry.viewOnce,
            // With what is in it: a file made ready goes as it is.
            entry.folder,
            clock.millis(),
            retried = true,
            voice = entry.voice
        ).apply {
            copied = entry.copied
            holds = entry.holds
            prepared = entry.prepared
            preview = entry.preview
            previewSize = entry.previewSize
            state = waiting()
        }
        entries -= entry
        entries += again
        publish()
        wake.trySend(Unit)
    }

    override fun delete(id: UploadId) = on(id) { entry -> if (entry.state is UploadState.Failed) remove(entry) }

    private fun on(id: UploadId, act: (Entry) -> Unit) {
        scope.launch(dispatcher) { entries.firstOrNull { it.id == id }?.let(act) }
    }

    /** A batch joins the queue. The switch is read now: turning it later changes nothing that was sent. */
    private suspend fun arrive(batch: SendBatch, ids: List<UploadId>) {
        val hd = batch.hd ?: quality.hd.first()
        val now = clock.millis()
        val viewOnce = batch.viewOnce && SendRules.viewOnceAllowed(batch.items)
        val arrived = batch.items.mapIndexed { index, item ->
            val quote = batch.quoteId.takeIf { index == 0 }
            Entry(ids[index], batch.chat, item, hd, quote, viewOnce, folders.of(ids[index]), now)
                .apply { state = waiting() }
        }
        entries += arrived
        arrived.forEach { it.holds = batch.held || sources.hold(it.item.source) }
        for (entry in arrived.filterNot { it.holds }) entry.copying = scope.launch(dispatcher) { copy(entry) }
        for (entry in arrived) entry.looking = scope.launch(dispatcher) { look(entry) }
        publish()
        wake.trySend(Unit)
    }

    /** Copies the picked file into the item's folder, unless it is there. */
    private suspend fun copy(entry: Entry): UploadFailure? {
        if (entry.copied) return null
        return sources.copy(entry.item.source, entry.source).also { entry.copied = it == null }
    }

    /** Its preview, from the best there is of it by then; twice, as that can change while it is read. */
    private suspend fun look(entry: Entry) = looking.withLock {
        entry.copying?.join()
        val file = File(entry.folder, "preview.jpg")
        repeat(2) {
            val ready = entry.prepared?.takeIf { entry.kind != UploadKind.Document }
            val from = ready?.file?.path ?: if (entry.copied) entry.source.path else entry.item.source
            // What is ready has the owner's edit in it.
            val size = previews.make(from, entry.kind, entry.item.edit.takeIf { ready == null }, file)
            if (size != null) {
                entry.previewSize = size
                entry.preview = file
                publish()
                return
            }
        }
    }

    /** Takes one item after the other, for as long as the app runs. */
    private suspend fun work() {
        while (true) {
            val next = entries.firstOrNull { it.waits }
            if (next == null || !connected) {
                wake.receive()
                continue
            }
            val work = scope.launch(dispatcher) { process(next) }
            next.work = work
            // One that is cancelled does not hold up the others, though another app may still be reading for it.
            select {
                work.onJoin {}
                next.gone.onAwait {}
            }
        }
    }

    private suspend fun process(entry: Entry) {
        try {
            // A recording goes as it is.
            val ready = if (entry.voice != null) null else entry.prepared ?: prepare(entry) ?: return
            // It took a while: without a core nobody would answer, and the queue would stand still.
            if (!connected) return set(entry, UploadState.WaitingForConnection)
            var end = give(entry, ready)
            if (entry.retried && end.failure == CoreUploadFailure.QuoteUnavailable) {
                // The message it replies to is gone by now: it goes without (spec, "Failure").
                entry.quoteId = null
                end = give(entry, ready)
            }
            settle(entry, end)
        } catch (error: CancellationException) {
            throw error
        } catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
            // Whatever a decoder throws: this item fails, and the next ones still go.
            Log.w(TAG, "an upload could not be prepared: ${error.javaClass.simpleName}")
            entry.end = null
            fail(entry, UploadFailure.Other)
        }
    }

    /** Makes its file ready; null when it cannot be, which is told. */
    private suspend fun prepare(entry: Entry): PrepareResult.Ready? {
        set(entry, UploadState.Preparing)
        entry.copying?.join()
        copy(entry)?.let { failure -> return null.also { notReady(entry, failure) } }
        release(entry)
        return when (val result = preparer.prepare(entry.source, entry.item, entry.hd, entry.folder)) {
            is PrepareResult.Ready -> {
                entry.prepared = result
                entry.source.delete()
                result
            }

            is PrepareResult.Failed -> null.also { notReady(entry, result.reason.asUpload()) }
        }
    }

    private fun release(entry: Entry) {
        if (entry.holds) sources.release(entry.item.source)
        entry.holds = false
    }

    private fun notReady(entry: Entry, failure: UploadFailure) {
        fail(entry, failure)
        mutableNotices.tryEmit(UploadNotice(entry.chat, failure, SendRules.kindOf(entry.item)))
    }

    /** Gives it to the core and waits for what becomes of it. */
    private suspend fun give(entry: Entry, ready: PrepareResult.Ready?): End {
        val end = CompletableDeferred<End>()
        entry.end = end
        set(entry, UploadState.Uploading(percent = null))
        if (ready != null) giveFile(entry, ready)
        entry.voice?.let { giveVoice(entry, it, end) }
        return end.await().also { entry.end = null }
    }

    private suspend fun giveVoice(entry: Entry, voice: Recording, end: CompletableDeferred<End>) {
        when (bridge.sendVoice(entry.id, entry.chat, voice.file.path, entry.quoteId)) {
            VoiceSendResult.Sent -> Unit

            VoiceSendResult.Unreadable ->
                end.complete(End.Told(UploadEvent.Failed(entry.id, CoreUploadFailure.Unreadable)))

            VoiceSendResult.NotRunning -> end.complete(End.CoreStopped)
        }
    }

    private fun giveFile(entry: Entry, ready: PrepareResult.Ready) {
        bridge.send(
            FfiCommand.SendUpload(
                caller = entry.id.value,
                chat = entry.chat.value,
                path = ready.file.path,
                name = nameOf(entry),
                mime = ready.mime,
                document = ready.document,
                viewOnce = entry.viewOnce,
                caption = entry.item.caption,
                mentions = entry.item.mentions,
                quoteId = entry.quoteId
            )
        )
    }

    private fun nameOf(entry: Entry): String = entry.item.fileName ?: run {
        val prefix = if (entry.kind == UploadKind.Document) "Document" else "ZapFast"
        val extension = extensionFor(entry.item.mime)?.let { ".$it" }.orEmpty()
        SendRules.fallbackName(entry.sentAtMs, zones.zone(), prefix) + extension
    }

    /** Keeps the recording's place on disk in step with [entry]. */
    private fun note(entry: Entry, how: suspend (VoiceDraftId) -> Unit) {
        val draft = entry.voice?.draft ?: return
        scope.launch(dispatcher) { onDisk { how(draft) } }
    }

    private suspend fun onDisk(how: suspend () -> Unit) {
        try {
            how()
        } catch (error: IOException) {
            Log.w(TAG, "a recording's folder was not changed: ${error.javaClass.simpleName}")
        }
    }

    private suspend fun settle(entry: Entry, end: End) {
        val failure = end.failure
        val sending = entry.state is UploadState.Sending
        // Its message left the core again: it is kept, also when ZapFast stops.
        if (failure != null) note(entry) { drafts.unsent(it) }
        when {
            // With the message in the archive another try would send it twice.
            end is End.CoreStopped && !sending -> fail(entry, UploadFailure.Network)

            failure == null || entry.cancelled -> remove(entry)

            failure == CoreUploadFailure.Offline -> {
                set(entry, UploadState.WaitingForConnection)
                // Still connected, the core has only just started: it cannot judge the chat yet.
                if (connected) delay(CoreStart)
            }

            else -> fail(entry, failure.asUpload())
        }
    }

    private fun onEvent(event: UploadEvent) {
        val entry = entries.firstOrNull { it.id == event.id } ?: return
        when (event) {
            is UploadEvent.Progress ->
                if (entry.state is UploadState.Uploading) set(entry, UploadState.Uploading(event.percent))

            is UploadEvent.Stored -> if (entry.end != null) {
                set(entry, UploadState.Sending(event.messageId))
                // Should ZapFast stop now, it must not come back: it would be sent twice.
                note(entry) { drafts.stored(it) }
            }

            is UploadEvent.Sent, is UploadEvent.Cancelled, is UploadEvent.Failed ->
                entry.end?.complete(End.Told(event))
        }
    }

    private fun onCore(state: CoreState) {
        val link = (state as? CoreState.Running)?.link
        if (link is LinkStatus.Unlinked || link == LinkStatus.LoggedOut) {
            entries.toList().forEach { entry ->
                if (entry.end != null) bridge.cancelUpload(entry.id)
                remove(entry)
            }
            folders.wipe()
            scope.launch(dispatcher) { onDisk { drafts.wipe() } }
            return
        }
        if (link == null) entries.forEach { it.end?.complete(End.CoreStopped) }
        entries.filter { it.waits }.forEach { it.state = waiting() }
        publish()
        wake.trySend(Unit)
    }

    private fun waiting(): UploadState = if (connected) UploadState.Waiting else UploadState.WaitingForConnection

    private fun fail(entry: Entry, failure: UploadFailure) =
        if (entry.cancelled) remove(entry) else set(entry, UploadState.Failed(failure))

    private fun set(entry: Entry, state: UploadState) {
        entry.state = state
        publish()
    }

    private fun remove(entry: Entry) {
        if (!entries.remove(entry)) return
        entry.copying?.cancel()
        entry.looking?.cancel()
        entry.work?.cancel()
        entry.gone.complete(Unit)
        release(entry)
        entry.folder.deleteRecursively()
        note(entry) { drafts.delete(it) }
        publish()
    }

    private fun publish() {
        mutableUploads.value = entries.map { entry ->
            val ready = entry.prepared
            PendingUpload(
                id = entry.id,
                chat = entry.chat,
                kind = entry.kind,
                media = UploadMedia(
                    mime = ready?.mime ?: entry.item.mime,
                    sizeBytes = ready?.sizeBytes ?: entry.item.sizeBytes,
                    fileName = entry.item.fileName,
                    // Its proportions, before it is made ready.
                    width = ready?.width ?: entry.previewSize?.width,
                    height = ready?.height ?: entry.previewSize?.height,
                    seconds = ready?.seconds ?: entry.voice?.seconds,
                    previewPath = entry.preview?.path
                ),
                caption = entry.item.caption,
                replies = entry.quoteId != null,
                viewOnce = entry.viewOnce,
                hd = entry.hd,
                state = entry.state,
                sentAtMs = entry.sentAtMs,
                voice = entry.voice?.let { VoiceFacts(it.waveform, played = false) },
                draft = entry.voice?.draft
            )
        }
    }

    private companion object {
        const val TAG = "zapfast"
        const val NOTICES = 16
        const val VOICE_MIME = "audio/ogg; codecs=opus"
        val CoreStart = 3.seconds
    }
}

private val End.failure: CoreUploadFailure?
    get() = ((this as? End.Told)?.event as? UploadEvent.Failed)?.failure

private fun CoreUploadFailure.asUpload(): UploadFailure = when (this) {
    CoreUploadFailure.Blocked, CoreUploadFailure.ReadOnly -> UploadFailure.NotWritable

    CoreUploadFailure.Unreadable -> UploadFailure.Unreadable

    CoreUploadFailure.Offline, CoreUploadFailure.Network -> UploadFailure.Network

    CoreUploadFailure.QuoteUnavailable, CoreUploadFailure.ViewOnceNotAllowed, CoreUploadFailure.Other ->
        UploadFailure.Other
}

private fun PrepareFailure.asUpload(): UploadFailure = when (this) {
    PrepareFailure.Unreadable -> UploadFailure.Unreadable
    PrepareFailure.StorageFull -> UploadFailure.StorageFull
    PrepareFailure.TooLarge -> UploadFailure.TooLarge
}
