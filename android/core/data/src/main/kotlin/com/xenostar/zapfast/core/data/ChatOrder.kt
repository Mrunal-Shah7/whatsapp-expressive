package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.model.ChatSummary

/**
 * The chat list's order (spec 015), ported from the desktop's `visible_chats`: pinned chats first, the most recently
 * pinned on top, then the rest by last activity, newest first; equal times by id, so the order never changes on its
 * own.
 */
fun orderChats(chats: Collection<ChatSummary>): List<ChatSummary> = chats.sortedWith(ChatOrder)

private val ChatOrder: Comparator<ChatSummary> =
    compareBy<ChatSummary> { it.pinnedAtMs == null }
        .thenByDescending { it.pinnedAtMs ?: it.lastActivityMs }
        .thenBy { it.id.value }
