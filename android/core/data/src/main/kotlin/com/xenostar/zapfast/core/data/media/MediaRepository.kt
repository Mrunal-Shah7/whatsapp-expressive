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
import uniffi.zapfast_ffi.FfiCommand

/** A message, or every message up to a time, that left the chat (change 019): the viewer drops their items. */
sealed interface MediaGone {
    val chat: ChatId

    data class Message(val key: MediaKey) : MediaGone {
        override val chat: ChatId get() = key.chat
    }

    data class Cleared(override val chat: ChatId, val throughMs: Long) : MediaGone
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

    /** Messages deleted, removed or cleared, for the viewer. */
    val gone: SharedFlow<MediaGone>

    /** Starts a download; [manual] when the owner asked for it. */
    fun download(key: MediaKey, manual: Boolean)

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
    private val triedOnce = mutableMapOf<ChatId, MutableSet<String>>()
    private val retried = mutableSetOf<MediaKey>()
    private val lastShown = mutableMapOf<ChatId, List<ChatMessage>>()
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
                    start(key, manual = false)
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
            AutoDownload.allows(content.kind, content.attachment.sizeBytes, networkKind) &&
            connected &&
            visibleChat.chat.value == key.chat &&
            !pausedForStorage

    private fun start(key: MediaKey, manual: Boolean) {
        if (mutableStates.value[key] is DownloadState.Running) return
        if (!connected) {
            put(key, DownloadState.Failed(DownloadFailure.NotConnected))
            return
        }
        if (manual) manualKeys += key else manualKeys -= key
        put(key, DownloadState.Running(null))
        bridge.send(FfiCommand.Download(key.chat.value, key.id, manual))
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
            is ConversationEvent.Updated ->
                if (event.message.content is MessageContent.Deleted) {
                    MediaGone.Message(MediaKey(event.chat, event.message.id))
                } else {
                    null
                }

            is ConversationEvent.Removed -> MediaGone.Message(MediaKey(event.chat, event.id))

            is ConversationEvent.Cleared -> MediaGone.Cleared(event.chat, event.throughMs)

            is ConversationEvent.Page, is ConversationEvent.Older, is ConversationEvent.FileSaved -> null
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
            val kindOf = lastShown[key.chat].orEmpty().firstOrNull { it.id == key.id }?.content as? MessageContent.Media
            if (kindOf == null || !AutoDownload.allows(kindOf.kind, kindOf.attachment.sizeBytes, kind)) stop(key)
        }
    }

    private fun onReconnected() {
        val chat = visibleChat.chat.value ?: return
        val again = lastShown[chat].orEmpty()
            .map { MediaKey(chat, it.id) }
            .filter { key ->
                val failure = (mutableStates.value[key] as? DownloadState.Failed)?.failure
                (failure == DownloadFailure.Other || failure == DownloadFailure.NotConnected) &&
                    key !in manualKeys &&
                    key !in retried
            }
        for (key in again) {
            retried += key
            start(key, manual = false)
        }
    }

    /** Stops a download the rules no longer allow, or whose message left: the core cancels it, the state goes now. */
    private fun stop(key: MediaKey) {
        remove(key)
        manualKeys -= key
        bridge.send(FfiCommand.CancelDownload(key.chat.value, key.id))
    }

    private fun put(key: MediaKey, state: DownloadState) {
        mutableStates.value = mutableStates.value + (key to state)
    }

    private fun remove(key: MediaKey) {
        mutableStates.value = mutableStates.value - key
    }

    private companion object {
        const val BUFFER = 64
    }
}
