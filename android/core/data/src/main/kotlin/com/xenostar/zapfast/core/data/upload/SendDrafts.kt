package com.xenostar.zapfast.core.data.upload

import com.xenostar.zapfast.core.bridge.ApplicationScope
import com.xenostar.zapfast.core.bridge.CoreBridge
import com.xenostar.zapfast.core.media.PreviewMaker
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.CoreState
import com.xenostar.zapfast.core.model.DraftItem
import com.xenostar.zapfast.core.model.DraftReply
import com.xenostar.zapfast.core.model.LinkStatus
import com.xenostar.zapfast.core.model.PhotoEdit
import com.xenostar.zapfast.core.model.PickResult
import com.xenostar.zapfast.core.model.SendDraft
import com.xenostar.zapfast.core.model.SendItem
import com.xenostar.zapfast.core.model.SendOrigin
import com.xenostar.zapfast.core.model.SendRules
import com.xenostar.zapfast.core.model.UploadFailure
import com.xenostar.zapfast.core.model.UploadKind
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What each chat's send preview holds (plan 028, "Drafts"). It goes on when the screen goes, and ends with the app. */
// One function for each thing the owner does to a draft.
@Suppress("TooManyFunctions")
interface SendDrafts {
    val drafts: StateFlow<Map<ChatId, SendDraft>>

    /** What was left out of a pick, by chat, until the screen that says it takes it with [takeResult]. */
    val results: StateFlow<Map<ChatId, PickResult>>

    fun takeResult(chat: ChatId): PickResult?

    /**
     * Adds what was picked to the chat's draft, or makes one: [typed] is then the first caption, and [reply] what the
     * first item replies to. [done] once [sources] may be taken back by whoever lent them.
     */
    @Suppress("LongParameterList")
    fun add(
        chat: ChatId,
        sources: List<String>,
        origin: SendOrigin,
        typed: String? = null,
        reply: DraftReply? = null,
        done: () -> Unit = {}
    )

    fun show(chat: ChatId, id: String)

    fun caption(chat: ChatId, id: String, text: String)

    fun viewOnce(chat: ChatId, on: Boolean)

    /**
     * A photo as cropped and turned, null as picked. Its pictures follow, and Send waits for them; when they cannot be
     * made it stays as it was, and [results] says so.
     */
    fun edit(chat: ChatId, id: String, edit: PhotoEdit?)

    /** Takes an item out; the last one takes the draft with it. */
    fun remove(chat: ChatId, id: String)

    fun discard(chat: ChatId)

    /** Gives the draft away, to be sent with [SendRules]: its sources stay held, for whoever sends them. */
    fun take(chat: ChatId): SendDraft?
}

/** The page's picture of an edited photo: enough for the screen's width. */
private const val LARGE = 1440

/** With less than this left on the phone, that is why a picture could not be written. */
private const val FULL_BELOW_BYTES = 12L * 1024 * 1024

private fun whyNotMade(picture: File): UploadFailure = if ((picture.parentFile?.usableSpace ?: 0L) < FULL_BELOW_BYTES) {
    UploadFailure.StorageFull
} else {
    UploadFailure.Unreadable
}

// One function for each thing the owner does to a draft, and the steps of a pick.
@Suppress("TooManyFunctions", "LongParameterList")
@Singleton
class DefaultSendDrafts
@Inject
constructor(
    bridge: CoreBridge,
    private val files: PickedFiles,
    private val previews: PreviewMaker,
    private val sources: UploadSources,
    private val folders: UploadFolder,
    private val hd: HdSwitch,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:UploadDispatcher private val dispatcher: CoroutineDispatcher
) : SendDrafts {
    private val mutableDrafts = MutableStateFlow<Map<ChatId, SendDraft>>(emptyMap())
    private val mutableResults = MutableStateFlow<Map<ChatId, PickResult>>(emptyMap())
    override val drafts: StateFlow<Map<ChatId, SendDraft>> = mutableDrafts.asStateFlow()
    override val results: StateFlow<Map<ChatId, PickResult>> = mutableResults.asStateFlow()

    /** Guards the draft map and what is beside it: the screen changes a draft while a pick joins it. */
    private val lock = Any()

    /** Counts a chat's drafts: a pick meant for one that is gone does not come up in the next. */
    private val numbers = mutableMapOf<ChatId, Int>()
    private var unlinks = 0

    /** Picks being read, by chat. */
    private val reading = mutableMapOf<ChatId, Int>()
    private val turns = mutableMapOf<ChatId, Mutex>()

    /** One thumbnail is made at a time. */
    private val looking = Mutex()

    /** The item that carries the chat's typed text. */
    private val typedItem = mutableMapOf<ChatId, String>()

    init {
        scope.launch(dispatcher) {
            bridge.state.collect { state ->
                val link = (state as? CoreState.Running)?.link
                if (link is LinkStatus.Unlinked || link == LinkStatus.LoggedOut) unlinked()
            }
        }
    }

    override fun add(
        chat: ChatId,
        sources: List<String>,
        origin: SendOrigin,
        typed: String?,
        reply: DraftReply?,
        done: () -> Unit
    ) {
        val (number, turn) = synchronized(lock) {
            reads(chat, 1)
            number(chat) to turns.getOrPut(chat) { Mutex() }
        }
        scope.launch(dispatcher) {
            turn.withLock {
                var failure: UploadFailure? = null
                val picked = try {
                    sources.mapNotNull { source ->
                        val item = files.read(source, origin)
                        val kept = keep(source, origin)
                        if (kept is Kept.No) failure = kept.failure
                        (kept as? Kept.Yes)?.let { item.copy(source = it.source) }
                    }
                } finally {
                    done()
                }
                val joined = join(chat, number, picked, First(origin, typed?.takeIf { it.isNotBlank() }, reply))
                val result = joined.result.copy(failure = failure)
                if (result != PickResult(result.added)) mutableResults.update { it + (chat to result) }
                joined.left.forEach { this@DefaultSendDrafts.sources.release(it.source) }
                joined.items
            }.forEach { item -> looking.withLock { thumbnail(chat, item) } }
        }
    }

    private sealed interface Kept {
        class Yes(val source: String) : Kept

        class No(val failure: UploadFailure) : Kept
    }

    /** Held where it is, or copied: a pasted picture's app lends it only for now. */
    private suspend fun keep(source: String, origin: SendOrigin): Kept {
        if (origin != SendOrigin.Pasted && sources.hold(source)) return Kept.Yes(source)
        val copy = folders.picked("${UUID.randomUUID()}")
        val failure = sources.copy(source, copy)
        return if (failure == null && sources.hold(copy.path)) {
            Kept.Yes(copy.path)
        } else {
            copy.delete()
            Kept.No(failure ?: UploadFailure.Unreadable)
        }
    }

    /** What a new draft begins with. */
    private class First(val origin: SendOrigin, val typed: String?, val reply: DraftReply?)

    /** What joined the draft, and what is [left] of the pick, to be let go. */
    private class Joined(val items: List<DraftItem>, val left: List<SendItem>, val result: PickResult)

    private fun join(chat: ChatId, number: Int, picked: List<SendItem>, first: First): Joined = synchronized(lock) {
        reads(chat, -1)
        if (number != number(chat)) return Joined(emptyList(), picked, PickResult(0))
        val before = mutableDrafts.value[chat]
        val (admitted, refused) = picked.partition { SendRules.admits(it, hd.hd.value) }
        val room = SendRules.MAX_ITEMS - before?.items.orEmpty().size
        val items = admitted.take(room).mapIndexed { index, item ->
            val caption = first.typed.takeIf { before == null && index == 0 }
            DraftItem(UUID.randomUUID().toString(), item.copy(caption = caption))
        }
        val shown = items.firstOrNull()?.id
        if (shown != null) {
            val draft = before?.copy(items = before.items + items, current = shown)
                ?: SendDraft(items, shown, first.origin, first.reply, first.typed, adding = isRead(chat))
            if (before == null && first.typed != null) typedItem[chat] = shown
            put(chat, draft)
        }
        Joined(
            items,
            refused + admitted.drop(room),
            PickResult(items.size, leftOutTooLarge = refused.isNotEmpty(), leftOutOverCount = admitted.size > room)
        )
    }

    /** After the pick's turn: the next pick and Send do not wait for it. One whose item is gone by then goes too. */
    private suspend fun thumbnail(chat: ChatId, item: DraftItem) {
        val picture = folders.picked("${item.id}-0.jpg")
        previews.make(item.item.source, SendRules.kindOf(item.item), item.item.edit, picture) ?: return
        val shown = synchronized(lock) {
            // An edit made meanwhile has a newer one.
            val there = mutableDrafts.value[chat]?.items?.any { it.id == item.id && it.thumbnail == null } == true
            if (there) change(chat, item.id) { it.copy(thumbnail = picture.path) }
            there
        }
        if (!shown) picture.delete()
    }

    override fun takeResult(chat: ChatId): PickResult? = mutableResults.getAndUpdate { it - chat }[chat]

    override fun show(chat: ChatId, id: String) = update(chat) { draft ->
        if (draft.items.any { it.id == id }) draft.copy(current = id) else draft
    }

    override fun caption(chat: ChatId, id: String, text: String) =
        synchronized(lock) { change(chat, id) { it.copy(item = it.item.copy(caption = text)) } }

    override fun viewOnce(chat: ChatId, on: Boolean) = update(chat) { it.copy(viewOnce = on) }

    override fun edit(chat: ChatId, id: String, edit: PhotoEdit?) {
        val item = synchronized(lock) {
            val item = mutableDrafts.value[chat]?.items?.firstOrNull { it.id == id } ?: return
            if (item.editing || item.item.edit == edit) return
            reads(chat, 1)
            change(chat, id) { it.copy(editing = true) }
            item
        }
        scope.launch(dispatcher) {
            // New names: the image loader keeps a picture by its path.
            val name = "$id-${UUID.randomUUID()}"
            val small = folders.picked("$name-s.jpg")
            val large = folders.picked("$name-l.jpg")
            val source = item.item.source
            var made = false
            var old = emptyList<String>()
            try {
                made = previews.make(source, UploadKind.Photo, edit, small) != null &&
                    (edit == null || previews.make(source, UploadKind.Photo, edit, large, LARGE) != null)
            } finally {
                synchronized(lock) {
                    change(chat, id) {
                        old = if (made) listOfNotNull(it.thumbnail, it.large) else emptyList()
                        val shown = it.copy(
                            item = it.item.copy(edit = edit),
                            thumbnail = small.path,
                            large = large.path.takeIf { edit != null }
                        )
                        (if (made) shown else it).copy(editing = false)
                    }
                    reads(chat, -1)
                    made = made && mutableDrafts.value[chat]?.items?.any { it.id == id } == true
                }
                if (made) old.forEach { File(it).delete() } else listOf(small, large).forEach { it.delete() }
            }
            val there = mutableDrafts.value[chat]?.items?.any { it.id == id } == true
            if (!made && there) {
                mutableResults.update { it + (chat to PickResult(0, failure = whyNotMade(small))) }
            }
        }
    }

    override fun remove(chat: ChatId, id: String) {
        val gone = synchronized(lock) {
            val draft = mutableDrafts.value[chat] ?: return
            val index = draft.items.indexOfFirst { it.id == id }
            if (index < 0) return
            val left = draft.items - draft.items[index]
            val typedGone = typedItem[chat] == id
            // The one that comes into its place, or the last.
            val neighbour = (left.getOrNull(index) ?: left.lastOrNull())?.id.orEmpty()
            when {
                left.isEmpty() -> end(chat)

                else -> put(
                    chat,
                    draft.copy(
                        items = left,
                        current = if (draft.current == id) neighbour else draft.current,
                        typed = draft.typed.takeIf { !typedGone }
                    )
                )
            }
            draft.items[index]
        }
        forget(listOf(gone), release = true)
    }

    override fun discard(chat: ChatId) {
        val gone = synchronized(lock) { mutableDrafts.value[chat].also { end(chat) } } ?: return
        forget(gone.items, release = true)
    }

    override fun take(chat: ChatId): SendDraft? {
        val taken = synchronized(lock) { mutableDrafts.value[chat].also { end(chat) } } ?: return null
        forget(taken.items, release = false)
        return taken
    }

    private fun unlinked() {
        val gone = synchronized(lock) {
            unlinks++
            typedItem.clear()
            mutableResults.value = emptyMap()
            mutableDrafts.value.also { mutableDrafts.value = emptyMap() }
        }
        gone.values.forEach { forget(it.items, release = true) }
    }

    private fun forget(items: List<DraftItem>, release: Boolean) {
        scope.launch(dispatcher) {
            for (item in items) {
                if (release) sources.release(item.item.source)
                listOfNotNull(item.thumbnail, item.large).forEach { File(it).delete() }
            }
        }
    }

    // Under the lock from here on.

    private fun number(chat: ChatId): Int = unlinks + (numbers[chat] ?: 0)

    private fun end(chat: ChatId) {
        numbers[chat] = (numbers[chat] ?: 0) + 1
        typedItem -= chat
        mutableDrafts.value -= chat
    }

    private fun isRead(chat: ChatId): Boolean = (reading[chat] ?: 0) > 0

    private fun reads(chat: ChatId, by: Int) {
        reading[chat] = (reading[chat] ?: 0) + by
        mutableDrafts.value[chat]?.let { put(chat, it) }
    }

    /** View once is for one photo, and Send waits while a pick is read. */
    private fun put(chat: ChatId, draft: SendDraft) {
        val allowed = SendRules.viewOnceAllowed(draft.items.map { it.item })
        mutableDrafts.value += chat to draft.copy(viewOnce = draft.viewOnce && allowed, adding = isRead(chat))
    }

    private fun update(chat: ChatId, change: (SendDraft) -> SendDraft) =
        synchronized(lock) { mutableDrafts.value[chat]?.let { put(chat, change(it)) } ?: Unit }

    private fun change(chat: ChatId, id: String, change: (DraftItem) -> DraftItem) {
        val draft = mutableDrafts.value[chat] ?: return
        put(chat, draft.copy(items = draft.items.map { if (it.id == id) change(it) else it }))
    }
}
