package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatKind
import com.xenostar.zapfast.core.model.ChatSummary
import com.xenostar.zapfast.core.model.Writable

/**
 * Whether the owner can write in a chat (change 018, spec "Who can write"). [blocked] holds ids as the core gives
 * them: a chat under another id form shows the composer, and its send gets the blocked refusal. An unknown chat is
 * writable: channels never reach the list.
 */
fun writable(summary: ChatSummary?, blocked: Set<String>): Writable = when {
    summary == null -> Writable.Yes
    summary.id.value in blocked -> Writable.Blocked
    summary.left -> Writable.Left
    summary.readOnly -> Writable.AdminsOnly
    summary.kind == ChatKind.Broadcast -> Writable.Broadcast
    else -> Writable.Yes
}
