package com.xenostar.zapfast.core.data.media

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.data.AppForeground
import com.xenostar.zapfast.core.data.VisibleChat
import com.xenostar.zapfast.core.data.network.NetworkKind
import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.data.network.kind
import com.xenostar.zapfast.core.model.AlbumPage
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.ConversationEvent
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DownloadFailure
import com.xenostar.zapfast.core.model.DownloadState
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.MediaEvent
import com.xenostar.zapfast.core.model.MediaKey
import com.xenostar.zapfast.core.model.MessageContent
import java.io.File
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.zapfast_ffi.FfiCommand

/** A message, or every message up to a time, that left the chat (change 019): the viewer drops their items. */
sealed interface MediaGone {
    val chat: ChatId

    data class Message(val key: MediaKey) : MediaGone {
        override val chat: ChatId get() = key.chat
    }

    data class Cleared(override val chat: ChatId, val throughMs: Long) : MediaGone

    /** A message seen deleted is back: WhatsApp refused the delete (change 022). */
    data class Back(val key: MediaKey) : MediaGone {
        override val chat: ChatId get() = key.chat
    }
}

/**
 * Attachment downloads (spec 019): what each is doing, which start by themselves, and when they stop. Downloads outlive
 * the open chat, so this lives for the app. Only running and failed downloads are kept; a downloaded attachment has
 * its path in its message.
 */
interface MediaRepository {
    val states: StateFlow<Map<MediaKey, DownloadState>>

    /** Files saved, for the viewer, whose items do not come from the conversation's window. */
    val saved: SharedFlow<Pair<MediaKey, String>>

    /** Messages deleted, removed or cleared, or back again, for the viewer. */
    val gone: SharedFlow<MediaGone>

    /** Starts a download; [manual] when the owner asked for it. */
    fun download(key: MediaKey, manual: Boolean)

    /**
     * Downloads it as if the owner had tapped it, and waits for its file; null when there is none. With [background],
     * nobody sees the chat: not while roaming, with Data Saver on or without a network (spec 029, "Following on").
     */
    suspend fun fetch(key: MediaKey, background: Boolean): String?

    /** Stops a running download; its state stays running until the core says it stopped. */
    fun cancel(key: MediaKey)

    /** One page of the chat's album around [around] (the newest page for null); completes after it. */
    fun album(chat: ChatId, around: String?): Flow<AlbumPage>

    /** The bubbles on screen once scrolling stopped: downloads what the rules allow, reports missing files. */
    fun shown(chat: ChatId, messages: List<ChatMessage>)

    /** A chat was opened: what failed or was tried there may be tried again. */
    fun chatOpened(chat: ChatId)

    /** A downloaded file is gone from disk. */
    fun fileMissing(key: MediaKey, path: String)
}

/** The one-thread dispatcher download bookkeeping lives on, a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaDispatcher

// One function per rule of spec 019's "Automatic downloads" and "Downloading"; each is small.
@Suppress("TooManyFunctions")
@Singleton
class DefaultMediaRepository
@Inject
constructor(
    private val bridge: CoreBridge,
    private val network: NetworkMonitor,
    private val visibleChat: VisibleChat,
    private val foreground: AppForeground,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:MediaDispatcher private val dispatcher: CoroutineDispatcher
) : MediaRepository {
    /** Whether a downloaded file is still on disk; replaced in tests. */
    internal var fileExists: (String) -> Boolean = { File(it).exists() }

    private val mutableStates = MutableStateFlow<Map<MediaKey, DownloadState>>(emptyMap())
    private val mutableSaved = MutableSharedFlow<Pair<MediaKey, String>>(extraBufferCapacity = BUFFER)
    private val mutableGone =
        MutableSharedFlow<MediaGone>(extraBufferCapacity = BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val states: StateFlow<Map<MediaKey, DownloadState>> = mutableStates.asStateFlow()
    override val saved: SharedFlow<Pair<MediaKey, String>> = mutableSaved.asSharedFlow()
    override val gone: SharedFlow<MediaGone> = mutableGone.asSharedFlow()

    private val manualKeys = mutableSetOf<MediaKey>()

    /** Those who wait for a file in [fetch]. */
    private val waiting = mutableMapOf<MediaKey, CompletableDeferred<String?>>()

    /** What each automatic download is, for the rules once its bubble has left the screen. */
    private val automatic = mutableMapOf<MediaKey, MessageContent.Media>()
    private val triedOnce = mutableMapOf<ChatId, MutableSet<String>>()
    private val retried = mutableSetOf<MediaKey>()
    private val lastShown = mutableMapOf<ChatId, List<ChatMessage>>()

    /** Messages seen deleted for everyone, which come back when WhatsApp refuses that. */
    private val seenDeleted = mutableSetOf<MediaKey>()
    private var pausedForStorage = false
    private var networkKind = network.currentSnapshot().kind

    private val connected: Boolean
        get() = (bridge.state.value as? CoreState.Running)?.link == LinkStatus.Connected

    init {
        scope.launch(dispatcher) { bridge.media.collect(::onMedia) }
        scope.launch(dispatcher) { bridge.conversation.collect(::onConversation) }
        scope.launch(dispatcher) {
            network.network.map { it.kind }.distinctUntilChanged().collect(::onNetwork)
        }
        scope.launch(dispatcher) {
            bridge.state.map { (it as? CoreState.Running)?.link == LinkStatus.Connected }
                .distinctUntilChanged()
                .drop(1)
                .filter { it }
                .collect { onReconnected() }
        }
        scope.launch(dispatcher) {
            bridge.state.map { it is CoreState.Running }.distinctUntilChanged().filter { !it }
                .collect { onCoreStopped() }
        }
        scope.launch(dispatcher) { foreground.started.filter { it }.collect { pausedForStorage = false } }
        // Bubbles on screen before the chat showed or the link came up are looked at again then: opening a chat
        // settles its list at once, often before either.
        scope.launch(dispatcher) {
            combine(visibleChat.chat, bridge.state) { chat, state ->
                chat.takeIf { (state as? CoreState.Running)?.link == LinkStatus.Connected }
            }
                .distinctUntilChanged()
                .collect { chat -> chat?.let { lastShown[it] }?.let { evaluate(chat, it) } }
        }
    }

    override fun download(key: MediaKey, manual: Boolean) {
        scope.launch(dispatcher) { start(key, manual) }
    }

    override suspend fun fetch(key: MediaKey, background: Boolean): String? {
        val file = withContext(dispatcher) {
            if (background && (networkKind in quietly || !connected)) return@withContext null
            waiting.getOrPut(key) { CompletableDeferred() }.also { start(key, manual = true) }
        }
        return file?.await()
    }

    override fun cancel(key: MediaKey) {
        scope.launch(dispatcher) {
            if (mutableStates.value[key] !is DownloadState.Running) return@launch
            manualKeys.remove(key)
            bridge.send(FfiCommand.CancelDownload(key.chat.value, key.id))
        }
    }

    override fun album(chat: ChatId, around: String?): Flow<AlbumPage> = bridge.album
        .onSubscription { bridge.send(FfiCommand.LoadAlbum(chat.value, around)) }
        .filter { it.chat == chat && it.around == around }
        .take(1)

    override fun shown(chat: ChatId, messages: List<ChatMessage>) {
        scope.launch(dispatcher) {
            lastShown[chat] = messages
            evaluate(chat, messages)
        }
    }

    /** Downloads what the rules allow among [messages] on screen, and reports their missing files. */
    private fun evaluate(chat: ChatId, messages: List<ChatMessage>) {
        for (message in messages) {
            val content = message.content as? MessageContent.Media ?: continue
            val key = MediaKey(chat, message.id)
            val path = content.attachment.path
            when {
                path != null -> if (!fileExists(path)) bridge.send(FfiCommand.FileMissing(chat.value, key.id, path))

                mayStartAutomatically(key, content) -> {
                    triedOnce.getOrPut(chat) { mutableSetOf() } += key.id
                    startAutomatically(key, content)
                }
            }
        }
    }

    override fun chatOpened(chat: ChatId) {
        scope.launch(dispatcher) {
            triedOnce.remove(chat)
            retried.removeAll { it.chat == chat }
            mutableStates.value = mutableStates.value.filterNot { (key, state) ->
                key.chat == chat && state is DownloadState.Failed && key !in manualKeys
            }
        }
    }

    override fun fileMissing(key: MediaKey, path: String) {
        bridge.send(FfiCommand.FileMissing(key.chat.value, key.id, path))
    }

    private fun mayStartAutomatically(key: MediaKey, content: MessageContent.Media): Boolean =
        key !in mutableStates.value &&
            key.id !in triedOnce[key.chat].orEmpty() &&
            allowed(content) &&
            connected &&
            visibleChat.chat.value == key.chat &&
            !pausedForStorage

    private fun start(key: MediaKey, manual: Boolean) {
        if (mutableStates.value[key] is DownloadState.Running) return
        // Also without a connection: a tap that failed for want of one is never retried as an automatic download.
        if (manual) manualKeys += key else manualKeys -= key
        if (!connected) {
            put(key, DownloadState.Failed(DownloadFailure.NotConnected))
            return
        }
        put(key, DownloadState.Running(null))
        bridge.send(FfiCommand.Download(key.chat.value, key.id, manual))
    }

    private fun startAutomatically(key: MediaKey, content: MessageContent.Media) {
        automatic[key] = content
        start(key, manual = false)
    }

    private fun onMedia(event: MediaEvent) {
        when (event) {
            // Only for a download still running here: a cancelled one's transfer may report once more before
            // it stops (hands-on run, change 019).
            is MediaEvent.Progress ->
                if (mutableStates.value[event.key] is DownloadState.Running) {
                    put(event.key, DownloadState.Running(event.percent))
                }

            is MediaEvent.Done -> {
                waiting.remove(event.key)?.complete(event.path)
                remove(event.key)
                mutableSaved.tryEmit(event.key to event.path)
            }

            is MediaEvent.Failed -> {
                if (event.failure == DownloadFailure.Cancelled) {
                    remove(event.key)
                } else {
                    put(event.key, DownloadState.Failed(event.failure))
                }
                if (event.failure == DownloadFailure.StorageFull) pausedForStorage = true
            }
        }
    }

    private fun onConversation(event: ConversationEvent) {
        val gone = when (event) {
            is ConversationEvent.Updated -> {
                val key = MediaKey(event.chat, event.message.id)
                if (event.message.content is MessageContent.Deleted) {
                    seenDeleted += key
                    MediaGone.Message(key)
                } else {
                    if (seenDeleted.remove(key)) mutableGone.tryEmit(MediaGone.Back(key))
                    null
                }
            }

            is ConversationEvent.Removed -> MediaGone.Message(MediaKey(event.chat, event.id))

            is ConversationEvent.Cleared -> MediaGone.Cleared(event.chat, event.throughMs)

            is ConversationEvent.Page, is ConversationEvent.Older, is ConversationEvent.FileSaved,
            is ConversationEvent.Unavailable, is ConversationEvent.Forwarded -> null
        } ?: return
        mutableGone.tryEmit(gone)
        val running = mutableStates.value.keys.filter { key ->
            key.chat == gone.chat && (gone !is MediaGone.Message || gone.key == key)
        }
        running.forEach { stop(it) }
    }

    private fun onNetwork(kind: NetworkKind) {
        networkKind = kind
        // No network fails a download by itself; the reconnect rule tries it again.
        if (kind == NetworkKind.None || kind == NetworkKind.Unmetered) return
        for ((key, state) in mutableStates.value) {
            if (state !is DownloadState.Running || key in manualKeys) continue
            if (automatic[key]?.let { allowed(it) } != true) stop(key)
        }
    }

    private fun onReconnected() {
        val chat = visibleChat.chat.value ?: return
        if (pausedForStorage) return
        for (message in lastShown[chat].orEmpty()) {
            val content = message.content as? MessageContent.Media ?: continue
            val key = MediaKey(chat, message.id)
            if (failedForNow(key) && allowed(content) && retried.add(key)) startAutomatically(key, content)
        }
    }

    /** An automatic download that failed for a reason a new connection may have settled. */
    private fun failedForNow(key: MediaKey): Boolean {
        val failure = (mutableStates.value[key] as? DownloadState.Failed)?.failure
        return key !in manualKeys && (failure == DownloadFailure.Other || failure == DownloadFailure.NotConnected)
    }

    /** A stopped core says nothing of the downloads it drops: they end here; automatic ones may run once more. */
    private fun onCoreStopped() {
        val running = mutableStates.value.filterValues { it is DownloadState.Running }.keys
        for (key in running) {
            if (key !in manualKeys && retried.add(key)) triedOnce[key.chat]?.remove(key.id)
            remove(key)
            manualKeys -= key
        }
    }

    private fun allowed(content: MessageContent.Media): Boolean =
        AutoDownload.allows(content.kind, content.attachment.sizeBytes, networkKind)

    /** Stops a download the rules no longer allow, or whose message left: the core cancels it, the state goes now. */
    private fun stop(key: MediaKey) {
        remove(key)
        manualKeys -= key
        bridge.send(FfiCommand.CancelDownload(key.chat.value, key.id))
    }

    private fun put(key: MediaKey, state: DownloadState) {
        mutableStates.value = mutableStates.value + (key to state)
        if (state is DownloadState.Failed) waiting.remove(key)?.complete(null)
    }

    private fun remove(key: MediaKey) {
        mutableStates.value = mutableStates.value - key
        automatic -= key
        waiting.remove(key)?.complete(null)
    }

    private companion object {
        const val BUFFER = 64

        /** Networks on which nothing is fetched that the owner does not see. */
        val quietly = setOf(NetworkKind.None, NetworkKind.Roaming, NetworkKind.Restricted)
    }
}
