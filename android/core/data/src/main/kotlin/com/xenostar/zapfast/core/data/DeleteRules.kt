package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.Writable

/** How long after sending a message can be deleted for everyone: the desktop's window (spec 022). */
const val REVOKE_WINDOW_MS = 2 * 24 * 60 * 60_000L

/** What the rule needs of a message; [settled] when WhatsApp has it. */
data class Deletable(val fromMe: Boolean, val settled: Boolean, val timeMs: Long)

/**
 * Whether [messages] can be deleted for everyone at [nowMs] (spec 022, "Delete"): all of them the owner's own, accepted
 * by WhatsApp and sent less than two days ago, in a chat the owner can write in.
 */
fun forEveryone(messages: List<Deletable>, writable: Writable, nowMs: Long): Boolean = messages.isNotEmpty() &&
    writable == Writable.Yes &&
    messages.all { it.fromMe && it.settled && nowMs - it.timeMs < REVOKE_WINDOW_MS }
