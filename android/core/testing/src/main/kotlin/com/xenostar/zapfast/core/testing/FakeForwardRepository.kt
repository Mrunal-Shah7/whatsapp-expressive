package com.xenostar.zapfast.core.testing

import com.xenostar.zapfast.core.data.ForwardOutcome
import com.xenostar.zapfast.core.data.ForwardRepository
import com.xenostar.zapfast.core.model.ChatId
import com.xenostar.zapfast.core.model.MessageRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Scripted forwarding for JVM tests (change 022): it records what was asked and plays back outcomes. */
class FakeForwardRepository : ForwardRepository {
    data class Call(val from: ChatId, val ids: List<String>, val to: List<ChatId>)

    val calls = mutableListOf<Call>()
    val dropped = mutableListOf<ChatId>()

    /** What [limit] answers; not completed, it waits. */
    var answer = CompletableDeferred(DEFAULT_LIMIT)
    override val waiting = MutableStateFlow<Set<MessageRef>>(emptySet())
    override val started = MutableSharedFlow<ChatId>(extraBufferCapacity = 16)
    override val outcomes = MutableStateFlow<List<ForwardOutcome>>(emptyList())

    override suspend fun limit(from: ChatId, ids: List<String>): Int = answer.await()

    override fun forward(from: ChatId, ids: List<String>, to: List<ChatId>) {
        calls += Call(from, ids, to)
        started.tryEmit(from)
    }

    override fun take(chat: ChatId): ForwardOutcome? {
        val taken = outcomes.value.filter { it.from == chat }
        outcomes.value -= taken.toSet()
        return if (taken.isEmpty()) null else ForwardOutcome(chat, taken.sumOf { it.failed })
    }

    override fun drop(chat: ChatId) {
        dropped += chat
        take(chat)
    }

    private companion object {
        const val DEFAULT_LIMIT = 5
    }
}
