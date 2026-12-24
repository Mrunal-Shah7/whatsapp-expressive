package com.xenostar.zapfast.feature.conversation

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.model.ChatMessage
import com.xenostar.zapfast.core.model.MessageContent
import com.xenostar.zapfast.core.model.Receipt
import kotlinx.coroutines.flow.Flow

/**
 * Which own messages turn to "Not sent" while the chat is on screen (plan 025, "The failure buzz"). Each message counts
 * once, until WhatsApp takes it after all: a connection that drops and returns does not count it again.
 */
internal class FailedSends {
    private var session: Session? = null
    private val counted = HashSet<String>()
    private var before: Set<String> = emptySet()

    /** Whether something has failed since the last call that the owner should feel. */
    // The first two returns are the rules for when nothing is decided.
    @Suppress("ReturnCount")
    fun turned(messages: List<ChatMessage>, sends: SendState, session: Session): Boolean {
        // Until the core reports its outbox, nothing can be told from a message that still waits.
        if (sends.waiting == null) return false
        val own = messages.filter { it.fromMe }
        val shown = before
        before = own.mapTo(HashSet()) { it.id }
        if (session != this.session) {
            this.session = session
            counted.clear()
            // As if connected: a message that is stuck already is not news once the connection is there.
            own.filter { failed(it, sends.copy(connected = true)) }.mapTo(counted) { it.id }
            return false
        }
        own.filter { it.receipt != Receipt.Pending && it.receipt != Receipt.Failed }.forEach { counted -= it.id }
        val fresh = own.filter { failed(it, sends) && counted.add(it.id) }
        // One that comes with an older page had failed before; so had one left over from before the start.
        return fresh.any { !sends.leftOver(it) && (it.id in shown || it.timeMs >= session.sinceMs) }
    }

    /** As the list shows it: failed, of any kind, or a text that is stuck (Items.kt, `shownFailed`). */
    private fun failed(message: ChatMessage, sends: SendState) =
        message.receipt == Receipt.Failed || (message.content is MessageContent.Text && sends.stuck(message))
}

/** Lets one "rejected" buzz through at a time: failures shown together are felt once. [now] is in milliseconds. */
internal class RejectOnce(private val now: () -> Long = SystemClock::uptimeMillis) {
    private var last: Long? = null

    /** The send button has just played one itself. */
    fun played() {
        last = now()
    }

    /** Whether to play one now. */
    fun take(): Boolean {
        val time = now()
        val free = last?.let { time - it >= TOGETHER_MS } ?: true
        if (free) last = time
        return free
    }

    private companion object {
        const val TOGETHER_MS = 300L
    }
}

/** Plays "rejected" for each of [failures], once for those shown together. */
@Composable
internal fun RejectEffect(failures: Flow<Unit>, rejects: RejectOnce) {
    val haptics by rememberUpdatedState(rememberZapHaptics())
    LaunchedEffect(failures, rejects) { failures.collect { if (rejects.take()) haptics(ZapHaptic.Reject) } }
}

/** The same callbacks, telling [rejects] when the send button plays "rejected" itself. */
internal fun ComposerCallbacks.telling(rejects: RejectOnce): ComposerCallbacks {
    fun told(answer: Boolean?) = answer.also { if (it == false) rejects.played() }
    return ComposerCallbacks(
        onValueChange,
        { told(onSend()) },
        { told(onSave()) },
        onCancel,
        onClosePreview,
        onFocusTaken
    )
}
