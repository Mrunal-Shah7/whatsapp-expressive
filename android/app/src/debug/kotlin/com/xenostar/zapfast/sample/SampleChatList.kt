package com.xenostar.zapfast.sample

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.LastMessage
import com.xenostar.zapfast.core.model.Receipt
import com.xenostar.zapfast.core.samples.SampleChats
import com.xenostar.zapfast.feature.chats.ChatRowUi
import com.xenostar.zapfast.feature.chats.RowMoves
import com.xenostar.zapfast.feature.chats.toRow
import kotlinx.coroutines.delay

private const val ROUNDS = 8
private const val WEEK_MILLIS = 7 * 24 * 3_600_000L

/** The row in view that "chat-near" writes to, counted from 0. */
private const val NEAR = 4

/** "chat-ten": from the third row on, ten chats, one message each. */
private const val TEN_FROM = 2
private const val TEN = 10
private const val TEN_APART_MILLIS = 100L
private const val BACK_ON_SCREEN_MILLIS = 300L

private val lines =
    listOf(
        "Just packed the maps",
        "On my way",
        "The forecast changed again",
        "Can you bring the tent?",
        "See you there"
    )

/**
 * The host's made-up chat list (change 026): the sample chats [ROUNDS] times over, a week apart, without pins, so any
 * chat can go to the top. A message or a read reaches it by adb, as [SampleHostActivity] says.
 */
internal class SampleChatList {
    val moves = RowMoves()
    private var messages = 0
    private var chats by mutableStateOf(
        (0 until ROUNDS).flatMap { round ->
            SampleChats.chats.sortedByDescending { it.lastActivityMs }.map {
                it.copy(
                    id = ChatId("${it.id.value}-$round"),
                    lastActivityMs = it.lastActivityMs - round * WEEK_MILLIS,
                    pinnedAtMs = null
                )
            }
        }
    )

    val rows: List<ChatRowUi>
        get() = chats.map { toRow(it, null, SampleChats.NOW.toEpochMilli(), SampleChats.ZONE) }

    fun name(id: String): String = chats.first { it.id.value == id }.name

    /** What happens for an adb event; [list] says which rows are in view. */
    suspend fun on(event: String, list: LazyListState) {
        // The intent that brings the event pauses the host for a moment, and what comes meanwhile is not animated.
        delay(BACK_ON_SCREEN_MILLIS)
        val inView = list.layoutInfo.visibleItemsInfo.map { it.key as String }
        when (event) {
            "chat-near" -> inView.getOrNull(NEAR)?.let(::message)

            "chat-first" -> inView.firstOrNull()?.let(::message)

            "chat-far" -> message(chats.last().id.value)

            "chat-read" -> chats.firstOrNull { it.id.value in inView && it.unread > 0 }?.let(::read)

            "chat-gone" -> inView.getOrNull(1)?.let { gone -> chats = chats.filter { it.id.value != gone } }

            "chat-ten" ->
                chats.drop(TEN_FROM).take(TEN).forEach {
                    message(it.id.value)
                    delay(TEN_APART_MILLIS)
                }
        }
    }

    private fun message(id: String) {
        val chat = chats.first { it.id.value == id }
        val text = lines[messages++ % lines.size]
        val changed =
            chat.copy(
                lastActivityMs = SampleChats.NOW.toEpochMilli(),
                unread = chat.unread + 1,
                last = LastMessage(fromMe = false, senderName = null, text, content = null, Receipt.None)
            )
        chats = listOf(changed) + (chats - chat)
    }

    private fun read(chat: ChatSummary) {
        chats = chats.map { if (it.id == chat.id) it.copy(unread = 0) else it }
    }
}
